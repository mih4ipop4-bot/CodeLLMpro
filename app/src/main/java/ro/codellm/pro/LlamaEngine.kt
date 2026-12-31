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
        // Verificări înainte de codul nativ: fișier existent, citibil și,
        // pentru modelul cunoscut, mărimea exactă (descărcare completă).
        if (!modelFile.isFile || !modelFile.canRead() || modelFile.length() == 0L) {
            isLoaded = false
            return@withContext false
        }
        if (modelFile.name == ModelConfig.MODEL_FILE_NAME &&
            modelFile.length() != ModelConfig.MODEL_SIZE_BYTES
        ) {
            isLoaded = false
            return@withContext false
        }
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
        require(prompt.isNotBlank()) { "Promptul este gol." }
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

    /** Eliberează modelul și contextul nativ. Idempotent. */
    suspend fun close() = withContext(Dispatchers.Default) {
        isLoaded = false
        nativeClose()
    }

    /**
     * Închidere din afara unui scope de corutine (ex. onDispose, unde
     * scope-ul compoziției poate fi deja anulat). Oprește întâi generarea,
     * apoi eliberează nativ pe un fir separat.
     */
    fun dispose() {
        isLoaded = false
        nativeStop()
        Thread { nativeClose() }.apply { isDaemon = true }.start()
    }

    private external fun nativeLoad(modelPath: String, nThreads: Int): Boolean
    private external fun nativeGenerate(prompt: String, callback: TokenCallback): Int
    private external fun nativeStop()
    private external fun nativeClose()

    companion object {
        init {
            System.loadLibrary("codellm")
        }

        /** Vezi [ChatMlPrompt.build]. */
        fun buildChatMlPrompt(history: List<Pair<Boolean, String>>): String =
            ChatMlPrompt.build(history)
    }
}
