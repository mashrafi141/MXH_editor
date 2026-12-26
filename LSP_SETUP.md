# MXH Editors 2.7.0 — APK-bundled offline LSP

## Android execution constraint

MXH targets API 36. Android 10/API 29 and newer block ordinary apps from executing binary files extracted into writable app-private storage (W^X). Therefore a language server ZIP imported after installation cannot safely be executed from `filesDir`. MXH does **not** pretend that such an import works.

The only supported production model in this project is to package each Android-compatible server executable into the APK's read-only native-library directory. The app launches it from `ApplicationInfo.nativeLibraryDir`. This requires an Android PIE executable built for the target ABI; a desktop Linux ELF or an ordinary `.so` shared library is not enough.

Android's documented restriction: https://developer.android.com/about/versions/10/behavior-changes-10#execute-permission

## What the app-side LSP implementation provides

When the corresponding server executable is actually bundled in the APK, MXH:

- Automatically starts the matching local server when a supported document becomes active.
- Uses local stdio JSON-RPC with Content-Length framing, request correlation, timeouts and cancellation.
- Negotiates UTF-16 positions, full-document synchronization, save notifications, workspace folders and configuration.
- Sends `initialize`, `initialized`, `didOpen`, debounced `didChange`, `didSave` and `didClose`.
- Mirrors a bounded SAF workspace into app-private data for local project context and maps mirror file URIs back to original SAF URIs. The mirror excludes common build/VCS/dependency-cache folders, traverses at most 2,000 files, limits each file to 2 MiB and total mirrored content to 64 MiB.
- Requests completion from a server that advertises `completionProvider`; suggestions appear in the editor panel and can be inserted.
- Implements Go to Definition using `textDocument/definition`, supporting both `Location` and `LocationLink` and navigation to mirrored workspace files.
- Receives `textDocument/publishDiagnostics`, rejects stale document versions and displays clickable diagnostics for the active file.
- Also exposes hover, references, document/workspace symbols, formatting, rename, signature help, code actions and semantic-token requests.
- Handles common server-initiated workspace/configuration and dynamic capability registration requests. Server workspace edits are not silently applied.

## APK packaging for server executables

Put Android PIE executables in the matching ABI folder under `app/src/main/jniLibs/`. Each executable must be named exactly as shown in the profile catalog (for example `libclangd.so`). `extractNativeLibs=true` and legacy JNI packaging are enabled so the read-only native-library files are extracted and can be launched.

```text
app/src/main/jniLibs/
├── arm64-v8a/
│   ├── libclangd.so
│   ├── libgopls.so
│   └── librust-analyzer.so
├── armeabi-v7a/
│   └── ...
└── x86_64/
    └── ...
```

These files must be **Android PIE executables**, not shell scripts and not shared libraries that lack an executable entry point. Native dependencies must also be packaged for the same ABI. The app checks that an entry point exists and is executable in the APK native library directory. It cannot turn a desktop binary into an Android executable.

Node-, Python- and JVM-based language servers need their runtimes and launchers too. A Node script or JAR by itself cannot be launched as an LSP process. A server vendor/build must provide a native Android launcher that starts the runtime and serves LSP over stdin/stdout. Non-executable JavaScript/JAR/configuration payloads can be packaged as APK assets, but executable runtime binaries must be APK-bundled native executables. Standard desktop JDT LS, SourceKit-LSP and similar distributions are not automatically Android-compatible.

## Server profile catalog

| Server | Languages | APK entry point | Compatibility notes |
|---|---|---|---|
| clangd | C/C++ | `libclangd.so` | Build for Android ABI |
| pylsp | Python | `libpylsp.so` | Requires embedded Python runtime/launcher |
| TypeScript LS | JS/JSX/TS/TSX | `libtypescript-language-server.so` | Requires embedded Node runtime/launcher |
| JDT LS | Java | `libjdtls.so` | Requires Android-compatible JVM/JDT launcher |
| Kotlin LS | Kotlin | `libkotlin-language-server.so` | Requires Android-compatible JVM/server build |
| gopls | Go | `libgopls.so` | Build for Android ABI and provide Go metadata |
| rust-analyzer | Rust | `librust-analyzer.so` | Build for Android ABI and bundle sysroot |
| HTML LS | HTML | `libhtml-language-server.so` | Requires embedded Node runtime/launcher |
| CSS LS | CSS/SCSS/LESS | `libcss-language-server.so` | Requires embedded Node runtime/launcher |
| JSON LS | JSON/JSONC | `libjson-language-server.so` | Requires embedded Node runtime/launcher |
| LemMinX | XML | `liblemminx.so` | Requires compatible JVM/native launcher |
| Bash LS | Shell | `libbash-language-server.so` | Requires embedded Node runtime/launcher |
| YAML LS | YAML | `libyaml-language-server.so` | Requires embedded Node runtime/launcher |
| Marksman | Markdown | `libmarksman.so` | Build for Android ABI |
| Lua LS | Lua | `liblua-language-server.so` | Build for Android ABI and bundle runtime files |
| PHP LS | PHP | `libphp-language-server.so` | Requires PHP runtime and redistributable server |
| Ruby LS | Ruby | `libruby-language-server.so` | Requires Ruby runtime and server payload |
| Dart analysis server | Dart | `libdart-language-server.so` | Requires Dart SDK adapted for Android |
| sqls | SQL | `libsql-language-server.so` | Build for Android ABI |
| SourceKit-LSP | Swift | `libsourcekit-lsp.so` | Experimental; standard Android toolchain generally unavailable |

## Current package contents

This source package includes the client, editor integration, server profiles, APK native-library lookup, process lifecycle, workspace mirroring and UI. It does **not** include the above production language-server executables. Therefore the LSP manager will correctly report those profiles as not bundled until the actual Android PIE files are added under `jniLibs` and the APK is rebuilt.

This environment has no Android NDK/SDK toolchain or external package network access, so it cannot produce and validate those server executables. Do not mark real completion/definition/diagnostics as device-ready until the relevant binaries are packaged and tested on Android.

## Scope

Tree-sitter syntax parsing/highlighting remains local and independent of LSP. AI remains BYOK and requires the user's own HTTPS provider key. GitHub integration and code execution remain excluded.
