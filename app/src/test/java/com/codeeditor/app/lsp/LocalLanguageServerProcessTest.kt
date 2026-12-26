package com.codeeditor.app.lsp

import android.net.Uri
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList

/** Host-process integration test for stdio JSON-RPC framing, incremental sync, features, stderr, and crash handling. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LocalLanguageServerProcessTest {
    private fun createMockExecutable(dir: File, script: String = MOCK_LSP_PY): File =
        File(dir, "mock-lsp-${System.nanoTime()}.py").apply {
            parentFile?.mkdirs()
            writeText(script, Charsets.UTF_8)
            setExecutable(true, true)
        }

    @Test fun fullLifecycleAndLspFeaturesOverStdio() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val executable = createMockExecutable(context.cacheDir)
        val diagnostics = LspDiagnosticsStore()
        val notifications = CopyOnWriteArrayList<JSONObject>()
        val client = LocalLanguageServer(
            context = context,
            serverId = "mock-lsp",
            executableRelativePath = "libmock-lsp.so",
            executableResolver = { executable },
            onNotification = {
                diagnostics.accept(it)
                notifications.add(it)
            }
        )
        val root = File(context.cacheDir, "mock-lsp-root-${System.nanoTime()}").apply { mkdirs() }
        try {
            client.start(Uri.fromFile(root), root.absolutePath).getOrThrow()
            assertEquals(LocalLanguageServer.State.RUNNING, client.state)
            assertTrue(client.isAlive())
            assertTrue(client.supportsIncrementalSync())
            assertTrue(client.supports("completion"))
            assertTrue(client.supports("hover"))
            assertTrue(client.supports("definition"))
            assertTrue(client.supports("declaration"))
            assertTrue(client.supports("references"))
            assertTrue(client.supports("formatting"))
            assertTrue(client.supports("documentSymbol"))
            assertTrue(client.supports("signatureHelp"))
            assertTrue(client.supports("rename"))

            val uri = Uri.fromFile(File(root, "main.py"))
            client.didOpen(uri, "python", 1, "def greet():\n    return 'বাংলা 😀'\n")
            client.didChangeIncremental(
                uri = uri,
                version = 2,
                previousText = "def greet():\n    return 'বাংলা 😀'\n",
                newText = "def greet():\n    return 'হ্যালো 😀'\n"
            )
            client.didSave(uri, "def greet():\n    return 'হ্যালো 😀'\n")

            val completions = LspResponseParser.completionItems(client.completion(uri, 1, 12))
            assertEquals("mockCompletion", completions.single().label)
            assertEquals(1, completions.single().editRange?.startLine)

            val hover = LspResponseParser.hoverText(client.hover(uri, 0, 4))
            assertTrue(hover.orEmpty().contains("greet"))

            val definition = LspResponseParser.locations(client.definition(uri, 0, 4)).single()
            assertEquals("file:///tmp/mock.py", definition.uri)
            assertEquals(2, definition.startLine)

            val declaration = LspResponseParser.locations(client.declaration(uri, 0, 4)).single()
            assertEquals("file:///tmp/decl.py", declaration.uri)

            val references = LspResponseParser.locations(client.references(uri, 0, 4))
            assertEquals(2, references.size)

            val edits = LspResponseParser.textEdits(client.formatting(uri))
            assertEquals("    return \"formatted\"", edits.single().newText)

            val symbols = LspResponseParser.symbols(client.documentSymbols(uri))
            assertEquals("greet", symbols.single().name)

            val sigHelp = LspResponseParser.signatureHelp(client.signatureHelp(uri, 0, 10))
            assertEquals("greet(name: str)", sigHelp?.label)

            val workspaceEdit = LspResponseParser.workspaceEdit(client.rename(uri, 0, 4, "hello"))
            assertEquals("hello", workspaceEdit?.changes?.get("file:///tmp/mock.py")?.single()?.newText)

            val codeActions = LspResponseParser.codeActions(client.codeActions(uri, JSONObject(), JSONArray()))
            assertEquals("Fix import", codeActions.single().title)

            // Wait briefly for the publishDiagnostics notification emitted on didChange.
            val deadline = System.currentTimeMillis() + 2000
            while (diagnostics.documents.value[uri.toString()].isNullOrEmpty() && System.currentTimeMillis() < deadline) {
                Thread.sleep(20)
            }
            val published = diagnostics.documents.value[uri.toString()].orEmpty()
            assertEquals("Mock diagnostic", published.single().message)

            // Confirm stderr was captured from the child process.
            assertTrue(client.lastStderr.contains("mock-lsp-stderr-ready"))

            client.didClose(uri)
        } finally {
            client.stop()
            assertEquals(LocalLanguageServer.State.STOPPED, client.state)
            assertFalse(client.isAlive())
            executable.delete()
            root.deleteRecursively()
        }
    }

    @Test fun detectsUnexpectedCrashAndFailsPendingRequests() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val executable = createMockExecutable(context.cacheDir, CRASH_LSP_PY)
        val client = LocalLanguageServer(
            context = context,
            serverId = "crash-lsp",
            executableRelativePath = "libcrash-lsp.so",
            executableResolver = { executable }
        )
        val root = File(context.cacheDir, "crash-lsp-root-${System.nanoTime()}").apply { mkdirs() }
        try {
            client.start(Uri.fromFile(root), root.absolutePath).getOrThrow()
            val uri = Uri.fromFile(File(root, "main.py"))
            try {
                client.hover(uri, 0, 0)
                fail("Expected exception when mock server crashes mid-request")
            } catch (_: Throwable) {
                // Expected failure when process terminates before responding.
            }
            val deadline = System.currentTimeMillis() + 1500
            while (client.state != LocalLanguageServer.State.FAILED && System.currentTimeMillis() < deadline) {
                Thread.sleep(20)
            }
            assertEquals(LocalLanguageServer.State.FAILED, client.state)
            assertTrue(!client.lastError.isNullOrBlank())
        } finally {
            client.stop()
            executable.delete()
            root.deleteRecursively()
        }
    }

    private companion object {
        val MOCK_LSP_PY = """#!/usr/bin/python3
import json
import sys

def send(obj):
    data = json.dumps(obj, ensure_ascii=False).encode("utf-8")
    header = f"Content-Length: {len(data)}\r\n\r\n".encode("ascii")
    sys.stdout.buffer.write(header + data)
    sys.stdout.buffer.flush()

def read_msg():
    length = None
    while True:
        line = sys.stdin.buffer.readline()
        if not line:
            return None
        clean = line.decode("ascii", errors="ignore").strip()
        if not clean:
            break
        if clean.lower().startswith("content-length:"):
            length = int(clean.split(":", 1)[1].strip())
    if length is None:
        return None
    body = sys.stdin.buffer.read(length)
    if len(body) < length:
        return None
    return json.loads(body.decode("utf-8"))

sys.stderr.write("mock-lsp-stderr-ready\n")
sys.stderr.flush()

while True:
    msg = read_msg()
    if msg is None:
        break
    method = msg.get("method", "")
    req_id = msg.get("id")
    params = msg.get("params") or {}
    if method == "textDocument/didChange":
        uri = params["textDocument"]["uri"]
        version = params["textDocument"]["version"]
        send({
            "jsonrpc": "2.0",
            "method": "textDocument/publishDiagnostics",
            "params": {
                "uri": uri,
                "version": version,
                "diagnostics": [{
                    "range": {"start": {"line": 0, "character": 0}, "end": {"line": 0, "character": 3}},
                    "severity": 2,
                    "message": "Mock diagnostic"
                }]
            }
        })
        continue
    if req_id is None:
        continue
    if method == "initialize":
        result = {
            "capabilities": {
                "textDocumentSync": 2,
                "completionProvider": {},
                "hoverProvider": True,
                "definitionProvider": True,
                "declarationProvider": True,
                "referencesProvider": True,
                "documentFormattingProvider": True,
                "documentSymbolProvider": True,
                "signatureHelpProvider": {},
                "renameProvider": True,
                "codeActionProvider": True
            }
        }
    elif method == "textDocument/completion":
        result = [{
            "label": "mockCompletion",
            "textEdit": {
                "newText": "mockCompletion()",
                "insert": {"start": {"line": 1, "character": 4}, "end": {"line": 1, "character": 8}},
                "replace": {"start": {"line": 1, "character": 4}, "end": {"line": 1, "character": 10}}
            }
        }]
    elif method == "textDocument/hover":
        result = {"contents": {"kind": "markdown", "value": "Function `greet()`"}}
    elif method == "textDocument/definition":
        result = [{
            "targetUri": "file:///tmp/mock.py",
            "targetRange": {"start": {"line": 2, "character": 0}, "end": {"line": 2, "character": 12}},
            "targetSelectionRange": {"start": {"line": 2, "character": 1}, "end": {"line": 2, "character": 8}}
        }]
    elif method == "textDocument/declaration":
        result = {"uri": "file:///tmp/decl.py", "range": {"start": {"line": 0, "character": 0}, "end": {"line": 0, "character": 5}}}
    elif method == "textDocument/references":
        result = [
            {"uri": "file:///tmp/mock.py", "range": {"start": {"line": 1, "character": 0}, "end": {"line": 1, "character": 5}}},
            {"uri": "file:///tmp/other.py", "range": {"start": {"line": 3, "character": 2}, "end": {"line": 3, "character": 7}}}
        ]
    elif method == "textDocument/formatting":
        result = [{"range": {"start": {"line": 1, "character": 0}, "end": {"line": 1, "character": 20}}, "newText": "    return \"formatted\""}]
    elif method == "textDocument/documentSymbol":
        result = [{"name": "greet", "kind": 12, "range": {"start": {"line": 0, "character": 0}, "end": {"line": 1, "character": 10}}, "selectionRange": {"start": {"line": 0, "character": 4}, "end": {"line": 0, "character": 9}}}]
    elif method == "textDocument/signatureHelp":
        result = {"signatures": [{"label": "greet(name: str)", "documentation": "Greets a user"}], "activeSignature": 0, "activeParameter": 0}
    elif method == "textDocument/rename":
        result = {"changes": {"file:///tmp/mock.py": [{"range": {"start": {"line": 0, "character": 4}, "end": {"line": 0, "character": 9}}, "newText": "hello"}]}}
    elif method == "textDocument/codeAction":
        result = [{"title": "Fix import", "kind": "quickfix"}]
    elif method == "shutdown":
        result = None
    else:
        result = None
    send({"jsonrpc": "2.0", "id": req_id, "result": result})
"""

        val CRASH_LSP_PY = """#!/usr/bin/python3
import json
import sys

def send(obj):
    data = json.dumps(obj).encode("utf-8")
    sys.stdout.buffer.write(f"Content-Length: {len(data)}\r\n\r\n".encode("ascii") + data)
    sys.stdout.buffer.flush()

def read_msg():
    length = None
    while True:
        line = sys.stdin.buffer.readline()
        if not line:
            return None
        clean = line.decode("ascii", errors="ignore").strip()
        if not clean:
            break
        if clean.lower().startswith("content-length:"):
            length = int(clean.split(":", 1)[1].strip())
    if length is None:
        return None
    return json.loads(sys.stdin.buffer.read(length).decode("utf-8"))

while True:
    msg = read_msg()
    if msg is None:
        break
    if msg.get("method") == "initialize":
        send({"jsonrpc": "2.0", "id": msg["id"], "result": {"capabilities": {"hoverProvider": True}}})
    elif msg.get("method") == "textDocument/hover":
        sys.stderr.write("fatal mock crash\n")
        sys.stderr.flush()
        sys.exit(42)
"""
    }
}
