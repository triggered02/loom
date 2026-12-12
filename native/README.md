# Pocket Claude — native Android client

A native Kotlin / Jetpack Compose client for the existing Pocket Claude Rust server.
No WebView, no embedded web assets. It speaks the Axum HTTP + SSE API directly.

```
applicationId  app.pocketclaude
versionCode    3
versionName    0.2.0-native
minSdk         26
targetSdk      36
compileSdk     36
```

## Build

Requirements: JDK 17, Android SDK platform 36 / build-tools 36.0.0, Gradle 8.13
(the wrapper is checked in).

```bash
cd native
./gradlew :app:assembleDebug
```

APK: `native/app/build/outputs/apk/debug/app-debug.apk`

## Connect a phone

The server defaults to `http://127.0.0.1:8787`.

* USB: `adb reverse tcp:8787 tcp:8787`, then connect to `http://127.0.0.1:8787`.
* Wi-Fi: enter the LAN URL printed by the server and either paste the access token
  or enter the 6-digit pair code. The token is persisted in SharedPreferences.

Loopback requests are trusted by the server and do not need a token.

## Structure

```
app/src/main/java/app/pocketclaude/
  MainActivity.kt / PocketClaudeApplication.kt
  data/        Models.kt, ApiClient.kt (OkHttp + org.json + SSE), SseEvent.kt, Prefs.kt
  ui/          AppViewModel.kt, UiState.kt, PocketClaudeApp.kt (navigation/shell)
  ui/theme/    six skins, accent override, Instrument Serif + Inter typography
  ui/components/ Drawer, Composer, MessageView, Markwon renderer, ModelSheet, common UI
  ui/screens/  Connect, Chat, Settings hub, Providers/form, Appearance, Skills,
               Chat & context, Search
```

## API used

`/api/health`, `/api/pair`, `/api/bootstrap`, `/api/conversations` (list/create),
`/api/conversations/{id}` (get/patch/delete), `/api/conversations/{id}/messages`
(SSE), `/api/conversations/{id}/title`, `/api/search`, `/api/providers` (+ test,
models), `/api/skills`, `/api/settings`, `/api/files`.

SSE frames handled: `start`, `delta`, `thinking_delta`, `tool_start`, `tool_end`,
`skill`, `usage`, `context`, `title`, `compacting`, `done`, `error`.

## Fonts

`res/font/instrument_serif.ttf` comes from the Instrument Serif project.
`inter_regular.ttf`, `inter_medium.ttf`, `inter_semibold.ttf` are the static
Inter 4.001 TTFs from the official Inter release. All four verify as TrueType.

## Known limitations

* Not installed or run on a physical device in this environment; the APK was
  compiled and its HTTP/SSE contract was verified with `curl` against the running
  Rust server.
* Voice input / voice mode are placeholders (toast only).
* Assistant Markdown is rendered by Markwon (tables, strikethrough, links). LaTeX
  math is shown as source text, not typeset; inline Markdown images are not loaded
  (uploaded image attachments are loaded with Coil).
* Artifacts, projects, memories and custom-skill authoring are not surfaced yet;
  skills can be toggled and inspected.
* Chat context usage (`context` event) is tracked in state but not displayed.
* LAN connections use the server's HTTP transport; use loopback over USB or a
  trusted network.
