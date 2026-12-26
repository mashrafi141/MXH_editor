package com.codeeditor.app.syntax

import com.codeeditor.app.util.LanguageDetector
import java.util.regex.Pattern

/**
 * Conservative reserved-keyword typo detection.
 *
 * Identifiers, function names, class names, properties and API names are deliberately not
 * compared against the keyword list. Without a compiler/LSP symbol table, doing so creates
 * false positives for perfectly valid user-defined names.
 */
data class MisspelledKeyword(
    val word: String,
    val start: Int,
    val end: Int,
    val suggestion: String
)

object KeywordSpellChecker {
    val KOTLIN_KEYWORDS = setOf(
        "package", "import", "class", "interface", "object", "enum", "fun", "val", "var",
        "return", "if", "else", "when", "while", "for", "do", "try", "catch", "finally",
        "throw", "break", "continue", "override", "private", "public", "protected", "internal",
        "companion", "data", "sealed", "suspend", "abstract", "final", "const", "lateinit",
        "by", "lazy", "null", "true", "false", "this", "super", "is", "as", "in",
        "out", "typealias", "where", "reified", "inline", "noinline", "crossinline", "tailrec",
        "operator", "infix", "external", "annotation", "value", "vararg", "expect", "actual"
    )

    val JAVA_KEYWORDS = setOf(
        "abstract", "assert", "boolean", "break", "byte", "case", "catch", "char", "class",
        "const", "continue", "default", "do", "double", "else", "enum", "exports", "extends",
        "final", "finally", "float", "for", "if", "implements", "import", "instanceof", "int",
        "interface", "long", "module", "native", "new", "open", "opens", "package", "permits",
        "private", "protected", "provides", "public", "record", "requires", "return", "sealed",
        "short", "static", "strictfp", "super", "switch", "synchronized", "this", "throw", "throws",
        "to", "transient", "transitive", "try", "uses", "var", "void", "volatile", "while",
        "with", "yield", "true", "false", "null"
    )

    val C_KEYWORDS = setOf(
        "auto", "break", "case", "char", "const", "continue", "default", "do", "double", "else",
        "enum", "extern", "float", "for", "goto", "if", "inline", "int", "long", "register",
        "restrict", "return", "short", "signed", "sizeof", "static", "struct", "switch", "typedef",
        "union", "unsigned", "void", "volatile", "while", "_Alignas", "_Alignof", "_Atomic",
        "_Bool", "_Complex", "_Generic", "_Imaginary", "_Noreturn", "_Static_assert", "_Thread_local"
    )

    val CPP_KEYWORDS = C_KEYWORDS + setOf(
        "alignas", "alignof", "and", "and_eq", "asm", "bitand", "bitor", "bool", "catch", "char8_t",
        "char16_t", "char32_t", "class", "compl", "concept", "consteval", "constexpr", "constinit",
        "const_cast", "co_await", "co_return", "co_yield", "decltype", "delete", "dynamic_cast",
        "explicit", "export", "false", "friend", "mutable", "namespace", "new", "noexcept", "not",
        "not_eq", "nullptr", "operator", "or", "or_eq", "private", "protected", "public", "reinterpret_cast",
        "requires", "static_assert", "static_cast", "template", "this", "thread_local", "throw", "true",
        "try", "typeid", "typename", "using", "virtual", "wchar_t", "xor", "xor_eq"
    )

    val PYTHON_KEYWORDS = setOf(
        "False", "None", "True", "and", "as", "assert", "async", "await", "break", "class", "continue",
        "def", "del", "elif", "else", "except", "finally", "for", "from", "global", "if", "import",
        "in", "is", "lambda", "nonlocal", "not", "or", "pass", "raise", "return", "try", "while",
        "with", "yield"
    )

    val JS_KEYWORDS = setOf(
        "await", "break", "case", "catch", "class", "const", "continue", "debugger", "default", "delete",
        "do", "else", "enum", "export", "extends", "false", "finally", "for", "function", "if", "import",
        "in", "instanceof", "let", "new", "null", "return", "super", "switch", "this", "throw", "true",
        "try", "typeof", "var", "void", "while", "with", "yield"
    )

    val TS_KEYWORDS = JS_KEYWORDS + setOf(
        "abstract", "any", "as", "asserts", "boolean", "declare", "infer", "implements", "interface",
        "intrinsic", "is", "keyof", "module", "namespace", "never", "number", "object", "private",
        "protected", "public", "readonly", "require", "global", "static", "string", "symbol", "type",
        "undefined", "unique", "unknown", "from", "of"
    )

    val RUST_KEYWORDS = setOf(
        "as", "async", "await", "break", "const", "continue", "crate", "dyn", "else", "enum", "extern",
        "false", "fn", "for", "if", "impl", "in", "let", "loop", "match", "mod", "move", "mut",
        "pub", "ref", "return", "self", "Self", "static", "struct", "super", "trait", "true", "type",
        "unsafe", "use", "where", "while", "try"
    )

    val GO_KEYWORDS = setOf(
        "break", "case", "chan", "const", "continue", "default", "defer", "else", "fallthrough", "for",
        "func", "go", "goto", "if", "import", "interface", "map", "package", "range", "return", "select",
        "struct", "switch", "type", "var"
    )

    val SWIFT_KEYWORDS = setOf(
        "associatedtype", "class", "deinit", "enum", "extension", "func", "import", "init",
        "inout", "internal", "let", "open", "operator", "private", "protocol", "public", "static", "struct",
        "subscript", "typealias", "var", "break", "case", "continue", "default", "defer", "do", "else",
        "fallthrough", "for", "guard", "if", "in", "repeat", "return", "switch", "where", "while",
        "as", "catch", "false", "is", "nil", "rethrows", "super", "self", "Self", "throw",
        "throws", "true", "try"
    )

    val PHP_KEYWORDS = setOf(
        "abstract", "and", "array", "as", "break", "callable", "case", "catch", "class", "clone", "const",
        "continue", "declare", "default", "die", "do", "echo", "else", "elseif", "empty", "enddeclare",
        "endfor", "endforeach", "endif", "endswitch", "endwhile", "eval", "exit", "extends", "final",
        "finally", "for", "foreach", "function", "global", "goto", "if", "implements", "include",
        "include_once", "instanceof", "insteadof", "interface", "isset", "list", "namespace", "new",
        "or", "print", "private", "protected", "public", "require", "require_once", "return", "static",
        "switch", "throw", "trait", "try", "unset", "use", "var", "while", "xor", "yield", "true",
        "false", "null"
    )

    val RUBY_KEYWORDS = setOf(
        "alias", "and", "begin", "break", "case", "class", "def", "defined", "do", "else", "elsif", "end",
        "ensure", "false", "for", "if", "in", "module", "next", "nil", "not", "or", "redo", "rescue",
        "retry", "return", "self", "super", "then", "true", "undef", "unless", "until", "when", "while",
        "yield"
    )

    val DART_KEYWORDS = setOf(
        "abstract", "as", "assert", "async", "await", "break", "case", "catch", "class", "const", "continue",
        "covariant", "default", "deferred", "do", "dynamic", "else", "enum", "export", "extends", "extension",
        "external", "factory", "false", "final", "finally", "for", "get", "hide", "if", "implements",
        "import", "in", "interface", "is", "late", "library", "mixin", "new", "null", "on", "operator", "part",
        "required", "rethrow", "return", "set", "show", "static", "super", "switch", "sync", "this", "throw",
        "true", "try", "typedef", "var", "void", "while", "with", "yield"
    )

    val HTML_KEYWORDS = setOf("doctype", "html", "head", "body", "title", "meta", "link", "script", "style", "div", "span", "header", "footer", "nav", "section", "article", "main", "aside", "button", "input", "form", "label", "textarea", "select", "option", "table", "thead", "tbody", "tr", "td", "th", "ul", "ol", "li", "img", "iframe")
    val CSS_KEYWORDS = setOf("color", "background", "margin", "padding", "border", "width", "height", "display", "flex", "grid", "position", "relative", "absolute", "fixed", "font-size", "font-weight", "text-align", "line-height", "justify-content", "align-items", "overflow", "opacity", "cursor", "transition", "transform")
    val SQL_KEYWORDS = setOf("SELECT", "FROM", "WHERE", "INSERT", "INTO", "UPDATE", "DELETE", "JOIN", "LEFT", "RIGHT", "INNER", "OUTER", "ON", "AND", "OR", "NOT", "NULL", "ORDER", "BY", "GROUP", "HAVING", "LIMIT", "CREATE", "TABLE", "DROP", "ALTER", "PRIMARY", "KEY", "FOREIGN", "REFERENCES", "VALUES", "DISTINCT", "UNION", "LIKE", "IN", "BETWEEN", "EXISTS", "CASE", "WHEN", "THEN", "ELSE", "END")
    val SHELL_KEYWORDS = setOf("if", "then", "else", "elif", "fi", "for", "in", "do", "done", "while", "case", "esac", "function", "return", "export", "source", "select", "until")

    private val keywordSets: Map<String, Set<String>> = mapOf(
        LanguageDetector.LANG_KOTLIN to KOTLIN_KEYWORDS,
        LanguageDetector.LANG_JAVA to JAVA_KEYWORDS,
        LanguageDetector.LANG_C to C_KEYWORDS,
        LanguageDetector.LANG_CPP to CPP_KEYWORDS,
        LanguageDetector.LANG_PYTHON to PYTHON_KEYWORDS,
        LanguageDetector.LANG_JAVASCRIPT to JS_KEYWORDS,
        LanguageDetector.LANG_TYPESCRIPT to TS_KEYWORDS,
        LanguageDetector.LANG_RUST to RUST_KEYWORDS,
        LanguageDetector.LANG_GO to GO_KEYWORDS,
        LanguageDetector.LANG_SWIFT to SWIFT_KEYWORDS,
        LanguageDetector.LANG_PHP to PHP_KEYWORDS,
        LanguageDetector.LANG_RUBY to RUBY_KEYWORDS,
        LanguageDetector.LANG_DART to DART_KEYWORDS,
        LanguageDetector.LANG_HTML to HTML_KEYWORDS,
        LanguageDetector.LANG_CSS to CSS_KEYWORDS,
        LanguageDetector.LANG_SCSS to CSS_KEYWORDS,
        LanguageDetector.LANG_SQL to SQL_KEYWORDS,
        LanguageDetector.LANG_SHELL to SHELL_KEYWORDS
    )

    // Only grammar-introducing/control words are candidates. Built-ins and APIs are intentionally
    // excluded because they overlap heavily with legitimate user-defined identifiers.
    private val structuralCandidates = setOf(
        "class", "interface", "struct", "enum", "fun", "fn", "func", "function", "def", "return",
        "if", "else", "elif", "elseif", "for", "foreach", "while", "switch", "match", "case",
        "try", "catch", "finally", "throw", "import", "from", "package", "namespace", "public",
        "private", "protected", "static", "const", "let", "var", "val", "type", "impl", "trait",
        "pub", "async", "await", "extends", "implements", "using", "namespace", "module", "protocol",
        "extension", "guard", "unless", "until", "begin", "rescue", "require", "include"
    )

    private val wordPattern = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*")

    fun getKeywordsForLanguage(language: String): Set<String> = keywordSets[language] ?: emptySet()

    fun findMisspellings(text: String, language: String): List<MisspelledKeyword> {
        val keywords = getKeywordsForLanguage(language)
        if (text.isEmpty() || keywords.isEmpty()) return emptyList()

        val ignored = buildIgnoredMask(text, language)
        val matcher = wordPattern.matcher(text)
        val caseInsensitive = language in setOf(LanguageDetector.LANG_SQL, LanguageDetector.LANG_HTML, LanguageDetector.LANG_CSS, LanguageDetector.LANG_SCSS)
        val exact = if (caseInsensitive) keywords.mapTo(HashSet()) { it.lowercase() } else keywords
        val result = ArrayList<MisspelledKeyword>()

        while (matcher.find()) {
            val start = matcher.start()
            val end = matcher.end()
            if (ignored[start]) continue
            val word = matcher.group()
            val lower = word.lowercase()
            if ((if (caseInsensitive) lower in exact else word in exact) || word.length < 3 || word.length > 20) continue
            if (!isAtStatementStart(text, start)) continue

            val suggestion = findClosestKeyword(lower, keywords) ?: continue
            val suggestedWord = suggestion.lowercase()
            if (suggestedWord !in structuralCandidates) continue

            val next = nextNonWhitespace(text, end)
            val nextChar = if (next < text.length) text[next] else '\u0000'
            val operandKeywords = setOf("return", "throw", "yield", "break", "continue", "import", "from", "package", "using", "extends", "implements", "await", "async", "pub", "public", "private", "protected", "static", "const", "let", "var", "val", "type", "impl", "trait", "namespace", "module", "require", "include")
            val likelyKeywordPosition =
                (nextChar == '(' && parenthesizedControlBlock(text, next)) ||
                nextChar == ':' || nextChar == '{' || nextChar == '\u0000' ||
                (suggestedWord in operandKeywords && nextChar.isLetter()) ||
                (nextChar.isLetter() && nextWordLooksLikeDeclaration(text, next))
            if (!likelyKeywordPosition) continue
            result += MisspelledKeyword(word, start, end, suggestion)
        }
        return result
    }

    private fun isAtStatementStart(text: String, start: Int): Boolean {
        val lineStart = text.lastIndexOf('\n', (start - 1).coerceAtLeast(0)) + 1
        return text.substring(lineStart, start).all { it == ' ' || it == '\t' || it == '\r' }
    }

    private fun nextNonWhitespace(text: String, from: Int): Int {
        var i = from
        while (i < text.length && text[i].isWhitespace()) i++
        return i
    }

    private fun parenthesizedControlBlock(text: String, openParen: Int): Boolean {
        var depth = 0
        var i = openParen
        while (i < text.length) {
            when (text[i]) {
                '(' -> depth++
                ')' -> {
                    depth--
                    if (depth == 0) {
                        val after = nextNonWhitespace(text, i + 1)
                        return after < text.length && (text[after] == '{' || text[after] == ':')
                    }
                }
                '\n', ';' -> if (depth == 0) return false
            }
            i++
        }
        return false
    }

    private fun nextWordLooksLikeDeclaration(text: String, start: Int): Boolean {
        val matcher = wordPattern.matcher(text)
        matcher.region(start, text.length)
        if (!matcher.find()) return false
        val after = nextNonWhitespace(text, matcher.end())
        return after < text.length && (text[after] == '(' || text[after] == '{' || text[after] == ':')
    }

    /** Marks comments and string literals so their contents are never spellchecked. */
    private fun buildIgnoredMask(text: String, language: String): BooleanArray {
        val ignored = BooleanArray(text.length)
        val hashComments = language in setOf(LanguageDetector.LANG_PYTHON, LanguageDetector.LANG_RUBY, LanguageDetector.LANG_SHELL, LanguageDetector.LANG_PHP)
        val html = language == LanguageDetector.LANG_HTML
        val sql = language == LanguageDetector.LANG_SQL
        val slashComments = language !in setOf(LanguageDetector.LANG_PYTHON, LanguageDetector.LANG_RUBY, LanguageDetector.LANG_SHELL, LanguageDetector.LANG_HTML)
        var i = 0
        var quote = '\u0000'
        var triple = false
        var lineComment = false
        var blockComment = false

        while (i < text.length) {
            val c = text[i]
            val n = if (i + 1 < text.length) text[i + 1] else '\u0000'

            if (lineComment) {
                ignored[i] = true
                if (c == '\n') lineComment = false
                i++; continue
            }
            if (blockComment) {
                ignored[i] = true
                if (c == '*' && n == '/') {
                    if (i + 1 < text.length) ignored[i + 1] = true
                    i += 2; blockComment = false
                } else i++
                continue
            }
            if (quote != '\u0000') {
                ignored[i] = true
                if (c == '\\' && i + 1 < text.length) {
                    ignored[i + 1] = true; i += 2; continue
                }
                if (triple && i + 2 < text.length && text[i] == quote && text[i + 1] == quote && text[i + 2] == quote) {
                    ignored[i + 1] = true; ignored[i + 2] = true; i += 3; quote = '\u0000'; triple = false; continue
                }
                if (!triple && c == quote) quote = '\u0000'
                i++; continue
            }

            if (html && text.startsWith("<!--", i)) {
                val close = text.indexOf("-->", i + 4).let { if (it < 0) text.length else it + 3 }
                for (p in i until close) ignored[p] = true
                i = close; continue
            }
            if (slashComments && c == '/' && n == '/') { lineComment = true; ignored[i] = true; ignored[i + 1] = true; i += 2; continue }
            if ((slashComments || sql) && c == '/' && n == '*') { blockComment = true; ignored[i] = true; ignored[i + 1] = true; i += 2; continue }
            if (sql && c == '-' && n == '-') { lineComment = true; ignored[i] = true; ignored[i + 1] = true; i += 2; continue }
            if (hashComments && c == '#') { lineComment = true; ignored[i] = true; i++; continue }

            if (language in setOf(LanguageDetector.LANG_PYTHON, LanguageDetector.LANG_KOTLIN, LanguageDetector.LANG_JAVA, LanguageDetector.LANG_DART) &&
                (text.startsWith("'''", i) || text.startsWith("\"\"\"", i))) {
                quote = c; triple = true; ignored[i] = true; ignored[i + 1] = true; ignored[i + 2] = true; i += 3; continue
            }
            if (language == LanguageDetector.LANG_RUST && c == '\'' && !looksLikeRustCharLiteral(text, i)) {
                // Rust lifetime / label apostrophe (e.g. &'a) is not a string delimiter.
                i++
                continue
            }
            if (c == '\'' || c == '"' || (c == '`' && language in setOf(LanguageDetector.LANG_JAVASCRIPT, LanguageDetector.LANG_TYPESCRIPT, LanguageDetector.LANG_KOTLIN, LanguageDetector.LANG_GO))) {
                quote = c; ignored[i] = true; i++; continue
            }
            i++
        }
        return ignored
    }

    private fun looksLikeRustCharLiteral(text: String, start: Int): Boolean {
        val closing = text.indexOf('\'', start + 1)
        if (closing < 0 || closing - start > 10) return false
        return !text.substring(start + 1, closing).contains('\n') && closing > start + 1
    }

    private fun findClosestKeyword(word: String, keywords: Set<String>): String? {
        val maxDistance = if (word.length <= 5) 1 else 2
        var best: String? = null
        var bestDistance = maxDistance + 1
        for (keyword in keywords) {
            val candidate = keyword.lowercase()
            if (candidate !in structuralCandidates) continue
            if (kotlin.math.abs(word.length - candidate.length) > maxDistance) continue
            if (word.first() != candidate.first() && word.last() != candidate.last()) continue
            val distance = levenshteinDistance(word, candidate)
            if (distance in 1 until bestDistance) {
                best = keyword
                bestDistance = distance
            }
        }
        return best
    }

    fun levenshteinDistance(s1: String, s2: String): Int {
        if (s1.isEmpty()) return s2.length
        if (s2.isEmpty()) return s1.length
        var previous = IntArray(s2.length + 1) { it }
        var current = IntArray(s2.length + 1)
        for (i in s1.indices) {
            current[0] = i + 1
            for (j in s2.indices) {
                current[j + 1] = if (s1[i] == s2[j]) previous[j] else 1 + minOf(previous[j], previous[j + 1], current[j])
            }
            val swap = previous; previous = current; current = swap
        }
        return previous[s2.length]
    }
}
