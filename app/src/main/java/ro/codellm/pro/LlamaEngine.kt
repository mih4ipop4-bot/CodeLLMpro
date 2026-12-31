package ro.codellm.pro

import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Motorul de generare offline (etapa 2): llama.cpp prin JNI.
 *
 * - [load] încarcă modelul GGUF descărcat în etapa 1.
 * - [generate] emite textul token cu token, ca Flow.
 * - [stop] oprește generarea curentă.
 * - [close] eliberează resursele native.
 *
 * Toate apelurile native rulează pe Dispatchers.Default; un singur
 * motor global nativ, o generare pe rând.
 */
class LlamaEngine {

    /** Callback invocat din codul nativ pentru fiecare bucată de text. */
    fun interface TokenCallback {
        fun onToken(text: String)
    }

    @Volatile
    var isLoaded: Boolean = false
        private set

    /**
     * Încarcă modelul din [modelFile]. Returnează true la succes.
     * Fire de calcul: min(4, nuclee - 1), cel puțin 1.
     */
    suspend fun load(modelFile: File): Boolean = withContext(Dispatchers.Default) {
        if (!modelFile.exists()) return@withContext false
        val cores = Runtime.getRuntime().availableProcessors()
        val threads = minOf(4, cores - 1).coerceAtLeast(1)
        val ok = nativeLoad(modelFile.absolutePath, threads)
        isLoaded = ok
        ok
    }

    /**
     * Generează răspunsul pentru [prompt] (deja formatat ChatML),
     * emițând bucățile de text pe măsură ce apar.
     * Aruncă [IllegalStateException] dacă modelul nu e încărcat sau
     * generarea eșuează nativ. Anularea colectării oprește generarea.
     */
    fun generate(prompt: String): Flow<String> = callbackFlow {
        check(isLoaded) { "Modelul nu este încărcat." }
        val job = launch(Dispatchers.Default) {
            val result = nativeGenerate(prompt) { text -> trySend(text) }
            close(
                if (result < 0) {
                    IllegalStateException("Generarea a eșuat în motorul llama.cpp.")
                } else {
                    null
                }
            )
        }
        awaitClose {
            nativeStop()
            job.cancel()
        }
    }.flowOn(Dispatchers.Default)

    /** Oprește generarea curentă (textul deja emis rămâne). */
    fun stop() {
        nativeStop()
    }

    /** Eliberează modelul și contextul nativ. */
    suspend fun close() = withContext(Dispatchers.Default) {
        nativeClose()
        isLoaded = false
    }

    private external fun nativeLoad(modelPath: String, nThreads: Int): Boolean
    private external fun nativeGenerate(prompt: String, callback: TokenCallback): Int
    private external fun nativeStop()
    private external fun nativeClose()

    companion object {
        init {
            System.loadLibrary("codellm")
        }

        private const val SYSTEM_PROMPT =
            "Ești CODE LLM PRO, un asistent de programare care rulează offline " +
                "pe telefon. Răspunde în limba română, clar și concis. " +
                "Ești specializat în Kotlin, Jetpack Compose, Android și Rust. " +
                "Dă exemple de cod corecte, în blocuri de cod, și explică pe scurt " +
                "de ce funcționează. Dacă nu ești sigur, spune-o cinstit."

        /**
         * Construiește promptul ChatML (formatul Qwen2.5-Coder) din istoricul
         * conversației. [history] conține perechi (esteUtilizator, text),
         * ultima fiind întrebarea curentă. Se păstrează ultimele mesaje,
         * ca promptul să încapă în contextul de 2048 de tokeni.
         */
        fun buildChatMlPrompt(history: List<Pair<Boolean, String>>): String {
            val recent = history.takeLast(8)
            return buildString {
                append("<|im_start|>system\n")
                append(SYSTEM_PROMPT)
                append("<|im_end|>\n")
                for ((fromUser, text) in recent) {
                    append(if (fromUser) "<|im_start|>user\n" else "<|im_start|>assistant\n")
                    append(text.trim())
                    append("<|im_end|>\n")
                }
                append("<|im_start|>assistant\n")
            }
        }
    }
}
