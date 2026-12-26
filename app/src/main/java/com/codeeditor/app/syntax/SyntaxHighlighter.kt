package com.codeeditor.app.syntax

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import com.codeeditor.app.util.LanguageDetector
import java.util.regex.Pattern

object SyntaxHighlighter {

    // Authentic VS Code Dark+ Theme Palette
    val PlainTextColor = Color(0xFFD4D4D4)       // VS Code default light gray foreground
    val KeywordColor = Color(0xFFC586C0)         // Magenta / Pink (control keywords)
    val StorageTypeColor = Color(0xFF569CD6)     // VS Code Blue (primitive types, var/val/let/const)
    val TypeColor = Color(0xFF4EC9B0)            // Teal / Cyan (custom classes, interfaces, structs)
    val FunctionColor = Color(0xFFDCDCAA)        // Warm Yellow (functions & methods)
    val VariableColor = Color(0xFF9CDCFE)        // Sky Blue (variables, properties, HTML attributes)
    val StringColor = Color(0xFFCE9178)          // Coral / Orange (strings, chars)
    val NumberColor = Color(0xFFB5CEA8)          // Light Olive Green (numbers, hex)
    val CommentColor = Color(0xFF6A9955)         // Forest Green (comments)
    val DirectiveColor = Color(0xFFC586C0)       // Preprocessors (#include, #define)
    val HtmlTagColor = Color(0xFF569CD6)         // Blue (<div, </html>)
    val HtmlAttrColor = Color(0xFF9CDCFE)        // Light Blue (class=, id=)
    val CssPropColor = Color(0xFF9CDCFE)         // Light Blue (margin:, color:)
    val CssSelectorColor = Color(0xFFD7BA7D)     // Warm Yellow-Brown (.class, #id)
    val ConstantColor = Color(0xFF4FC1FF)        // Light Cyan (constants, macros)

    // Regex patterns
    private val NUMBER_PATTERN = Pattern.compile("\\b(0x[0-9a-fA-F]+|0b[01]+|\\d+(\\.\\d+)?([eE][+-]?\\d+)?[fFlLuU]?)\\b")
    private val STRING_DOUBLE_PATTERN = Pattern.compile("\"(\\\\.|[^\"\\\\])*\"")
    private val STRING_SINGLE_PATTERN = Pattern.compile("'(\\\\.|[^'\\\\])*'")
    private val STRING_BACKTICK_PATTERN = Pattern.compile("`(\\\\.|[^`\\\\])*`")
    private val FUNCTION_CALL_PATTERN = Pattern.compile("\\b([a-zA-Z_][a-zA-Z0-9_]*)\\s*(?=\\()")
    private val WORD_PATTERN = Pattern.compile("\\b[a-zA-Z_][a-zA-Z0-9_]*\\b")
    private val ANNOTATION_PATTERN = Pattern.compile("@[a-zA-Z_][a-zA-Z0-9_.]*")

    // Comments
    private val SLASH_LINE_COMMENT = Pattern.compile("//.*")
    private val BLOCK_COMMENT = Pattern.compile("/\\*[\\s\\S]*?\\*/")
    private val HASH_COMMENT = Pattern.compile("#.*")
    private val HTML_COMMENT = Pattern.compile("<!--[\\s\\S]*?-->")
    private val SQL_COMMENT = Pattern.compile("--.*")

    // C/C++ Preprocessors & Header includes
    private val PREPROCESSOR_PATTERN = Pattern.compile("^\\s*(#[a-zA-Z_]+)", Pattern.MULTILINE)
    private val CPP_HEADER_INCLUDE_PATTERN = Pattern.compile("(?<=#include\\s)<[^>]+>")

    // HTML / XML
    private val HTML_TAG_PATTERN = Pattern.compile("</?[a-zA-Z0-9_-]+(\\s|>|/)")
    private val HTML_ATTR_PATTERN = Pattern.compile("\\b[a-zA-Z0-9_-]+(?=\\s*=)")

    // CSS
    private val CSS_PROP_PATTERN = Pattern.compile("\\b[a-zA-Z-]+(?=\\s*:)")
    private val CSS_SELECTOR_PATTERN = Pattern.compile("^[.#][a-zA-Z0-9_-]+", Pattern.MULTILINE)

    // JSON keys
    private val JSON_KEY_PATTERN = Pattern.compile("\"([^\"]+)\"\\s*(?=:)")

    // C & C++ keywords and types
    private val CPP_CONTROL_KEYWORDS = setOf(
        "if", "else", "for", "while", "do", "switch", "case", "default", "break", "continue",
        "return", "goto", "try", "catch", "throw", "using", "namespace", "template", "typename",
        "class", "struct", "union", "enum", "virtual", "friend", "inline", "override", "final",
        "constexpr", "nullptr", "new", "delete", "sizeof", "typedef", "decltype", "noexcept",
        "static_assert", "co_await", "co_yield", "co_return"
    )

    private val CPP_TYPES = setOf(
        "int", "long", "short", "char", "float", "double", "bool", "void", "unsigned", "signed",
        "auto", "size_t", "int8_t", "int16_t", "int32_t", "int64_t", "uint8_t", "uint16_t",
        "uint32_t", "uint64_t", "const", "static", "volatile", "extern", "register", "public",
        "protected", "private", "std", "string", "vector", "map", "pair", "set", "queue", "stack",
        "deque", "list", "unordered_map", "unordered_set", "cout", "cin", "cerr", "endl",
        "true", "false", "NULL"
    )

    // Python keywords and builtins
    private val PYTHON_CONTROL_KEYWORDS = setOf(
        "def", "class", "return", "if", "elif", "else", "for", "while", "try", "except",
        "finally", "import", "from", "as", "with", "in", "is", "not", "and", "or", "lambda",
        "pass", "raise", "yield", "async", "await", "global", "nonlocal", "del", "assert"
    )

    private val PYTHON_BUILTINS = setOf(
        "True", "False", "None", "self", "cls", "print", "len", "range", "str", "int", "float",
        "list", "dict", "set", "tuple", "bool", "open", "type", "input", "sum", "min", "max",
        "enumerate", "zip", "map", "filter", "isinstance", "super"
    )

    // Java & Kotlin
    private val JAVA_KOTLIN_CONTROL_KEYWORDS = setOf(
        "package", "import", "class", "interface", "object", "enum", "fun", "val", "var",
        "return", "if", "else", "when", "while", "for", "do", "try", "catch", "finally",
        "throw", "break", "continue", "override", "private", "public", "protected", "internal",
        "companion", "data", "sealed", "suspend", "null", "true", "false", "this", "super",
        "is", "as", "in", "abstract", "final", "const", "lateinit", "by", "lazy", "extends",
        "implements", "synchronized", "transient", "volatile", "native", "strictfp", "switch", "case"
    )

    // JS & TS
    private val JS_TS_CONTROL_KEYWORDS = setOf(
        "function", "return", "if", "else", "for", "while", "do", "switch", "case", "break",
        "continue", "class", "import", "export", "from", "default", "async", "await", "new",
        "try", "catch", "finally", "throw", "typeof", "instanceof", "yield", "debugger", "delete",
        "in", "of", "extends", "implements", "super", "this"
    )

    private val JS_TS_TYPES_MODIFIERS = setOf(
        "const", "let", "var", "type", "interface", "enum", "public", "private", "protected",
        "readonly", "static", "abstract", "any", "number", "string", "boolean", "void", "never",
        "unknown", "undefined", "null", "true", "false", "NaN", "Infinity", "console", "document",
        "window", "Math", "JSON", "Promise", "Array", "Object", "String", "Number", "Boolean"
    )

    // SQL
    private val SQL_KEYWORDS = setOf(
        "SELECT", "FROM", "WHERE", "INSERT", "INTO", "UPDATE", "DELETE", "JOIN", "LEFT", "RIGHT",
        "INNER", "OUTER", "ON", "AND", "OR", "NOT", "NULL", "IS", "IN", "LIKE", "GROUP", "BY",
        "HAVING", "ORDER", "ASC", "DESC", "LIMIT", "OFFSET", "CREATE", "TABLE", "DROP", "ALTER",
        "INDEX", "PRIMARY", "KEY", "FOREIGN", "REFERENCES", "VIEW", "UNION", "ALL", "AS", "DISTINCT",
        "CASE", "WHEN", "THEN", "ELSE", "END", "EXISTS", "BETWEEN",
        "select", "from", "where", "insert", "into", "update", "delete", "join", "left", "right",
        "inner", "outer", "on", "and", "or", "not", "null", "is", "in", "like", "group", "by",
        "order", "create", "table", "drop", "alter"
    )

    // Generic types
    private val GENERIC_TYPES = setOf(
        "String", "Int", "Boolean", "Double", "Float", "Long", "Short", "Byte", "Char", "Unit",
        "Any", "List", "Map", "Set", "Array", "void", "int", "bool", "char", "float", "double",
        "long", "short", "byte", "boolean", "string", "number", "object"
    )

    fun highlight(
        text: String,
        language: String,
        misspellings: List<MisspelledKeyword>? = null,
        documentKey: String = language
    ): AnnotatedString {
        if (text.isEmpty()) return AnnotatedString("")

        // Process the complete document. A fixed prefix limit caused the tail of large files
        // to silently lose syntax highlighting.
        val textToProcess = text

        val builder = AnnotatedString.Builder(textToProcess)

        // STEP 1: Always apply base VS Code PlainTextColor (#D4D4D4) across the entire text.
        // This ensures un-styled text, punctuation, operators, and Plain Text files are NEVER black!
        builder.addStyle(
            SpanStyle(color = PlainTextColor),
            0,
            textToProcess.length
        )

        // If plain text file, return immediately with crisp light gray styling
        if (language == LanguageDetector.LANG_PLAIN_TEXT) return builder.toAnnotatedString()

        // STEP 2: Numbers (all languages)
        val numMatcher = NUMBER_PATTERN.matcher(textToProcess)
        while (numMatcher.find()) {
            builder.addStyle(
                SpanStyle(color = NumberColor),
                numMatcher.start(),
                numMatcher.end()
            )
        }

        // STEP 3: Function Calls (e.g. main(), printf(), println(), foo())
        val funcMatcher = FUNCTION_CALL_PATTERN.matcher(textToProcess)
        while (funcMatcher.find()) {
            builder.addStyle(
                SpanStyle(color = FunctionColor),
                funcMatcher.start(1),
                funcMatcher.end(1)
            )
        }

        // STEP 4: Language-specific keywords, types, and directives
        when (language) {
            LanguageDetector.LANG_C, LanguageDetector.LANG_CPP -> {
                // Preprocessor directives (#include, #define, #ifdef, etc.)
                val prepMatcher = PREPROCESSOR_PATTERN.matcher(textToProcess)
                while (prepMatcher.find()) {
                    builder.addStyle(
                        SpanStyle(color = DirectiveColor, fontWeight = FontWeight.SemiBold),
                        prepMatcher.start(1),
                        prepMatcher.end(1)
                    )
                }

                // C++ header include <iostream>, <vector>
                val headerMatcher = CPP_HEADER_INCLUDE_PATTERN.matcher(textToProcess)
                while (headerMatcher.find()) {
                    builder.addStyle(
                        SpanStyle(color = StringColor),
                        headerMatcher.start(),
                        headerMatcher.end()
                    )
                }

                // C/C++ tokens
                val languageKeywords = if (language == LanguageDetector.LANG_C) {
                    KeywordSpellChecker.C_KEYWORDS
                } else {
                    KeywordSpellChecker.CPP_KEYWORDS
                }
                applyWordTokens(textToProcess, builder, languageKeywords, KeywordColor, FontWeight.SemiBold)
                applyWordTokens(textToProcess, builder, CPP_TYPES, StorageTypeColor, FontWeight.Medium)
            }

            LanguageDetector.LANG_PYTHON -> {
                applyWordTokens(textToProcess, builder, PYTHON_CONTROL_KEYWORDS, KeywordColor, FontWeight.SemiBold)
                applyWordTokens(textToProcess, builder, PYTHON_BUILTINS, StorageTypeColor, FontWeight.Medium)

                // Decorators @decorator
                val decMatcher = ANNOTATION_PATTERN.matcher(textToProcess)
                while (decMatcher.find()) {
                    builder.addStyle(SpanStyle(color = FunctionColor), decMatcher.start(), decMatcher.end())
                }
            }

            LanguageDetector.LANG_JAVA, LanguageDetector.LANG_KOTLIN -> {
                applyWordTokens(
                    textToProcess,
                    builder,
                    KeywordSpellChecker.getKeywordsForLanguage(language),
                    KeywordColor,
                    FontWeight.SemiBold
                )
                applyWordTokens(textToProcess, builder, GENERIC_TYPES, TypeColor, FontWeight.Medium)

                // Annotations @Annotation
                val annMatcher = ANNOTATION_PATTERN.matcher(textToProcess)
                while (annMatcher.find()) {
                    builder.addStyle(SpanStyle(color = FunctionColor), annMatcher.start(), annMatcher.end())
                }
            }

            LanguageDetector.LANG_JAVASCRIPT, LanguageDetector.LANG_TYPESCRIPT -> {
                applyWordTokens(
                    textToProcess,
                    builder,
                    KeywordSpellChecker.getKeywordsForLanguage(language),
                    KeywordColor,
                    FontWeight.SemiBold
                )
                applyWordTokens(textToProcess, builder, JS_TS_TYPES_MODIFIERS, StorageTypeColor, FontWeight.Medium)
            }

            LanguageDetector.LANG_HTML -> {
                val tagMatcher = HTML_TAG_PATTERN.matcher(textToProcess)
                while (tagMatcher.find()) {
                    builder.addStyle(
                        SpanStyle(color = HtmlTagColor, fontWeight = FontWeight.Medium),
                        tagMatcher.start(),
                        tagMatcher.end()
                    )
                }
                val attrMatcher = HTML_ATTR_PATTERN.matcher(textToProcess)
                while (attrMatcher.find()) {
                    builder.addStyle(
                        SpanStyle(color = HtmlAttrColor),
                        attrMatcher.start(),
                        attrMatcher.end()
                    )
                }
            }

            LanguageDetector.LANG_CSS, LanguageDetector.LANG_SCSS -> {
                val propMatcher = CSS_PROP_PATTERN.matcher(textToProcess)
                while (propMatcher.find()) {
                    builder.addStyle(
                        SpanStyle(color = CssPropColor),
                        propMatcher.start(),
                        propMatcher.end()
                    )
                }
                val selMatcher = CSS_SELECTOR_PATTERN.matcher(textToProcess)
                while (selMatcher.find()) {
                    builder.addStyle(
                        SpanStyle(color = CssSelectorColor),
                        selMatcher.start(),
                        selMatcher.end()
                    )
                }
            }

            LanguageDetector.LANG_JSON -> {
                val keyMatcher = JSON_KEY_PATTERN.matcher(textToProcess)
                while (keyMatcher.find()) {
                    builder.addStyle(
                        SpanStyle(color = VariableColor),
                        keyMatcher.start(1),
                        keyMatcher.end(1)
                    )
                }
                applyWordTokens(textToProcess, builder, setOf("true", "false", "null"), StorageTypeColor, FontWeight.Medium)
            }

            LanguageDetector.LANG_SQL -> {
                applyWordTokens(textToProcess, builder, SQL_KEYWORDS, KeywordColor, FontWeight.SemiBold)
            }

            else -> {
                // Every supported language uses its own reserved-word registry; no cross-language
                // fallback keyword union is applied.
                applyWordTokens(
                    textToProcess,
                    builder,
                    KeywordSpellChecker.getKeywordsForLanguage(language),
                    KeywordColor,
                    FontWeight.SemiBold
                )
                applyWordTokens(textToProcess, builder, GENERIC_TYPES, TypeColor, FontWeight.Medium)
            }
        }

        // STEP 5: Strings (override keyword styles)
        val strDoubleMatcher = STRING_DOUBLE_PATTERN.matcher(textToProcess)
        while (strDoubleMatcher.find()) {
            builder.addStyle(
                SpanStyle(color = StringColor),
                strDoubleMatcher.start(),
                strDoubleMatcher.end()
            )
        }

        val strSingleMatcher = STRING_SINGLE_PATTERN.matcher(textToProcess)
        while (strSingleMatcher.find()) {
            builder.addStyle(
                SpanStyle(color = StringColor),
                strSingleMatcher.start(),
                strSingleMatcher.end()
            )
        }

        if (language == LanguageDetector.LANG_JAVASCRIPT || language == LanguageDetector.LANG_TYPESCRIPT || language == LanguageDetector.LANG_KOTLIN) {
            val backtickMatcher = STRING_BACKTICK_PATTERN.matcher(textToProcess)
            while (backtickMatcher.find()) {
                builder.addStyle(
                    SpanStyle(color = StringColor),
                    backtickMatcher.start(),
                    backtickMatcher.end()
                )
            }
        }

        // STEP 6: Comments (override everything else, with Italic font)
        val commentPatterns = when (language) {
            LanguageDetector.LANG_PYTHON, LanguageDetector.LANG_RUBY, LanguageDetector.LANG_SHELL -> {
                listOf(HASH_COMMENT)
            }
            LanguageDetector.LANG_HTML -> {
                listOf(HTML_COMMENT)
            }
            LanguageDetector.LANG_SQL -> {
                listOf(SQL_COMMENT, BLOCK_COMMENT)
            }
            else -> {
                listOf(SLASH_LINE_COMMENT, BLOCK_COMMENT)
            }
        }

        for (pattern in commentPatterns) {
            val matcher = pattern.matcher(textToProcess)
            while (matcher.find()) {
                builder.addStyle(
                    SpanStyle(color = CommentColor, fontStyle = FontStyle.Italic),
                    matcher.start(),
                    matcher.end()
                )
            }
        }

        // STEP 7: Reserved Keyword Spellchecking (VS Code-style red wavy underline for misspelled keywords)
        val misspelledList = misspellings ?: KeywordSpellChecker.findMisspellings(textToProcess, language)
        for (item in misspelledList) {
            if (item.start in 0..textToProcess.length && item.end in (item.start + 1)..textToProcess.length) {
                builder.addStyle(
                    SpanStyle(
                        color = Color(0xFFF14C4C),
                        textDecoration = TextDecoration.Underline,
                        fontWeight = FontWeight.Medium
                    ),
                    item.start,
                    item.end
                )
            }
        }

        // Overlay grammar-derived spans when a bundled Tree-sitter grammar is available.
        // Unsupported languages continue using the existing offline highlighter.
        com.codeeditor.app.syntax.treesitter.TreeSitterEngine.applyHighlighting(
            textToProcess, language, documentKey, builder
        )

        return builder.toAnnotatedString()
    }

    private fun applyWordTokens(
        text: String,
        builder: AnnotatedString.Builder,
        tokens: Set<String>,
        color: Color,
        fontWeight: FontWeight = FontWeight.Normal
    ) {
        val matcher = WORD_PATTERN.matcher(text)
        while (matcher.find()) {
            val word = matcher.group()
            if (tokens.contains(word)) {
                builder.addStyle(
                    SpanStyle(color = color, fontWeight = fontWeight),
                    matcher.start(),
                    matcher.end()
                )
            }
        }
    }
}

class SyntaxHighlightingTransformation(
    private val language: String,
    private val misspellings: List<MisspelledKeyword> = emptyList(),
    private val documentKey: String = language
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val highlighted = SyntaxHighlighter.highlight(text.text, language, misspellings, documentKey)
        return TransformedText(highlighted, OffsetMapping.Identity)
    }
}
