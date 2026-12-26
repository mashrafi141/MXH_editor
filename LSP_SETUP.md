# MXH Editors 2.7.0 — APK-bundled Offline LSP

## Android execution constraint

MXH targets API 36. Android 10 (API 29) and newer block ordinary apps from executing binary files extracted into writable app-private storage (W^X). A language server ZIP imported after installation cannot safely be executed from `filesDir`.

The only supported production model in this project is to package each Android-compatible **PIE executable** into `app/src/main/jniLibs/<abi>/`. At runtime, MXH launches it from `ApplicationInfo.nativeLibraryDir`. `android:extractNativeLibs="true"` and `useLegacyPackaging = true` are enabled.

Android's documented restriction: https://developer.android.com/about/versions/10/behavior-changes-10#execute-permission

## App-side LSP implementation (verified via mock stdio process)

- Stdio JSON-RPC framing with UTF-8 `Content-Length`, request correlation, timeouts, stderr drain thread (cleanly silenced on shutdown), and unexpected crash detection (`State.FAILED`, fails all pending futures).
- Full lifecycle: `initialize`, `initialized`, `didOpen`, incremental UTF-16 `didChange` (`textDocumentSync: 2`), `didSave`, `didClose`, `shutdown`, `exit`.
- Features wired in `LspDocumentSession`, `LspToolsPanel`, and `CodeEditorApp`:
  - Completion (including `textEdit.range` and `InsertReplaceEdit` `replace`/`insert` range handling)
  - Hover
  - Go to Definition (`Location` and `LocationLink`) & Go to Declaration
  - References
  - Document Symbols (hierarchical)
  - Document Formatting (applied via undoable editor update)
  - Signature Help, Rename (`WorkspaceEdit`), and Code Actions (client/parser layer)
  - Versioned `publishDiagnostics` (rejects stale versions)
- `LspServersDialog` displays live bundled/running/failed counts, `Build.SUPPORTED_ABIS`, per-server status badges, failure error + stderr tail, Refresh, and Stop controls.
- Verified with `./gradlew :app:testDebugUnitTest --no-daemon`: `LocalLanguageServerProcessTest` (2 tests), `LspFeaturesTest` (11 tests), `LspProtocolTest` (4 tests), `LocalLanguageServerManagerTest` (2 tests) — all passing.

## Production server binaries

**No production language-server executables are bundled in `app/src/main/jniLibs/` in this repository.** The LSP manager therefore accurately reports every server profile as **Not Bundled** until Android PIE binaries are built and packaged.

See [`scripts/README_LSP_PACKAGING.md`](scripts/README_LSP_PACKAGING.md) for reproducible cross-compilation instructions, ABI checks, runtime requirements, and license notes for `clangd`, `gopls`, `rust-analyzer`, `pylsp`, `typescript-language-server`, `jdtls`, and `kotlin-language-server`.

## Scope

Tree-sitter syntax parsing/highlighting remains local and independent of LSP. AI remains BYOK with the user's own HTTPS provider key. GitHub integration and in-app code execution remain excluded.
