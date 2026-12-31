package ro.codellm.pro

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Teste JVM pentru maparea codurilor native (audit stabilitate).
 * NU testează inferența — aceea se validează pe telefon.
 */
class GenerationOutcomeTest {

    @Test
    fun eosWithTextIsSuccess() {
        assertNull(GenerationOutcome.errorMessage(0, chars = 120, timedOut = false))
        assertFalse(GenerationOutcome.isTruncated(0))
    }

    @Test
    fun limitReachedIsTruncationNotError() {
        assertTrue(GenerationOutcome.isTruncated(3))
        assertNull(GenerationOutcome.errorMessage(3, chars = 2_000, timedOut = false))
        assertTrue(GenerationOutcome.TRUNCATION_NOTE.contains("limita de generare"))
    }

    @Test
    fun userStopBeforeFirstTokenIsNotTimeoutError() {
        // STOP apăsat de utilizator: fără eroare, UI-ul arată „(generare oprită)".
        assertNull(GenerationOutcome.errorMessage(1, chars = 0, timedOut = false))
        assertNull(GenerationOutcome.errorMessage(1, chars = 50, timedOut = false))
    }

    @Test
    fun watchdogStopBeforeFirstTokenIsTimeoutError() {
        val message = GenerationOutcome.errorMessage(1, chars = 0, timedOut = true)
        assertNotNull(message)
        assertTrue(message!!.contains("180 de secunde"))
    }

    @Test
    fun zeroTokensAndNativeErrorsAreReported() {
        assertNotNull(GenerationOutcome.errorMessage(2, chars = 0, timedOut = false))
        assertNotNull(GenerationOutcome.errorMessage(0, chars = 0, timedOut = false))
        assertNotNull(GenerationOutcome.errorMessage(-1, chars = 10, timedOut = false))
        assertEquals(
            PromptBudget.TOO_LONG_MESSAGE,
            GenerationOutcome.errorMessage(-2, chars = 0, timedOut = false)
        )
    }

    @Test
    fun firstTokenTimeoutIsGenerousForWeakPhones() {
        // Generarea merge confirmat; pragul nu trebuie să ucidă
        // răspunsuri legitime lente (prompt lung, telefon slab).
        assertEquals(180_000L, GenerationOutcome.FIRST_TOKEN_TIMEOUT_MS)
    }
}
