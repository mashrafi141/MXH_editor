package com.codeeditor.app.lsp

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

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
    val documentation: String?
)

data class LspLocation(
    val uri: String,
    val startLine: Int,
    val startCharacter: Int,
    val endLine: Int,
    val endCharacter: Int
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
}

object LspResponseParser {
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
                val rawInsertText = textEdit?.optString("newText")?.takeIf { it.isNotBlank() }
                    ?: item.optString("insertText").takeIf { it.isNotBlank() } ?: label
                val insertText = if (item.optInt("insertTextFormat", 1) == 2) stripSnippet(rawInsertText) else rawInsertText
                add(LspCompletionItem(
                    label = label,
                    detail = item.optString("detail").takeIf { it.isNotBlank() },
                    insertText = insertText,
                    kind = if (item.has("kind")) item.optInt("kind") else null,
                    sortText = item.optString("sortText").takeIf { it.isNotBlank() },
                    documentation = documentation
                ))
            }
        }.sortedWith(compareBy<LspCompletionItem> { it.sortText ?: it.label }.thenBy { it.label })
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
