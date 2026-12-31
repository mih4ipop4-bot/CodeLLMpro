package ro.codellm.pro

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Teste JVM pentru formatarea promptului ChatML.
 * NU testează inferența llama.cpp — aceea se validează doar pe telefon
 * (vezi docs/TESTARE-ETAPA2.md).
 */
class ChatMlPromptTest {

    @Test
    fun promptHasSystemUserAndAssistantTurns() {
        val prompt = ChatMlPrompt.build(listOf(true to "Salut"))
        assertTrue(prompt.startsWith("<|im_start|>system\n"))
        assertTrue(prompt.contains("<|im_start|>user\nSalut<|im_end|>\n"))
        assertTrue(prompt.endsWith("<|im_start|>assistant\n"))
    }

    @Test
    fun emptyHistoryStillProducesValidPrompt() {
        val prompt = ChatMlPrompt.build(emptyList())
        assertTrue(prompt.contains(ChatMlPrompt.SYSTEM_PROMPT))
        assertTrue(prompt.endsWith("<|im_start|>assistant\n"))
    }

    @Test
    fun historyIsCappedToLastMessages() {
        val history = (1..20).map { true to "mesaj $it" }
        val prompt = ChatMlPrompt.build(history)
        assertEquals(
            ChatMlPrompt.MAX_HISTORY_MESSAGES,
            prompt.split("<|im_start|>user").size - 1
        )
        assertTrue(prompt.contains("mesaj 20"))
    }

    @Test
    fun longHistoryDropsOldestButKeepsCurrentQuestion() {
        val long = "x".repeat(4_000)
        val history = listOf(true to long, false to long, true to "întrebarea curentă")
        val prompt = ChatMlPrompt.build(history)
        assertTrue(prompt.contains("întrebarea curentă"))
        assertTrue(prompt.length < long.length * 2)
    }
}
