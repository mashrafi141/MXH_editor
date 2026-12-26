package com.codeeditor.app.lsp

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicBoolean

/** A mirrored, versioned document bound to a running local stdio language server. */
class LspDocumentSession internal constructor(
    val server: LocalLanguageServer,
    val documentUri: Uri,
    val originalUri: Uri,
    val languageId: String,
    private val mirrorFile: File,
    private var version: Int,
    private var lastSyncedText: String,
    val diagnostics: LspDiagnosticsStore,
    private val onClose: (String) -> Unit
) {
    private val closed = AtomicBoolean(false)

    suspend fun update(text: String) {
        check(!closed.get()) { "LSP document session is closed" }
        withContext(Dispatchers.IO) { mirrorFile.writeText(text, Charsets.UTF_8) }
        val previous = lastSyncedText
        version += 1
        lastSyncedText = text
        server.didChangeIncremental(documentUri, version, previous, text)
    }

    suspend fun save(text: String) {
        check(!closed.get()) { "LSP document session is closed" }
        withContext(Dispatchers.IO) { mirrorFile.writeText(text, Charsets.UTF_8) }
        lastSyncedText = text
        server.didSave(documentUri, text)
    }

    suspend fun completion(line: Int, character: Int) = server.completion(documentUri, line, character)
    suspend fun hover(line: Int, character: Int) = server.hover(documentUri, line, character)
    suspend fun definition(line: Int, character: Int) = server.definition(documentUri, line, character)
    suspend fun declaration(line: Int, character: Int) = server.declaration(documentUri, line, character)
    suspend fun references(line: Int, character: Int) = server.references(documentUri, line, character)
    suspend fun formatting() = server.formatting(documentUri)
    suspend fun documentSymbols() = server.documentSymbols(documentUri)
    suspend fun signatureHelp(line: Int, character: Int) = server.signatureHelp(documentUri, line, character)
    suspend fun rename(line: Int, character: Int, newName: String) = server.rename(documentUri, line, character, newName)
    suspend fun codeActions(range: JSONObject, diagnostics: org.json.JSONArray = org.json.JSONArray()) =
        server.codeActions(documentUri, range, diagnostics)

    suspend fun close() {
        if (closed.compareAndSet(false, true)) {
            runCatching { server.didClose(documentUri) }
            diagnostics.clear(documentUri.toString())
            onClose(documentUri.toString())
        }
    }
}

/**
 * Opens a real LSP document. If a SAF workspace is available, a bounded mirror of its source
 * tree is created so language servers can resolve sibling files and project metadata locally.
 * No network service is used; the selected language-server executable must already be installed.
 */
suspend fun LocalLanguageServerManager.openDocument(
    context: Context,
    editorLanguage: String,
    displayName: String,
    documentKey: String,
    content: String,
    workspaceUri: Uri? = null,
    onNotification: ((JSONObject) -> Unit)? = null
): Result<LspDocumentSession> = withContext(Dispatchers.IO) {
    var listener: AutoCloseable? = null
    try {
        val languageId = editorLanguage.toLspLanguageId(displayName)
            ?: error("No LSP language mapping for $editorLanguage")
        val spec = serverForLanguage(languageId)
            ?: error("No local LSP server profile for $editorLanguage")
        listener = onNotification?.let { addNotificationListener(spec.id, it) }
        val client = createClient(spec.id)
        val rootHash = sha256((workspaceUri?.toString() ?: documentKey).toByteArray()).take(16)
        val workspace = File(context.filesDir, "lsp-workspaces/${spec.id}/$rootHash").apply {
            check(isDirectory || mkdirs()) { "Could not create local LSP workspace" }
        }

        if (workspaceUri != null && shouldMirrorWorkspace(workspace.absolutePath)) {
            mirrorSafWorkspace(context, workspaceUri, workspace, this@openDocument)
        }

        val original = Uri.parse(documentKey)
        val relativePath = if (workspaceUri != null) findMirroredRelativePath(context, workspaceUri, original) else null
        val safeName = displayName.substringAfterLast('/').substringAfterLast('\\')
            .replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "untitled.$languageId" }
        val target = if (relativePath != null) File(workspace, relativePath) else {
            val digest = sha256(documentKey.toByteArray()).take(16)
            File(workspace, "_open/$digest/$safeName")
        }
        val file = target.canonicalFile
        require(file.path.startsWith(workspace.canonicalPath + File.separator)) { "Invalid mirrored document path" }
        file.parentFile?.let { check(it.isDirectory || it.mkdirs()) }
        file.writeText(content, Charsets.UTF_8)
        val uri = Uri.fromFile(file)
        // Map both the active file and all mirrored workspace files back to their SAF URIs.
        mapMirrorUri(uri.toString(), original)
        prepareClientWorkspace(spec.id, workspace.absolutePath, client)

        if (client.state != LocalLanguageServer.State.RUNNING) {
            client.start(Uri.fromFile(workspace), workspace.absolutePath).getOrThrow()
        }
        client.didOpen(uri, languageId, 1, content)
        Result.success(LspDocumentSession(client, uri, original, languageId, file, 1, content, diagnostics) {
            unmapMirrorUri(it)
            listener?.close()
        })
    } catch (error: Throwable) {
        listener?.close()
        Result.failure(error)
    }
}

private fun sha256(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256")
    .digest(bytes).joinToString("") { "%02x".format(it) }

private fun String.toLspLanguageId(fileName: String): String? = when (lowercase()) {
    "c" -> "c"
    "c++", "cpp" -> "cpp"
    "python" -> "python"
    "java" -> "java"
    "kotlin" -> "kotlin"
    "javascript", "js" -> if (fileName.endsWith(".jsx", true)) "javascriptreact" else "javascript"
    "typescript", "ts" -> when {
        fileName.endsWith(".tsx", true) -> "typescriptreact"
        else -> "typescript"
    }
    "html" -> "html"
    "css" -> "css"
    "scss" -> "scss"
    "go" -> "go"
    "rust" -> "rust"
    "swift" -> "swift"
    "php" -> "php"
    "ruby" -> "ruby"
    "dart" -> "dart"
    "shell" -> "shellscript"
    "json" -> "json"
    "xml" -> "xml"
    "yaml" -> "yaml"
    "markdown" -> "markdown"
    "lua" -> "lua"
    "sql" -> "sql"
    else -> null
}

private suspend fun mirrorSafWorkspace(
    context: Context,
    treeUri: Uri,
    destination: File,
    manager: LocalLanguageServerManager
) {
    val root = DocumentFile.fromTreeUri(context, treeUri) ?: return
    var copied = 0
    var totalBytes = 0L
    val maxFiles = 2_000
    val maxFileBytes = 2L * 1024L * 1024L
    val maxTotalBytes = 64L * 1024L * 1024L
    val ignored = setOf(".git", ".gradle", "build", "node_modules", ".idea", ".kotlin", "target", "dist")

    suspend fun walk(directory: DocumentFile, relative: String, depth: Int) {
        if (depth > 16 || copied >= maxFiles || totalBytes >= maxTotalBytes) return
        for (child in directory.listFiles()) {
            if (copied >= maxFiles || totalBytes >= maxTotalBytes) break
            val name = child.name ?: continue
            if (name.startsWith(".") || name in ignored || name.contains('/') || name.contains('\\')) continue
            val childRelative = if (relative.isEmpty()) name else "$relative/$name"
            if (child.isDirectory) {
                walk(child, childRelative, depth + 1)
            } else {
                val size = child.length()
                if (size < 0 || size > maxFileBytes || totalBytes + size > maxTotalBytes) continue
                val out = File(destination, childRelative).canonicalFile
                if (!out.path.startsWith(destination.canonicalPath + File.separator)) continue
                out.parentFile?.mkdirs()
                val input = context.contentResolver.openInputStream(child.uri) ?: continue
                input.use { source -> out.outputStream().buffered().use { target -> source.copyTo(target) } }
                copied += 1
                totalBytes += out.length()
                manager.mapMirrorUri(Uri.fromFile(out).toString(), child.uri)
            }
        }
    }
    walk(root, "", 0)
}

private fun findMirroredRelativePath(context: Context, treeUri: Uri, fileUri: Uri): String? {
    val root = DocumentFile.fromTreeUri(context, treeUri) ?: return null
    fun search(directory: DocumentFile, prefix: String, depth: Int): String? {
        if (depth > 16) return null
        for (child in directory.listFiles()) {
            val name = child.name ?: continue
            if (name.startsWith(".") || name in setOf(".git", ".gradle", "build", "node_modules", ".idea", "target", "dist")) continue
            val path = if (prefix.isEmpty()) name else "$prefix/$name"
            if (child.uri == fileUri) return path
            if (child.isDirectory) search(child, path, depth + 1)?.let { return it }
        }
        return null
    }
    return search(root, "", 0)
}
