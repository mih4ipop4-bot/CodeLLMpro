package ro.codellm.pro

import java.io.File

data class Conversation(
    val id: String,
    var title: String,
    val messages: MutableList<ChatMessage>,
    var updatedAt: Long
)

/** Serializare JSON manuală, fără dependențe noi. */
object ChatHistoryCodec {
    fun encode(conversations: List<Conversation>): String = buildString {
        append('[')
        conversations.forEachIndexed { i, c ->
            if (i > 0) append(',')
            append("{\"id\":").append(quote(c.id))
            append(",\"title\":").append(quote(c.title))
            append(",\"updatedAt\":").append(c.updatedAt)
            append(",\"messages\":[")
            c.messages.forEachIndexed { j, m ->
                if (j > 0) append(',')
                append("{\"fromUser\":").append(m.fromUser)
                append(",\"text\":").append(quote(m.text)).append('}')
            }
            append("]}")
        }
        append(']')
    }

    fun decode(json: String): List<Conversation> {
        val p = Parser(json)
        val result = mutableListOf<Conversation>()
        p.expect('[')
        if (!p.consume(']')) {
            while (true) {
                result.add(parseConversation(p))
                if (p.consume(']')) break
                p.expect(',')
            }
        }
        return result
    }

    private fun parseConversation(p: Parser): Conversation {
        var id = ""; var title = ""; var updatedAt = 0L
        val messages = mutableListOf<ChatMessage>()
        p.expect('{')
        if (!p.consume('}')) {
            while (true) {
                when (p.string()) {
                    "id" -> { p.expect(':'); id = p.string() }
                    "title" -> { p.expect(':'); title = p.string() }
                    "updatedAt" -> { p.expect(':'); updatedAt = p.number() }
                    "messages" -> {
                        p.expect(':'); p.expect('[')
                        if (!p.consume(']')) {
                            while (true) {
                                messages.add(parseMessage(p))
                                if (p.consume(']')) break
                                p.expect(',')
                            }
                        }
                    }
                    else -> { p.expect(':'); p.skipValue() }
                }
                if (p.consume('}')) break
                p.expect(',')
            }
        }
        return Conversation(id, title, messages, updatedAt)
    }

    private fun parseMessage(p: Parser): ChatMessage {
        var fromUser = false; var text = ""
        p.expect('{')
        if (!p.consume('}')) {
            while (true) {
                when (p.string()) {
                    "fromUser" -> { p.expect(':'); fromUser = p.boolean() }
                    "text" -> { p.expect(':'); text = p.string() }
                    else -> { p.expect(':'); p.skipValue() }
                }
                if (p.consume('}')) break
                p.expect(',')
            }
        }
        return ChatMessage(fromUser, text)
    }

    private fun quote(s: String): String = buildString {
        append('"')
        for (ch in s) when (ch) {
            '"' -> append("\\\""); '\\' -> append("\\\\")
            '\n' -> append("\\n"); '\r' -> append("\\r"); '\t' -> append("\\t")
            else -> if (ch.code < 0x20) append("\\u%04x".format(ch.code)) else append(ch)
        }
        append('"')
    }

    private class Parser(private val s: String) {
        private var i = 0
        private fun ws() { while (i < s.length && s[i].isWhitespace()) i++ }
        fun expect(c: Char) { ws(); require(i < s.length && s[i] == c) { "JSON invalid la $i" }; i++ }
        fun consume(c: Char): Boolean { ws(); return if (i < s.length && s[i] == c) { i++; true } else false }
        fun string(): String {
            ws(); expect('"'); val sb = StringBuilder()
            while (i < s.length) {
                val ch = s[i++]
                when (ch) {
                    '"' -> return sb.toString()
                    '\\' -> when (val e = s[i++]) {
                        '"' -> sb.append('"'); '\\' -> sb.append('\\'); '/' -> sb.append('/')
                        'n' -> sb.append('\n'); 'r' -> sb.append('\r'); 't' -> sb.append('\t')
                        'b' -> sb.append('\b'); 'f' -> sb.append('\u000C')
                        'u' -> { sb.append(s.substring(i, i + 4).toInt(16).toChar()); i += 4 }
                        else -> sb.append(e)
                    }
                    else -> sb.append(ch)
                }
            }
            error("Șir JSON neterminat")
        }
        fun number(): Long { ws(); val start = i; while (i < s.length && (s[i].isDigit() || s[i] == '-')) i++; return s.substring(start, i).toLong() }
        fun boolean(): Boolean { ws(); return if (s.startsWith("true", i)) { i += 4; true } else { i += 5; false } }
        fun skipValue() {
            ws(); when {
                i < s.length && s[i] == '"' -> string()
                i < s.length && (s[i] == '{' || s[i] == '[') -> {
                    var depth = 0
                    while (i < s.length) { val c = s[i++]; if (c == '{' || c == '[') depth++; if (c == '}' || c == ']') { depth--; if (depth == 0) break } }
                }
                else -> while (i < s.length && s[i] !in ",}]") i++
            }
        }
    }
}

class ChatHistoryStore(private val file: File) {
    fun load(): MutableList<Conversation> = try {
        if (file.exists()) ChatHistoryCodec.decode(file.readText()).toMutableList()
        else mutableListOf()
    } catch (e: Exception) { mutableListOf() }

    fun save(conversations: List<Conversation>) {
        try { file.writeText(ChatHistoryCodec.encode(conversations)) } catch (_: Exception) {}
    }
}

fun conversationTitle(messages: List<ChatMessage>): String {
    val first = messages.firstOrNull { it.fromUser }?.text?.trim().orEmpty()
    if (first.isEmpty()) return "Conversație nouă"
    val oneLine = first.replace(Regex("\\s+"), " ")
    return if (oneLine.length <= 42) oneLine else oneLine.take(42).trimEnd() + "…"
}
