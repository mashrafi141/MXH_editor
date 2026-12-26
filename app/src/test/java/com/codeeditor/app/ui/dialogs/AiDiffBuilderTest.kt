package com.codeeditor.app.ui.dialogs

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AiDiffBuilderTest {
    @Test fun identicalTextProducesNoChangesMarker() {
        val diff = AiDiffBuilder.createDiff("fun main() {}", "fun main() {}")
        assertEquals(1, diff.size)
        assertEquals(0, diff.single().kind)
        assertTrue(diff.single().text.contains("No textual changes"))
    }

    @Test fun computesAdditionsAndDeletions() {
        val old = "line1\nline2\nline3"
        val updated = "line1\nline2_changed\nline3\nline4"
        val diff = AiDiffBuilder.createDiff(old, updated)
        assertTrue(diff.any { it.kind == -1 && it.text == "line2" })
        assertTrue(diff.any { it.kind == 1 && it.text == "line2_changed" })
        assertTrue(diff.any { it.kind == 1 && it.text == "line4" })
        assertTrue(diff.any { it.kind == 0 && it.text == "line1" })
    }

    @Test fun largeFilesFallbackToCompactPreview() {
        val old = (1..1050).joinToString("\n") { "old_$it" }
        val updated = (1..1050).joinToString("\n") { "new_$it" }
        val diff = AiDiffBuilder.createDiff(old, updated)
        assertEquals(2, diff.first().kind)
        assertTrue(diff.first().text.contains("Large file"))
        assertEquals(601, diff.size)
    }
}
