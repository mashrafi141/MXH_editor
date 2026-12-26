package com.codeeditor.app.lsp

import android.net.Uri
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.File

/** Host-process integration test for stdio framing, initialize, completion and definition. */
@RunWith(RobolectricTestRunner::class)
class LocalLanguageServerProcessTest {
    @Test fun launchesProcessAndUsesStdioJsonRpc() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val executable = File(context.cacheDir, "mock-lsp").apply {
            parentFile?.mkdirs()
            writeText(MOCK_SERVER)
            setExecutable(true, true)
        }
        val client = LocalLanguageServer(
            context = context,
            serverId = "mock-lsp",
            executableRelativePath = "libmock-lsp.so",
            executableResolver = { executable }
        )
        val root = File(context.cacheDir, "mock-lsp-root").apply { mkdirs() }
        try {
            client.start(Uri.fromFile(root), root.absolutePath).getOrThrow()
            assertEquals(LocalLanguageServer.State.RUNNING, client.state)
            assertTrue(client.supports("completion"))
            assertTrue(client.supports("definition"))
            val uri = Uri.fromFile(File(root, "main.mock"))
            client.didOpen(uri, "mocklang", 1, "let x = 1")
            val completion = LspResponseParser.completionItems(client.completion(uri, 0, 4))
            assertEquals("mockCompletion", completion.single().label)
            val definition = LspResponseParser.locations(client.definition(uri, 0, 4)).single()
            assertEquals("file:///tmp/mock.py", definition.uri)
            assertEquals(2, definition.startLine)
        } finally {
            client.stop()
            executable.delete()
            root.deleteRecursively()
        }
    }

    private companion object {
        val MOCK_SERVER = """#!/bin/sh
while true; do
  length=""
  while IFS= read -r line; do
    clean=$(printf '%s' "$line" | tr -d '\r')
    [ -z "$clean" ] && break
    case "$clean" in Content-Length:*) length=$(printf '%s' "$clean" | cut -d: -f2 | tr -d ' ') ;; esac
  done
  [ -z "$length" ] && exit 0
  body=$(dd bs=1 count="$length" 2>/dev/null)
  id=$(printf '%s' "$body" | sed -n 's/.*"id":[ ]*\([0-9][0-9]*\).*/\1/p')
  method=$(printf '%s' "$body" | sed -n 's/.*"method":[ ]*"\([^"]*\)".*/\1/p')
  [ -z "$id" ] && continue
  case "$method" in
    initialize) result='{"capabilities":{"completionProvider":{},"definitionProvider":true}}' ;;
    textDocument/completion) result='[{"label":"mockCompletion","insertText":"mockCompletion()"}]' ;;
    textDocument/definition) result='{"uri":"file:///tmp/mock.py","range":{"start":{"line":2,"character":1},"end":{"line":2,"character":8}}}' ;;
    shutdown) result='null' ;;
    *) result='null' ;;
  esac
  json=$(printf '{"jsonrpc":"2.0","id":%s,"result":%s}' "$id" "$result")
  bytes=$(printf '%s' "$json" | wc -c | tr -d ' ')
  printf 'Content-Length: %s\r\n\r\n%s' "$bytes" "$json"
done
"""
    }
}
