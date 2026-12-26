package com.codeeditor.app.ui.dialogs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.codeeditor.app.model.EditorSettings
import com.codeeditor.app.model.FindReplaceState

@Composable
fun FindReplaceDialog(
    state: FindReplaceState,
    onFind: (String) -> Unit,
    onReplaceAll: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var findText by remember(state.findText) { mutableStateOf(state.findText) }
    var replaceText by remember(state.replaceText) { mutableStateOf(state.replaceText) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Find & Replace") },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = findText,
                    onValueChange = { findText = it },
                    label = { Text("Find") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("find_input")
                )

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = replaceText,
                    onValueChange = { replaceText = it },
                    label = { Text("Replace with") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("replace_input")
                )

                if (!state.message.isNullOrEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = state.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.testTag("find_replace_status")
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = { onFind(findText) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("find_button")
                    ) {
                        Text("Find")
                    }

                    Button(
                        onClick = { onReplaceAll(findText, replaceText) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("replace_all_button")
                    ) {
                        Text("Replace All")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("close_find_replace_button")
            ) {
                Text("Close")
            }
        }
    )
}

@Composable
fun SettingsDialog(
    currentSettings: EditorSettings,
    hasActiveFile: Boolean,
    onPreviewCurrentFile: () -> Unit,
    onApply: (fontSize: Float, wordWrap: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var fontSize by remember { mutableFloatStateOf(currentSettings.fontSize) }
    var wordWrap by remember { mutableStateOf(currentSettings.wordWrap) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Editor Settings") },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Font Size Section
                Text(
                    text = "Font Size: ${fontSize.toInt()} sp",
                    style = MaterialTheme.typography.titleSmall
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { if (fontSize > 10f) fontSize -= 1f },
                        modifier = Modifier.testTag("font_decrease_dialog")
                    ) {
                        Icon(Icons.Default.Remove, contentDescription = "Decrease font size")
                    }
                    Slider(
                        value = fontSize,
                        onValueChange = { fontSize = it },
                        valueRange = 10f..28f,
                        steps = 17,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("font_slider")
                    )
                    IconButton(
                        onClick = { if (fontSize < 28f) fontSize += 1f },
                        modifier = Modifier.testTag("font_increase_dialog")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Increase font size")
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Word Wrap Section
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Word Wrap",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = if (wordWrap) "ON (Wrap text)" else "OFF (Horizontal scroll)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = wordWrap,
                        onCheckedChange = { wordWrap = it },
                        modifier = Modifier.testTag("word_wrap_switch")
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Preview Current File Action Button
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onPreviewCurrentFile()
                    },
                    enabled = hasActiveFile,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("preview_current_file_button")
                ) {
                    Text("Preview current file")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onApply(fontSize, wordWrap) },
                modifier = Modifier.testTag("settings_apply_button")
            ) {
                Text("Apply")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("settings_cancel_button")
            ) {
                Text("Cancel")
            }
        }
    )
}
