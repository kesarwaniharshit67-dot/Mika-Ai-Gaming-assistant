# MIKA AI — VERSION 1.0 MASTER ARCHITECTURE BLUEPRINT
> **Tagline**: *Your AI. Your Companion. Your World.*
> **Package**: `com.mika.ai.os` | **Platform**: Android 10–15 (Non-Root, Non-Shizuku) | **Stack**: Kotlin 2.x + Jetpack Compose + Native Hardware-Accelerated 3D Rig

## 1. Stack Selection & 3D Rendering Trade-Off Analysis
- **Selected Stack**: Native **Kotlin 2.x + Jetpack Compose (Material 3) + Custom Articulated 3D Canvas Rig (`Mika3DCharacterView`)** + Android `WindowManager` Overlay Services.
- **Why Native over Unity for v1.0**:
  - **Entry-Level 4GB RAM Compatibility**: Embedding Unity (`UnityPlayerActivity`) adds ~40–60MB APK bloat and 150–250MB idle RAM overhead, which causes Android LMK (Low Memory Killer) to terminate floating overlays during BGMI/Free Fire on 4GB RAM devices (e.g., MediaTek Dimensity 700 / UNISOC / Helio).
  - **Native Advantage**: Under ~5MB active overlay footprint, instant cold start, native 360° rotatable articulated rig (blinking, lip-sync, poses: Sit, Turn Back, Stand, Wave, Dance, Cheer, Sleep, Pointing), and a clean `CharacterEngine` boundary ready for optional Filament/GLB upgrades on flagship devices in v2.0.

## 2. Modular Architecture (`com.mika.ai.os`)
| Module | File(s) | Responsibility |
| :--- | :--- | :--- |
| **MikaCore & UI** | `MainActivity.kt`, `PcbFuturisticUi.kt`, `TurboModels.kt` | 3-Column PCB Landscape Cockpit, Wire-Pulse Beams, Glassmorphism |
| **AIProviderManager** | `MikaAiBrain.kt`, `SecurityManager.kt` | Multi-provider adapters (Gemini, OpenAI, Claude, DeepSeek, Mistral, Groq, OpenRouter, Custom), Keystore AES-256-GCM encryption |
| **CharacterEngine** | `Mika3DCharacterView.kt`, `MikaUniverseStore.kt` | 360° articulated 3D rig, Outfit Studio, Personality Studio, idle reactions |
| **MemoryEngine** | `MikaMemoryStore.kt`, `MikaUniverseUi.kt` | Auto `[REMEMBER: ...]` extraction, Chronological Timeline, Conflict Scan, JSON Export/Import |
| **VoiceEngine** | `MikaVoiceRecorder.kt`, `MikaAiBrain.kt` | Universal `AudioRecord` 16kHz WAV + Gemini Native Audio, Android TTS, Voice Settings & Song parser |
| **DeviceProfiler** | `DeviceAutoOptimizer.kt`, `TelemetryMonitor.kt`, `MiniModeManager` | Universal SoC detection, 5-tier adaptive classifier, 4 Render Tiers, 4 Battery Modes |
| **FloatingOverlay & Game** | `GameOverlayService.kt`, `ScreenVisionService.kt`, `NetGuardVpnService.kt` | Dual-Wing Sidebar, Floating 3D Mika, Crosshair, Hunt Mode, Footstep +dB, Net Guard VPN, Live Vision |
| **Mika Universe (13 Modules)** | `MikaUniverseStore.kt`, `MikaUniverseUi.kt`, `FeatureInventory210.kt` | Knowledge, HUD, Widget Studio, Personality, Outfit, Memory Timeline, Smart Routine, Focus Mode, Companion Camera, Cloud Sync, Mini Mode, Developer Mode, Plugin System + 204-Feature Inventory |

## 3. Android Platform Restrictions Matrix (Honest Non-Root Boundaries)
| Capability | Android Non-Root Reality | Mika AI v1.0 Implementation |
| :--- | :--- | :--- |
| **External Game FPS / GPU %** | Blocked without Root/Shizuku (`SurfaceFlinger` / `/sys/class/kgsl`) | Marked honestly as `Unavailable (Non-Root)`; displays real Display Hz, RAM, Thermal & Ping |
| **Hidden Enemy / Wallhack / Floor Audio Radar** | Impossible & violates anti-cheat without memory injection | Strictly prohibited; uses real `LoudnessEnhancer` (+6/+12dB) + authorized `MediaProjection` visible-screen coaching |
| **System Settings (DND / Brightness / Overlay / Camera)** | Requires explicit user grant | Checked via `SecurityManager.auditPermissions()`; never silently modified |
| **API Keys Security** | Client-side keys can be extracted on rooted/compromised devices | Encrypted at rest with `AndroidKeyStore` AES-256-GCM, auto-redacted in logs, excluded from Cloud Sync bundles, supports Custom Backend Proxy URL |

## 4. Storage & Data Schema
- **Encrypted Credentials (`PrefsStore` + `SecurityManager`)**: `ai_api_key` stored as `ENCv1:<base64_iv>:<base64_ciphertext>` via AndroidKeyStore 256-bit AES-GCM key.
- **Persistent JSON Stores**:
  - `MikaMemoryStore`: `[{id, text, ts}]` (bounded + exportable)
  - `KnowledgeEngine`: Saved articles `[{id, q, sum, sources:[{t,s,u}], ts}]`
  - `WidgetStudioStore`: Declarative widgets `[{id, title, type, theme, accent, note, compact}]`
  - `SmartRoutineEngine`: Rules `[{id, name, trig, act, en, last}]` + execution history
  - `FocusModeStore`: Profiles `[{id, name, mins, quiet, pers, note}]` + session counter
  - `PluginRegistry`: Sandboxed manifests `[{id, name, cat, ver, author, perm, desc, en}]`
  - `CloudSyncManager`: Portable `mika_ai_sync_v1` schema (strictly `apiKeysIncluded: false`)

## 5. 204-Feature Inventory & 7-Phase Delivery Status
All **204 distinct features across 25 categories** are embedded directly in `FeatureInventory210.kt` and browsable live inside **Mika Universe → 204+ Features**, with every entry transparently labeled as `IMPLEMENTED`, `PARTIAL`, `REQUIRES_PERMISSION`, `REQUIRES_HARDWARE`, `REQUIRES_API`, or `PLANNED`.
