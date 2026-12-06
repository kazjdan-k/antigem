# Source Code Audit: AntiGem (github.com/antigem/antigem)

**Audit Date:** 2026-12-06  
**Repository:** https://github.com/antigem/antigem  
**Branch:** `standalone` → `alba-transformation`  
**Tag:** `pre-alba-baseline`  
**Version:** 2.0.6 (version_code 154), Beta 2.0.7-beta.4 (version_code 158)

---

## 1. Repository Structure

```
antigem/
├── .github/                    # GitHub Actions workflows
├── app/                        # Main Android application module
│   ├── src/main/
│   │   ├── java/ai/antigem/    # Kotlin source (package: ai.antigem)
│   │   ├── res/                # Resources (strings, themes, drawables, layouts)
│   │   ├── assets/
│   │   │   ├── browser-runtime/    # Node.js Extension Host (extension-host.mjs, etc.)
│   │   │   ├── miniapp-sdk/        # Mini-app SDK (core.js, net.js, idb.js, threads.js, ui.css)
│   │   │   ├── bin/                # Built binaries (agy_ide_bridge.xz, netcap.xz)
│   │   │   └── ...
│   │   └── AndroidManifest.xml
│   ├── build.gradle.kts        # App-level build config
│   └── ...
├── agy_ide_bridge/             # Go bridge (main.go + pkg/)
│   ├── main.go                 # Entry point: IDE Server (1234), AGY Hub (1235)
│   └── pkg/                    # Go packages: agents, handlers, hub, plugins, etc.
├── extensions/                 # Built-in Chrome extensions
│   └── google-flow/            # Google Flow extension (65 MCP tools)
├── extension_docs/             # Extension SDK documentation
├── mini_app_docs/              # Mini-app SDK documentation
├── netcap/                     # Network Interceptor (Go)
├── termux-am/                  # Termux `am` command (submodule)
├── termux-am-build/            # Build config for termux-am
├── scripts/                    # Build & release scripts
├── docs/                       # Documentation (this file)
├── build.gradle.kts            # Root build config (libs.versions.toml)
├── settings.gradle.kts         # Module inclusion
├── gradle.properties           # Gradle settings
├── version.json                # Version info (code 154, name 2.0.6)
├── CHANGELOG.md
├── LICENSE (GPLv3)
└── README.md
```

---

## 2. Android Application Module (`app/`)

### 2.1 Package Identity

| Property | Value | Location |
|----------|-------|----------|
| **Namespace** | `ai.antigem` | `app/build.gradle.kts:159` |
| **Application ID (release)** | `ai.antigem` | `app/build.gradle.kts:163` |
| **Application ID (debug)** | `ai.antidev` | `app/build.gradle.kts:1148` (conditional) |
| **Shared User ID** | `${applicationId}` | `AndroidManifest.xml:3` |
| **Package Name (Java/Kotlin)** | `ai.antigem` | All `package ai.antigem` declarations |

### 2.2 Version Information

| Property | Value | Location |
|----------|-------|----------|
| **Version Code (stable)** | 154 | `version.json`, `app/build.gradle.kts` |
| **Version Name (stable)** | 2.0.6 | `version.json` |
| **Version Code (beta)** | 158 | `version.json` (beta block) |
| **Version Name (beta)** | 2.0.7-beta.4 | `version.json` (beta block) |
| **Min Supported Version Code** | 2 | `version.json` |

### 2.3 Build Configuration

| Property | Value | Location |
|----------|-------|----------|
| **Android Gradle Plugin** | 9.5.1 | `libs.versions.toml` |
| **Kotlin** | 2.3.20 | `libs.versions.toml` |
| **Compile SDK** | 37 | `app/build.gradle.kts` |
| **Min SDK** | 24 | `app/build.gradle.kts` |
| **Target SDK** | 37 | `app/build.gradle.kts` |
| **JDK** | 21 (foojay resolver) | `settings.gradle.kts` |
| **Go Version** | 1.26.5+ | `README.md`, `app/build.gradle.kts` |

---

## 3. Core Components Architecture

### 3.1 Native Bridge (Go) — `agy_ide_bridge/`

**Entry Point:** `main.go`  
**Ports:** IDE Server = 1234, AGY Hub = 1235  
**Key Responsibilities:**
- Starts and supervises all AI agents (Claude Code, OpenCode, Codex, DeepSeek Harness, Antigravity)
- HTTP/JSON-RPC 2.0 server for agent communication
- File operations, git, project management
- MCP proxy for browser, terminal, extensions
- Plugin management (install, update, skills)
- On-device models (LiteRT-LM)
- Checkpoints, agent memory, custom plugins

**Key Packages in `pkg/`:**
- `pkg/handlers` — HTTP handlers for all REST endpoints
- `pkg/hub` — AGY Hub supervisor (starts/stops `agy` binary)
- `pkg/plugins` — Custom plugin & skill management
- `pkg/claude`, `pkg/opencode`, `pkg/codex`, `pkg/dsh` — Agent managers
- `pkg/localllm` — On-device model runtime
- `pkg/checkpoint` — Project checkpoints
- `pkg/memory` — Agent memory
- `pkg/ws` — WebSocket hub for real-time events

**Build Output:** `assets/bin/agy_ide_bridge.xz` (xz-compressed, ~3.8 MB in APK)

---

### 3.2 Node.js Extension Host — `app/src/main/assets/browser-runtime/`

**Entry Point:** `extension-host.mjs`  
**Port:** 8865 (MCP HTTP server)  
**Connects to:** Native Bridge at `http://127.0.0.1:8765` (configurable via `AGY_BRIDGE_URL`)

**Key Files:**
| File | Purpose |
|------|---------|
| `extension-host.mjs` | Main host: loads extensions, runs background workers, MCP server |
| `browser-api.mjs` | Chrome API implementation (tabs, scripting, storage, etc.) |
| `chrome-api.mjs` | Chrome API polyfill for extension workers |
| `chrome-polyfill.mjs` | Polyfill for `chrome.*` APIs |
| `devtools.mjs` | CDP (Chrome DevTools Protocol) connection to WebView |
| `skills.mjs` | Skill system for extensions |

**Architecture:**
- Loads extensions from `~/extensions/` and bundled `assets/browser-extensions/`
- Each extension runs in isolated Node.js VM context (`vm` module)
- Background workers: ES modules or classic scripts
- Content scripts injected via CDP into WebView
- MCP servers per extension at `/mcp?extension=<id>`
- Native `chrome.antigem` API exposed to extensions

---

### 3.3 Kotlin Local Bridge Server — `AndroidLocalBridgeServer.kt`

**Port:** `BuildConfig.BROWSER_MCP_PORT` (default 8765 in built APK)  
**Protocol:** HTTP/JSON-RPC 2.0  
**Endpoints:**
| Path | MCP Server | Purpose |
|------|------------|---------|
| `/browser` | `browser_mcp` | Browser automation (screenshots, DOM, interactions) |
| `/terminal` | `terminal_mcp` | Terminal control (commands, keystrokes, output) |
| `/extension_developer` | `custom_plugin_developer_mcp` | Extension development loop |
| `/google_flow` | `google_flow_mcp` | Google Flow image/video generation |
| `/android` | `android_automation_mcp` | Android automation (accessibility) |
| `/notes` | `notes_mcp` | Notes CRUD |
| `/jarvis` | `jarvis_mcp` | Jarvis voice assistant |
| `/theme` | `theme_mcp` | Theme management |
| `/language` | `language_mcp` | Language/translation |
| `/pet` | `pet_mcp` | Pet system |
| `/mini_app_developer` | `mini_app_developer_mcp` | Mini-app development |
| `/team` | `team_mcp` | Team/agent management |
| `/network` | `network_mcp` | Network interceptor (proxied to Go engine) |

**Authentication:** `X-Device-Id` header (validated via `LocalServerAuth`)

---

### 3.4 Mini-app Runtime — `data/miniapps/`

**Entry Point:** `MiniAppActivity` (WebView host)  
**SDK Injection:** `assets/miniapp-sdk/core.js` → `window.__AG` → `window.AntiGem`

**SDK Files (`assets/miniapp-sdk/`):**
| File | Size | Purpose |
|------|------|---------|
| `core.js` | 25 KB | Transport, theme, `AntiGem.*` API surface |
| `net.js` | 47 KB | `fetch`/`XHR`/`WebSocket` via native OkHttp |
| `idb.js` | 18 KB | IndexedDB (native SQLite) |
| `threads.js` | 6.5 KB | `AntiGem.thread` (OS threads with V8 isolates) |
| `ui.css` | 22 KB | Material 3 UI kit (CSS variables) |
| `worker-core.js` | 8.8 KB | Worker bootstrap |

**AntiGem API Surface (injected into every mini-app page):**
- `AntiGem.fs` — File operations (read, write, list, pick, thumbnails)
- `AntiGem.storage` — Key-value (native, synchronous)
- `AntiGem.ui` — Native dialogs (toast, alert, confirm, prompt, sheet, pickers)
- `AntiGem.device` — Haptic, share, clipboard, open URL, status
- `AntiGem.notify` — Notifications, reminders, channels
- `AntiGem.background` — Background tasks
- `AntiGem.mcp` — Call MCP tools
- `AntiGem.thread` — Off-main-thread computation
- `AntiGem.intent` — Share/receive intents
- `AntiGem.cookies` — Cookie jar
- `AntiGem.nav` — SPA navigation (native screen stack)

**Permissions (declared in mini-app `manifest.json`):**
- `network` (hosts), `localhost` (ports), `storage` (folders), `notifications`, `background`, `clipboard`, `camera`, `microphone`, `mcp` (servers)

---

### 3.5 Browser Automation — `ui/browser/` + `data/remote/`

**Components:**
- `BrowserSessionManager` — Tab management, CDP connection
- `BrowserWebView` — Custom WebView with automation hooks
- `AndroidLocalBridgeServer` → `/browser` MCP endpoint
- `extension-host.mjs` → `chrome.antigem.automation`, `tabs.*`, `scripting.*`

**Capabilities:**
- Tab CRUD (create, update, close, navigate)
- Script injection (`scripting.executeScript`, `insertCSS`)
- DOM inspection, screenshots
- Touch automation (`automation({tap})`)
- File upload to websites (`uploadFiles`)

---

### 3.6 Terminal — `data/local/` + `app/TermuxService`

**Components:**
- `LocalTerminalBridge` — PTY session management
- `TermuxService` (Foreground, `specialUse`) — Background terminal + AI language server
- `termux-am` — Rebuilt `am` command sending intents as `ai.antigem`

---

### 3.7 Jarvis Voice Assistant — `data/jarvis/`

**Components:**
- `JarvisService` (Foreground, `microphone`) — Wake phrase detection, continuous listening
- `JarvisController` — Command parsing, tool execution
- `JarvisVoice` — TTS (system), STT (Android SpeechRecognizer)
- `JarvisTalkActivity` — Invisible activity for voice interaction
- `JarvisTileService` — Quick Settings tile

---

### 3.8 Network Interceptor — `data/netcap/` + `netcap/`

**Android Side:** `NetcapVpnService` (Foreground, `specialUse`, BIND_VPN_SERVICE)  
**Go Engine:** `netcap/` → `assets/bin/netcap.xz`  
**MCP:** `network_mcp` (proxied from Kotlin bridge to Go engine)

---

### 3.9 Extensions System

**Built-in:** `extensions/google-flow` (65 MCP tools)  
**User-installed:** `~/extensions/` (ZIP packages, Manifest V3)  
**Developer MCP:** `extension_developer` — Full create/edit/install/test loop

---

## 4. Resource & Branding Assets

### 4.1 Strings (`res/values/strings.xml`)

| Key | Value |
|-----|-------|
| `app_name` | "AntiGem" |
| `anti_term_name` | "AntiTerm" |
| `interceptor_name` | "Interceptor" |
| `termux_name` | "Termux" |
| `accessibility_service_name` | "AntiGem Android Automation" |

### 4.2 Themes (`res/values/themes.xml`)

- `Theme.Gemini` — Base theme (splash with Prism mark)
- `Theme.AntiGem.FloatingTranslucent` — Floating chat window
- `Theme.AntiGem.MiniApp` — Mini-app theme

### 4.3 Icons

| Density | Files |
|---------|-------|
| anydpi-v26 | `ic_launcher.xml`, `ic_launcher_round.xml` (adaptive) |
| hdpi/xhdpi/xxhdpi/xxxhdpi | `ic_launcher.png`, `ic_launcher_round.png` |
| anydpi-v26 | `ic_termux_launcher.xml`, `ic_termux_launcher_round.xml` |

**Adaptive Icon (`ic_launcher_foreground.xml`):** "Prism" mark — cut gem with crown, base, and light seam

### 4.4 Splash Screen

- `splash_background` → `splash_prism_animated.xml` (animated Prism)
- `splash_wordmark` — "AntiGem" wordmark
- `splash_bg` color, `splash_light_bars` bool

---

## 5. Permissions (AndroidManifest.xml)

### 5.1 Standard Permissions
```
INTERNET, ACCESS_NETWORK_STATE, READ_EXTERNAL_STORAGE, WRITE_EXTERNAL_STORAGE,
MANAGE_EXTERNAL_STORAGE, QUERY_ALL_PACKAGES, RECORD_AUDIO, SYSTEM_ALERT_WINDOW,
WAKE_LOCK, REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, FOREGROUND_SERVICE,
FOREGROUND_SERVICE_SPECIAL_USE, FOREGROUND_SERVICE_MICROPHONE, POST_NOTIFICATIONS,
REQUEST_INSTALL_PACKAGES, REQUEST_DELETE_PACKAGES, VIBRATE, RECEIVE_BOOT_COMPLETED,
SCHEDULE_EXACT_ALARM, CAMERA, WRITE_SECURE_SETTINGS, USE_BIOMETRIC
```

### 5.2 Signature-Level Custom Permissions
```
${applicationId}.permission.RUN_COMMAND (signature)
${applicationId}.permission.API (signature)
```

### 5.3 Foreground Service Types
| Service | Type |
|---------|------|
| `TermuxService` | `specialUse` ("Background terminal and AI language server execution") |
| `JarvisService` | `microphone` |
| `AgyVoiceCallService` | `microphone` |
| `NetcapVpnService` | `specialUse` ("Network Interceptor: captures traffic...") |
| `AdbPairingService` | `specialUse` ("Wireless debugging pairing code entry") |

---

## 6. Providers (AndroidManifest.xml)

| Provider | Authority | Purpose |
|----------|-----------|---------|
| `AntiGemFileProvider` | `${applicationId}.fileprovider` | File sharing |
| `AntiGemDocumentsProvider` | `${applicationId}.documents` | Documents access (MANAGE_DOCUMENTS) |
| `ShizukuProvider` | `${applicationId}.shizuku` | Shizuku binder (INTERACT_ACROSS_USERS_FULL) |
| `VScreenBinderProvider` | `${applicationId}.vscreen` | Virtual screen binder |
| `TelemetryDeckInitProvider` | `${applicationId}.TelemetryDeckInitProvider` | Analytics (removed in build) |
| `InitializationProvider` | `${applicationId}.androidx-startup` | WorkManager init (merged) |

---

## 7. Build System Details

### 7.1 Key Gradle Tasks
| Task | Purpose |
|------|---------|
| `buildAgyIdeBridge` | Compile Go bridge for Android (arm64/amd64) |
| `buildAgyIdeBridgeLinux` | Compile Go bridge for Linux (Ubuntu chroot) |
| `compressAgyIdeBridge` | xz-compress Android bridge |
| `buildNetcap` | Compile Network Interceptor engine |
| `bundleBrowserExtensions` | Copy `extensions/` to build assets |
| `bundleExtensionDocs` | Copy `extension_docs/` to build assets |
| `bundleMiniAppDocs` | Copy `mini_app_docs/` to build assets |
| `generateChangelog` | Generate `GeneratedChangelog.kt` from git history |
| `generateStrings` | Generate `L.kt` (type-safe strings) from `i18n/en.json` |
| `generateSettingsIndex` | Generate search index for Settings |

### 7.2 Variant Configuration
| Variant | Application ID | Features |
|---------|----------------|----------|
| `release` | `ai.antigem` | Production, no chroot by default |
| `debug` | `ai.antidev` | Dev build, installs alongside release |
| `chroot` | `ai.antigem` (or `ai.antidev`) | Includes Ubuntu chroot bridge |
| `x86_64` | `ai.antigem` (debug stays `ai.antigem` temporarily) | Emulator builds |

---

## 8. Critical Dependencies

### 8.1 External (Not in Repo)
| Dependency | Purpose | Version |
|------------|---------|---------|
| Android SDK | Build target | API 37 |
| Android NDK | Go cgo (x86_64) | Latest |
| Go | Bridge compilation | 1.26.5+ |
| JDK | Gradle/Kotlin | 21 (foojay) |
| Termux packages | Runtime (pkg, python, node, git) | — |

### 8.2 Internal (Bundled in APK)
| Asset | Source | Packaged As |
|-------|--------|-------------|
| `agy_ide_bridge` | `agy_ide_bridge/main.go` | `assets/bin/agy_ide_bridge.xz` |
| `agy_ide_bridge_linux` | `agy_ide_bridge/main.go` | `assets/bin/agy_ide_bridge_linux.xz` |
| `netcap` | `netcap/` | `assets/bin/netcap.xz` |
| `am.apk` | `termux-am-build/` | `assets/bin/am.apk` |
| Extension runtime | `assets/browser-runtime/` | Direct in assets |
| Mini-app SDK | `assets/miniapp-sdk/` | Direct in assets |
| Extensions | `extensions/` | `assets/browser-extensions/` |
| Scripts | `scripts/` | `assets/bin/` |

---

## 9. Security & Runtime Architecture

### 9.1 Process Isolation
- **Main Process:** `ai.antigem` (UI, services, providers)
- **Crash Process:** `ai.antigem.crash` (isolated crash screen)
- **Terminal:** `ai.antigem.terminal` (separate task affinity)
- **Interceptor:** `ai.antigem.interceptor` (separate task, PiP support)
- **VScreen:** `ai.antigem.vscreen` (virtual screen)

### 9.2 IPC Boundaries
- **Local Bridge Server:** `127.0.0.1:8765` (HTTP, `X-Device-Id` auth)
- **Extension Host:** `127.0.0.1:8865` (HTTP, `X-Device-Id` auth)
- **AGY Hub:** `127.0.0.1:1235` (JSON-RPC over stdio/HTTP)
- **IDE Server:** `127.0.0.1:1234` (HTTP/WebSocket)

### 9.3 Signature-Level Permissions
- `ai.antigem.permission.RUN_COMMAND` — Termux command execution
- `ai.antigem.permission.API` — Termux:API subsystem
- Only apps signed with same key can use

---

## 10. License

**GPLv3** — See `LICENSE` file. Copyright (C) 2026 Santosh Kurmi.

---

## 11. Audit Summary

| Category | Status | Notes |
|----------|--------|-------|
| **Source Completeness** | ✅ Complete | All modules present, builds from source |
| **Version Match (APK)** | ✅ Verified | version_code 154 / 2.0.6 matches installed APK |
| **Buildability** | ⚠️ Needs SDK/NDK | Requires Android SDK API 37, NDK, Go 1.26.5+, JDK 21 |
| **Package Identity** | 🔴 Hardcoded | `ai.antigem` pervasive; changing requires systematic migration |
| **Architecture** | ✅ Modular | Clear separation: Go bridge, Node runtime, Kotlin app, Mini-apps |
| **Extensibility** | ✅ High | Extensions, mini-apps, MCP, plugins, skills |

---

*End of Source Code Audit*