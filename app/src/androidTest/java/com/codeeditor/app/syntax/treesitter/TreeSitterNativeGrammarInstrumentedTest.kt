package com.codeeditor.app.syntax.treesitter

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.codeeditor.app.util.LanguageDetector
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TreeSitterNativeGrammarInstrumentedTest {
    @Test
    fun everyBundledGrammarLoadsAndParsesAValidSample() {
        val samples = listOf(
            LanguageDetector.LANG_PYTHON to "def main():\n    return 1\n",
            LanguageDetector.LANG_C to "int main(void) { return 0; }",
            LanguageDetector.LANG_CPP to "int main() { return 0; }",
            LanguageDetector.LANG_JAVA to "class Main { void run() {} }",
            LanguageDetector.LANG_KOTLIN to "fun main() { val value = 1 }",
            LanguageDetector.LANG_JSON to "{\"name\":\"MXH\"}",
            LanguageDetector.LANG_XML to "<root><item /></root>",
            LanguageDetector.LANG_JAVASCRIPT to "function main() { return 1; }",
            LanguageDetector.LANG_TYPESCRIPT to "const value: number = 1;",
            LanguageDetector.LANG_GO to "package main\nfunc main() {}",
            LanguageDetector.LANG_RUST to "fn main() { let value = 1; }",
            LanguageDetector.LANG_HTML to "<main><h1>MXH</h1></main>",
            LanguageDetector.LANG_CSS to ".main { color: red; }",
            LanguageDetector.LANG_SCSS to "\$color: red; .main { color: \$color; }",
            LanguageDetector.LANG_DART to "void main() { print('MXH'); }",
            LanguageDetector.LANG_PHP to "<?php echo 'MXH'; ?>",
            LanguageDetector.LANG_RUBY to "def main\n  puts 'MXH'\nend",
            LanguageDetector.LANG_SWIFT to "func main() { print(\"MXH\") }",
            LanguageDetector.LANG_SQL to "SELECT id FROM users;",
            LanguageDetector.LANG_SHELL to "echo \"MXH\"",
            LanguageDetector.LANG_YAML to "name: MXH\nactive: true\n",
            LanguageDetector.LANG_TOML to "name = \"MXH\"\n",
            LanguageDetector.LANG_MARKDOWN to "# MXH Editors\n\nA code editor.\n",
            LanguageDetector.LANG_LUA to "local value = 1\nprint(value)"
        )

        samples.forEach { (language, source) ->
            val result = TreeSitterEngine.inspect(source, language)
            assertTrue("$language grammar failed to load: ${result.message}", result.available)
            assertFalse("$language sample parsed with syntax errors", result.hasSyntaxError)
        }
    }

    @Test
    fun tsxUsesItsDedicatedGrammar() {
        val source = "type Props = { name: string }; const App = ({ name }: Props) => <div>{name}</div>;"
        val result = TreeSitterEngine.inspect(source, LanguageDetector.LANG_TYPESCRIPT, "Component.tsx")
        assertTrue("TSX grammar failed to load: ${result.message}", result.available)
        assertFalse("TSX sample parsed with syntax errors", result.hasSyntaxError)
    }

    @Test
    fun incrementalDocumentUpdatesRemainParseable() {
        val key = "instrumented://mxh/incremental.kt"
        val first = "fun main() {\n  val title = \"MXH\"\n}"
        val second = "fun main() {\n  val title = \"MXH Editors\"\n  println(title)\n}"
        val firstBuilder = androidx.compose.ui.text.AnnotatedString.Builder(first)
        val secondBuilder = androidx.compose.ui.text.AnnotatedString.Builder(second)
        TreeSitterEngine.applyHighlighting(first, LanguageDetector.LANG_KOTLIN, key, firstBuilder)
        TreeSitterEngine.applyHighlighting(second, LanguageDetector.LANG_KOTLIN, key, secondBuilder)
        TreeSitterEngine.releaseDocument(key)
    }
}
