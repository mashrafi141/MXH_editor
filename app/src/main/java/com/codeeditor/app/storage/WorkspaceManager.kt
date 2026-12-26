package com.codeeditor.app.storage

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import androidx.documentfile.provider.DocumentFile
import com.codeeditor.app.model.FileNode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class WorkspaceManager(private val context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    companion object {
        private const val PREFS_NAME = "code_editor_prefs"
        private const val KEY_WORKSPACE_URI = "workspace_uri"
        private const val KEY_FONT_SIZE = "font_size"
        private const val KEY_WORD_WRAP = "word_wrap"

        internal fun isValidEntryName(name: String): Boolean {
            if (name.isBlank()) return false
            if (name == "." || name == "..") return false
            if (name.contains('/') || name.contains('\\') || name.contains('\u0000')) return false
            return true
        }
    }

    fun saveWorkspaceUri(uri: Uri) {
        prefs.edit().putString(KEY_WORKSPACE_URI, uri.toString()).apply()
    }

    fun getSavedWorkspaceUri(): Uri? {
        val uriStr = prefs.getString(KEY_WORKSPACE_URI, null) ?: return null
        val uri = Uri.parse(uriStr)
        // Check if permission is still valid
        val hasPermission = context.contentResolver.persistedUriPermissions.any {
            it.uri == uri && (it.isReadPermission && it.isWritePermission)
        }
        return if (hasPermission) uri else null
    }

    fun clearWorkspaceUri() {
        prefs.edit().remove(KEY_WORKSPACE_URI).apply()
    }

    fun saveSettings(fontSize: Float, wordWrap: Boolean) {
        prefs.edit()
            .putFloat(KEY_FONT_SIZE, fontSize)
            .putBoolean(KEY_WORD_WRAP, wordWrap)
            .apply()
    }

    fun getSavedFontSize(): Float = prefs.getFloat(KEY_FONT_SIZE, 14f)
    fun getSavedWordWrap(): Boolean = prefs.getBoolean(KEY_WORD_WRAP, false)

    suspend fun takePersistablePermission(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        try {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            context.contentResolver.takePersistableUriPermission(uri, flags)
            saveWorkspaceUri(uri)
            true
        } catch (e: Exception) {
            false
        }
    }

    /** Persist the read/write grant returned by ACTION_OPEN_DOCUMENT for a single file. */
    suspend fun takePersistableFilePermission(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        try {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            context.contentResolver.takePersistableUriPermission(uri, flags)
            true
        } catch (_: SecurityException) {
            // Some document providers grant only transient access. The URI may still be usable
            // for the current process, so the caller can proceed with the granted access.
            false
        } catch (_: Exception) {
            false
        }
    }

    suspend fun loadFileTree(rootUri: Uri): List<FileNode> = withContext(Dispatchers.IO) {
        val rootDoc = DocumentFile.fromTreeUri(context, rootUri) ?: return@withContext emptyList()
        buildTree(rootDoc, depth = 0, maxDepth = 15)
    }

    private fun buildTree(document: DocumentFile, depth: Int, maxDepth: Int): List<FileNode> {
        if (!document.isDirectory || depth > maxDepth) return emptyList()
        val files = document.listFiles()
        return files.mapNotNull { file ->
            val name = file.name ?: return@mapNotNull null
            // Skip hidden files/directories like .git, .gradle
            if (name.startsWith(".")) return@mapNotNull null

            val isDir = file.isDirectory
            val children = if (isDir && depth < maxDepth) {
                buildTree(file, depth + 1, maxDepth)
            } else {
                emptyList()
            }
            val ext = if (!isDir) name.substringAfterLast('.', "") else ""
            FileNode(
                uri = file.uri,
                name = name,
                isDirectory = isDir,
                children = children,
                extension = ext,
                isExpanded = false
            )
        }.sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase() }))
    }

    suspend fun getDisplayName(uri: Uri): String = withContext(Dispatchers.IO) {
        try {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                val column = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (column >= 0 && cursor.moveToFirst()) cursor.getString(column) else null
            } ?: uri.lastPathSegment?.substringAfterLast('/') ?: "Untitled"
        } catch (_: Exception) {
            uri.lastPathSegment?.substringAfterLast('/') ?: "Untitled"
        }
    }

    suspend fun readFile(uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        try {
            val inputStream = context.contentResolver.openInputStream(uri)
                ?: return@withContext Result.failure(Exception("Cannot open file for reading"))
            val content = inputStream.bufferedReader().use { it.readText() }
            Result.success(content)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun writeFile(uri: Uri, content: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val outputStream = context.contentResolver.openOutputStream(uri, "wt")
                ?: return@withContext Result.failure(Exception("Cannot open file for writing"))
            outputStream.bufferedWriter().use { it.write(content) }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun createFile(parentUri: Uri, fileName: String): Result<Uri> = withContext(Dispatchers.IO) {
        val trimmed = fileName.trim()
        if (trimmed.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("File name cannot be empty"))
        }

        // Support nested path creation like "src/components/Header.jsx"
        if (trimmed.contains("/")) {
            return@withContext createNestedFile(parentUri, trimmed)
        }

        createSingleFile(parentUri, trimmed)
    }

    suspend fun createDirectory(parentUri: Uri, dirName: String): Result<Uri> = withContext(Dispatchers.IO) {
        val trimmed = dirName.trim()
        if (trimmed.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Folder name cannot be empty"))
        }

        // Support nested directory creation like "models/user/auth"
        if (trimmed.contains("/")) {
            return@withContext createNestedDirectory(parentUri, trimmed)
        }

        createSingleDirectory(parentUri, trimmed)
    }

    private suspend fun createNestedDirectory(parentUri: Uri, path: String): Result<Uri> {
        val segments = path.split("/").map { it.trim() }.filter { it.isNotEmpty() }
        if (segments.isEmpty()) {
            return Result.failure(IllegalArgumentException("Path cannot be empty"))
        }
        if (segments.any { !isValidEntryName(it) }) {
            return Result.failure(IllegalArgumentException("Invalid folder path segment"))
        }
        var currentUri = parentUri
        for (segment in segments) {
            val existing = findDirectoryChild(currentUri, segment)
            if (existing != null) {
                currentUri = existing
            } else {
                val res = createSingleDirectory(currentUri, segment)
                if (res.isFailure) return res
                currentUri = res.getOrThrow()
            }
        }
        return Result.success(currentUri)
    }

    private suspend fun createNestedFile(parentUri: Uri, path: String): Result<Uri> {
        val lastSlash = path.lastIndexOf('/')
        val dirPath = path.substring(0, lastSlash).trim()
        val fileName = path.substring(lastSlash + 1).trim()
        if (fileName.isEmpty()) {
            return Result.failure(IllegalArgumentException("File name cannot be empty"))
        }
        val dirResult = if (dirPath.isNotEmpty()) {
            createNestedDirectory(parentUri, dirPath)
        } else {
            Result.success(parentUri)
        }
        if (dirResult.isFailure) return dirResult
        val dirUri = dirResult.getOrThrow()
        return createSingleFile(dirUri, fileName)
    }

    private fun findDirectoryChild(parentUri: Uri, name: String): Uri? {
        try {
            val parentDoc = DocumentFile.fromTreeUri(context, parentUri)
            if (parentDoc != null && parentDoc.isDirectory) {
                val found = parentDoc.findFile(name)
                if (found != null && found.isDirectory) {
                    return found.uri
                }
            }
        } catch (e: Exception) {
            // ignore
        }

        if (parentUri.scheme == ContentResolver.SCHEME_FILE || parentUri.scheme == null) {
            val path = parentUri.path
            if (path != null) {
                val f = File(path, name)
                if (f.exists() && f.isDirectory) {
                    return Uri.fromFile(f)
                }
            }
        }
        return null
    }

    private fun createSingleFile(parentUri: Uri, fileName: String): Result<Uri> {
        if (!isValidEntryName(fileName)) {
            return Result.failure(IllegalArgumentException("Invalid file name"))
        }
        try {
            // 1. Try DocumentFile.fromTreeUri (handles SAF root or subfolders without throwing UnsupportedOperationException)
            val parentDoc = DocumentFile.fromTreeUri(context, parentUri)
            if (parentDoc != null && parentDoc.exists() && parentDoc.isDirectory) {
                val newFile = parentDoc.createFile("application/octet-stream", fileName)
                if (newFile != null) {
                    if (newFile.name != null && newFile.name != fileName) {
                        newFile.renameTo(fileName)
                    }
                    return Result.success(newFile.uri)
                }
            }

            // 2. Try direct DocumentsContract.createDocument
            val targetDocUri = if (DocumentsContract.isDocumentUri(context, parentUri)) {
                parentUri
            } else {
                try {
                    DocumentsContract.buildDocumentUriUsingTree(
                        parentUri,
                        DocumentsContract.getTreeDocumentId(parentUri)
                    )
                } catch (e: Exception) {
                    parentUri
                }
            }

            try {
                val createdUri = DocumentsContract.createDocument(
                    context.contentResolver,
                    targetDocUri,
                    "application/octet-stream",
                    fileName
                )
                if (createdUri != null) {
                    return Result.success(createdUri)
                }
            } catch (e: Exception) {
                // fall through
            }

            // 3. Fallback for file:// or local paths
            if (parentUri.scheme == ContentResolver.SCHEME_FILE || parentUri.scheme == null) {
                val path = parentUri.path
                if (path != null) {
                    val pFile = File(path)
                    if (pFile.exists() && pFile.isDirectory) {
                        val newF = File(pFile, fileName)
                        if (newF.createNewFile() || newF.exists()) {
                            return Result.success(Uri.fromFile(newF))
                        }
                    }
                }
            }

            return Result.failure(Exception("Could not create file $fileName in folder"))
        } catch (e: Exception) {
            return Result.failure(e)
        }
    }

    private fun createSingleDirectory(parentUri: Uri, dirName: String): Result<Uri> {
        if (!isValidEntryName(dirName)) {
            return Result.failure(IllegalArgumentException("Invalid folder name"))
        }
        try {
            // 1. Try DocumentFile.fromTreeUri
            val parentDoc = DocumentFile.fromTreeUri(context, parentUri)
            if (parentDoc != null && parentDoc.exists() && parentDoc.isDirectory) {
                val newDir = parentDoc.createDirectory(dirName)
                if (newDir != null) {
                    return Result.success(newDir.uri)
                }
            }

            // 2. Try direct DocumentsContract.createDocument
            val targetDocUri = if (DocumentsContract.isDocumentUri(context, parentUri)) {
                parentUri
            } else {
                try {
                    DocumentsContract.buildDocumentUriUsingTree(
                        parentUri,
                        DocumentsContract.getTreeDocumentId(parentUri)
                    )
                } catch (e: Exception) {
                    parentUri
                }
            }

            try {
                val createdUri = DocumentsContract.createDocument(
                    context.contentResolver,
                    targetDocUri,
                    DocumentsContract.Document.MIME_TYPE_DIR,
                    dirName
                )
                if (createdUri != null) {
                    return Result.success(createdUri)
                }
            } catch (e: Exception) {
                // fall through
            }

            // 3. Fallback for file:// or local paths
            if (parentUri.scheme == ContentResolver.SCHEME_FILE || parentUri.scheme == null) {
                val path = parentUri.path
                if (path != null) {
                    val pFile = File(path)
                    if (pFile.exists() && pFile.isDirectory) {
                        val newD = File(pFile, dirName)
                        if (newD.mkdirs() || newD.exists()) {
                            return Result.success(Uri.fromFile(newD))
                        }
                    }
                }
            }

            return Result.failure(Exception("Could not create folder $dirName"))
        } catch (e: Exception) {
            return Result.failure(e)
        }
    }

    suspend fun renameItem(uri: Uri, newName: String): Result<Uri> = withContext(Dispatchers.IO) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Name cannot be empty"))
        }

        if (!isValidEntryName(trimmed)) {
            return@withContext Result.failure(IllegalArgumentException("Invalid name"))
        }

        // 1. Direct SAF DocumentsContract rename (primary API for SAF document URIs)
        try {
            val renamedUri = DocumentsContract.renameDocument(context.contentResolver, uri, trimmed)
            if (renamedUri != null) {
                return@withContext Result.success(renamedUri)
            }
        } catch (e: Exception) {
            // Fall through to other strategies
        }

        // 2. Tree DocumentFile rename (Note: DO NOT call DocumentFile.fromSingleUri as its renameTo throws UnsupportedOperationException)
        try {
            val treeDoc = DocumentFile.fromTreeUri(context, uri)
            if (treeDoc != null && treeDoc.exists()) {
                if (treeDoc.renameTo(trimmed)) {
                    return@withContext Result.success(treeDoc.uri)
                }
            }
        } catch (e: Exception) {
            // Fall through to other strategies
        }

        // 3. Fallback for file:// or local path URIs
        try {
            if (uri.scheme == ContentResolver.SCHEME_FILE || uri.scheme == null) {
                val path = uri.path
                if (path != null) {
                    val file = File(path).canonicalFile
                    val parent = file.parentFile?.canonicalFile
                    if (file.exists() && parent != null) {
                        val dest = File(parent, trimmed).canonicalFile
                        if (dest.path.startsWith(parent.path + File.separator) && file.renameTo(dest)) {
                            return@withContext Result.success(Uri.fromFile(dest))
                        }
                    }
                }
            }
        } catch (e: Exception) {
            // Fallback failed
        }

        Result.failure(Exception("Failed to rename item to $trimmed"))
    }

    suspend fun deleteItem(uri: Uri): Result<Boolean> = withContext(Dispatchers.IO) {
        // 1. Direct SAF DocumentsContract delete
        try {
            if (DocumentsContract.deleteDocument(context.contentResolver, uri)) {
                return@withContext Result.success(true)
            }
        } catch (e: Exception) {
            // Fall through
        }

        // 2. DocumentFile delete
        try {
            val doc = DocumentFile.fromTreeUri(context, uri)
                ?: DocumentFile.fromSingleUri(context, uri)
            if (doc != null && doc.delete()) {
                return@withContext Result.success(true)
            }
        } catch (e: Exception) {
            // Fall through
        }

        // 3. File delete
        try {
            if (uri.scheme == ContentResolver.SCHEME_FILE || uri.scheme == null) {
                val path = uri.path
                if (path != null) {
                    val file = File(path)
                    if (file.exists() && file.delete()) {
                        return@withContext Result.success(true)
                    }
                }
            }
        } catch (e: Exception) {
            // Fall through
        }

        Result.failure(Exception("Failed to delete item"))
    }

    private fun getMimeTypeForName(name: String): String {
        val ext = name.substringAfterLast('.', "").lowercase()
        return when (ext) {
            "html", "htm" -> "text/html"
            "css", "scss" -> "text/css"
            "js", "mjs", "ts", "tsx" -> "application/javascript"
            "json" -> "application/json"
            "xml" -> "text/xml"
            else -> "text/plain"
        }
    }
}
