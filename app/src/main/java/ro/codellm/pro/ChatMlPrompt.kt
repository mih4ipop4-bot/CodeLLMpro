package ro.codellm.pro

/**
 * Construirea promptului ChatML (formatul Qwen2.5-Coder).
 *
 * Obiect separat de [LlamaEngine] intenționat: nu încarcă biblioteca
 * nativă, deci poate fi testat pe JVM, fără dispozitiv.
 * Testele de aici verifică doar formatarea promptului, NU inferența.
 */
object ChatMlPrompt {

    /** Identitatea se adaptează modelului activ din selector. */
    fun systemPrompt(modelName: String): String =
        "Ești CODE LLM PRO, un asistent de coding offline care rulează local " +
            "pe telefon, cu modelul $modelName prin llama.cpp. " +
            "Dacă ești întrebat ce model ești, răspunde exact asta. " +
            "Răspunde în limba română, clar și concis. " +
            "Ești specializat în Kotlin, Jetpack Compose, Android și Rust. " +
            "Când ți se cere cod, dă cod corect și complet, în blocuri de cod, " +
            "și explică pe scurt de ce funcționează. " +
            "Nu inventa biblioteci sau funcții care nu există. " +
            "Dacă nu ești sigur, spune-o cinstit."

    val SYSTEM_PROMPT: String get() = systemPrompt(ModelCatalog.defaultModel.shortName)

    /** Limite prudente pentru contextul nativ de 2048 de tokeni. */
    const val MAX_HISTORY_MESSAGES = 8
    const val MAX_HISTORY_CHARS = 6_000

    /**
     * Plafon pentru întrebarea curentă: peste el, mijlocul se trunchiază
     * controlat (cap + coadă păstrate), ca promptul să încapă în contextul
     * nativ de 2048 de tokeni fără crash și fără eroare de „prea lung”.
     */
    const val MAX_CURRENT_CHARS = 4_000
    const val TRUNCATION_MARKER = "\n…[trunchiat: fragment prea lung]…\n"

    /**
     * [history] conține perechi (esteUtilizator, text), ultima fiind
     * întrebarea curentă. Se păstrează ultimele mesaje, iar dacă istoricul
     * e prea lung în caractere, mesajele vechi se taie întâi. Întrebarea
     * curentă se păstrează; doar dacă singură depășește [MAX_CURRENT_CHARS]
     * i se trunchiază mijlocul, cu marcaj explicit.
     */
    fun build(
        history: List<Pair<Boolean, String>>,
        modelName: String = ModelCatalog.defaultModel.shortName
    ): String {
        val bounded = history.mapIndexed { index, (fromUser, text) ->
            if (index == history.lastIndex) fromUser to truncateCurrent(text)
            else fromUser to text
        }
        var recent = bounded.takeLast(MAX_HISTORY_MESSAGES)
        while (recent.size > 1 &&
            recent.sumOf { it.second.length } > MAX_HISTORY_CHARS
        ) {
            recent = recent.drop(1)
        }
        return buildString {
            append("<|im_start|>system\n")
            append(systemPrompt(modelName))
            append("<|im_end|>\n")
            for ((fromUser, text) in recent) {
                append(if (fromUser) "<|im_start|>user\n" else "<|im_start|>assistant\n")
                append(text.trim())
                append("<|im_end|>\n")
            }
            append("<|im_start|>assistant\n")
        }
    }

    /** Cap + coadă păstrate, mijloc înlocuit cu [TRUNCATION_MARKER]. */
    fun truncateCurrent(text: String): String {
        val trimmed = text.trim()
        if (trimmed.length <= MAX_CURRENT_CHARS) return trimmed
        val keep = MAX_CURRENT_CHARS - TRUNCATION_MARKER.length
        val head = keep * 2 / 3
        val tail = keep - head
        return trimmed.take(head) + TRUNCATION_MARKER + trimmed.takeLast(tail)
    }
}
