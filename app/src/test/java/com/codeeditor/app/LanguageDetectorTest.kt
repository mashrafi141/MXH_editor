package com.codeeditor.app

import com.codeeditor.app.util.LanguageDetector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LanguageDetectorTest {

    @Test
    fun testLanguageDetection() {
        assertEquals(LanguageDetector.LANG_KOTLIN, LanguageDetector.detectLanguage("Main.kt"))
        assertEquals(LanguageDetector.LANG_KOTLIN, LanguageDetector.detectLanguage("build.gradle.kts"))
        assertEquals(LanguageDetector.LANG_JAVA, LanguageDetector.detectLanguage("MainActivity.java"))
        assertEquals(LanguageDetector.LANG_JAVASCRIPT, LanguageDetector.detectLanguage("index.js"))
        assertEquals(LanguageDetector.LANG_JAVASCRIPT, LanguageDetector.detectLanguage("module.mjs"))
        assertEquals(LanguageDetector.LANG_TYPESCRIPT, LanguageDetector.detectLanguage("app.ts"))
        assertEquals(LanguageDetector.LANG_TYPESCRIPT, LanguageDetector.detectLanguage("Component.tsx"))
        assertEquals(LanguageDetector.LANG_PYTHON, LanguageDetector.detectLanguage("script.py"))
        assertEquals(LanguageDetector.LANG_RUST, LanguageDetector.detectLanguage("main.rs"))
        assertEquals(LanguageDetector.LANG_GO, LanguageDetector.detectLanguage("server.go"))
        assertEquals(LanguageDetector.LANG_C, LanguageDetector.detectLanguage("main.c"))
        assertEquals(LanguageDetector.LANG_C, LanguageDetector.detectLanguage("header.h"))
        assertEquals(LanguageDetector.LANG_CPP, LanguageDetector.detectLanguage("main.cpp"))
        assertEquals(LanguageDetector.LANG_SWIFT, LanguageDetector.detectLanguage("AppDelegate.swift"))
        assertEquals(LanguageDetector.LANG_PHP, LanguageDetector.detectLanguage("index.php"))
        assertEquals(LanguageDetector.LANG_RUBY, LanguageDetector.detectLanguage("app.rb"))
        assertEquals(LanguageDetector.LANG_DART, LanguageDetector.detectLanguage("main.dart"))
        assertEquals(LanguageDetector.LANG_HTML, LanguageDetector.detectLanguage("index.html"))
        assertEquals(LanguageDetector.LANG_HTML, LanguageDetector.detectLanguage("about.htm"))
        assertEquals(LanguageDetector.LANG_CSS, LanguageDetector.detectLanguage("style.css"))
        assertEquals(LanguageDetector.LANG_SCSS, LanguageDetector.detectLanguage("theme.scss"))
        assertEquals(LanguageDetector.LANG_JSON, LanguageDetector.detectLanguage("package.json"))
        assertEquals(LanguageDetector.LANG_SQL, LanguageDetector.detectLanguage("query.sql"))
        assertEquals(LanguageDetector.LANG_SHELL, LanguageDetector.detectLanguage("deploy.sh"))
        assertEquals(LanguageDetector.LANG_SHELL, LanguageDetector.detectLanguage("script.bash"))
        assertEquals(LanguageDetector.LANG_PLAIN_TEXT, LanguageDetector.detectLanguage("README.txt"))
        assertEquals(LanguageDetector.LANG_PLAIN_TEXT, LanguageDetector.detectLanguage("Makefile"))
    }

    @Test
    fun testPreviewable() {
        assertTrue(LanguageDetector.isPreviewable(LanguageDetector.LANG_HTML))
        assertTrue(LanguageDetector.isPreviewable(LanguageDetector.LANG_JAVASCRIPT))
        assertTrue(!LanguageDetector.isPreviewable(LanguageDetector.LANG_KOTLIN))
        assertTrue(!LanguageDetector.isPreviewable(LanguageDetector.LANG_PYTHON))
    }
}
