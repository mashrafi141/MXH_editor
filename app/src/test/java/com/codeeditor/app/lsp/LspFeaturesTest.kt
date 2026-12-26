package com.codeeditor.app.lsp

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class LspFeaturesTest {
    @Test fun parsesCompletionListAndSortsItems() {
        val response = JSONObject().put("result", JSONObject().put("items", JSONArray()
            .put(JSONObject().put("label", "zebra").put("insertText", "zebra()"))
            .put(JSONObject().put("label", "alpha").put("detail", "function"))))
        val items = LspResponseParser.completionItems(response)
        assertEquals(listOf("alpha", "zebra"), items.map { it.label })
        assertEquals("zebra()", items.last().insertText)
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
