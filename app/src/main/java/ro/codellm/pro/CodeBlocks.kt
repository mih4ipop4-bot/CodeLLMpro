package ro.codellm.pro

sealed interface MessageSegment {
    data class Text(val text: String) : MessageSegment
    data class Code(val language: String, val code: String) : MessageSegment
}

object CodeBlockParser {
    fun parse(text: String): List<MessageSegment> {
        val segments = mutableListOf<MessageSegment>()
        var index = 0
        while (index < text.length) {
            val start = text.indexOf("```", index)
            if (start < 0) {
                addText(segments, text.substring(index)); break
            }
            addText(segments, text.substring(index, start))
            val lineEnd = text.indexOf('\n', start)
            if (lineEnd < 0) {
                // Bloc neterminat (streaming): afișează restul ca text.
                addText(segments, text.substring(start)); break
            }
            val language = text.substring(start + 3, lineEnd).trim()
                .ifEmpty { "cod" }
            val end = text.indexOf("```", lineEnd + 1)
            if (end < 0) {
                // În timpul streaming-ului blocul e încă deschis:
                // îl randăm deja ca bloc de cod, fără marcajul de deschidere.
                segments.add(MessageSegment.Code(language, text.substring(lineEnd + 1).trimEnd('\n')))
                break
            }
            segments.add(
                MessageSegment.Code(language, text.substring(lineEnd + 1, end).trimEnd('\n'))
            )
            index = end + 3
            if (index < text.length && text[index] == '\n') index++
        }
        return segments.ifEmpty { listOf(MessageSegment.Text(text)) }
    }

    private fun addText(segments: MutableList<MessageSegment>, text: String) {
        val trimmed = text.trim('\n')
        if (trimmed.isNotBlank()) segments.add(MessageSegment.Text(trimmed))
    }
}

enum class CodeTokenKind { PLAIN, KEYWORD, STRING, COMMENT, NUMBER }
data class CodeToken(val text: String, val kind: CodeTokenKind)

/** Evidențiere sintactică simplă, suficientă pentru blocurile din chat. */
object CodeHighlighter {
    private val keywords = setOf(
        // Kotlin / Java / JS / TS
        "fun", "val", "var", "class", "object", "interface", "if", "else", "when",
        "for", "while", "return", "break", "continue", "import", "package", "public",
        "private", "protected", "static", "void", "int", "long", "boolean", "new",
        "this", "null", "true", "false", "try", "catch", "finally", "throw", "throws",
        "const", "let", "function", "async", "await", "export", "default", "extends",
        "data", "sealed", "companion", "override", "suspend", "in", "is", "as",
        // Python
        "def", "print", "None", "True", "False", "elif", "lambda", "with", "pass",
        "from", "yield", "raise", "global",
        // Bash / CSS / HTML
        "echo", "then", "fi", "do", "done", "case", "esac", "local", "readonly"
    )
    private val pattern = Regex(
        """(//[^\n]*|#[^\n]*|/\*[\s\S]*?\*/|<!--[\s\S]*?-->)|("(?:\\.|[^"\\])*"|'(?:\\.|[^'\\])*'|`(?:\\.|[^`\\])*`)|\b(\d+(?:\.\d+)?)\b|([A-Za-z_][A-Za-z0-9_]*)"""
    )

    fun tokenize(code: String, language: String): List<CodeToken> {
        val tokens = mutableListOf<CodeToken>()
        var last = 0
        for (match in pattern.findAll(code)) {
            if (match.range.first > last) {
                tokens.add(CodeToken(code.substring(last, match.range.first), CodeTokenKind.PLAIN))
            }
            val kind = when {
                match.groups[1] != null -> CodeTokenKind.COMMENT
                match.groups[2] != null -> CodeTokenKind.STRING
                match.groups[3] != null -> CodeTokenKind.NUMBER
                match.value in keywords -> CodeTokenKind.KEYWORD
                else -> CodeTokenKind.PLAIN
            }
            // În HTML/CSS, # nu e comentariu (id-uri, culori).
            val adjusted = if (kind == CodeTokenKind.COMMENT &&
                match.value.startsWith("#") &&
                language.lowercase() in setOf("html", "css", "kotlin", "java", "javascript", "js", "typescript", "ts")
            ) CodeTokenKind.PLAIN else kind
            tokens.add(CodeToken(match.value, adjusted))
            last = match.range.last + 1
        }
        if (last < code.length) tokens.add(CodeToken(code.substring(last), CodeTokenKind.PLAIN))
        return tokens
    }
}
