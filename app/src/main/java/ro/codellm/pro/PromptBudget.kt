package ro.codellm.pro

/**
 * Bugetul de tokeni al contextului nativ (2048).
 *
 * Limitele de caractere din [ChatMlPrompt] sunt doar o primă plasă:
 * NU garantează limita de tokeni (codul dens poate depăși 2048 tokeni
 * sub plafonul de caractere). Garanția reală e în nativ: după
 * tokenizare, promptul peste buget primește codul distinct
 * [NATIVE_PROMPT_TOO_LONG], fără decode și fără crash, iar UI-ul
 * afișează [TOO_LONG_MESSAGE]. Obiect pur JVM, testabil fără dispozitiv;
 * testele verifică maparea codurilor, NU inferența.
 */
object PromptBudget {
    const val CONTEXT_TOKENS = 2048
    const val MIN_GENERATION_RESERVE = 64
    const val MAX_PROMPT_TOKENS = CONTEXT_TOKENS - MIN_GENERATION_RESERVE

    /** Codul distinct returnat de nativeGenerate pentru prompt peste buget. */
    const val NATIVE_PROMPT_TOO_LONG = -2

    const val TOO_LONG_MESSAGE =
        "Întrebarea e prea lungă pentru contextul de 2048 tokeni — " +
            "scurtează codul lipit sau începe o conversație nouă."

    fun isPromptTooLong(nativeResult: Int): Boolean =
        nativeResult == NATIVE_PROMPT_TOO_LONG
}

/** Promptul depășește bugetul de tokeni; conversația rămâne intactă. */
class PromptTooLongException : IllegalStateException(PromptBudget.TOO_LONG_MESSAGE)
