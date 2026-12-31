package ro.codellm.pro

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlin.coroutines.coroutineContext

/** Starea descărcării modelului, afișată în UI. */
sealed interface DownloadState {
    data object NotStarted : DownloadState
    data class Downloading(val downloadedBytes: Long, val totalBytes: Long) : DownloadState {
        val fraction: Float
            get() = if (totalBytes > 0) downloadedBytes.toFloat() / totalBytes else 0f
    }
    data object Verifying : DownloadState
    data object Done : DownloadState
    data class Failed(val message: String) : DownloadState
}

/**
 * Descarcă modelul GGUF în stocarea internă a aplicației.
 *
 * - Descărcare în fișier temporar (.part), cu reluare simplă prin HTTP Range.
 * - Verifică mărimea exactă și SHA-256 înainte de redenumire.
 * - Un fișier complet cu hash invalid este șters, pentru ca reîncercarea
 *   să nu reutilizeze permanent conținutul corupt.
 */
class ModelDownloader(context: Context) {

    private val modelsDir = File(context.filesDir, "models").apply { mkdirs() }
    val modelFile: File get() = File(modelsDir, ModelConfig.MODEL_FILE_NAME)
    private val partFile: File get() = File(modelsDir, ModelConfig.MODEL_FILE_NAME + ".part")

    fun isModelReady(): Boolean =
        modelFile.exists() && modelFile.length() == ModelConfig.MODEL_SIZE_BYTES

    suspend fun download(onState: (DownloadState) -> Unit) {
        withContext(Dispatchers.IO) {
            try {
                if (isModelReady()) {
                    onState(DownloadState.Done)
                    return@withContext
                }
                downloadToPartFile(onState)
                onState(DownloadState.Verifying)
                verifyPartFile()
                if (!partFile.renameTo(modelFile)) {
                    error("Nu am putut redenumi fișierul descărcat.")
                }
                onState(DownloadState.Done)
            } catch (e: Exception) {
                onState(DownloadState.Failed(e.message ?: "Eroare necunoscută la descărcare."))
            }
        }
    }

    private suspend fun downloadToPartFile(onState: (DownloadState) -> Unit) {
        val existing = if (partFile.exists()) partFile.length() else 0L
        if (existing == ModelConfig.MODEL_SIZE_BYTES) return
        if (existing > ModelConfig.MODEL_SIZE_BYTES) partFile.delete()

        val resumeFrom = if (existing > ModelConfig.MODEL_SIZE_BYTES) 0L else existing
        val connection = (URL(ModelConfig.MODEL_URL).openConnection() as HttpURLConnection).apply {
            connectTimeout = 30_000
            readTimeout = 60_000
            instanceFollowRedirects = true
            if (resumeFrom > 0) setRequestProperty("Range", "bytes=$resumeFrom-")
        }
        try {
            val response = connection.responseCode
            val append = resumeFrom > 0 && response == HttpURLConnection.HTTP_PARTIAL
            if (!append && response != HttpURLConnection.HTTP_OK) {
                error("Serverul a răspuns cu codul $response.")
            }
            // Dacă serverul ignoră Range, începe un fișier nou, nu adăuga
            // răspunsul complet peste fragmentul vechi.
            var downloaded = if (append) resumeFrom else 0L
            connection.inputStream.use { input ->
                FileOutputStream(partFile, append).use { output ->
                    val buffer = ByteArray(256 * 1024)
                    var lastReport = downloaded
                    while (true) {
                        coroutineContext.ensureActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        if (downloaded - lastReport >= 4 * 1024 * 1024) {
                            lastReport = downloaded
                            onState(DownloadState.Downloading(downloaded, ModelConfig.MODEL_SIZE_BYTES))
                        }
                    }
                }
            }
            onState(DownloadState.Downloading(downloaded, ModelConfig.MODEL_SIZE_BYTES))
        } finally {
            connection.disconnect()
        }
    }

    private fun verifyPartFile() {
        val actualSize = partFile.length()
        check(actualSize == ModelConfig.MODEL_SIZE_BYTES) {
            "Mărime incorectă: $actualSize bytes, așteptat ${ModelConfig.MODEL_SIZE_BYTES}."
        }
        val digest = MessageDigest.getInstance("SHA-256")
        partFile.inputStream().use { input ->
            val buffer = ByteArray(1024 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        val sha256 = digest.digest().joinToString("") { "%02x".format(it) }
        if (sha256 != ModelConfig.MODEL_SHA256) {
            // Fișierul are deja dimensiunea completă, deci nu mai poate fi
            // reparat prin Range-resume. Eliminăm doar acest fragment complet corupt.
            partFile.delete()
            error("SHA-256 nu corespunde; fișierul corupt a fost șters. Descarcă din nou.")
        }
    }
}
