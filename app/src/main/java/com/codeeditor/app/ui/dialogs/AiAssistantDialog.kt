package com.codeeditor.app.ui.dialogs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.codeeditor.app.ai.AiConfig
import com.codeeditor.app.ai.AiEditTask

@Composable
fun AiAssistantDialog(
    initialConfig: AiConfig,
    currentCode: String,
    language: String,
    onSaveConfig: (AiConfig) -> Unit,
    onClearConfig: () -> Unit,
    onAsk: (AiConfig, String, String) -> Unit,
    onGenerateEdit: (AiConfig, AiEditTask, String, String, String) -> Unit,
    answer: String?,
    error: String?,
    loading: Boolean,
    onDismiss: () -> Unit
) {
    var endpoint by remember(initialConfig) { mutableStateOf(initialConfig.endpoint) }
    var model by remember(initialConfig) { mutableStateOf(initialConfig.model) }
    var apiKey by remember(initialConfig) { mutableStateOf(initialConfig.apiKey) }
    var prompt by remember { mutableStateOf("") }
    var saved by remember(initialConfig) { mutableStateOf(initialConfig.isConfigured) }
    var configError by remember(initialConfig) { mutableStateOf<String?>(null) }
    val config = AiConfig(endpoint, model, apiKey)
    val canEdit = saved && config.isConfigured && currentCode.isNotBlank() && !loading

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("MXH AI Code Assistant") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("API Configuration", style = MaterialTheme.typography.titleSmall)
                Text(
                    "Use an OpenAI-compatible Chat Completions endpoint. The key is encrypted on this device and sent directly to your selected provider. Do not use an HTTP endpoint.",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(endpoint, { endpoint = it; saved = false }, label = { Text("HTTPS API endpoint URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(model, { model = it; saved = false; configError = null }, label = { Text("Model ID") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(apiKey, { apiKey = it; saved = false; configError = null }, label = { Text("Your API key") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        runCatching { onSaveConfig(config); saved = config.isConfigured; configError = null }
                            .onFailure { configError = it.localizedMessage ?: "Could not save API configuration" }
                    }, enabled = endpoint.startsWith("https://", true) && model.isNotBlank() && apiKey.isNotBlank()) { Text("Save & Enable") }
                    TextButton(onClick = { onClearConfig(); apiKey = ""; model = ""; saved = false }) { Text("Remove key") }
                }
                OutlinedButton(onClick = { onAsk(config, "Reply with exactly: MXH AI connection successful.", "") }, enabled = saved && config.isConfigured && !loading) {
                    Text("Test API connection")
                }
                if (!configError.isNullOrBlank()) Text(configError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                Text(
                    if (saved && config.isConfigured) "AI enabled — requests go directly from this device to your provider."
                    else "AI disabled — add your API key, model and endpoint, then save.",
                    color = if (saved && config.isConfigured) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(Modifier.height(4.dp))
                Text("AI tools", style = MaterialTheme.typography.titleSmall)
                OutlinedTextField(prompt, { prompt = it }, label = { Text("Instruction or question (optional for edit tools)") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                Text("File: $language · ${currentCode.length} characters", style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = { onGenerateEdit(config, AiEditTask.INLINE_COMPLETION, prompt, currentCode, language) }, enabled = canEdit) { Text("Inline completion") }
                    OutlinedButton(onClick = { onGenerateEdit(config, AiEditTask.DEBUG_FIX, prompt, currentCode, language) }, enabled = canEdit) { Text("Debug & fix") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = { onGenerateEdit(config, AiEditTask.REFACTOR, prompt, currentCode, language) }, enabled = canEdit) { Text("Refactor") }
                    OutlinedButton(onClick = { onGenerateEdit(config, AiEditTask.GENERATE_PATCH, prompt, currentCode, language) }, enabled = canEdit) { Text("Generate change") }
                }
                OutlinedButton(
                    onClick = {
                        val focus = if (prompt.isNotBlank()) "\n\nFocus on: ${prompt.trim()}" else ""
                        onAsk(config, "Explain what this $language code does clearly, highlighting key logic, edge cases, and potential bugs.$focus", currentCode)
                    },
                    enabled = canEdit
                ) { Text("Explain code") }
                Text("All code edits open a diff preview first. Nothing changes until you press Apply.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (loading) CircularProgressIndicator()
                if (!error.isNullOrBlank()) Text(error, color = MaterialTheme.colorScheme.error)
                if (!answer.isNullOrBlank()) {
                    Text("AI response", style = MaterialTheme.typography.titleSmall)
                    Text(answer, style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            Button(onClick = { onAsk(config, prompt, currentCode) }, enabled = saved && config.isConfigured && prompt.isNotBlank() && !loading) { Text(if (loading) "Thinking…" else "Ask AI") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}
