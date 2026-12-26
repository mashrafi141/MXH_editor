package com.codeeditor.app.ui

import android.net.Uri
import android.os.Build
import androidx.compose.ui.platform.LocalContext
import com.codeeditor.app.ai.AiAssistantClient
import com.codeeditor.app.ai.AiConfig
import com.codeeditor.app.ai.AiEditProposal
import com.codeeditor.app.ai.AiEditTask
import com.codeeditor.app.ui.dialogs.AiAssistantDialog
import com.codeeditor.app.ui.dialogs.AiDiffPreviewDialog
import com.codeeditor.app.ui.dialogs.LspServersDialog
import com.codeeditor.app.lsp.LocalLanguageServerManager
import com.codeeditor.app.lsp.LspDocumentSession
import com.codeeditor.app.lsp.LspLocation
import com.codeeditor.app.lsp.LspResponseParser
import com.codeeditor.app.lsp.LspSymbol
import com.codeeditor.app.lsp.LspTextEdit
import com.codeeditor.app.lsp.LspTextPosition
import com.codeeditor.app.lsp.LspCompletionItem
import com.codeeditor.app.lsp.openDocument
import com.codeeditor.app.ui.components.LspToolsPanel
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.viewmodel.compose.viewModel
import com.codeeditor.app.ui.components.CodeEditorArea
import com.codeeditor.app.ui.components.EditorToolbar
import com.codeeditor.app.ui.components.EditorTopAppBar
import com.codeeditor.app.ui.components.FileExplorerDrawer
import com.codeeditor.app.ui.components.TabStrip
import com.codeeditor.app.ui.dialogs.CreateFileDialog
import com.codeeditor.app.ui.dialogs.DeleteConfirmDialog
import com.codeeditor.app.ui.dialogs.FindReplaceDialog
import com.codeeditor.app.ui.dialogs.PreviewDialog
import com.codeeditor.app.ui.dialogs.RenameDialog
import com.codeeditor.app.ui.dialogs.SettingsDialog
import com.codeeditor.app.ui.dialogs.UnsavedChangesDialog
import com.codeeditor.app.ui.theme.CodeEditorTheme
import com.codeeditor.app.ui.theme.EditorBackground
import com.codeeditor.app.viewmodel.CodeEditorViewModel
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay

@Composable
fun CodeEditorApp(viewModel: CodeEditorViewModel = viewModel()) {
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    val aiClient = remember { AiAssistantClient(context.applicationContext) }
    val lspManager = remember { LocalLanguageServerManager(context.applicationContext) }
    var showAiDialog by remember { mutableStateOf(false) }
    var showLspDialog by remember { mutableStateOf(false) }
    var lspStatusRevision by remember { mutableStateOf(0) }
    var lspRestartNonce by remember { mutableStateOf(0) }
    val lspStatuses = remember(lspManager, lspStatusRevision, showLspDialog) { lspManager.serverStatuses() }
    val installedLspIds = remember(lspStatuses) { lspStatuses.filter { it.isBundled }.map { it.spec.id }.toSet() }
    val deviceAbis = remember { Build.SUPPORTED_ABIS.toList() }
    var aiConfig by remember { mutableStateOf(aiClient.loadConfig()) }
    var aiAnswer by remember { mutableStateOf<String?>(null) }
    var aiError by remember { mutableStateOf<String?>(null) }
    var aiLoading by remember { mutableStateOf(false) }
    var aiProposal by remember { mutableStateOf<AiEditProposal?>(null) }
    var showAiDiff by remember { mutableStateOf(false) }
    var editorCursorOffset by remember { mutableStateOf(0) }
    var lspSession by remember { mutableStateOf<LspDocumentSession?>(null) }
    var lspStatus by remember { mutableStateOf("") }
    var lspCompletions by remember { mutableStateOf<List<LspCompletionItem>>(emptyList()) }
    var lspHoverText by remember { mutableStateOf<String?>(null) }
    var lspSymbols by remember { mutableStateOf<List<LspSymbol>>(emptyList()) }
    var lspReferences by remember { mutableStateOf<List<LspLocation>>(emptyList()) }
    var lspSyncedContent by remember { mutableStateOf<String?>(null) }
    var completionInsertText by remember { mutableStateOf<String?>(null) }
    var completionInsertRevision by remember { mutableStateOf(0) }
    var externalCursorOffset by remember { mutableStateOf<Int?>(null) }
    var externalCursorRevision by remember { mutableStateOf(0) }
    var pendingDefinitionNavigation by remember { mutableStateOf<Pair<Uri, Pair<Int, Int>>?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    // Collect state
    val workspaceUri by viewModel.workspaceUri.collectAsState()
    val workspaceName by viewModel.workspaceName.collectAsState()
    val fileTree by viewModel.fileTree.collectAsState()
    val expandedDirs by viewModel.expandedDirs.collectAsState()
    val isLoadingTree by viewModel.isLoadingTree.collectAsState()

    val openTabs by viewModel.openTabs.collectAsState()
    val activeTabIndex by viewModel.activeTabIndex.collectAsState()
    val activeDoc = if (activeTabIndex in openTabs.indices) openTabs[activeTabIndex] else null

    val settings by viewModel.settings.collectAsState()
    val findReplaceState by viewModel.findReplaceState.collectAsState()
    val snackbarMessage by viewModel.snackbarMessage.collectAsState()

    val showSettingsDialog by viewModel.showSettingsDialog.collectAsState()
    val showFindReplaceDialog by viewModel.showFindReplaceDialog.collectAsState()
    val showPreviewDialog by viewModel.showPreviewDialog.collectAsState()
    val pendingCloseTab by viewModel.pendingCloseTab.collectAsState()
    val contentRevision by viewModel.contentRevision.collectAsState()

    // Local dialog triggers for file creation/rename/delete
    var createDialogTarget by remember { mutableStateOf<Pair<Uri, Boolean>?>(null) } // target parentUri, isFolder
    var renameDialogTarget by remember { mutableStateOf<Pair<Uri, String>?>(null) } // target Uri, currentName
    var deleteDialogTarget by remember { mutableStateOf<Pair<Uri, String>?>(null) } // target Uri, itemName

    // Storage Access Framework Launcher
    val openWorkspaceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) viewModel.setWorkspace(uri)
    }

    // Open one document directly without requiring the user to select a workspace folder.
    val openFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.openStandaloneFile(uri)
    }

    DisposableEffect(lspManager) {
        onDispose { lspManager.stopAll() }
    }

    val allLspDiagnostics by lspManager.diagnostics.documents.collectAsState()
    val activeLspUri = lspSession?.documentUri?.toString()
    val activeLspDiagnostics = activeLspUri?.let { allLspDiagnostics[it] }.orEmpty()

    // Start an APK-bundled, on-device language server for the active document. No cloud service
    // is used. If no compatible executable is bundled for this ABI, the editor remains usable.
    LaunchedEffect(activeDoc?.uri, activeDoc?.language, workspaceUri, installedLspIds, lspRestartNonce) {
        editorCursorOffset = 0
        externalCursorOffset = null
        lspSession?.close()
        lspSession = null
        lspCompletions = emptyList()
        lspHoverText = null
        lspSymbols = emptyList()
        lspReferences = emptyList()
        lspSyncedContent = null
        val doc = activeDoc
        if (doc == null) {
            lspStatus = ""
        } else {
            val languageId = editorLanguageId(doc.language, doc.name)
            val spec = languageId?.let { lspManager.serverForLanguage(it) }
            if (spec == null) {
                lspStatus = "LSP is not available for ${doc.language}."
            } else if (spec.id !in installedLspIds) {
                lspStatus = "${spec.displayName} is not bundled in this APK for this device ABI."
            } else {
                lspStatus = "Starting ${spec.displayName}…"
                val result = lspManager.openDocument(
                    context = context.applicationContext,
                    editorLanguage = doc.language,
                    displayName = doc.name,
                    documentKey = doc.uri.toString(),
                    content = doc.content,
                    workspaceUri = workspaceUri
                )
                result.onSuccess { session ->
                    lspSession = session
                    lspSyncedContent = doc.content
                    lspStatus = "Connected: ${spec.displayName} · local/offline"
                    lspStatusRevision += 1
                }.onFailure { error ->
                    lspStatus = "LSP failed: ${error.localizedMessage ?: error.message ?: "unknown error"}"
                    lspStatusRevision += 1
                }
            }
        }
    }

    // Debounced full-document sync followed by real server completion requests. The LSP server
    // receives UTF-16 line/character positions as required by the negotiated client encoding.
    LaunchedEffect(lspSession, activeDoc?.content, editorCursorOffset) {
        val session = lspSession ?: return@LaunchedEffect
        val doc = activeDoc ?: return@LaunchedEffect
        delay(220)
        runCatching {
            if (lspSyncedContent != doc.content) {
                session.update(doc.content)
                lspSyncedContent = doc.content
            }
            if (session.server.supports("completion")) {
                val (line, character) = LspTextPosition.lineCharacterAt(doc.content, editorCursorOffset)
                val response = session.completion(line, character)
                lspCompletions = LspResponseParser.completionItems(response).take(30)
            } else {
                lspCompletions = emptyList()
            }
        }.onFailure { error ->
            lspStatus = "LSP request failed: ${error.localizedMessage ?: error.message}"
            lspCompletions = emptyList()
        }
    }

    // Complete navigation after a target document has been opened (including SAF-backed files).
    LaunchedEffect(pendingDefinitionNavigation, openTabs) {
        val pending = pendingDefinitionNavigation ?: return@LaunchedEffect
        val index = openTabs.indexOfFirst { it.uri == pending.first }
        if (index >= 0) {
            viewModel.selectTab(index)
            val doc = openTabs[index]
            externalCursorOffset = LspTextPosition.offsetAt(doc.content, pending.second.first, pending.second.second)
            externalCursorRevision += 1
            pendingDefinitionNavigation = null
        }
    }

    // Snackbar effects
    LaunchedEffect(snackbarMessage) {
        snackbarMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearSnackbar()
        }
    }

    CodeEditorTheme {
        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = {
                ModalDrawerSheet {
                    FileExplorerDrawer(
                        workspaceName = workspaceName,
                        workspaceUri = workspaceUri,
                        fileTree = fileTree,
                        expandedDirs = expandedDirs,
                        isLoading = isLoadingTree,
                        onOpenWorkspace = {
                            coroutineScope.launch { drawerState.close() }
                            openWorkspaceLauncher.launch(null)
                        },
                        onOpenFilePicker = {
                            coroutineScope.launch { drawerState.close() }
                            openFileLauncher.launch(arrayOf("*/*"))
                        },
                        onRefreshWorkspace = { viewModel.refreshFileTree() },
                        onOpenFile = { uri, name ->
                            coroutineScope.launch { drawerState.close() }
                            viewModel.openFile(uri, name)
                        },
                        onToggleDir = { viewModel.toggleDirExpanded(it) },
                        onCreateFile = { parentUri ->
                            createDialogTarget = Pair(parentUri, false)
                        },
                        onCreateFolder = { parentUri ->
                            createDialogTarget = Pair(parentUri, true)
                        },
                        onRenameItem = { uri, name ->
                            renameDialogTarget = Pair(uri, name)
                        },
                        onDeleteItem = { uri, name ->
                            deleteDialogTarget = Pair(uri, name)
                        }
                    )
                }
            }
        ) {
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    EditorTopAppBar(
                        title = activeDoc?.name ?: "MXH Editors",
                        isDirty = activeDoc?.isDirty == true,
                        onToggleExplorer = {
                            coroutineScope.launch {
                                if (drawerState.isClosed) drawerState.open() else drawerState.close()
                            }
                        },
                        onUndo = { viewModel.undo() },
                        onRedo = { viewModel.redo() },
                        onSave = {
                            viewModel.saveActiveDocument()
                            val session = lspSession
                            val document = activeDoc
                            if (session != null && document != null) coroutineScope.launch {
                                runCatching { session.save(document.content) }
                                    .onFailure { snackbarHostState.showSnackbar("LSP save notification failed: ${it.localizedMessage}") }
                            }
                        },
                        onOpenSettings = { viewModel.showSettings() },
                        onOpenAiAssistant = { showAiDialog = true },
                        onOpenLspManager = { showLspDialog = true },
                        canSave = activeDoc != null
                    )
                }
            ) { paddingValues ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues)
                        .background(EditorBackground)
                ) {
                    // Open Tabs
                    TabStrip(
                        tabs = openTabs,
                        activeTabIndex = activeTabIndex,
                        onSelectTab = { viewModel.selectTab(it) },
                        onCloseTab = { viewModel.requestCloseTab(it) }
                    )

                    // Toolbar
                    EditorToolbar(
                        activeLanguage = activeDoc?.language,
                        fontSize = settings.fontSize,
                        wordWrap = settings.wordWrap,
                        onFindReplace = { viewModel.showFindReplace() },
                        onDecreaseFont = {
                            if (settings.fontSize > 10f) {
                                viewModel.applySettings(settings.fontSize - 1f, settings.wordWrap)
                            }
                        },
                        onIncreaseFont = {
                            if (settings.fontSize < 28f) {
                                viewModel.applySettings(settings.fontSize + 1f, settings.wordWrap)
                            }
                        },
                        onToggleWordWrap = {
                            viewModel.applySettings(settings.fontSize, !settings.wordWrap)
                        },
                        onPreview = { viewModel.showPreview() },
                        hasActiveDoc = activeDoc != null,
                        onGoToDefinition = {
                            val session = lspSession
                            val doc = activeDoc
                            if (session == null || doc == null) {
                                coroutineScope.launch { snackbarHostState.showSnackbar("Install and start the matching local language server first.") }
                            } else {
                                coroutineScope.launch {
                                    runCatching {
                                        val (line, character) = LspTextPosition.lineCharacterAt(doc.content, editorCursorOffset)
                                        session.definition(line, character)
                                    }.onSuccess { response ->
                                        val location = LspResponseParser.locations(response).firstOrNull()
                                        if (location == null) {
                                            snackbarHostState.showSnackbar("No definition found.")
                                        } else {
                                            val targetUri = lspManager.resolveOriginalUri(location.uri)
                                            if (targetUri == doc.uri) {
                                                externalCursorOffset = LspTextPosition.offsetAt(doc.content, location.startLine, location.startCharacter)
                                                externalCursorRevision += 1
                                            } else if (targetUri != null) {
                                                pendingDefinitionNavigation = targetUri to (location.startLine to location.startCharacter)
                                                viewModel.openFile(targetUri, targetUri.lastPathSegment?.substringAfterLast('/') ?: "Definition")
                                            } else {
                                                snackbarHostState.showSnackbar("Definition target is outside the mirrored workspace.")
                                            }
                                        }
                                    }.onFailure { error -> snackbarHostState.showSnackbar("Go to Definition failed: ${error.localizedMessage}") }
                                }
                            }
                        }
                    )

                    // Code Area
                    Box(modifier = Modifier.weight(1f)) {
                        CodeEditorArea(
                            document = activeDoc,
                            contentRevision = contentRevision,
                            fontSize = settings.fontSize,
                            wordWrap = settings.wordWrap,
                            onContentChange = { viewModel.updateActiveContent(it) },
                            onOpenWorkspace = { openWorkspaceLauncher.launch(null) },
                            onOpenFile = { openFileLauncher.launch(arrayOf("*/*")) },
                            onUndo = { viewModel.undo() },
                            onRedo = { viewModel.redo() },
                            onShowSnackbar = { message ->
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar(message)
                                }
                            },
                            onCursorPositionChange = { editorCursorOffset = it },
                            completionInsertText = completionInsertText,
                            completionInsertRevision = completionInsertRevision,
                            externalCursorOffset = externalCursorOffset,
                            externalCursorRevision = externalCursorRevision
                        )
                    }
                    val navigateToLocation: (LspLocation) -> Unit = { location ->
                        val doc = activeDoc
                        val targetUri = lspManager.resolveOriginalUri(location.uri)
                        if (doc != null && targetUri == doc.uri) {
                            externalCursorOffset = LspTextPosition.offsetAt(doc.content, location.startLine, location.startCharacter)
                            externalCursorRevision += 1
                        } else if (targetUri != null) {
                            pendingDefinitionNavigation = targetUri to (location.startLine to location.startCharacter)
                            viewModel.openFile(targetUri, targetUri.lastPathSegment?.substringAfterLast('/') ?: "Target")
                        } else {
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar("Target is outside the mirrored workspace.")
                            }
                        }
                    }
                    LspToolsPanel(
                        status = lspStatus,
                        completions = lspCompletions,
                        diagnostics = activeLspDiagnostics,
                        connected = lspSession != null,
                        onHover = {
                            val session = lspSession
                            val doc = activeDoc
                            if (session != null && doc != null) coroutineScope.launch {
                                runCatching {
                                    val (line, character) = LspTextPosition.lineCharacterAt(doc.content, editorCursorOffset)
                                    LspResponseParser.hoverText(session.hover(line, character))
                                }.onSuccess { text ->
                                    lspHoverText = text
                                    if (text == null) snackbarHostState.showSnackbar("No hover information available.")
                                }.onFailure { error ->
                                    snackbarHostState.showSnackbar("Hover failed: ${error.localizedMessage ?: error.message}")
                                }
                            }
                        },
                        onFormat = {
                            val session = lspSession
                            val doc = activeDoc
                            if (session != null && doc != null) coroutineScope.launch {
                                runCatching {
                                    if (lspSyncedContent != doc.content) {
                                        session.update(doc.content)
                                        lspSyncedContent = doc.content
                                    }
                                    LspResponseParser.textEdits(session.formatting())
                                }.onSuccess { edits ->
                                    if (edits.isEmpty()) {
                                        snackbarHostState.showSnackbar("Document is already formatted.")
                                    } else {
                                        viewModel.applyAiContent(LspTextPosition.applyTextEdits(doc.content, edits))
                                        snackbarHostState.showSnackbar("Formatted document via local LSP. You can Undo if needed.")
                                    }
                                }.onFailure { error ->
                                    snackbarHostState.showSnackbar("Format failed: ${error.localizedMessage ?: error.message}")
                                }
                            }
                        },
                        onReferences = {
                            val session = lspSession
                            val doc = activeDoc
                            if (session != null && doc != null) coroutineScope.launch {
                                runCatching {
                                    val (line, character) = LspTextPosition.lineCharacterAt(doc.content, editorCursorOffset)
                                    LspResponseParser.locations(session.references(line, character))
                                }.onSuccess { found ->
                                    lspReferences = found
                                    if (found.isEmpty()) snackbarHostState.showSnackbar("No references found.")
                                }.onFailure { error ->
                                    snackbarHostState.showSnackbar("References failed: ${error.localizedMessage ?: error.message}")
                                }
                            }
                        },
                        onSymbols = {
                            val session = lspSession
                            if (session != null) coroutineScope.launch {
                                runCatching {
                                    LspResponseParser.symbols(session.documentSymbols())
                                }.onSuccess { found ->
                                    lspSymbols = found
                                    if (found.isEmpty()) snackbarHostState.showSnackbar("No document symbols found.")
                                }.onFailure { error ->
                                    snackbarHostState.showSnackbar("Symbols failed: ${error.localizedMessage ?: error.message}")
                                }
                            }
                        },
                        hoverText = lspHoverText,
                        onDismissHover = { lspHoverText = null },
                        symbols = lspSymbols,
                        onSymbolSelected = { symbol ->
                            val doc = activeDoc ?: return@LspToolsPanel
                            externalCursorOffset = LspTextPosition.offsetAt(doc.content, symbol.startLine, symbol.startCharacter)
                            externalCursorRevision += 1
                        },
                        onDismissSymbols = { lspSymbols = emptyList() },
                        references = lspReferences,
                        onReferenceSelected = navigateToLocation,
                        onDismissReferences = { lspReferences = emptyList() },
                        onCompletionSelected = { item ->
                            val insert = item.insertText ?: item.label
                            val doc = activeDoc
                            val editRange = item.editRange
                            if (doc != null && editRange != null) {
                                viewModel.applyAiContent(LspTextPosition.applyTextEdits(doc.content, listOf(LspTextEdit(editRange, insert))))
                            } else {
                                completionInsertText = insert
                                completionInsertRevision += 1
                            }
                            lspCompletions = emptyList()
                        },
                        onDiagnosticSelected = { diagnostic ->
                            val doc = activeDoc
                            if (doc != null) {
                                externalCursorOffset = LspTextPosition.offsetAt(doc.content, diagnostic.line, diagnostic.character)
                                externalCursorRevision += 1
                            }
                        },
                        onDismissCompletions = { lspCompletions = emptyList() }
                    )
                }
            }
        }

        // Dialogs
        createDialogTarget?.let { (parentUri, isFolder) ->
            CreateFileDialog(
                isFolder = isFolder,
                onDismiss = { createDialogTarget = null },
                onConfirm = { name ->
                    createDialogTarget = null
                    if (isFolder) {
                        viewModel.createFolder(parentUri, name)
                    } else {
                        viewModel.createFile(parentUri, name)
                    }
                }
            )
        }

        renameDialogTarget?.let { (uri, currentName) ->
            RenameDialog(
                currentName = currentName,
                onDismiss = { renameDialogTarget = null },
                onConfirm = { newName ->
                    renameDialogTarget = null
                    viewModel.renameItem(uri, newName)
                }
            )
        }

        deleteDialogTarget?.let { (uri, itemName) ->
            DeleteConfirmDialog(
                itemName = itemName,
                onDismiss = { deleteDialogTarget = null },
                onConfirm = {
                    deleteDialogTarget = null
                    viewModel.deleteItem(uri)
                }
            )
        }

        pendingCloseTab?.let { (_, doc) ->
            UnsavedChangesDialog(
                fileName = doc.name,
                onSaveAndClose = { viewModel.confirmCloseTabWithSave() },
                onDiscard = { viewModel.confirmCloseTabDiscard() },
                onCancel = { viewModel.dismissPendingCloseTab() }
            )
        }

        if (showFindReplaceDialog) {
            FindReplaceDialog(
                state = findReplaceState,
                onFind = { viewModel.findText(it) },
                onReplaceAll = { find, replace -> viewModel.replaceAll(find, replace) },
                onDismiss = { viewModel.hideFindReplace() }
            )
        }

        if (showSettingsDialog) {
            SettingsDialog(
                currentSettings = settings,
                hasActiveFile = activeDoc != null,
                onPreviewCurrentFile = { viewModel.showPreview() },
                onApply = { fontSize, wordWrap -> viewModel.applySettings(fontSize, wordWrap) },
                onDismiss = { viewModel.hideSettings() }
            )
        }

        if (showPreviewDialog) {
            PreviewDialog(
                document = activeDoc,
                onDismiss = { viewModel.hidePreview() }
            )
        }

        if (showLspDialog) {
            LspServersDialog(
                statuses = lspStatuses,
                deviceAbis = deviceAbis,
                onStopServer = { serverId ->
                    lspManager.stopServer(serverId)
                    if (lspSession?.server?.serverId == serverId) {
                        lspSession = null
                        lspCompletions = emptyList()
                        lspHoverText = null
                        lspSymbols = emptyList()
                        lspReferences = emptyList()
                        lspStatus = "Language server stopped."
                    }
                    lspStatusRevision += 1
                },
                onRestartServer = { serverId ->
                    lspManager.stopServer(serverId)
                    if (lspSession?.server?.serverId == serverId) {
                        lspSession = null
                        lspCompletions = emptyList()
                        lspHoverText = null
                        lspSymbols = emptyList()
                        lspReferences = emptyList()
                    }
                    val doc = activeDoc
                    val matchingSpec = doc?.let { editorLanguageId(it.language, it.name) }?.let { lspManager.serverForLanguage(it) }
                    if (matchingSpec?.id == serverId) {
                        lspRestartNonce += 1
                        lspStatus = "Restarting ${matchingSpec.displayName}…"
                        showLspDialog = false
                    } else {
                        val targetName = lspStatuses.firstOrNull { it.spec.id == serverId }?.spec?.displayName ?: serverId
                        val langs = lspStatuses.firstOrNull { it.spec.id == serverId }?.spec?.languageIds?.joinToString().orEmpty()
                        coroutineScope.launch {
                            snackbarHostState.showSnackbar("Open a $langs file to start $targetName.")
                        }
                    }
                    lspStatusRevision += 1
                },
                onRefresh = { lspStatusRevision += 1 },
                onDismiss = { showLspDialog = false }
            )
        }

        if (showAiDialog) {
            AiAssistantDialog(
                initialConfig = aiConfig,
                currentCode = activeDoc?.content.orEmpty(),
                language = activeDoc?.language ?: "unknown",
                onSaveConfig = { config ->
                    aiClient.saveConfig(config)
                    aiConfig = config
                    aiError = null
                    aiAnswer = null
                },
                onClearConfig = {
                    aiClient.clearConfig()
                    aiConfig = aiClient.loadConfig()
                    aiError = null
                    aiAnswer = null
                },
                onAsk = { config, prompt, code ->
                    aiLoading = true
                    aiError = null
                    aiAnswer = null
                    coroutineScope.launch {
                        runCatching { aiClient.ask(config, prompt, code) }
                            .onSuccess { aiAnswer = it }
                            .onFailure { aiError = it.localizedMessage ?: "AI request failed" }
                        aiLoading = false
                    }
                },
                onGenerateEdit = { config, task, prompt, code, language ->
                    aiLoading = true
                    aiError = null
                    coroutineScope.launch {
                        runCatching { aiClient.generateEdit(config, task, prompt, code, language, editorCursorOffset) }
                            .onSuccess { proposal ->
                                aiProposal = proposal
                                showAiDialog = false
                                showAiDiff = true
                            }
                            .onFailure { aiError = it.localizedMessage ?: "AI edit generation failed" }
                        aiLoading = false
                    }
                },
                answer = aiAnswer,
                error = aiError,
                loading = aiLoading,
                onDismiss = { showAiDialog = false }
            )
        }

        if (showAiDiff) {
            aiProposal?.let { proposal ->
                AiDiffPreviewDialog(
                    proposal = proposal,
                    onApply = {
                        viewModel.applyAiContent(proposal.resultingDocument)
                        showAiDiff = false
                        aiProposal = null
                        coroutineScope.launch { snackbarHostState.showSnackbar("AI changes applied. You can Undo if needed.") }
                    },
                    onReject = { showAiDiff = false; aiProposal = null }
                )
            }
        }
    }
}


private fun editorLanguageId(language: String, fileName: String): String? = when (language.lowercase()) {
    "c" -> "c"
    "c++" -> "cpp"
    "python" -> "python"
    "java" -> "java"
    "kotlin" -> "kotlin"
    "javascript" -> if (fileName.endsWith(".jsx", true)) "javascriptreact" else "javascript"
    "typescript" -> if (fileName.endsWith(".tsx", true)) "typescriptreact" else "typescript"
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

