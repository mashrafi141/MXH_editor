package com.codeeditor.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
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
import com.codeeditor.app.model.DocumentModel
import com.codeeditor.app.ui.theme.AccentSky
import com.codeeditor.app.ui.theme.DirtyIndicator
import com.codeeditor.app.ui.theme.EditorActiveTab
import com.codeeditor.app.ui.theme.EditorBorder
import com.codeeditor.app.ui.theme.EditorInactiveTab

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorTopAppBar(
    title: String,
    isDirty: Boolean,
    onToggleExplorer: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onSave: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAiAssistant: () -> Unit,
    onOpenLspManager: () -> Unit,
    canSave: Boolean
) {
    TopAppBar(
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                if (isDirty) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(DirtyIndicator, shape = CircleShape)
                            .testTag("dirty_indicator_dot")
                    )
                }
            }
        },
        navigationIcon = {
            IconButton(
                onClick = onToggleExplorer,
                modifier = Modifier.testTag("explorer_menu_button")
            ) {
                Icon(Icons.Default.Menu, contentDescription = "Toggle Explorer")
            }
        },
        actions = {
            IconButton(
                onClick = onUndo,
                modifier = Modifier.testTag("undo_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo")
            }
            IconButton(
                onClick = onRedo,
                modifier = Modifier.testTag("redo_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo")
            }
            IconButton(
                onClick = onSave,
                enabled = canSave,
                modifier = Modifier.testTag("save_button")
            ) {
                Icon(
                    Icons.Default.Save,
                    contentDescription = "Save file",
                    tint = if (canSave) AccentSky else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                )
            }
            IconButton(
                onClick = onOpenAiAssistant,
                modifier = Modifier.testTag("ai_assistant_button")
            ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = "AI Code Assistant")
            }
            TextButton(onClick = onOpenLspManager, modifier = Modifier.testTag("lsp_manager_button")) { Text("LSP") }
            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier.testTag("settings_button")
            ) {
                Icon(Icons.Default.Settings, contentDescription = "Settings")
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    )
}

@Composable
fun TabStrip(
    tabs: List<DocumentModel>,
    activeTabIndex: Int,
    onSelectTab: (Int) -> Unit,
    onCloseTab: (Int) -> Unit
) {
    if (tabs.isEmpty()) return

    val scrollState = rememberScrollState()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(EditorInactiveTab)
            .drawBehind {
                drawLine(
                    color = EditorBorder,
                    start = Offset(0f, size.height),
                    end = Offset(size.width, size.height),
                    strokeWidth = 1.dp.toPx()
                )
            }
            .horizontalScroll(scrollState)
            .testTag("tab_strip"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        tabs.forEachIndexed { index, doc ->
            val isActive = index == activeTabIndex
            Row(
                modifier = Modifier
                    .height(40.dp)
                    .background(if (isActive) EditorActiveTab else EditorInactiveTab)
                    .drawBehind {
                        if (isActive) {
                            drawLine(
                                color = AccentSky,
                                start = Offset(0f, size.height - 2.dp.toPx()),
                                end = Offset(size.width, size.height - 2.dp.toPx()),
                                strokeWidth = 2.dp.toPx()
                            )
                        }
                        drawLine(
                            color = EditorBorder,
                            start = Offset(size.width, 0f),
                            end = Offset(size.width, size.height),
                            strokeWidth = 1.dp.toPx()
                        )
                    }
                    .clickable { onSelectTab(index) }
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Default.Description,
                    contentDescription = null,
                    tint = if (isActive) AccentSky else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = doc.name,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                    color = if (isActive) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = if (isActive) FontWeight.Medium else FontWeight.Normal
                )
                if (doc.isDirty) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .background(DirtyIndicator, shape = CircleShape)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                IconButton(
                    onClick = { onCloseTab(index) },
                    modifier = Modifier
                        .size(20.dp)
                        .testTag("close_tab_${doc.name}")
                ) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = "Close tab",
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
