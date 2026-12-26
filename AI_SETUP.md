# MXH Editors — AI Assistant setup

The AI assistant uses Bring Your Own Key (BYOK). MXH does not ship a shared API key and does not require an MXH server.

1. Open MXH Editors and tap the sparkle/AI button in the top bar.
2. Enter the complete Chat Completions endpoint URL.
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

Use the exact model ID shown by your provider. Availability, quotas, pricing, and model names are controlled by the provider and may change.

## Compatibility and privacy

- The client currently implements the OpenAI-compatible `POST /chat/completions` request and `choices[0].message.content` response shape. A provider's proprietary API that uses a different schema will not work until an adapter is added.
- The API key is encrypted using AES-GCM with a key held by Android Keystore; only ciphertext is written to app-private preferences. This reduces casual extraction risk but is not a guarantee against a compromised/rooted device.
- Requests go directly from the device to the provider. There is no MXH-hosted proxy.
- When the user submits a prompt, the current active file's text is included in that request. Do not send confidential code unless the provider's privacy and data-retention terms are acceptable.
- With no saved API key, AI requests are disabled. File editing, highlighting, workspace browsing, and other local editor features remain available offline.

## AI-assisted editing (MXH 2.6.0)

With a configured key, the assistant also offers:

- **Inline completion**: asks for a continuation at the current cursor position and proposes inserting only the generated fragment.
- **Debug & fix**: asks the model for a complete corrected replacement file.
- **Refactor**: asks for a complete refactored replacement file.
- **Generate change**: asks for a complete replacement implementing the user's instruction.

Every edit action creates a local diff preview. The source document is not modified until **Apply changes** is pressed; **Reject** discards the proposal. Applied changes are added to the editor's undo history. AI suggestions are model-generated and must be reviewed and tested by the user; they are not guaranteed to compile or be correct.
