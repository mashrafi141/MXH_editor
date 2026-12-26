# MXH Editors — AI Assistant Setup (BYOK)

The AI assistant uses Bring Your Own Key (BYOK). MXH does not ship a shared API key and does not require an MXH backend server.

1. Open MXH Editors and tap the sparkle/AI button in the top bar.
2. Enter the complete HTTPS Chat Completions endpoint URL.
3. Enter the model ID required by that provider.
4. Paste your own API key and tap **Save & Enable**.
5. Tap **Test API connection**, or enter a coding question and tap **Ask AI**.

## Example OpenAI-compatible endpoints

| Provider | Endpoint |
|---|---|
| OpenAI | `https://api.openai.com/v1/chat/completions` |
| Groq | `https://api.groq.com/openai/v1/chat/completions` |
| OpenRouter | `https://openrouter.ai/api/v1/chat/completions` |
| Gemini OpenAI compatibility | `https://generativelanguage.googleapis.com/v1beta/openai/chat/completions` |

Use the exact model ID shown by your provider. Availability, quotas, pricing, and model names are controlled by the provider.

## Security & Privacy Safeguards

- Requests require an `https://` endpoint and go directly from the device to the configured provider.
- The API key is encrypted with AES/GCM using a key stored in Android Keystore (`mxh_ai_api_key_v1`); only ciphertext is saved in `mxh_ai_settings.xml`.
- `mxh_ai_settings.xml` and `lsp-workspaces/` are excluded from Android cloud backup and device transfer (`backup_rules.xml`, `data_extraction_rules.xml`).
- Error messages redact the configured API key and any `Bearer ...` token before display.
- When no valid key/model/endpoint is saved, AI requests are disabled while local editing and highlighting continue offline.

## Supported Actions

- **Ask AI** & **Explain code**: Read-only Q&A and explanations including the active file as untrusted input.
- **Inline completion**, **Debug & fix**, **Refactor**, **Generate change**: Always produce a local diff preview (`AiDiffPreviewDialog`). Nothing changes until **Apply changes** is pressed, and applied edits are undoable.

## Verification Status

- Automated mock-HTTP verification (`AiAssistantClientTest`, `AiConfigTest`, `AiEditResponseParserTest`, `AiDiffBuilderTest`) passes with 0 failures, covering HTTPS enforcement, disabled state, `ask`, `explain`, all 4 edit tasks, HTTP 401/403, 429, 503, malformed JSON, timeouts, and secret redaction.
- **Live provider calls were not executed** in this environment because no user API key was provided.
