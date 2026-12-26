package com.codeeditor.app.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.codeeditor.app.model.DocumentModel
import com.codeeditor.app.model.EditorSettings
import com.codeeditor.app.model.FileNode
import com.codeeditor.app.model.FindReplaceState
import com.codeeditor.app.storage.WorkspaceManager
import com.codeeditor.app.syntax.treesitter.TreeSitterEngine
import com.codeeditor.app.util.LanguageDetector
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class CodeEditorViewModel(application: Application) : AndroidViewModel(application) {

    private val workspaceManager = WorkspaceManager(application)

    private val _workspaceUri = MutableStateFlow<Uri?>(null)
    val workspaceUri: StateFlow<Uri?> = _workspaceUri.asStateFlow()

    private val _workspaceName = MutableStateFlow<String?>("No Workspace Open")
    val workspaceName: StateFlow<String?> = _workspaceName.asStateFlow()

    private val _fileTree = MutableStateFlow<List<FileNode>>(emptyList())
    val fileTree: StateFlow<List<FileNode>> = _fileTree.asStateFlow()

    private val _expandedDirs = MutableStateFlow<Set<Uri>>(emptySet())
    val expandedDirs: StateFlow<Set<Uri>> = _expandedDirs.asStateFlow()

    private val _isLoadingTree = MutableStateFlow(false)
    val isLoadingTree: StateFlow<Boolean> = _isLoadingTree.asStateFlow()

    private val _openTabs = MutableStateFlow<List<DocumentModel>>(emptyList())
    val openTabs: StateFlow<List<DocumentModel>> = _openTabs.asStateFlow()

    private val _activeTabIndex = MutableStateFlow(-1)
    val activeTabIndex: StateFlow<Int> = _activeTabIndex.asStateFlow()

    private val _settings = MutableStateFlow(
        EditorSettings(
            fontSize = workspaceManager.getSavedFontSize(),
            wordWrap = workspaceManager.getSavedWordWrap()
        )
    )
    val settings: StateFlow<EditorSettings> = _settings.asStateFlow()

    private val _findReplaceState = MutableStateFlow(FindReplaceState())
    val findReplaceState: StateFlow<FindReplaceState> = _findReplaceState.asStateFlow()

    // Dialog States
    private val _showSettingsDialog = MutableStateFlow(false)
    val showSettingsDialog: StateFlow<Boolean> = _showSettingsDialog.asStateFlow()

    private val _showFindReplaceDialog = MutableStateFlow(false)
    val showFindReplaceDialog: StateFlow<Boolean> = _showFindReplaceDialog.asStateFlow()

    private val _showPreviewDialog = MutableStateFlow(false)
    val showPreviewDialog: StateFlow<Boolean> = _showPreviewDialog.asStateFlow()

    private val _pendingCloseTab = MutableStateFlow<Pair<Int, DocumentModel>?>(null)
    val pendingCloseTab: StateFlow<Pair<Int, DocumentModel>?> = _pendingCloseTab.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    // Revision tracker for external updates (undo, redo, find & replace) so editor doesn't overwrite active typing
    private val _contentRevision = MutableStateFlow(0L)
    val contentRevision: StateFlow<Long> = _contentRevision.asStateFlow()

    // Bounded Undo / Redo stacks per URI (max 50 items)
    private val undoStacks = mutableMapOf<Uri, ArrayDeque<String>>()
    private val redoStacks = mutableMapOf<Uri, ArrayDeque<String>>()

    init {
        restoreSavedWorkspace()
    }

    private fun restoreSavedWorkspace() {
        val saved = workspaceManager.getSavedWorkspaceUri()
        if (saved != null) {
            setWorkspace(saved)
        }
    }

    fun setWorkspace(uri: Uri) {
        viewModelScope.launch {
            _isLoadingTree.value = true
            val success = workspaceManager.takePersistablePermission(uri)
            if (success) {
                _workspaceUri.value = uri
                _workspaceName.value = uri.lastPathSegment?.substringAfterLast(':') ?: "Workspace"
                refreshFileTree()
            } else {
                _snackbarMessage.value = "Failed to obtain workspace permission"
            }
            _isLoadingTree.value = false
        }
    }

    fun refreshFileTree() {
        val uri = _workspaceUri.value ?: return
        viewModelScope.launch {
            _isLoadingTree.value = true
            val tree = workspaceManager.loadFileTree(uri)
            _fileTree.value = tree
            _isLoadingTree.value = false
        }
    }

    fun toggleDirExpanded(uri: Uri) {
        _expandedDirs.update { current ->
            if (current.contains(uri)) current - uri else current + uri
        }
    }

    fun openStandaloneFile(uri: Uri) {
        viewModelScope.launch {
            // OpenDocument normally grants persistable access. Continue with the current grant
            // even when a provider does not support persistence.
            workspaceManager.takePersistableFilePermission(uri)
            val name = workspaceManager.getDisplayName(uri)
            openFile(uri, name)
        }
    }

    fun openFile(uri: Uri, name: String) {
        // Check if already open
        val existingIndex = _openTabs.value.indexOfFirst { it.uri == uri }
        if (existingIndex != -1) {
            _activeTabIndex.value = existingIndex
            return
        }

        viewModelScope.launch {
            val result = workspaceManager.readFile(uri)
            result.onSuccess { content ->
                val language = LanguageDetector.detectLanguage(name)
                val newDoc = DocumentModel(
                    uri = uri,
                    name = name,
                    language = language,
                    content = content,
                    savedContent = content
                )
                _openTabs.update { it + newDoc }
                _activeTabIndex.value = _openTabs.value.lastIndex

                // Initialize undo stack
                undoStacks[uri] = ArrayDeque()
                redoStacks[uri] = ArrayDeque()
            }.onFailure {
                _snackbarMessage.value = "Failed to open file: ${it.localizedMessage}"
            }
        }
    }

    fun selectTab(index: Int) {
        if (index in _openTabs.value.indices) {
            _activeTabIndex.value = index
        }
    }

    fun updateActiveContent(newText: String) {
        val index = _activeTabIndex.value
        val tabs = _openTabs.value
        if (index !in tabs.indices) return

        val doc = tabs[index]
        if (doc.content == newText) return

        // Push to undo stack if text actually changed
        val undoQueue = undoStacks.getOrPut(doc.uri) { ArrayDeque() }
        if (undoQueue.isEmpty() || undoQueue.last() != doc.content) {
            if (undoQueue.size >= 50) {
                undoQueue.removeFirst()
            }
            undoQueue.addLast(doc.content)
            redoStacks[doc.uri]?.clear()
        }

        val updatedDoc = doc.copy(content = newText)
        val updatedTabs = tabs.toMutableList().apply { set(index, updatedDoc) }
        _openTabs.value = updatedTabs
    }

    /** Applies an externally generated edit as one undoable editor operation. */
    fun applyAiContent(newText: String) {
        val index = _activeTabIndex.value
        val tabs = _openTabs.value
        if (index !in tabs.indices) return
        if (tabs[index].content == newText) return
        updateActiveContent(newText)
        _contentRevision.value += 1
    }

    fun undo() {
        val index = _activeTabIndex.value
        val tabs = _openTabs.value
        if (index !in tabs.indices) return

        val doc = tabs[index]
        val undoQueue = undoStacks[doc.uri] ?: return
        if (undoQueue.isEmpty()) return

        val previousText = undoQueue.removeLast()
        val redoQueue = redoStacks.getOrPut(doc.uri) { ArrayDeque() }
        if (redoQueue.size >= 50) redoQueue.removeFirst()
        redoQueue.addLast(doc.content)

        val updatedDoc = doc.copy(content = previousText)
        val updatedTabs = tabs.toMutableList().apply { set(index, updatedDoc) }
        _openTabs.value = updatedTabs
        _contentRevision.value += 1
    }

    fun redo() {
        val index = _activeTabIndex.value
        val tabs = _openTabs.value
        if (index !in tabs.indices) return

        val doc = tabs[index]
        val redoQueue = redoStacks[doc.uri] ?: return
        if (redoQueue.isEmpty()) return

        val nextText = redoQueue.removeLast()
        val undoQueue = undoStacks.getOrPut(doc.uri) { ArrayDeque() }
        if (undoQueue.size >= 50) undoQueue.removeFirst()
        undoQueue.addLast(doc.content)

        val updatedDoc = doc.copy(content = nextText)
        val updatedTabs = tabs.toMutableList().apply { set(index, updatedDoc) }
        _openTabs.value = updatedTabs
        _contentRevision.value += 1
    }

    fun saveActiveDocument() {
        val index = _activeTabIndex.value
        val tabs = _openTabs.value
        if (index !in tabs.indices) return

        val doc = tabs[index]
        val savingContent = doc.content
        viewModelScope.launch {
            val result = workspaceManager.writeFile(doc.uri, savingContent)
            result.onSuccess {
                _openTabs.update { currentTabs ->
                    currentTabs.map { tab ->
                        if (tab.uri == doc.uri) tab.copy(savedContent = savingContent) else tab
                    }
                }
                _snackbarMessage.value = "Saved ${doc.name}"
            }.onFailure {
                _snackbarMessage.value = "Failed to save ${doc.name}: ${it.localizedMessage}"
            }
        }
    }

    fun requestCloseTab(index: Int) {
        val tabs = _openTabs.value
        if (index !in tabs.indices) return

        val doc = tabs[index]
        if (doc.isDirty) {
            _pendingCloseTab.value = Pair(index, doc)
        } else {
            forceCloseTab(index)
        }
    }

    fun dismissPendingCloseTab() {
        _pendingCloseTab.value = null
    }

    fun confirmCloseTabWithSave() {
        val pending = _pendingCloseTab.value ?: return
        val doc = pending.second
        val savingContent = doc.content
        viewModelScope.launch {
            val result = workspaceManager.writeFile(doc.uri, savingContent)
            result.onSuccess {
                _snackbarMessage.value = "Saved ${doc.name}"
                val currentIndex = _openTabs.value.indexOfFirst { it.uri == doc.uri }
                if (currentIndex != -1) forceCloseTab(currentIndex)
            }.onFailure {
                _snackbarMessage.value = "Failed to save ${doc.name}: ${it.localizedMessage}"
            }
            _pendingCloseTab.value = null
        }
    }

    fun confirmCloseTabDiscard() {
        val pending = _pendingCloseTab.value ?: return
        val currentIndex = _openTabs.value.indexOfFirst { it.uri == pending.second.uri }
        if (currentIndex != -1) forceCloseTab(currentIndex)
        _pendingCloseTab.value = null
    }

    private fun forceCloseTab(index: Int) {
        val tabs = _openTabs.value.toMutableList()
        if (index !in tabs.indices) return

        val closingDoc = tabs.removeAt(index)
        undoStacks.remove(closingDoc.uri)
        redoStacks.remove(closingDoc.uri)
        TreeSitterEngine.releaseDocument("${closingDoc.uri}#${closingDoc.name}")

        _openTabs.value = tabs
        val currentIndex = _activeTabIndex.value
        if (tabs.isEmpty()) {
            _activeTabIndex.value = -1
        } else if (currentIndex >= tabs.size) {
            _activeTabIndex.value = tabs.lastIndex
        } else if (index <= currentIndex && currentIndex > 0) {
            _activeTabIndex.value = currentIndex - 1
        }
    }

    fun createFile(parentUri: Uri, input: String) {
        val trimmed = input.trim()
        if (trimmed.isBlank()) {
            _snackbarMessage.value = "File name cannot be empty"
            return
        }
        val items = trimmed.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        if (items.isEmpty()) return

        viewModelScope.launch {
            var lastCreatedUri: Uri? = null
            var lastCreatedName: String? = null
            val errors = mutableListOf<String>()
            val createdNames = mutableListOf<String>()

            for (item in items) {
                val result = workspaceManager.createFile(parentUri, item)
                result.onSuccess { uri ->
                    val name = item.substringAfterLast('/')
                    createdNames.add(name)
                    lastCreatedUri = uri
                    lastCreatedName = name
                }.onFailure {
                    val errorMsg = it.localizedMessage ?: it.message ?: "Failed"
                    errors.add("$item: $errorMsg")
                }
            }

            _expandedDirs.update { it + parentUri }
            refreshFileTree()

            if (createdNames.isNotEmpty()) {
                if (errors.isEmpty()) {
                    _snackbarMessage.value = if (createdNames.size == 1) {
                        "Created ${createdNames.first()}"
                    } else {
                        "Created ${createdNames.size} files: ${createdNames.joinToString(", ")}"
                    }
                } else {
                    _snackbarMessage.value = "Created: ${createdNames.joinToString(", ")}. Failed: ${errors.joinToString(", ")}"
                }

                if (lastCreatedUri != null && lastCreatedName != null) {
                    openFile(lastCreatedUri!!, lastCreatedName!!)
                }
            } else if (errors.isNotEmpty()) {
                _snackbarMessage.value = "Failed to create file: ${errors.joinToString(", ")}"
            }
        }
    }

    fun createFolder(parentUri: Uri, input: String) {
        val trimmed = input.trim()
        if (trimmed.isBlank()) {
            _snackbarMessage.value = "Folder name cannot be empty"
            return
        }
        val items = trimmed.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        if (items.isEmpty()) return

        viewModelScope.launch {
            val createdUris = mutableListOf<Uri>()
            val createdNames = mutableListOf<String>()
            val errors = mutableListOf<String>()

            for (item in items) {
                val result = workspaceManager.createDirectory(parentUri, item)
                result.onSuccess { uri ->
                    createdUris.add(uri)
                    createdNames.add(item)
                }.onFailure {
                    val errorMsg = it.localizedMessage ?: it.message ?: "Failed"
                    errors.add("$item: $errorMsg")
                }
            }

            _expandedDirs.update { it + parentUri + createdUris }
            refreshFileTree()

            if (createdNames.isNotEmpty()) {
                if (errors.isEmpty()) {
                    _snackbarMessage.value = if (createdNames.size == 1) {
                        "Created folder ${createdNames.first()}"
                    } else {
                        "Created folders: ${createdNames.joinToString(", ")}"
                    }
                } else {
                    _snackbarMessage.value = "Created: ${createdNames.joinToString(", ")}. Failed: ${errors.joinToString(", ")}"
                }
            } else if (errors.isNotEmpty()) {
                _snackbarMessage.value = "Failed to create folder: ${errors.joinToString(", ")}"
            }
        }
    }

    fun renameItem(uri: Uri, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isBlank()) {
            _snackbarMessage.value = "Name cannot be empty"
            return
        }
        viewModelScope.launch {
            val result = workspaceManager.renameItem(uri, trimmed)
            result.onSuccess { newUri ->
                _snackbarMessage.value = "Renamed to $trimmed"
                // Update open tab if open
                val tabs = _openTabs.value.toMutableList()
                val tabIndex = tabs.indexOfFirst { it.uri == uri }
                if (tabIndex != -1) {
                    val oldDoc = tabs[tabIndex]
                    TreeSitterEngine.releaseDocument("${oldDoc.uri}#${oldDoc.name}")
                    tabs[tabIndex] = oldDoc.copy(
                        uri = newUri,
                        name = trimmed,
                        language = LanguageDetector.detectLanguage(trimmed)
                    )
                    undoStacks.remove(oldDoc.uri)?.let { undoStacks[newUri] = it }
                    redoStacks.remove(oldDoc.uri)?.let { redoStacks[newUri] = it }
                    _openTabs.value = tabs
                }
                refreshFileTree()
            }.onFailure {
                val errorMsg = it.localizedMessage ?: it.message ?: "Could not rename item"
                _snackbarMessage.value = "Failed to rename: $errorMsg"
            }
        }
    }

    fun deleteItem(uri: Uri) {
        viewModelScope.launch {
            val result = workspaceManager.deleteItem(uri)
            result.onSuccess {
                _snackbarMessage.value = "Item deleted"
                // If this file was open, close tab
                val tabIndex = _openTabs.value.indexOfFirst { it.uri == uri }
                if (tabIndex != -1) {
                    forceCloseTab(tabIndex)
                }
                refreshFileTree()
            }.onFailure {
                _snackbarMessage.value = "Failed to delete: ${it.localizedMessage}"
            }
        }
    }

    // Find & Replace
    fun showFindReplace() {
        _showFindReplaceDialog.value = true
    }

    fun hideFindReplace() {
        _showFindReplaceDialog.value = false
    }

    fun findText(query: String) {
        val index = _activeTabIndex.value
        val tabs = _openTabs.value
        if (index !in tabs.indices || query.isEmpty()) {
            _findReplaceState.value = FindReplaceState(findText = query, message = "Empty query", matchCount = 0)
            return
        }
        val content = tabs[index].content
        var count = 0
        var pos = 0
        while (pos != -1) {
            pos = content.indexOf(query, pos, ignoreCase = false)
            if (pos != -1) {
                count++
                pos += query.length
            }
        }
        _findReplaceState.value = FindReplaceState(
            findText = query,
            matchCount = count,
            message = if (count > 0) "Found $count occurrence(s)" else "No matches found"
        )
    }

    fun replaceAll(findText: String, replaceWith: String) {
        val index = _activeTabIndex.value
        val tabs = _openTabs.value
        if (index !in tabs.indices || findText.isEmpty()) {
            _findReplaceState.value = FindReplaceState(
                findText = findText,
                replaceText = replaceWith,
                message = "Replaced 0 occurrence(s)",
                matchCount = 0
            )
            return
        }
        val content = tabs[index].content
        if (!content.contains(findText)) {
            _findReplaceState.value = FindReplaceState(
                findText = findText,
                replaceText = replaceWith,
                message = "Replaced 0 occurrence(s)",
                matchCount = 0
            )
            return
        }

        // Count replacements
        var count = 0
        var pos = 0
        while (pos != -1) {
            pos = content.indexOf(findText, pos)
            if (pos != -1) {
                count++
                pos += findText.length
            }
        }

        val newContent = content.replace(findText, replaceWith)
        updateActiveContent(newContent)
        _contentRevision.value += 1

        _findReplaceState.value = FindReplaceState(
            findText = findText,
            replaceText = replaceWith,
            message = "Replaced $count occurrence(s)",
            matchCount = 0
        )
    }

    // Settings
    fun showSettings() {
        _showSettingsDialog.value = true
    }

    fun hideSettings() {
        _showSettingsDialog.value = false
    }

    fun applySettings(fontSize: Float, wordWrap: Boolean) {
        _settings.value = EditorSettings(fontSize = fontSize, wordWrap = wordWrap)
        workspaceManager.saveSettings(fontSize, wordWrap)
        _showSettingsDialog.value = false
        _snackbarMessage.value = "Settings applied"
    }

    // Preview
    fun showPreview() {
        _showPreviewDialog.value = true
    }

    fun hidePreview() {
        _showPreviewDialog.value = false
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    override fun onCleared() {
        super.onCleared()
        TreeSitterEngine.clearSessions()
    }
}
