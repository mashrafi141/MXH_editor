package com.codeeditor.app.lsp

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.util.concurrent.atomic.AtomicInteger

/**
 * Local stdio LSP client. It never opens a network socket and never downloads a server.
 * Production executables are launched only from the APK nativeLibraryDir (Android W^X safe).
 */
class LocalLanguageServer(
    private val context: Context,
    val serverId: String,
    private val executableRelativePath: String,
    private val arguments: List<String> = emptyList(),
    private val executableResolver: (() -> File)? = null,
    private val onNotification: (JSONObject) -> Unit = {}
) {
    enum class State { STOPPED, STARTING, RUNNING, FAILED }

    @Volatile var state: State = State.STOPPED
        private set
    @Volatile var lastError: String? = null
        private set
    @Volatile var serverCapabilities: JSONObject = JSONObject()
        private set
    val lastStderr: String get() = stderrTail

    fun supports(capability: String): Boolean {
        val key = when (capability) {
            "completion" -> "completionProvider"
            "hover" -> "hoverProvider"
            "definition" -> "definitionProvider"
            "declaration" -> "declarationProvider"
            "references" -> "referencesProvider"
            "formatting" -> "documentFormattingProvider"
            "rename" -> "renameProvider"
            "codeAction" -> "codeActionProvider"
            "semanticTokens" -> "semanticTokensProvider"
            "documentSymbol" -> "documentSymbolProvider"
            "workspaceSymbol" -> "workspaceSymbolProvider"
            "signatureHelp" -> "signatureHelpProvider"
            else -> capability
        }
        val value = serverCapabilities.opt(key)
        return when (value) {
            is Boolean -> value
            is JSONObject -> true
            else -> value != null && value != JSONObject.NULL
        }
    }

    fun supportsIncrementalSync(): Boolean {
        return when (val sync = serverCapabilities.opt("textDocumentSync")) {
            is Number -> sync.toInt() == 2
            is JSONObject -> sync.optInt("change", 0) == 2
            else -> false
        }
    }

    fun isAlive(): Boolean = process?.isAlive == true

    private var process: Process? = null
    private var writer: BufferedOutputStream? = null
    private var readerThread: Thread? = null
    private val requestId = AtomicInteger(1)
    private val pending = java.util.concurrent.ConcurrentHashMap<String, java.util.concurrent.CompletableFuture<JSONObject>>()
    private val outputLock = Any()
    private val stderrLock = Any()
    @Volatile private var stderrTail: String = ""
    @Volatile private var rootWorkspaceFolders: JSONArray = JSONArray()
    @Volatile private var intentionalStop: Boolean = false

    fun isInstalled(): Boolean = executableFile().let { it.isFile && it.canRead() && it.canExecute() }

    suspend fun start(rootUri: Uri?, workspacePath: String? = null): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                check(state != State.RUNNING) { "Language server is already running" }
                val executable = executableFile()
                check(executable.isFile && executable.canExecute()) {
                    "Local server '$serverId' is not bundled in this APK for the device ABI"
                }
                intentionalStop = false
                state = State.STARTING
                synchronized(stderrLock) { stderrTail = "" }
                val command = listOf(executable.absolutePath) + arguments
                val builder = ProcessBuilder(command)
                workspacePath?.let { builder.directory(File(it)) }
                builder.environment()["HOME"] = context.filesDir.absolutePath
                builder.environment()["TMPDIR"] = context.cacheDir.absolutePath
                builder.environment()["TMP"] = context.cacheDir.absolutePath
                builder.environment()["TEMP"] = context.cacheDir.absolutePath
                val goCacheRoot = File(context.cacheDir, "lsp-go-cache").apply { mkdirs() }
                val goPathRoot = File(context.filesDir, "lsp-gopath").apply { mkdirs() }
                builder.environment()["XDG_CACHE_HOME"] = File(context.cacheDir, "lsp-xdg-cache").apply { mkdirs() }.absolutePath
                builder.environment()["GOPATH"] = goPathRoot.absolutePath
                builder.environment()["GOCACHE"] = goCacheRoot.absolutePath
                builder.environment()["GOMODCACHE"] = File(goPathRoot, "pkg/mod").apply { mkdirs() }.absolutePath
                val serverDirectory = executable.parentFile?.absolutePath.orEmpty()
                builder.environment()["PATH"] = "$serverDirectory:/system/bin:/system/xbin"
                builder.environment()["LD_LIBRARY_PATH"] = serverDirectory
                builder.environment()["JAVA_HOME"] = File(serverDirectory, "runtime").absolutePath
                builder.environment()["LANG"] = "C.UTF-8"
                builder.environment()["LC_ALL"] = "C.UTF-8"
                val started = builder.start()
                process = started
                writer = BufferedOutputStream(started.outputStream)
                readerThread = Thread({ readLoop(started) }, "lsp-$serverId-reader").apply { isDaemon = true; start() }
                Thread({ runCatching {
                    started.errorStream.bufferedReader().useLines { lines ->
                        // Drain stderr so verbose servers cannot block on a full pipe.
                        lines.forEach { line ->
                            synchronized(stderrLock) {
                                stderrTail = (stderrTail + line + "\n").takeLast(8_000)
                            }
                        }
                    }
                } }, "lsp-$serverId-stderr").apply { isDaemon = true; start() }
                val capabilities = JSONObject()
                    .put("workspace", JSONObject()
                        .put("applyEdit", false)
                        .put("workspaceFolders", true)
                        .put("configuration", true)
                        .put("workspaceEdit", JSONObject().put("documentChanges", true))
                        .put("symbol", JSONObject().put("dynamicRegistration", false)))
                    .put("textDocument", JSONObject()
                        .put("synchronization", JSONObject()
                            .put("dynamicRegistration", false)
                            .put("willSave", false)
                            .put("willSaveWaitUntil", false)
                            .put("didSave", JSONObject().put("includeText", true).put("dynamicRegistration", false))
                            .put("change", 2))
                        .put("completion", JSONObject().put("completionItem", JSONObject()
                            .put("snippetSupport", false)
                            .put("insertReplaceSupport", true)
                            .put("documentationFormat", JSONArray().put("plaintext").put("markdown"))))
                        .put("hover", JSONObject().put("contentFormat", JSONArray().put("plaintext").put("markdown")))
                        .put("definition", JSONObject())
                        .put("declaration", JSONObject())
                        .put("references", JSONObject())
                        .put("documentSymbol", JSONObject().put("hierarchicalDocumentSymbolSupport", true))
                        .put("formatting", JSONObject())
                        .put("rename", JSONObject().put("prepareSupport", true))
                        .put("signatureHelp", JSONObject())
                        .put("codeAction", JSONObject())
                        .put("semanticTokens", JSONObject().put("requests", JSONObject().put("full", true).put("delta", true))
                            .put("tokenTypes", JSONArray().put("namespace").put("type").put("class").put("enum").put("interface").put("struct").put("typeParameter").put("parameter").put("variable").put("property").put("enumMember").put("event").put("function").put("method").put("macro").put("keyword").put("modifier").put("comment").put("string").put("number").put("regexp").put("operator"))
                            .put("tokenModifiers", JSONArray().put("declaration").put("definition").put("readonly").put("static").put("deprecated").put("abstract").put("async").put("modification").put("documentation").put("defaultLibrary"))))
                    .put("general", JSONObject().put("positionEncodings", JSONArray().put("utf-16")))
                rootWorkspaceFolders = if (workspacePath != null && rootUri != null) JSONArray().put(
                    JSONObject().put("uri", rootUri.toString()).put("name", File(workspacePath).name)
                ) else JSONArray()
                val params = JSONObject()
                    .put("processId", android.os.Process.myPid())
                    .put("rootUri", rootUri?.toString() ?: JSONObject.NULL)
                    .put("capabilities", capabilities)
                    .put("clientInfo", JSONObject().put("name", "MXH Editors").put("version", "2.7.0"))
                    .put("locale", java.util.Locale.getDefault().toLanguageTag())
                    .put("trace", "off")
                    .put("initializationOptions", JSONObject())
                    .put("workspaceFolders", if (workspacePath != null && rootUri != null) JSONArray().put(
                        JSONObject().put("uri", rootUri.toString()).put("name", File(workspacePath).name)
                    ) else JSONObject.NULL)
                val response = request("initialize", params, 15_000)
                check(!response.has("error")) { response.optJSONObject("error")?.optString("message") ?: "LSP initialize failed" }
                serverCapabilities = response.optJSONObject("result")?.optJSONObject("capabilities") ?: JSONObject()
                sendNotification("initialized", JSONObject())
                state = State.RUNNING
            }.onFailure {
                lastError = it.message
                stop()
                state = State.FAILED
            }
        }

    suspend fun didOpen(uri: Uri, languageId: String, version: Int, text: String) = withContext(Dispatchers.IO) {
        sendNotification("textDocument/didOpen", JSONObject().put("textDocument", JSONObject()
            .put("uri", uri.toString()).put("languageId", languageId).put("version", version).put("text", text)))
    }

    suspend fun didChange(uri: Uri, version: Int, text: String) = withContext(Dispatchers.IO) {
        sendNotification("textDocument/didChange", JSONObject().put("textDocument", JSONObject()
            .put("uri", uri.toString()).put("version", version))
            .put("contentChanges", JSONArray().put(JSONObject().put("text", text))))
    }

    suspend fun didChangeIncremental(uri: Uri, version: Int, previousText: String, newText: String) = withContext(Dispatchers.IO) {
        val change = if (supportsIncrementalSync()) {
            LspTextPosition.incrementalChange(previousText, newText)
        } else {
            JSONObject().put("text", newText)
        }
        sendNotification("textDocument/didChange", JSONObject().put("textDocument", JSONObject()
            .put("uri", uri.toString()).put("version", version))
            .put("contentChanges", JSONArray().put(change)))
    }

    suspend fun didSave(uri: Uri, text: String? = null) = withContext(Dispatchers.IO) {
        val params = JSONObject().put("textDocument", JSONObject().put("uri", uri.toString()))
        if (text != null) params.put("text", text)
        sendNotification("textDocument/didSave", params)
    }

    suspend fun didClose(uri: Uri) = withContext(Dispatchers.IO) {
        sendNotification("textDocument/didClose", JSONObject().put("textDocument", JSONObject().put("uri", uri.toString())))
    }

    suspend fun completion(uri: Uri, line: Int, character: Int): JSONObject =
        withContext(Dispatchers.IO) { request("textDocument/completion", textPositionParams(uri, line, character)) }

    suspend fun hover(uri: Uri, line: Int, character: Int): JSONObject =
        withContext(Dispatchers.IO) { request("textDocument/hover", textPositionParams(uri, line, character)) }

    suspend fun definition(uri: Uri, line: Int, character: Int): JSONObject =
        withContext(Dispatchers.IO) { request("textDocument/definition", textPositionParams(uri, line, character)) }

    suspend fun declaration(uri: Uri, line: Int, character: Int): JSONObject =
        withContext(Dispatchers.IO) { request("textDocument/declaration", textPositionParams(uri, line, character)) }

    suspend fun references(uri: Uri, line: Int, character: Int, includeDeclaration: Boolean = true): JSONObject =
        withContext(Dispatchers.IO) { request("textDocument/references", textPositionParams(uri, line, character)
            .put("context", JSONObject().put("includeDeclaration", includeDeclaration))) }

    suspend fun documentSymbols(uri: Uri): JSONObject = withContext(Dispatchers.IO) {
        request("textDocument/documentSymbol", JSONObject().put("textDocument", JSONObject().put("uri", uri.toString())))
    }

    suspend fun workspaceSymbols(query: String): JSONObject = withContext(Dispatchers.IO) {
        request("workspace/symbol", JSONObject().put("query", query))
    }

    suspend fun formatting(uri: Uri, tabSize: Int = 4, insertSpaces: Boolean = true): JSONObject =
        withContext(Dispatchers.IO) { request("textDocument/formatting", JSONObject()
            .put("textDocument", JSONObject().put("uri", uri.toString()))
            .put("options", JSONObject().put("tabSize", tabSize).put("insertSpaces", insertSpaces))) }

    suspend fun rangeFormatting(uri: Uri, startLine: Int, startCharacter: Int, endLine: Int, endCharacter: Int): JSONObject =
        withContext(Dispatchers.IO) { request("textDocument/rangeFormatting", JSONObject()
            .put("textDocument", JSONObject().put("uri", uri.toString()))
            .put("range", JSONObject().put("start", JSONObject().put("line", startLine).put("character", startCharacter))
                .put("end", JSONObject().put("line", endLine).put("character", endCharacter)))
            .put("options", JSONObject().put("tabSize", 4).put("insertSpaces", true))) }

    suspend fun rename(uri: Uri, line: Int, character: Int, newName: String): JSONObject =
        withContext(Dispatchers.IO) { request("textDocument/rename", textPositionParams(uri, line, character).put("newName", newName)) }

    suspend fun signatureHelp(uri: Uri, line: Int, character: Int): JSONObject =
        withContext(Dispatchers.IO) { request("textDocument/signatureHelp", textPositionParams(uri, line, character)) }

    suspend fun codeActions(uri: Uri, range: JSONObject, diagnostics: JSONArray = JSONArray()): JSONObject =
        withContext(Dispatchers.IO) { request("textDocument/codeAction", JSONObject()
            .put("textDocument", JSONObject().put("uri", uri.toString()))
            .put("range", range).put("context", JSONObject().put("diagnostics", diagnostics))) }

    suspend fun semanticTokensFull(uri: Uri): JSONObject = withContext(Dispatchers.IO) {
        request("textDocument/semanticTokens/full", JSONObject().put("textDocument", JSONObject().put("uri", uri.toString())))
    }

    suspend fun didChangeConfiguration(settings: JSONObject) = withContext(Dispatchers.IO) {
        sendNotification("workspace/didChangeConfiguration", JSONObject().put("settings", settings))
    }

    suspend fun shutdown() = withContext(Dispatchers.IO) {
        if (state == State.RUNNING) runCatching { request("shutdown", JSONObject(), 3_000) }
        runCatching { sendNotification("exit", JSONObject()) }
        stop()
    }

    fun stop() {
        intentionalStop = true
        runCatching { writer?.close() }
        writer = null
        runCatching { process?.outputStream?.close() }
        runCatching { process?.inputStream?.close() }
        runCatching { process?.errorStream?.close() }
        process?.destroy()
        if (process?.isAlive == true) process?.destroyForcibly()
        process = null
        serverCapabilities = JSONObject()
        pending.values.forEach { it.completeExceptionally(IllegalStateException("LSP server stopped")) }
        pending.clear()
        state = State.STOPPED
    }

    private fun executableFile(): File = executableResolver?.invoke()
        ?: File(context.applicationInfo.nativeLibraryDir, executableRelativePath)

    private fun textPositionParams(uri: Uri, line: Int, character: Int) = JSONObject()
        .put("textDocument", JSONObject().put("uri", uri.toString()))
        .put("position", JSONObject().put("line", line.coerceAtLeast(0)).put("character", character.coerceAtLeast(0)))

    private fun sendNotification(method: String, params: JSONObject) {
        synchronized(outputLock) {
            val out = writer ?: error("LSP process is not running")
            LspProtocol.write(out, LspProtocol.notification(method, params))
        }
    }

    private fun request(method: String, params: JSONObject, timeoutMs: Long = 8_000): JSONObject {
        val id = requestId.getAndIncrement()
        val future = java.util.concurrent.CompletableFuture<JSONObject>()
        val key = id.toString()
        pending[key] = future
        try {
            synchronized(outputLock) {
                LspProtocol.write(writer ?: error("LSP process is not running"), LspProtocol.request(id, method, params))
            }
            val response = future.get(timeoutMs, java.util.concurrent.TimeUnit.MILLISECONDS)
            if (response.has("error")) {
                val error = response.optJSONObject("error")
                throw IllegalStateException("LSP $method failed (${error?.optInt("code")}): ${error?.optString("message") ?: "unknown server error"}")
            }
            return response
        } catch (timeout: java.util.concurrent.TimeoutException) {
            runCatching {
                synchronized(outputLock) {
                    writer?.let { LspProtocol.write(it, LspProtocol.notification("$/cancelRequest", JSONObject().put("id", id))) }
                }
            }
            throw timeout
        } finally { pending.remove(key) }
    }

    private fun updateDynamicCapabilities(params: JSONObject?, remove: Boolean) {
        val registrations = params?.optJSONArray(if (remove) "unregisterations" else "registrations") ?: return
        val methodToCapability = mapOf(
            "textDocument/completion" to "completionProvider",
            "textDocument/hover" to "hoverProvider",
            "textDocument/definition" to "definitionProvider",
            "textDocument/references" to "referencesProvider",
            "textDocument/formatting" to "documentFormattingProvider",
            "textDocument/rename" to "renameProvider",
            "textDocument/codeAction" to "codeActionProvider",
            "textDocument/semanticTokens" to "semanticTokensProvider",
            "textDocument/signatureHelp" to "signatureHelpProvider",
            "textDocument/documentSymbol" to "documentSymbolProvider",
            "workspace/symbol" to "workspaceSymbolProvider"
        )
        for (index in 0 until registrations.length()) {
            val registration = registrations.optJSONObject(index) ?: continue
            val method = registration.optString("method")
            val key = methodToCapability[method] ?: continue
            if (remove) serverCapabilities.remove(key)
            else serverCapabilities.put(key, registration.opt("registerOptions") ?: JSONObject())
        }
    }

    private fun readLoop(child: Process) {
        try {
            val input = BufferedInputStream(child.inputStream)
            while (true) {
                val message = LspProtocol.read(input) ?: break
                if (message.has("id") && !message.has("method")) {
                    val id = message.opt("id")?.toString().orEmpty()
                    pending[id]?.complete(message)
                } else if (message.has("method")) {
                    if (message.has("id")) {
                        // LSP servers may request optional client capabilities/configuration.
                        // Reply with safe empty defaults rather than leaving the server blocked.
                        val method = message.optString("method")
                        val result: Any? = when (method) {
                            "workspace/configuration" -> {
                                val items = message.optJSONObject("params")?.optJSONArray("items") ?: JSONArray()
                                JSONArray().also { values -> repeat(items.length()) { values.put(JSONObject()) } }
                            }
                            "workspace/workspaceFolders" -> rootWorkspaceFolders
                            "window/workDoneProgress/create" -> JSONObject.NULL
                            "client/registerCapability" -> {
                                updateDynamicCapabilities(message.optJSONObject("params"), remove = false)
                                JSONObject.NULL
                            }
                            "client/unregisterCapability" -> {
                                updateDynamicCapabilities(message.optJSONObject("params"), remove = true)
                                JSONObject.NULL
                            }
                            "workspace/applyEdit" -> JSONObject().put("applied", false).put("failureReason", "MXH has not applied server workspace edits automatically. Review and apply edits in the editor.")
                            else -> JSONObject.NULL
                        }
                        synchronized(outputLock) {
                            writer?.let { LspProtocol.write(it, LspProtocol.response(message.opt("id") ?: JSONObject.NULL, result)) }
                        }
                    } else {
                        runCatching { onNotification(message) }
                        if (message.optString("method") == "exit") break
                    }
                }
            }
            if (!intentionalStop && (state == State.RUNNING || state == State.STARTING)) {
                lastError = "LSP server '$serverId' exited unexpectedly"
                state = State.FAILED
                pending.values.forEach { it.completeExceptionally(IllegalStateException(lastError)) }
                pending.clear()
            }
        } catch (error: Throwable) {
            if (!intentionalStop) {
                lastError = error.message
                if (state == State.RUNNING || state == State.STARTING) state = State.FAILED
                pending.values.forEach { it.completeExceptionally(error) }
                pending.clear()
            }
        }
    }
}
