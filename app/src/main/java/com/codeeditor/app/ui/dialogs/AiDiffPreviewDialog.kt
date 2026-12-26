package com.codeeditor.app.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codeeditor.app.ai.AiEditProposal

internal data class DiffLine(val marker: String, val text: String, val kind: Int)

internal object AiDiffBuilder {
    fun createDiff(oldText: String, newText: String): List<DiffLine> {
        if (oldText == newText) return listOf(DiffLine(" ", "No textual changes were generated.", 0))
        val old = oldText.split('\n')
        val new = newText.split('\n')
        if (old.size.toLong() * new.size.toLong() > 1_000_000L) {
            return buildList {
                add(DiffLine("!", "Large file change: compact preview shown.", 2))
                old.take(300).forEach { add(DiffLine("-", it, -1)) }
                new.take(300).forEach { add(DiffLine("+", it, 1)) }
            }
        }
        val dp = Array(old.size + 1) { IntArray(new.size + 1) }
        for (i in old.indices.reversed()) for (j in new.indices.reversed()) {
            dp[i][j] = if (old[i] == new[j]) 1 + dp[i + 1][j + 1] else maxOf(dp[i + 1][j], dp[i][j + 1])
        }
        val result = ArrayList<DiffLine>()
        var i = 0
        var j = 0
        while (i < old.size || j < new.size) {
            when {
                i < old.size && j < new.size && old[i] == new[j] -> { result += DiffLine(" ", old[i], 0); i++; j++ }
                j < new.size && (i == old.size || dp[i][j + 1] >= dp[i + 1][j]) -> { result += DiffLine("+", new[j], 1); j++ }
                i < old.size -> { result += DiffLine("-", old[i], -1); i++ }
            }
        }
        return result
    }
}

@Composable
fun AiDiffPreviewDialog(
    proposal: AiEditProposal,
    onApply: () -> Unit,
    onReject: () -> Unit
) {
    val diff = AiDiffBuilder.createDiff(proposal.originalDocument, proposal.resultingDocument)
    AlertDialog(
        onDismissRequest = onReject,
        title = { Text("Review AI changes") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(proposal.task.title, style = MaterialTheme.typography.titleSmall)
                Text(proposal.summary, style = MaterialTheme.typography.bodyMedium)
                if (proposal.explanation.isNotBlank()) Text(proposal.explanation, style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("− Removed", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
                    Text("+ Added", color = Color(0xFF2E9D62), style = MaterialTheme.typography.labelSmall)
                }
                LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp).background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))) {
                    itemsIndexed(diff) { _, line ->
                        val tint = when (line.kind) {
                            1 -> Color(0xFF1B5E20).copy(alpha = 0.18f)
                            -1 -> Color(0xFFB71C1C).copy(alpha = 0.18f)
                            2 -> MaterialTheme.colorScheme.tertiaryContainer
                            else -> Color.Transparent
                        }
                        Text(
                            text = "${line.marker} ${line.text}",
                            modifier = Modifier.fillMaxWidth().background(tint).padding(horizontal = 8.dp, vertical = 1.dp),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                Text("The editor remains unchanged until Apply is pressed.", style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { Button(onClick = onApply, enabled = proposal.originalDocument != proposal.resultingDocument) { Text("Apply changes") } },
        dismissButton = { OutlinedButton(onClick = onReject) { Text("Reject") } }
    )
}
