package com.codeeditor.app.lsp

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LspFeaturesTest {
    @Test fun parsesCompletionListAndSortsItems() {
        val response = JSONObject().put("result", JSONObject().put("items", JSONArray()
            .put(JSONObject().put("label", "zebra").put("insertText", "zebra()"))
            .put(JSONObject().put("label", "alpha").put("detail", "function"))))
        val items = LspResponseParser.completionItems(response)
        assertEquals(listOf("alpha", "zebra"), items.map { it.label })
        assertEquals("zebra()", items.last().insertText)
    }

    @Test fun parsesInsertReplaceEditRange() {
        val response = JSONObject().put("result", JSONArray().put(
            JSONObject()
                .put("label", "println")
                .put("textEdit", JSONObject()
                    .put("newText", "println()")
                    .put("insert", JSONObject()
                        .put("start", JSONObject().put("line", 1).put("character", 0))
                        .put("end", JSONObject().put("line", 1).put("character", 3)))
                    .put("replace", JSONObject()
                        .put("start", JSONObject().put("line", 1).put("character", 0))
                        .put("end", JSONObject().put("line", 1).put("character", 5))))
        ))
        val item = LspResponseParser.completionItems(response).single()
        assertEquals("println()", item.insertText)
        assertEquals(LspTextRange(1, 0, 1, 5), item.editRange)
    }

    @Test fun parsesDefinitionLocation() {
        val response = JSONObject().put("result", JSONObject()
            .put("uri", "file:///project/main.py")
            .put("range", JSONObject()
                .put("start", JSONObject().put("line", 4).put("character", 2))
                .put("end", JSONObject().put("line", 4).put("character", 8))))
        val location = LspResponseParser.locations(response).single()
        assertEquals("file:///project/main.py", location.uri)
        assertEquals(4, location.startLine)
        assertEquals(2, location.startCharacter)
    }

    @Test fun parsesLocationLinkTargetSelectionRange() {
        val response = JSONObject().put("result", JSONArray().put(JSONObject()
            .put("targetUri", "file:///project/src/lib.ts")
            .put("targetRange", JSONObject()
                .put("start", JSONObject().put("line", 8).put("character", 0))
                .put("end", JSONObject().put("line", 8).put("character", 20)))
            .put("targetSelectionRange", JSONObject()
                .put("start", JSONObject().put("line", 8).put("character", 4))
                .put("end", JSONObject().put("line", 8).put("character", 10)))))
        val location = LspResponseParser.locations(response).single()
        assertEquals("file:///project/src/lib.ts", location.uri)
        assertEquals(4, location.startCharacter)
    }

    @Test fun completionSnippetsAreConvertedToPlainEditorText() {
        val response = JSONObject().put("result", JSONArray().put(JSONObject()
            .put("label", "print")
            .put("insertText", "print(\${1:value})\$0")
            .put("insertTextFormat", 2)))
        assertEquals("print(value)", LspResponseParser.completionItems(response).single().insertText)
    }

    @Test fun textPositionsRespectUtf16AndClampToLineEnd() {
        val text = "a😀b\nxyz"
        assertEquals(0 to 3, LspTextPosition.lineCharacterAt(text, 3))
        assertEquals(4, LspTextPosition.offsetAt(text, 0, 99))
        assertEquals(8, LspTextPosition.offsetAt(text, 1, 99))
    }

    @Test fun incrementalChangePreservesBengaliAndEmojiSurrogatePairs() {
        val old = "val s = \"বাংলা 🙂\""
        val updated = "val s = \"হ্যালো 🙃\""
        val change = LspTextPosition.incrementalChange(old, updated)
        val range = change.getJSONObject("range")
        val start = range.getJSONObject("start")
        val end = range.getJSONObject("end")
        val edit = LspTextEdit(
            LspTextRange(start.getInt("line"), start.getInt("character"), end.getInt("line"), end.getInt("character")),
            change.getString("text")
        )
        assertEquals(updated, LspTextPosition.applyTextEdits(old, listOf(edit)))
    }

    @Test fun applyTextEditsHandlesReverseOrderAndUnicode() {
        val original = "alpha বাংলা\nbeta 🙂 gamma"
        val edits = listOf(
            LspTextEdit(LspTextRange(0, 0, 0, 5), "ALPHA"),
            LspTextEdit(LspTextRange(1, 5, 1, 7), "🙃")
        )
        assertEquals("ALPHA বাংলা\nbeta 🙃 gamma", LspTextPosition.applyTextEdits(original, edits))
    }

    @Test fun parsesHoverSymbolsWorkspaceEditSignatureHelpAndCodeActions() {
        val hover = LspResponseParser.hoverText(
            JSONObject().put("result", JSONObject().put("contents", JSONObject().put("kind", "markdown").put("value", "**fn foo()**")))
        )
        assertEquals("**fn foo()**", hover)

        val symbols = LspResponseParser.symbols(
            JSONObject().put("result", JSONArray().put(
                JSONObject()
                    .put("name", "Greeter")
                    .put("kind", 5)
                    .put("selectionRange", JSONObject()
                        .put("start", JSONObject().put("line", 0).put("character", 6))
                        .put("end", JSONObject().put("line", 0).put("character", 13)))
                    .put("children", JSONArray().put(
                        JSONObject()
                            .put("name", "greet")
                            .put("kind", 6)
                            .put("detail", "Unit")
                            .put("selectionRange", JSONObject()
                                .put("start", JSONObject().put("line", 1).put("character", 8))
                                .put("end", JSONObject().put("line", 1).put("character", 13)))
                    ))
            ))
        )
        assertEquals(listOf("Greeter", "greet"), symbols.map { it.name })
        assertEquals("Unit", symbols[1].detail)

        val wsEdit = LspResponseParser.workspaceEdit(
            JSONObject().put("result", JSONObject()
                .put("documentChanges", JSONArray().put(
                    JSONObject()
                        .put("textDocument", JSONObject().put("uri", "file:///a.kt"))
                        .put("edits", JSONArray().put(
                            JSONObject()
                                .put("range", JSONObject()
                                    .put("start", JSONObject().put("line", 0).put("character", 0))
                                    .put("end", JSONObject().put("line", 0).put("character", 3)))
                                .put("newText", "bar")
                        ))
                )))
        )
        assertEquals("bar", wsEdit?.changes?.get("file:///a.kt")?.single()?.newText)

        val sigHelp = LspResponseParser.signatureHelp(
            JSONObject().put("result", JSONObject()
                .put("signatures", JSONArray().put(
                    JSONObject().put("label", "foo(x: Int)").put("documentation", JSONObject().put("value", "Adds one"))
                ))
                .put("activeParameter", 0))
        )
        assertEquals("foo(x: Int)", sigHelp?.label)
        assertEquals("Adds one", sigHelp?.documentation)

        val actions = LspResponseParser.codeActions(
            JSONObject().put("result", JSONArray().put(
                JSONObject().put("title", "Organize imports").put("kind", "source.organizeImports")
            ))
        )
        assertEquals("Organize imports", actions.single().title)
    }

    @Test fun diagnosticsRejectOlderDocumentVersions() {
        val store = LspDiagnosticsStore()
        fun notification(version: Int, message: String) = JSONObject()
            .put("method", "textDocument/publishDiagnostics")
            .put("params", JSONObject().put("uri", "file:///v.py").put("version", version)
                .put("diagnostics", JSONArray().put(JSONObject().put("message", message)
                    .put("range", JSONObject().put("start", JSONObject().put("line", 0).put("character", 0))
                        .put("end", JSONObject().put("line", 0).put("character", 1))))))
        store.accept(notification(4, "new"))
        store.accept(notification(3, "stale"))
        assertEquals("new", store.documents.value["file:///v.py"]?.single()?.message)
    }

    @Test fun parsesAndClearsDiagnostics() {
        val store = LspDiagnosticsStore()
        val notification = JSONObject().put("method", "textDocument/publishDiagnostics")
            .put("params", JSONObject().put("uri", "file:///main.kt").put("diagnostics", JSONArray()
                .put(JSONObject().put("message", "Unresolved reference").put("severity", 1)
                    .put("range", JSONObject().put("start", JSONObject().put("line", 2).put("character", 3))
                        .put("end", JSONObject().put("line", 2).put("character", 7))))))
        store.accept(notification)
        assertEquals("Unresolved reference", store.documents.value["file:///main.kt"]?.single()?.message)
        store.accept(JSONObject().put("method", "textDocument/publishDiagnostics")
            .put("params", JSONObject().put("uri", "file:///main.kt").put("diagnostics", JSONArray())))
        assertNull(store.documents.value["file:///main.kt"])
    }
}
