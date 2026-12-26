# MXH Editors 2.6.0 implementation status

## Implemented in source

### AI assistant (BYOK)
- HTTPS OpenAI-compatible Chat Completions endpoint, model id and user-owned API key configuration.
- AES-GCM encryption with Android Keystore for the stored key.
- API key is required to enable requests; no shared MXH key or MXH proxy.
- Ask/explain workflow.
- Cursor-position inline completion proposal.
- Debug/fix proposal returning a complete replacement file.
- Refactor proposal returning a complete replacement file.
- Requested code-change proposal returning a complete replacement file.
- Structured response parser with fenced-code fallback.
- Line-based diff preview; explicit Apply / Reject.
- Apply is undoable; no source mutation occurs before Apply.

### LSP infrastructure
- Local stdio JSON-RPC framing and request/response correlation.
- Initialize/shutdown, document lifecycle and full-document synchronization.
- Completion, hover, definition, references, symbols, formatting, rename, signature help, code actions and semantic-token request methods.
- Server request replies, timeout/cancellation, stderr capture and process lifecycle management.
- Completion, Location/LocationLink and publishDiagnostics response parsers.
- Thread-safe per-document diagnostics store with stale-version rejection.
- Document mirror/session API for `file://` URIs, since Android SAF documents usually use `content://` URIs.
- Built-in server profiles for clangd, Python LSP Server, TypeScript Language Server, Eclipse JDT LS, Kotlin Language Server, gopls, rust-analyzer, HTML LS and CSS LS.
- LSP manager UI to import/remove a user-supplied Android-compatible server ZIP.
- ZIP importer limits entry count and expanded size and rejects path traversal.

## Not complete / not claimed

- No actual Android-compatible language-server executable/runtime is bundled in this source package. The server profiles are launch definitions only. After a compatible bundle is imported, the local process/session API can start and synchronize a document, but the editor UI does not yet provide a complete interactive autocomplete popup, definition navigation, or diagnostics panel. Therefore **Full real LSP server integration, live autocomplete, Go to Definition navigation and visible full diagnostics are not complete**.
- Server bundles must be built for Android ABI and include required runtimes/libraries. Desktop server packages are not automatically compatible.
- AI actions have source implementation and unit tests, but no live provider request was verified because no user's API key is available.
- AI suggestions are not guaranteed correct; review and test before applying.
- GitHub integration and code execution remain excluded.

## Verification

- Added unit tests for structured AI edit parsing and LSP completion/location/diagnostics parsing.
- Existing LSP framing tests remain.
- GitHub Actions workflow is unchanged.
- ZIP integrity and source-level static checks are performed when packaging.
- Android Gradle tests/build could not run in this environment because Gradle 9.3.1 distribution download failed with `UnknownHostException: services.gradle.org`. No APK/device runtime verification is claimed.
