![Build](https://github.com/YOUR_USERNAME/forge-bridge/actions/workflows/build.yml/badge.svg)
![Release](https://github.com/YOUR_USERNAME/forge-bridge/actions/workflows/release.yml/badge.svg)

# Forge Bridge

A local API gateway for AI coding platforms. Runs on your Android device and exposes a unified HTTP API on `localhost:8745`.

## What This Is

Forge Bridge authenticates with AI providers (OpenAI, Anthropic, ChatGPT, Claude) and serves a local REST API that other apps can use. Think of it as a "universal adapter" for AI services.

**Three authentication tiers:**
- **API Tier** — Official API keys (OpenAI, Anthropic). Stable, limited features.
- **Proxy Tier** — Web session capture (ChatGPT, Claude). Full web features, unofficial.
- **Browser Tier** — Embedded WebView automation (planned). Most reliable for full features.

## Architecture

- **Android App** — Jetpack Compose UI, manages providers
- **Ktor Server** — Embedded HTTP server on `127.0.0.1:8745`
- **Provider Adapters** — Pluggable tiers: Official API, Proxy, Browser
- **Token Vault** — Android Keystore encrypted storage
- **Forge OS AIDL** — Direct IPC for system apps

## Supported Providers

| Provider | Tier | Status | Features |
|----------|------|--------|----------|
| OpenAI | API | ✅ Working | chat, streaming, tools |
| Anthropic | API | ✅ Working | chat, streaming, tools |
| ChatGPT | Proxy | ✅ Working | chat, streaming, file_upload, browsing, memory |
| Claude | Proxy | ✅ Working | chat, streaming, thinking |

## Current Status

This is a **starter scaffold**. It includes:

- ✅ Ktor server with CORS and SSE streaming
- ✅ OpenAI API adapter (API key auth)
- ✅ Anthropic API adapter (API key auth)
- ✅ ChatGPT proxy adapter (session token auth, conversation tracking)
- ✅ Claude proxy adapter (OAuth token auth, API key fallback)
- ✅ WebView auth activity for proxy tier
- ✅ Encrypted token vault (Android Keystore)
- ✅ Room database for provider config
- ✅ Jetpack Compose UI with dark theme
- ✅ Foreground service with notification
- ✅ Hilt dependency injection
- ✅ Forge OS AIDL interface with real implementation
- ✅ Forge OS client example

## API Usage

### List Providers
```bash
curl http://localhost:8745/api/v1/providers
```

### Generate (Streaming)
```bash
curl -N -X POST http://localhost:8745/api/v1/generate \
  -H "Content-Type: application/json" \
  -d '{
    "provider": "openai-api",
    "model": "gpt-4o",
    "messages": [{"role": "user", "content": "Hello"}],
    "stream": true
  }'
```

### Generate with ChatGPT Proxy
```bash
curl -N -X POST http://localhost:8745/api/v1/generate \
  -H "Content-Type: application/json" \
  -d '{
    "provider": "chatgpt-proxy",
    "model": "auto",
    "messages": [{"role": "user", "content": "Hello"}],
    "stream": true
  }'
```

### Generate with Claude Proxy
```bash
curl -N -X POST http://localhost:8745/api/v1/generate \
  -H "Content-Type: application/json" \
  -d '{
    "provider": "claude-proxy",
    "model": "claude-sonnet-4-20250514",
    "messages": [{"role": "user", "content": "Hello"}],
    "stream": true
  }'
```

## Building

```bash
# 1. Open in Android Studio Hedgehog or newer
# 2. Sync Gradle
# 3. Add local.properties with SDK path:
#    sdk.dir=/Users/you/Library/Android/sdk
# 4. Build & run on Android 8.0+ (API 26+)
```

Or command line:
```bash
./gradlew assembleDebug
adb install app/build/outputs/apk/debug/app-debug.apk
```

## ChatGPT Proxy Implementation

Based on reverse engineering research [^187^] [^176^] [^180^]:

1. **WebView login** — User logs into chat.openai.com normally
2. **Cookie extraction** — Captures `__Secure-next-auth.session-token`
3. **Session exchange** — Calls `/api/auth/session` to get JWT access token
4. **Conversation API** — Posts to `/backend-api/conversation` with SSE response
5. **State tracking** — Stores `conversation_id` and `parent_message_id` for context

## Claude Proxy Implementation

Based on claude_max workaround [^38^] and CLIProxyAPI [^199^]:

1. **WebView login** — User logs into claude.ai normally
2. **Cookie extraction** — Captures `sessionKey` or OAuth token
3. **OAuth path** — Uses `sk-ant-oat01-*` token with internal API endpoints
4. **API key fallback** — Falls back to official API if OAuth fails
5. **⚠️ Warning** — Anthropic blocked third-party harness access on April 4, 2026 [^197^]

## Forge OS Integration

Forge OS system apps can bind directly via AIDL:

```kotlin
val client = ForgeOsClient(context)
client.connect()
val providers = client.getProviders()
val response = client.generate("openai-api", "gpt-4o", messages)
```

Or use HTTP:
```kotlin
val serviceIntent = Intent("com.forge.bridge.IForgeBridge")
serviceIntent.setPackage("com.forge.bridge")
bindService(serviceIntent, connection, Context.BIND_AUTO_CREATE)
```

## Security

- Tokens stored in Android Keystore (hardware-backed on modern devices)
- Server binds to `127.0.0.1` only — no external access
- CORS restricted to localhost origins
- No cloud component — everything stays on device
- Forge OS permission is signature-level (system apps only)

## What's Missing (You Need to Add)

- [ ] Gemini OAuth adapter (Google Sign-In)
- [ ] File upload endpoint (`/files/upload`)
- [ ] Browser automation tier (DOM injection fallback)
- [ ] Token refresh scheduler
- [ ] Error handling / retries
- [ ] Usage tracking / rate limits
- [ ] Auto-updater
- [ ] Tests

## License

MIT — Forge OS Project
