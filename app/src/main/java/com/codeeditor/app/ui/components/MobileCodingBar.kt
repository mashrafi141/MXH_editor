package com.codeeditor.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.FormatIndentDecrease
import androidx.compose.material.icons.filled.FormatIndentIncrease
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codeeditor.app.ui.theme.AccentSky
import com.codeeditor.app.ui.theme.EditorBorder
import com.codeeditor.app.ui.theme.EditorSurfaceVariant
import com.codeeditor.app.ui.theme.TextPrimary
import com.codeeditor.app.ui.theme.TextSecondary

@Composable
fun MobileCodingBar(
    onInsertText: (String) -> Unit,
    onTab: () -> Unit,
    onUnindent: () -> Unit,
    onSelectAll: () -> Unit,
    onCopy: () -> Unit,
    onPaste: () -> Unit,
    onCut: () -> Unit,
    onToggleComment: () -> Unit,
    onDuplicateLine: () -> Unit,
    onMoveCursorLeft: () -> Unit,
    onMoveCursorRight: () -> Unit,
    onMoveCursorUp: () -> Unit,
    onMoveCursorDown: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    modifier: Modifier = Modifier
) {
    val symbols = listOf(
        "{", "}", "(", ")", "[", "]", "<", ">",
        "/*", ";", ":", "\"", "'", "`", "=", "+", "-",
        "*", "/", "\\", "_", "$", "!", "?", "&",
        "|", ".", ",", "#", "%", "@", "~"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(EditorSurfaceVariant)
            .drawBehind {
                drawLine(
                    color = EditorBorder,
                    start = Offset(0f, 0f),
                    end = Offset(size.width, 0f),
                    strokeWidth = 1.dp.toPx()
                )
            }
            .testTag("mobile_coding_bar")
    ) {
        // Row 1: Action bar (Tab, Indent, Undo, Redo, Copy, Paste, Cut, Select All, Comment, Cursor navigation)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 6.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            AccessoryTextButton(label = "TAB", tag = "action_tab", onClick = onTab)
            AccessoryIconButton(icon = Icons.Default.FormatIndentIncrease, desc = "Indent", tag = "action_indent", onClick = onTab)
            AccessoryIconButton(icon = Icons.Default.FormatIndentDecrease, desc = "Unindent", tag = "action_unindent", onClick = onUnindent)
            AccessoryIconButton(icon = Icons.AutoMirrored.Filled.Undo, desc = "Undo", tag = "action_undo", onClick = onUndo)
            AccessoryIconButton(icon = Icons.AutoMirrored.Filled.Redo, desc = "Redo", tag = "action_redo", onClick = onRedo)

            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(24.dp)
                    .background(EditorBorder)
            )

            AccessoryIconButton(icon = Icons.Default.SelectAll, desc = "Select All", tag = "action_select_all", onClick = onSelectAll)
            AccessoryIconButton(icon = Icons.Default.ContentCopy, desc = "Copy", tag = "action_copy", onClick = onCopy)
            AccessoryIconButton(icon = Icons.Default.ContentPaste, desc = "Paste", tag = "action_paste", onClick = onPaste)
            AccessoryIconButton(icon = Icons.Default.ContentCut, desc = "Cut", tag = "action_cut", onClick = onCut)
            AccessoryTextButton(label = "//", tag = "action_comment", onClick = onToggleComment)
            AccessoryTextButton(label = "DUP", tag = "action_dup_line", onClick = onDuplicateLine)

            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(24.dp)
                    .background(EditorBorder)
            )

            AccessoryIconButton(icon = Icons.AutoMirrored.Filled.ArrowBack, desc = "Move Left", tag = "cursor_left", onClick = onMoveCursorLeft)
            AccessoryIconButton(icon = Icons.AutoMirrored.Filled.ArrowForward, desc = "Move Right", tag = "cursor_right", onClick = onMoveCursorRight)
            AccessoryIconButton(icon = Icons.Default.ArrowUpward, desc = "Move Up", tag = "cursor_up", onClick = onMoveCursorUp)
            AccessoryIconButton(icon = Icons.Default.ArrowDownward, desc = "Move Down", tag = "cursor_down", onClick = onMoveCursorDown)
        }

        // Row 2: Fast symbol keyboard row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
                .background(Color(0xFF1E1E1E))
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            symbols.forEach { sym ->
                Box(
                    modifier = Modifier
                        .size(width = 32.dp, height = 32.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0xFF2A2D2E))
                        .clickable { onInsertText(sym) }
                        .testTag("symbol_$sym"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = sym,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = AccentSky
                    )
                }
            }
        }
    }
}

@Composable
private fun AccessoryIconButton(
    icon: ImageVector,
    desc: String,
    tag: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(width = 34.dp, height = 34.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(Color(0xFF2E3136))
            .clickable { onClick() }
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = desc,
            tint = TextPrimary,
            modifier = Modifier.size(17.dp)
        )
    }
}

@Composable
private fun AccessoryTextButton(
    label: String,
    tag: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .height(34.dp)
            .padding(horizontal = 2.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(Color(0xFF2E3136))
            .clickable { onClick() }
            .padding(horizontal = 8.dp)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            color = TextPrimary
        )
    }
}
