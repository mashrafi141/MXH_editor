package com.codeeditor.app.security

import android.net.Uri
import com.codeeditor.app.storage.WorkspaceManager
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SecurityHardeningTest {
    @Test fun entryNameValidatorRejectsTraversalAndControlCharacters() {
        assertFalse(WorkspaceManager.isValidEntryName(""))
        assertFalse(WorkspaceManager.isValidEntryName("   "))
        assertFalse(WorkspaceManager.isValidEntryName("."))
        assertFalse(WorkspaceManager.isValidEntryName(".."))
        assertFalse(WorkspaceManager.isValidEntryName("../secret.txt"))
        assertFalse(WorkspaceManager.isValidEntryName("sub/file.kt"))
        assertFalse(WorkspaceManager.isValidEntryName("sub\\file.kt"))
        assertFalse(WorkspaceManager.isValidEntryName("file\u0000.kt"))

        assertTrue(WorkspaceManager.isValidEntryName("MainActivity.kt"))
        assertTrue(WorkspaceManager.isValidEntryName("বাংলা_ফাইল.py"))
        assertTrue(WorkspaceManager.isValidEntryName(".gitignore"))
    }

    @Test fun fileRenameBlocksPathTraversalOutsideParentDirectory() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val manager = WorkspaceManager(context)
        val dir = File(context.cacheDir, "rename-guard-${System.nanoTime()}").apply { mkdirs() }
        val file = File(dir, "sample.txt").apply { writeText("hello") }
        try {
            val escaped = manager.renameItem(Uri.fromFile(file), "../escaped.txt")
            assertTrue("Traversal rename must fail", escaped.isFailure)
            assertTrue("Original file must remain untouched", file.exists())
            assertFalse("Target outside parent dir must not exist", File(dir.parentFile, "escaped.txt").exists())
        } finally {
            dir.deleteRecursively()
        }
    }
}
