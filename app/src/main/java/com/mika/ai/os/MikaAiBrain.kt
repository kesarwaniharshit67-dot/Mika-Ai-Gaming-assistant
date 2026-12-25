package com.mika.ai.os

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.ByteArrayOutputStream
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

data class MikaActionResult(
    val cleanReply: String,
    val pose: Mika3DPose? = null,
    val savedMemory: String? = null,
    val settingCommand: Pair<String, Boolean>? = null,
    val songQuery: String? = null
)

data class ScreenAnalysisResult(
    val message: String,
    val avgLuma: Float,
    val recommendHuntFilter: Boolean,
    val thermalAlert: Boolean
)

/**
 * MIKA AI v3.0 Studio Neural Anime Girl Voice Engine:
 * - Plays 6 real studio-synthesized Hinglish anime girl MP3 clips from assets/voices/
 *   (greet, headpat, dance, shy, combat, brain) via native MediaPlayer.
 * - Exposes live isSpeaking callback so FilamentMika3DView drives real-time A-I-U-E-O lip-sync!
 * - Falls back seamlessly to hi-IN / en-IN Android TextToSpeech for custom AI chat responses.
 */
class MikaVoice(context: Context, private val onSpeakingChanged: ((Boolean) -> Unit)? = null) {
    private val appCtx = context.applicationContext
    private var tts: TextToSpeech? = null
    private var mediaPlayer: MediaPlayer? = null
    @Volatile private var ready = false
    @Volatile private var pendingText: String? = null
    @Volatile var isSpeakingLive: Boolean = false
        private set

    init {
        tts = TextToSpeech(appCtx) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val engine = tts ?: return@TextToSpeech
                runCatching {
                    engine.setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                }
                val r1 = engine.setLanguage(Locale("hi", "IN"))
                if (r1 == TextToSpeech.LANG_MISSING_DATA || r1 == TextToSpeech.LANG_NOT_SUPPORTED) {
                    val r2 = engine.setLanguage(Locale("en", "IN"))
                    if (r2 == TextToSpeech.LANG_MISSING_DATA || r2 == TextToSpeech.LANG_NOT_SUPPORTED) {
                        engine.setLanguage(Locale.US)
                    }
                }
                engine.setPitch(PrefsStore.getVoicePitch(appCtx))
                engine.setSpeechRate(PrefsStore.getVoiceSpeed(appCtx))
                engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) { setSpeaking(true) }
                    override fun onDone(utteranceId: String?) { setSpeaking(false) }
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) { setSpeaking(false) }
                })
                ready = true
                pendingText?.let { q -> pendingText = null; speak(q) }
            }
        }
    }

    private fun setSpeaking(active: Boolean) {
        isSpeakingLive = active
        onSpeakingChanged?.invoke(active)
    }

    fun updateTuning(pitch: Float, speed: Float) {
        runCatching {
            tts?.setPitch(pitch.coerceIn(0.75f, 1.45f))
            tts?.setSpeechRate(speed.coerceIn(0.75f, 1.40f))
        }
    }

    fun playNeuralClip(clipKey: String): Boolean {
        val safeKey = when (clipKey.lowercase()) {
            "greet", "headpat", "dance", "shy", "combat", "brain" -> clipKey.lowercase()
            else -> "greet"
        }
        return runCatching {
            runCatching { tts?.stop() }
            runCatching { mediaPlayer?.stop(); mediaPlayer?.release() }
            mediaPlayer = null
            val afd = appCtx.assets.openFd("voices/$safeKey.mp3")
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                afd.close()
                setOnCompletionListener {
                    setSpeaking(false)
                    runCatching { it.release() }
                    if (mediaPlayer === it) mediaPlayer = null
                }
                setOnErrorListener { player, _, _ ->
                    setSpeaking(false)
                    runCatching { player.release() }
                    if (mediaPlayer === player) mediaPlayer = null
                    true
                }
                prepare()
                start()
            }
            mediaPlayer = mp
            setSpeaking(true)
            true
        }.getOrDefault(false)
    }

    private fun matchClipForText(text: String): String? {
        val low = text.lowercase()
        return when {
            low.contains("head pat") || low.contains("ehehe") || low.contains("bond lv") -> "headpat"
            low.contains("dance") || low.contains("spin") || low.contains("woohoo") -> "dance"
            low.contains("sharam") || low.contains("ghoor") -> "shy"
            low.contains("overdrive") || low.contains("chicken dinner") || low.contains("footstep") -> "combat"
            low.contains("brain") || low.contains("yaad rakh") -> "brain"
            low.contains("main mika") || low.contains("hey commander") -> "greet"
            else -> null
        }
    }

    fun speak(text: String, explicitClip: String? = null) {
        if (explicitClip != null && playNeuralClip(explicitClip)) return
        val autoClip = matchClipForText(text)
        if (autoClip != null && playNeuralClip(autoClip)) return
        if (text.isBlank()) return
        val clean = text.filter { it.isLetterOrDigit() || it.isWhitespace() || it in ".,!?-:'%°" }.trim()
        if (clean.isBlank()) return
        if (!ready) { pendingText = clean; return }
        runCatching { mediaPlayer?.stop(); mediaPlayer?.release(); mediaPlayer = null }
        val params = Bundle().apply { putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f) }
        tts?.speak(clean, TextToSpeech.QUEUE_FLUSH, params, "mika_callout")
    }

    fun shutdown() {
        runCatching { mediaPlayer?.stop(); mediaPlayer?.release() }
        mediaPlayer = null
        runCatching { tts?.stop(); tts?.shutdown() }
        setSpeaking(false)
        ready = false
    }
}

object MikaAiBrain {
    @Volatile private var cachedGeminiModels: List<String> = emptyList()
    @Volatile var activeModelName: String = "AUTO AI"
        private set

    private val conversationHistory = ArrayList<Pair<String, String>>()
    private var quipIdx = 0

    fun clearModelCache() { cachedGeminiModels = emptyList() }
    fun clearChatHistory() { synchronized(conversationHistory) { conversationHistory.clear() } }

    fun ambientChatter(t: DeviceTelemetry, game: String): String {
        return when {
            t.batteryTempC >= 42.5f -> "Thermal ${"%.1f".format(t.batteryTempC)}C hai — thoda brightness kam karo, warna FPS gir jayenge!"
            t.pingMs in 110..9999 -> "Ping ${t.pingMs}ms spike ho rahi hai — Net Guard ON karke background data block kar lo!"
            t.freeRamMb < 950 -> "Free RAM ${t.freeRamMb}MB bachi hai — background apps clean rakho!"
            else -> "$game smooth chal raha hai (${"%.1f".format(t.batteryTempC)}C). Koi setting change karni ho toh bas bol do!"
        }
    }

        fun nextPlayfulQuip(ctx: Context): String {
        val user = PrefsStore.getUserName(ctx)
        val ai = PrefsStore.getAiName(ctx)
        val quips = listOf(
            "Hehe $user! Aaj Booyah ya Chicken Dinner pakka hai — $ai tumhare saath hai!",
            "Oye $user, mujhe bolo 'baith jao' ya 'peeche mudo' — 3D mein karke dikhati hoon!",
            "Bore ho rahe ho? Bolo 'koi sad song sunao' ya 'ek chutkula sunao'!",
            "Kisi bhi feature ke side mein (?) dabao — main usko example ke saath samjha doongi!"
        )
        val q = quips[quipIdx % quips.size]
        quipIdx++
        return q
    }

    fun launchOnlineSong(ctx: Context, query: String): Boolean {
        val q = query.trim().ifBlank { "trending hindi song" }
        return runCatching {
            val mediaIntent = Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).apply {
                putExtra(MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/*")
                putExtra("query", q)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (mediaIntent.resolveActivity(ctx.packageManager) != null) {
                ctx.startActivity(mediaIntent)
                true
            } else {
                val encoded = URLEncoder.encode(q, "UTF-8")
                val ytIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=$encoded")).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                ctx.startActivity(ytIntent)
                true
            }
        }.getOrDefault(false)
    }

    fun parseSettingCommand(text: String): Pair<String, Boolean>? {
        val t = text.lowercase()
        // Explicit 4-mode switches
        if (t.contains("eco mode") || (t.contains("eco") && (t.contains("laga") || t.contains("on") || t.contains("mode")))) return "mode_eco" to true
        if (t.contains("balance mode") || t.contains("balanced mode")) return "mode_balance" to true
        if (t.contains("rise mode") || (t.contains("rise") && (t.contains("laga") || t.contains("on") || t.contains("mode")))) return "mode_rise" to true
        if (t.contains("diablo mode") || (t.contains("diablo") && (t.contains("laga") || t.contains("on") || t.contains("mode")))) return "mode_diablo" to true

        // Relative brightness / volume commands
        if (t.contains("brightness")) {
            if (t.contains("kam") || t.contains("low") || t.contains("down") || t.contains("ghata")) return "brightness_down" to true
            if (t.contains("jyada") || t.contains("high") || t.contains("up") || t.contains("badha") || t.contains("full")) return "brightness_up" to true
        }
        if (t.contains("volume") || t.contains("awaaz") || t.contains("awaz")) {
            if (t.contains("kam") || t.contains("low") || t.contains("down") || t.contains("ghata")) return "volume_down" to true
            if (t.contains("jyada") || t.contains("high") || t.contains("up") || t.contains("badha") || t.contains("full")) return "volume_up" to true
        }
        if (t.contains("fiber") && (t.contains("save") || t.contains("note") || t.contains("clipboard"))) return "fiber_save" to true

        val turnOff = t.contains("off") || t.contains("band") || t.contains("disable") || t.contains("hata") || t.contains("hide") || t.contains("chhupa")
        val turnOn = t.contains("on") || t.contains("chalu") || t.contains("enable") || t.contains("laga") || t.contains("start") || t.contains("show") || t.contains("dikha") || t.contains("apply")
        if (!turnOn && !turnOff) return null
        val targetState = !turnOff
        return when {
            t.contains("crosshair") && (t.contains("hide") || t.contains("chhupa")) -> "crosshair_hide" to true
            t.contains("crosshair") && (t.contains("show") || t.contains("dikha")) -> "crosshair_hide" to false
            t.contains("hunt") || t.contains("night") || t.contains("amber") || t.contains("filter") -> "hunt" to targetState
            t.contains("crosshair") || t.contains("aim") -> "crosshair" to targetState
            t.contains("footstep") || t.contains("audio boost") || t.contains("sound boost") || t.contains("eq") -> "footstep" to targetState
            t.contains("net guard") || t.contains("vpn") || t.contains("firewall") || t.contains("ping fix") -> "netguard" to targetState
            t.contains("dnd") || t.contains("silent") || t.contains("bullet shield") || t.contains("disturb") -> "dnd" to targetState
            t.contains("rgb") || t.contains("edge glow") || t.contains("led") -> "rgb" to targetState
            t.contains("info pill") || t.contains("telemetry pill") -> "info_pill" to targetState
            t.contains("graph") || t.contains("fps") -> "graph" to targetState
            t.contains("aux") || t.contains("range line") || t.contains("grid line") -> "aux_line" to targetState
            t.contains("counter") || t.contains("tally") -> "counter" to targetState
            t.contains("timer") || t.contains("stopwatch") -> "timer" to targetState
            t.contains("touch lock") || t.contains("touch shield") -> "touch_lock" to targetState
            t.contains("afk") || t.contains("dim") || t.contains("hang up") -> "afk_dim" to targetState
            t.contains("3d") || t.contains("avatar") -> "3dmika" to targetState
            t.contains("voice") || t.contains("speak") -> "voice" to targetState
            else -> null
        }
    }

    fun parseSongRequest(text: String): String? {
        val t = text.lowercase()
        val triggers = listOf("song", "gaana", "gana", "music", "phonk", "sunao", "baja", "play ")
        if (triggers.none { t.contains(it) }) return null
        if (t.contains("sad song") || t.contains("sad gaana")) return "hindi sad song"
        if (t.contains("bhojpuri")) return "trending bhojpuri song"
        if (t.contains("punjabi")) return "trending punjabi song"
        if (t.contains("phonk") || t.contains("gaming")) return "gaming phonk music"
        if (t.contains("arijit")) return "arijit singh hit songs"
        if (t.contains("song") || t.contains("gaana") || t.contains("gana") || t.contains("play ")) {
            val cleaned = text.replace(Regex("(?i)(play|sunao|bajao|baja do|laga do|chala do|koi|mujhe|mika)"), "").trim()
            return cleaned.ifBlank { "latest hindi hit song" }
        }
        return null
    }

    private fun discoverGeminiModels(apiKey: String): List<String> {
        if (cachedGeminiModels.isNotEmpty()) return cachedGeminiModels
        val discovered = runCatching {
            val conn = (URL("https://generativelanguage.googleapis.com/v1beta/models").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8000
                readTimeout = 10000
                setRequestProperty("x-goog-api-key", apiKey)
            }
            if (conn.responseCode in 200..299) {
                val arr = JSONObject(conn.inputStream.bufferedReader().readText()).optJSONArray("models") ?: JSONArray()
                val flash = mutableListOf<String>()
                val others = mutableListOf<String>()
                for (i in 0 until arr.length()) {
                    val m = arr.optJSONObject(i) ?: continue
                    val name = m.optString("name").removePrefix("models/")
                    val methods = m.optJSONArray("supportedGenerationMethods")?.toString().orEmpty()
                    if (!methods.contains("generateContent")) continue
                    if (name.contains("embedding", true) || name.contains("tts", true) || name.contains("imagen", true)) continue
                    if (name.contains("flash", true)) flash.add(name) else if (name.startsWith("gemini-")) others.add(name)
                }
                (flash.sortedDescending() + others.sortedDescending()).distinct()
            } else emptyList()
        }.getOrDefault(emptyList())
        val fallback = listOf("gemini-3.5-flash-lite", "gemini-3.8-flash", "gemini-3.0-flash", "gemini-2.5-flash")
        val combined = (discovered + fallback).distinct()
        if (discovered.isNotEmpty()) cachedGeminiModels = combined
        return combined
    }

    private fun postGemini(apiKey: String, contents: JSONArray, maxTokens: Int): Pair<String?, String?> {
        val models = discoverGeminiModels(apiKey)
        var lastErr = "No Gemini model responded"
        for (model in models.take(6)) {
            val res = runCatching {
                val genCfg = JSONObject().apply {
                    put("temperature", 0.65)
                    put("maxOutputTokens", maxTokens)
                    if (model.contains("2.5")) put("thinkingConfig", JSONObject().put("thinkingBudget", 0))
                }
                val body = JSONObject().apply {
                    put("contents", contents)
                    put("generationConfig", genCfg)
                }
                val conn = (URL("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 10000
                    readTimeout = 16000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                    setRequestProperty("x-goog-api-key", apiKey)
                }
                conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                if (conn.responseCode in 200..299) {
                    val respParts = JSONObject(conn.inputStream.bufferedReader().readText())
                        .optJSONArray("candidates")?.optJSONObject(0)
                        ?.optJSONObject("content")?.optJSONArray("parts")
                    var text = ""
                    if (respParts != null) {
                        for (i in 0 until respParts.length()) {
                            val t = respParts.optJSONObject(i)?.optString("text")?.trim().orEmpty()
                            if (t.isNotBlank()) { text = t; break }
                        }
                    }
                    if (text.isNotBlank()) { activeModelName = model; text to null } else null to "Empty ($model)"
                } else {
                    val err = runCatching { conn.errorStream?.bufferedReader()?.readText() }.getOrNull().orEmpty()
                    null to "HTTP ${conn.responseCode} ($model): ${err.take(90)}"
                }
            }.getOrElse { null to "${it.javaClass.simpleName}: ${it.message?.take(70)}" }
            if (res.first != null) return res
            lastErr = res.second ?: lastErr
        }
        return null to lastErr
    }

    private fun postOpenAiCompatible(
        endpointUrl: String,
        apiKey: String,
        model: String,
        systemPrompt: String,
        userMessage: String,
        maxTokens: Int
    ): Pair<String?, String?> {
        return runCatching {
            val msgs = JSONArray().apply {
                put(JSONObject().put("role", "system").put("content", systemPrompt))
                synchronized(conversationHistory) {
                    conversationHistory.takeLast(6).forEach { (u, a) ->
                        put(JSONObject().put("role", "user").put("content", u))
                        put(JSONObject().put("role", "assistant").put("content", a))
                    }
                }
                put(JSONObject().put("role", "user").put("content", userMessage))
            }
            val body = JSONObject().apply {
                put("model", model)
                put("messages", msgs)
                put("max_tokens", maxTokens)
                put("temperature", 0.7)
            }
            val conn = (URL(endpointUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 10000
                readTimeout = 18000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Authorization", "Bearer $apiKey")
            }
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            if (conn.responseCode in 200..299) {
                val txt = JSONObject(conn.inputStream.bufferedReader().readText())
                    .optJSONArray("choices")?.optJSONObject(0)
                    ?.optJSONObject("message")?.optString("content")?.trim().orEmpty()
                if (txt.isNotBlank()) { activeModelName = model; txt to null } else null to "Empty AI response"
            } else {
                val err = runCatching { conn.errorStream?.bufferedReader()?.readText() }.getOrNull().orEmpty()
                null to "HTTP ${conn.responseCode}: ${err.take(90)}"
            }
        }.getOrElse { null to "${it.javaClass.simpleName}: ${it.message?.take(70)}" }
    }

    private fun buildSystemPrompt(ctx: Context, telemetry: DeviceTelemetry, gameName: String): String {
        val aiName = PrefsStore.getAiName(ctx)
        val userName = PrefsStore.getUserName(ctx)
        val personality = PrefsStore.getMikaPersonality(ctx)
        val studioTuning = PersonalityStudioStore.toPromptDirective(ctx)
        val mem = MikaMemoryStore.buildMemoryPromptBlock(ctx)
        val socTag = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            "${android.os.Build.SOC_MANUFACTURER} ${android.os.Build.SOC_MODEL}".trim()
        } else android.os.Build.HARDWARE.orEmpty()
        return "Your name is $aiName. The user's name is $userName. ${personality.systemDirective} $studioTuning $mem. " +
            "Current game: ${gameName.ifBlank { "Dashboard" }}. Phone: ${socTag.ifBlank { "Android" }}, ${telemetry.freeRamMb}MB free RAM, ${telemetry.batteryTempC}C, ${telemetry.refreshRateHz}Hz, ${telemetry.pingMs}ms ping, ${telemetry.batteryPct}% battery. " +
            "You have a live 3D body! Append ONE pose tag when appropriate: [POSE:SIT], [POSE:TURN_BACK], [POSE:STAND], [POSE:WAVE], [POSE:DANCE], [POSE:CHEER], [POSE:SLEEPY]. " +
            "If $userName asks to play music, append [SONG: query]. " +
            "If $userName asks to change a gaming setting/mode (hunt, crosshair, crosshair_hide, footstep, netguard, dnd, rgb, graph, aux_line, counter, timer, info_pill, touch_lock, afk_dim, 3dmika, mode_eco, mode_balance, mode_rise, mode_diablo, brightness_up, brightness_down, volume_up, volume_down, fiber_save), append [SET:key=on/off]. " +
            "If $userName shares a personal detail or asks you to remember something, append [REMEMBER: short fact]. " +
            "Never fabricate exact hidden enemy counts or floor heights — only give honest tactical advice from screen cues, audio cues, and settings. " +
            "Always reply in natural, cute, lively Hinglish (max 3 short sentences, no markdown asterisks)."
    }

    private fun extractActionTags(raw: String): Triple<String, Pair<String, Boolean>?, String?> {
        var songQ: String? = null
        val noSong = Regex("\\[SONG:\\s*([^\\]]+)\\]", RegexOption.IGNORE_CASE).replace(raw) { m ->
            songQ = m.groupValues.getOrNull(1)?.trim(); ""
        }
        var setCmd: Pair<String, Boolean>? = null
        val noSet = Regex("\\[SET:\\s*([a-z0-9_]+)\\s*=\\s*(on|off)\\]", RegexOption.IGNORE_CASE).replace(noSong) { m ->
            setCmd = m.groupValues[1].lowercase() to m.groupValues[2].equals("on", true); ""
        }
        return Triple(noSet, setCmd, songQ)
    }

    suspend fun askSmartText(
        ctx: Context,
        question: String,
        telemetry: DeviceTelemetry,
        gameName: String
    ): MikaActionResult = withContext(Dispatchers.IO) {
        val localPose = Mika3DCharacterView.parsePoseCommand(question)
        val settingCmd = parseSettingCommand(question)
        val songQuery = parseSongRequest(question)
        val apiKey = PrefsStore.getGeminiApiKey(ctx)
        val provider = PrefsStore.getAiProvider(ctx)
        val userName = PrefsStore.getUserName(ctx)
        val aiName = PrefsStore.getAiName(ctx)

        if (songQuery != null && apiKey.isBlank()) {
            return@withContext MikaActionResult(
                cleanReply = "Theek hai $userName! '$songQuery' play kar rahi hoon — enjoy karo!",
                pose = Mika3DPose.DANCE,
                songQuery = songQuery
            )
        }
        if (settingCmd != null && apiKey.isBlank()) {
            val st = if (settingCmd.second) "ON" else "OFF"
            val label = settingCmd.first.replace("_", " ").uppercase()
            return@withContext MikaActionResult(
                cleanReply = "Done $userName! $label $st kar diya!",
                pose = Mika3DPose.CHEER,
                settingCommand = settingCmd
            )
        }

        if (apiKey.isBlank()) {
            val offlineReply = when (localPose) {
                Mika3DPose.SIT -> "Lo $userName, cyber chair par baith gayi!"
                Mika3DPose.TURN_BACK -> "Peeche mud gayi $userName! Back design kaisa laga?"
                Mika3DPose.DANCE -> "Booyah dance time $userName!"
                Mika3DPose.STAND -> "Khadi ho gayi $userName, batao kya karna hai!"
                else -> "Hey $userName! Main $aiName hoon (${telemetry.freeRamMb}MB RAM, ${telemetry.batteryTempC}°C). CENTER -> AI mein Gemini/OpenAI/Claude/Groq/DeepSeek/OpenRouter key daal kar live AI bana lo!"
            }
            return@withContext MikaActionResult(offlineReply, localPose, null, settingCmd, songQuery)
        }

        val sysPrompt = buildSystemPrompt(ctx, telemetry, gameName)
        val rawRes = if (provider == AiProvider.GEMINI) {
            val contents = JSONArray().apply {
                put(JSONObject().put("role", "user").put("parts", JSONArray().put(JSONObject().put("text", sysPrompt))))
                put(JSONObject().put("role", "model").put("parts", JSONArray().put(JSONObject().put("text", "Samajh gayi $userName! Main $aiName ready hoon!"))))
                synchronized(conversationHistory) {
                    conversationHistory.takeLast(6).forEach { (u, a) ->
                        put(JSONObject().put("role", "user").put("parts", JSONArray().put(JSONObject().put("text", u))))
                        put(JSONObject().put("role", "model").put("parts", JSONArray().put(JSONObject().put("text", a))))
                    }
                }
                put(JSONObject().put("role", "user").put("parts", JSONArray().put(JSONObject().put("text", question))))
            }
            postGemini(apiKey, contents, 260)
        } else if (provider == AiProvider.CLAUDE) {
            val url = PrefsStore.getCustomBaseUrl(ctx).ifBlank { provider.defaultUrl }
            val model = PrefsStore.getCustomModelName(ctx).ifBlank { provider.defaultModel }
            postAnthropicClaude(url, apiKey, model, sysPrompt, question, 260)
        } else {
            val url = PrefsStore.getCustomBaseUrl(ctx).ifBlank { provider.defaultUrl }
            val model = PrefsStore.getCustomModelName(ctx).ifBlank { provider.defaultModel }
            postOpenAiCompatible(url, apiKey, model, sysPrompt, question, 260)
        }
        DeveloperDiagnostics.log("AI:${provider.id}", if (rawRes.first != null) "200 OK" else (rawRes.second ?: "Error"), 0L, rawRes.first == null)
        DeveloperDiagnostics.recordTokens((question.length + (rawRes.first?.length ?: 0)) / 4)

        val raw = rawRes.first ?: "[${rawRes.second ?: "AI Error"}]"
        if (rawRes.first != null) {
            synchronized(conversationHistory) {
                conversationHistory.add(question to rawRes.first!!)
                if (conversationHistory.size > 8) conversationHistory.removeAt(0)
            }
        }
        val aiPose = Mika3DCharacterView.parsePoseCommand(raw)
        val (noTags, tagSetCmd, tagSongQ) = extractActionTags(raw)
        val (noMem, savedMem) = MikaMemoryStore.extractAndSaveFromReply(ctx, noTags)
        val clean = Mika3DCharacterView.stripPoseTags(noMem)
        MikaActionResult(clean, localPose ?: aiPose, savedMem, settingCmd ?: tagSetCmd, songQuery ?: tagSongQ)
    }

    suspend fun askSmartAudio(
        ctx: Context,
        wavBytes: ByteArray,
        telemetry: DeviceTelemetry,
        gameName: String
    ): MikaActionResult = withContext(Dispatchers.IO) {
        val apiKey = PrefsStore.getGeminiApiKey(ctx)
        val provider = PrefsStore.getAiProvider(ctx)
        if (apiKey.isBlank()) {
            return@withContext MikaActionResult("STUDIO -> AI mein Gemini API key daalo taaki main tumhari voice sun sakun!")
        }
        if (provider != AiProvider.GEMINI) {
            return@withContext MikaActionResult("Direct Voice Audio ke liye STUDIO -> AI mein Google Gemini select karo, ya Chat mein type karo!")
        }
        val sysPrompt = buildSystemPrompt(ctx, telemetry, gameName) +
            " Listen to the attached voice audio carefully. If they ask to play a song, include [SONG: query]. If they ask to toggle a setting like hunt mode/crosshair/footstep/dnd/netguard/rgb/graph, include [SET:name=on/off]."
        val b64 = Base64.encodeToString(wavBytes, Base64.NO_WRAP)
        val parts = JSONArray().apply {
            put(JSONObject().put("text", sysPrompt))
            put(JSONObject().put("inline_data", JSONObject().put("mime_type", "audio/wav").put("data", b64)))
        }
        val contents = JSONArray().put(JSONObject().put("role", "user").put("parts", parts))
        val res = postGemini(apiKey, contents, 260)
        val raw = res.first ?: "[${res.second ?: "Voice AI Error"}]"
        val pose = Mika3DCharacterView.parsePoseCommand(raw)

        // Extract optional [SONG: ...] and [SET:key=on/off] from Gemini voice understanding
        var songQ: String? = null
        val noSong = Regex("\\[SONG:\\s*([^\\]]+)\\]", RegexOption.IGNORE_CASE).replace(raw) { m ->
            songQ = m.groupValues.getOrNull(1)?.trim(); ""
        }
        var setCmd: Pair<String, Boolean>? = null
        val noSet = Regex("\\[SET:\\s*([a-z0-9_]+)\\s*=\\s*(on|off)\\]", RegexOption.IGNORE_CASE).replace(noSong) { m ->
            setCmd = m.groupValues[1].lowercase() to m.groupValues[2].equals("on", true); ""
        }
        val (noMem, savedMem) = MikaMemoryStore.extractAndSaveFromReply(ctx, noSet)
        val clean = Mika3DCharacterView.stripPoseTags(noMem)
        MikaActionResult(clean, pose, savedMem, setCmd, songQ)
    }

    suspend fun analyzeLiveScreenStructured(
        ctx: Context,
        frame: Bitmap?,
        gameName: String,
        telemetry: DeviceTelemetry
    ): ScreenAnalysisResult = withContext(Dispatchers.IO) {
        val userName = PrefsStore.getUserName(ctx)
        var avgLuma = 120f
        if (frame != null && frame.width > 16 && frame.height > 16) {
            var sum = 0L; var cnt = 0
            val sx = (frame.width / 16).coerceAtLeast(1)
            val sy = (frame.height / 12).coerceAtLeast(1)
            for (y in 0 until frame.height step sy) {
                for (x in 0 until frame.width step sx) {
                    val p = frame.getPixel(x, y)
                    sum += (0.299 * Color.red(p) + 0.587 * Color.green(p) + 0.114 * Color.blue(p)).toLong()
                    cnt++
                }
            }
            if (cnt > 0) avgLuma = sum.toFloat() / cnt
        }
        val isDark = frame != null && avgLuma < 68f
        val isHot = telemetry.batteryTempC >= 39.8f

        val apiKey = PrefsStore.getGeminiApiKey(ctx)
        if (frame != null && apiKey.isNotBlank() && PrefsStore.getAiProvider(ctx) == AiProvider.GEMINI) {
            val scaled = if (frame.width > 640) Bitmap.createScaledBitmap(frame, 640, (frame.height * 640f / frame.width).toInt().coerceAtLeast(1), true) else frame
            val baos = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, 70, baos)
            val b64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
            val prompt = "You are ${PrefsStore.getAiName(ctx)} watching $userName's live screen in ${gameName.ifBlank { "a mobile game" }} " +
                "(luma=${avgLuma.toInt()}, ${telemetry.batteryTempC}C, ${telemetry.freeRamMb}MB RAM, ${telemetry.pingMs}ms ping). " +
                "Analyze darkness, visible threats, HP, minimap. Do NOT invent hidden enemies. If dark, offer Hunt Mode filter to $userName. Reply in 1 sharp Hinglish sentence (max 18 words)."
            val parts = JSONArray().apply {
                put(JSONObject().put("text", prompt))
                put(JSONObject().put("inline_data", JSONObject().put("mime_type", "image/jpeg").put("data", b64)))
            }
            val contents = JSONArray().put(JSONObject().put("role", "user").put("parts", parts))
            val cloud = postGemini(apiKey, contents, 160).first
            if (!cloud.isNullOrBlank()) {
                return@withContext ScreenAnalysisResult(cloud, avgLuma, isDark || cloud.contains("hunt", true) || cloud.contains("filter", true), isHot)
            }
        }
        val msg = when {
            isDark -> "$userName, screen dark hai (${avgLuma.toInt()} luma)! Hunt Night Filter apply kar doon taaki visibility clear ho?"
            isHot -> "$userName, phone ${"%.1f".format(telemetry.batteryTempC)}°C garam ho raha hai — Brightness kam ya ECO mode laga lo!"
            else -> "$userName, ${telemetry.refreshRateHz}Hz smooth chal raha hai — Footstep EQ + cover hold rakho!"
        }
        ScreenAnalysisResult(msg, avgLuma, isDark, isHot)
    }

    suspend fun analyzeLiveScreen(
        ctx: Context,
        frame: Bitmap?,
        gameName: String,
        telemetry: DeviceTelemetry
    ): String = analyzeLiveScreenStructured(ctx, frame, gameName, telemetry).message

    suspend fun generateAutonomousRemark(ctx: Context, telemetry: DeviceTelemetry, gameName: String): Pair<String, Mika3DPose> = withContext(Dispatchers.IO) {
        val userName = PrefsStore.getUserName(ctx)
        val res = askSmartText(
            ctx = ctx,
            question = "Initiate ONE spontaneous, fun 1-sentence remark on your own to $userName while watching them.",
            telemetry = telemetry,
            gameName = gameName
        )
        res.cleanReply to (res.pose ?: listOf(Mika3DPose.WAVE, Mika3DPose.SIT, Mika3DPose.CHEER).random())
    }

    private fun postAnthropicClaude(
        endpointUrl: String,
        apiKey: String,
        model: String,
        systemPrompt: String,
        userText: String,
        maxTokens: Int
    ): Pair<String?, String?> {
        return runCatching {
            val conn = (URL(endpointUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 14000
                readTimeout = 20000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("x-api-key", apiKey)
                setRequestProperty("anthropic-version", "2023-06-01")
            }
            val payload = JSONObject().apply {
                put("model", model)
                put("max_tokens", maxTokens)
                put("system", systemPrompt)
                put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", userText)))
            }
            OutputStreamWriter(conn.outputStream).use { it.write(payload.toString()) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.let { BufferedReader(InputStreamReader(it)).use { r -> r.readText() } }.orEmpty()
            conn.disconnect()
            if (code in 200..299) {
                val arr = JSONObject(body).optJSONArray("content")
                val txt = arr?.optJSONObject(0)?.optString("text")?.trim().orEmpty()
                if (txt.isNotBlank()) {
                    activeModelName = model
                    txt to null
                } else null to "Empty Claude reply"
            } else null to "HTTP $code: ${body.take(80)}"
        }.getOrElse { null to "${it.javaClass.simpleName}: ${it.message?.take(70)}" }
    }

    fun testConnection(ctx: Context): String {
        val key = PrefsStore.getGeminiApiKey(ctx)
        val provider = PrefsStore.getAiProvider(ctx)
        if (key.isBlank()) return "No API key configured for ${provider.label}. Add key in STUDIO -> AI."
        val start = System.currentTimeMillis()
        val res = when (provider) {
            AiProvider.GEMINI -> {
                val contents = JSONArray().put(JSONObject().put("role", "user").put("parts", JSONArray().put(JSONObject().put("text", "Reply with only: OK"))))
                postGemini(key, contents, 24)
            }
            AiProvider.CLAUDE -> postAnthropicClaude(PrefsStore.getCustomBaseUrl(ctx).ifBlank { provider.defaultUrl }, key, PrefsStore.getCustomModelName(ctx).ifBlank { provider.defaultModel }, "Reply OK.", "Ping", 24)
            else -> postOpenAiCompatible(PrefsStore.getCustomBaseUrl(ctx).ifBlank { provider.defaultUrl }, key, PrefsStore.getCustomModelName(ctx).ifBlank { provider.defaultModel }, "Reply OK.", "Ping", 24)
        }
        val ms = System.currentTimeMillis() - start
        val ok = res.first != null
        DeveloperDiagnostics.log("TEST:${provider.id}", if (ok) "Connected ($activeModelName)" else (res.second ?: "Failed"), ms, !ok)
        return if (ok) "OK • ${provider.label} ($activeModelName) • ${ms}ms" else "FAILED (${ms}ms): ${res.second}"
    }

    fun analyzeCameraPhoto(ctx: Context, bitmap: android.graphics.Bitmap, question: String): String {
        val key = PrefsStore.getGeminiApiKey(ctx)
        val provider = PrefsStore.getAiProvider(ctx)
        if (key.isBlank()) return "Companion Camera AI Vision ke liye STUDIO -> AI mein Gemini API key add karo."
        if (provider != AiProvider.GEMINI) return "Direct camera photo analysis currently uses Google Gemini Vision. Switch provider to Gemini in STUDIO -> AI."
        val baos = java.io.ByteArrayOutputStream()
        bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 78, baos)
        val b64 = android.util.Base64.encodeToString(baos.toByteArray(), android.util.Base64.NO_WRAP)
        val parts = JSONArray()
            .put(JSONObject().put("text", "You are ${PrefsStore.getAiName(ctx)}. Answer accurately in natural Hinglish. If uncertain, say so clearly. Question: $question"))
            .put(JSONObject().put("inline_data", JSONObject().put("mime_type", "image/jpeg").put("data", b64)))
        val contents = JSONArray().put(JSONObject().put("role", "user").put("parts", parts))
        val start = System.currentTimeMillis()
        val res = postGemini(key, contents, 320)
        val ms = System.currentTimeMillis() - start
        DeveloperDiagnostics.log("CAMERA_VISION", if (res.first != null) "200 OK" else (res.second ?: "Err"), ms, res.first == null)
        return res.first ?: "Vision Error: ${res.second}"
    }

}
