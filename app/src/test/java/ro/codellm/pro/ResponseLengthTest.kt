package ro.codellm.pro

import org.junit.Assert.assertEquals
import org.junit.Test

class ResponseLengthTest {

    @Test
    fun valuesAreShortNormalLong() {
        assertEquals(192, ResponseLength.SHORT.maxTokens)
        assertEquals(512, ResponseLength.NORMAL.maxTokens)
        assertEquals(1024, ResponseLength.LONG.maxTokens)
        assertEquals(ResponseLength.NORMAL, ResponseLength.default)
    }

    @Test
    fun resolveFallsBackToNormal() {
        assertEquals(ResponseLength.SHORT, ResponseLength.resolve("short"))
        assertEquals(ResponseLength.LONG, ResponseLength.resolve("long"))
        assertEquals(ResponseLength.NORMAL, ResponseLength.resolve(null))
        assertEquals(ResponseLength.NORMAL, ResponseLength.resolve("necunoscut"))
    }

    @Test
    fun effectiveIsCappedByContextMinusPrompt() {
        // Prompt mic: limita aleasă guvernează.
        assertEquals(192, ResponseLength.effectiveMaxTokens(ResponseLength.SHORT, 32))
        assertEquals(1024, ResponseLength.effectiveMaxTokens(ResponseLength.LONG, 32))
        // Prompt mare: contextul 2048 plafonează (2048-1500-1=547).
        assertEquals(547, ResponseLength.effectiveMaxTokens(ResponseLength.LONG, 1500))
        assertEquals(512, ResponseLength.effectiveMaxTokens(ResponseLength.NORMAL, 1500))
        // Prompt care umple contextul: zero, niciodată negativ.
        assertEquals(0, ResponseLength.effectiveMaxTokens(ResponseLength.LONG, 2048))
        assertEquals(0, ResponseLength.effectiveMaxTokens(ResponseLength.SHORT, 3000))
    }
}
