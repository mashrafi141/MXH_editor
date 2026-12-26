package com.codeeditor.app.lsp

import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LocalLanguageServerManagerTest {
    @Test fun registersProfilesWithApkNativeLibraryEntryPoints() {
        val manager = LocalLanguageServerManager(RuntimeEnvironment.getApplication())
        val specs = manager.registeredServers()
        val ids = specs.map { it.id }.toSet()
        assertTrue(ids.containsAll(setOf("clangd", "pylsp", "typescript", "jdtls", "kotlin-language-server", "gopls", "rust-analyzer")))
        assertTrue(specs.all { it.executableRelativePath.matches(Regex("lib[A-Za-z0-9._-]+\\.so")) })
    }

    @Test fun reportsOnlyServersActuallyBundledInNativeLibraryDirectory() {
        val manager = LocalLanguageServerManager(RuntimeEnvironment.getApplication())
        assertTrue(manager.installedServers().isEmpty())
    }
}
