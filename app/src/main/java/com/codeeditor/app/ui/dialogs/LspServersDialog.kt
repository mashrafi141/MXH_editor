package com.codeeditor.app.ui.dialogs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.codeeditor.app.lsp.LocalLanguageServerManager

@Composable
fun LspServersDialog(
    servers: List<LocalLanguageServerManager.ServerSpec>,
    installedIds: Set<String>,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("APK-bundled Offline Language Servers") },
        text = {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    "Android 10+ blocks launching executable files extracted into writable app storage. MXH therefore runs only language-server binaries packaged inside the APK's native library directory. No cloud server is used.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
                Text(
                    "To bundle a server, build an Android-compatible PIE executable for each ABI and place it at app/src/main/jniLibs/<abi>/<entry-point>. Rebuild the APK after adding it. Desktop Linux binaries will not work.",
                    style = MaterialTheme.typography.bodySmall
                )
                servers.forEach { server ->
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(server.displayName, style = MaterialTheme.typography.titleSmall)
                        Text("Languages: ${server.languageIds.joinToString()}", style = MaterialTheme.typography.bodySmall)
                        Text("APK entry point: ${server.executableRelativePath}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        Text(server.runtimeRequirements, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            if (server.id in installedIds) "Bundled in this APK" else "Not bundled for this APK / ABI",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (server.id in installedIds) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}
