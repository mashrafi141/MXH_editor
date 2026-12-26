# MXH Editors — Verified Implementation Status (2.7.0)

## Summary of Verification (This Environment)

| Check | Result | Notes |
|---|---|---|
| Debug APK build (`compile_applet`) | **Passed** | `app/build/outputs/apk/debug/app-debug.apk` (27 MB) |
| Unit & Robolectric tests (`./gradlew :app:testDebugUnitTest --no-daemon`) | **Passed** | **52 tests, 0 failures, 0 errors, 0 skipped** |
| Android Lint (`./gradlew :app:lintDebug --no-daemon`) | **Passed** | **0 errors, 68 warnings** (down from 69) |
| Merged Tree-sitter native libs | **Verified** | 8 `.so` libs across 4 ABIs (`arm64-v8a`, `armeabi-v7a`, `x86_64`, `x86`) |
| `libmxh_grammars.so` (17 extra CMake grammars) | **Not built here** | `externalNativeBuild` removed from `app/build.gradle.kts` because CMake `FetchContent` timed out (`504 Gateway Time-out`) |
| Bundled offline LSP executables (`jniLibs`) | **None bundled** | No Android PIE binaries present in `app/src/main/jniLibs/` |
| Device / emulator runtime & `androidTest/` | **Not executed** | No emulator or ADB available in this container |
| Live AI provider API requests | **Not executed** | No user API key available; tested via mock OkHttp interceptor |

## Core Editor & Workspace
- Multi-tab editor with SAF workspace browsing and standalone Open File support.
- Fixed async tab-closing/saving race conditions using atomic `_openTabs.update` URI lookups in `CodeEditorViewModel`.
- Releases Tree-sitter sessions on tab close, rename (preserving undo/redo history under the new URI), and `ViewModel.onCleared()`.
- Hardened entry name validation (`WorkspaceManager.isValidEntryName`) and canonical parent-directory boundary checks on `file://` rename fallback.
- Escaped `</script` inside the local WebView JS preview harness (`PreviewDialog`).
- Replaced hardcoded welcome screen version string with `BuildConfig.VERSION_NAME`.

## Tree-sitter
- **Bundled AAR grammars (verified in merged native libs for all 4 ABIs)**: `libandroid-tree-sitter.so`, `libtree-sitter-python.so`, `libtree-sitter-c.so`, `libtree-sitter-cpp.so`, `libtree-sitter-java.so`, `libtree-sitter-kotlin.so`, `libtree-sitter-json.so`, `libtree-sitter-xml.so`.
- **Hardening applied**: Cached `TSNode` reflection `Method` handles; separated `GrammarUnavailableException` so transient errors do not permanently disable working AAR grammars; guarded `NativeGrammarBridge` against `UnsatisfiedLinkError` while preserving JNI symbol signature `getLanguage(String)`.
- **Extra 17 native grammars (`libmxh_grammars.so`)**: Not compiled in this container; those languages cleanly fall back to regex-based `SyntaxHighlighter`.
- **Note on JVM tests**: Android-compiled Bionic `.so` libraries cannot execute inside Linux host JVM Robolectric tests, so live Tree-sitter parsing requires device/emulator verification.

## AI BYOK Assistant
- OpenAI-compatible `POST /chat/completions` client with HTTPS enforcement and Android Keystore AES/GCM encrypted `SharedPreferences` (`mxh_ai_settings`).
- Excluded `mxh_ai_settings.xml` and `lsp-workspaces/` from cloud backup and device transfer (`backup_rules.xml`, `data_extraction_rules.xml`).
- Added injectable `OkHttpClient` for mock HTTP testing, `explain()` helper + **Explain code** quick action, secret redaction in error messages, and user-friendly handling for HTTP 401/403, 429, 5xx, malformed JSON, `SocketTimeoutException`, `UnknownHostException`, and `IOException`.
- Verified via `AiAssistantClientTest`, `AiConfigTest`, `AiEditResponseParserTest`, and `AiDiffBuilderTest`.

## Offline LSP Client & UI
- **Client & protocol (verified via Robolectric + real Python 3 mock stdio LSP server)**:
  - Fixed `LocalLanguageServerProcessTest` (unescaped `$` in raw Kotlin string previously prevented `:app:compileDebugUnitTestKotlin` from compiling) and expanded it with full stdio JSON-RPC lifecycle, incremental UTF-16 changes (including Bengali and emoji), completion (`InsertReplaceEdit`), hover, definition (`LocationLink`), declaration, references, formatting, document symbols, signature help, rename (`WorkspaceEdit`), code actions, versioned diagnostics, stderr capture, and unexpected crash detection (`State.FAILED` + pending request rejection).
  - Wrapped the stderr drain thread in `runCatching` so normal shutdown does not emit uncaught `IOException: Stream closed` stack traces.
  - Added `ServerStatus`, `serverStatuses()`, and `stopServer()` in `LocalLanguageServerManager`.
- **UI**:
  - Updated `LspServersDialog` to show live bundled/running/failed counts, device ABIs, per-server status badges, failure messages/stderr tail, Refresh, and Stop controls.
  - Updated `LspToolsPanel` and `CodeEditorApp` to wire Hover, Format (undoable via `applyAiContent`), References, Symbols, and `editRange`-aware completion insertion.
- **Production server binaries**: None are bundled in `app/src/main/jniLibs/`. See `scripts/README_LSP_PACKAGING.md` for reproducible Android PIE packaging steps.

## Remaining Limitations
- `androidTest/` instrumented tests, device runtime parsing for the 7 bundled Tree-sitter AARs, live AI provider calls, and real Android PIE LSP binaries must be validated on an Android device/emulator with the required toolchains and user API keys.
- `app/build.gradle.kts` still contains unused template Firebase dependencies (harmless warning about missing `google-services.json` during builds).
- Android Lint reports 68 warnings (e.g., `GradleDependency`, `NewerVersionAvailable`, `IconDipSize` on legacy mipmaps, `UseKtx`, `UnusedResources`, `UseTomlInstead`) and 0 errors.
