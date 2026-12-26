package com.codeeditor.app.lsp

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

data class LspTextRange(
    val startLine: Int,
    val startCharacter: Int,
    val endLine: Int,
    val endCharacter: Int
)

data class LspTextEdit(
    val range: LspTextRange,
    val newText: String
)

data class LspDiagnostic(
    val line: Int,
    val character: Int,
    val endLine: Int,
    val endCharacter: Int,
    val severity: Int?,
    val code: String?,
    val source: String?,
    val message: String
)

data class LspCompletionItem(
    val label: String,
    val detail: String?,
    val insertText: String?,
    val kind: Int?,
    val sortText: String?,
    val documentation: String?,
    val editRange: LspTextRange? = null
)

data class LspLocation(
    val uri: String,
    val startLine: Int,
    val startCharacter: Int,
    val endLine: Int,
    val endCharacter: Int
)

data class LspSymbol(
    val name: String,
    val kind: Int,
    val uri: String?,
    val startLine: Int,
    val startCharacter: Int,
    val detail: String? = null
)

data class LspWorkspaceEdit(
    val changes: Map<String, List<LspTextEdit>>
)

data class LspSignatureHelp(
    val label: String,
    val documentation: String?,
    val activeParameter: Int
)

data class LspCodeAction(
    val title: String,
    val kind: String?,
    val edit: LspWorkspaceEdit?
)

/** Converts Kotlin/Compose UTF-16 offsets to and from LSP UTF-16 line/character positions. */
object LspTextPosition {
    fun lineCharacterAt(text: String, offset: Int): Pair<Int, Int> {
        val safe = offset.coerceIn(0, text.length)
        var line = 0
        var lineStart = 0
        for (index in 0 until safe) {
            if (text[index] == '\n') {
                line += 1
                lineStart = index + 1
            }
        }
        return line to (safe - lineStart)
    }

    fun offsetAt(text: String, line: Int, character: Int): Int {
        val targetLine = line.coerceAtLeast(0)
        var currentLine = 0
        var lineStart = 0
        while (lineStart < text.length && currentLine < targetLine) {
            if (text[lineStart] == '\n') currentLine += 1
            lineStart += 1
        }
        var lineEnd = text.indexOf('\n', lineStart).let { if (it < 0) text.length else it }
        if (lineEnd > lineStart && text[lineEnd - 1] == '\r') lineEnd -= 1
        return (lineStart + character.coerceAtLeast(0)).coerceAtMost(lineEnd)
    }

    /**
     * Computes a single minimal incremental contentChange object using UTF-16 positions,
     * preserving UTF-16 surrogate pairs (emoji) and BMP scripts (e.g. Bengali).
     */
    fun incrementalChange(oldText: String, newText: String): JSONObject {
        var prefix = 0
        val minLen = minOf(oldText.length, newText.length)
        while (prefix < minLen && oldText[prefix] == newText[prefix]) prefix += 1
        if (prefix > 0 && prefix < oldText.length && Character.isLowSurrogate(oldText[prefix])) prefix -= 1
        if (prefix > 0 && prefix < newText.length && Character.isLowSurrogate(newText[prefix])) prefix -= 1

        var suffix = 0
        while (suffix < oldText.length - prefix &&
            suffix < newText.length - prefix &&
            oldText[oldText.lastIndex - suffix] == newText[newText.lastIndex - suffix]
        ) suffix += 1
        val oldSuffixStart = oldText.length - suffix
        val newSuffixStart = newText.length - suffix
        if (suffix > 0 && oldSuffixStart < oldText.length && Character.isLowSurrogate(oldText[oldSuffixStart])) suffix -= 1
        if (suffix > 0 && newSuffixStart < newText.length && Character.isLowSurrogate(newText[newSuffixStart])) suffix -= 1

        val oldEnd = oldText.length - suffix
        val newEnd = newText.length - suffix
        val (startLine, startChar) = lineCharacterAt(oldText, prefix)
        val (endLine, endChar) = lineCharacterAt(oldText, oldEnd)
        val range = JSONObject()
            .put("start", JSONObject().put("line", startLine).put("character", startChar))
            .put("end", JSONObject().put("line", endLine).put("character", endChar))
        return JSONObject()
            .put("range", range)
            .put("text", newText.substring(prefix, newEnd))
    }

    /** Applies LSP TextEdits safely from end to start so earlier offsets remain valid. */
    fun applyTextEdits(text: String, edits: List<LspTextEdit>): String {
        if (edits.isEmpty()) return text
        val resolved = edits.map { edit ->
            val start = offsetAt(text, edit.range.startLine, edit.range.startCharacter)
            val end = offsetAt(text, edit.range.endLine, edit.range.endCharacter).coerceAtLeast(start)
            Triple(start, end, edit.newText)
        }.sortedWith(compareByDescending<Triple<Int, Int, String>> { it.first }.thenByDescending { it.second })

        val builder = StringBuilder(text)
        var lastStart = builder.length
        for ((start, end, replacement) in resolved) {
            if (end > lastStart) continue
            builder.replace(start, end, replacement)
            lastStart = start
        }
        return builder.toString()
    }
}

object LspResponseParser {
    private fun parseRange(range: JSONObject?): LspTextRange? {
        if (range == null) return null
        val start = range.optJSONObject("start") ?: return null
        val end = range.optJSONObject("end") ?: start
        return LspTextRange(
            startLine = start.optInt("line").coerceAtLeast(0),
            startCharacter = start.optInt("character").coerceAtLeast(0),
            endLine = end.optInt("line").coerceAtLeast(0),
            endCharacter = end.optInt("character").coerceAtLeast(0)
        )
    }

    fun completionItems(response: JSONObject): List<LspCompletionItem> {
        val result = response.opt("result")
        val items = when (result) {
            is JSONArray -> result
            is JSONObject -> result.optJSONArray("items") ?: JSONArray()
            else -> JSONArray()
        }
        return buildList {
            for (index in 0 until items.length()) {
                val item = items.optJSONObject(index) ?: continue
                val label = item.optString("label").takeIf { it.isNotBlank() } ?: continue
                val documentation = when (val doc = item.opt("documentation")) {
                    is String -> doc
                    is JSONObject -> doc.optString("value").takeIf { it.isNotBlank() }
                    else -> null
                }
                val textEdit = item.optJSONObject("textEdit")
                val editRange = parseRange(
                    textEdit?.optJSONObject("range")
                        ?: textEdit?.optJSONObject("replace")
                        ?: textEdit?.optJSONObject("insert")
                )
                val rawInsertText = textEdit?.optString("newText")?.takeIf { it.isNotBlank() }
                    ?: item.optString("insertText").takeIf { it.isNotBlank() } ?: label
                val insertText = if (item.optInt("insertTextFormat", 1) == 2) stripSnippet(rawInsertText) else rawInsertText
                add(LspCompletionItem(
                    label = label,
                    detail = item.optString("detail").takeIf { it.isNotBlank() },
                    insertText = insertText,
                    kind = if (item.has("kind")) item.optInt("kind") else null,
                    sortText = item.optString("sortText").takeIf { it.isNotBlank() },
                    documentation = documentation,
                    editRange = editRange
                ))
            }
        }.sortedWith(compareBy<LspCompletionItem> { it.sortText ?: it.label }.thenBy { it.label })
    }

    fun hoverText(response: JSONObject): String? {
        val result = response.optJSONObject("result") ?: return null
        val contents = result.opt("contents") ?: return null
        return when (contents) {
            is String -> contents.takeIf { it.isNotBlank() }
            is JSONObject -> contents.optString("value").takeIf { it.isNotBlank() }
            is JSONArray -> buildList {
                for (i in 0 until contents.length()) {
                    val entry = contents.opt(i)
                    when (entry) {
                        is String -> if (entry.isNotBlank()) add(entry)
                        is JSONObject -> entry.optString("value").takeIf { it.isNotBlank() }?.let(::add)
                    }
                }
            }.joinToString("\n\n").takeIf { it.isNotBlank() }
            else -> null
        }
    }

    fun textEdits(response: JSONObject): List<LspTextEdit> {
        val result = response.optJSONArray("result") ?: return emptyList()
        return parseTextEditArray(result)
    }

    private fun parseTextEditArray(array: JSONArray): List<LspTextEdit> = buildList {
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val range = parseRange(obj.optJSONObject("range")) ?: continue
            val newText = obj.optString("newText")
            add(LspTextEdit(range, newText))
        }
    }

    fun symbols(response: JSONObject): List<LspSymbol> {
        val result = response.optJSONArray("result") ?: return emptyList()
        val out = mutableListOf<LspSymbol>()
        fun collect(items: JSONArray, fallbackUri: String?) {
            for (i in 0 until items.length()) {
                val obj = items.optJSONObject(i) ?: continue
                val name = obj.optString("name").takeIf { it.isNotBlank() } ?: continue
                val kind = obj.optInt("kind", 0)
                val location = obj.optJSONObject("location")
                val uri = location?.optString("uri")?.takeIf { it.isNotBlank() } ?: fallbackUri
                val range = parseRange(
                    location?.optJSONObject("range")
                        ?: obj.optJSONObject("selectionRange")
                        ?: obj.optJSONObject("range")
                )
                out.add(
                    LspSymbol(
                        name = name,
                        kind = kind,
                        uri = uri,
                        startLine = range?.startLine ?: 0,
                        startCharacter = range?.startCharacter ?: 0,
                        detail = obj.optString("detail").takeIf { it.isNotBlank() }
                    )
                )
                obj.optJSONArray("children")?.let { collect(it, uri) }
            }
        }
        collect(result, null)
        return out
    }

    fun workspaceEdit(response: JSONObject): LspWorkspaceEdit? = parseWorkspaceEditObject(response.optJSONObject("result"))

    private fun parseWorkspaceEditObject(obj: JSONObject?): LspWorkspaceEdit? {
        if (obj == null) return null
        val map = linkedMapOf<String, MutableList<LspTextEdit>>()
        obj.optJSONObject("changes")?.let { changes ->
            val keys = changes.keys()
            while (keys.hasNext()) {
                val uri = keys.next()
                val edits = changes.optJSONArray(uri)?.let(::parseTextEditArray).orEmpty()
                if (edits.isNotEmpty()) map.getOrPut(uri) { mutableListOf() }.addAll(edits)
            }
        }
        obj.optJSONArray("documentChanges")?.let { docChanges ->
            for (i in 0 until docChanges.length()) {
                val item = docChanges.optJSONObject(i) ?: continue
                val uri = item.optJSONObject("textDocument")?.optString("uri")?.takeIf { it.isNotBlank() } ?: continue
                val edits = item.optJSONArray("edits")?.let(::parseTextEditArray).orEmpty()
                if (edits.isNotEmpty()) map.getOrPut(uri) { mutableListOf() }.addAll(edits)
            }
        }
        return if (map.isEmpty()) null else LspWorkspaceEdit(map)
    }

    fun signatureHelp(response: JSONObject): LspSignatureHelp? {
        val result = response.optJSONObject("result") ?: return null
        val signatures = result.optJSONArray("signatures") ?: return null
        if (signatures.length() == 0) return null
        val activeSigIndex = result.optInt("activeSignature", 0).coerceIn(0, signatures.length() - 1)
        val sig = signatures.optJSONObject(activeSigIndex) ?: return null
        val label = sig.optString("label").takeIf { it.isNotBlank() } ?: return null
        val doc = when (val raw = sig.opt("documentation")) {
            is String -> raw.takeIf { it.isNotBlank() }
            is JSONObject -> raw.optString("value").takeIf { it.isNotBlank() }
            else -> null
        }
        return LspSignatureHelp(label, doc, result.optInt("activeParameter", 0).coerceAtLeast(0))
    }

    fun codeActions(response: JSONObject): List<LspCodeAction> {
        val result = response.optJSONArray("result") ?: return emptyList()
        return buildList {
            for (i in 0 until result.length()) {
                val obj = result.optJSONObject(i) ?: continue
                val title = obj.optString("title").takeIf { it.isNotBlank() } ?: continue
                add(
                    LspCodeAction(
                        title = title,
                        kind = obj.optString("kind").takeIf { it.isNotBlank() },
                        edit = parseWorkspaceEditObject(obj.optJSONObject("edit"))
                    )
                )
            }
        }
    }

    fun locations(response: JSONObject): List<LspLocation> {
        val result = response.opt("result")
        val values = when (result) {
            is JSONArray -> result
            is JSONObject -> JSONArray().put(result)
            else -> JSONArray()
        }
        return buildList {
            for (index in 0 until values.length()) {
                val item = values.optJSONObject(index) ?: continue
                val uri = item.optString("uri").takeIf { it.isNotBlank() }
                    ?: item.optString("targetUri").takeIf { it.isNotBlank() } ?: continue
                val range = item.optJSONObject("range") ?: item.optJSONObject("targetSelectionRange")
                    ?: item.optJSONObject("targetRange") ?: continue
                val start = range.optJSONObject("start") ?: continue
                val end = range.optJSONObject("end") ?: start
                add(LspLocation(uri, start.optInt("line"), start.optInt("character"), end.optInt("line"), end.optInt("character")))
            }
        }
    }

    private fun stripSnippet(value: String): String {
        val defaults = Regex("\\$\\{\\d+:([^}]+)}").replace(value, "$1")
        return Regex("\\$\\{\\d+}").replace(defaults, "").replace("$0", "")
    }

    fun diagnostics(notification: JSONObject): Pair<String, List<LspDiagnostic>>? {
        if (notification.optString("method") != "textDocument/publishDiagnostics") return null
        val params = notification.optJSONObject("params") ?: return null
        val uri = params.optString("uri").takeIf { it.isNotBlank() } ?: return null
        val diagnostics = params.optJSONArray("diagnostics") ?: JSONArray()
        val parsed = buildList {
            for (index in 0 until diagnostics.length()) {
                val item = diagnostics.optJSONObject(index) ?: continue
                val range = item.optJSONObject("range") ?: continue
                val start = range.optJSONObject("start") ?: continue
                val end = range.optJSONObject("end") ?: start
                val message = item.optString("message")
                if (message.isBlank()) continue
                val code = when (val rawCode = item.opt("code")) {
                    is String -> rawCode
                    is Number -> rawCode.toString()
                    else -> null
                }
                add(LspDiagnostic(
                    line = start.optInt("line").coerceAtLeast(0),
                    character = start.optInt("character").coerceAtLeast(0),
                    endLine = end.optInt("line").coerceAtLeast(0),
                    endCharacter = end.optInt("character").coerceAtLeast(0),
                    severity = if (item.has("severity")) item.optInt("severity") else null,
                    code = code,
                    source = item.optString("source").takeIf { it.isNotBlank() },
                    message = message
                ))
            }
        }
        return uri to parsed
    }
}

/** Thread-safe per-document diagnostics state fed by publishDiagnostics notifications. */
class LspDiagnosticsStore {
    private val mutable = MutableStateFlow<Map<String, List<LspDiagnostic>>>(emptyMap())
    private val versions = mutableMapOf<String, Int>()
    val documents: StateFlow<Map<String, List<LspDiagnostic>>> = mutable.asStateFlow()

    @Synchronized
    fun accept(notification: JSONObject) {
        val update = LspResponseParser.diagnostics(notification) ?: return
        val params = notification.optJSONObject("params")
        val version = params?.optInt("version", -1) ?: -1
        val previousVersion = versions[update.first] ?: -1
        if (version >= 0 && previousVersion > version) return
        if (version >= 0) versions[update.first] = version
        mutable.value = if (update.second.isEmpty()) mutable.value - update.first
        else mutable.value + (update.first to update.second)
    }

    @Synchronized fun clear(uri: String) { versions.remove(uri); mutable.value = mutable.value - uri }
    @Synchronized fun clearAll() { versions.clear(); mutable.value = emptyMap() }
}
