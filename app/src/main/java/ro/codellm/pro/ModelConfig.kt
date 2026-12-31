package ro.codellm.pro

/**
 * Configurația modelului descărcat la prima pornire.
 *
 * Model: Qwen2.5-Coder-1.5B-Instruct, cuantizare GGUF Q4_K_M,
 * din repo-ul oficial Qwen de pe Hugging Face (licență Apache-2.0).
 * URL verificat la 31 decembrie 2026 (HTTP 200, mărime exactă mai jos).
 */
object ModelConfig {
    const val MODEL_NAME = "Qwen2.5-Coder 1.5B Instruct (Q4_K_M)"
    const val MODEL_FILE_NAME = "qwen2.5-coder-1.5b-instruct-q4_k_m.gguf"
    const val MODEL_URL =
        "https://huggingface.co/Qwen/Qwen2.5-Coder-1.5B-Instruct-GGUF/resolve/main/" +
            "qwen2.5-coder-1.5b-instruct-q4_k_m.gguf"

    /** Mărimea exactă a fișierului, în bytes (verificată prin HEAD request). */
    const val MODEL_SIZE_BYTES = 1_117_320_768L

    /** SHA-256 așteptat al fișierului (din manifestul Hugging Face). */
    const val MODEL_SHA256 =
        "cc324af070c2ecbfd324a30884d2f951a7ff756aba85cb811a6ec436933bb046"
}
