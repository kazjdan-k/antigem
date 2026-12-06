# ALBA Migration Plan

**Based on:** Source Code Audit + APK vs Source Comparison  
**Date:** 2026-12-06  
**Branch:** `alba-transformation` (from `standalone`, tagged `pre-alba-baseline`)

---

## Executive Summary

Transform the AntiGem codebase into **ALBA** — an independent application with its own identity, Three.js avatar, ElevenLabs/Whisper voice engine, and MCP client integration — while preserving **100% of AntiGem's original functionality**.

**Core Principle:** ALBA is a **layer on top of AntiGem's core**, not a replacement. The Go bridge, Node.js runtime, Mini-app SDK, MCP services, Browser Automation, Terminal, and Extensions remain untouched. ALBA adds: Avatar UI, Voice Engine, MCP Client, and Branding.

---

## Phase Overview

| Phase | Focus | Duration | Dependencies |
|-------|-------|----------|--------------|
| **A** | Application Identity & Baseline | Week 1 | Android SDK/NDK/Go/JDK |
| **B** | Build & Installation Verification | Week 1-2 | Phase A |
| **C** | Regression Testing (Original AntiGem) | Week 2 | Phase B |
| **D** | ALBA Conversation Interface | Week 2-3 | Phase C |
| **E** | Avatar Integration (Three.js) | Week 3-4 | Phase C |
| **F** | Voice Engine Integration | Week 4-5 | Phase C |
| **G** | MCP Client Integration | Week 5 | Phase C |
| **H** | Full Regression & Performance | Week 5-6 | Phases D-G |

---

## Phase A: Application Identity & Baseline

### Objective
Establish ALBA as a distinct application identity (`ai.alba`) while maintaining the ability to build and test the original AntiGem.

### Prerequisites (Must Complete First)
- [ ] Android SDK (API 37) installed → `ANDROID_HOME`
- [ ] Android NDK installed → `ANDROID_NDK_HOME`
- [ ] Go 1.26.5+ installed
- [ ] JDK 21 (foojay resolver handles this)
- [ ] `local.properties` with `sdk.dir` and `ndk.dir`

### A.1 Git Branch & Baseline
```bash
cd /data/user/0/ai.antigem/files/home/projects/antigem_source
git checkout -b alba-transformation
git tag pre-alba-baseline
```

### A.2 Package Identity Strategy

**Decision:** Use **`ai.alba`** as the final application ID (not `ai.antigem`).

**Rationale:**
- Allows ALBA and AntiGem to coexist on the same device
- Clean separation of data, permissions, and updates
- Avoids signature conflicts (different keystore)

**Impact Analysis — All References to Change:**

| Category | Files to Update | Count (est.) | Risk |
|----------|-----------------|--------------|------|
| **Gradle Config** | `app/build.gradle.kts` (namespace, applicationId) | 2 | 🟢 Low |
| **AndroidManifest** | Package attr, authorities, permissions, task affinities | 50+ | 🟡 Medium |
| **Kotlin Package Declarations** | All `package ai.antigem` → `package ai.alba` | 300+ | 🟡 Medium |
| **Import Statements** | All `import ai.antigem.*` → `import ai.alba.*` | 1000+ | 🟡 Medium |
| **Resources (strings, themes)** | App name, widget labels, service names | 20+ | 🟢 Low |
| **Go Bridge** | `termux-am-build/build.gradle.kts` (TERMUX_PACKAGE_NAME) | 1 | 🟢 Low |
| **Provider Authorities** | `${applicationId}.fileprovider`, `.documents`, etc. | 8 | 🟢 Low |
| **Custom Permissions** | `ai.alba.permission.RUN_COMMAND`, `.API` | 2 | 🟢 Low |
| **Deep Links/Intents** | `ai.antigem.app.*`, `ai.antigem.api.*` actions | 15+ | 🟡 Medium |

**Migration Approach:**
1. Use **Gradle's `applicationId`** for the manifest package (keeps Kotlin package as `ai.antigem` initially)
2. **Rename Kotlin package** in a separate commit after verifying build works
3. **Update all string resources** for ALBA branding
4. **Create new keystore** for `ai.alba` release signing

### A.3 Branding Changes

| Resource | Current | ALBA Value |
|----------|---------|------------|
| `app_name` | "AntiGem" | "ALBA" |
| `anti_term_name` | "AntiTerm" | "ALBA Terminal" |
| `interceptor_name` | "Interceptor" | "ALBA Interceptor" |
| `accessibility_service_name` | "AntiGem Android Automation" | "ALBA Android Automation" |
| Theme name | `Theme.Gemini` | `Theme.ALBA` |
| Launcher icons | Prism mark | New ALBA avatar-based icon |
| Splash screen | Prism animation | ALBA avatar animation |

### A.4 Keystore Generation
```bash
# Generate ALBA release keystore
keytool -genkeypair -v \
  -keystore ../keystore/alba.jks \
  -alias alba \
  -keyalg RSA -keysize 2048 \
  -validity 10000 \
  -storepass $ALBA_KEYSTORE_PASSWORD \
  -keypass $ALBA_KEY_PASSWORD \
  -dname "CN=ALBA, O=ALBA, OU=ALBA"
```

### A.5 Build Configuration Updates

```kotlin
// app/build.gradle.kts additions
android {
    namespace = "ai.alba"  // Changed from ai.antigem
    
    defaultConfig {
        applicationId = "ai.alba"  // Changed from ai.antigem
        // versionCode, versionName from version.json
    }
    
    signingConfigs {
        create("albaRelease") {
            storeFile = file("../keystore/alba.jks")
            storePassword = System.getenv("ALBA_KEYSTORE_PASSWORD")
            keyAlias = "alba"
            keyPassword = System.getenv("ALBA_KEY_PASSWORD")
        }
    }
    
    buildTypes {
        release {
            signingConfig = signingConfigs.getByName("albaRelease")
            // Keep applicationId = "ai.alba"
        }
        debug {
            applicationIdSuffix = ".dev"  // ai.alba.dev
        }
    }
}
```

### A.6 Verification
- [ ] `./gradlew :app:assembleDebug` succeeds
- [ ] APK generated at `app/build/outputs/apk/debug/app-debug.apk`
- [ ] `aapt2 dump badging` shows `package: name='ai.alba.dev'`

---

## Phase B: Build & Installation Verification

### Objective
Verify ALBA builds correctly and installs alongside original AntiGem.

### B.1 Debug Build Test
```bash
./gradlew :app:assembleDebug --no-daemon
./gradlew :app:installDebug
```

**Expected:** ALBA Dev (`ai.alba.dev`) installs next to AntiGem (`ai.antigem`) and AntiGem Dev (`ai.antidev`).

### B.2 Release Build Test
```bash
./gradlew :app:assembleRelease -Pchroot=true
```

**Expected:** Signed APK with `ai.alba` package, ALBA keystore.

### B.3 Coexistence Test
1. Install original AntiGem (from Play Store or APK)
2. Install ALBA Dev (`ai.alba.dev`)
3. Install ALBA Release (`ai.alba`)
4. Verify all three run independently with separate data

### B.4 Build Artifacts Verification
| Artifact | Location | Verification |
|----------|----------|--------------|
| Debug APK | `app/build/outputs/apk/debug/app-debug.apk` | `aapt2 dump badging` → `ai.alba.dev` |
| Release APK | `app/build/outputs/apk/release/app-release.apk` | `aapt2 dump badging` → `ai.alba`, signed with ALBA key |
| Changelog | `app/build/generated/changelog/kotlin/.../GeneratedChangelog.kt` | Contains ALBA version |
| Strings | `app/build/generated/i18n/kotlin/ai/alba/i18n/L.kt` | ALBA strings |

---

## Phase C: Regression Testing (Original AntiGem Functionality)

### Objective
Prove ALBA build preserves 100% of AntiGem's original functionality before adding ALBA features.

### C.1 Test Matrix

| Feature Category | Test Cases | Automation |
|------------------|------------|------------|
| **App Launch** | Cold start, resume, language load | Manual |
| **Main Activity** | Chat list, sidebar, navigation | Manual |
| **Chat System** | New chat, agent selection, streaming, tool cards, approvals | Manual |
| **Terminal** | PTY session, commands, wake lock, Termux packages | Manual |
| **Browser** | Tab management, navigation, automation, screenshots | Manual + MCP |
| **Mini-apps** | Launch, install, permissions, SDK APIs (fs, storage, ui, notify) | Manual |
| **Extensions** | google-flow load, MCP tools (65), custom plugin install | Manual + MCP |
| **Jarvis Voice** | Wake phrase, commands, TTS/STT, tile service | Manual |
| **Network Interceptor** | VPN capture, Netcap engine, network_mcp | Manual |
| **Automation** | Accessibility service, touch injection, screen read | Manual |
| **MCP Servers** | All 11 endpoints respond, tool calls work | Automated |
| **File Operations** | chrome.antigem fs (read/write/list/stat), documents provider | Automated |
| **Background Services** | TermuxService, JarvisService, NetcapVpnService survive | Manual |
| **Notifications** | Chats, actions, scripts widgets update | Manual |
| **Settings** | Themes, agents, accounts, language, appearance | Manual |

### C.2 MCP Automated Regression

```python
# Test script: test_original_antigem_mcp.py
async def test_all_mcp_servers():
    client = ALBAMCPClient(base_url="http://127.0.0.1:8865", device_id="test")
    
    # Test each MCP server
    servers = [
        "browser_skill", "rea", "google-flow",
        "custom_plugin_developer_mcp", "android_automation_mcp",
        "notes_mcp", "jarvis_mcp", "theme_mcp", "language_mcp", "pet_mcp"
    ]
    
    for server in servers:
        tools = await client.list_tools(server)
        assert len(tools) > 0, f"{server} has no tools"
        
        # Test one tool per server
        if server == "google-flow":
            result = await client.call_tool(server, "flow_get_options", {})
            assert "image_models" in str(result)
    
    print("✅ All MCP servers functional")
```

### C.3 Mini-app SDK Test
```html
<!-- Mini-app test page -->
<script type="module">
  await AntiGem.ready;
  // Test fs
  await AntiGem.fs.writeJSON('test.json', {alba: true});
  const data = await AntiGem.fs.readJSON('test.json');
  assert data.alba === true;
  // Test storage
  AntiGem.storage.set('test', 'value');
  assert AntiGem.storage.get('test') === 'value';
  // Test thread
  const result = await AntiGem.thread.run((a,b) => a+b, [1,2]);
  assert result === 3;
  // Test UI
  await AntiGem.ui.toast('Mini-app SDK works!');
</script>
```

### C.4 Success Criteria
- [ ] All C.1 test cases pass
- [ ] C.2 MCP test script passes 100%
- [ ] C.3 Mini-app SDK test passes
- [ ] Zero regressions vs original AntiGem APK behavior

---

## Phase D: ALBA Conversation Interface

### Objective
Build ALBA's main conversation UI (replaces `MainActivity` as default launcher).

### D.1 Architecture

```
ALBAConversationActivity (new launcher)
├── ALBAConversationViewModel
├── MessageList (Compose LazyColumn)
│   ├── UserMessageBubble
│   ├── ALBAMessageBubble (with TTS playback)
│   ├── ToolCallCard
│   └── VoiceMessageBubble (waveform + playback)
├── InputBar
│   ├── TextInput
│   ├── AttachmentButton
│   ├── MicrophoneButton (hold to record)
│   └── SendButton
├── EngineSelector (AntiGem's model picker)
└── ALBAAvatarHost (WebView with Three.js)
```

### D.2 Key Components

| Component | File | Purpose |
|-----------|------|---------|
| `ALBAConversationActivity` | `ALBAConversationActivity.kt` | Main entry, replaces MainActivity as launcher |
| `ALBAConversationViewModel` | `ALBAConversationViewModel.kt` | State, message history, agent communication |
| `MessageList` | `MessageList.kt` | LazyColumn with pagination |
| `InputBar` | `InputBar.kt` | Text + voice input, attachment, send |
| `ALBAAvatarHost` | `ALBAAvatarHost.kt` | WebView wrapper for Three.js avatar |
| `VoiceRecorder` | `VoiceRecorder.kt` | MediaRecorder + waveform visualization |
| `VoicePlayer` | `VoicePlayer.kt` | MediaPlayer + waveform + speed control |

### D.3 MCP Integration for Conversation

```kotlin
// ALBAConversationRepository.kt
class ALBAConversationRepository @Inject constructor(
    private val mcpClient: AlbaMcpClient,
    private val antiGemMcpClient: AntiGemMcpClient  // Original MCP
) {
    suspend fun sendMessage(message: String): Result<Message> {
        // 1. Try ALBA's own agent (future)
        // 2. Fallback to AntiGem's agents via MCP
        return antiGemMcpClient.callTool("custom_plugin_developer_mcp", "agent_chat", mapOf(
            "message" to message,
            "model" to selectedModel
        ))
    }
    
    suspend fun sendVoiceMessage(audioBase64: String): Result<Message> {
        // STT → Text → Agent → TTS
        val text = await albaSttClient.transcribe(audioBase64)
        val response = await sendMessage(text)
        val audio = await albaTtsClient.synthesize(response.text)
        return response.copy(audio = audio)
    }
}
```

### D.4 Verification
- [ ] ALBA Conversation launches as default activity
- [ ] Text messages send/receive via AntiGem MCP
- [ ] Voice messages record → STT → Agent → TTS → Playback
- [ ] Message history persists across app restarts
- [ ] Engine selector works (Claude Code, OpenCode, Antigravity, etc.)
- [ ] Tool cards display correctly (from AntiGem's streaming)

---

## Phase E: Avatar Integration (Three.js)

### Objective
Integrate Three.js avatar with real-time lip-sync in WebView.

### E.1 Avatar Assets Structure

```
app/src/main/assets/alba_avatar/
├── avatar_runtime.html      # Main Three.js runtime
├── avatar_controller.js     # State machine, animation mixer
├── lip_sync_bridge.js       # WebView ↔ Three.js communication
├── expressions/             # Morph target presets
│   ├── neutral.glb
│   ├── speaking.glb
│   ├── listening.glb
│   ├── thinking.glb
│   ├── reading.glb
│   ├── happy.glb
│   ├── sad.glb
│   └── surprised.glb
└── model.glb                # Base avatar model (GLTF)
```

### E.2 Three.js Runtime (`avatar_runtime.html`)

```html
<!DOCTYPE html>
<html>
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1.0">
  <style>
    body { margin: 0; background: transparent; overflow: hidden; }
    canvas { display: block; width: 100%; height: 100%; }
  </style>
</head>
<body>
  <canvas id="canvas"></canvas>
  <script type="module">
    import * as THREE from 'https://cdn.jsdelivr.net/npm/three@0.160.0/build/three.module.js';
    import { GLTFLoader } from 'https://cdn.jsdelivr.net/npm/three@0.160.0/examples/jsm/loaders/GLTFLoader.js';
    import { OrbitControls } from 'https://cdn.jsdelivr.net/npm/three@0.160.0/examples/jsm/controls/OrbitControls.js';
    
    // State machine: IDLE, LISTENING, SPEAKING, THINKING, READING, PAUSED, ERROR
    const AvatarState = { IDLE: 0, LISTENING: 1, SPEAKING: 2, THINKING: 3, READING: 4, PAUSED: 5, ERROR: 6 };
    
    // ... Three.js scene setup, model loading, animation mixer
    
    // Lip-sync bridge
    window.setMouthOpenness = (value) => {
      if (avatarMouth) avatarMouth.morphTargetInfluences[0] = Math.max(0, Math.min(1, value));
    };
    
    window.setExpression = (expressionName) => {
      // Apply morph targets for expressions
    };
    
    window.setState = (state) => {
      // Trigger appropriate animation
    };
  </script>
</body>
</html>
```

### E.3 Kotlin ↔ JavaScript Bridge

```kotlin
// ALBAAvatarHost.kt
class ALBAAvatarHost @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : WebView(context, attrs, defStyleAttr) {
    
    private val jsBridge = object : WebViewCompat.WebMessageListener {
        override fun onPostMessage(view: WebView, message: WebMessage, sourceOrigin: Uri, 
                                   isMainFrame: Boolean, javaScriptReplyProxy: JavaScriptReplyProxy) {
            // Handle messages from Three.js (animation complete, errors)
        }
    }
    
    init {
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.allowFileAccessFromFileURLs = true
        settings.allowUniversalAccessFromFileURLs = true
        
        WebViewCompat.addWebMessageListener(this, "albaAvatar", jsBridge)
        loadUrl("file:///android_asset/alba_avatar/avatar_runtime.html")
    }
    
    fun setMouthOpenness(value: Float) {
        evaluateJavascript("window.setMouthOpenness($value)", null)
    }
    
    fun setExpression(expression: String) {
        evaluateJavascript("window.setExpression('$expression')", null)
    }
    
    fun setState(state: AvatarState) {
        evaluateJavascript("window.setState(${state.ordinal})", null)
    }
    
    fun speak(text: String, timestamps: List<WordTimestamp>) {
        // Drive lip-sync from ElevenLabs word timestamps
        lifecycleScope.launch {
            for (ts in timestamps) {
                val progress = (ts.startTime to ts.endTime).let { (start, end) ->
                    // Animate mouth openness over [start, end]
                }
            }
        }
    }
}
```

### E.4 Lip-Sync with ElevenLabs Timestamps

```kotlin
// ElevenLabsTTS.kt
data class WordTimestamp(
    val word: String,
    val startTime: Double,  // seconds
    val endTime: Double,
    val confidence: Float
)

class ElevenLabsTTS @Inject constructor(
    private val httpClient: OkHttpClient,
    @Named("elevenlabs_api_key") private val apiKey: String
) : TTSEngine {
    
    override suspend fun synthesize(text: String, settings: VoiceSettings): TTSResult {
        val request = Request.Builder()
            .url("https://api.elevenlabs.io/v1/text-to-speech/$voiceId/stream")
            .addHeader("xi-api-key", apiKey)
            .addHeader("Content-Type", "application/json")
            .post(json {
                "text" to text
                "model_id" to "eleven_multilingual_v2"
                "voice_settings" to json {
                    "stability" to settings.stability
                    "similarity_boost" to settings.similarityBoost
                    "style" to settings.style
                    "use_speaker_boost" to true
                }
                "enable_ssml" to false
                "word_timestamps" to true  // CRITICAL for lip-sync
            }.toString())
            .build()
        
        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("ElevenLabs: ${response.code}")
            
            val contentType = response.headers["Content-Type"]
            if (contentType?.contains("multipart/mixed") == true) {
                // Parse multipart: audio part + JSON timestamps part
                return parseMultipartResponse(response.body?.byteStream())
            } else {
                // Fallback: audio only, generate approximate timestamps
                return TTSResult(response.body?.readBytes()!!, generateApproximateTimestamps(text))
            }
        }
    }
    
    private fun parseMultipartResponse(input: InputStream?): TTSResult {
        // Parse multipart/mixed: first part = audio (mp3), second part = JSON { word_timestamps: [...] }
    }
}
```

### E.5 Verification
- [ ] Avatar loads in WebView, renders at 60fps
- [ ] State transitions: IDLE → LISTENING → THINKING → SPEAKING → READING → PAUSED → IDLE
- [ ] Lip-sync matches ElevenLabs audio within 50ms
- [ ] Expressions change naturally (happy, sad, thinking, surprised)
- [ ] Memory stable over 30min conversation
- [ ] Works in background (WebView not paused)

---

## Phase F: Voice Engine Integration

### Objective
Implement ElevenLabs TTS + Whisper STT with pluggable architecture.

### F.1 Audio Architecture

```
VoiceEngine (Interface)
├── TTSEngine (Interface)
│   ├── ElevenLabsTTS (Primary)
│   ├── LocalPiperTTS (Fallback, offline)
│   └── SystemTTS (Emergency)
├── STTEngine (Interface)
│   ├── WhisperAPISTT (Primary)
│   ├── LocalWhisperSTT (Fallback, whisper.cpp via JNI)
│   └── SystemSTT (Emergency)
├── AudioSessionManager
│   ├── ForegroundService (mediaPlayback + microphone)
│   ├── AudioFocus handling
│   ├── Bluetooth/Wired headset routing
│   └── Screen lock playback
├── PlaybackController
│   ├── Play/Pause/Seek/Speed
│   ├── Waveform visualization
│   ├── Sentence highlighting (Read Aloud)
│   └── Interrupt handling
└── VoiceRecorder
    ├── MediaRecorder (Opus/WebM)
    ├── Real-time waveform
    ├── VAD (Voice Activity Detection)
    └── Auto-stop on silence
```

### F.2 Foreground Service for Background Audio

```kotlin
// AlbaVoiceService.kt
class AlbaVoiceService : Service() {
    
    private val notificationManager by lazy { getSystemService(NotificationManager::class.java) }
    private val mediaSession by lazy { MediaSessionCompat(this, "ALBA Voice").apply { setActive(true) } }
    
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val notification = buildForegroundNotification()
        startForeground(VOICE_SERVICE_ID, notification, 
            FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK or FOREGROUND_SERVICE_TYPE_MICROPHONE)
        return START_STICKY
    }
    
    private fun buildForegroundNotification(): Notification {
        return NotificationCompat.Builder(this, VOICE_CHANNEL)
            .setSmallIcon(R.drawable.ic_alba_voice)
            .setContentTitle("ALBA Voice Active")
            .setContentText("Listening / Speaking")
            .setOngoing(true)
            .setForegroundServiceBehavior(FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(NotificationCompat.Action.Builder(
                IconCompat.createWithResource(this, R.drawable.ic_pause),
                "Pause", pausePendingIntent).build())
            .build()
    }
}

// AndroidManifest.xml additions
<service
    android:name=".voice.AlbaVoiceService"
    android:exported="false"
    android:foregroundServiceType="mediaPlayback|microphone" />
```

### F.3 ElevenLabs TTS Implementation

```kotlin
// ElevenLabsTTS.kt
interface TTSEngine {
    suspend fun synthesize(text: String, settings: VoiceSettings): TTSResult
    suspend fun synthesizeStreaming(text: String, settings: VoiceSettings, 
                                    onAudioChunk: (ByteArray) -> Unit,
                                    onTimestamp: (WordTimestamp) -> Unit): TTSResult
}

data class VoiceSettings(
    val voiceId: String = "21m00Tcm4TlvDq8ikWAM", // Rachel
    val stability: Float = 0.5f,
    val similarityBoost: Float = 0.75f,
    val style: Float = 0.2f,
    val language: String = "ar"  // Arabic/Darija/English/French
)

data class TTSResult(
    val audioData: ByteArray,  // MP3/Opus
    val timestamps: List<WordTimestamp>,
    val duration: Double
)
```

### F.3 Whisper STT Implementation

```kotlin
// WhisperSTT.kt
interface STTEngine {
    suspend fun transcribe(audioFile: File, language: String?): TranscriptionResult
    suspend fun transcribeStreaming(audioStream: InputStream, language: String?): Flow<PartialTranscription>
}

class WhisperAPISTT @Inject constructor(
    private val httpClient: OkHttpClient,
    @Named("openai_api_key") private val apiKey: String
) : STTEngine {
    
    override suspend fun transcribe(audioFile: File, language: String?): TranscriptionResult {
        val requestBody = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("file", audioFile.name, 
                RequestBody.create(audioFile.readBytes(), MediaType.parse("audio/webm")))
            .addFormDataPart("model", "whisper-1")
            .addFormDataPart("language", language ?: "ar")
            .addFormDataPart("response_format", "verbose_json")
            .addFormDataPart("timestamp_granularities[]", "word")
            .build()
        
        return httpClient.newCall(Request.Builder()
            .url("https://api.openai.com/v1/audio/transcriptions")
            .addHeader("Authorization", "Bearer $apiKey")
            .post(requestBody)
            .build()).execute().use { response ->
                if (!response.isSuccessful) throw IOException("Whisper: ${response.code}")
                response.body?.string()?.let { JSON.parse(it) as TranscriptionResult }
                    ?: throw IOException("Empty response")
            }
    }
}

// Local fallback (whisper.cpp via JNI)
class LocalWhisperSTT @Inject constructor() : STTEngine {
    external fun whisperTranscribe(audioPath: String, language: String): String
    
    override suspend fun transcribe(audioFile: File, language: String?): TranscriptionResult {
        return withContext(Dispatchers.IO) {
            val json = whisperTranscribe(audioFile.absolutePath, language ?: "ar")
            JSON.parse(json) as TranscriptionResult
        }
    }
    
    companion object {
        init { System.loadLibrary("whisper_jni") }
    }
}
```

### F.4 Verification
- [ ] Foreground service starts/stops correctly
- [ ] Background audio plays with screen locked (30+ min)
- [ ] Background recording works with screen locked
- [ ] ElevenLabs TTS: Arabic, Darija, French, English voices
- [ ] ElevenLabs word timestamps drive lip-sync (<50ms error)
- [ ] Whisper STT: Real-time transcription, word timestamps
- [ ] Local fallback works offline (Piper TTS + whisper.cpp)
- [ ] Audio focus: Ducking, phone calls, headset handling
- [ ] Battery: <5%/hr during active conversation

---

## Phase G: MCP Client Integration

### Objective
Implement Kotlin MCP client for ALBA to communicate with AntiGem's Extension Host.

### G.1 MCP Client Architecture

```kotlin
// AlbaMcpClient.kt
class AlbaMcpClient @Inject constructor(
    private val httpClient: OkHttpClient,
    @Named("alba_device_id") private val deviceId: String,
    @Named("extension_host_url") private val baseUrl: String = "http://127.0.0.1:8865"
) {
    
    private val requestId = AtomicInteger(0)
    private val pendingRequests = ConcurrentHashMap<Int, CompletableDeferred<JsonElement>>()
    
    suspend fun initialize(): Result<InitializeResult> {
        return call("initialize", json {
            "protocolVersion" to "2024-11-05"
            "clientInfo" to json { "name" to "ALBA"; "version" to "1.0.0" }
        })
    }
    
    suspend fun listExtensions(): Result<List<ExtensionInfo>> {
        return httpClient.get("$baseUrl/extensions", headers = headers()).await()
            .body()?.let { JSON.parse(it) as List<ExtensionInfo> }
            ?: Result.failure(IOException("Empty response"))
    }
    
    suspend fun listTools(extensionId: String): Result<List<Tool>> {
        return call("tools/list", extensionId = extensionId)
    }
    
    suspend fun callTool(extensionId: String, toolName: String, arguments: Map<String, Any>): Result<ToolResult> {
        return call("tools/call", extensionId = extensionId, params = json {
            "name" to toolName
            "arguments" to arguments
        })
    }
    
    // High-level AntiGem integrations
    suspend fun readFile(path: String): Result<String> = 
        callTool("alba_test", "test_antigem_fs", mapOf("operation" to "read", "path" to path))
    
    suspend fun writeFile(path: String, data: String): Result<String> =
        callTool("alba_test", "test_antigem_fs", mapOf("operation" to "write", "path" to path, "data" to data))
    
    suspend fun generateImage(prompt: String, settings: ImageSettings): Result<MediaResult> =
        callTool("google-flow", "flow_generate_image", settings.toMap() + mapOf("prompt" to prompt))
    
    suspend fun generateVideo(prompt: String, settings: VideoSettings): Result<MediaResult> =
        callTool("google-flow", "flow_generate_video", settings.toMap() + mapOf("prompt" to prompt))
    
    suspend fun automateBrowser(tabId: Int, action: AutomationAction): Result<AutomationResult> =
        callTool("browser_skill", "browser_automate", action.toMap())
}
```

### G.2 Device ID Management

```kotlin
// DeviceIdProvider.kt
class DeviceIdProvider @Inject constructor(
    private val context: Context
) {
    val deviceId: String by lazy {
        val prefs = context.getSharedPreferences("alba_device", Context.MODE_PRIVATE)
        prefs.getString("device_id") ?: run {
            val id = UUID.randomUUID().toString()
            prefs.edit().putString("device_id", id).apply()
            id
        }
    }
}
```

### G.3 Verification
- [ ] Connects to Extension Host on 127.0.0.1:8865
- [ ] Lists all loaded extensions (google-flow, browser_skill, rea, custom)
- [ ] Executes `chrome.antigem` file operations
- [ ] Executes `google-flow` generate image/video
- [ ] Executes browser automation tools
- [ ] Handles reconnection on Extension Host restart
- [ ] Rate limiting respected (no 429 errors)

---

## Phase H: Full Regression & Performance

### Objective
End-to-end testing of ALBA with all features enabled.

### H.1 Test Scenarios

| Scenario | Duration | Success Criteria |
|----------|----------|------------------|
| **Cold Start → Conversation** | < 3s | Avatar visible, input ready |
| **Text Conversation (10 turns)** | 2 min | All messages render, tool cards work |
| **Voice Conversation (10 turns)** | 3 min | STT/TTS/Lip-sync all work |
| **Read Aloud (long text)** | 5 min | Highlighting, pause/resume/stop work |
| **Live Voice (continuous)** | 10 min | No audio glitches, memory stable |
| **Background Audio (screen off)** | 30 min | Playback continues, controls on lock screen |
| **Background Recording** | 5 min | Recording continues, auto-stops on silence |
| **MCP Tools (20 calls)** | 2 min | All succeed, no timeouts |
| **Mini-app Launch** | < 2s | SDK APIs work |
| **Extension Load** | < 1s | google-flow tools available |
| **Theme Switch** | Instant | Avatar, UI, splash all update |
| **Language Switch** | Instant | STT/TTS language updates |

### H.2 Performance Benchmarks

| Metric | Target | Measurement |
|--------|--------|-------------|
| **App Cold Start** | < 3s | Time to interactive |
| **Avatar Frame Rate** | 60 fps | `adb shell dumpsys gfxinfo` |
| **TTS Latency** | < 800ms | First audio chunk |
| **STT Latency** | < 1.5s | Final transcript |
| **Lip-sync Error** | < 50ms | Visual inspection |
| **Memory (idle)** | < 200 MB | `adb shell dumpsys meminfo` |
| **Memory (active)** | < 400 MB | During conversation |
| **Battery (active)** | < 5%/hr | 1hr conversation test |
| **Battery (background)** | < 1%/hr | Screen off, audio playing |
| **APK Size** | < 50 MB | Release build |

### H.3 Stress Tests

```kotlin
// StressTest.kt
@Test
fun stressTestConcurrentVoiceAndMcp() = runTest {
    val jobs = List(10) { launch {
        repeat(20) {
            albaTtsClient.synthesize("Test message $it")
            albaMcpClient.callTool("google-flow", "flow_get_options", {})
            albaSttClient.transcribe(testAudioFile)
        }
    }}
    jobs.awaitAll()
    // Verify no crashes, memory stable, all calls succeed
}
```

### H.4 Regression Checklist

- [ ] All Phase C tests still pass
- [ ] No new crashes in logcat
- [ ] No ANR (Application Not Responding)
- [ ] No memory leaks (LeakCanary clean)
- [ ] No StrictMode violations
- [ ] ProGuard/R8: Release build works, no missing classes
- [ ] All permissions granted at runtime
- [ ] Foreground service notification dismissable
- [ ] Backup/restore works (Auto Backup)

---

## Keystore & Release Strategy

### Release Keystore (ALBA)
```bash
# Generate once, store securely
keytool -genkeypair -v \
  -keystore keystore/alba.jks \
  -alias alba \
  -keyalg RSA -keysize 2048 \
  -validity 10000 \
  -storepass $ALBA_KEYSTORE_PASSWORD \
  -keypass $ALBA_KEY_PASSWORD \
  -dname "CN=ALBA, O=ALBA, OU=ALBA, L=City, ST=State, C=US"
```

### Build & Sign Release
```bash
# Debug (ai.alba.dev)
./gradlew :app:assembleDebug

# Release (ai.alba) - signed with ALBA keystore
./gradlew :app:assembleRelease \
  -PALBA_KEYSTORE_PASSWORD=$ALBA_KEYSTORE_PASSWORD \
  -PALBA_KEY_PASSWORD=$ALBA_KEY_PASSWORD
```

### Version Strategy
| Build | Version Code | Version Name | Package |
|-------|--------------|--------------|---------|
| Debug | 1540000 + build | 2.0.6-alba.1-dev | `ai.alba.dev` |
| Release | 1540001 | 2.1.0-alba.1 | `ai.alba` |

---

## Risk Register

| Risk | Likelihood | Impact | Mitigation |
|------|------------|--------|------------|
| Package rename breaks build | High | High | Do in staged commits; test after each |
| Keystore loss = no updates | Low | Critical | Backup keystore in 3 locations |
| ElevenLabs API cost overrun | Medium | Medium | Implement caching, local fallback |
| Whisper API latency | Medium | Low | Local whisper.cpp fallback |
| WebView Three.js performance | Medium | High | Test on low-end devices; reduce poly count |
| Foreground service killed | Medium | High | `START_STICKY`, proper notification |
| MCP connection drops | Low | High | Auto-reconnect with exponential backoff |
| Android 14+ foreground restrictions | High | High | Test on API 34+; use proper service types |

---

## Documentation Deliverables

| Document | Location | Updated |
|----------|----------|---------|
| Source Code Audit | `docs/SOURCE_CODE_AUDIT.md` | Phase A |
| APK vs Source Comparison | `docs/APK_SOURCE_COMPARISON.md` | Phase A |
| ALBA Migration Plan | `docs/ALBA_MIGRATION_PLAN.md` | This doc |
| Architecture Decision Records | `docs/adr/` | Per phase |
| API Contracts | `docs/api/` | Phase E, F, G |
| Build & Release Guide | `docs/BUILD_RELEASE.md` | Phase B |

---

## Approval Gates

| Gate | Required Approval | Criteria |
|------|-------------------|----------|
| **Phase A Complete** | Human | Build succeeds, APK installs as `ai.alba.dev` |
| **Phase B Complete** | Human | Release build signed, coexists with AntiGem |
| **Phase C Complete** | Human | 100% regression tests pass |
| **Phase D Complete** | Human | Conversation UI functional, MCP integrated |
| **Phase E Complete** | Human | Avatar renders, lip-sync works |
| **Phase F Complete** | Human | TTS/STT work, background audio works |
| **Phase G Complete** | Human | All MCP tools callable from ALBA |
| **Phase H Complete** | Human | All benchmarks met, stress tests pass |

---

*End of ALBA Migration Plan*