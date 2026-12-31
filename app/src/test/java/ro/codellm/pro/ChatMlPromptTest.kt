package ro.codellm.pro

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
    fun systemPromptStatesIdentityAndRules() {
        val system = ChatMlPrompt.SYSTEM_PROMPT
        assertTrue(system.contains("CODE LLM PRO"))
        assertTrue(system.contains("Qwen2.5-Coder 1.5B"))
        assertTrue(system.contains("llama.cpp"))
        assertTrue(system.contains("offline"))
        assertTrue(system.contains("Nu inventa biblioteci"))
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

    @Test
    fun hugeCurrentQuestionIsTruncatedKeepingHeadAndTail() {
        val huge = "START " + "x".repeat(20_000) + " FINAL"
        val prompt = ChatMlPrompt.build(listOf(true to huge))
        assertTrue(prompt.contains("START"))
        assertTrue(prompt.contains("FINAL"))
        assertTrue(prompt.contains(ChatMlPrompt.TRUNCATION_MARKER.trim()))
        assertTrue(prompt.length < ChatMlPrompt.MAX_CURRENT_CHARS + 1_000)
    }

    @Test
    fun romanianAndEmojiSurvivePromptBuilding() {
        val prompt = ChatMlPrompt.build(listOf(true to "Explică șțâî 😀 codul"))
        assertTrue(prompt.contains("Explică șțâî 😀 codul"))
    }

    @Test
    fun twentyMessageConversationKeepsCurrentQuestionBounded() {
        // Audit stabilitate: conversație lungă (20+ mesaje alternate).
        val history = (1..24).map { i -> (i % 2 == 1) to "mesajul $i " + "x".repeat(300) }
        val prompt = ChatMlPrompt.build(history)
        assertTrue(prompt.contains("mesajul 24"))
        assertFalse(prompt.contains("mesajul 1 "))
        val turns = prompt.split("<|im_start|>").size - 1
        // system + cel mult MAX_HISTORY_MESSAGES + assistant deschis
        assertTrue(turns <= ChatMlPrompt.MAX_HISTORY_MESSAGES + 2)
    }
}
