package ro.codellm.pro

/**
 * Interpretarea codului returnat de nativeGenerate (audit stabilitate).
 * Obiect pur JVM, testabil fără dispozitiv; testele verifică maparea,
 * NU inferența.
 *
 * Coduri native: 0 = EOS (încheiere normală), 3 = limită de generare/
 * context atinsă (răspuns posibil trunchiat), 1 = oprit (utilizator
 * sau watchdog), 2 = 0 tokeni (EOG imediat), -2 = prompt peste buget,
 * alte valori negative = eroare.
 */
object GenerationOutcome {

    const val NATIVE_OK = 0
    const val NATIVE_STOPPED = 1
    const val NATIVE_ZERO_TOKENS = 2
    const val NATIVE_LIMIT_REACHED = 3

    /**
     * Timeout de diagnostic pentru primul fragment. Generarea funcționează
     * confirmat pe telefon; 60 s putea opri răspunsuri legitime pe
     * telefoane slabe sau la prompturi lungi (procesarea promptului
     * precede primul token), deci pragul e 180 s și se aplică doar
     * dacă nu a venit niciun caracter.
     */
    const val FIRST_TOKEN_TIMEOUT_MS = 180_000L

    const val TRUNCATION_NOTE =
        "\n\n[Răspuns oprit la limita de generare/context — " +
            "cere continuarea dacă ai nevoie de restul.]"

    /** true dacă răspunsul a fost tăiat de plafonul de tokeni/context. */
    fun isTruncated(nativeResult: Int): Boolean =
        nativeResult == NATIVE_LIMIT_REACHED

    /**
     * Mesajul de eroare pentru UI, sau null dacă generarea s-a încheiat
     * acceptabil (EOS, limită atinsă cu text, sau STOP al utilizatorului
     * — inclusiv înainte de primul token, caz în care UI-ul afișează
     * „(generare oprită)", nu o eroare de timeout).
     */
    fun errorMessage(nativeResult: Int, chars: Int, timedOut: Boolean): String? = when {
        PromptBudget.isPromptTooLong(nativeResult) -> PromptBudget.TOO_LONG_MESSAGE
        nativeResult == NATIVE_ZERO_TOKENS || (nativeResult == NATIVE_OK && chars == 0) ->
            "Modelul nu a generat text (0 tokeni). " +
                "Încearcă din nou; dacă se repetă, trimite logcat (tag CodeLlmPro)."
        nativeResult == NATIVE_STOPPED && chars == 0 && timedOut ->
            "Modelul nu a răspuns în 180 de secunde (primul token nu a venit). " +
                "Trimite logcat (tag CodeLlmPro) pentru diagnostic."
        nativeResult < 0 -> "Generarea a eșuat în motorul llama.cpp."
        else -> null
    }
}
