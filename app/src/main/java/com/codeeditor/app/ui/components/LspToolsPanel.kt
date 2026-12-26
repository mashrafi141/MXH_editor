package com.codeeditor.app.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.codeeditor.app.lsp.LspCompletionItem
import com.codeeditor.app.lsp.LspDiagnostic

@Composable
fun LspToolsPanel(
    status: String,
    completions: List<LspCompletionItem>,
    diagnostics: List<LspDiagnostic>,
    onCompletionSelected: (String) -> Unit,
    onDiagnosticSelected: (LspDiagnostic) -> Unit,
    onDismissCompletions: () -> Unit
) {
    if (status.isBlank() && completions.isEmpty() && diagnostics.isEmpty()) return
    Surface(color = MaterialTheme.colorScheme.surfaceVariant, tonalElevation = 2.dp) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (status.isNotBlank()) {
                Text(status, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (completions.isNotEmpty()) {
                Text("Suggestions", style = MaterialTheme.typography.labelMedium)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    completions.take(12).forEach { item ->
                        OutlinedButton(onClick = { onCompletionSelected(item.insertText ?: item.label) }) {
                            Column {
                                Text(item.label, style = MaterialTheme.typography.labelMedium)
                                item.detail?.takeIf { it.isNotBlank() }?.let {
                                    Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                    OutlinedButton(onClick = onDismissCompletions) { Text("×") }
                }
            }
            if (diagnostics.isNotEmpty()) {
                Text("Problems (${diagnostics.size})", style = MaterialTheme.typography.labelMedium)
                Column(Modifier.heightIn(max = 112.dp).verticalScroll(rememberScrollState())) {
                    diagnostics.take(30).forEach { diagnostic ->
                        Text(
                            text = "${severityLabel(diagnostic.severity)}  ${diagnostic.line + 1}:${diagnostic.character + 1}  ${diagnostic.message}",
                            modifier = Modifier.fillMaxWidth().clickable { onDiagnosticSelected(diagnostic) }.padding(vertical = 2.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (diagnostic.severity == 1) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

private fun severityLabel(severity: Int?): String = when (severity) {
    1 -> "ERROR"
    2 -> "WARN"
    3 -> "INFO"
    4 -> "HINT"
    else -> "INFO"
}
