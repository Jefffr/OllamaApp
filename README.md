# OllamaApp

Android client for the Ollama Cloud API — chat, web search, image analysis, and document processing.

## Features

- **Real-time streaming** — responses appear token by token
- **Built-in web search** — the model decides when to search, an agent executes the searches
- **Markdown rendering** — tables, headings, links, code blocks
- **Vision support** — image analysis via compatible models (kimi-k2.6, gemma4, qwen3.5...)
- **Vision fallback** — non-vision models can delegate to a configured vision model
- **Attachments** — images (gallery/camera) and documents (PDF, text)
- **Photo capture** — take a photo directly from the app
- **Model management** — enable/disable, custom context size, recent favorites
- **Auto-generated titles** — conversation title generated after the first response
- **Theme** — light, dark, or system
- **Thinking mode** — compatible with deepseek reasoning models

## Requirements

- Android 9.0 (API 28) or higher
- An [Ollama API key](https://ollama.com/settings/api-keys)

## Installation

Download the latest APK from the [releases page](https://github.com/canalweb/ollamaapp/releases).

## Build

```bash
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
export ANDROID_HOME="$HOME/Library/Android/sdk"

./gradlew assembleDebug
```

The APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.

## Architecture

```
app/src/main/java/org/canalweb/ollamaapp/
├── MainActivity.kt
├── navigation/
│   └── AppNavigation.kt             # Compose NavHost
├── data/
│   ├── agent/
│   │   └── ResearchAgent.kt         # web_search + web_fetch agent
│   ├── api/
│   │   ├── OllamaApiService.kt      # Retrofit interface (chat, models)
│   │   ├── OllamaApiProvider.kt     # OkHttp/Retrofit singleton
│   │   ├── OllamaToolApiProvider.kt # Tool API (web_search, web_fetch)
│   │   └── RetryUtil.kt             # Coroutine-based retry with backoff
│   ├── database/                    # Room (chats, messages, models)
│   ├── storage/
│   │   └── ChatStorage.kt           # Room facade
│   └── store/
│       └── SettingsDataStore.kt     # EncryptedSharedPreferences + DataStore
├── ui/
│   ├── theme/                       # Material3, dynamic colors
│   ├── screens/                     # ChatList, Chat, ModelSelection, Settings...
│   └── viewmodels/
└── utils/
    ├── FileUtils.kt                 # Base64, image resize, PDF/text extraction
    ├── Logger.kt                    # Conditional logging (DEBUG only)
    └── UrlValidator.kt              # Anti-SSRF (blocks private IPs)
```

## Tech Stack

- **Language**: Kotlin
- **UI**: Jetpack Compose + Material3
- **Database**: Room
- **Secure storage**: EncryptedSharedPreferences (AES256-GCM, Android Keystore)
- **HTTP**: Retrofit + OkHttp
- **Markdown**: multiplatform-markdown-renderer (mikepenz)
- **PDF**: pdfbox-android
- **Coroutines**: kotlinx.coroutines (StateFlow, viewModelScope)

## Supported Models

The app automatically detects available models via the Ollama API. Context sizes and capabilities (vision, thinking) are pre-configured for 25+ models including deepseek-v4, kimi-k2, gemma4, qwen3, glm, minimax, ministral, nemotron, gemini, and gpt-oss.

## License

MIT
