package ro.codellm.pro

import org.junit.Assert.assertEquals
import org.junit.Test

class ChatHistoryTest {
    @Test fun roundTripWithDiacriticsQuotesAndCode() {
        val conversations = listOf(
            Conversation(
                id = "1", title = "Întrebare \"grea\"",
                messages = mutableListOf(
                    ChatMessage(true, "Scrie cod:\n```kotlin\nval x = \"ăîșț\"\n```"),
                    ChatMessage(false, "Gata \\ complet")
                ),
                updatedAt = 123L
            )
        )
        val decoded = ChatHistoryCodec.decode(ChatHistoryCodec.encode(conversations))
        assertEquals(1, decoded.size)
        assertEquals("Întrebare \"grea\"", decoded[0].title)
        assertEquals(123L, decoded[0].updatedAt)
        assertEquals(conversations[0].messages, decoded[0].messages)
    }

    @Test fun emptyHistory() {
        assertEquals(emptyList<Conversation>(), ChatHistoryCodec.decode("[]"))
    }

    @Test fun titleFromFirstQuestion() {
        assertEquals(
            "Scrie o funcție Kotlin",
            conversationTitle(listOf(ChatMessage(false, "Salut"), ChatMessage(true, "Scrie o funcție Kotlin")))
        )
        assertEquals("Conversație nouă", conversationTitle(listOf(ChatMessage(false, "Salut"))))
    }
}
