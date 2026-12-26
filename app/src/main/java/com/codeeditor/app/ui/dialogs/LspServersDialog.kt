package com.codeeditor.app.ui.dialogs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.codeeditor.app.lsp.LocalLanguageServer
import com.codeeditor.app.lsp.LocalLanguageServerManager

@Composable
fun LspServersDialog(
    statuses: List<LocalLanguageServerManager.ServerStatus>,
    deviceAbis: List<String>,
    onStopServer: (String) -> Unit,
    onRestartServer: (String) -> Unit,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit
) {
    val bundledCount = statuses.count { it.isBundled }
    val runningCount = statuses.count { it.state == LocalLanguageServer.State.RUNNING }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Offline Language Servers") },
        text = {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "Bundled: $bundledCount / ${statuses.size}  •  Running: $runningCount  •  Device ABIs: ${deviceAbis.joinToString().ifBlank { "unknown" }}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    "Android 10+ blocks executing binaries extracted into writable app storage. MXH runs only Android PIE executables packaged in app/src/main/jniLibs/<abi>/<entry-point>. No cloud server is used.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (bundledCount == 0) {
                    Text(
                        "No language server binaries are bundled for this device ABI. Desktop Linux binaries will not work on Android.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                statuses.forEachIndexed { index, status ->
                    val server = status.spec
                    val badge = when {
                        status.state == LocalLanguageServer.State.RUNNING -> "Running"
                        status.state == LocalLanguageServer.State.STARTING -> "Starting…"
                        status.state == LocalLanguageServer.State.FAILED -> "Failed"
                        status.isBundled -> "Installed (Stopped)"
                        else -> "Not Bundled"
                    }
                    val badgeColor = when {
                        status.state == LocalLanguageServer.State.RUNNING -> MaterialTheme.colorScheme.primary
                        status.state == LocalLanguageServer.State.STARTING -> MaterialTheme.colorScheme.tertiary
                        status.state == LocalLanguageServer.State.FAILED -> MaterialTheme.colorScheme.error
                        status.isBundled -> MaterialTheme.colorScheme.secondary
                        else -> MaterialTheme.colorScheme.error
                    }
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                buildString {
                                    append(server.displayName)
                                    server.bundledVersion?.takeIf { status.isBundled }?.let { append(" ($it)") }
                                },
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.weight(1f)
                            )
                            Text(badge, style = MaterialTheme.typography.labelMedium, color = badgeColor)
                        }
                        Text("Languages: ${server.languageIds.joinToString()}", style = MaterialTheme.typography.bodySmall)
                        val sizeText = status.packageSizeBytes?.let { bytes ->
                            "  •  %.1f MB".format(bytes / (1024.0 * 1024.0))
                        }.orEmpty()
                        Text(
                            "APK entry point: ${server.executableRelativePath}$sizeText",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(server.runtimeRequirements, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (status.state == LocalLanguageServer.State.FAILED && !status.lastError.isNullOrBlank()) {
                            Text(
                                "Error: ${status.lastError}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        if (status.stderrTail.isNotBlank() && status.state == LocalLanguageServer.State.FAILED) {
                            Text(
                                status.stderrTail.takeLast(320),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (status.isBundled ||
                            status.state == LocalLanguageServer.State.RUNNING ||
                            status.state == LocalLanguageServer.State.STARTING ||
                            status.state == LocalLanguageServer.State.FAILED
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (status.isBundled) {
                                    OutlinedButton(
                                        onClick = { onRestartServer(server.id) },
                                        modifier = Modifier.testTag("lsp_restart_${server.id}")
                                    ) {
                                        Text(if (status.state == LocalLanguageServer.State.RUNNING) "Restart" else "Start")
                                    }
                                }
                                if (status.state == LocalLanguageServer.State.RUNNING ||
                                    status.state == LocalLanguageServer.State.STARTING ||
                                    status.state == LocalLanguageServer.State.FAILED
                                ) {
                                    OutlinedButton(
                                        onClick = { onStopServer(server.id) },
                                        modifier = Modifier.testTag("lsp_stop_${server.id}")
                                    ) {
                                        Text("Stop")
                                    }
                                }
                            }
                        }
                    }
                    if (index < statuses.lastIndex) HorizontalDivider()
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onRefresh, modifier = Modifier.testTag("lsp_refresh_button")) {
                Text("Refresh")
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("lsp_close_button")) {
                Text("Close")
            }
        }
    )
}
