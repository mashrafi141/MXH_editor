package com.codeeditor.app.util

object LanguageDetector {

    const val LANG_KOTLIN = "Kotlin"
    const val LANG_JAVA = "Java"
    const val LANG_JAVASCRIPT = "JavaScript"
    const val LANG_TYPESCRIPT = "TypeScript"
    const val LANG_PYTHON = "Python"
    const val LANG_RUST = "Rust"
    const val LANG_GO = "Go"
    const val LANG_C = "C"
    const val LANG_CPP = "C++"
    const val LANG_SWIFT = "Swift"
    const val LANG_PHP = "PHP"
    const val LANG_RUBY = "Ruby"
    const val LANG_DART = "Dart"
    const val LANG_HTML = "HTML"
    const val LANG_XML = "XML"
    const val LANG_CSS = "CSS"
    const val LANG_SCSS = "SCSS"
    const val LANG_JSON = "JSON"
    const val LANG_SQL = "SQL"
    const val LANG_SHELL = "Shell"
    const val LANG_PLAIN_TEXT = "Plain Text"
    const val LANG_MARKDOWN = "Markdown"
    const val LANG_YAML = "YAML"
    const val LANG_TOML = "TOML"
    const val LANG_LUA = "Lua"

    fun detectLanguage(fileName: String): String {
        val extension = fileName.substringAfterLast('.', "").lowercase()
        return when (extension) {
            "kt", "kts" -> LANG_KOTLIN
            "java" -> LANG_JAVA
            "js", "mjs" -> LANG_JAVASCRIPT
            "ts", "tsx" -> LANG_TYPESCRIPT
            "py" -> LANG_PYTHON
            "rs" -> LANG_RUST
            "go" -> LANG_GO
            "c", "h" -> LANG_C
            "cpp", "cc", "cxx", "hpp" -> LANG_CPP
            "swift" -> LANG_SWIFT
            "php" -> LANG_PHP
            "rb" -> LANG_RUBY
            "dart" -> LANG_DART
            "html", "htm" -> LANG_HTML
            "xml" -> LANG_XML
            "css" -> LANG_CSS
            "scss" -> LANG_SCSS
            "json" -> LANG_JSON
            "sql" -> LANG_SQL
            "sh", "bash", "zsh" -> LANG_SHELL
            "md", "markdown", "mdown", "mkd" -> LANG_MARKDOWN
            "yaml", "yml" -> LANG_YAML
            "toml" -> LANG_TOML
            "lua" -> LANG_LUA
            else -> LANG_PLAIN_TEXT
        }
    }

    fun isPreviewable(language: String): Boolean {
        return language == LANG_HTML || language == LANG_JAVASCRIPT
    }
}
