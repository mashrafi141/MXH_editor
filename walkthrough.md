# Security Summary

We reviewed and strengthened the app's handling of saved credentials, local file names, preview rendering, and error messages:

1. **Backup exclusions for saved credentials and mirrored source files**: Updated `app/src/main/res/xml/backup_rules.xml` and `app/src/main/res/xml/data_extraction_rules.xml` so encrypted AI preferences (`mxh_ai_settings.xml`) and local LSP mirrored workspaces (`lsp-workspaces/`) are excluded from cloud backups and device-to-device transfers.
2. **File and folder name safety checks**: Added `WorkspaceManager.isValidEntryName()` to reject blank names, `.`, `..`, `/`, `\`, and null bytes during file/folder creation and renaming, and added a canonical parent-directory boundary check for the `file://` rename path.
3. **API key redaction and strict HTTPS checks**: `AiAssistantClient` trims and requires `https://` endpoints, a non-blank model, and a non-blank key before saving or sending requests, and scrubs API keys and `Bearer ...` tokens from provider and network error messages.
4. **Local HTML/JS preview escaping**: `PreviewDialog` escapes `</script` (case-insensitive) as `<\/script` when embedding source text inside the local WebView preview page so file contents cannot close the script block prematurely.

## PoC Verification

- **Path traversal & invalid file names**: Verified in `SecurityHardeningTest` (`./gradlew :app:testDebugUnitTest --no-daemon`):
  - `entryNameValidatorRejectsTraversalAndControlCharacters` passed (rejects `""`, `"   "`, `"."`, `".."`, `"../secret.txt"`, `"sub/file.kt"`, `"sub\\file.kt"`, `"file\u0000.kt"`, while allowing normal and Unicode filenames).
  - `fileRenameBlocksPathTraversalOutsideParentDirectory` passed (`renameItem(file, "../escaped.txt")` returned `Result.failure`, leaving the original file intact and creating nothing outside the parent directory).
- **HTTPS enforcement & API key redaction**: Verified in `AiAssistantClientTest` (`./gradlew :app:testDebugUnitTest --no-daemon`):
  - `rejectsHttpEndpointsOnSaveAndChat` passed (both `saveConfig` and `ask` reject `http://` endpoints).
  - `handlesAuthRateLimitServerMalformedJsonAndTimeoutAndRedactsSecret` passed (an HTTP 401 response echoing the API key and `Bearer` token was sanitized to `[REDACTED]` before throwing).
- **Full suite & Lint**: All 52 unit/Robolectric tests passed (0 failures, 0 errors, 0 skipped), and `./gradlew :app:lintDebug --no-daemon` completed with 0 errors and 68 warnings.
