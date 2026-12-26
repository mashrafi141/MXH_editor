# MXH ⌘ Editors (v2.7.0)

Offline-capable Android code editor built with Kotlin and Jetpack Compose (`com.codeeditor.app`, `minSdk = 26`, `targetSdk = 36`, `compileSdk = 36`).

## Features

- **Multi-tab code editor**: SAF workspace tree & standalone file picker, undo/redo stacks per tab, find & replace, word wrap, configurable font size, and HTML/JS/CSS preview.
- **Local Tree-sitter syntax engine**: Bundled AndroidIDE Tree-sitter runtime + 7 grammar AARs (`Python`, `C`, `C++`, `Java`, `Kotlin`, `JSON`, `XML`) across `arm64-v8a`, `armeabi-v7a`, `x86_64`, and `x86`, with incremental UTF-16LE edit coordination and regex fallback (`SyntaxHighlighter`) for all other languages or files exceeding parser limits.
- **AI Assistant (BYOK)**: OpenAI-compatible `POST /chat/completions` client using the user's own HTTPS endpoint, model ID, and API key stored encrypted with Android Keystore AES/GCM. Supports chat, code explanation, inline completion, debug & fix, refactor, and patch generation — all edits open a reviewable diff preview before modifying any file.
- **Offline LSP client & UI**: Complete stdio JSON-RPC client supporting incremental sync (`textDocumentSync: 2`), completion (including `InsertReplaceEdit` ranges), hover, definition (`Location`/`LocationLink`), declaration, references, document symbols, formatting, signature help, rename (`WorkspaceEdit`), code actions, versioned diagnostics, stderr capture, crash detection, and live server status management. No production LSP server binaries are bundled yet — see `scripts/README_LSP_PACKAGING.md`.

## Build & Verification Status

Verified in this environment:
- Debug APK build: `compile_applet` succeeded (`app/build/outputs/apk/debug/app-debug.apk`, 27 MB)
- Unit & Robolectric tests: `./gradlew :app:testDebugUnitTest --no-daemon` — **52 tests, 0 failures, 0 errors, 0 skipped**
- Android Lint: `./gradlew :app:lintDebug --no-daemon` — **0 errors, 68 warnings**

See `IMPLEMENTATION_STATUS.md`, `TREE_SITTER_SETUP.md`, `LSP_SETUP.md`, and `AI_SETUP.md` for detailed capability status and limitations.

## Excluded Scope

- No GitHub integration inside the app
- No in-app code execution
- No remote backend or proxy servers for LSP or AI
