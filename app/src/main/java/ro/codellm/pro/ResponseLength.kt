package ro.codellm.pro

/**
 * Lungimea maximă a răspunsului, aleasă de utilizator în Setări.
 *
 * Modelul 3B pornește greu dar scrie lung (confirmat pe telefon), deci
 * limita e configurabilă: Scurt pentru răspunsuri rapide, Normal
 * (implicitul istoric), Lung pentru cod extins — întotdeauna plafonat
 * de contextul de 2048 minus promptul, în codul nativ.
 */
enum class ResponseLength(val id: String, val label: String, val maxTokens: Int) {
    SHORT("short", "Scurt", 192),
    NORMAL("normal", "Normal", 512),
    LONG("long", "Lung", 1024);

    companion object {
        val default: ResponseLength = NORMAL

        /** Rezolvă id-ul salvat; necunoscut/lipsă → implicitul Normal. */
        fun resolve(id: String?): ResponseLength =
            entries.firstOrNull { it.id == id } ?: default

        /**
         * Plafonul efectiv de generare: minimul dintre limita aleasă și
         * spațiul rămas în context după prompt (minus 1 pentru siguranță),
         * niciodată negativ. Aceeași formulă ca în codul nativ.
         */
        fun effectiveMaxTokens(
            length: ResponseLength,
            promptTokens: Int,
            contextSize: Int = CONTEXT_SIZE
        ): Int = minOf(length.maxTokens, contextSize - promptTokens - 1)
            .coerceAtLeast(0)

        const val CONTEXT_SIZE = 2048
    }
}
