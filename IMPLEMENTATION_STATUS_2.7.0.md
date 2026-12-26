# MXH Editors 2.7.0 implementation status

## Implemented in source

- Local stdio JSON-RPC/LSP client with Content-Length framing, initialize/shutdown, request correlation, timeouts/cancellation, notifications and common server-to-client requests.
- Correct UTF-16 client position negotiation, full document synchronization, save notifications, workspace folder/configuration support and dynamic capability registration.
- Automatic server selection/startup for the active document when a matching executable is packaged in the APK.
- Bounded SAF workspace mirroring and mirror-to-original URI mapping.
- Debounced live completion requests and editor suggestion UI with insertion.
- Go to Definition request, Location/LocationLink parsing and navigation to original SAF files.
- Diagnostics notification parsing, stale-version rejection and clickable diagnostics panel.
- Additional request APIs for hover, references, symbols, formatting, rename, signature help, code actions and semantic tokens.
- Server profile catalog covering C/C++, Python, JS/TS, Java, Kotlin, Go, Rust, HTML/CSS, JSON, XML, Shell, YAML, Markdown, Lua, PHP, Ruby, Dart, SQL and experimental Swift.
- APK native-library directory lookup for server executables; native-library extraction packaging enabled.
- Existing BYOK AI assistant and Tree-sitter integration retained.

## Critical packaging limitation

Android 10+ (and this API-36-targeting app) blocks executing binaries extracted into writable app data. The earlier ZIP-to-filesDir execution approach is invalid and has been removed from the production path. A production LSP executable must be an Android PIE binary packaged inside the APK under `app/src/main/jniLibs/<abi>/` and launched from `ApplicationInfo.nativeLibraryDir`.

**No production language-server binaries/runtimes are included in this source ZIP.** The client/UI side is implemented, but actual live LSP features remain unavailable until compatible binaries are built and packaged. The profile catalog is not evidence that those servers are installed or running. Standard desktop server binaries are not compatible by default.

## Verification performed

- LSP Kotlin source subset compiled with minimal Android/JSON API stubs and the Kotlin coroutines runtime; zero source errors in that subset.
- A host shell mock process was manually launched and exercised via stdio JSON-RPC for initialize, completion and definition.
- Added a Robolectric process integration test for initialize, completion and definition using a test-only executable resolver.
- Added tests for LocationLink, completion snippets, UTF-16 positions and stale diagnostics versions.
- Added tests confirming profiles use APK native-library entry-point names and writable app-data server installation is rejected.
- ZIP integrity check performed after packaging.

## Not verified

- Android Gradle build, APK build/install and device runtime were not run. Gradle distribution download failed because external DNS/network access is unavailable.
- Robolectric/JUnit suite was added but not run in this environment.
- No production Android PIE language server was available to bundle or test on a physical Android device.
