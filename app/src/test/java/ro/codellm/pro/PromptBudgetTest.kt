package ro.codellm.pro

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Teste JVM pentru bugetul de tokeni și maparea codului nativ distinct.
 * NU testează tokenizarea/inferența reală — aceea se validează doar pe
 * telefon (vezi docs/TESTARE-ETAPA2.md). Limitele de caractere din
 * ChatMlPrompt nu garantează singure limita de 2048 tokeni; garanția e
 * verificarea nativă după tokenizare, cu codul -2.
 */
class PromptBudgetTest {

    @Test
    fun budgetLeavesGenerationReserve() {
        assertEquals(2048, PromptBudget.CONTEXT_TOKENS)
        assertEquals(
            PromptBudget.CONTEXT_TOKENS - PromptBudget.MIN_GENERATION_RESERVE,
            PromptBudget.MAX_PROMPT_TOKENS
        )
        assertTrue(PromptBudget.MAX_PROMPT_TOKENS < PromptBudget.CONTEXT_TOKENS)
    }

    @Test
    fun onlyDistinctNativeCodeMeansTooLong() {
        assertTrue(PromptBudget.isPromptTooLong(-2))
        assertFalse(PromptBudget.isPromptTooLong(0))   // încheiat normal
        assertFalse(PromptBudget.isPromptTooLong(1))   // oprit de utilizator
        assertFalse(PromptBudget.isPromptTooLong(-1))  // eroare generică
    }

    @Test
    fun tooLongMessageIsClearRomanian() {
        val message = PromptTooLongException().message.orEmpty()
        assertTrue(message.contains("2048 tokeni"))
        assertTrue(message.contains("scurtează codul lipit"))
        assertTrue(message.contains("conversație nouă"))
    }
}
