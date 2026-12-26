package com.codeeditor.app.lsp

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LspProtocolTest {
    @Test fun encodesContentLengthAsUtf8Bytes() {
        val message = JSONObject().put("jsonrpc", "2.0").put("method", "test")
            .put("params", JSONObject().put("text", "বাংলা 😀"))
        val frame = LspProtocol.encode(message)
        val separator = indexOfBytes(frame, "\r\n\r\n".toByteArray())
        val header = String(frame, 0, separator, Charsets.US_ASCII)
        val bodyStart = separator + 4
        assertEquals("Content-Length: ${frame.size - bodyStart}", header)
        assertEquals(message.toString(), String(frame, bodyStart, frame.size - bodyStart, Charsets.UTF_8))
    }

    @Test fun readsLspFrameAndJsonBody() {
        val expected = JSONObject().put("jsonrpc", "2.0").put("id", 7).put("result", "ok")
        val input = ByteArrayInputStream(LspProtocol.encode(expected))
        val actual = LspProtocol.read(input)
        assertEquals(7, actual?.getInt("id"))
        assertEquals("ok", actual?.getString("result"))
        assertNull(LspProtocol.read(input))
    }

    private fun indexOfBytes(source: ByteArray, target: ByteArray): Int {
        for (start in 0..source.size - target.size) {
            if (target.indices.all { source[start + it] == target[it] }) return start
        }
        return -1
    }

    @Test fun supportsStringRequestIdsInServerResponses() {
        val response = LspProtocol.response("server-request-1", JSONObject().put("ok", true))
        assertEquals("server-request-1", response.getString("id"))
        assertEquals(true, response.getJSONObject("result").getBoolean("ok"))
    }

    @Test fun requestAndNotificationHaveCorrectJsonRpcShape() {
        val request = LspProtocol.request(4, "initialize")
        assertEquals("2.0", request.getString("jsonrpc"))
        assertEquals(4, request.getInt("id"))
        assertEquals("initialize", request.getString("method"))
        val notification = LspProtocol.notification("initialized")
        assertEquals("initialized", notification.getString("method"))
        assertEquals(false, notification.has("id"))
    }
}
