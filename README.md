# Pocket Claude

**A native Android client for Claude-style chat. Your models, your keys, your machine.**

A native Android app that looks and feels like Claude, but is a shell around **any** provider. The UI is Kotlin + Jetpack Compose — no WebView. The agent core is native Rust. Chats, context, skills, themes, artifacts and provider keys live on your own server.

<p align="center">
  <img src="docs/screenshots/native-chat.png" width="31%" alt="Native chat" />
  <img src="docs/screenshots/native-drawer.png" width="31%" alt="Native recents drawer" />
  <img src="docs/screenshots/native-provider.png" width="31%" alt="Native provider setup" />
</p>

## What it does

- **Native Kotlin/Compose UI** — drawer with recents, serif wordmark, warm graphite palette, thinking rows, skill chips, floating composer, sheets, and motion. No WebView.
- **Any provider** — OpenAI-compatible (OpenAI, OpenRouter, Groq, DeepSeek, Together, vLLM, LM Studio, Ollama), Anthropic Messages, and Google Gemini. Keys stay server-side.
- **Real streaming** — SSE from the Rust core to the UI, with stop, regenerate, token usage, and per-message errors.
- **Context that survives** — token-budgeted windows, automatic summarization or oldest-turn trimming, manual compaction, and a context meter.
- **Auto-invoked skills** — the model sees a skill catalog and calls `use_skill` itself. Ships with Chemistry, Math, Physics, Coding, Writing, Research, plus adaptive **JEE Physics / Math / Chemistry** skills; add your own in Settings.
- **Tools** — calculator, web search, URL reader, memory, current time, and live artifacts.
- **Skins** — Claude Dark, Claude Light, True Black, Midnight, Sepia, Rosewood, plus eight accents, text size, density and bubble style.
- **Artifacts** — HTML/code created by the agent, rendered in a sandboxed viewer, downloadable.
- **Android APK** — native Compose app with file picker, back handling, jump-to-latest, and a native dark theme.
- **Local-first** — one Rust binary, a JSON store, AES-256-GCM-encrypted keys, loopback trust, and pairing for Wi-Fi.

## Stack

| Layer | Choice | Why |
|---|---|---|
| Agent core | **Rust**, Axum, Tokio, reqwest | Fast SSE, low memory, one static binary |
| Android UI | Kotlin + Jetpack Compose | Native rendering, real motion, no WebView |
| Web preview | React 19 + Vite | Optional browser preview of the same API |
| Markdown | react-markdown + remark-gfm + remark-math + KaTeX | Chemistry/math answers render properly |
| Storage | JSON on disk | Zero-dependency backup, easy to inspect |
| Markdown | Markwon | Native assistant message rendering |

The shipped Android app is `native/`. The React app in `src/` is an optional browser preview; the old WebView shell has been removed.

## Motion

Watch the drawer, streaming response, tool chips and live theme switch in the [demo reel](docs/video/pocket-claude-demo.mp4).

## Quick start

Requirements: Node 20+, Rust 1.85+, and (for Android) JDK 17 + Android SDK.

```bash
npm install
npm run build          # UI → dist/
npm run server:build   # Rust → server-rs/target/release/pocket-claude-server
npm start              # serves UI + API on http://127.0.0.1:8787
```

Open <http://127.0.0.1:8787>. The demo model works with no key. Add a real provider in **Settings → Models & providers**.

### Development

```bash
npm run dev
```

This starts Vite on `http://localhost:5173` and the Rust server on `127.0.0.1:8787`. Vite proxies `/api` and `/uploads` to Rust.

## Add a provider

| Provider | Kind | Base URL | Notes |
|---|---|---|---|
| OpenAI | OpenAI-compatible | `https://api.openai.com/v1` | `gpt-4.1`, `gpt-4o`, … |
| OpenRouter | OpenAI-compatible | `https://openrouter.ai/api/v1` | hundreds of models |
| Groq | OpenAI-compatible | `https://api.groq.com/openai/v1` | fast Llama/Qwen |
| DeepSeek | OpenAI-compatible | `https://api.deepseek.com/v1` | `deepseek-chat` |
| Ollama | OpenAI-compatible | `http://127.0.0.1:11434/v1` | no key; server machine only |
| LM Studio | OpenAI-compatible | `http://127.0.0.1:1234/v1` | no key |
| Anthropic | Anthropic | `https://api.anthropic.com` | native Messages API |
| Gemini | Gemini | `https://generativelanguage.googleapis.com` | native Generative Language API |

Use **Fetch models** to populate the list, **Save & test** to verify, then **Set default**. The model chip above the composer switches models per conversation.

> Keys are encrypted at rest with AES-256-GCM. The UI only ever receives a masked hint. They are never logged.

## Skills and tools

Skills are Markdown files in [`skills/`](skills) with frontmatter:

```md
---
name: chemistry
title: Chemistry
description: Equilibrium, stoichiometry, thermodynamics…
triggers: [chemistry, reaction, equilibrium, ksp, pka]
icon: flask
---
Your instructions for the model…
```

The server injects the catalog into the system prompt. When the model decides a skill fits, it calls `use_skill`, receives the instructions as a tool result, and continues. Built-ins can be toggled; custom skills can be created in **Settings → Skills**.

Built-in tools:

- `calculator` — exact evaluation via `meval`
- `web_search` — DuckDuckGo HTML with a Wikipedia fallback
- `fetch_url` — readable text, private-address blocking
- `remember` — durable memory injected into future prompts
- `current_time`
- `create_artifact` — HTML/Markdown/code rendered in the Artifacts tab

## Context handling

- Budget = `contextWindow × contextBudget − maxOutputTokens` (default 68%, clamped).
- **Summarize** mode compacts older turns into a running summary when the window is ~82% full.
- **Trim** mode drops the oldest turns instantly.
- **Compact context** is also available from the chat overflow menu.
- The context meter in that menu shows estimated tokens vs. budget.

## Android

The native APK is built at:

```text
native/app/build/outputs/apk/debug/app-debug.apk
```

### USB (recommended)

```bash
adb reverse tcp:8787 tcp:8787
adb install -r native/app/build/outputs/apk/debug/app-debug.apk
```

Launch **Claude**. It defaults to `http://127.0.0.1:8787`, which the reverse tunnel maps to your machine. No token is needed because the request arrives over loopback.

### Wi-Fi

```bash
HOST=0.0.0.0 npm start
```

The terminal prints a **pair code**. In the app's connect screen, enter the LAN URL (`http://192.168.x.x:8787`) and the 6-digit code. The server returns a token; the app stores it.

### Build the native app

```bash
cd native
./gradlew :app:assembleDebug
```

Kotlin 2.1, Compose BOM, minSdk 26, targetSdk 36. No WebView and no bundled web assets.

## Security model

- Server binds `127.0.0.1` by default. Non-loopback requests require a bearer token.
- Pairing exchanges the printed 6-digit code for the token, rate-limited to 10 attempts / 5 minutes / IP.
- Provider keys are encrypted with a key stored in `data/config.json` (mode `0600`).
- Uploads are random UUID filenames and served read-only; no directory listing.
- `fetch_url` refuses loopback, link-local and private IPs.
- No telemetry, no analytics, no cloud sync.

## Data

```text
data/
  config.json      # access token + encryption key (0600)
  db.json          # chats, providers (encrypted keys), settings, skills, artifacts
  uploads/         # attachments
```

Back up `data/` to back up everything. **Settings → Data & privacy** exports a JSON copy without raw keys and can remove the sample chats or reset the workspace.

## API sketch

| Method | Path | Purpose |
|---|---|---|
| `GET` | `/api/bootstrap` | settings, providers, conversations, skills, projects, artifacts, memory |
| `POST` | `/api/conversations/:id/messages` | SSE chat stream (agent + tools) |
| `POST` | `/api/conversations/:id/compact` | summarize older context |
| `GET/POST/PATCH/DELETE` | `/api/providers…` | provider CRUD, test, models |
| `GET/PATCH` | `/api/skills…` | skill list, toggle, custom CRUD |
| `POST` | `/api/files` | multipart attachment upload |
| `POST` | `/api/pair` | exchange pair code for token |

## Project layout

```text
server-rs/        Rust Axum core (providers, agent, context, tools, store)
src/              React UI
shared/types.ts   API contract shared by UI and docs
skills/           built-in skill Markdown
native/           Kotlin + Jetpack Compose Android app
scripts/          mock provider, screenshot reel
docs/             screenshots / demo video
```

## Limitations

- The demo model is deliberately canned; it exists to exercise the UI, streaming, skills and tools without a key.
- No PDF/OCR ingestion yet (images and text/Markdown/JSON/CSV work).
- Web search depends on DuckDuckGo/Wikipedia availability.
- The APK is debug-signed. For distribution, create a release keystore and sign it.
- This is a personal, unaffiliated clone. “Claude” is a trademark of Anthropic; the UI is an homage, not an official client.
