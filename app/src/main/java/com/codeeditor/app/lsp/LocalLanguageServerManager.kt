package com.codeeditor.app.lsp

import android.content.Context
import org.json.JSONObject
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Registry for APK-bundled Android language servers. Android 10+ forbids executing files from an
 * app's writable home directory, so server executables must be packaged in jniLibs and loaded from
 * ApplicationInfo.nativeLibraryDir. This manager intentionally does not extract/run ZIP binaries.
 */
class LocalLanguageServerManager(private val context: Context) {
    data class ServerSpec(
        val id: String,
        val displayName: String,
        val languageIds: Set<String>,
        /** Basename of a PIE executable packaged under jniLibs/<abi>/ (for example libclangd.so). */
        val executableRelativePath: String,
        val arguments: List<String> = emptyList(),
        val runtimeRequirements: String = "Android-compatible executable must be bundled in the APK",
        val bundledVersion: String? = null
    )

    private val specs = ConcurrentHashMap<String, ServerSpec>()
    private val clients = ConcurrentHashMap<String, LocalLanguageServer>()
    private val listeners = ConcurrentHashMap<String, CopyOnWriteArrayList<(JSONObject) -> Unit>>()
    private val activeWorkspacePaths = ConcurrentHashMap<String, String>()
    private val mirroredWorkspacePaths = ConcurrentHashMap.newKeySet<String>()
    val diagnostics = LspDiagnosticsStore()
    private val originalUriByMirrorUri = ConcurrentHashMap<String, android.net.Uri>()

    init { registerRecommendedCatalog() }

    fun register(spec: ServerSpec) {
        require(spec.id.matches(Regex("[a-zA-Z0-9._-]+"))) { "Invalid server id" }
        require(spec.executableRelativePath.matches(Regex("lib[A-Za-z0-9._-]+\\.so"))) {
            "APK server entry point must be a native-library basename such as libclangd.so"
        }
        require(spec.languageIds.isNotEmpty()) { "At least one language id is required" }
        specs[spec.id] = spec
    }

    private fun registerRecommendedCatalog() {
        val catalog = listOf(
            ServerSpec("clangd", "clangd (C/C++)", setOf("c", "cpp", "objective-c", "objective-cpp"), "libclangd.so", listOf("--background-index"), "clangd built as an Android PIE executable for every APK ABI."),
            ServerSpec("pylsp", "Python Language Server", setOf("python"), "libpylsp.so", runtimeRequirements = "A self-contained Android PIE launcher plus embedded Python runtime and python-lsp-server."),
            ServerSpec("typescript", "TypeScript / JavaScript Language Server", setOf("javascript", "javascriptreact", "typescript", "typescriptreact"), "libtypescript-language-server.so", listOf("--stdio"), "Android Node runtime and TypeScript server payload must be APK-bundled; launcher must be a native PIE executable."),
            ServerSpec("jdtls", "Eclipse JDT Language Server", setOf("java"), "libjdtls.so", runtimeRequirements = "Android-compatible JRE/JDT LS launcher and payload. Standard desktop JDT LS builds are not compatible."),
            ServerSpec("kotlin-language-server", "Kotlin Language Server", setOf("kotlin"), "libkotlin-language-server.so", runtimeRequirements = "Android-compatible JVM/Kotlin LSP launcher and runtime; verify Android compatibility."),
            ServerSpec("gopls", "gopls (Go)", setOf("go"), "libgopls.so", runtimeRequirements = "Bundled as Android PIE (16KB-aligned on 64-bit ABIs). Full Go package loading additionally requires a `go` toolchain binary in PATH.", bundledVersion = "v0.25.0"),
            ServerSpec("rust-analyzer", "rust-analyzer", setOf("rust"), "librust-analyzer.so", runtimeRequirements = "rust-analyzer built as Android PIE for every APK ABI, with Cargo sysroot."),
            ServerSpec("html-language-server", "HTML Language Server", setOf("html"), "libhtml-language-server.so", runtimeRequirements = "Native Android launcher plus bundled Node runtime and HTML LS package."),
            ServerSpec("css-language-server", "CSS Language Server", setOf("css", "scss", "less"), "libcss-language-server.so", runtimeRequirements = "Native Android launcher plus bundled Node runtime and CSS LS package."),
            ServerSpec("json-language-server", "JSON Language Server", setOf("json", "jsonc"), "libjson-language-server.so", runtimeRequirements = "Native Android launcher plus bundled Node runtime and JSON LS package."),
            ServerSpec("xml-language-server", "XML Language Server (LemMinX)", setOf("xml"), "liblemminx.so", runtimeRequirements = "Android-compatible native launcher/JRE and LemMinX payload."),
            ServerSpec("bash-language-server", "Bash Language Server", setOf("shellscript"), "libbash-language-server.so", runtimeRequirements = "Native Android launcher plus bundled Node runtime and Bash LS package."),
            ServerSpec("yaml-language-server", "YAML Language Server", setOf("yaml"), "libyaml-language-server.so", runtimeRequirements = "Native Android launcher plus bundled Node runtime and YAML LS package."),
            ServerSpec("markdown-language-server", "Markdown Language Server (Marksman)", setOf("markdown"), "libmarksman.so", runtimeRequirements = "Marksman built as Android PIE for every APK ABI."),
            ServerSpec("lua-language-server", "Lua Language Server", setOf("lua"), "liblua-language-server.so", runtimeRequirements = "Lua LS built as Android PIE and packaged with required runtime files."),
            ServerSpec("php-language-server", "PHP Language Server", setOf("php"), "libphp-language-server.so", runtimeRequirements = "Android PHP runtime and a redistributable PHP language-server payload."),
            ServerSpec("ruby-language-server", "Ruby Language Server", setOf("ruby"), "libruby-language-server.so", runtimeRequirements = "Android Ruby runtime and ruby-lsp/solargraph payload."),
            ServerSpec("dart-language-server", "Dart Analysis Server", setOf("dart"), "libdart-language-server.so", runtimeRequirements = "Dart SDK and analysis server adapted for Android; standard SDK builds are not Android executables."),
            ServerSpec("sql-language-server", "SQL Language Server", setOf("sql"), "libsql-language-server.so", runtimeRequirements = "sqls built as Android PIE for every APK ABI."),
            ServerSpec("swift-language-server", "Swift SourceKit-LSP (experimental)", setOf("swift"), "libsourcekit-lsp.so", runtimeRequirements = "A Swift/SourceKit toolchain built for Android; generally unavailable on standard Android devices.")
        )
        catalog.forEach(::register)
    }

    fun registeredServers(): List<ServerSpec> = specs.values.sortedBy { it.displayName }
    fun serverForLanguage(languageId: String): ServerSpec? = specs.values.firstOrNull { languageId in it.languageIds }
    fun getSpec(serverId: String): ServerSpec? = specs[serverId]

    private fun executableFile(spec: ServerSpec): File = File(context.applicationInfo.nativeLibraryDir, spec.executableRelativePath)

    fun installedServers(): List<ServerSpec> = specs.values.filter { spec ->
        executableFile(spec).let { it.isFile && it.canRead() && it.canExecute() }
    }.sortedBy { it.displayName }

    fun createClient(serverId: String, onNotification: ((JSONObject) -> Unit)? = null): LocalLanguageServer {
        val spec = specs[serverId] ?: error("Unknown language server: $serverId")
        if (onNotification != null) listeners.getOrPut(serverId) { CopyOnWriteArrayList() }.add(onNotification)
        return clients.getOrPut(serverId) {
            LocalLanguageServer(context, spec.id, spec.executableRelativePath, spec.arguments) { notification ->
                diagnostics.accept(notification)
                listeners[serverId]?.forEach { listener -> runCatching { listener(notification) } }
            }
        }
    }

    fun resolveOriginalUri(mirrorUri: String): android.net.Uri? = originalUriByMirrorUri[mirrorUri]
    internal fun mapMirrorUri(mirrorUri: String, originalUri: android.net.Uri) { originalUriByMirrorUri[mirrorUri] = originalUri }
    internal fun unmapMirrorUri(mirrorUri: String) { originalUriByMirrorUri.remove(mirrorUri) }

    internal fun prepareClientWorkspace(serverId: String, workspacePath: String, client: LocalLanguageServer) {
        val previous = activeWorkspacePaths.put(serverId, workspacePath)
        if (previous != null && previous != workspacePath) client.stop()
    }

    internal fun shouldMirrorWorkspace(workspacePath: String): Boolean = mirroredWorkspacePaths.add(workspacePath)

    fun addNotificationListener(serverId: String, listener: (JSONObject) -> Unit): AutoCloseable {
        val bucket = listeners.getOrPut(serverId) { CopyOnWriteArrayList() }
        bucket.add(listener)
        return AutoCloseable { bucket.remove(listener) }
    }


    data class ServerStatus(
        val spec: ServerSpec,
        val isBundled: Boolean,
        val state: LocalLanguageServer.State,
        val lastError: String?,
        val stderrTail: String,
        val packageSizeBytes: Long? = null
    )

    fun serverStatuses(): List<ServerStatus> = registeredServers().map { spec ->
        val file = executableFile(spec)
        val bundled = file.let { it.isFile && it.canRead() && it.canExecute() }
        val client = clients[spec.id]
        ServerStatus(
            spec = spec,
            isBundled = bundled,
            state = client?.state ?: LocalLanguageServer.State.STOPPED,
            lastError = client?.lastError,
            stderrTail = client?.lastStderr.orEmpty(),
            packageSizeBytes = if (bundled) file.length() else null
        )
    }

    fun stopServer(serverId: String) {
        clients[serverId]?.stop()
        activeWorkspacePaths.remove(serverId)
    }

    fun stopAll() {
        clients.values.forEach { it.stop() }
        clients.clear()
        listeners.clear()
        activeWorkspacePaths.clear()
        mirroredWorkspacePaths.clear()
        diagnostics.clearAll()
        originalUriByMirrorUri.clear()
    }
}
