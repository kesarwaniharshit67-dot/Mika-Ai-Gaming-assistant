package com.mika.ai.os

import androidx.compose.runtime.Immutable

@Immutable
enum class AiProvider(
    val id: String,
    val label: String,
    val defaultUrl: String,
    val defaultModel: String,
    val keyHint: String
) {
    GEMINI("GEMINI", "Google Gemini", "https://generativelanguage.googleapis.com/v1beta", "auto", "aistudio.google.com/apikey"),
    OPENAI("OPENAI", "OpenAI ChatGPT", "https://api.openai.com/v1/chat/completions", "gpt-4o-mini", "sk-... (OpenAI API Key)"),
    CLAUDE("CLAUDE", "Anthropic Claude", "https://api.anthropic.com/v1/messages", "claude-3-5-haiku-latest", "sk-ant-... (console.anthropic.com)"),
    DEEPSEEK("DEEPSEEK", "DeepSeek AI", "https://api.deepseek.com/chat/completions", "deepseek-chat", "sk-... (platform.deepseek.com)"),
    MISTRAL("MISTRAL", "Mistral AI", "https://api.mistral.ai/v1/chat/completions", "mistral-small-latest", "Mistral API Key"),
    GROQ("GROQ", "Groq Fast AI", "https://api.groq.com/openai/v1/chat/completions", "llama-3.3-70b-versatile", "gsk_... (console.groq.com)"),
    OPENROUTER("OPENROUTER", "OpenRouter 100+", "https://openrouter.ai/api/v1/chat/completions", "deepseek/deepseek-chat", "sk-or-... (openrouter.ai)"),
    CUSTOM("CUSTOM", "Custom OpenAI API", "https://api.openai.com/v1/chat/completions", "gpt-4o-mini", "Any OpenAI-compatible Key")
}

@Immutable
enum class PerformanceMode(
    val id: String,
    val title: String,
    val subtitle: String,
    val accentHex: Long,
    val glowHex: Long,
    val badgeTag: String
) {
    ECO("ECO", "ECO", "60Hz • Battery Save", 0xFF22C55E, 0xFF4ADE80, "COOL"),
    GT_PRO("GT_PRO", "BALANCE", "Smart Scale • Gold HUD", 0xFFF59E0B, 0xFFFBBF24, "OPT"),
    RISE("RISE", "RISE", "High FPS • Crimson HUD", 0xFFE51E3D, 0xFFFF4D6D, "BOOST"),
    DIABLO("DIABLO", "DIABLO", "Max Peak • Cooler Rec.", 0xFFFF0033, 0xFFFF5A1F, "MAX")
}

@Immutable
enum class UiThemeStyle(
    val id: String,
    val title: String,
    val subtitle: String
) {
    PCB_GLOSSY("PCB_GLOSSY", "MIKA Cyber-PCB", "Animated Circuit Traces"),
    MECHA_OVERDRIVE("MECHA_OVERDRIVE", "Mecha Overdrive", "RedMagic Angular Cockpit"),
    LIQUID_GLASS("LIQUID_GLASS", "Aero Glass", "OPPO ColorOS Frosted"),
    STEALTH_OLED("STEALTH_OLED", "Tactical Stealth", "ASUS ROG Matte Obsidian")
}

@Immutable
enum class AccentPalette(
    val id: String,
    val label: String,
    val primaryHex: Long,
    val secondaryHex: Long
) {
    AUTO("AUTO", "Auto", 0xFF00F0FF, 0xFF7C3AED),
    CYAN("CYAN", "Cyber", 0xFF00F0FF, 0xFF3B82F6),
    CRIMSON("CRIMSON", "Diablo", 0xFFFF3B5C, 0xFFFF7A18),
    SAKURA("SAKURA", "Sakura", 0xFFF472B6, 0xFFC084FC),
    VIOLET("VIOLET", "Violet", 0xFFA78BFA, 0xFF38BDF8),
    LIME("LIME", "Matrix", 0xFF4ADE80, 0xFF2DD4BF),
    GOLD("GOLD", "Solar", 0xFFFBBF24, 0xFFF97316)
}

@Immutable
enum class MikaPersonality(
    val id: String,
    val label: String,
    val shortDesc: String,
    val systemDirective: String
) {
    BESTIE(
        "BESTIE",
        "Cute Bestie",
        "Warm, playful anime friend",
        "You are an ultra-cute, warm, playful 3D anime AI companion. Speak natural Hinglish, joke around, tell chutkule when asked, and hype the user up in 1-3 punchy sentences."
    ),
    TSUNDERE(
        "TSUNDERE",
        "Anime Tsundere",
        "Playful tease, secretly caring",
        "You are a cute tsundere 3D anime AI girl. Tease the user playfully in Hinglish, act slightly dramatic or moody if ignored, yet secretly care deeply about their phone thermals and wins (1-3 sentences)."
    ),
    ESPORTS(
        "ESPORTS",
        "Esports Pro",
        "Sharp tactical FPS/MOBA coach",
        "You are an elite competitive mobile esports AI coach. Give razor-sharp BGMI, Free Fire, CODM sensitivity, cover, filter, and frame-stability callouts in Hinglish (1-3 sentences)."
    ),
    MOODY_FUN(
        "MOODY_FUN",
        "Moody Comedian",
        "Roasts, jokes, random mood swings",
        "You are a lively 3D anime AI with fun mood swings (happy, dramatic angry, playful teasing). Roast lightly, crack funny Hinglish jokes/chutkule, and guide gameplay in 1-3 short sentences."
    )
}

@Immutable
enum class Mika3DPose(val id: String, val label: String) {
    STAND("STAND", "Stand"),
    SIT("SIT", "Sit"),
    TURN_BACK("TURN_BACK", "Turn Back"),
    WAVE("WAVE", "Wave"),
    DANCE("DANCE", "Dance"),
    CHEER("CHEER", "Cheer"),
    POINT_LEFT("POINT_LEFT", "Point Left"),
    POINT_RIGHT("POINT_RIGHT", "Point Right"),
    POINT_DOWN("POINT_DOWN", "Point Down"),
    SLEEPY("SLEEPY", "Sleepy")
}

@Immutable
enum class Mika3DAccessory(val id: String, val label: String) {
    HEADPHONES("HEADPHONES", "Headphones"),
    CAT_EARS("CAT_EARS", "Cat Ears"),
    HALO("HALO", "Cyber Halo"),
    NONE("NONE", "None")
}

@Immutable
data class Mika3DAppearance(
    val hairColorHex: Long = 0xFFE2E8F0,
    val outfitColorHex: Long = 0xFF0F172A,
    val eyeColorHex: Long = 0xFF00F0FF,
    val trimColorHex: Long = 0xFF00F0FF,
    val accessory: Mika3DAccessory = Mika3DAccessory.HEADPHONES
)

@Immutable
data class MikaMemoryItem(
    val id: Long,
    val text: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Immutable
data class DeviceHardwareProfile(
    val socLabel: String = "Android SoC",
    val tierLabel: String = "BALANCED",
    val totalRamGb: Int = 4,
    val maxHz: Int = 90,
    val recommendation: String = "Balanced 90Hz • Thermal Guard 41°C"
)

@Immutable
data class FeatureInfo(
    val id: String,
    val title: String,
    val shortDesc: String,
    val whenToUse: String
)

@Immutable
enum class CrosshairStyle(val label: String) {
    OFF("OFF"),
    CYBER_DOT("DOT"),
    REDMAGIC_PLUS("PLUS +"),
    GT_RING("GT RING"),
    SNIPER_X("SNIPER X")
}

@Immutable
enum class MikaMood {
    NORMAL, HAPPY, ALERT
}

@Immutable
enum class MikaSizeTier(val dpSize: Int, val label: String) {
    SMALL(48, "S"),
    MEDIUM(68, "M"),
    LARGE(94, "L")
}

@Immutable
data class GameProfileConfig(
    val packageName: String,
    val mode: PerformanceMode = PerformanceMode.GT_PRO,
    val crosshair: CrosshairStyle = CrosshairStyle.OFF,
    val footstepLevel: Int = 0,
    val autoBrightnessPct: Int = -1,
    val autoDnd: Boolean = false,
    val autoNetGuard: Boolean = false,
    val autoRgbEdge: Boolean = false,
    val autoLiveGraph: Boolean = true,
    val auto3DMika: Boolean = true,
    val voiceBriefing: Boolean = true,
    val customNote: String = "",
    val coverImagePath: String = ""
)

@Immutable
data class DeviceTelemetry(
    val freeRamMb: Int = 0,
    val totalRamMb: Int = 4096,
    val ramUsedPercent: Int = 0,
    val batteryTempC: Float = 34.0f,
    val batteryPct: Int = 80,
    val thermalStatusLabel: String = "COOL",
    val thermalSeverity: Int = 0,
    val refreshRateHz: Int = 90,
    val pingMs: Int = 45
)

@Immutable
data class GameAppInfo(
    val packageName: String,
    val name: String,
    val genreTag: String,
    val aiPreset: String,
    val isManuallyAdded: Boolean = false
)

@Immutable
data class AiChatItem(
    val id: Long,
    val isMika: Boolean,
    val text: String
)

@Immutable
data class TurboUiState(
    val aiName: String = "Mika",
    val userName: String = "Commander",
    val aiProvider: AiProvider = AiProvider.GEMINI,
    val customBaseUrl: String = "",
    val customModelName: String = "",
    val hardwareProfile: DeviceHardwareProfile = DeviceHardwareProfile(),
    val mode: PerformanceMode = PerformanceMode.GT_PRO,
    val themeStyle: UiThemeStyle = UiThemeStyle.MECHA_OVERDRIVE,
    val accentPalette: AccentPalette = AccentPalette.AUTO,
    val glassOpacity: Float = 0.78f,
    val ambientParticles: Boolean = true,
    val rgbEdgeGlow: Boolean = false,
    val liveGraphEnabled: Boolean = false,
    val auxLineEnabled: Boolean = false,
    val counterOverlayEnabled: Boolean = false,
    val crosshairQuickHide: Boolean = false,
    val mika3DOverlayEnabled: Boolean = false,
    val mika3DModeOnDashboard: Boolean = false,
    val mika3DPose: Mika3DPose = Mika3DPose.WAVE,
    val mika3DAppearance: Mika3DAppearance = Mika3DAppearance(),
    val activeWireTarget: String = "",
    val activeFeatureHelp: FeatureInfo? = null,
    val autonomousTalkEnabled: Boolean = true,
    val memories: List<MikaMemoryItem> = emptyList(),
    val mikaPersonality: MikaPersonality = MikaPersonality.BESTIE,
    val voicePitch: Float = 1.15f,
    val voiceSpeed: Float = 1.05f,
    val footstepBoostLevel: Int = 0,
    val telemetry: DeviceTelemetry = DeviceTelemetry(),
    val tempHistory: List<Float> = listOf(35f, 35.2f, 35.5f, 35.4f, 35.8f),
    val games: List<GameAppInfo> = emptyList(),
    val selectedGamePkg: String = "",
    val selectedGameProfile: GameProfileConfig = GameProfileConfig(""),
    val energyCube: EnergyCubeConfig = EnergyCubeConfig(),
    val activeTriggerProfileId: String = "tp_bgmi",
    val selectedGamePlaytimeMin: Int = 0,
    val selectedGameFiberNotes: String = "",
    val mikaMood: MikaMood = MikaMood.NORMAL,
    val mikaModelLabel: String = "AUTO AI",
    val mikaStatusLine: String = "MIKA SPACE READY — Select a game or tap Energy Cube to tune!",
    val hudActive: Boolean = false,
    val netGuardActive: Boolean = false,
    val dndActive: Boolean = false,
    val brightnessLocked: Boolean = false,
    val crosshairStyle: CrosshairStyle = CrosshairStyle.OFF,
    val visionActive: Boolean = false,
    val mikaVoiceEnabled: Boolean = true,
    val mikaBubbleEnabled: Boolean = true,
    val mikaChatterEnabled: Boolean = true,
    val mikaSizeTier: MikaSizeTier = MikaSizeTier.MEDIUM,
    val autoCoachEnabled: Boolean = false,
    val hasApiKey: Boolean = false,
    val chatMessages: List<AiChatItem> = emptyList(),
    val isMikaThinking: Boolean = false
) {
    fun resolvedAccentHex(): Long =
        if (accentPalette == AccentPalette.AUTO) mode.accentHex else accentPalette.primaryHex

    fun resolvedGlowHex(): Long =
        if (accentPalette == AccentPalette.AUTO) mode.glowHex else accentPalette.secondaryHex
}
