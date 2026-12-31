package ro.codellm.pro

/**
 * Construirea promptului ChatML (formatul Qwen2.5-Coder).
 *
 * Obiect separat de [LlamaEngine] intenționat: nu încarcă biblioteca
 * nativă, deci poate fi testat pe JVM, fără dispozitiv.
 * Testele de aici verifică doar formatarea promptului, NU inferența.
 */
object ChatMlPrompt {

    const val SYSTEM_PROMPT =
        "Ești CODE LLM PRO, un asistent de programare care rulează offline " +
            "pe telefon. Răspunde în limba română, clar și concis. " +
            "Ești specializat în Kotlin, Jetpack Compose, Android și Rust. " +
            "Dă exemple de cod corecte, în blocuri de cod, și explică pe scurt " +
            "de ce funcționează. Dacă nu ești sigur, spune-o cinstit."

    /** Limite prudente pentru contextul nativ de 2048 de tokeni. */
    const val MAX_HISTORY_MESSAGES = 8
    const val MAX_HISTORY_CHARS = 6_000

    /**
     * [history] conține perechi (esteUtilizator, text), ultima fiind
     * întrebarea curentă. Se păstrează ultimele mesaje, iar dacă istoricul
     * e prea lung în caractere, mesajele vechi se taie întâi — întrebarea
     * curentă nu se taie niciodată.
     */
    fun build(history: List<Pair<Boolean, String>>): String {
        var recent = history.takeLast(MAX_HISTORY_MESSAGES)
        while (recent.size > 1 &&
            recent.sumOf { it.second.length } > MAX_HISTORY_CHARS
        ) {
            recent = recent.drop(1)
        }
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
