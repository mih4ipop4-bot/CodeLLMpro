// CODE LLM PRO — etapa 2: motor llama.cpp prin JNI.
//
// API folosit: llama.cpp b13806 (llama_model_load_from_file,
// llama_init_from_model, llama_batch_ext_*, llama_process,
// llama_sampler_chain_*). Semnăturile au fost verificate în include/llama.h
// la tagul b13806 (31 decembrie 2026).
//
// Un singur motor global: o conversație pe rând, generare pe firul apelant
// (Kotlin îl rulează pe Dispatchers.Default), oprire prin flag atomic.

#include <jni.h>
#include <android/log.h>

#include <algorithm>
#include <atomic>
#include <chrono>
#include <cstdint>
#include <mutex>
#include <string>
#include <vector>

#include "llama.h"

#define LOG_TAG "CodeLlmPro"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

namespace {

struct Engine {
    llama_model * model = nullptr;
    llama_context * ctx = nullptr;
    const llama_vocab * vocab = nullptr;
};

Engine g_engine;
std::mutex g_mutex;
std::atomic<bool> g_stop{false};
// Sesiune curentă: crește la fiecare încărcare/închidere reușită, ca o
// închidere asincronă veche (dispose) să nu elibereze un motor nou.
std::atomic<int64_t> g_session{0};
bool g_backend_ready = false;

constexpr int32_t kContextSize = 2048;
// Batch conservator pentru primul test pe Android: reduce memoria temporară
// și permite izolarea blocajelor în segmente mici de prompt.
constexpr int32_t kBatchSize = 32;
constexpr int32_t kMaxNewTokens = 512;

void free_engine_locked() {
    if (g_engine.ctx != nullptr) {
        llama_free(g_engine.ctx);
        g_engine.ctx = nullptr;
    }
    if (g_engine.model != nullptr) {
        llama_model_free(g_engine.model);
        g_engine.model = nullptr;
    }
    g_engine.vocab = nullptr;
}

// Construiește java.lang.String din octeți UTF-8 standard.
// NewStringUTF NU e folosit: așteaptă UTF-8 modificat (CESU-8) și ar
// corupe caracterele Unicode cu 4 octeți (emoji) și NUL.
jstring string_from_utf8(JNIEnv * env, const std::string & bytes) {
    jclass string_class = env->FindClass("java/lang/String");
    jclass charset_class = env->FindClass("java/nio/charset/StandardCharsets");
    if (string_class == nullptr || charset_class == nullptr) {
        if (env->ExceptionCheck()) env->ExceptionClear();
        if (string_class) env->DeleteLocalRef(string_class);
        if (charset_class) env->DeleteLocalRef(charset_class);
        return nullptr;
    }
    jfieldID utf8_field = env->GetStaticFieldID(
            charset_class, "UTF_8", "Ljava/nio/charset/Charset;");
    jmethodID ctor = env->GetMethodID(
            string_class, "<init>", "([BLjava/nio/charset/Charset;)V");
    jobject charset = utf8_field
            ? env->GetStaticObjectField(charset_class, utf8_field) : nullptr;
    jbyteArray array = env->NewByteArray(static_cast<jsize>(bytes.size()));
    jstring result = nullptr;
    if (ctor != nullptr && charset != nullptr && array != nullptr) {
        env->SetByteArrayRegion(
                array, 0, static_cast<jsize>(bytes.size()),
                reinterpret_cast<const jbyte *>(bytes.data()));
        result = static_cast<jstring>(
                env->NewObject(string_class, ctor, array, charset));
    }
    if (env->ExceptionCheck()) env->ExceptionClear();
    if (array) env->DeleteLocalRef(array);
    if (charset) env->DeleteLocalRef(charset);
    env->DeleteLocalRef(charset_class);
    env->DeleteLocalRef(string_class);
    return result;
}

// Citește un byte[] UTF-8 primit din Kotlin (nu GetStringUTFChars,
// care ar livra UTF-8 modificat și ar corupe emoji/4-octeți).
bool bytes_from_jbyte_array(JNIEnv * env, jbyteArray array, std::string & out) {
    if (array == nullptr) return false;
    const jsize len = env->GetArrayLength(array);
    out.assign(static_cast<size_t>(len), '\0');
    if (len > 0) {
        env->GetByteArrayRegion(
                array, 0, len, reinterpret_cast<jbyte *>(out.data()));
    }
    if (env->ExceptionCheck()) { env->ExceptionClear(); return false; }
    return true;
}

// Trimite către Kotlin doar prefixul UTF-8 complet din buffer;
// restul (secvență incompletă) rămâne pentru tokenul următor.
void flush_utf8(JNIEnv * env, jobject callback, jmethodID on_token,
                std::string & pending, bool flush_all) {
    (void)flush_all;  // nici la flush final nu trimitem secvențe incomplete
    size_t cut = pending.size();
    size_t i = pending.size();
    while (i > 0 && (static_cast<unsigned char>(pending[i - 1]) & 0xC0) == 0x80) --i;
    if (i > 0) {
        const unsigned char lead = static_cast<unsigned char>(pending[i - 1]);
        size_t need = 1;
        if ((lead & 0xE0) == 0xC0) need = 2;
        else if ((lead & 0xF0) == 0xE0) need = 3;
        else if ((lead & 0xF8) == 0xF0) need = 4;
        if (pending.size() - (i - 1) < need) cut = i - 1;
    }
    if (cut == 0) return;
    const std::string chunk = pending.substr(0, cut);
    pending.erase(0, cut);
    jstring text = string_from_utf8(env, chunk);
    if (text != nullptr) {
        env->CallVoidMethod(callback, on_token, text);
        env->DeleteLocalRef(text);
    }
}

}  // namespace

extern "C" {

// Returnează id-ul sesiunii (>0) sau -1 la eșec.
JNIEXPORT jlong JNICALL
Java_ro_codellm_pro_LlamaEngine_nativeLoad(
        JNIEnv * env, jobject /*thiz*/, jbyteArray model_path, jint n_threads) {
    g_stop.store(true);  // întrerupe o eventuală generare înainte de lock
    std::lock_guard<std::mutex> lock(g_mutex);
    n_threads = std::max(1, std::min(n_threads, 8));
    free_engine_locked();

    if (!g_backend_ready) {
        llama_backend_init();
        g_backend_ready = true;
    }

    std::string path_str;
    if (!bytes_from_jbyte_array(env, model_path, path_str) || path_str.empty()) {
        return -1;
    }

    llama_model_params model_params = llama_model_default_params();
    model_params.n_gpu_layers = 0;  // CPU only, sigur pe orice telefon
    // mmap fără mlock: modelul de 1,1 GB nu e forțat în RAM; sistemul
    // poate elibera pagini sub presiune de memorie (sigur pe telefoane slabe).
    model_params.load_mode = LLAMA_LOAD_MODE_MMAP;

    g_engine.model = llama_model_load_from_file(path_str.c_str(), model_params);
    if (g_engine.model == nullptr) {
        LOGE("Nu am putut încărca modelul din %s", path_str.c_str());
        return -1;
    }
    g_engine.vocab = llama_model_get_vocab(g_engine.model);
    if (g_engine.vocab == nullptr) {
        LOGE("Modelul nu are vocabular");
        free_engine_locked();
        return -1;
    }

    llama_context_params ctx_params = llama_context_default_params();
    ctx_params.n_ctx = kContextSize;
    ctx_params.n_batch = kBatchSize;
    ctx_params.n_ubatch = kBatchSize;
    ctx_params.n_threads = n_threads;
    ctx_params.n_threads_batch = n_threads;

    g_engine.ctx = llama_init_from_model(g_engine.model, ctx_params);
    if (g_engine.ctx == nullptr) {
        LOGE("Nu am putut crea contextul llama");
        free_engine_locked();
        return -1;
    }

    const int64_t session = g_session.fetch_add(1) + 1;
    LOGI("Model încărcat: %s (fire=%d, context=%d, sesiune=%lld)",
         path_str.c_str(), n_threads, kContextSize,
         static_cast<long long>(session));
    return static_cast<jlong>(session);
}

// Returnează: 0 = generare încheiată normal (EOS sau limită),
// 1 = oprită de utilizator, -1 = eroare,
// -2 = promptul depășește bugetul de tokeni al contextului (2048 minus
// rezerva minimă de generare) — verificat după tokenizare, pe tokeni
// reali, nu pe caractere; nu se decodează nimic în acest caz.
JNIEXPORT jint JNICALL
Java_ro_codellm_pro_LlamaEngine_nativeGenerate(
        JNIEnv * env, jobject /*thiz*/, jbyteArray prompt,
        jobject callback, jobject status_callback) {
    // Inițializăm callback-urile ÎNAINTE de mutex: dacă o altă operație
    // ține lock-ul, UI-ul poate distinge așteptarea de un JNI blocat.
    jclass callback_class = env->GetObjectClass(callback);
    jmethodID on_token = env->GetMethodID(
            callback_class, "onToken", "(Ljava/lang/String;)V");
    if (on_token == nullptr) {
        LOGE("Callback-ul nu are metoda onToken(String)");
        if (env->ExceptionCheck()) env->ExceptionClear();
        env->DeleteLocalRef(callback_class);
        return -1;
    }
    env->DeleteLocalRef(callback_class);

    jclass status_class = env->GetObjectClass(status_callback);
    jmethodID on_status = env->GetMethodID(
            status_class, "onStatus", "(Ljava/lang/String;)V");
    if (on_status == nullptr) {
        LOGE("Callback-ul de status nu are metoda onStatus(String)");
        if (env->ExceptionCheck()) env->ExceptionClear();
        env->DeleteLocalRef(status_class);
        return -1;
    }
    env->DeleteLocalRef(status_class);
    auto report_status = [&](const char * message) {
        jstring value = string_from_utf8(env, message);
        if (value != nullptr) {
            env->CallVoidMethod(status_callback, on_status, value);
            env->DeleteLocalRef(value);
        }
        if (env->ExceptionCheck()) env->ExceptionClear();
    };
    report_status("JNI apelat; aștept accesul la motor…");
    std::lock_guard<std::mutex> lock(g_mutex);
    if (g_engine.ctx == nullptr || g_engine.vocab == nullptr) {
        LOGE("Generare fără model încărcat");
        return -1;
    }
    g_stop.store(false);
    report_status("Motor disponibil. Pregătesc promptul…");

    std::string prompt_str;
    if (!bytes_from_jbyte_array(env, prompt, prompt_str)) return -1;

    // Tokenizare (parse_special=true pentru tokenii ChatML <|im_start|> etc.)
    const int32_t n_prompt_max =
            static_cast<int32_t>(prompt_str.size()) + 16;
    std::vector<llama_token> prompt_tokens(n_prompt_max);
    const int32_t n_prompt = llama_tokenize(
            g_engine.vocab, prompt_str.c_str(),
            static_cast<int32_t>(prompt_str.size()),
            prompt_tokens.data(), n_prompt_max,
            /*add_special=*/true, /*parse_special=*/true);
    int32_t n_prompt_tokens = n_prompt;
    if (n_prompt_tokens < 0 && n_prompt_tokens != INT32_MIN) {
        // Buffer prea mic: valoarea negativă e numărul de tokeni necesari.
        prompt_tokens.resize(-n_prompt_tokens);
        n_prompt_tokens = llama_tokenize(
                g_engine.vocab, prompt_str.c_str(),
                static_cast<int32_t>(prompt_str.size()),
                prompt_tokens.data(), -n_prompt_tokens,
                /*add_special=*/true, /*parse_special=*/true);
    }
    if (n_prompt_tokens <= 0) {
        LOGE("Tokenizarea promptului a eșuat (%d)", n_prompt_tokens);
        return -1;
    }
    prompt_tokens.resize(n_prompt_tokens);
    const int32_t n_prompt_final = n_prompt_tokens;
    LOGI("Prompt tokenizat: %d tokeni", n_prompt_final);
    report_status(("Prompt tokenizat: " + std::to_string(n_prompt_final) + " tokeni").c_str());

    // Buget de tokeni reali (nu caractere): promptul trebuie să lase
    // rezerva minimă de generare în contextul de 2048. Peste buget:
    // eroare distinctă (-2), fără decode și fără crash; UI-ul afișează
    // mesaj clar și conversația rămâne intactă.
    constexpr int32_t kMinGenerationReserve = 64;
    if (n_prompt_final > kContextSize - kMinGenerationReserve) {
        LOGE("Prompt peste bugetul de tokeni: %d (context %d, rezervă %d)",
             n_prompt_final, kContextSize, kMinGenerationReserve);
        return -2;
    }

    // Conversație nouă la fiecare generare: promptul conține tot istoricul.
    if (llama_memory_t memory = llama_get_memory(g_engine.ctx)) {
        llama_memory_clear(memory, true);
    }

    llama_batch_ext * batch = llama_batch_ext_init(g_engine.ctx);
    if (batch == nullptr) return -1;

    auto decode_tokens = [&](const llama_token * tokens, int32_t count,
                             llama_pos first_pos, bool last_logits) -> bool {
        llama_batch_ext_clear(batch);
        for (int32_t i = 0; i < count; ++i) {
            const int32_t idx =
                    llama_batch_ext_add_token(batch, /*seq_id=*/0, tokens[i]);
            if (idx < 0) return false;
            // llama_batch_ext_add_token does not infer sequence positions.
            // Set them explicitly, otherwise every batch may decode at position 0.
            const llama_pos pos = first_pos + i;
            if (!llama_batch_ext_set_pos(batch, idx, &pos)) return false;
            const bool want_logits = last_logits && i == count - 1;
            if (!llama_batch_ext_set_output_logits(batch, idx, want_logits)) return false;
        }
        report_status(("Încep procesarea llama.cpp la poziția " +
                       std::to_string(first_pos) + " (" +
                       std::to_string(count) + " tokeni)…").c_str());
        const auto decode_started = std::chrono::steady_clock::now();
        LOGI("Începe llama_process: poziție=%d, batch=%d, logits_final=%d",
             first_pos, count, last_logits ? 1 : 0);
        const int32_t decode_result =
                llama_process(g_engine.ctx, LLAMA_PROCESS_TYPE_DECODE, batch);
        const auto decode_elapsed =
                std::chrono::duration_cast<std::chrono::milliseconds>(
                        std::chrono::steady_clock::now() - decode_started).count();
        LOGI("llama_process terminat: poziție=%d, cod=%d, durată=%lld ms",
             first_pos, decode_result, static_cast<long long>(decode_elapsed));
        report_status(("Procesarea llama.cpp s-a încheiat la poziția " +
                       std::to_string(first_pos) + ", cod " +
                       std::to_string(decode_result) + ", " +
                       std::to_string(decode_elapsed) + " ms").c_str());
        // llama_process: 0 = succes; 1 = fără slot KV; 2 = întrerupt;
        // valorile negative indică batch invalid sau eroare fatală.
        return decode_result == 0;
    };

    report_status("Evaluez promptul în llama.cpp…");
    // Promptul, în bucăți mici de kBatchSize; logits doar la ultimul token.
    for (int32_t offset = 0; offset < n_prompt_final; offset += kBatchSize) {
        if (g_stop.load()) {
            llama_batch_ext_free(batch);
            return 1;
        }
        const int32_t chunk = std::min(kBatchSize, n_prompt_final - offset);
        report_status(("Evaluez promptul: " + std::to_string(offset + chunk) +
                       "/" + std::to_string(n_prompt_final) + " tokeni").c_str());
        const bool is_last = offset + chunk == n_prompt_final;
        if (!decode_tokens(prompt_tokens.data() + offset, chunk, offset, is_last)) {
            LOGE("llama_process a eșuat la prompt (offset %d)", offset);
            llama_batch_ext_free(batch);
            return -1;
        }
    }

    // Sampler: top-k 40, top-p 0.9, temperatură 0.7.
    LOGI("Începe generarea; prompt=%d tokeni", n_prompt_final);
    report_status("Prompt evaluat. Generez primul token…");
    llama_sampler * sampler = llama_sampler_chain_init(
            llama_sampler_chain_default_params());
    if (sampler == nullptr) {
        llama_batch_ext_free(batch);
        return -1;
    }
    report_status("Inițializez samplerul pentru primul token…");
    auto add_sampler = [&](llama_sampler * s) -> bool {
        if (s == nullptr) return false;
        llama_sampler_chain_add(sampler, s);
        return true;
    };
    if (!add_sampler(llama_sampler_init_top_k(40)) ||
        !add_sampler(llama_sampler_init_top_p(0.9f, 1)) ||
        !add_sampler(llama_sampler_init_temp(0.7f)) ||
        !add_sampler(llama_sampler_init_dist(LLAMA_DEFAULT_SEED))) {
        LOGE("Nu am putut crea samplerul");
        llama_sampler_free(sampler);
        llama_batch_ext_free(batch);
        return -1;
    }

    // Nu depăși contextul: prompt + generat trebuie să încapă în n_ctx.
    const int32_t max_new = std::min(
            kMaxNewTokens, kContextSize - n_prompt_final - 1);
    if (max_new <= 0) {
        llama_sampler_free(sampler);
        llama_batch_ext_free(batch);
        return -2;  // promptul a consumat tot contextul
    }

    report_status("Sampler inițializat. Încep generarea tokenilor…");
    std::string pending;
    jint result = 0;
    for (int32_t generated = 0; generated < max_new; ++generated) {
        if (g_stop.load()) {
            result = 1;
            break;
        }
        if (generated == 0) report_status("Calculez primul token…");
        const llama_token token =
                llama_sampler_sample(sampler, g_engine.ctx, -1);
        if (generated == 0) {
            report_status(("Primul token calculat: " +
                           std::to_string(static_cast<int32_t>(token))).c_str());
        }
        if (token == LLAMA_TOKEN_NULL ||
            llama_vocab_is_eog(g_engine.vocab, token)) {
            break;
        }

        std::string piece(256, '\0');
        int32_t piece_len = llama_token_to_piece(
                g_engine.vocab, token, piece.data(),
                static_cast<int32_t>(piece.size()),
                /*lstrip=*/0, /*special=*/true);
        if (piece_len < 0 && piece_len != INT32_MIN) {
            piece.resize(-piece_len);
            piece_len = llama_token_to_piece(
                    g_engine.vocab, token, piece.data(),
                    static_cast<int32_t>(piece.size()),
                    /*lstrip=*/0, /*special=*/true);
        }
        if (generated < 8 || generated % 32 == 0) {
            LOGI("Generare progres: token=%d, piece_len=%d", generated, piece_len);
            report_status(("Generez răspunsul: " + std::to_string(generated + 1) +
                           " tokeni").c_str());
        }
        if (piece_len > 0) {
            pending.append(piece.data(), piece_len);
            flush_utf8(env, callback, on_token, pending, false);
            if (env->ExceptionCheck()) {
                env->ExceptionClear();
                result = -1;
                break;
            }
        }

        if (!decode_tokens(&token, 1, n_prompt_final + generated, true)) {
            LOGE("llama_process a eșuat la generare (token %d)", generated);
            result = -1;
            break;
        }
    }

    flush_utf8(env, callback, on_token, pending, true);
    llama_sampler_free(sampler);
    llama_batch_ext_free(batch);
    return result;
}

JNIEXPORT void JNICALL
Java_ro_codellm_pro_LlamaEngine_nativeStop(JNIEnv * /*env*/, jobject /*thiz*/) {
    g_stop.store(true);
}

// session <= 0: închidere forțată. Altfel închide doar dacă sesiunea e
// încă cea curentă (dispose vechi nu eliberează un motor nou-încărcat).
JNIEXPORT void JNICALL
Java_ro_codellm_pro_LlamaEngine_nativeClose(
        JNIEnv * /*env*/, jobject /*thiz*/, jlong session) {
    if (session > 0 && session != g_session.load()) return;
    g_stop.store(true);  // înainte de lock, ca să întrerupă generarea în curs
    std::lock_guard<std::mutex> lock(g_mutex);
    if (session > 0 && session != g_session.load()) return;
    free_engine_locked();
    g_session.fetch_add(1);
}

}  // extern "C"
