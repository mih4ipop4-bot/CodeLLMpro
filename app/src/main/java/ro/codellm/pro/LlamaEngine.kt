package ro.codellm.pro

import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.delay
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

    /** Id-ul sesiunii native curente; închiderea veche nu atinge una nouă. */
    @Volatile
    private var session: Long = -1L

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
        val known = ModelCatalog.models.firstOrNull { it.fileName == modelFile.name }
        if (known != null && modelFile.length() != known.sizeBytes) {
            isLoaded = false
            return@withContext false
        }
        val cores = Runtime.getRuntime().availableProcessors()
        val threads = minOf(4, cores - 1).coerceAtLeast(1)
        // Calea pleacă ca octeți UTF-8 standard, nu UTF-8 modificat JNI.
        val loadedSession = nativeLoad(
            modelFile.absolutePath.toByteArray(Charsets.UTF_8), threads
        )
        session = loadedSession
        isLoaded = loadedSession > 0
        isLoaded
    }

    /**
     * Generează răspunsul pentru [prompt] (deja formatat ChatML),
     * emițând bucățile de text pe măsură ce apar.
     * Aruncă [IllegalStateException] dacă modelul nu e încărcat sau
     * generarea eșuează nativ. Anularea colectării oprește generarea.
     */
    fun generate(
        prompt: String,
        maxTokens: Int = ResponseLength.default.maxTokens
    ): Flow<String> = callbackFlow {
        check(isLoaded) { "Modelul nu este încărcat." }
        require(prompt.isNotBlank()) { "Promptul este gol." }
        val job = launch(Dispatchers.Default) {
            // Obiect explicit, nu lambda SAM: metoda onToken e garantat
            // vizibilă pentru GetMethodID din JNI.
            // Contoare atomice: callback-ul rulează pe firul nativ,
            // watchdog-ul pe alt fir — variabile simple ar putea fi
            // citite stale și ar opri o generare legitimă.
            val chunks = AtomicInteger(0)
            val chars = AtomicInteger(0)
            val timedOut = AtomicBoolean(false)
            // Timeout de diagnostic doar pentru primul fragment, prag
            // generos (vezi GenerationOutcome): generarea merge confirmat
            // pe telefon, nu oprim răspunsuri legitime lente.
            val watchdog = launch {
                delay(GenerationOutcome.FIRST_TOKEN_TIMEOUT_MS)
                if (chars.get() == 0) {
                    timedOut.set(true)
                    android.util.Log.e("CodeLlmPro", "Timeout: niciun token în 180 s")
                    nativeStop()
                }
            }
            val callback = object : TokenCallback {
                override fun onToken(text: String) {
                    chunks.incrementAndGet()
                    chars.addAndGet(text.length)
                    trySend(text)
                }
            }
            val result = nativeGenerate(
                prompt.toByteArray(Charsets.UTF_8), maxTokens, callback
            )
            watchdog.cancel()
            android.util.Log.i(
                "CodeLlmPro",
                "Generare Kotlin: rezultat=$result fragmente=${chunks.get()} " +
                    "caractere=${chars.get()} timeout=${timedOut.get()}"
            )
            if (GenerationOutcome.isTruncated(result) && chars.get() > 0) {
                // Trunchierea la plafon nu mai e silențioasă.
                trySend(GenerationOutcome.TRUNCATION_NOTE)
            }
            val error = GenerationOutcome.errorMessage(
                result, chars.get(), timedOut.get()
            )
            close(
                when {
                    error == null -> null
                    PromptBudget.isPromptTooLong(result) -> PromptTooLongException()
                    else -> IllegalStateException(error)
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
        nativeClose(session)
        session = -1L
    }

    /**
     * Închidere din afara unui scope de corutine (ex. onDispose, unde
     * scope-ul compoziției poate fi deja anulat). Oprește întâi generarea,
     * apoi eliberează nativ pe un fir separat.
     */
    fun dispose() {
        isLoaded = false
        nativeStop()
        val closingSession = session
        session = -1L
        Thread { nativeClose(closingSession) }.apply { isDaemon = true }.start()
    }

    // Octeți UTF-8 standard peste JNI (diacritice + emoji 4-octeți intacți).
    private external fun nativeLoad(modelPath: ByteArray, nThreads: Int): Long
    private external fun nativeGenerate(
        prompt: ByteArray, maxTokens: Int, callback: TokenCallback
    ): Int
    private external fun nativeStop()
    private external fun nativeClose(session: Long)

    companion object {
        init {
            System.loadLibrary("codellm")
        }

        /** Vezi [ChatMlPrompt.build]. */
        fun buildChatMlPrompt(
            history: List<Pair<Boolean, String>>,
            modelName: String = ModelCatalog.defaultModel.shortName
        ): String = ChatMlPrompt.build(history, modelName)
    }
}
