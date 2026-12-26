package com.codeeditor.app

import com.codeeditor.app.syntax.SyntaxHighlighter
import com.codeeditor.app.util.LanguageDetector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SyntaxHighlighterTest {
    @Test
    fun highlightsTheEntireDocumentBeyondPreviousFiftyThousandCharacterLimit() {
        val prefix = "// padding\n".repeat(5_500)
        val source = prefix + "fun afterLargePrefix() { return 42 }"
        val highlighted = SyntaxHighlighter.highlight(source, LanguageDetector.LANG_KOTLIN)

        assertEquals(source.length, highlighted.length)
        val returnOffset = source.indexOf("return", prefix.length)
        assertTrue(
            "Expected the keyword after the old 50,000-character cutoff to retain keyword coloring",
            highlighted.spanStyles.any {
                it.start <= returnOffset && it.end >= returnOffset + "return".length &&
                    it.item.color == SyntaxHighlighter.KeywordColor
            }
        )
    }

    @Test
    fun keepsPlainTextLengthForLargeDocuments() {
        val source = "plain text\n".repeat(6_000)
        val highlighted = SyntaxHighlighter.highlight(source, LanguageDetector.LANG_PLAIN_TEXT)
        assertEquals(source.length, highlighted.length)
    }
}
