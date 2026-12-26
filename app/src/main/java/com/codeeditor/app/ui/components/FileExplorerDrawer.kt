package com.codeeditor.app.ui.components

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.NoteAdd
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Divider
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codeeditor.app.model.FileNode
import com.codeeditor.app.ui.theme.AccentSky
import com.codeeditor.app.ui.theme.EditorBorder
import com.codeeditor.app.ui.theme.EditorSurface
import com.codeeditor.app.ui.theme.EditorSurfaceVariant
import com.codeeditor.app.ui.theme.ErrorRed
import com.codeeditor.app.ui.theme.TextMuted
import com.codeeditor.app.ui.theme.TextPrimary
import com.codeeditor.app.ui.theme.TextSecondary

@Composable
fun FileExplorerDrawer(
    workspaceName: String?,
    workspaceUri: Uri?,
    fileTree: List<FileNode>,
    expandedDirs: Set<Uri>,
    isLoading: Boolean,
    onOpenWorkspace: () -> Unit,
    onOpenFilePicker: () -> Unit,
    onRefreshWorkspace: () -> Unit,
    onOpenFile: (Uri, String) -> Unit,
    onToggleDir: (Uri) -> Unit,
    onCreateFile: (parentUri: Uri) -> Unit,
    onCreateFolder: (parentUri: Uri) -> Unit,
    onRenameItem: (Uri, String) -> Unit,
    onDeleteItem: (Uri, String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxHeight()
            .width(300.dp)
            .background(EditorSurface)
            .drawBehind {
                drawLine(
                    color = EditorBorder,
                    start = Offset(size.width, 0f),
                    end = Offset(size.width, size.height),
                    strokeWidth = 1.dp.toPx()
                )
            }
    ) {
        // Explorer Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .background(EditorSurfaceVariant)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "EXPLORER",
                style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.sp),
                color = TextSecondary,
                fontWeight = FontWeight.Bold
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onOpenFilePicker,
                    modifier = Modifier.size(32.dp).testTag("explorer_open_file")
                ) {
                    Icon(
                        Icons.Default.Description,
                        contentDescription = "Open file",
                        modifier = Modifier.size(18.dp),
                        tint = AccentSky
                    )
                }
                if (workspaceUri != null) {
                    IconButton(
                        onClick = { onCreateFile(workspaceUri) },
                        modifier = Modifier
                            .size(32.dp)
                            .testTag("explorer_new_file_root")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.NoteAdd,
                            contentDescription = "New file in root",
                            modifier = Modifier.size(18.dp),
                            tint = TextSecondary
                        )
                    }

                    IconButton(
                        onClick = { onCreateFolder(workspaceUri) },
                        modifier = Modifier
                            .size(32.dp)
                            .testTag("explorer_new_folder_root")
                    ) {
                        Icon(
                            Icons.Default.CreateNewFolder,
                            contentDescription = "New folder in root",
                            modifier = Modifier.size(18.dp),
                            tint = TextSecondary
                        )
                    }

                    IconButton(
                        onClick = onRefreshWorkspace,
                        modifier = Modifier
                            .size(32.dp)
                            .testTag("explorer_refresh")
                    ) {
                        Icon(
                            Icons.Default.Refresh,
                            contentDescription = "Refresh workspace",
                            modifier = Modifier.size(18.dp),
                            tint = TextSecondary
                        )
                    }
                }
            }
        }

        // Workspace Info Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(EditorSurface)
                .clickable { onOpenWorkspace() }
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                if (workspaceUri != null) Icons.Default.FolderOpen else Icons.Default.Folder,
                contentDescription = null,
                tint = AccentSky,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = workspaceName ?: "Select Workspace",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }

        HorizontalDivider(color = EditorBorder, thickness = 1.dp)

        // Explorer Content / Tree View
        Box(modifier = Modifier.fillMaxSize()) {
            if (isLoading) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(28.dp),
                        strokeWidth = 2.dp,
                        color = AccentSky
                    )
                }
            } else if (workspaceUri == null) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "No workspace opened",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    FilledTonalButton(
                        onClick = onOpenWorkspace,
                        modifier = Modifier.testTag("select_workspace_button")
                    ) {
                        Text("Select Workspace")
                    }
                }
            } else if (fileTree.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Workspace is empty",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextMuted
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("file_tree_list")
                ) {
                    items(flattenTree(fileTree, expandedDirs, depth = 0), key = { it.node.uri }) { item ->
                        FileTreeRow(
                            item = item,
                            isExpanded = expandedDirs.contains(item.node.uri),
                            onToggle = { onToggleDir(item.node.uri) },
                            onOpenFile = { onOpenFile(item.node.uri, item.node.name) },
                            onCreateFile = { onCreateFile(item.node.uri) },
                            onCreateFolder = { onCreateFolder(item.node.uri) },
                            onRename = { onRenameItem(item.node.uri, item.node.name) },
                            onDelete = { onDeleteItem(item.node.uri, item.node.name) }
                        )
                    }
                }
            }
        }
    }
}

data class FlatNode(val node: FileNode, val depth: Int)

private fun flattenTree(nodes: List<FileNode>, expandedDirs: Set<Uri>, depth: Int): List<FlatNode> {
    val result = mutableListOf<FlatNode>()
    for (node in nodes) {
        result.add(FlatNode(node, depth))
        if (node.isDirectory && expandedDirs.contains(node.uri)) {
            result.addAll(flattenTree(node.children, expandedDirs, depth + 1))
        }
    }
    return result
}

@Composable
fun FileTreeRow(
    item: FlatNode,
    isExpanded: Boolean,
    onToggle: () -> Unit,
    onOpenFile: () -> Unit,
    onCreateFile: () -> Unit,
    onCreateFolder: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    val node = item.node
    var showMenu by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(36.dp)
            .clickable {
                if (node.isDirectory) onToggle() else onOpenFile()
            }
            .padding(start = (item.depth * 14 + 8).dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (node.isDirectory) {
            Icon(
                if (isExpanded) Icons.Default.ExpandMore else Icons.Default.ChevronRight,
                contentDescription = if (isExpanded) "Collapse" else "Expand",
                tint = TextSecondary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                if (isExpanded) Icons.Default.FolderOpen else Icons.Default.Folder,
                contentDescription = null,
                tint = AccentSky,
                modifier = Modifier.size(16.dp)
            )
        } else {
            Spacer(modifier = Modifier.width(20.dp))
            Icon(
                Icons.Default.Description,
                contentDescription = null,
                tint = TextSecondary,
                modifier = Modifier.size(16.dp)
            )
        }

        Spacer(modifier = Modifier.width(6.dp))

        Text(
            text = node.name,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
            color = TextPrimary,
            modifier = Modifier.weight(1f)
        )

        Box {
            IconButton(
                onClick = { showMenu = true },
                modifier = Modifier
                    .size(28.dp)
                    .testTag("file_options_${node.name}")
            ) {
                Icon(
                    Icons.Default.Edit,
                    contentDescription = "Options",
                    modifier = Modifier.size(14.dp),
                    tint = TextMuted
                )
            }

            DropdownMenu(
                expanded = showMenu,
                onDismissRequest = { showMenu = false }
            ) {
                if (node.isDirectory) {
                    DropdownMenuItem(
                        text = { Text("New File") },
                        leadingIcon = { Icon(Icons.AutoMirrored.Filled.NoteAdd, contentDescription = null) },
                        onClick = {
                            showMenu = false
                            onCreateFile()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("New Folder") },
                        leadingIcon = { Icon(Icons.Default.CreateNewFolder, contentDescription = null) },
                        onClick = {
                            showMenu = false
                            onCreateFolder()
                        }
                    )
                }
                DropdownMenuItem(
                    text = { Text("Rename") },
                    leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                    onClick = {
                        showMenu = false
                        onRename()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Delete", color = ErrorRed) },
                    leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = ErrorRed) },
                    onClick = {
                        showMenu = false
                        onDelete()
                    }
                )
            }
        }
    }
}
