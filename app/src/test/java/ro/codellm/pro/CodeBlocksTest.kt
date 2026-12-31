package ro.codellm.pro

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CodeBlocksTest {
    @Test fun parsesTextAndCode() {
        val segments = CodeBlockParser.parse("Salut!\n```python\ndef salut():\n    print('x')\n```\nGata.")
        assertEquals(3, segments.size)
        assertEquals(MessageSegment.Text("Salut!"), segments[0])
        val code = segments[1] as MessageSegment.Code
        assertEquals("python", code.language)
        assertTrue(code.code.contains("def salut()"))
        assertEquals(MessageSegment.Text("Gata."), segments[2])
    }

    @Test fun openBlockDuringStreaming() {
        val segments = CodeBlockParser.parse("```kotlin\nfun main() {")
        val code = segments.single() as MessageSegment.Code
        assertEquals("kotlin", code.language)
        assertEquals("fun main() {", code.code)
    }

    @Test fun plainTextStaysText() {
        assertEquals(listOf(MessageSegment.Text("hello")), CodeBlockParser.parse("hello"))
    }

    @Test fun highlightsKeywordsStringsCommentsNumbers() {
        val tokens = CodeHighlighter.tokenize("// c\nval x = \"a\" + 42", "kotlin")
        assertTrue(tokens.any { it.kind == CodeTokenKind.COMMENT })
        assertTrue(tokens.any { it.text == "val" && it.kind == CodeTokenKind.KEYWORD })
        assertTrue(tokens.any { it.kind == CodeTokenKind.STRING })
        assertTrue(tokens.any { it.text == "42" && it.kind == CodeTokenKind.NUMBER })
        assertEquals("// c\nval x = \"a\" + 42", tokens.joinToString("") { it.text })
    }
}
