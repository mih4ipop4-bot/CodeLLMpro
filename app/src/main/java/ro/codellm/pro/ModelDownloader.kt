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
 * Descarcă modele GGUF din catalog în stocarea internă a aplicației,
 * câte un fișier separat per model.
 *
 * - Descărcare în fișier temporar (.part), cu reluare simplă prin HTTP Range
 *   dacă descărcarea a fost întreruptă.
 * - La final verifică mărimea exactă și SHA-256; doar atunci redenumește
 *   fișierul temporar în fișierul final al modelului.
 */
class ModelDownloader(context: Context) {

    private val modelsDir = File(context.filesDir, "models").apply { mkdirs() }

    // Compatibilitate etapa 1: modelul implicit, același fișier ca înainte,
    // deci descărcarea existentă pe telefon e recunoscută fără redesărcare.
    val modelFile: File get() = modelFile(ModelCatalog.defaultModel)
    fun isModelReady(): Boolean = isReady(ModelCatalog.defaultModel)
    suspend fun download(onState: (DownloadState) -> Unit) =
        download(ModelCatalog.defaultModel, onState)

    fun modelFile(model: ModelInfo): File = File(modelsDir, model.fileName)
    private fun partFile(model: ModelInfo): File =
        File(modelsDir, model.fileName + ".part")

    /** Gata de folosit doar dacă fișierul final există și are mărimea corectă. */
    fun isReady(model: ModelInfo): Boolean {
        val file = modelFile(model)
        return file.exists() && file.length() == model.sizeBytes
    }

    /** Șterge modelul descărcat și eventuala descărcare parțială. */
    fun delete(model: ModelInfo): Boolean {
        val deletedFinal = modelFile(model).let { !it.exists() || it.delete() }
        val deletedPart = partFile(model).let { !it.exists() || it.delete() }
        return deletedFinal && deletedPart
    }

    suspend fun download(model: ModelInfo, onState: (DownloadState) -> Unit) {
        withContext(Dispatchers.IO) {
            try {
                if (isReady(model)) {
                    onState(DownloadState.Done)
                    return@withContext
                }
                downloadToPartFile(model, onState)
                onState(DownloadState.Verifying)
                verifyPartFile(model)
                if (!partFile(model).renameTo(modelFile(model))) {
                    error("Nu am putut redenumi fișierul descărcat.")
                }
                onState(DownloadState.Done)
            } catch (e: Exception) {
                onState(DownloadState.Failed(e.message ?: "Eroare necunoscută la descărcare."))
            }
        }
    }

    private suspend fun downloadToPartFile(
        model: ModelInfo,
        onState: (DownloadState) -> Unit
    ) {
        val partFile = partFile(model)
        val existing = if (partFile.exists()) partFile.length() else 0L
        if (existing == model.sizeBytes) return
        if (existing > model.sizeBytes) partFile.delete()

        val connection = (URL(model.url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 30_000
            readTimeout = 60_000
            instanceFollowRedirects = true
            if (existing > 0) setRequestProperty("Range", "bytes=$existing-")
        }
        try {
            val append = existing > 0 && connection.responseCode == HttpURLConnection.HTTP_PARTIAL
            if (!append && connection.responseCode != HttpURLConnection.HTTP_OK) {
                error("Serverul a răspuns cu codul ${connection.responseCode}.")
            }
            var downloaded = if (append) existing else 0L
            connection.inputStream.use { input ->
                FileOutputStream(partFile, append).use { output ->
                    val buffer = ByteArray(256 * 1024)
                    var lastReport = 0L
                    while (true) {
                        coroutineContext.ensureActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        if (downloaded - lastReport >= 4 * 1024 * 1024) {
                            lastReport = downloaded
                            onState(DownloadState.Downloading(downloaded, model.sizeBytes))
                        }
                    }
                }
            }
            onState(DownloadState.Downloading(downloaded, model.sizeBytes))
        } finally {
            connection.disconnect()
        }
    }

    private fun verifyPartFile(model: ModelInfo) {
        val partFile = partFile(model)
        check(partFile.length() == model.sizeBytes) {
            "Mărime incorectă: ${partFile.length()} bytes, așteptat ${model.sizeBytes}."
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
        check(sha256 == model.sha256) {
            "SHA-256 nu corespunde; fișierul descărcat e corupt. Șterge și reîncearcă."
        }
    }
}
