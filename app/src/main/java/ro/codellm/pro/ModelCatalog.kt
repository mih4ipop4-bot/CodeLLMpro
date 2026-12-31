package ro.codellm.pro

/**
 * Catalogul de modele descărcabile (Etapa 5 — selector de modele).
 *
 * Doar modele cu fișier GGUF oficial, descărcabil fără cont/token,
 * cu mărime exactă și SHA-256 verificate prin API-ul Hugging Face
 * (blobs) și cereri HEAD la 31 decembrie 2026.
 *
 * Excluse intenționat din catalogul descărcabil (rămân candidați în
 * docs/MODELE-TELEFON.md):
 * - Gemma 3 4B IT QAT q4_0 (google/gemma-3-4b-it-qat-q4_0-gguf):
 *   repo oficial gated — descărcarea răspunde 401 fără acceptarea
 *   licenței și token Hugging Face.
 * - Llama 3.2 3B Instruct: repo-ul oficial meta-llama e gated și nu
 *   publică GGUF; variantele GGUF publice sunt neoficiale.
 */
data class ModelInfo(
    val id: String,
    val displayName: String,
    /** Nume scurt pentru header și identitatea din system prompt. */
    val shortName: String,
    val description: String,
    val fileName: String,
    val url: String,
    val sizeBytes: Long,
    val sha256: String,
    /** RAM total recomandat al telefonului, în GB. */
    val recommendedRamGb: Int,
    val license: String
) {
    val sizeGb: Double get() = sizeBytes / 1_000_000_000.0
}

object ModelCatalog {

    const val DEFAULT_MODEL_ID = "qwen2.5-coder-1.5b"

    val models: List<ModelInfo> = listOf(
        ModelInfo(
            id = "qwen2.5-coder-0.5b",
            displayName = "Qwen2.5-Coder 0.5B Instruct (Q4_K_M)",
            shortName = "Qwen2.5-Coder 0.5B",
            description = "Cel mai mic și rapid. Bun pentru telefoane slabe " +
                "și întrebări simple de cod; calitate sub modelele mai mari.",
            fileName = "qwen2.5-coder-0.5b-instruct-q4_k_m.gguf",
            url = "https://huggingface.co/Qwen/Qwen2.5-Coder-0.5B-Instruct-GGUF" +
                "/resolve/main/qwen2.5-coder-0.5b-instruct-q4_k_m.gguf",
            sizeBytes = 491_400_064L,
            sha256 = "1d9614638d18024d0fbb36575a15f1302a3adf044df10345688ec4f6e1c4ff32",
            recommendedRamGb = 3,
            license = "Apache-2.0"
        ),
        ModelInfo(
            id = DEFAULT_MODEL_ID,
            displayName = "Qwen2.5-Coder 1.5B Instruct (Q4_K_M)",
            shortName = "Qwen2.5-Coder 1.5B",
            description = "Modelul implicit, validat pe telefon. Echilibru bun " +
                "între calitate de coding, viteză și memorie.",
            // Numele fișierului e cel din etapa 1: modelul deja descărcat
            // pe telefon e recunoscut fără redesărcare.
            fileName = "qwen2.5-coder-1.5b-instruct-q4_k_m.gguf",
            url = "https://huggingface.co/Qwen/Qwen2.5-Coder-1.5B-Instruct-GGUF" +
                "/resolve/main/qwen2.5-coder-1.5b-instruct-q4_k_m.gguf",
            sizeBytes = 1_117_320_768L,
            sha256 = "cc324af070c2ecbfd324a30884d2f951a7ff756aba85cb811a6ec436933bb046",
            recommendedRamGb = 4,
            license = "Apache-2.0"
        ),
        ModelInfo(
            id = "qwen2.5-coder-3b",
            displayName = "Qwen2.5-Coder 3B Instruct (Q4_K_M)",
            shortName = "Qwen2.5-Coder 3B",
            description = "Coding vizibil mai bun decât 1.5B. Cere telefon " +
                "puternic; generarea e mai lentă și consumă mai multă RAM.",
            fileName = "qwen2.5-coder-3b-instruct-q4_k_m.gguf",
            url = "https://huggingface.co/Qwen/Qwen2.5-Coder-3B-Instruct-GGUF" +
                "/resolve/main/qwen2.5-coder-3b-instruct-q4_k_m.gguf",
            sizeBytes = 2_104_932_800L,
            sha256 = "724fb256bec1ff062b2f65e4569e871ad2e95ab2a3989723d1769c54294730b7",
            recommendedRamGb = 6,
            license = "Apache-2.0"
        )
    )

    val defaultModel: ModelInfo get() = byId(DEFAULT_MODEL_ID) ?: models[1]

    fun byId(id: String?): ModelInfo? = models.firstOrNull { it.id == id }

    /** Modelul salvat, sau implicitul dacă id-ul lipsește/e necunoscut. */
    fun resolve(id: String?): ModelInfo = byId(id) ?: defaultModel

    /**
     * Avertizare RAM: modelul cere mai multă memorie decât are telefonul
     * în total. [totalRamBytes] vine din ActivityManager.MemoryInfo.
     * Necunoscut (<= 0) înseamnă fără avertizare, nu blocare.
     */
    fun exceedsDeviceRam(model: ModelInfo, totalRamBytes: Long): Boolean {
        if (totalRamBytes <= 0) return false
        val totalGb = totalRamBytes / 1_000_000_000.0
        return totalGb < model.recommendedRamGb
    }
}
