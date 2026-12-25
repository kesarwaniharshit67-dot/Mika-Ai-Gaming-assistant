package com.mika.ai.os

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File
import java.io.FileOutputStream

object PrefsStore {
    private const val PREF_NAME = "mika_ai_v10_prefs"
    private const val KEY_AUTO_OPT = "auto_optimized_once"
    private const val KEY_AI_NAME = "custom_ai_name"
    private const val KEY_USER_NAME = "custom_user_name"
    private const val KEY_AI_PROVIDER = "ai_provider"
    private const val KEY_API_KEY = "ai_api_key"
    private const val KEY_CUSTOM_URL = "ai_custom_url"
    private const val KEY_CUSTOM_MODEL = "ai_custom_model"

    private const val KEY_VOICE = "mika_voice"
    private const val KEY_BUBBLE = "mika_bubble"
    private const val KEY_CHATTER = "mika_chatter"
    private const val KEY_AUTONOMOUS_TALK = "mika_autonomous_talk"
    private const val KEY_MIKA_SIZE = "mika_size"
    private const val KEY_AUTO_COACH = "mika_auto_coach"
    private const val KEY_MODE = "perf_mode"
    private const val KEY_CUSTOM_GAMES = "custom_games"

    private const val KEY_THEME_STYLE = "ui_theme_style"
    private const val KEY_ACCENT_PALETTE = "ui_accent_palette"
    private const val KEY_GLASS_OPACITY = "ui_glass_opacity"
    private const val KEY_AMBIENT_PARTICLES = "ui_ambient_particles"
    private const val KEY_RGB_EDGE = "overlay_rgb_edge"
    private const val KEY_LIVE_GRAPH = "overlay_live_graph"
    private const val KEY_MIKA_3D_OVERLAY = "overlay_mika_3d"
    private const val KEY_MIKA_PERSONALITY = "mika_personality"
    private const val KEY_VOICE_PITCH = "mika_voice_pitch"
    private const val KEY_VOICE_SPEED = "mika_voice_speed"
    private const val KEY_FOOTSTEP_LEVEL = "audio_footstep_level"

    private const val KEY_3D_HAIR = "mika_3d_hair"
    private const val KEY_3D_OUTFIT = "mika_3d_outfit"
    private const val KEY_3D_EYE = "mika_3d_eye"
    private const val KEY_3D_TRIM = "mika_3d_trim"
    private const val KEY_3D_ACCESSORY = "mika_3d_accessory"

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    fun hasAutoOptimizedOnce(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_AUTO_OPT, false)
    fun markAutoOptimizedOnce(ctx: Context) = prefs(ctx).edit().putBoolean(KEY_AUTO_OPT, true).apply()

    fun getAiName(ctx: Context): String = prefs(ctx).getString(KEY_AI_NAME, "Mika")?.ifBlank { "Mika" } ?: "Mika"
    fun setAiName(ctx: Context, name: String) = prefs(ctx).edit().putString(KEY_AI_NAME, name.trim().ifBlank { "Mika" }).apply()

    fun getUserName(ctx: Context): String = prefs(ctx).getString(KEY_USER_NAME, "Commander")?.ifBlank { "Commander" } ?: "Commander"
    fun setUserName(ctx: Context, name: String) = prefs(ctx).edit().putString(KEY_USER_NAME, name.trim().ifBlank { "Commander" }).apply()

    fun getAiProvider(ctx: Context): AiProvider {
        val id = prefs(ctx).getString(KEY_AI_PROVIDER, AiProvider.GEMINI.id)
        return AiProvider.entries.firstOrNull { it.id == id } ?: AiProvider.GEMINI
    }
    fun setAiProvider(ctx: Context, p: AiProvider) = prefs(ctx).edit().putString(KEY_AI_PROVIDER, p.id).apply()

    fun getGeminiApiKey(ctx: Context): String {
        val raw = prefs(ctx).getString(KEY_API_KEY, "").orEmpty()
        return SecurityManager.decryptSecret(raw).filter { !it.isWhitespace() }
    }
    fun setGeminiApiKey(ctx: Context, key: String) {
        val clean = key.filter { !it.isWhitespace() }
        val enc = if (clean.isBlank()) "" else SecurityManager.encryptSecret(clean)
        prefs(ctx).edit().putString(KEY_API_KEY, enc).apply()
    }

    fun getCustomBaseUrl(ctx: Context): String = prefs(ctx).getString(KEY_CUSTOM_URL, "").orEmpty().trim()
    fun setCustomBaseUrl(ctx: Context, url: String) = prefs(ctx).edit().putString(KEY_CUSTOM_URL, url.trim()).apply()

    fun getCustomModelName(ctx: Context): String = prefs(ctx).getString(KEY_CUSTOM_MODEL, "").orEmpty().trim()
    fun setCustomModelName(ctx: Context, model: String) = prefs(ctx).edit().putString(KEY_CUSTOM_MODEL, model.trim()).apply()

    fun isVoiceEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_VOICE, true)
    fun setVoiceEnabled(ctx: Context, enabled: Boolean) = prefs(ctx).edit().putBoolean(KEY_VOICE, enabled).apply()

    fun isBubbleEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_BUBBLE, true)
    fun setBubbleEnabled(ctx: Context, enabled: Boolean) = prefs(ctx).edit().putBoolean(KEY_BUBBLE, enabled).apply()

    fun isChatterEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_CHATTER, true)
    fun setChatterEnabled(ctx: Context, enabled: Boolean) = prefs(ctx).edit().putBoolean(KEY_CHATTER, enabled).apply()

    fun isAutonomousTalkEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_AUTONOMOUS_TALK, true)
    fun setAutonomousTalkEnabled(ctx: Context, enabled: Boolean) = prefs(ctx).edit().putBoolean(KEY_AUTONOMOUS_TALK, enabled).apply()

    fun getMikaSize(ctx: Context): MikaSizeTier {
        val name = prefs(ctx).getString(KEY_MIKA_SIZE, MikaSizeTier.MEDIUM.name)
        return MikaSizeTier.entries.firstOrNull { it.name == name } ?: MikaSizeTier.MEDIUM
    }
    fun setMikaSize(ctx: Context, tier: MikaSizeTier) = prefs(ctx).edit().putString(KEY_MIKA_SIZE, tier.name).apply()

    fun isAutoCoachEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_AUTO_COACH, false)
    fun setAutoCoachEnabled(ctx: Context, enabled: Boolean) = prefs(ctx).edit().putBoolean(KEY_AUTO_COACH, enabled).apply()

    fun getMode(ctx: Context): PerformanceMode {
        val id = prefs(ctx).getString(KEY_MODE, PerformanceMode.GT_PRO.id)
        return PerformanceMode.entries.firstOrNull { it.id == id } ?: PerformanceMode.GT_PRO
    }
    fun setMode(ctx: Context, mode: PerformanceMode) = prefs(ctx).edit().putString(KEY_MODE, mode.id).apply()

    fun getThemeStyle(ctx: Context): UiThemeStyle {
        val id = prefs(ctx).getString(KEY_THEME_STYLE, UiThemeStyle.MECHA_OVERDRIVE.id)
        return UiThemeStyle.entries.firstOrNull { it.id == id } ?: UiThemeStyle.MECHA_OVERDRIVE
    }
    fun setThemeStyle(ctx: Context, style: UiThemeStyle) = prefs(ctx).edit().putString(KEY_THEME_STYLE, style.id).apply()

    fun getAccentPalette(ctx: Context): AccentPalette {
        val id = prefs(ctx).getString(KEY_ACCENT_PALETTE, AccentPalette.AUTO.id)
        return AccentPalette.entries.firstOrNull { it.id == id } ?: AccentPalette.AUTO
    }
    fun setAccentPalette(ctx: Context, palette: AccentPalette) = prefs(ctx).edit().putString(KEY_ACCENT_PALETTE, palette.id).apply()

    fun getGlassOpacity(ctx: Context): Float = prefs(ctx).getFloat(KEY_GLASS_OPACITY, 0.74f).coerceIn(0.45f, 0.95f)
    fun setGlassOpacity(ctx: Context, value: Float) = prefs(ctx).edit().putFloat(KEY_GLASS_OPACITY, value.coerceIn(0.45f, 0.95f)).apply()

    fun isAmbientParticlesEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_AMBIENT_PARTICLES, true)
    fun setAmbientParticlesEnabled(ctx: Context, enabled: Boolean) = prefs(ctx).edit().putBoolean(KEY_AMBIENT_PARTICLES, enabled).apply()

    fun isRgbEdgeGlowEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_RGB_EDGE, false)
    fun setRgbEdgeGlowEnabled(ctx: Context, enabled: Boolean) = prefs(ctx).edit().putBoolean(KEY_RGB_EDGE, enabled).apply()

    fun isLiveGraphEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_LIVE_GRAPH, false)
    fun setLiveGraphEnabled(ctx: Context, enabled: Boolean) = prefs(ctx).edit().putBoolean(KEY_LIVE_GRAPH, enabled).apply()

    fun isMika3DOverlayEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_MIKA_3D_OVERLAY, false)
    fun setMika3DOverlayEnabled(ctx: Context, enabled: Boolean) = prefs(ctx).edit().putBoolean(KEY_MIKA_3D_OVERLAY, enabled).apply()

    fun getMikaPersonality(ctx: Context): MikaPersonality {
        val id = prefs(ctx).getString(KEY_MIKA_PERSONALITY, MikaPersonality.BESTIE.id)
        return MikaPersonality.entries.firstOrNull { it.id == id } ?: MikaPersonality.BESTIE
    }
    fun setMikaPersonality(ctx: Context, personality: MikaPersonality) = prefs(ctx).edit().putString(KEY_MIKA_PERSONALITY, personality.id).apply()

    fun getVoicePitch(ctx: Context): Float = prefs(ctx).getFloat(KEY_VOICE_PITCH, 1.15f).coerceIn(0.75f, 1.45f)
    fun setVoicePitch(ctx: Context, pitch: Float) = prefs(ctx).edit().putFloat(KEY_VOICE_PITCH, pitch.coerceIn(0.75f, 1.45f)).apply()

    fun getVoiceSpeed(ctx: Context): Float = prefs(ctx).getFloat(KEY_VOICE_SPEED, 1.05f).coerceIn(0.75f, 1.40f)
    fun setVoiceSpeed(ctx: Context, speed: Float) = prefs(ctx).edit().putFloat(KEY_VOICE_SPEED, speed.coerceIn(0.75f, 1.40f)).apply()

    fun getFootstepLevel(ctx: Context): Int = prefs(ctx).getInt(KEY_FOOTSTEP_LEVEL, 0).coerceIn(0, 2)
    fun setFootstepLevel(ctx: Context, level: Int) = prefs(ctx).edit().putInt(KEY_FOOTSTEP_LEVEL, level.coerceIn(0, 2)).apply()

    fun getResolvedAccentHex(ctx: Context): Long {
        val palette = getAccentPalette(ctx)
        return if (palette == AccentPalette.AUTO) getMode(ctx).accentHex else palette.primaryHex
    }

    fun getMika3DAppearance(ctx: Context): Mika3DAppearance {
        val p = prefs(ctx)
        val accId = p.getString(KEY_3D_ACCESSORY, Mika3DAccessory.HEADPHONES.id)
        val acc = Mika3DAccessory.entries.firstOrNull { it.id == accId } ?: Mika3DAccessory.HEADPHONES
        return Mika3DAppearance(
            hairColorHex = p.getLong(KEY_3D_HAIR, 0xFFE2E8F0),
            outfitColorHex = p.getLong(KEY_3D_OUTFIT, 0xFF0F172A),
            eyeColorHex = p.getLong(KEY_3D_EYE, 0xFF00F0FF),
            trimColorHex = p.getLong(KEY_3D_TRIM, 0xFF00F0FF),
            accessory = acc
        )
    }

    fun saveMika3DAppearance(ctx: Context, app: Mika3DAppearance) {
        prefs(ctx).edit()
            .putLong(KEY_3D_HAIR, app.hairColorHex)
            .putLong(KEY_3D_OUTFIT, app.outfitColorHex)
            .putLong(KEY_3D_EYE, app.eyeColorHex)
            .putLong(KEY_3D_TRIM, app.trimColorHex)
            .putString(KEY_3D_ACCESSORY, app.accessory.id)
            .apply()
    }

    fun getCustomGames(ctx: Context): Set<String> =
        prefs(ctx).getStringSet(KEY_CUSTOM_GAMES, emptySet())?.toSet() ?: emptySet()

    fun addCustomGame(ctx: Context, pkg: String) {
        val updated = getCustomGames(ctx).toMutableSet()
        updated.add(pkg)
        prefs(ctx).edit().putStringSet(KEY_CUSTOM_GAMES, updated).apply()
    }

    fun getGameProfile(ctx: Context, pkg: String): GameProfileConfig {
        if (pkg.isBlank()) return GameProfileConfig("")
        val p = prefs(ctx)
        val modeId = p.getString("gp_mode_$pkg", getMode(ctx).id)
        val mode = PerformanceMode.entries.firstOrNull { it.id == modeId } ?: getMode(ctx)
        val chName = p.getString("gp_ch_$pkg", CrosshairStyle.OFF.name)
        val ch = CrosshairStyle.entries.firstOrNull { it.name == chName } ?: CrosshairStyle.OFF
        return GameProfileConfig(
            packageName = pkg,
            mode = mode,
            crosshair = ch,
            footstepLevel = p.getInt("gp_foot_$pkg", 0).coerceIn(0, 2),
            autoBrightnessPct = p.getInt("gp_bright_$pkg", -1),
            autoDnd = p.getBoolean("gp_dnd_$pkg", false),
            autoNetGuard = p.getBoolean("gp_netg_$pkg", false),
            autoRgbEdge = p.getBoolean("gp_rgb_$pkg", false),
            autoLiveGraph = p.getBoolean("gp_graph_$pkg", true),
            auto3DMika = p.getBoolean("gp_mika3d_$pkg", true),
            voiceBriefing = p.getBoolean("gp_brief_$pkg", true),
            customNote = p.getString("gp_note_$pkg", "") ?: "",
            coverImagePath = p.getString("gp_cover_$pkg", "") ?: ""
        )
    }

    fun saveGameProfile(ctx: Context, profile: GameProfileConfig) {
        if (profile.packageName.isBlank()) return
        val pkg = profile.packageName
        prefs(ctx).edit()
            .putString("gp_mode_$pkg", profile.mode.id)
            .putString("gp_ch_$pkg", profile.crosshair.name)
            .putInt("gp_foot_$pkg", profile.footstepLevel.coerceIn(0, 2))
            .putInt("gp_bright_$pkg", profile.autoBrightnessPct)
            .putBoolean("gp_dnd_$pkg", profile.autoDnd)
            .putBoolean("gp_netg_$pkg", profile.autoNetGuard)
            .putBoolean("gp_rgb_$pkg", profile.autoRgbEdge)
            .putBoolean("gp_graph_$pkg", profile.autoLiveGraph)
            .putBoolean("gp_mika3d_$pkg", profile.auto3DMika)
            .putBoolean("gp_brief_$pkg", profile.voiceBriefing)
            .putString("gp_note_$pkg", profile.customNote.trim())
            .putString("gp_cover_$pkg", profile.coverImagePath)
            .apply()
    }

    fun saveGameCoverFromUri(ctx: Context, pkg: String, uri: Uri): String? {
        if (pkg.isBlank()) return null
        return runCatching {
            val dir = File(ctx.filesDir, "game_covers").apply { mkdirs() }
            val safeName = pkg.replace(Regex("[^a-zA-Z0-9._-]"), "_") + ".jpg"
            val outFile = File(dir, safeName)
            val stream = ctx.contentResolver.openInputStream(uri) ?: return null
            val rawBmp = stream.use { BitmapFactory.decodeStream(it) } ?: return null
            val maxDim = 960
            val scaled = if (rawBmp.width > maxDim || rawBmp.height > maxDim) {
                val ratio = minOf(maxDim.toFloat() / rawBmp.width, maxDim.toFloat() / rawBmp.height)
                Bitmap.createScaledBitmap(rawBmp, (rawBmp.width * ratio).toInt().coerceAtLeast(1), (rawBmp.height * ratio).toInt().coerceAtLeast(1), true)
            } else rawBmp
            FileOutputStream(outFile).use { fos -> scaled.compress(Bitmap.CompressFormat.JPEG, 85, fos) }
            if (scaled !== rawBmp) scaled.recycle()
            rawBmp.recycle()
            val prof = getGameProfile(ctx, pkg).copy(coverImagePath = outFile.absolutePath)
            saveGameProfile(ctx, prof)
            outFile.absolutePath
        }.getOrNull()
    }

    fun clearGameCover(ctx: Context, pkg: String) {
        if (pkg.isBlank()) return
        val prof = getGameProfile(ctx, pkg)
        if (prof.coverImagePath.isNotBlank()) runCatching { File(prof.coverImagePath).delete() }
        saveGameProfile(ctx, prof.copy(coverImagePath = ""))
    }

    // === REDMAGIC ENERGY CUBE 4.0 & OVERLAY PLUGIN PERSISTENCE ===
    fun getEnergyCube(ctx: Context): EnergyCubeConfig {
        val p = prefs(ctx)
        val samplingId = p.getString("ec_sampling", TouchSamplingMode.HIGH.id)
        val edgeId = p.getString("ec_edge", EdgeProtectionLevel.MEDIUM.id)
        val gpuId = p.getString("ec_gpu", GpuPreset.STANDARD.id)
        return EnergyCubeConfig(
            touchSampling = TouchSamplingMode.entries.firstOrNull { it.id == samplingId } ?: TouchSamplingMode.HIGH,
            touchSensitivity = p.getInt("ec_sens", 0),
            touchSmoothness = p.getInt("ec_smooth", 0),
            touchStabilization = p.getInt("ec_stab", 0),
            edgeProtection = EdgeProtectionLevel.entries.firstOrNull { it.id == edgeId } ?: EdgeProtectionLevel.MEDIUM,
            gpuPreset = GpuPreset.entries.firstOrNull { it.id == gpuId } ?: GpuPreset.STANDARD,
            msaaLevel = p.getInt("ec_msaa", 2),
            afLevel = p.getInt("ec_af", 4),
            autoVrs = p.getBoolean("ec_vrs", true),
            targetRefreshHz = p.getInt("ec_hz", 90),
            chargeBypassAlert = p.getBoolean("ec_bypass_alert", true),
            chargeLimitPct = p.getInt("ec_charge_limit", 80),
            wellbeingBreakReminder = p.getBoolean("ec_break_rem", true),
            wifiLowLatencyHint = p.getBoolean("ec_wifi_ll", true),
            netChangeGuard = p.getBoolean("ec_net_guard", true),
            antiMistouchSecondaryExit = p.getBoolean("ec_am_exit", true),
            antiMistouchNoStatusBar = p.getBoolean("ec_am_bar", true),
            antiMistouchNoThreeFinger = p.getBoolean("ec_am_3f", false),
            infoPillEnabled = p.getBoolean("ec_info_pill", true),
            auxiliaryLineEnabled = p.getBoolean("ec_aux_line", false),
            counterOverlayEnabled = p.getBoolean("ec_counter", false),
            crosshairQuickHide = p.getBoolean("ec_ch_hide", false),
            enhancedColorMode = p.getBoolean("ec_enh_color", false)
        ).clamped()
    }

    fun saveEnergyCube(ctx: Context, cfg: EnergyCubeConfig) {
        val c = cfg.clamped()
        prefs(ctx).edit()
            .putString("ec_sampling", c.touchSampling.id)
            .putInt("ec_sens", c.touchSensitivity)
            .putInt("ec_smooth", c.touchSmoothness)
            .putInt("ec_stab", c.touchStabilization)
            .putString("ec_edge", c.edgeProtection.id)
            .putString("ec_gpu", c.gpuPreset.id)
            .putInt("ec_msaa", c.msaaLevel)
            .putInt("ec_af", c.afLevel)
            .putBoolean("ec_vrs", c.autoVrs)
            .putInt("ec_hz", c.targetRefreshHz)
            .putBoolean("ec_bypass_alert", c.chargeBypassAlert)
            .putInt("ec_charge_limit", c.chargeLimitPct)
            .putBoolean("ec_break_rem", c.wellbeingBreakReminder)
            .putBoolean("ec_wifi_ll", c.wifiLowLatencyHint)
            .putBoolean("ec_net_guard", c.netChangeGuard)
            .putBoolean("ec_am_exit", c.antiMistouchSecondaryExit)
            .putBoolean("ec_am_bar", c.antiMistouchNoStatusBar)
            .putBoolean("ec_am_3f", c.antiMistouchNoThreeFinger)
            .putBoolean("ec_info_pill", c.infoPillEnabled)
            .putBoolean("ec_aux_line", c.auxiliaryLineEnabled)
            .putBoolean("ec_counter", c.counterOverlayEnabled)
            .putBoolean("ec_ch_hide", c.crosshairQuickHide)
            .putBoolean("ec_enh_color", c.enhancedColorMode)
            .apply()
    }

    fun getActiveTriggerProfileId(ctx: Context): String =
        prefs(ctx).getString("ec_trigger_prof", "tp_bgmi") ?: "tp_bgmi"

    fun setActiveTriggerProfileId(ctx: Context, id: String) =
        prefs(ctx).edit().putString("ec_trigger_prof", id).apply()

    fun getGamePlaytimeMinutes(ctx: Context, pkg: String): Int =
        if (pkg.isBlank()) 0 else prefs(ctx).getInt("gp_playtime_$pkg", 0).coerceAtLeast(0)

    fun addGamePlaytimeMinutes(ctx: Context, pkg: String, addMin: Int) {
        if (pkg.isBlank() || addMin <= 0) return
        val next = getGamePlaytimeMinutes(ctx, pkg) + addMin
        prefs(ctx).edit().putInt("gp_playtime_$pkg", next).apply()
    }

    fun getFiberNotes(ctx: Context, pkg: String): String =
        if (pkg.isBlank()) "" else prefs(ctx).getString("gp_fiber_$pkg", "").orEmpty()

    fun appendFiberNote(ctx: Context, pkg: String, incoming: String): String {
        if (pkg.isBlank()) return ""
        val merged = GameSpaceHelpers.mergeFiberNote(getFiberNotes(ctx, pkg), incoming)
        prefs(ctx).edit().putString("gp_fiber_$pkg", merged).apply()
        return merged
    }

    fun saveFiberNotes(ctx: Context, pkg: String, notes: String) {
        if (pkg.isBlank()) return
        prefs(ctx).edit().putString("gp_fiber_$pkg", notes.take(240)).apply()
    }
}

