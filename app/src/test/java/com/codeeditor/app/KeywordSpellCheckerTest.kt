package com.codeeditor.app

import com.codeeditor.app.syntax.KeywordSpellChecker
import com.codeeditor.app.util.LanguageDetector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KeywordSpellCheckerTest {
    @Test
    fun validUserIdentifiersAreNotMarkedAsKeywordTypos() {
        val samples = listOf(
            "def calculate_average(numbers):\n    total_value = numbers\n    return total_value",
            "class StudentProfile:\n    pass\nstudent_profile = StudentProfile()",
            "function calculateTotal(userValue) {\n  const resultValue = userValue;\n  return resultValue;\n}",
            "fun calculateTotal(userValue: Int): Int {\n    val resultValue = userValue\n    return resultValue\n}",
            "whille() // valid user-defined function invocation"
        )
        val languages = listOf(
            LanguageDetector.LANG_PYTHON,
            LanguageDetector.LANG_PYTHON,
            LanguageDetector.LANG_JAVASCRIPT,
            LanguageDetector.LANG_KOTLIN,
            LanguageDetector.LANG_CPP
        )
        samples.zip(languages).forEach { (code, language) ->
            assertTrue("Unexpected keyword typo in $language: $code", KeywordSpellChecker.findMisspellings(code, language).isEmpty())
        }
    }

    @Test
    fun detectsLikelyStructuralKeywordTypos() {
        val python = KeywordSpellChecker.findMisspellings("retrun value", LanguageDetector.LANG_PYTHON)
        assertEquals("return", python.single().suggestion)

        val cpp = KeywordSpellChecker.findMisspellings("whille (ready) {", LanguageDetector.LANG_CPP)
        assertEquals("while", cpp.single().suggestion)

        val java = KeywordSpellChecker.findMisspellings("clas Student {", LanguageDetector.LANG_JAVA)
        assertEquals("class", java.single().suggestion)
    }

    @Test
    fun ignoresCommentsAndStringLiteralsAcrossWholeDocument() {
        val code = "# retrun value\nmessage = \"clas Student\"\n" + "\n".repeat(1200) + "retrun result"
        val issues = KeywordSpellChecker.findMisspellings(code, LanguageDetector.LANG_PYTHON)
        assertEquals(1, issues.size)
        assertEquals("retrun", issues.single().word)
    }

    @Test
    fun languageKeywordRegistriesAreNotCrossContaminated() {
        assertTrue("def" in KeywordSpellChecker.getKeywordsForLanguage(LanguageDetector.LANG_PYTHON))
        assertTrue("fn" in KeywordSpellChecker.getKeywordsForLanguage(LanguageDetector.LANG_RUST))
        assertTrue("func" in KeywordSpellChecker.getKeywordsForLanguage(LanguageDetector.LANG_GO))
        assertTrue("interface" in KeywordSpellChecker.getKeywordsForLanguage(LanguageDetector.LANG_TYPESCRIPT))
        assertTrue("def" !in KeywordSpellChecker.getKeywordsForLanguage(LanguageDetector.LANG_JAVA))
    }
}
