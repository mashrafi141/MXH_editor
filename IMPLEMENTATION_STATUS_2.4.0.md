# MXH Editors 2.4.0 implementation status

## Included in source
- Existing BYOK AI assistant (custom provider base URL, model, API key; disabled without key).
- Offline editor, standalone Open File, language-aware spelling checks and full-file regex fallback highlighting.
- Android Tree-sitter runtime with bundled Python, C, C++, Java, Kotlin, JSON and XML grammars.
- Grammar-backed token styling and syntax-error node styling when the native grammar loads.
- Local stdio JSON-RPC/LSP client: lifecycle, document sync, completion, hover, definition, references, document/workspace symbols, formatting, range formatting, rename, signature help, code actions, semantic tokens, diagnostics notifications and request cancellation.
- App-private server executable path validation and process lifecycle manager.

## Not included / must not be represented as complete
- Tree-sitter incremental edit parsing: current integration reparses the complete document.
- Grammar coverage for JavaScript, TypeScript, Go, Rust, CSS, HTML and other languages not listed above; these continue to use the existing offline highlighter.
- Android-compatible language-server executables. The LSP client is infrastructure only until compatible binaries are packaged and connected to document lifecycle. Desktop language-server distributions are not Android-ready by default.
- End-to-end UI for LSP completion/diagnostics/code actions.
- Code execution and GitHub integration (explicitly excluded by request).

## Validation
- ZIP archive integrity and source-level structural checks: run during packaging.
- Gradle unit tests / APK build: not run successfully in the current environment because Gradle 9.3.1 distribution download failed with DNS resolution error for services.gradle.org.
- Device/native runtime: not verified.
