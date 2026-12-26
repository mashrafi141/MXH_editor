package com.codeeditor.app.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.codeeditor.app.lsp.LspCompletionItem
import com.codeeditor.app.lsp.LspDiagnostic
import com.codeeditor.app.lsp.LspLocation
import com.codeeditor.app.lsp.LspSymbol

@Composable
fun LspToolsPanel(
    status: String,
    completions: List<LspCompletionItem>,
    diagnostics: List<LspDiagnostic>,
    onCompletionSelected: (LspCompletionItem) -> Unit,
    onDiagnosticSelected: (LspDiagnostic) -> Unit,
    onDismissCompletions: () -> Unit,
    connected: Boolean = false,
    onHover: (() -> Unit)? = null,
    onFormat: (() -> Unit)? = null,
    onReferences: (() -> Unit)? = null,
    onSymbols: (() -> Unit)? = null,
    hoverText: String? = null,
    onDismissHover: (() -> Unit)? = null,
    symbols: List<LspSymbol> = emptyList(),
    onSymbolSelected: ((LspSymbol) -> Unit)? = null,
    onDismissSymbols: (() -> Unit)? = null,
    references: List<LspLocation> = emptyList(),
    onReferenceSelected: ((LspLocation) -> Unit)? = null,
    onDismissReferences: (() -> Unit)? = null
) {
    if (status.isBlank() && completions.isEmpty() && diagnostics.isEmpty() &&
        hoverText.isNullOrBlank() && symbols.isEmpty() && references.isEmpty()
    ) return
    Surface(color = MaterialTheme.colorScheme.surfaceVariant, tonalElevation = 2.dp) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (status.isNotBlank()) {
                Text(status, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (connected && (onHover != null || onFormat != null || onReferences != null || onSymbols != null)) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    onHover?.let {
                        OutlinedButton(onClick = it, modifier = Modifier.testTag("lsp_hover_button")) {
                            Text("Hover", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    onFormat?.let {
                        OutlinedButton(onClick = it, modifier = Modifier.testTag("lsp_format_button")) {
                            Text("Format", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    onReferences?.let {
                        OutlinedButton(onClick = it, modifier = Modifier.testTag("lsp_references_button")) {
                            Text("Refs", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    onSymbols?.let {
                        OutlinedButton(onClick = it, modifier = Modifier.testTag("lsp_symbols_button")) {
                            Text("Symbols", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
            if (!hoverText.isNullOrBlank()) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Hover", style = MaterialTheme.typography.labelMedium)
                    onDismissHover?.let {
                        TextButton(onClick = it, modifier = Modifier.testTag("lsp_dismiss_hover_button")) { Text("×") }
                    }
                }
                Text(
                    hoverText,
                    modifier = Modifier.fillMaxWidth().heightIn(max = 96.dp).verticalScroll(rememberScrollState()),
                    style = MaterialTheme.typography.bodySmall
                )
            }
            if (completions.isNotEmpty()) {
                Text("Suggestions", style = MaterialTheme.typography.labelMedium)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    completions.take(12).forEach { item ->
                        OutlinedButton(onClick = { onCompletionSelected(item) }) {
                            Column {
                                Text(item.label, style = MaterialTheme.typography.labelMedium)
                                item.detail?.takeIf { it.isNotBlank() }?.let {
                                    Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                    OutlinedButton(onClick = onDismissCompletions, modifier = Modifier.testTag("lsp_dismiss_completions_button")) { Text("×") }
                }
            }
            if (symbols.isNotEmpty()) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Symbols (${symbols.size})", style = MaterialTheme.typography.labelMedium)
                    onDismissSymbols?.let {
                        TextButton(onClick = it, modifier = Modifier.testTag("lsp_dismiss_symbols_button")) { Text("×") }
                    }
                }
                Column(Modifier.heightIn(max = 104.dp).verticalScroll(rememberScrollState())) {
                    symbols.take(40).forEach { symbol ->
                        Text(
                            text = "${symbol.name}  :${symbol.startLine + 1}:${symbol.startCharacter + 1}" +
                                (symbol.detail?.let { "  $it" } ?: ""),
                            modifier = Modifier.fillMaxWidth()
                                .clickable { onSymbolSelected?.invoke(symbol) }
                                .padding(vertical = 4.dp),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
            if (references.isNotEmpty()) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("References (${references.size})", style = MaterialTheme.typography.labelMedium)
                    onDismissReferences?.let {
                        TextButton(onClick = it, modifier = Modifier.testTag("lsp_dismiss_references_button")) { Text("×") }
                    }
                }
                Column(Modifier.heightIn(max = 104.dp).verticalScroll(rememberScrollState())) {
                    references.take(40).forEach { ref ->
                        val fileName = ref.uri.substringAfterLast('/')
                        Text(
                            text = "$fileName  ${ref.startLine + 1}:${ref.startCharacter + 1}",
                            modifier = Modifier.fillMaxWidth()
                                .clickable { onReferenceSelected?.invoke(ref) }
                                .padding(vertical = 4.dp),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
            if (diagnostics.isNotEmpty()) {
                Text("Problems (${diagnostics.size})", style = MaterialTheme.typography.labelMedium)
                Column(Modifier.heightIn(max = 112.dp).verticalScroll(rememberScrollState())) {
                    diagnostics.take(30).forEach { diagnostic ->
                        Text(
                            text = "${severityLabel(diagnostic.severity)}  ${diagnostic.line + 1}:${diagnostic.character + 1}  ${diagnostic.message}",
                            modifier = Modifier.fillMaxWidth().clickable { onDiagnosticSelected(diagnostic) }.padding(vertical = 4.dp),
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
