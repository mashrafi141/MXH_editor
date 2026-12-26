package com.codeeditor.app.ui.dialogs

import android.annotation.SuppressLint
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.codeeditor.app.model.DocumentModel
import com.codeeditor.app.util.LanguageDetector

@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun PreviewDialog(
    document: DocumentModel?,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = if (document != null) "Preview — ${document.name}" else "Preview",
                            maxLines = 1,
                            style = MaterialTheme.typography.titleMedium
                        )
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("close_preview_button")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Close preview")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                )
            }
        ) { paddingValues ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .background(MaterialTheme.colorScheme.background)
            ) {
                if (document == null) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("No active file to preview")
                    }
                } else if (!LanguageDetector.isPreviewable(document.language)) {
                    // Unsupported file type message
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    Icons.Default.Info,
                                    contentDescription = "Info",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(bottom = 12.dp)
                                )
                                Text(
                                    text = "Preview Unavailable",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Preview is only supported for HTML and JavaScript files.\n\nCurrent file: ${document.name}\nLanguage: ${document.language}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    // HTML / JS WebView preview
                    val htmlContent = if (document.language == LanguageDetector.LANG_HTML) {
                        document.content
                    } else {
                        // JavaScript sandbox harness
                        """
                        <!DOCTYPE html>
                        <html>
                        <head>
                            <meta name="viewport" content="width=device-width, initial-scale=1.0">
                            <style>
                                body {
                                    background: #181818;
                                    color: #d4d4d4;
                                    font-family: monospace;
                                    font-size: 14px;
                                    padding: 16px;
                                    margin: 0;
                                }
                                h3 {
                                    color: #38bdf8;
                                    border-bottom: 1px solid #333;
                                    padding-bottom: 8px;
                                    margin-top: 0;
                                }
                                #console {
                                    white-space: pre-wrap;
                                    line-height: 1.5;
                                }
                                .log { color: #d4d4d4; }
                                .error { color: #f87171; }
                                .warn { color: #facc15; }
                            </style>
                        </head>
                        <body>
                            <h3>Console Output</h3>
                            <div id="console"></div>
                            <script>
                                const output = document.getElementById('console');
                                function append(text, type) {
                                    const d = document.createElement('div');
                                    d.className = type;
                                    d.textContent = text;
                                    output.appendChild(d);
                                }
                                console.log = function(...args) { append(args.join(' '), 'log'); };
                                console.error = function(...args) { append(args.join(' '), 'error'); };
                                console.warn = function(...args) { append(args.join(' '), 'warn'); };

                                try {
                                    ${document.content.replace(Regex("</script", RegexOption.IGNORE_CASE), "<\\/script")}
                                } catch(e) {
                                    console.error('Runtime Error: ' + e.message);
                                }
                            </script>
                        </body>
                        </html>
                        """.trimIndent()
                    }

                    AndroidView(
                        factory = { ctx ->
                            WebView(ctx).apply {
                                settings.apply {
                                    javaScriptEnabled = true
                                    domStorageEnabled = true
                                    allowFileAccess = false
                                    allowContentAccess = false
                                    mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                                }
                                loadDataWithBaseURL("about:blank", htmlContent, "text/html", "UTF-8", null)
                            }
                        },
                        update = { webView ->
                            webView.loadDataWithBaseURL("about:blank", htmlContent, "text/html", "UTF-8", null)
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("preview_webview")
                    )
                }
            }
        }
    }
}
