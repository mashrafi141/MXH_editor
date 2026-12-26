package com.codeeditor.app.syntax.treesitter

import com.codeeditor.app.util.LanguageDetector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TreeSitterEngineTest {
    @Test fun allBundledGrammarFamiliesAreRegistered() {
        val languages = TreeSitterEngine.supportedLanguages()
        val expected = setOf(
            LanguageDetector.LANG_PYTHON, LanguageDetector.LANG_C, LanguageDetector.LANG_CPP,
            LanguageDetector.LANG_JAVA, LanguageDetector.LANG_KOTLIN, LanguageDetector.LANG_JSON,
            LanguageDetector.LANG_XML, LanguageDetector.LANG_JAVASCRIPT, LanguageDetector.LANG_TYPESCRIPT,
            LanguageDetector.LANG_GO, LanguageDetector.LANG_RUST, LanguageDetector.LANG_HTML,
            LanguageDetector.LANG_CSS, LanguageDetector.LANG_SCSS, LanguageDetector.LANG_DART,
            LanguageDetector.LANG_PHP, LanguageDetector.LANG_RUBY, LanguageDetector.LANG_SWIFT,
            LanguageDetector.LANG_SQL, LanguageDetector.LANG_SHELL, LanguageDetector.LANG_YAML,
            LanguageDetector.LANG_TOML, LanguageDetector.LANG_MARKDOWN, LanguageDetector.LANG_LUA
        )
        assertTrue("Missing Tree-sitter grammars: ${expected - languages}", languages.containsAll(expected))
    }

    @Test fun editCoordinatesHandleNewlinesAndUtf16SurrogatePairs() {
        val old = "fun main() {\n  val text = \"hi🙂\"\n}"
        val updated = "fun main() {\n  val text = \"hello🙂\"\n}"
        val edit = TreeSitterEditCoordinates.calculate(old, updated)
        assertEquals(old.indexOf("hi") + 1, edit.startUtf16)
        assertEquals(old.indexOf("hi") + 2, edit.oldEndUtf16)
        assertEquals(updated.indexOf("hello") + 5, edit.newEndUtf16)
        assertEquals(1, edit.startPoint.first)
        assertEquals(edit.startUtf16 * 2, edit.startByte)
        assertEquals(updated.length * 2 + 1, TreeSitterEditCoordinates.utf16ByteToUtf16Map(updated).size)
    }

    @Test fun editCoordinatesNeverSplitChangedEmojiSurrogates() {
        val edit = TreeSitterEditCoordinates.calculate("a🙂b", "a🙃b")
        assertEquals(1, edit.startUtf16)
        assertEquals(3, edit.oldEndUtf16)
        assertEquals(3, edit.newEndUtf16)
        assertEquals(0, edit.startPoint.first)
    }

    @Test fun tsxExtensionIsRecognizedAsTypeScript() {
        assertEquals(LanguageDetector.LANG_TYPESCRIPT, LanguageDetector.detectLanguage("Component.tsx"))
    }

    @Test fun aarBackedAndExtraNativeLanguagesPartitionAllRegisteredGrammars() {
        val aar = TreeSitterEngine.aarBackedLanguages()
        val extra = TreeSitterEngine.extraNativeLanguages()
        assertEquals(
            setOf(
                LanguageDetector.LANG_PYTHON,
                LanguageDetector.LANG_C,
                LanguageDetector.LANG_CPP,
                LanguageDetector.LANG_JAVA,
                LanguageDetector.LANG_KOTLIN,
                LanguageDetector.LANG_JSON,
                LanguageDetector.LANG_XML
            ),
            aar
        )
        assertTrue(aar.intersect(extra).isEmpty())
        assertEquals(TreeSitterEngine.supportedLanguages(), aar + extra)
    }

    @Test fun editCoordinatesHandleBengaliAndEmojiInSameLine() {
        val old = "val msg = \"বাংলা 🙂\""
        val updated = "val msg = \"বাংলাদেশের 🙂\""
        val edit = TreeSitterEditCoordinates.calculate(old, updated)
        assertEquals(old.indexOf("বাংলা") + 5, edit.startUtf16)
        assertEquals(0, edit.startPoint.first)
        assertEquals(edit.startUtf16 * 2, edit.startByte)
        assertEquals(updated.length * 2 + 1, TreeSitterEditCoordinates.utf16ByteToUtf16Map(updated).size)
    }

    @Test fun releaseSessionAndResetAvailabilityDoNotThrowWhenNativeLibAbsent() {
        val key = "test://session-${System.nanoTime()}.kt"
        TreeSitterEngine.resetAvailabilityCache()
        TreeSitterEngine.releaseDocument(key)
        assertTrue(TreeSitterEngine.activeSessionCount() >= 0)
    }
}
