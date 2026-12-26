package com.codeeditor.app.ui.dialogs

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

@Composable
fun CreateFileDialog(
    isFolder: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (isFolder) "New Folder" else "New File")
        },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        if (error != null) error = null
                    },
                    label = {
                        Text(if (isFolder) "Folder name or path" else "File name or path")
                    },
                    placeholder = {
                        Text(if (isFolder) "e.g. components or utils/helpers" else "e.g. index.html or src/App.js")
                    },
                    isError = error != null,
                    supportingText = error?.let { { Text(it) } } ?: {
                        Text("Supports nested paths with / (like in VS Code) & comma-separated multiple items")
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_name_input")
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val trimmed = name.trim()
                    val invalidChars = listOf('\\', ':', '*', '?', '"', '<', '>', '|')
                    if (trimmed.isBlank()) {
                        error = "Name cannot be empty"
                    } else if (invalidChars.any { trimmed.contains(it) }) {
                        error = "Name contains invalid characters"
                    } else {
                        onConfirm(trimmed)
                    }
                },
                modifier = Modifier.testTag("create_confirm_button")
            ) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun RenameDialog(
    currentName: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var newName by remember { mutableStateOf(currentName) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rename") },
        text = {
            Column {
                OutlinedTextField(
                    value = newName,
                    onValueChange = {
                        newName = it
                        if (error != null) error = null
                    },
                    label = { Text("New name") },
                    isError = error != null,
                    supportingText = error?.let { { Text(it) } },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rename_input")
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (newName.isBlank()) {
                        error = "Name cannot be empty"
                    } else if (newName.contains("/") || newName.contains("\\")) {
                        error = "Name cannot contain slashes"
                    } else {
                        onConfirm(newName.trim())
                    }
                },
                modifier = Modifier.testTag("rename_confirm_button")
            ) {
                Text("Rename")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun DeleteConfirmDialog(
    itemName: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Delete") },
        text = {
            Text("Are you sure you want to delete \"$itemName\"? This cannot be undone.")
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                modifier = Modifier.testTag("delete_confirm_button")
            ) {
                Text("Delete")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun UnsavedChangesDialog(
    fileName: String,
    onSaveAndClose: () -> Unit,
    onDiscard: () -> Unit,
    onCancel: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text("Unsaved changes") },
        text = {
            Text("Save changes to \"$fileName\" before closing this tab?")
        },
        confirmButton = {
            TextButton(
                onClick = onSaveAndClose,
                modifier = Modifier.testTag("save_and_close_button")
            ) {
                Text("Save & close")
            }
        },
        dismissButton = {
            Column {
                TextButton(
                    onClick = onDiscard,
                    modifier = Modifier.testTag("discard_button")
                ) {
                    Text("Discard")
                }
                TextButton(
                    onClick = onCancel,
                    modifier = Modifier.testTag("cancel_button")
                ) {
                    Text("Cancel")
                }
            }
        }
    )
}
