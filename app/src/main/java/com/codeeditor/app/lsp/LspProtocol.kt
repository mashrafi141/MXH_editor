package com.codeeditor.app.lsp

import org.json.JSONObject
import java.io.BufferedOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.nio.charset.StandardCharsets

/** LSP JSON-RPC 2.0 framing (Content-Length is measured in UTF-8 bytes). */
object LspProtocol {
    fun encode(message: JSONObject): ByteArray {
        val body = message.toString().toByteArray(StandardCharsets.UTF_8)
        val header = "Content-Length: ${body.size}\r\n\r\n".toByteArray(StandardCharsets.US_ASCII)
        return header + body
    }

    fun write(output: OutputStream, message: JSONObject) {
        val framed = encode(message)
        val stream = if (output is BufferedOutputStream) output else BufferedOutputStream(output)
        stream.write(framed)
        stream.flush()
    }

    fun read(input: InputStream): JSONObject? {
        // Read directly rather than creating a fresh buffered wrapper per frame; callers may
        // invoke read repeatedly on the same raw stream without losing prefetched bytes.
        val stream = input
        val headers = StringBuilder()
        var previous = -1
        while (true) {
            val current = stream.read()
            if (current == -1) return null
            headers.append(current.toChar())
            if (previous == '\r'.code && current == '\n'.code && headers.endsWith("\r\n\r\n")) break
            previous = current
            require(headers.length <= MAX_HEADER_BYTES) { "LSP header too large" }
        }
        val contentLength = headers.toString().lineSequence()
            .firstOrNull { it.startsWith("Content-Length:", ignoreCase = true) }
            ?.substringAfter(':')?.trim()?.toIntOrNull()
            ?: error("Missing or invalid Content-Length header")
        require(contentLength in 0..MAX_MESSAGE_BYTES) { "LSP message size is invalid" }
        val body = ByteArray(contentLength)
        var offset = 0
        while (offset < contentLength) {
            val read = stream.read(body, offset, contentLength - offset)
            if (read < 0) return null
            offset += read
        }
        return JSONObject(String(body, StandardCharsets.UTF_8))
    }

    fun request(id: Int, method: String, params: JSONObject = JSONObject()) = JSONObject()
        .put("jsonrpc", "2.0").put("id", id).put("method", method).put("params", params)

    fun notification(method: String, params: JSONObject = JSONObject()) = JSONObject()
        .put("jsonrpc", "2.0").put("method", method).put("params", params)

    fun response(id: Any, result: Any? = JSONObject.NULL) = JSONObject()
        .put("jsonrpc", "2.0").put("id", id).put("result", result ?: JSONObject.NULL)

    private const val MAX_HEADER_BYTES = 8 * 1024
    private const val MAX_MESSAGE_BYTES = 16 * 1024 * 1024
}
