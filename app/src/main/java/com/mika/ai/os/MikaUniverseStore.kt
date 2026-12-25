package com.mika.ai.os

import android.content.Context
import android.os.Build
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList

enum class UniverseModule(
    val id: String,
    val title: String,
    val subtitle: String,
    val category: String,
    val icon: String,
    val status: FeatureStatus,
    val helpText: String
) {
    KNOWLEDGE("knowledge", "Mika Knowledge", "Live Web Research & Citations", "Intelligence", "🌐", FeatureStatus.IMPLEMENTED, "Internet se live Wikipedia & DuckDuckGo research karke verified source links + Hinglish/English summary deti hai."),
    HUD("hud", "Mika HUD", "Honest Gaming Telemetry Dashboard", "Gaming", "📊", FeatureStatus.IMPLEMENTED, "Real RAM, Thermal, Battery, Hz, Ping aur Network metrics dikhati hai. Non-root unavailable stats honestly mark hote hain."),
    WIDGET_STUDIO("widgets", "Widget Studio", "Custom PCB & Glass Widget Builder", "Personalize", "🧩", FeatureStatus.IMPLEMENTED, "Safe JSON-based custom Clock, Battery, HUD, AI Shortcut aur Music widgets banao, duplicate karo aur export karo."),
    PERSONALITY_STUDIO("personality", "Personality Studio", "8 Presets + 7 Behaviour Sliders", "Companion", "💖", FeatureStatus.IMPLEMENTED, "Mika ka humour, sarcasm, friendliness, proactivity aur language customize karo — seedha live AI prompt mein apply hota hai."),
    OUTFIT_STUDIO("outfit", "Outfit Studio", "3D Hair, Eyes, Outfits & Poses", "Companion", "👗", FeatureStatus.IMPLEMENTED, "3D Mika ke hairstyle, hair color, eye color, outfits, accessories aur 360° poses customize karke presets save karo."),
    MEMORY_TIMELINE("memory_timeline", "Memory Timeline", "Chronological Explorer & Conflict Scan", "Intelligence", "🧠", FeatureStatus.IMPLEMENTED, "Saved memories ko timeline mein search/filter karo, pin karo, duplicates scan karo, aur JSON export/import karo."),
    SMART_ROUTINE("routines", "Smart Routine", "If/Then Intelligent Automation", "Automation", "⚡", FeatureStatus.IMPLEMENTED, "Trigger -> Action rules banao (Battery Low, Headphones, Game Open, Focus) aur history log dekho."),
    FOCUS_MODE("focus", "Focus Mode", "Study, Gaming, Work & Custom Timers", "Productivity", "🎯", FeatureStatus.IMPLEMENTED, "Study/Gaming/Work profiles with live Pomodoro focus timer, quick notes aur quiet companion mode."),
    COMPANION_CAMERA("camera", "Companion Camera", "Explicit Visual AI Q&A & OCR", "Intelligence", "📷", FeatureStatus.REQUIRES_PERMISSION, "Camera permission + visible CAMERA ACTIVE indicator ke saath photo lekar AI Vision se 'Ye kya hai?' ya OCR/Translate puchho."),
    CLOUD_SYNC("cloud_sync", "Cloud Sync", "Selective Bundle Sync (Zero Keys)", "System", "☁️", FeatureStatus.IMPLEMENTED, "Outfits, Personality, Memory, Widgets aur Routines ko portable JSON bundle ya custom HTTPS endpoint par sync karo — API keys kabhi export nahi hoti."),
    MINI_MODE("mini_mode", "Mini Mode", "Low-Resource 4GB RAM & Battery Engine", "System", "🔋", FeatureStatus.IMPLEMENTED, "Static/2.5D/3D render tiers aur 4 Battery Modes — entry-level phone par ultra smooth performance ke liye."),
    DEVELOPER_MODE("dev_mode", "Developer Mode", "Redacted API Logs & Subsystem Tests", "System", "🛠️", FeatureStatus.IMPLEMENTED, "Live API latency, error logs (keys auto-redacted), permission audit, hardware ABI inspector aur 1-tap self-tests."),
    PLUGIN_SYSTEM("plugins", "Plugin System", "Sandboxed Declarative Extensions", "System", "🔌", FeatureStatus.IMPLEMENTED, "Safe manifest-based plugins enable/disable ya import karo — zero untrusted code execution."),
    MORA_SUITE("mora_suite", "Mora Life & SFX", "Live Wallpaper, Charging Pod, Alarm & SFX", "Companion", "✨", FeatureStatus.IMPLEMENTED, "Interactive 3D Live Wallpaper, Energy Charging Pod, Mika Awakening Alarm, Care Alerts aur Sci-Fi SFX/Haptics Mixer.")
}

// === 24.1 MIKA KNOWLEDGE ===
data class ResearchSource(val title: String, val snippet: String, val url: String)
data class SavedArticle(val id: String, val query: String, val summary: String, val sources: List<ResearchSource>, val savedAt: Long)

object KnowledgeEngine {
    private const val PREF = "mika_knowledge_store"

    fun searchLiveWeb(query: String): List<ResearchSource> {
        val results = mutableListOf<ResearchSource>()
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")

        // 1. DuckDuckGo Instant Answer API (free, no key)
        runCatching {
            val conn = (URL("https://api.duckduckgo.com/?q=$encoded&format=json&no_html=1&skip_disambig=1").openConnection() as HttpURLConnection).apply {
                connectTimeout = 9000
                readTimeout = 9000
                setRequestProperty("User-Agent", "MikaAI/1.0 (Android)")
            }
            if (conn.responseCode in 200..299) {
                val body = BufferedReader(InputStreamReader(conn.inputStream)).use { it.readText() }
                val json = JSONObject(body)
                val abs = json.optString("AbstractText", "").trim()
                val absUrl = json.optString("AbstractURL", "").trim()
                val heading = json.optString("Heading", query).trim()
                if (abs.isNotBlank() && absUrl.isNotBlank()) {
                    results.add(ResearchSource(heading, abs, absUrl))
                }
                val rel = json.optJSONArray("RelatedTopics")
                if (rel != null) {
                    for (i in 0 until minOf(3, rel.length())) {
                        val obj = rel.optJSONObject(i) ?: continue
                        val txt = obj.optString("Text", "").trim()
                        val u = obj.optString("FirstURL", "").trim()
                        if (txt.isNotBlank() && u.isNotBlank()) {
                            results.add(ResearchSource(txt.take(48), txt, u))
                        }
                    }
                }
            }
            conn.disconnect()
        }

        // 2. Wikipedia OpenSearch API (free, fast, reliable)
        runCatching {
            val conn = (URL("https://en.wikipedia.org/w/api.php?action=opensearch&search=$encoded&limit=4&namespace=0&format=json").openConnection() as HttpURLConnection).apply {
                connectTimeout = 9000
                readTimeout = 9000
                setRequestProperty("User-Agent", "MikaAI/1.0 (Android)")
            }
            if (conn.responseCode in 200..299) {
                val body = BufferedReader(InputStreamReader(conn.inputStream)).use { it.readText() }
                val arr = JSONArray(body)
                val titles = arr.optJSONArray(1)
                val descs = arr.optJSONArray(2)
                val urls = arr.optJSONArray(3)
                if (titles != null && urls != null) {
                    for (i in 0 until minOf(titles.length(), urls.length())) {
                        val t = titles.optString(i, "")
                        val d = descs?.optString(i, "") ?: ""
                        val u = urls.optString(i, "")
                        if (t.isNotBlank() && u.isNotBlank()) {
                            results.add(ResearchSource("Wikipedia: $t", d.ifBlank { "Verified Wikipedia entry on $t." }, u))
                        }
                    }
                }
            }
            conn.disconnect()
        }

        return results.distinctBy { it.url }.take(6)
    }

    fun getSavedArticles(ctx: Context): List<SavedArticle> {
        val raw = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString("articles", "[]") ?: "[]"
        val out = mutableListOf<SavedArticle>()
        runCatching {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val srcs = mutableListOf<ResearchSource>()
                val sa = o.optJSONArray("sources") ?: JSONArray()
                for (j in 0 until sa.length()) {
                    val s = sa.getJSONObject(j)
                    srcs.add(ResearchSource(s.optString("t"), s.optString("s"), s.optString("u")))
                }
                out.add(SavedArticle(o.optString("id"), o.optString("q"), o.optString("sum"), srcs, o.optLong("ts")))
            }
        }
        return out.sortedByDescending { it.savedAt }
    }

    fun saveArticle(ctx: Context, query: String, summary: String, sources: List<ResearchSource>) {
        val list = getSavedArticles(ctx).toMutableList()
        list.add(0, SavedArticle(UUID.randomUUID().toString().take(8), query, summary, sources, System.currentTimeMillis()))
        val arr = JSONArray()
        list.take(30).forEach { a ->
            val sa = JSONArray()
            a.sources.forEach { s -> sa.put(JSONObject().put("t", s.title).put("s", s.snippet).put("u", s.url)) }
            arr.put(JSONObject().put("id", a.id).put("q", a.query).put("sum", a.summary).put("sources", sa).put("ts", a.savedAt))
        }
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString("articles", arr.toString()).apply()
    }

    fun deleteArticle(ctx: Context, id: String) {
        val list = getSavedArticles(ctx).filterNot { it.id == id }
        val arr = JSONArray()
        list.forEach { a ->
            val sa = JSONArray()
            a.sources.forEach { s -> sa.put(JSONObject().put("t", s.title).put("s", s.snippet).put("u", s.url)) }
            arr.put(JSONObject().put("id", a.id).put("q", a.query).put("sum", a.summary).put("sources", sa).put("ts", a.savedAt))
        }
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString("articles", arr.toString()).apply()
    }
}

// === 24.3 MIKA WIDGET STUDIO ===
data class CustomWidgetConfig(
    val id: String,
    val title: String,
    val type: String, // CLOCK, BATTERY, GAMING_HUD, AI_SHORTCUT, MUSIC, SYSTEM_INFO, CUSTOM_TEXT
    val theme: String, // PCB_NEON, GLASS_FROST, OLED_DARK
    val accentHex: Long,
    val customNote: String,
    val compact: Boolean
)

object WidgetStudioStore {
    private const val PREF = "mika_widget_studio"

    private fun defaults(): List<CustomWidgetConfig> = listOf(
        CustomWidgetConfig("w_hud", "Cyber Gaming HUD", "GAMING_HUD", "PCB_NEON", 0xFF00F0FF, "Live RAM + Temp + Hz", false),
        CustomWidgetConfig("w_clk", "Mika Neon Clock", "CLOCK", "GLASS_FROST", 0xFFA78BFA, "24h Sync", true),
        CustomWidgetConfig("w_ai", "Quick Ask Mika", "AI_SHORTCUT", "PCB_NEON", 0xFFF472B6, "Tap to launch voice coaching", true),
        CustomWidgetConfig("w_mus", "Music Deck", "MUSIC", "OLED_DARK", 0xFF4ADE80, "Play / Pause / Next", true)
    )

    fun getWidgets(ctx: Context): List<CustomWidgetConfig> {
        val raw = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString("widgets", null) ?: return defaults()
        val out = mutableListOf<CustomWidgetConfig>()
        runCatching {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                out.add(CustomWidgetConfig(
                    o.optString("id"), o.optString("title"), o.optString("type", "CUSTOM_TEXT"),
                    o.optString("theme", "PCB_NEON"), o.optLong("accent", 0xFF00F0FF),
                    o.optString("note", ""), o.optBoolean("compact", false)
                ))
            }
        }
        return if (out.isEmpty()) defaults() else out
    }

    fun saveWidgets(ctx: Context, list: List<CustomWidgetConfig>) {
        val arr = JSONArray()
        list.forEach { w ->
            arr.put(JSONObject()
                .put("id", w.id).put("title", w.title).put("type", w.type)
                .put("theme", w.theme).put("accent", w.accentHex)
                .put("note", w.customNote).put("compact", w.compact))
        }
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString("widgets", arr.toString()).apply()
    }

    fun exportJson(ctx: Context): String {
        return ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString("widgets", null)
            ?: run { saveWidgets(ctx, defaults()); ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString("widgets", "[]") ?: "[]" }
    }

    fun importJson(ctx: Context, jsonStr: String): Boolean = runCatching {
        val arr = JSONArray(jsonStr.trim())
        if (arr.length() == 0) return false
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString("widgets", arr.toString()).apply()
        true
    }.getOrDefault(false)
}

// === 24.4 MIKA PERSONALITY STUDIO ===
data class PersonalityStudioConfig(
    val presetName: String = "Cute Mika",
    val humour: Float = 0.72f,
    val playfulness: Float = 0.80f,
    val sarcasm: Float = 0.25f,
    val formality: Float = 0.20f,
    val friendliness: Float = 0.92f,
    val proactivity: Float = 0.55f,
    val reactionIntensity: Float = 0.75f,
    val language: String = "Hinglish", // Hinglish, Hindi, English
    val responseLength: String = "Concise" // Concise, Balanced, Detailed
)

object PersonalityStudioStore {
    private const val PREF = "mika_personality_studio"

    val presets: List<PersonalityStudioConfig> = listOf(
        PersonalityStudioConfig("Cute Mika", 0.72f, 0.85f, 0.15f, 0.15f, 0.96f, 0.60f, 0.85f, "Hinglish", "Concise"),
        PersonalityStudioConfig("Funny Mika", 0.95f, 0.92f, 0.50f, 0.10f, 0.88f, 0.65f, 0.90f, "Hinglish", "Concise"),
        PersonalityStudioConfig("Calm Mika", 0.30f, 0.35f, 0.05f, 0.55f, 0.85f, 0.25f, 0.35f, "Hinglish", "Balanced"),
        PersonalityStudioConfig("Intelligent Mika", 0.35f, 0.30f, 0.15f, 0.75f, 0.80f, 0.45f, 0.50f, "English", "Detailed"),
        PersonalityStudioConfig("Playful Mika", 0.85f, 0.95f, 0.40f, 0.10f, 0.90f, 0.70f, 0.92f, "Hinglish", "Concise"),
        PersonalityStudioConfig("Professional Mika", 0.10f, 0.10f, 0.05f, 0.95f, 0.75f, 0.20f, 0.25f, "English", "Balanced"),
        PersonalityStudioConfig("Gaming Mika", 0.70f, 0.78f, 0.45f, 0.15f, 0.88f, 0.65f, 0.95f, "Hinglish", "Concise")
    )

    fun load(ctx: Context): PersonalityStudioConfig {
        val p = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        return PersonalityStudioConfig(
            presetName = p.getString("preset", "Cute Mika") ?: "Cute Mika",
            humour = p.getFloat("humour", 0.72f),
            playfulness = p.getFloat("play", 0.80f),
            sarcasm = p.getFloat("sarcasm", 0.25f),
            formality = p.getFloat("formal", 0.20f),
            friendliness = p.getFloat("friendly", 0.92f),
            proactivity = p.getFloat("proactive", 0.55f),
            reactionIntensity = p.getFloat("intensity", 0.75f),
            language = p.getString("lang", "Hinglish") ?: "Hinglish",
            responseLength = p.getString("len", "Concise") ?: "Concise"
        )
    }

    fun save(ctx: Context, c: PersonalityStudioConfig) {
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
            .putString("preset", c.presetName)
            .putFloat("humour", c.humour).putFloat("play", c.playfulness)
            .putFloat("sarcasm", c.sarcasm).putFloat("formal", c.formality)
            .putFloat("friendly", c.friendliness).putFloat("proactive", c.proactivity)
            .putFloat("intensity", c.reactionIntensity)
            .putString("lang", c.language).putString("len", c.responseLength)
            .apply()
    }

    fun toPromptDirective(ctx: Context): String {
        val c = load(ctx)
        val lenRule = when (c.responseLength) {
            "Detailed" -> "Give thorough, well-structured answers."
            "Balanced" -> "Keep replies 2-4 crisp sentences."
            else -> "Keep replies ultra-punchy (1-3 sentences)."
        }
        return "Personality Preset=${c.presetName}, Language=${c.language}, Humour=${(c.humour*100).toInt()}%, Playfulness=${(c.playfulness*100).toInt()}%, Sarcasm=${(c.sarcasm*100).toInt()}%, Formality=${(c.formality*100).toInt()}%, Friendliness=${(c.friendliness*100).toInt()}%. $lenRule"
    }
}

// === 24.5 MIKA OUTFIT STUDIO ===
data class OutfitStudioConfig(
    val hairstyle: String = "Twin-Tails",
    val hairColorHex: Long = 0xFFE2E8F0,
    val eyeColorHex: Long = 0xFF38BDF8,
    val outfitStyle: String = "Cyber Gaming",
    val accessory: String = "Gaming Headset",
    val scaleFactor: Float = 1.0f
)

object OutfitStudioStore {
    private const val PREF = "mika_outfit_studio"
    val hairstyles = listOf("Twin-Tails", "Cyber Ponytail", "Sakura Bob", "Long Wave")
    val hairColors = listOf("Silver" to 0xFFE2E8F0L, "Sakura" to 0xFFF472B6L, "Cyan" to 0xFF22D3EEL, "Midnight" to 0xFF6366F1L, "Solar Gold" to 0xFFFBBF24L)
    val eyeColors = listOf("Cyber Cyan" to 0xFF38BDF8L, "Amber" to 0xFFF97316L, "Violet" to 0xFFA855F7L, "Emerald" to 0xFF4ADE80L, "Crimson" to 0xFFFF3B5CL)
    val outfits = listOf("Cyber Gaming", "Casual Hoodie", "Formal Blazer", "Sakura Dress", "Cozy Sleepwear")
    val accessories = listOf("Gaming Headset", "Neon Cat Ears", "Cyber Visor", "Star Ribbon", "None")

    fun load(ctx: Context): OutfitStudioConfig {
        val p = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        return OutfitStudioConfig(
            hairstyle = p.getString("hair", "Twin-Tails") ?: "Twin-Tails",
            hairColorHex = p.getLong("hairHex", 0xFFE2E8F0L),
            eyeColorHex = p.getLong("eyeHex", 0xFF38BDF8L),
            outfitStyle = p.getString("outfit", "Cyber Gaming") ?: "Cyber Gaming",
            accessory = p.getString("acc", "Gaming Headset") ?: "Gaming Headset",
            scaleFactor = p.getFloat("scale", 1.0f)
        )
    }

    fun save(ctx: Context, c: OutfitStudioConfig) {
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
            .putString("hair", c.hairstyle).putLong("hairHex", c.hairColorHex)
            .putLong("eyeHex", c.eyeColorHex).putString("outfit", c.outfitStyle)
            .putString("acc", c.accessory).putFloat("scale", c.scaleFactor)
            .apply()
    }
}

// === 24.7 MIKA SMART ROUTINE ===
data class SmartRoutineRule(
    val id: String,
    val name: String,
    val trigger: String,
    val action: String,
    val enabled: Boolean,
    val lastRun: String
)

object SmartRoutineEngine {
    private const val PREF = "mika_smart_routines"

    private fun defaults(): List<SmartRoutineRule> = listOf(
        SmartRoutineRule("r1", "Low Battery Thermal Guard", "Battery < 20% OR Temp > 42C", "Enable Mika Mini Mode + Max Saving", true, "Ready"),
        SmartRoutineRule("r2", "Esports Match Entry", "Supported Game Opened", "Activate Gaming Focus + Dual-Wing Sidebar", true, "Ready"),
        SmartRoutineRule("r3", "TWS Footstep Audio", "Bluetooth / Headphones Connected", "Suggest Footstep Boost +6dB", true, "Ready"),
        SmartRoutineRule("r4", "Late Night Study Calm", "Focus Mode = Study", "Switch Personality -> Calm + Quiet Mode", true, "Ready")
    )

    fun getRules(ctx: Context): List<SmartRoutineRule> {
        val raw = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString("rules", null) ?: return defaults()
        val out = mutableListOf<SmartRoutineRule>()
        runCatching {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                out.add(SmartRoutineRule(o.optString("id"), o.optString("name"), o.optString("trig"), o.optString("act"), o.optBoolean("en", true), o.optString("last", "Ready")))
            }
        }
        return if (out.isEmpty()) defaults() else out
    }

    fun saveRules(ctx: Context, list: List<SmartRoutineRule>) {
        val arr = JSONArray()
        list.forEach { r ->
            arr.put(JSONObject().put("id", r.id).put("name", r.name).put("trig", r.trigger).put("act", r.action).put("en", r.enabled).put("last", r.lastRun))
        }
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString("rules", arr.toString()).apply()
    }

    fun getHistory(ctx: Context): List<String> {
        val raw = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString("history", "[]") ?: "[]"
        val out = mutableListOf<String>()
        runCatching {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) out.add(arr.getString(i))
        }
        return out
    }

    fun logExecution(ctx: Context, entry: String) {
        val ts = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        val list = getHistory(ctx).toMutableList()
        list.add(0, "[$ts] $entry")
        val arr = JSONArray()
        list.take(25).forEach { arr.put(it) }
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString("history", arr.toString()).apply()
    }
}

// === 24.8 MIKA FOCUS MODE ===
data class FocusProfile(
    val id: String,
    val name: String,
    val durationMinutes: Int,
    val quietCompanion: Boolean,
    val personalityPreset: String,
    val quickNote: String
)

object FocusModeStore {
    private const val PREF = "mika_focus_mode"

    fun defaults(): List<FocusProfile> = listOf(
        FocusProfile("study", "Study Mode", 25, true, "Calm Mika", "Distraction-free Pomodoro + quick study explanations."),
        FocusProfile("gaming", "Gaming Mode", 45, false, "Gaming Mika", "HUD + Compact 3D Mika + voice callouts."),
        FocusProfile("work", "Work Mode", 30, true, "Professional Mika", "Concise productivity & research assistant.")
    )

    fun getProfiles(ctx: Context): List<FocusProfile> {
        val raw = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString("profiles", null) ?: return defaults()
        val out = mutableListOf<FocusProfile>()
        runCatching {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                out.add(FocusProfile(o.optString("id"), o.optString("name"), o.optInt("mins", 25), o.optBoolean("quiet", true), o.optString("pers", "Calm Mika"), o.optString("note", "")))
            }
        }
        return if (out.isEmpty()) defaults() else out
    }

    fun saveProfiles(ctx: Context, list: List<FocusProfile>) {
        val arr = JSONArray()
        list.forEach { f ->
            arr.put(JSONObject().put("id", f.id).put("name", f.name).put("mins", f.durationMinutes).put("quiet", f.quietCompanion).put("pers", f.personalityPreset).put("note", f.quickNote))
        }
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString("profiles", arr.toString()).apply()
    }

    fun getActiveId(ctx: Context): String = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString("active", "gaming") ?: "gaming"
    fun setActiveId(ctx: Context, id: String) { ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString("active", id).apply() }
    fun getCompletedSessions(ctx: Context): Int = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getInt("sessions", 0)
    fun incrementSessions(ctx: Context) {
        val c = getCompletedSessions(ctx) + 1
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putInt("sessions", c).apply()
    }
}

// === 24.10 MIKA CLOUD SYNC ===
object CloudSyncManager {
    private const val PREF = "mika_cloud_sync"

    fun getEndpoint(ctx: Context): String = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString("endpoint", "") ?: ""
    fun setEndpoint(ctx: Context, url: String) { ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString("endpoint", url.trim()).apply() }
    fun getConflictPolicy(ctx: Context): String = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString("conflict", "Merge Memories") ?: "Merge Memories"
    fun setConflictPolicy(ctx: Context, policy: String) { ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString("conflict", policy).apply() }
    fun getLastSync(ctx: Context): String = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString("lastSync", "Never") ?: "Never"

    /** Builds a clean portable JSON sync bundle. Explicitly NEVER exports API keys! */
    fun buildSyncBundle(ctx: Context, includeMemory: Boolean = true, includeWidgets: Boolean = true, includeRoutines: Boolean = true): String {
        val root = JSONObject()
        root.put("schema", "mika_ai_sync_v1")
        root.put("device", "${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE})")
        root.put("exportedAt", System.currentTimeMillis())
        root.put("apiKeysIncluded", false)
        val outfit = OutfitStudioStore.load(ctx)
        root.put("outfit", JSONObject().put("hair", outfit.hairstyle).put("hairHex", outfit.hairColorHex).put("eyeHex", outfit.eyeColorHex).put("outfit", outfit.outfitStyle).put("acc", outfit.accessory))
        val pers = PersonalityStudioStore.load(ctx)
        root.put("personality", JSONObject().put("preset", pers.presetName).put("lang", pers.language).put("len", pers.responseLength).put("humour", pers.humour.toDouble()).put("play", pers.playfulness.toDouble()))
        if (includeMemory) {
            val mems = JSONArray()
            MikaMemoryStore.getMemories(ctx).forEach { mems.put(JSONObject().put("text", it.text).put("ts", it.createdAt)) }
            root.put("memories", mems)
        }
        if (includeWidgets) root.put("widgets", JSONArray(WidgetStudioStore.exportJson(ctx)))
        if (includeRoutines) {
            val rules = JSONArray()
            SmartRoutineEngine.getRules(ctx).forEach { rules.put(JSONObject().put("id", it.id).put("name", it.name).put("trig", it.trigger).put("act", it.action).put("en", it.enabled)) }
            root.put("routines", rules)
        }
        val ts = SimpleDateFormat("dd MMM HH:mm", Locale.US).format(Date())
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString("lastSync", "Exported $ts").apply()
        return root.toString(2)
    }

    fun importSyncBundle(ctx: Context, bundleJson: String): String = runCatching {
        val root = JSONObject(bundleJson.trim())
        if (root.optString("schema") != "mika_ai_sync_v1") return "Invalid sync bundle schema."
        var restored = 0
        root.optJSONArray("memories")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                MikaMemoryStore.addMemory(ctx, o.optString("text", o.optString("fact", "")))
                restored++
            }
        }
        root.optJSONArray("widgets")?.let { arr ->
            WidgetStudioStore.importJson(ctx, arr.toString())
            restored += arr.length()
        }
        val ts = SimpleDateFormat("dd MMM HH:mm", Locale.US).format(Date())
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString("lastSync", "Restored $ts").apply()
        "Restored $restored items safely (API keys remain local-only)."
    }.getOrElse { "Import failed: ${it.message}" }
}

// === 24.11 MIKA MINI MODE ===
enum class RenderTier(val label: String, val desc: String) {
    STATIC("Static Avatar", "0% 3D GPU load • Ultra Low RAM"),
    LITE_2_5D("Lightweight 2.5D", "Low particles • 4GB RAM Recommended"),
    STANDARD_3D("Standard 3D", "Smooth 360° Rig • Balanced"),
    HIGH_3D("High-Quality 3D", "Full PCB Glow + Particles • Flagship")
}

enum class BatteryMode(val label: String, val pollMs: Long) {
    MAX_SAVING("Maximum Saving", 6000L),
    BALANCED("Balanced", 3500L),
    SMART("Smart Adaptive", 2500L),
    PERFORMANCE("Performance", 1500L)
}

object MiniModeManager {
    private const val PREF = "mika_mini_mode"
    fun isMiniModeEnabled(ctx: Context): Boolean = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getBoolean("mini", false)
    fun setMiniModeEnabled(ctx: Context, enabled: Boolean) {
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putBoolean("mini", enabled).apply()
        if (enabled) PrefsStore.setAmbientParticlesEnabled(ctx, false)
    }
    fun getRenderTier(ctx: Context): RenderTier {
        val n = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString("render", RenderTier.STANDARD_3D.name)
        return runCatching { RenderTier.valueOf(n ?: RenderTier.STANDARD_3D.name) }.getOrDefault(RenderTier.STANDARD_3D)
    }
    fun setRenderTier(ctx: Context, tier: RenderTier) { ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString("render", tier.name).apply() }
    fun getBatteryMode(ctx: Context): BatteryMode {
        val n = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString("battery", BatteryMode.SMART.name)
        return runCatching { BatteryMode.valueOf(n ?: BatteryMode.SMART.name) }.getOrDefault(BatteryMode.SMART)
    }
    fun setBatteryMode(ctx: Context, mode: BatteryMode) { ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString("battery", mode.name).apply() }
    fun isAutoSwitchEnabled(ctx: Context): Boolean = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getBoolean("autoSwitch", true)
    fun setAutoSwitchEnabled(ctx: Context, on: Boolean) { ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putBoolean("autoSwitch", on).apply() }
}

// === 24.12 MIKA DEVELOPER MODE ===
data class DiagLogEntry(val time: String, val tag: String, val message: String, val latencyMs: Long = 0L, val isError: Boolean = false)

object DeveloperDiagnostics {
    private val logs = CopyOnWriteArrayList<DiagLogEntry>()
    @Volatile var estimatedTokens: Int = 0

    fun log(tag: String, message: String, latencyMs: Long = 0L, isError: Boolean = false) {
        val ts = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        logs.add(0, DiagLogEntry(ts, tag, SecurityManager.redactSensitive(message), latencyMs, isError))
        while (logs.size > 40) logs.removeAt(logs.size - 1)
    }

    fun recordTokens(approx: Int) { estimatedTokens += approx.coerceAtLeast(0) }
    fun getLogs(): List<DiagLogEntry> = logs.toList()
    fun clearLogs() { logs.clear() }

    fun exportRedactedReport(ctx: Context, hw: DeviceHardwareProfile): String {
        val sb = StringBuilder()
        sb.appendLine("=== MIKA AI v1.0 DIAGNOSTIC REPORT (REDACTED) ===")
        sb.appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} | Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
        sb.appendLine("SoC: ${hw.socLabel} | Tier: ${hw.tierLabel} | RAM: ${hw.totalRamGb}GB | Cores: ${Runtime.getRuntime().availableProcessors()} | ABI: ${Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown"}")
        sb.appendLine("Provider: ${PrefsStore.getAiProvider(ctx).label} | Session Tokens Est: $estimatedTokens")
        sb.appendLine("Permissions:")
        SecurityManager.auditPermissions(ctx).forEach { sb.appendLine("  - ${it.name}: ${if (it.granted) "GRANTED" else "MISSING"}") }
        sb.appendLine("Recent Logs:")
        logs.take(20).forEach { sb.appendLine("  [${it.time}] [${it.tag}] ${it.message} (${it.latencyMs}ms)") }
        return SecurityManager.redactSensitive(sb.toString())
    }
}

// === 24.13 MIKA PLUGIN SYSTEM ===
data class MikaPluginManifest(
    val id: String,
    val name: String,
    val category: String,
    val version: String,
    val author: String,
    val permissionScope: String,
    val description: String,
    val enabled: Boolean
)

object PluginRegistry {
    private const val PREF = "mika_plugin_registry"

    private fun builtIns(): List<MikaPluginManifest> = listOf(
        MikaPluginManifest("plg_scrim", "Esports Scrim Timer", "Gaming Tools", "1.0.0", "MikaCore", "Overlay Only", "Adds tournament zone countdown presets.", true),
        MikaPluginManifest("plg_wiki", "Wikipedia Research Pack", "Research Tools", "1.0.0", "MikaCore", "Internet Only", "Enables verified Wikipedia citations in Mika Knowledge.", true),
        MikaPluginManifest("plg_hinglish", "Hinglish Gamer Voice Pack", "Voice Packs", "1.0.0", "MikaCore", "TTS Only", "Unlocks Hinglish clutch callouts & chutkule.", true),
        MikaPluginManifest("plg_pcb", "Cyber PCB Visual FX", "Visual Effects", "1.0.0", "MikaCore", "UI Canvas Only", "Animated neon traces & wire connection pulses.", true),
        MikaPluginManifest("plg_battery", "4GB RAM Battery Saver", "Device Utilities", "1.0.0", "MikaCore", "Read Telemetry", "Auto-throttles animations on thermal/RAM pressure.", true)
    )

    fun getPlugins(ctx: Context): List<MikaPluginManifest> {
        val raw = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString("plugins", null) ?: return builtIns()
        val out = mutableListOf<MikaPluginManifest>()
        runCatching {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                out.add(MikaPluginManifest(
                    o.optString("id"), o.optString("name"), o.optString("cat"), o.optString("ver", "1.0.0"),
                    o.optString("author", "Community"), o.optString("perm", "Sandboxed"),
                    o.optString("desc", ""), o.optBoolean("en", true)
                ))
            }
        }
        return if (out.isEmpty()) builtIns() else out
    }

    fun savePlugins(ctx: Context, list: List<MikaPluginManifest>) {
        val arr = JSONArray()
        list.forEach { p ->
            arr.put(JSONObject().put("id", p.id).put("name", p.name).put("cat", p.category).put("ver", p.version)
                .put("author", p.author).put("perm", p.permissionScope).put("desc", p.description).put("en", p.enabled))
        }
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString("plugins", arr.toString()).apply()
    }

    fun installFromJson(ctx: Context, jsonStr: String): String = runCatching {
        val o = JSONObject(jsonStr.trim())
        val name = o.optString("name").trim()
        if (name.isBlank()) return "Plugin manifest missing 'name'."
        val list = getPlugins(ctx).toMutableList()
        list.add(0, MikaPluginManifest(
            id = "plg_" + UUID.randomUUID().toString().take(6),
            name = name,
            category = o.optString("category", "Custom"),
            version = o.optString("version", "1.0.0"),
            author = o.optString("author", "User"),
            permissionScope = o.optString("permissionScope", "Sandboxed Declarative"),
            description = o.optString("description", "User-imported declarative Mika plugin."),
            enabled = true
        ))
        savePlugins(ctx, list)
        "Installed '$name' safely in declarative sandbox!"
    }.getOrElse { "Invalid plugin JSON: ${it.message}" }
}

// === UNIVERSE HUB PREFS (FAVOURITES & RECENTLY USED) ===
object UniverseHubPrefs {
    private const val PREF = "mika_universe_hub"
    fun getFavourites(ctx: Context): Set<String> = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getStringSet("favs", setOf("knowledge", "hud", "personality")) ?: emptySet()
    fun toggleFavourite(ctx: Context, id: String): Set<String> {
        val next = getFavourites(ctx).toMutableSet()
        if (!next.add(id)) next.remove(id)
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putStringSet("favs", next).apply()
        return next
    }
    fun getRecent(ctx: Context): List<String> = (ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString("recent", "") ?: "").split(",").filter { it.isNotBlank() }
    fun recordVisit(ctx: Context, id: String) {
        val next = (listOf(id) + getRecent(ctx).filterNot { it == id }).take(5)
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString("recent", next.joinToString(",")).apply()
    }
}
