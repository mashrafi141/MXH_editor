package com.codeeditor.app.model

import android.net.Uri

data class DocumentModel(
    val uri: Uri,
    val name: String,
    val language: String,
    var content: String,
    var savedContent: String,
    var cursorPosition: Int = 0
) {
    val isDirty: Boolean
        get() = content != savedContent
}

data class FileNode(
    val uri: Uri,
    val name: String,
    val isDirectory: Boolean,
    val children: List<FileNode> = emptyList(),
    val extension: String = "",
    val isExpanded: Boolean = false
)

data class EditorSettings(
    val fontSize: Float = 14f,
    val wordWrap: Boolean = false
)

data class FindReplaceState(
    val findText: String = "",
    val replaceText: String = "",
    val message: String? = null,
    val matchCount: Int = 0
)
