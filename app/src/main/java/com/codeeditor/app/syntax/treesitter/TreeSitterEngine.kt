package com.codeeditor.app.syntax.treesitter

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import com.codeeditor.app.util.LanguageDetector
import java.util.LinkedHashMap
import java.util.concurrent.ConcurrentHashMap

/**
 * Grammar-backed, incremental Tree-sitter bridge.
 *
 * Existing AndroidIDE grammar AARs are used for Python/C/C++/Java/Kotlin/JSON/XML.
 * Additional upstream grammars are compiled into libmxh_grammars.so by the app's CMake build.
 * The runtime remains fully local after installation.
 */
object TreeSitterEngine {
    data class ParseSummary(
        val available: Boolean,
        val rootType: String? = null,
        val hasSyntaxError: Boolean = false,
        val nodeCount: Int = 0,
        val message: String? = null
    )

    private data class Grammar(val className: String? = null, val nativeId: String? = null)
    private data class Session(
        val grammarIdentity: String,
        val parser: Any,
        var tree: Any?,
        var source: String
    )

    private val grammars = mapOf(
        LanguageDetector.LANG_PYTHON to Grammar(className = "com.itsaky.androidide.treesitter.TreeSitterPython"),
        LanguageDetector.LANG_C to Grammar(className = "com.itsaky.androidide.treesitter.TreeSitterC"),
        LanguageDetector.LANG_CPP to Grammar(className = "com.itsaky.androidide.treesitter.TreeSitterCpp"),
        LanguageDetector.LANG_JAVA to Grammar(className = "com.itsaky.androidide.treesitter.TreeSitterJava"),
        LanguageDetector.LANG_KOTLIN to Grammar(className = "com.itsaky.androidide.treesitter.TreeSitterKotlin"),
        LanguageDetector.LANG_JSON to Grammar(className = "com.itsaky.androidide.treesitter.TreeSitterJson"),
        LanguageDetector.LANG_XML to Grammar(className = "com.itsaky.androidide.treesitter.TreeSitterXml"),
        LanguageDetector.LANG_JAVASCRIPT to Grammar(nativeId = "javascript"),
        LanguageDetector.LANG_TYPESCRIPT to Grammar(nativeId = "typescript"),
        LanguageDetector.LANG_GO to Grammar(nativeId = "go"),
        LanguageDetector.LANG_RUST to Grammar(nativeId = "rust"),
        LanguageDetector.LANG_HTML to Grammar(nativeId = "html"),
        LanguageDetector.LANG_CSS to Grammar(nativeId = "css"),
        LanguageDetector.LANG_SCSS to Grammar(nativeId = "scss"),
        LanguageDetector.LANG_DART to Grammar(nativeId = "dart"),
        LanguageDetector.LANG_PHP to Grammar(nativeId = "php"),
        LanguageDetector.LANG_RUBY to Grammar(nativeId = "ruby"),
        LanguageDetector.LANG_SWIFT to Grammar(nativeId = "swift"),
        LanguageDetector.LANG_SQL to Grammar(nativeId = "sql"),
        LanguageDetector.LANG_SHELL to Grammar(nativeId = "bash"),
        LanguageDetector.LANG_YAML to Grammar(nativeId = "yaml"),
        LanguageDetector.LANG_TOML to Grammar(nativeId = "toml"),
        LanguageDetector.LANG_MARKDOWN to Grammar(nativeId = "markdown"),
        LanguageDetector.LANG_LUA to Grammar(nativeId = "lua")
    )

    private val availability = ConcurrentHashMap<String, Boolean>()
    private val sessions = object : LinkedHashMap<String, Session>(16, 0.75f, true) {}

    @Volatile private var cachedNodeGetType: java.lang.reflect.Method? = null
    @Volatile private var cachedNodeGetStartByte: java.lang.reflect.Method? = null
    @Volatile private var cachedNodeGetEndByte: java.lang.reflect.Method? = null
    @Volatile private var cachedNodeGetChildCount: java.lang.reflect.Method? = null
    @Volatile private var cachedNodeGetChild: java.lang.reflect.Method? = null

    fun supportedLanguages(): Set<String> = grammars.keys

    fun aarBackedLanguages(): Set<String> = grammars.filterValues { it.className != null }.keys

    fun extraNativeLanguages(): Set<String> = grammars.filterValues { it.nativeId != null }.keys

    @Synchronized
    fun activeSessionCount(): Int = sessions.size

    @Synchronized
    fun isAvailable(language: String): Boolean = availability[language] ?: runCatching {
        createLanguage(language, "")
        true
    }.getOrDefault(false).also { availability[language] = it }

    @Synchronized
    fun resetAvailabilityCache() {
        availability.clear()
    }

    /**
     * Apply Tree-sitter captures using an incremental per-document parse session.
     * documentKey should be a stable URI/path so different tabs never share a syntax tree.
     */
    @Synchronized
    fun applyHighlighting(
        source: String,
        language: String,
        documentKey: String,
        builder: AnnotatedString.Builder
    ) {
        if (source.isEmpty() || source.length > MAX_PARSE_CHARS) return
        if (language !in grammars || availability[language] == false) return
        val session = try {
            sessionFor(documentKey.ifBlank { language }, language, source)
        } catch (_: GrammarUnavailableException) {
            availability[language] = false
            return
        } catch (_: Throwable) {
            return
        }
        runCatching {
            val tree = session.tree ?: return
            val root = tree.javaClass.getMethod("getRootNode").invoke(tree)
            val offsetMap = utf16ByteToUtf16Map(source)
            walk(root, offsetMap, builder, 0, intArrayOf(0))
        }
    }

    /** Backward-compatible overload for callers without a document identity. */
    fun applyHighlighting(source: String, language: String, builder: AnnotatedString.Builder) =
        applyHighlighting(source, language, language, builder)

    @Synchronized
    fun releaseDocument(documentKey: String) {
        sessions.remove(documentKey)?.let(::closeSession)
    }

    @Synchronized
    fun clearSessions() {
        sessions.values.forEach(::closeSession)
        sessions.clear()
    }

    fun inspect(source: String, language: String, documentKey: String = ""): ParseSummary {
        if (source.length > MAX_PARSE_CHARS) return ParseSummary(false, message = "Document exceeds parser safety limit")
        if (language !in grammars) return ParseSummary(false, message = "No Tree-sitter grammar for $language")
        return runCatching {
            val languageObject = createLanguage(language, documentKey)
            val parserClass = Class.forName(TS_PARSER)
            val parser = parserClass.getMethod("create").invoke(null)
            try {
                parserClass.methods.first { it.name == "setLanguage" && it.parameterCount == 1 }
                    .invoke(parser, languageObject)
                val tree = parserClass.getMethod("parseString", String::class.java).invoke(parser, source)
                try {
                    val root = tree.javaClass.getMethod("getRootNode").invoke(tree)
                    val count = intArrayOf(0)
                    val error = booleanArrayOf(false)
                    walkSummary(root, count, error, 0)
                    ParseSummary(true, callString(root, "getType"), error[0], count[0])
                } finally {
                    closeNative(tree)
                }
            } finally {
                closeNative(parser)
            }
        }.getOrElse { ParseSummary(false, message = it.cause?.message ?: it.message) }
    }

    private class GrammarUnavailableException(message: String, cause: Throwable? = null) :
        RuntimeException(message, cause)

    private fun sessionFor(key: String, language: String, source: String): Session {
        val grammar = grammarFor(language, key)
        val grammarIdentity = grammar.nativeId ?: grammar.className.orEmpty()
        var session = sessions[key]
        if (session != null && session.grammarIdentity != grammarIdentity) {
            sessions.remove(key)
            closeSession(session)
            session = null
        }
        if (session == null) {
            val languageObject = try {
                createLanguage(language, key)
            } catch (error: Throwable) {
                throw GrammarUnavailableException(error.message ?: "Grammar unavailable: $language", error)
            }
            val parserClass = Class.forName(TS_PARSER)
            val parser = parserClass.getMethod("create").invoke(null)
            parserClass.methods.first { it.name == "setLanguage" && it.parameterCount == 1 }
                .invoke(parser, languageObject)
            val tree = parserClass.getMethod("parseString", String::class.java).invoke(parser, source)
            session = Session(grammarIdentity, parser, tree, source)
            sessions[key] = session
            evictOldSessions()
            return session
        }
        if (session.source != source) incrementalReparse(session, source)
        return session
    }

    private fun incrementalReparse(session: Session, newSource: String) {
        val oldTree = session.tree
        if (oldTree == null) {
            val fresh = session.parser.javaClass.getMethod("parseString", String::class.java)
                .invoke(session.parser, newSource)
            session.tree = fresh
            session.source = newSource
            return
        }
        try {
            val edit = createInputEdit(session.source, newSource)
            val editClass = Class.forName("com.itsaky.androidide.treesitter.TSInputEdit")
            oldTree.javaClass.getMethod("edit", editClass).invoke(oldTree, edit)
            val parseMethod = session.parser.javaClass.getMethod(
                "parseString", oldTree.javaClass, String::class.java
            )
            val newTree = parseMethod.invoke(session.parser, oldTree, newSource)
                ?: error("Tree-sitter incremental parse returned null")
            session.tree = newTree
            session.source = newSource
            closeNative(oldTree)
        } catch (_: Throwable) {
            // A failed/mismatched edit must never corrupt the editor: rebuild a clean tree.
            val fresh = session.parser.javaClass.getMethod("parseString", String::class.java)
                .invoke(session.parser, newSource)
            session.tree = fresh
            session.source = newSource
            closeNative(oldTree)
        }
    }

    private fun createInputEdit(oldSource: String, newSource: String): Any {
        val range = TreeSitterEditCoordinates.calculate(oldSource, newSource)
        val pointClass = Class.forName("com.itsaky.androidide.treesitter.TSPoint")
        val pointFactory = pointClass.getMethod("create", Int::class.javaPrimitiveType, Int::class.javaPrimitiveType)
        fun point(value: Pair<Int, Int>): Any = pointFactory.invoke(null, value.first, value.second)
        val inputEditClass = Class.forName("com.itsaky.androidide.treesitter.TSInputEdit")
        val factory = inputEditClass.getMethod(
            "create",
            Int::class.javaPrimitiveType, Int::class.javaPrimitiveType, Int::class.javaPrimitiveType,
            pointClass, pointClass, pointClass
        )
        // AndroidIDE's binding supplies Tree-sitter with UTF-16LE input; byte offsets and columns
        // therefore use two bytes per UTF-16 code unit (including surrogate pairs).
        return factory.invoke(
            null,
            range.startByte,
            range.oldEndByte,
            range.newEndByte,
            point(range.startPoint),
            point(range.oldEndPoint),
            point(range.newEndPoint)
        )
    }

    private fun grammarFor(language: String, documentKey: String): Grammar {
        if (language == LanguageDetector.LANG_TYPESCRIPT &&
            documentKey.substringAfterLast('#').lowercase().endsWith(".tsx")) {
            return Grammar(nativeId = "tsx")
        }
        return grammars[language] ?: error("No Tree-sitter grammar for $language")
    }

    private fun createLanguage(language: String, documentKey: String): Any {
        val grammar = grammarFor(language, documentKey)
        val treeSitterClass = Class.forName(TS_RUNTIME)
        treeSitterClass.getMethod("loadLibrary").invoke(null)
        if (grammar.className != null) {
            val grammarClass = Class.forName(grammar.className)
            val factory = grammarClass.methods.firstOrNull {
                java.lang.reflect.Modifier.isStatic(it.modifiers) &&
                    it.name in setOf("getLanguage", "language") && it.parameterCount == 0
            } ?: grammarClass.methods.firstOrNull {
                java.lang.reflect.Modifier.isStatic(it.modifiers) && it.parameterCount == 0 &&
                    it.returnType.simpleName == "TSLanguage"
            } ?: error("Grammar factory not found: ${grammar.className}")
            return factory.invoke(null)
        }

        check(NativeGrammarBridge.isLoaded()) { "Native Tree-sitter grammar library not bundled: ${grammar.nativeId} ($documentKey)" }
        val pointer = NativeGrammarBridge.getLanguage(grammar.nativeId ?: error("Missing native grammar id"))
        check(pointer != 0L) { "Native Tree-sitter grammar unavailable: ${grammar.nativeId} ($documentKey)" }
        val languageClass = Class.forName("com.itsaky.androidide.treesitter.TSLanguage")
        return languageClass.getMethod("create", String::class.java, Long::class.javaPrimitiveType)
            .invoke(null, grammar.nativeId, pointer)
    }

    private fun evictOldSessions() {
        while (sessions.size > MAX_OPEN_SESSIONS) {
            val eldest = sessions.entries.iterator().next()
            sessions.remove(eldest.key)
            closeSession(eldest.value)
        }
    }

    private fun closeSession(session: Session) {
        closeNative(session.tree)
        closeNative(session.parser)
        session.tree = null
    }

    private fun closeNative(value: Any?) {
        if (value == null) return
        runCatching { value.javaClass.methods.firstOrNull { it.name == "close" && it.parameterCount == 0 }?.invoke(value) }
    }

    private fun ensureNodeMethods(nodeClass: Class<*>) {
        if (cachedNodeGetType != null) return
        cachedNodeGetType = runCatching { nodeClass.getMethod("getType") }.getOrNull()
        cachedNodeGetStartByte = runCatching { nodeClass.getMethod("getStartByte") }.getOrNull()
        cachedNodeGetEndByte = runCatching { nodeClass.getMethod("getEndByte") }.getOrNull()
        cachedNodeGetChildCount = runCatching { nodeClass.getMethod("getChildCount") }.getOrNull()
        cachedNodeGetChild = nodeClass.methods.firstOrNull { it.name == "getChild" && it.parameterCount == 1 }
    }

    private fun walk(
        node: Any,
        byteMap: IntArray,
        builder: AnnotatedString.Builder,
        depth: Int,
        visited: IntArray
    ) {
        if (depth > MAX_DEPTH || visited[0]++ >= MAX_NODES) return
        ensureNodeMethods(node.javaClass)
        val type = runCatching { cachedNodeGetType?.invoke(node) as? String }.getOrNull() ?: return
        val startByte = runCatching { (cachedNodeGetStartByte?.invoke(node) as? Number)?.toInt() }.getOrNull() ?: 0
        val endByte = runCatching { (cachedNodeGetEndByte?.invoke(node) as? Number)?.toInt() }.getOrNull() ?: startByte
        val start = byteMap.getOrElse(startByte.coerceIn(0, byteMap.lastIndex)) { 0 }
        val end = byteMap.getOrElse(endByte.coerceIn(0, byteMap.lastIndex)) { start }
        if (end > start && type != "ERROR" && type != "MISSING") {
            styleFor(type)?.let { runCatching { builder.addStyle(it, start, end) } }
        }
        val childCount = runCatching { (cachedNodeGetChildCount?.invoke(node) as? Number)?.toInt() }.getOrNull() ?: 0
        val getChild = cachedNodeGetChild ?: return
        for (i in 0 until childCount) {
            val child = runCatching { getChild.invoke(node, i) }.getOrNull() ?: continue
            walk(child, byteMap, builder, depth + 1, visited)
        }
        if (end > start && (type == "ERROR" || type == "MISSING")) {
            runCatching { builder.addStyle(styleFor(type)!!, start, end) }
        }
    }

    private fun walkSummary(node: Any, count: IntArray, error: BooleanArray, depth: Int) {
        if (depth > MAX_DEPTH || count[0] > MAX_NODES) return
        ensureNodeMethods(node.javaClass)
        count[0]++
        val type = runCatching { cachedNodeGetType?.invoke(node) as? String }.getOrNull().orEmpty()
        if (type == "ERROR" || type == "MISSING") error[0] = true
        val children = runCatching { (cachedNodeGetChildCount?.invoke(node) as? Number)?.toInt() }.getOrNull() ?: 0
        val getter = cachedNodeGetChild ?: return
        for (i in 0 until children) {
            val child = runCatching { getter.invoke(node, i) }.getOrNull() ?: continue
            walkSummary(child, count, error, depth + 1)
        }
    }

    private fun styleFor(type: String): SpanStyle? = when {
        type == "ERROR" || type == "MISSING" -> SpanStyle(color = Color(0xFFF14C4C), textDecoration = TextDecoration.Underline)
        type == "comment" || type.endsWith("_comment") -> SpanStyle(color = Color(0xFF6A9955))
        type.contains("string") || type == "string_content" || type == "escape_sequence" -> SpanStyle(color = Color(0xFFCE9178))
        type.contains("number") || type.contains("integer") || type.contains("float") -> SpanStyle(color = Color(0xFFB5CEA8))
        type.contains("type") || type in setOf("class_name", "type_identifier", "primitive_type") -> SpanStyle(color = Color(0xFF4EC9B0), fontWeight = FontWeight.Medium)
        type in KEYWORD_NODE_TYPES || type.endsWith("_keyword") -> SpanStyle(color = Color(0xFFC586C0), fontWeight = FontWeight.SemiBold)
        type == "function" || type.contains("function_name") || type == "method_name" -> SpanStyle(color = Color(0xFFDCDCAA))
        else -> null
    }

    private fun callString(target: Any, method: String): String? =
        runCatching { target.javaClass.getMethod(method).invoke(target) as? String }.getOrNull()

    /** AndroidIDE Tree-sitter binding parses UTF-16LE; native byte offsets map to UTF-16 units. */
    private fun utf16ByteToUtf16Map(source: String): IntArray =
        TreeSitterEditCoordinates.utf16ByteToUtf16Map(source)

    private val KEYWORD_NODE_TYPES = setOf(
        "if", "else", "elif", "for", "while", "return", "def", "class", "import", "from",
        "as", "async", "await", "try", "except", "finally", "with", "pass", "break",
        "continue", "yield", "lambda", "package", "public", "private", "protected", "static",
        "final", "fun", "val", "var", "object", "interface", "when", "is", "in", "new",
        "throw", "catch", "extends", "implements", "true", "false", "null"
    )

    private const val TS_RUNTIME = "com.itsaky.androidide.treesitter.TreeSitter"
    private const val TS_PARSER = "com.itsaky.androidide.treesitter.TSParser"
    private const val MAX_PARSE_CHARS = 2_000_000
    private const val MAX_DEPTH = 128
    private const val MAX_NODES = 250_000
    private const val MAX_OPEN_SESSIONS = 8
}
