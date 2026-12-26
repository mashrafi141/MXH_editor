# MXH Editors — current implementation status (2.7.0)

## Existing editor and AI
- Multi-tab editor, standalone Open File workflow, language-aware keyword diagnostics, large-document highlighting improvements and line-number alignment work are retained.
- App name: `MXH ⌘ Editors`.
- BYOK AI Assistant is retained: custom OpenAI-compatible endpoint/model/API key, disabled until configured, encrypted local key storage, inline completion proposals, debug/fix and refactor proposals, and diff preview with Apply/Reject.
- GitHub integration and code execution are intentionally excluded.
- `.github/workflows/android.yml` remains unchanged.

## Tree-sitter
- Android Tree-sitter runtime and grammar registry/native build wiring are retained from 2.5.0.
- Incremental parse-tree reuse and UTF-16/UTF-8 coordinate handling are represented in the current source implementation.
- Actual Android NDK compilation, native loading and device parsing still require build/device verification.

## LSP — app-side integration
- Local stdio JSON-RPC client, LSP lifecycle, request correlation/timeouts, document synchronization, UTF-16 positions, dynamic capability registration and workspace requests.
- Automatic active-document server selection/startup when the matching server executable is bundled in the APK.
- Bounded SAF workspace mirror and mapping from mirrored file URIs to original files.
- Debounced completion requests, completion suggestion UI/insertion, Go to Definition navigation, diagnostics parsing/store/panel.
- Additional request methods: hover, references, symbols, formatting, rename, signature help, code actions and semantic tokens.
- Server profiles for C/C++, Python, JS/TS, Java, Kotlin, Go, Rust, HTML/CSS, JSON, XML, Shell, YAML, Markdown, Lua, PHP, Ruby, Dart, SQL and experimental Swift.

## Critical Android packaging constraint
Android 10/API 29+ blocks ordinary apps from executing binaries extracted into writable app data. MXH targets API 36. Therefore server ZIP import-to-filesDir execution is not used. Production language-server executables must be Android PIE binaries bundled under `app/src/main/jniLibs/<abi>/` and launched from `ApplicationInfo.nativeLibraryDir`.

**No production language-server binaries or their runtimes are included in this ZIP.** The app-side LSP client/UI is implemented, but real LSP features will remain unavailable until Android-compatible server executables are supplied for the target ABI and packaged into the APK. The profile list is not proof of an installed/running server. See `LSP_SETUP.md`.

## Verification performed
- LSP Kotlin source subset compiled with minimal Android/JSON API stubs and Kotlin coroutines; zero errors in that subset.
- A host mock LSP process manually passed initialize, completion and definition stdio JSON-RPC smoke tests.
- Added Robolectric process test, parser tests (LocationLink, snippets, UTF-16 positions, stale diagnostics) and APK-bundling/path checks.
- ZIP integrity check is performed on the final package.

## Not verified
- Full Android Gradle build, APK assembly/install, device runtime, actual Tree-sitter JNI parsing and actual production language-server process are not verified.
- Robolectric/JUnit suite was added but not run here.
- Gradle distribution download is blocked by unavailable external DNS/network in this environment.
