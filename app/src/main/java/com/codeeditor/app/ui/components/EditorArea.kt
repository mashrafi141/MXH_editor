package com.codeeditor.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.WrapText
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.FindReplace
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Spellcheck
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codeeditor.app.model.DocumentModel
import com.codeeditor.app.syntax.KeywordSpellChecker
import com.codeeditor.app.syntax.MisspelledKeyword
import com.codeeditor.app.syntax.SyntaxHighlightingTransformation
import com.codeeditor.app.ui.theme.AccentSky
import com.codeeditor.app.ui.theme.EditorBackground
import com.codeeditor.app.ui.theme.EditorBorder
import com.codeeditor.app.ui.theme.EditorGutter
import com.codeeditor.app.ui.theme.EditorSurfaceVariant
import com.codeeditor.app.ui.theme.TextMuted
import com.codeeditor.app.ui.theme.TextPrimary
import com.codeeditor.app.ui.theme.TextSecondary
import com.codeeditor.app.util.LanguageDetector

@Composable
fun EditorToolbar(
    activeLanguage: String?,
    fontSize: Float,
    wordWrap: Boolean,
    onFindReplace: () -> Unit,
    onDecreaseFont: () -> Unit,
    onIncreaseFont: () -> Unit,
    onToggleWordWrap: () -> Unit,
    onPreview: () -> Unit,
    hasActiveDoc: Boolean,
    onGoToDefinition: () -> Unit = {}
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .background(EditorSurfaceVariant)
            .drawBehind {
                drawLine(
                    color = EditorBorder,
                    start = Offset(0f, size.height),
                    end = Offset(size.width, size.height),
                    strokeWidth = 1.dp.toPx()
                )
            }
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onFindReplace,
                enabled = hasActiveDoc,
                modifier = Modifier
                    .size(36.dp)
                    .testTag("toolbar_find_replace")
            ) {
                Icon(
                    Icons.Default.FindReplace,
                    contentDescription = "Find and replace",
                    modifier = Modifier.size(20.dp),
                    tint = if (hasActiveDoc) TextPrimary else TextMuted
                )
            }

            IconButton(
                onClick = onDecreaseFont,
                modifier = Modifier
                    .size(36.dp)
                    .testTag("toolbar_decrease_font")
            ) {
                Icon(
                    Icons.Default.Remove,
                    contentDescription = "Decrease font size",
                    modifier = Modifier.size(18.dp),
                    tint = TextPrimary
                )
            }

            Text(
                text = "${fontSize.toInt()}sp",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                modifier = Modifier.padding(horizontal = 2.dp)
            )

            IconButton(
                onClick = onIncreaseFont,
                modifier = Modifier
                    .size(36.dp)
                    .testTag("toolbar_increase_font")
            ) {
                Icon(
                    Icons.Default.Add,
                    contentDescription = "Increase font size",
                    modifier = Modifier.size(18.dp),
                    tint = TextPrimary
                )
            }

            IconButton(
                onClick = onToggleWordWrap,
                modifier = Modifier
                    .size(36.dp)
                    .testTag("toolbar_toggle_wrap")
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.WrapText,
                    contentDescription = "Toggle word wrap",
                    modifier = Modifier.size(20.dp),
                    tint = if (wordWrap) AccentSky else TextSecondary
                )
            }

            IconButton(
                onClick = onPreview,
                enabled = hasActiveDoc,
                modifier = Modifier
                    .size(36.dp)
                    .testTag("toolbar_preview")
            ) {
                Icon(
                    Icons.Default.PlayArrow,
                    contentDescription = "Preview file",
                    modifier = Modifier.size(22.dp),
                    tint = if (hasActiveDoc) AccentSky else TextMuted
                )
            }
            TextButton(
                onClick = onGoToDefinition,
                enabled = hasActiveDoc,
                modifier = Modifier.testTag("toolbar_go_to_definition")
            ) { Text("Go to") }
        }

        if (activeLanguage != null) {
            Surface(
                color = EditorBackground,
                shape = MaterialTheme.shapes.extraSmall,
                modifier = Modifier.padding(end = 4.dp)
            ) {
                Text(
                    text = activeLanguage,
                    style = MaterialTheme.typography.labelSmall,
                    color = AccentSky,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
fun CodeEditorArea(
    document: DocumentModel?,
    contentRevision: Long = 0L,
    fontSize: Float,
    wordWrap: Boolean,
    onContentChange: (String) -> Unit,
    onOpenWorkspace: () -> Unit,
    onOpenFile: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onShowSnackbar: (String) -> Unit,
    onCursorPositionChange: (Int) -> Unit = {},
    completionInsertText: String? = null,
    completionInsertRevision: Int = 0,
    externalCursorOffset: Int? = null,
    externalCursorRevision: Int = 0
) {
    if (document == null) {
        WelcomeScreen(onOpenWorkspace = onOpenWorkspace, onOpenFile = onOpenFile)
        return
    }

    val clipboardManager = LocalClipboardManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }

    // Maintain full TextFieldValue for robust multi-line selection, cut, copy, paste, cursor
    var textFieldValue by remember(document.uri) {
        mutableStateOf(
            TextFieldValue(
                text = document.content,
                selection = TextRange(document.content.length)
            )
        )
    }

    LaunchedEffect(textFieldValue.selection) { onCursorPositionChange(textFieldValue.selection.start.coerceIn(0, textFieldValue.text.length)) }

    LaunchedEffect(completionInsertRevision) {
        val insertion = completionInsertText
        if (completionInsertRevision > 0 && !insertion.isNullOrEmpty()) {
            val selectionStart = minOf(textFieldValue.selection.start, textFieldValue.selection.end)
                .coerceIn(0, textFieldValue.text.length)
            val selectionEnd = maxOf(textFieldValue.selection.start, textFieldValue.selection.end)
                .coerceIn(selectionStart, textFieldValue.text.length)
            val before = textFieldValue.text.substring(0, selectionStart)
            val prefix = Regex("[A-Za-z0-9_$]*$").find(before)
            val replaceStart = prefix?.range?.first ?: selectionStart
            val next = textFieldValue.text.replaceRange(replaceStart, selectionEnd, insertion)
            val nextCursor = replaceStart + insertion.length
            textFieldValue = TextFieldValue(next, selection = TextRange(nextCursor))
            onContentChange(next)
        }
    }

    LaunchedEffect(externalCursorRevision, document.uri) {
        val requested = externalCursorOffset
        if (externalCursorRevision > 0 && requested != null) {
            val safe = requested.coerceIn(0, textFieldValue.text.length)
            textFieldValue = textFieldValue.copy(selection = TextRange(safe))
            focusRequester.requestFocus()
        }
    }

    // Sync ONLY on external changes (such as Find & Replace, Undo, Redo, tab switch) into textFieldValue.
    // Never overwrite while the user is actively typing!
    LaunchedEffect(contentRevision, document.uri) {
        if (textFieldValue.text != document.content) {
            val safePos = document.content.length
            val safeStart = textFieldValue.selection.start.coerceIn(0, safePos)
            val safeEnd = textFieldValue.selection.end.coerceIn(0, safePos)
            textFieldValue = TextFieldValue(
                text = document.content,
                selection = TextRange(safeStart, safeEnd)
            )
        }
    }

    // Auto-focus and open keyboard when file is opened or created
    LaunchedEffect(document.uri) {
        focusRequester.requestFocus()
        keyboardController?.show()
    }

    val verticalScrollState = rememberScrollState()
    val horizontalScrollState = rememberScrollState()

    // Run the conservative keyword diagnostic once per document revision and reuse it for
    // both the quick-fix UI and the syntax underline transformation.
    val misspelledList = remember(textFieldValue.text, document.language) {
        KeywordSpellChecker.findMisspellings(textFieldValue.text, document.language)
    }

    val syntaxTransformation = remember(document.uri, document.language, misspelledList) {
        SyntaxHighlightingTransformation(document.language, misspelledList, document.uri.toString() + "#" + document.name)
    }

    val currentMisspelling = remember(textFieldValue.text, textFieldValue.selection, document.language, misspelledList) {
        val cursor = textFieldValue.selection.start
        misspelledList.firstOrNull { cursor in it.start..it.end }
            ?: misspelledList.firstOrNull { Math.abs(cursor - it.end) <= 1 || Math.abs(cursor - it.start) <= 1 }
    }

    // Dynamic line count
    val lineCount = remember(textFieldValue.text) {
        maxOf(1, textFieldValue.text.count { it == '\n' } + 1)
    }

    val lineNumbersText = remember(lineCount) {
        (1..lineCount).joinToString("\n")
    }

    val editorTextStyle = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontSize = fontSize.sp,
        lineHeight = (fontSize * 1.4f).sp,
        platformStyle = PlatformTextStyle(includeFontPadding = false),
        color = Color(0xFFD4D4D4)
    )

    // Helper functions for VS Code mobile coding features
    fun updateTextAndNotify(newText: String, newSelection: TextRange) {
        textFieldValue = TextFieldValue(text = newText, selection = newSelection)
        onContentChange(newText)
        focusRequester.requestFocus()
        keyboardController?.show()
    }

    fun handleInsertSymbol(sym: String) {
        val text = textFieldValue.text
        val sel = textFieldValue.selection
        val pairs = mapOf("{" to "}", "(" to ")", "[" to "]", "<" to ">", "\"" to "\"", "'" to "'", "`" to "`")

        if (sel.start != sel.end && pairs.containsKey(sym)) {
            // VS Code enclosing behavior: wrap selection in brackets/quotes!
            val closing = pairs[sym]!!
            val selected = text.substring(sel.min, sel.max)
            val wrapped = sym + selected + closing
            val newText = text.replaceRange(sel.min, sel.max, wrapped)
            updateTextAndNotify(newText, TextRange(sel.min + 1, sel.max + 1))
        } else if (sym == "/*") {
            // Auto-close multiline comment: /**/ with cursor positioned in middle
            val newText = text.replaceRange(sel.min, sel.max, "/**/")
            updateTextAndNotify(newText, TextRange(sel.min + 2))
        } else if (pairs.containsKey(sym)) {
            // Auto-close pair and place cursor inside
            val closing = pairs[sym]!!
            val newText = text.replaceRange(sel.min, sel.max, sym + closing)
            updateTextAndNotify(newText, TextRange(sel.min + sym.length))
        } else {
            // Normal insert at cursor
            val newText = text.replaceRange(sel.min, sel.max, sym)
            updateTextAndNotify(newText, TextRange(sel.min + sym.length))
        }
    }

    // VS Code authentic typing engine: auto-closes (), {}, [], '', "", and /**/
    // Single-character deletion is preserved on Backspace as requested by user.
    fun processAutoClosing(oldVal: TextFieldValue, newVal: TextFieldValue): TextFieldValue {
        val oldText = oldVal.text
        val newText = newVal.text
        val oldSel = oldVal.selection
        val newSel = newVal.selection

        // User pressed backspace -> single character deletion
        if (newText.length < oldText.length) {
            return newVal
        }

        val openClosePairs = mapOf(
            '(' to ')',
            '{' to '}',
            '[' to ']',
            '\'' to '\'',
            '"' to '"'
        )

        // Text was selected and replaced by an opening quote/bracket -> wrap selection
        if (!oldSel.collapsed && newText.length == oldText.length - (oldSel.max - oldSel.min) + 1) {
            val insertedChar = newText.getOrNull(oldSel.min)
            if (insertedChar != null && openClosePairs.containsKey(insertedChar)) {
                val closing = openClosePairs[insertedChar]!!
                val selectedText = oldText.substring(oldSel.min, oldSel.max)
                val wrapped = "$insertedChar$selectedText$closing"
                val updatedText = oldText.substring(0, oldSel.min) + wrapped + oldText.substring(oldSel.max)
                return TextFieldValue(
                    text = updatedText,
                    selection = TextRange(oldSel.min + 1, oldSel.max + 1)
                )
            }
        }

        // Single character typed with collapsed selection
        if (oldSel.collapsed && newText.length == oldText.length + 1 && newSel.collapsed) {
            val insertPos = oldSel.start
            if (insertPos < newText.length) {
                val typedChar = newText[insertPos]

                // Multiline comment check: typing '*' right after '/' -> auto-insert '*/'
                if (typedChar == '*' && insertPos > 0 && newText[insertPos - 1] == '/') {
                    val updatedText = newText.substring(0, insertPos + 1) + "*/" + newText.substring(insertPos + 1)
                    return TextFieldValue(
                        text = updatedText,
                        selection = TextRange(insertPos + 1) // cursor placed inside /*|*/
                    )
                }

                // Overtype closing bracket or quote if cursor is immediately before it
                if (insertPos < oldText.length) {
                    val nextChar = oldText[insertPos]
                    if (typedChar == nextChar && (typedChar == ')' || typedChar == '}' || typedChar == ']' || typedChar == '"' || typedChar == '\'')) {
                        return TextFieldValue(
                            text = oldText,
                            selection = TextRange(insertPos + 1)
                        )
                    }
                }

                // Auto-close pairs for (, {, [, ', "
                val closing = openClosePairs[typedChar]
                if (closing != null) {
                    val updatedText = newText.substring(0, insertPos + 1) + closing + newText.substring(insertPos + 1)
                    return TextFieldValue(
                        text = updatedText,
                        selection = TextRange(insertPos + 1)
                    )
                }
            }
        }

        return newVal
    }

    fun handleTab() {
        val text = textFieldValue.text
        val sel = textFieldValue.selection
        if (sel.start == sel.end) {
            // Insert 4 spaces at cursor
            val newText = text.replaceRange(sel.start, sel.end, "    ")
            updateTextAndNotify(newText, TextRange(sel.start + 4))
        } else {
            // Multi-line indent
            val lineStart = text.lastIndexOf('\n', (sel.min - 1).coerceAtLeast(0)).let { if (it == -1) 0 else it + 1 }
            val selectedBlock = text.substring(lineStart, sel.max)
            val indentedBlock = selectedBlock.split("\n").joinToString("\n") { "    $it" }
            val newText = text.substring(0, lineStart) + indentedBlock + text.substring(sel.max)
            updateTextAndNotify(newText, TextRange(lineStart, lineStart + indentedBlock.length))
        }
    }

    fun handleUnindent() {
        val text = textFieldValue.text
        val sel = textFieldValue.selection
        val lineStart = text.lastIndexOf('\n', (sel.min - 1).coerceAtLeast(0)).let { if (it == -1) 0 else it + 1 }
        val endPos = if (sel.start == sel.end) {
            text.indexOf('\n', sel.start).let { if (it == -1) text.length else it }
        } else {
            sel.max
        }
        val block = text.substring(lineStart, endPos)
        val unindentedBlock = block.split("\n").joinToString("\n") { line ->
            if (line.startsWith("    ")) line.substring(4)
            else if (line.startsWith("  ")) line.substring(2)
            else if (line.startsWith("\t") || line.startsWith(" ")) line.substring(1)
            else line
        }
        val newText = text.substring(0, lineStart) + unindentedBlock + text.substring(endPos)
        val newCursor = (sel.start - 4).coerceAtLeast(lineStart)
        updateTextAndNotify(newText, TextRange(newCursor))
    }

    fun handleSelectAll() {
        textFieldValue = textFieldValue.copy(
            selection = TextRange(0, textFieldValue.text.length)
        )
        focusRequester.requestFocus()
        keyboardController?.show()
    }

    fun handleCopy() {
        val text = textFieldValue.text
        val sel = textFieldValue.selection
        val textToCopy = if (sel.start != sel.end) {
            text.substring(sel.min, sel.max)
        } else {
            // VS Code copies entire current line if no selection
            val lineStart = text.lastIndexOf('\n', (sel.start - 1).coerceAtLeast(0)).let { if (it == -1) 0 else it + 1 }
            val lineEnd = text.indexOf('\n', sel.start).let { if (it == -1) text.length else it }
            text.substring(lineStart, lineEnd)
        }
        if (textToCopy.isNotEmpty()) {
            clipboardManager.setText(AnnotatedString(textToCopy))
            onShowSnackbar("Copied to clipboard")
        }
        focusRequester.requestFocus()
    }

    fun handlePaste() {
        val clip = clipboardManager.getText()?.text
        if (!clip.isNullOrEmpty()) {
            val text = textFieldValue.text
            val sel = textFieldValue.selection
            val newText = text.replaceRange(sel.min, sel.max, clip)
            updateTextAndNotify(newText, TextRange(sel.min + clip.length))
            onShowSnackbar("Pasted")
        }
    }

    fun handleCut() {
        val text = textFieldValue.text
        val sel = textFieldValue.selection
        if (sel.start != sel.end) {
            val cutText = text.substring(sel.min, sel.max)
            clipboardManager.setText(AnnotatedString(cutText))
            val newText = text.removeRange(sel.min, sel.max)
            updateTextAndNotify(newText, TextRange(sel.min))
            onShowSnackbar("Cut to clipboard")
        } else {
            // Cut entire current line
            val lineStart = text.lastIndexOf('\n', (sel.start - 1).coerceAtLeast(0)).let { if (it == -1) 0 else it + 1 }
            val lineEnd = text.indexOf('\n', sel.start).let { if (it == -1) text.length else it }
            val cutEnd = if (lineEnd < text.length && text[lineEnd] == '\n') lineEnd + 1 else lineEnd
            val cutText = text.substring(lineStart, cutEnd)
            if (cutText.isNotEmpty()) {
                clipboardManager.setText(AnnotatedString(cutText))
                val newText = text.removeRange(lineStart, cutEnd)
                updateTextAndNotify(newText, TextRange(lineStart.coerceAtMost(newText.length)))
                onShowSnackbar("Cut line to clipboard")
            }
        }
    }

    fun handleToggleComment() {
        val text = textFieldValue.text
        val sel = textFieldValue.selection
        val commentPrefix = if (document.language == LanguageDetector.LANG_PYTHON ||
            document.language == LanguageDetector.LANG_SHELL ||
            document.language == LanguageDetector.LANG_RUBY) "# " else "// "

        val lineStart = text.lastIndexOf('\n', (sel.min - 1).coerceAtLeast(0)).let { if (it == -1) 0 else it + 1 }
        val endPos = if (sel.start == sel.end) {
            text.indexOf('\n', sel.start).let { if (it == -1) text.length else it }
        } else {
            sel.max
        }
        val block = text.substring(lineStart, endPos)
        val lines = block.split("\n")
        val allCommented = lines.all { it.trimStart().startsWith(commentPrefix.trim()) }

        val modifiedBlock = if (allCommented) {
            lines.joinToString("\n") { line ->
                if (line.trimStart().startsWith(commentPrefix)) line.replaceFirst(commentPrefix, "")
                else if (line.trimStart().startsWith(commentPrefix.trim())) line.replaceFirst(commentPrefix.trim(), "")
                else line
            }
        } else {
            lines.joinToString("\n") { "$commentPrefix$it" }
        }

        val newText = text.substring(0, lineStart) + modifiedBlock + text.substring(endPos)
        updateTextAndNotify(newText, TextRange(lineStart, lineStart + modifiedBlock.length))
    }

    fun handleDuplicateLine() {
        val text = textFieldValue.text
        val sel = textFieldValue.selection
        val lineStart = text.lastIndexOf('\n', (sel.start - 1).coerceAtLeast(0)).let { if (it == -1) 0 else it + 1 }
        val lineEnd = text.indexOf('\n', sel.start).let { if (it == -1) text.length else it }
        val currentLine = text.substring(lineStart, lineEnd)
        val newText = text.substring(0, lineEnd) + "\n" + currentLine + text.substring(lineEnd)
        val newCursor = lineEnd + 1 + (sel.start - lineStart)
        updateTextAndNotify(newText, TextRange(newCursor))
    }

    fun handleMoveCursorLeft() {
        val sel = textFieldValue.selection
        val newPos = (sel.min - 1).coerceAtLeast(0)
        textFieldValue = textFieldValue.copy(selection = TextRange(newPos))
        focusRequester.requestFocus()
    }

    fun handleMoveCursorRight() {
        val text = textFieldValue.text
        val sel = textFieldValue.selection
        val newPos = (sel.max + 1).coerceAtMost(text.length)
        textFieldValue = textFieldValue.copy(selection = TextRange(newPos))
        focusRequester.requestFocus()
    }

    fun handleMoveCursorUp() {
        val text = textFieldValue.text
        val cursor = textFieldValue.selection.start
        val lineStart = text.lastIndexOf('\n', (cursor - 1).coerceAtLeast(0)).let { if (it == -1) 0 else it + 1 }
        val col = cursor - lineStart
        if (lineStart > 0) {
            val prevLineEnd = lineStart - 1
            val prevLineStart = text.lastIndexOf('\n', (prevLineEnd - 1).coerceAtLeast(0)).let { if (it == -1) 0 else it + 1 }
            val prevLineLen = prevLineEnd - prevLineStart
            val newCursor = prevLineStart + col.coerceAtMost(prevLineLen)
            textFieldValue = textFieldValue.copy(selection = TextRange(newCursor))
        }
        focusRequester.requestFocus()
    }

    fun handleMoveCursorDown() {
        val text = textFieldValue.text
        val cursor = textFieldValue.selection.start
        val lineStart = text.lastIndexOf('\n', (cursor - 1).coerceAtLeast(0)).let { if (it == -1) 0 else it + 1 }
        val col = cursor - lineStart
        val nextLineStart = text.indexOf('\n', cursor).let { if (it == -1) -1 else it + 1 }
        if (nextLineStart != -1 && nextLineStart < text.length) {
            val nextLineEnd = text.indexOf('\n', nextLineStart).let { if (it == -1) text.length else it }
            val nextLineLen = nextLineEnd - nextLineStart
            val newCursor = nextLineStart + col.coerceAtMost(nextLineLen)
            textFieldValue = textFieldValue.copy(selection = TextRange(newCursor))
        }
        focusRequester.requestFocus()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Main Editor Canvas (Gutter + Code Area)
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(EditorBackground)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(verticalScrollState)
            ) {
                // Line Numbers Gutter
                val gutterWidth = remember(lineCount) {
                    when {
                        lineCount < 100 -> 44.dp
                        lineCount < 1000 -> 52.dp
                        else -> 64.dp
                    }
                }
                Box(
                    modifier = Modifier
                        .width(gutterWidth)
                        .defaultMinSize(minHeight = 800.dp)
                        .background(EditorGutter)
                        .drawBehind {
                            drawLine(
                                color = EditorBorder,
                                start = Offset(size.width, 0f),
                                end = Offset(size.width, size.height),
                                strokeWidth = 1.dp.toPx()
                            )
                        }
                        .padding(start = 4.dp, end = 8.dp, top = 12.dp, bottom = 12.dp)
                ) {
                    Text(
                        text = lineNumbersText,
                        style = editorTextStyle.copy(
                            color = Color(0xFF858585),
                            textAlign = TextAlign.End
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Interactive Code Text Field Area
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 800.dp)
                        .then(
                            if (wordWrap) Modifier.fillMaxWidth()
                            else Modifier.horizontalScroll(horizontalScrollState)
                        )
                        .padding(horizontal = 12.dp, vertical = 12.dp)
                ) {
                    CompositionLocalProvider(LocalContentColor provides Color(0xFFD4D4D4)) {
                        BasicTextField(
                            value = textFieldValue,
                            onValueChange = { newValue ->
                                val processedValue = processAutoClosing(textFieldValue, newValue)
                                textFieldValue = processedValue
                                if (processedValue.text != document.content) {
                                    onContentChange(processedValue.text)
                                }
                            },
                            textStyle = editorTextStyle,
                            visualTransformation = syntaxTransformation,
                            cursorBrush = SolidColor(AccentSky),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Text,
                                autoCorrect = false,
                                capitalization = KeyboardCapitalization.None
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 800.dp)
                                .focusRequester(focusRequester)
                                .testTag("code_text_field"),
                            decorationBox = { innerTextField ->
                                Box(modifier = Modifier.fillMaxWidth()) {
                                    if (textFieldValue.text.isEmpty()) {
                                        Text(
                                            text = "Start typing code...",
                                            style = editorTextStyle.copy(color = Color(0xFF6E7681))
                                        )
                                    }
                                    innerTextField()
                                }
                            }
                        )
                    }
                }
            }
        }

        // VS Code Quick Fix Suggestion Bar for Misspelled Reserved Keywords
        if (currentMisspelling != null) {
            Surface(
                color = Color(0xFF1E1E1E),
                shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp),
                border = BorderStroke(1.dp, Color(0xFFF14C4C)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
                    .testTag("quick_fix_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            Icons.Default.Lightbulb,
                            contentDescription = "Quick Fix",
                            tint = Color(0xFFFFCC00),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "'${currentMisspelling.word}'",
                            color = Color(0xFFF14C4C),
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            textDecoration = TextDecoration.Underline
                        )
                        Text(
                            text = " → Did you mean ",
                            color = Color(0xFFD4D4D4),
                            fontSize = 13.sp
                        )
                        Text(
                            text = currentMisspelling.suggestion,
                            color = Color(0xFF4EC9B0),
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                        Text(
                            text = "?",
                            color = Color(0xFFD4D4D4),
                            fontSize = 13.sp
                        )
                    }

                    Button(
                        onClick = {
                            val text = textFieldValue.text
                            val newText = text.substring(0, currentMisspelling.start) +
                                    currentMisspelling.suggestion +
                                    text.substring(currentMisspelling.end)
                            val newCursor = currentMisspelling.start + currentMisspelling.suggestion.length
                            updateTextAndNotify(newText, TextRange(newCursor))
                            onShowSnackbar("Fixed '${currentMisspelling.word}' → '${currentMisspelling.suggestion}'")
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AccentSky),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                        modifier = Modifier
                            .height(28.dp)
                            .testTag("quick_fix_button")
                    ) {
                        Text("Fix", fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else if (misspelledList.isNotEmpty()) {
            // Quick jump indicator when document contains misspelled keywords
            Surface(
                color = Color(0xFF252526),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        val firstError = misspelledList.first()
                        textFieldValue = textFieldValue.copy(selection = TextRange(firstError.start, firstError.end))
                        focusRequester.requestFocus()
                    }
                    .padding(horizontal = 8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Spellcheck,
                        contentDescription = null,
                        tint = Color(0xFFF14C4C),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "${misspelledList.size} keyword spelling issue${if (misspelledList.size > 1) "s" else ""} found. Tap to jump & fix.",
                        color = Color(0xFFCCCCCC),
                        fontSize = 12.sp
                    )
                }
            }
        }

        // Mobile VS Code Accessory Bar (pinned right above soft keyboard)
        MobileCodingBar(
            onInsertText = { handleInsertSymbol(it) },
            onTab = { handleTab() },
            onUnindent = { handleUnindent() },
            onSelectAll = { handleSelectAll() },
            onCopy = { handleCopy() },
            onPaste = { handlePaste() },
            onCut = { handleCut() },
            onToggleComment = { handleToggleComment() },
            onDuplicateLine = { handleDuplicateLine() },
            onMoveCursorLeft = { handleMoveCursorLeft() },
            onMoveCursorRight = { handleMoveCursorRight() },
            onMoveCursorUp = { handleMoveCursorUp() },
            onMoveCursorDown = { handleMoveCursorDown() },
            onUndo = onUndo,
            onRedo = onRedo,
            modifier = Modifier.imePadding()
        )
    }
}

@Composable
fun WelcomeScreen(onOpenWorkspace: () -> Unit, onOpenFile: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(EditorBackground)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = EditorSurfaceVariant),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp)
        ) {
            Column(
                modifier = Modifier.padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    Icons.Default.Code,
                    contentDescription = "MXH Editors",
                    tint = AccentSky,
                    modifier = Modifier.size(48.dp)
                )

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "MXH ⌘ Editors ${com.codeeditor.app.BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "Mobile source-code editor with syntax highlighting, multi-tab editing, and offline HTML/JS preview.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(24.dp))

                Button(
                    onClick = onOpenWorkspace,
                    modifier = Modifier.testTag("welcome_open_workspace_button")
                ) {
                    Icon(
                        Icons.Default.FolderOpen,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Open Workspace")
                }

                Spacer(modifier = Modifier.height(10.dp))

                FilledTonalButton(
                    onClick = onOpenFile,
                    modifier = Modifier.testTag("welcome_open_file_button")
                ) {
                    Icon(Icons.Default.Code, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Open File")
                }
            }
        }
    }
}
