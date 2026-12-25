package com.mika.ai.os

import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.ClipData
import android.content.ClipboardManager
import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.widget.EditText
import android.widget.ScrollView
import androidx.core.content.ContextCompat
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.media.audiofx.LoudnessEnhancer
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

class GameOverlayService : Service() {

    private lateinit var wm: WindowManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val mainHandler = Handler(Looper.getMainLooper())

    private var edgeHandleView: View? = null
    private var leftWingView: View? = null
    private var rightWingView: View? = null
    private var crosshairView: CrosshairCanvasView? = null
    private var huntFilterView: View? = null
    private var stopwatchView: TextView? = null
    private var touchShieldView: View? = null
    private var afkDimView: View? = null
    private var mikaBubbleView: ImageView? = null
    private var mikaBubbleParams: WindowManager.LayoutParams? = null
    private var mikaIdleAnim: AnimatorSet? = null
    private var mikaToastView: View? = null
    private var rgbEdgeView: View? = null
    private var liveGraphView: LiveTelemetryGraphView? = null
    private var auxLineView: View? = null
    private var counterView: View? = null
    private var bottomPillView: TextView? = null
    private var huntSuggestionView: View? = null
    private var pendingHuntSuggestionUntilMs: Long = 0L
    private var counterValue: Int = 0
    private var sessionMinutes: Int = 0
    private var breakAlerted: Boolean = false
    private var chargeAlerted: Boolean = false
    private var mika3DContainer: View? = null
    private var mika3DCharView: Mika3DCharacterView? = null
    private var mika3DSizeDp: Int = 165
    private var autonomousTickCount: Int = 0
    private var miniChatView: View? = null
    private var overlaySpeechRecognizer: SpeechRecognizer? = null

    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var footstepBoostLevel = 0 // 0=OFF, 1=+6dB, 2=+12dB

    private var tvLeftStats: TextView? = null
    private var btnMode: TextView? = null
    private var btnCrossStyle: TextView? = null
    private var btnCrossHide: TextView? = null
    private var btnCrossSize: TextView? = null
    private var btnHuntMode: TextView? = null
    private var btnTimer: TextView? = null
    private var btnFootstep: TextView? = null
    private var btnNetGuard: TextView? = null
    private var btnDnd: TextView? = null
    private var btnAutoCoach: TextView? = null
    private var btnMikaSize: TextView? = null
    private var btnVoice: TextView? = null

    private var mikaVoice: MikaVoice? = null
    private var currentCrosshairStyle = CrosshairStyle.OFF
    private var currentCrosshairColorIdx = 0
    private var currentCrosshairScaleIdx = 1
    private var huntModeIdx = 0
    private var timerRunning = false
    private var timerSeconds = 0
    private var currentGameName = ""
    private var currentGamePkg = ""
    private var currentMode = PerformanceMode.GT_PRO
    private var lastTelemetry = DeviceTelemetry()
    private var lastPingMs = 45
    private var isScanning = false
    private var lastShieldTapMs = 0L

    private val crosshairColors = intArrayOf(
        Color.parseColor("#2EE6D6"),
        Color.parseColor("#FF3B5C"),
        Color.parseColor("#4ADE80"),
        Color.parseColor("#FACC15")
    )
    private val crosshairScales = floatArrayOf(0.75f, 1.0f, 1.35f)
    private val crosshairScaleLabels = arrayOf("S", "M", "L")

    private fun modeAccentInt(): Int = currentMode.accentHex.toInt()
    private fun modeAccentHex(): String = String.format("#%06X", 0xFFFFFF and modeAccentInt())
    private fun modeStrokeHex(): String = String.format("#CC%06X", 0xFFFFFF and modeAccentInt())

    companion object {
        const val ACTION_START = "com.mika.ai.os.OVERLAY_START"
        const val ACTION_STOP = "com.mika.ai.os.OVERLAY_STOP"
        const val EXTRA_GAME_NAME = "game_name"
        const val EXTRA_GAME_PKG = "game_pkg"
        const val EXTRA_CROSSHAIR = "crosshair_style"
        const val EXTRA_MODE = "perf_mode"

        private const val CHANNEL_ID = "lavaturbo_hud_channel"
        private const val NOTIF_ID = 2101

        @Volatile
        var isRunning: Boolean = false
            private set
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        mikaVoice = MikaVoice(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            removeAllViews()
            stopSelf()
            return START_NOT_STICKY
        }

        startForegroundHud()

        currentGameName = intent?.getStringExtra(EXTRA_GAME_NAME).orEmpty()
        currentGamePkg = intent?.getStringExtra(EXTRA_GAME_PKG).orEmpty()
        val styleName = intent?.getStringExtra(EXTRA_CROSSHAIR)
        if (!styleName.isNullOrBlank()) {
            currentCrosshairStyle = CrosshairStyle.entries.firstOrNull { it.name == styleName }
                ?: CrosshairStyle.OFF
        }
        val modeName = intent?.getStringExtra(EXTRA_MODE)
        if (!modeName.isNullOrBlank()) {
            currentMode = PerformanceMode.entries.firstOrNull { it.id == modeName }
                ?: PrefsStore.getMode(this)
        } else {
            currentMode = PrefsStore.getMode(this)
        }
        footstepBoostLevel = PrefsStore.getFootstepLevel(this)

        if (edgeHandleView == null) {
            showEdgeHandle()
        } else {
            (edgeHandleView as? TextView)?.apply {
                text = "${currentMode.title.take(3)} ▸"
                background = liquidGlassDrawable("#CC0D1019", modeStrokeHex(), 12)
            }
        }
        if (PrefsStore.isBubbleEnabled(this)) {
            if (mikaBubbleView == null) showMikaBubble() else applyMikaSizeAndMood()
        } else {
            hideMikaBubble()
        }
        syncRgbEdgeGlow()
        syncLiveGraphOverlay()
        syncMika3DOverlay()
        syncAuxLineOverlay()
        syncCounterOverlay()
        syncBottomInfoPill()
        updateCrosshairView()
        startLoops()
        isRunning = true
        return START_STICKY
    }

    private fun startForegroundHud() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(
                CHANNEL_ID,
                "Mika AI Dual-Wing HUD",
                NotificationManager.IMPORTANCE_LOW
            )
            nm.createNotificationChannel(ch)
        }
        val notif = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
            .setContentTitle("Mika AI v4.0 Cockpit Active")
            .setContentText("RedMagic Cockpit, Footstep Boost & Living Mika AI")
            .setSmallIcon(R.mipmap.ic_launcher)
            .setOngoing(true)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, notif)
        }
    }

    private fun dp(v: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics
    ).toInt()

    private fun liquidGlassDrawable(
        fillHex: String = "#E0091224",
        strokeHex: String = "#BB38BDF8",
        radiusDp: Int = 18
    ): GradientDrawable {
        return GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(
                Color.parseColor("#EB162846"),
                Color.parseColor(fillHex)
            )
        ).apply {
            cornerRadius = dp(radiusDp).toFloat()
            setStroke(dp(1), Color.parseColor(strokeHex))
        }
    }

    private fun showEdgeHandle() {
        val pill = TextView(this).apply {
            text = "${currentMode.title.take(3)} ▸"
            setTextColor(Color.WHITE)
            textSize = 10.5f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(14), dp(8), dp(14))
            background = liquidGlassDrawable("#CC0D1019", modeStrokeHex(), 12)
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.START or Gravity.CENTER_VERTICAL
            x = 0
            y = -dp(36)
        }

        var initialY = 0
        var initialTouchY = 0f
        var moved = false
        pill.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialY = params.y
                    initialTouchY = event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dy = (event.rawY - initialTouchY).toInt()
                    if (abs(dy) > 10) moved = true
                    params.y = initialY + dy
                    runCatching { wm.updateViewLayout(pill, params) }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) toggleDualWingCockpit()
                    true
                }
                else -> false
            }
        }

        edgeHandleView = pill
        runCatching { wm.addView(pill, params) }
    }

    private fun showMikaBubble() {
        if (mikaBubbleView != null) return
        val avatar = ImageView(this).apply {
            setImageResource(currentMikaBadgeRes())
            scaleType = ImageView.ScaleType.CENTER_CROP
            elevation = dp(8).toFloat()
        }

        val size = dp(PrefsStore.getMikaSize(this).dpSize)
        val params = WindowManager.LayoutParams(
            size,
            size,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.END or Gravity.TOP
            x = dp(16)
            y = dp(72)
        }

        var initX = 0
        var initY = 0
        var touchX = 0f
        var touchY = 0f
        var moved = false
        var downTime = 0L

        avatar.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initX = params.x
                    initY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    moved = false
                    downTime = SystemClock.uptimeMillis()
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (touchX - event.rawX).toInt()
                    val dy = (event.rawY - touchY).toInt()
                    if (abs(dx) > 12 || abs(dy) > 12) moved = true
                    params.x = (initX + dx).coerceAtLeast(0)
                    params.y = (initY + dy).coerceAtLeast(0)
                    runCatching { wm.updateViewLayout(avatar, params) }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    val heldMs = SystemClock.uptimeMillis() - downTime
                    if (!moved) {
                        if (heldMs >= 520L) {
                            cycleMikaSizeLive()
                        } else {
                            playMikaHappyBounce()
                            triggerMikaScan()
                        }
                    }
                    true
                }
                else -> false
            }
        }

        mikaBubbleView = avatar
        mikaBubbleParams = params
        runCatching { wm.addView(avatar, params) }
        startMikaIdleAnimation(avatar)
    }

    private fun startMikaIdleAnimation(view: View) {
        mikaIdleAnim?.cancel()
        val sx = ObjectAnimator.ofFloat(view, "scaleX", 0.96f, 1.04f).apply {
            duration = 1700L
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            interpolator = AccelerateDecelerateInterpolator()
        }
        val sy = ObjectAnimator.ofFloat(view, "scaleY", 0.96f, 1.04f).apply {
            duration = 1700L
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            interpolator = AccelerateDecelerateInterpolator()
        }
        mikaIdleAnim = AnimatorSet().apply {
            playTogether(sx, sy)
            start()
        }
    }

    private fun playMikaHappyBounce() {
        val v = mikaBubbleView ?: return
        v.setImageResource(R.drawable.mika_badge_happy)
        ObjectAnimator.ofFloat(v, "rotation", 0f, -10f, 10f, 0f).apply {
            duration = 460L
            start()
        }
        mainHandler.postDelayed({
            mikaBubbleView?.setImageResource(currentMikaBadgeRes())
        }, 2200L)
    }

    private fun currentMikaBadgeRes(): Int {
        return when {
            lastTelemetry.batteryTempC >= 41.5f || lastTelemetry.freeRamMb in 1..720 || currentMode == PerformanceMode.DIABLO ->
                R.drawable.mika_badge_alert
            else -> R.drawable.mika_badge
        }
    }

    private fun cycleMikaSizeLive() {
        val cur = PrefsStore.getMikaSize(this)
        val next = MikaSizeTier.entries[(MikaSizeTier.entries.indexOf(cur) + 1) % MikaSizeTier.entries.size]
        PrefsStore.setMikaSize(this, next)
        applyMikaSizeAndMood()
        btnMikaSize?.text = "MIKA: ${next.label}"
        val msg = when (next) {
            MikaSizeTier.SMALL -> "Chhoti Ninja Mika mode! Screen bilkul clear rahegi!"
            MikaSizeTier.MEDIUM -> "Medium Mika size set! Perfect balance!"
            MikaSizeTier.LARGE -> "Badi Mika mode! Ab main aur paas se guide karungi!"
        }
        playMikaHappyBounce()
        showMikaCallout(msg, speak = PrefsStore.isVoiceEnabled(this))
    }

    private fun applyMikaSizeAndMood() {
        val v = mikaBubbleView ?: return
        val p = mikaBubbleParams ?: return
        val px = dp(PrefsStore.getMikaSize(this).dpSize)
        p.width = px
        p.height = px
        v.setImageResource(currentMikaBadgeRes())
        runCatching { wm.updateViewLayout(v, p) }
    }

    private fun hideMikaBubble() {
        mikaIdleAnim?.cancel()
        mikaIdleAnim = null
        mikaBubbleView?.let { runCatching { wm.removeView(it) } }
        mikaBubbleView = null
        mikaBubbleParams = null
    }

    private fun triggerMikaScan() {
        if (isScanning) return
        isScanning = true
        showMikaCallout("Mika scanning live screen...", speak = false)

        scope.launch {
            val frame = withContext(Dispatchers.Default) {
                ScreenVisionService.grabLatestFrame()
            }
            val result = MikaAiBrain.analyzeLiveScreenStructured(
                ctx = this@GameOverlayService,
                frame = frame,
                gameName = currentGameName,
                telemetry = lastTelemetry
            )
            frame?.recycle()
            showMikaCallout(result.message, speak = PrefsStore.isVoiceEnabled(this@GameOverlayService))
            if (result.recommendHuntFilter && huntModeIdx == 0) {
                pendingHuntSuggestionUntilMs = System.currentTimeMillis() + 18_000L
                showHuntFilterPrompt()
            }
            isScanning = false
        }
    }

    private fun dismissHuntSuggestion() {
        huntSuggestionView?.let { runCatching { wm.removeView(it) } }
        huntSuggestionView = null
    }

    private fun showHuntFilterPrompt() {
        dismissHuntSuggestion()
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(6), dp(10), dp(6))
            background = liquidGlassDrawable("#EB0E121D", "#CCF59E0B", 16)
        }
        val applyBtn = makeGlassButton("👁 APPLY HUNT FILTER", "#5522C55E") {
            pendingHuntSuggestionUntilMs = 0L
            huntModeIdx = 0
            cycleHuntMode()
            btnHuntMode?.text = huntLabel()
            dismissHuntSuggestion()
            showMikaCallout("Hunt Night Filter ON! Visibility clear!", speak = PrefsStore.isVoiceEnabled(this))
        }
        val skipBtn = makeGlassButton("✕", "#33FF3B5C") {
            pendingHuntSuggestionUntilMs = 0L
            dismissHuntSuggestion()
        }
        row.addView(applyBtn)
        row.addView(skipBtn)
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = dp(92)
        }
        huntSuggestionView = row
        runCatching { wm.addView(row, lp) }
        mainHandler.postDelayed({ dismissHuntSuggestion() }, 18_000L)
    }

    private fun showMikaCallout(message: String, speak: Boolean) {
        mikaToastView?.let { runCatching { wm.removeView(it) } }
        mikaToastView = null

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(7), dp(14), dp(7))
            background = liquidGlassDrawable("#EB0E121D", modeStrokeHex(), 18)
        }

        val img = ImageView(this).apply {
            setImageResource(currentMikaBadgeRes())
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34)).apply {
                marginEnd = dp(9)
            }
        }
        val tv = TextView(this).apply {
            text = "MIKA SPACE  •  $message"
            setTextColor(Color.WHITE)
            textSize = 11.5f
            maxLines = 2
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        row.addView(img)
        row.addView(tv)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = dp(44)
        }

        mikaToastView = row
        runCatching { wm.addView(row, params) }

        if (speak) mikaVoice?.speak(message)

        mainHandler.removeCallbacksAndMessages("hide_toast")
        mainHandler.postAtTime({
            mikaToastView?.let { runCatching { wm.removeView(it) } }
            mikaToastView = null
        }, "hide_toast", SystemClock.uptimeMillis() + 5500L)
    }

    private fun toggleDualWingCockpit() {
        if (leftWingView != null || rightWingView != null) {
            closeDualWingCockpit()
            return
        }
        showLeftWing()
        showRightWing()
    }

    private fun closeDualWingCockpit() {
        leftWingView?.let { runCatching { wm.removeView(it) } }
        rightWingView?.let { runCatching { wm.removeView(it) } }
        leftWingView = null
        rightWingView = null
    }

    private fun showLeftWing() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(11), dp(10), dp(11), dp(10))
            background = liquidGlassDrawable("#EB0F121D", modeStrokeHex(), 18)
        }

        val header = TextView(this).apply {
            text = "MIKA SPACE  •  ${currentMode.title} WING"
            setTextColor(modeAccentInt())
            textSize = 10.2f
            typeface = Typeface.DEFAULT_BOLD
        }
        root.addView(header)

        tvLeftStats = TextView(this).apply {
            text = formatStats(lastTelemetry)
            setTextColor(Color.WHITE)
            textSize = 10f
            typeface = Typeface.MONOSPACE
            setPadding(0, dp(4), 0, dp(6))
        }
        root.addView(tvLeftStats)

        // Live 4-Mode Switcher (Eco -> Balance -> Rise -> Diablo)
        btnMode = makeGlassButton("⚡ MODE: ${currentMode.title} (${currentMode.badgeTag})", "#33${modeAccentHex().removePrefix("#")}") {
            val all = PerformanceMode.entries
            currentMode = all[(all.indexOf(currentMode) + 1) % all.size]
            PrefsStore.setMode(this, currentMode)
            syncRgbEdgeGlow()
            (edgeHandleView as? TextView)?.apply {
                text = "${currentMode.title.take(3)} ▸"
                background = liquidGlassDrawable("#CC0D1019", modeStrokeHex(), 12)
            }
            closeDualWingCockpit()
            showLeftWing()
            showRightWing()
            showMikaCallout("${currentMode.title} mode active!", speak = false)
        }
        val mLp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(5) }
        root.addView(btnMode, mLp)

        val r1 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 0, 0, dp(5))
        }
        btnTimer = makeGlassButton(if (stopwatchView != null) "⏱ TIMER: ON" else "⏱ TIMER", "#2E2EE6D6") {
            toggleStopwatch()
            btnTimer?.text = if (stopwatchView != null) "⏱ TIMER: ON" else "⏱ TIMER"
        }
        btnHuntMode = makeGlassButton(huntLabel(), "#2E4ADE80") {
            cycleHuntMode()
            btnHuntMode?.text = huntLabel()
        }
        addRowButtons(r1, btnTimer!!, btnHuntMode!!)
        root.addView(r1)

        val r2 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 0, 0, dp(5))
        }
        btnCrossStyle = makeGlassButton("AIM: ${currentCrosshairStyle.label}", "#2EFF3B5C") {
            val nextIdx = (CrosshairStyle.entries.indexOf(currentCrosshairStyle) + 1) % CrosshairStyle.entries.size
            currentCrosshairStyle = CrosshairStyle.entries[nextIdx]
            btnCrossStyle?.text = "AIM: ${currentCrosshairStyle.label}"
            updateCrosshairView()
        }
        val btnAimColor = makeGlassButton("CLR", "#2E38BDF8") {
            currentCrosshairColorIdx = (currentCrosshairColorIdx + 1) % crosshairColors.size
            if (currentCrosshairStyle == CrosshairStyle.OFF) {
                currentCrosshairStyle = CrosshairStyle.GT_RING
                btnCrossStyle?.text = "AIM: ${currentCrosshairStyle.label}"
            }
            updateCrosshairView()
        }
        btnCrossHide = makeGlassButton(if (PrefsStore.getEnergyCube(this).crosshairQuickHide) "SHOW" else "HIDE", "#2EFACC15") {
            val ec = PrefsStore.getEnergyCube(this)
            val next = ec.copy(crosshairQuickHide = !ec.crosshairQuickHide)
            PrefsStore.saveEnergyCube(this, next)
            btnCrossHide?.text = if (next.crosshairQuickHide) "SHOW" else "HIDE"
            updateCrosshairView()
        }
        btnCrossSize = makeGlassButton(crosshairScaleLabels[currentCrosshairScaleIdx], "#2EA78BFA") {
            currentCrosshairScaleIdx = (currentCrosshairScaleIdx + 1) % crosshairScales.size
            btnCrossSize?.text = crosshairScaleLabels[currentCrosshairScaleIdx]
            updateCrosshairView()
        }
        addRowButtons(r2, btnCrossStyle!!, btnAimColor, btnCrossHide!!, btnCrossSize!!)
        root.addView(r2)

        val rAux = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 0, 0, dp(5))
        }
        val ecNow = PrefsStore.getEnergyCube(this)
        val btnAux = makeGlassButton(if (ecNow.auxiliaryLineEnabled) "AUX: ON" else "AUX: OFF", if (ecNow.auxiliaryLineEnabled) "#44F59E0B" else "#22FFFFFF") {
            val next = PrefsStore.getEnergyCube(this).let { it.copy(auxiliaryLineEnabled = !it.auxiliaryLineEnabled) }
            PrefsStore.saveEnergyCube(this, next)
            syncAuxLineOverlay()
            closeDualWingCockpit()
            showMikaCallout(if (next.auxiliaryLineEnabled) "Auxiliary Range Lines ON!" else "Auxiliary Lines OFF", speak = false)
        }
        val btnCnt = makeGlassButton(if (ecNow.counterOverlayEnabled) "COUNT: ON" else "COUNT: OFF", if (ecNow.counterOverlayEnabled) "#4438BDF8" else "#22FFFFFF") {
            val next = PrefsStore.getEnergyCube(this).let { it.copy(counterOverlayEnabled = !it.counterOverlayEnabled) }
            PrefsStore.saveEnergyCube(this, next)
            syncCounterOverlay()
            closeDualWingCockpit()
            showMikaCallout(if (next.counterOverlayEnabled) "Event Counter ON!" else "Event Counter OFF", speak = false)
        }
        addRowButtons(rAux, btnAux, btnCnt)
        root.addView(rAux)

        // Pro Footstep Audio Booster (LoudnessEnhancer)
        btnFootstep = makeGlassButton(footstepLabel(), "#33F97316") {
            cycleFootstepBoost()
            btnFootstep?.text = footstepLabel()
        }
        val fLp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(6) }
        root.addView(btnFootstep, fLp)

        val bLabel = TextView(this).apply {
            text = "☀ BRIGHTNESS LOCK"
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 9.5f
            typeface = Typeface.DEFAULT_BOLD
        }
        root.addView(bLabel)

        val currentB = runCatching {
            Settings.System.getInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS)
        }.getOrDefault(150)

        val seekB = SeekBar(this).apply {
            max = 255
            progress = currentB
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, value: Int, fromUser: Boolean) {
                    if (fromUser && Settings.System.canWrite(this@GameOverlayService)) {
                        runCatching {
                            Settings.System.putInt(
                                contentResolver,
                                Settings.System.SCREEN_BRIGHTNESS_MODE,
                                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
                            )
                            Settings.System.putInt(
                                contentResolver,
                                Settings.System.SCREEN_BRIGHTNESS,
                                value.coerceIn(15, 255)
                            )
                        }
                    }
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }
        root.addView(seekB)

        val params = WindowManager.LayoutParams(
            dp(266),
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.START or Gravity.CENTER_VERTICAL
            x = dp(46)
            y = 0
        }

        val graphOn = PrefsStore.isLiveGraphEnabled(this)
        root.addView(makeGlassButton(if (graphOn) "📊 FPS/PING GRAPH: ON" else "📊 FPS/PING GRAPH: OFF", if (graphOn) "#444ADE80" else "#22FFFFFF") {
            val next = !PrefsStore.isLiveGraphEnabled(this)
            PrefsStore.setLiveGraphEnabled(this, next)
            syncLiveGraphOverlay()
            closeDualWingCockpit()
            showMikaCallout(if (next) "Live FPS & Ping Graph ON!" else "Live Graph OFF", speak = false)
        })
        val pillOn = ecNow.infoPillEnabled
        root.addView(makeGlassButton(if (pillOn) "ℹ INFO PILL: ON" else "ℹ INFO PILL: OFF", if (pillOn) "#44F59E0B" else "#22FFFFFF") {
            val next = PrefsStore.getEnergyCube(this).let { it.copy(infoPillEnabled = !it.infoPillEnabled) }
            PrefsStore.saveEnergyCube(this, next)
            syncBottomInfoPill()
            closeDualWingCockpit()
            showMikaCallout(if (next.infoPillEnabled) "Bottom Info Pill ON!" else "Bottom Info Pill OFF", speak = false)
        })
        val rgbOn = PrefsStore.isRgbEdgeGlowEnabled(this)
        root.addView(makeGlassButton(if (rgbOn) "🌈 LED EDGE: ON" else "🌈 LED EDGE: OFF", if (rgbOn) "#4438BDF8" else "#22FFFFFF") {
            val next = !PrefsStore.isRgbEdgeGlowEnabled(this)
            PrefsStore.setRgbEdgeGlowEnabled(this, next)
            syncRgbEdgeGlow()
            closeDualWingCockpit()
            showMikaCallout(if (next) "Mode LED Edge Glow ON!" else "LED Edge Glow OFF", speak = false)
        })
        val scrollWrap = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            addView(root)
        }
        params.height = dp(312)
        leftWingView = scrollWrap
        runCatching { wm.addView(scrollWrap, params) }
    }

    private fun showRightWing() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(11), dp(10), dp(11), dp(10))
            background = liquidGlassDrawable("#EB0F121D", modeStrokeHex(), 18)
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val title = TextView(this).apply {
            text = "TACTICAL CONTROLS"
            setTextColor(modeAccentInt())
            textSize = 10.2f
            typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val btnClose = makeGlassButton("✕", "#44FF3B5C") { closeDualWingCockpit() }
        header.addView(title)
        header.addView(btnClose)
        root.addView(header)

        val appRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(6), 0, dp(6))
        }
        val bWa = makeGlassButton("WA", "#3322C55E") { launchQuickApp("com.whatsapp") }
        val bYt = makeGlassButton("YT", "#33EF4444") { launchQuickApp("com.google.android.youtube") }
        val bChr = makeGlassButton("WEB", "#3338BDF8") { launchQuickApp("com.android.chrome") }
        val bMika = makeGlassButton("👁 SCAN", "#442EE6D6") {
            closeDualWingCockpit()
            playMikaHappyBounce()
            triggerMikaScan()
        }
        addRowButtons(appRow, bWa, bYt, bChr, bMika)
        root.addView(appRow)

        val g1 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 0, 0, dp(5))
        }
        btnNetGuard = makeGlassButton(netGuardLabel(), "#2E38BDF8") { toggleNetGuardFromDock() }
        btnDnd = makeGlassButton(dndLabel(), "#2E818CF8") { toggleDndFromDock() }
        addRowButtons(g1, btnNetGuard!!, btnDnd!!)
        root.addView(g1)

        val g2 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 0, 0, dp(5))
        }
        val btnLock = makeGlassButton("TOUCH LOCK", "#2EFF7A18") {
            closeDualWingCockpit()
            showTouchShield()
        }
        val btnAfk = makeGlassButton("AFK DIM", "#2EA78BFA") {
            closeDualWingCockpit()
            showAfkDimmer()
        }
        addRowButtons(g2, btnLock, btnAfk)
        root.addView(g2)

        val g3 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 0, 0, dp(7))
        }
        btnMikaSize = makeGlassButton("MIKA: ${PrefsStore.getMikaSize(this).label}", "#2EFF3B5C") {
            cycleMikaSizeLive()
        }
        btnAutoCoach = makeGlassButton(autoCoachLabel(), "#2EFACC15") {
            val next = !PrefsStore.isAutoCoachEnabled(this)
            PrefsStore.setAutoCoachEnabled(this, next)
            btnAutoCoach?.text = autoCoachLabel()
        }
        btnVoice = makeGlassButton(if (PrefsStore.isVoiceEnabled(this)) "🔊 ON" else "🔇 OFF", "#2E2EE6D6") {
            val next = !PrefsStore.isVoiceEnabled(this)
            PrefsStore.setVoiceEnabled(this, next)
            btnVoice?.text = if (next) "🔊 ON" else "🔇 OFF"
        }
        addRowButtons(g3, btnMikaSize!!, btnAutoCoach!!, btnVoice!!)
        root.addView(g3)

        val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val maxVol = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val curVol = am.getStreamVolume(AudioManager.STREAM_MUSIC)

        val vLabel = TextView(this).apply {
            text = "🔊 GAME VOLUME"
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 9.5f
            typeface = Typeface.DEFAULT_BOLD
        }
        root.addView(vLabel)

        val seekV = SeekBar(this).apply {
            max = maxVol
            progress = curVol
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, value: Int, fromUser: Boolean) {
                    if (fromUser) {
                        runCatching { am.setStreamVolume(AudioManager.STREAM_MUSIC, value, 0) }
                    }
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }
        root.addView(seekV)

        val params = WindowManager.LayoutParams(
            dp(258),
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            x = dp(12)
            y = 0
        }

        root.addView(makeGlassButton("💬 MIKA CHAT + MIC", "#4438BDF8") {
            closeDualWingCockpit()
            showInGameMiniChat()
        })
        val m3dOn = PrefsStore.isMika3DOverlayEnabled(this)
        root.addView(makeGlassButton(if (m3dOn) "🧊 3D MIKA AVATAR: ON" else "🧊 3D MIKA AVATAR: OFF", if (m3dOn) "#44F472B6" else "#22FFFFFF") {
            val next = !PrefsStore.isMika3DOverlayEnabled(this)
            PrefsStore.setMika3DOverlayEnabled(this, next)
            syncMika3DOverlay()
            closeDualWingCockpit()
            showMikaCallout(if (next) "3D Interactive Mika Hologram ON! Drag to rotate or resize!" else "3D Mika Avatar OFF", speak = false)
        })
        val poseRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        poseRow.addView(makeGlassButton("🪑 SIT", "#3338BDF8") {
            PrefsStore.setMika3DOverlayEnabled(this, true)
            syncMika3DOverlay()
            apply3DPoseAndSpeak(Mika3DPose.SIT, "Baith gayi Commander!", speak = true)
            closeDualWingCockpit()
        })
        poseRow.addView(makeGlassButton("↩ BACK", "#33F472B6") {
            PrefsStore.setMika3DOverlayEnabled(this, true)
            syncMika3DOverlay()
            apply3DPoseAndSpeak(Mika3DPose.TURN_BACK, "Peeche mud gayi!", speak = true)
            closeDualWingCockpit()
        })
        poseRow.addView(makeGlassButton("💃 DANCE", "#334ADE80") {
            PrefsStore.setMika3DOverlayEnabled(this, true)
            syncMika3DOverlay()
            apply3DPoseAndSpeak(Mika3DPose.DANCE, "Booyah dance time!", speak = true)
            closeDualWingCockpit()
        })
        root.addView(poseRow)
        root.addView(makeGlassButton("📋 MACRO: RUSH COVER!", "#33A78BFA") {
            copySquadCallout("Enemy spotted! Rush together, cover me!")
            closeDualWingCockpit()
        })
        root.addView(makeGlassButton("📝 FIBER SAVE CLIPBOARD", "#3322C55E") {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            val clip = cm?.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString().orEmpty().trim()
            if (clip.isBlank()) {
                showMikaCallout("Clipboard empty hai!", speak = false)
            } else {
                PrefsStore.appendFiberNote(this, currentGamePkg, clip)
                showMikaCallout("Saved to Fiber Notes!", speak = false)
            }
            closeDualWingCockpit()
        })
        val scrollWrap = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            addView(root)
        }
        params.height = dp(305)
        rightWingView = scrollWrap
        runCatching { wm.addView(scrollWrap, params) }
    }

    private fun footstepLabel(): String = when (footstepBoostLevel) {
        1 -> "🎧 FOOTSTEP BOOST: +6dB"
        2 -> "🎧 FOOTSTEP BOOST: +12dB MAX"
        else -> "🎧 FOOTSTEP BOOST: OFF"
    }

    private fun cycleFootstepBoost() {
        footstepBoostLevel = (footstepBoostLevel + 1) % 3
        runCatching {
            if (footstepBoostLevel == 0) {
                loudnessEnhancer?.enabled = false
                loudnessEnhancer?.release()
                loudnessEnhancer = null
            } else {
                if (loudnessEnhancer == null) {
                    loudnessEnhancer = LoudnessEnhancer(0)
                }
                val gainMb = if (footstepBoostLevel == 1) 600 else 1200
                loudnessEnhancer?.setTargetGain(gainMb)
                loudnessEnhancer?.enabled = true
            }
        }
    }

    private fun toggleStopwatch() {
        if (stopwatchView != null) {
            runCatching { wm.removeView(stopwatchView) }
            stopwatchView = null
            timerRunning = false
            timerSeconds = 0
            return
        }
        timerSeconds = 0
        timerRunning = true
        val tv = TextView(this).apply {
            text = "⏱ 00:00"
            setTextColor(Color.parseColor("#2EE6D6"))
            textSize = 12f
            typeface = Typeface.MONOSPACE
            setPadding(dp(10), dp(5), dp(10), dp(5))
            background = liquidGlassDrawable("#CC09101E", "#992EE6D6", 14)
            setOnClickListener {
                timerRunning = !timerRunning
                text = (if (timerRunning) "⏱ " else "⏸ ") + formatTimer(timerSeconds)
            }
            setOnLongClickListener {
                timerSeconds = 0
                text = "⏱ 00:00"
                true
            }
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(18)
            y = dp(14)
        }
        stopwatchView = tv
        runCatching { wm.addView(tv, params) }
    }

    private fun formatTimer(sec: Int): String = String.format("%02d:%02d", sec / 60, sec % 60)

    private fun huntLabel(): String = when (huntModeIdx) {
        1 -> "👁 HUNT: NIGHT"
        2 -> "👁 HUNT: AMBER"
        else -> "👁 HUNT: OFF"
    }

    private fun cycleHuntMode() {
        huntModeIdx = (huntModeIdx + 1) % 3
        huntFilterView?.let { runCatching { wm.removeView(it) } }
        huntFilterView = null
        if (huntModeIdx == 0) return

        val tint = if (huntModeIdx == 1) Color.parseColor("#1C2EE6D6") else Color.parseColor("#1EFACC15")
        val v = View(this).apply { setBackgroundColor(tint) }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT
        )
        huntFilterView = v
        runCatching { wm.addView(v, params) }
    }

    private fun showAfkDimmer() {
        if (afkDimView != null) return
        val v = TextView(this).apply {
            text = "AFK BATTERY SAVER ACTIVE" + "\n" + "Tap Anywhere to Wake"
            setTextColor(Color.parseColor("#66FFFFFF"))
            textSize = 13f
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#E0000000"))
            setOnClickListener {
                afkDimView?.let { runCatching { wm.removeView(it) } }
                afkDimView = null
            }
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        )
        afkDimView = v
        runCatching { wm.addView(v, params) }
    }

    private fun launchQuickApp(pkg: String) {
        closeDualWingCockpit()
        val intent = packageManager.getLaunchIntentForPackage(pkg)
        if (intent != null) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { startActivity(intent) }
        } else {
            showMikaCallout("App installed nahi hai!", speak = false)
        }
    }

    private fun makeGlassButton(label: String, tintHex: String, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            text = label
            setTextColor(Color.WHITE)
            textSize = 9.5f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(dp(6), dp(7), dp(6), dp(7))
            background = GradientDrawable().apply {
                setColor(Color.parseColor(tintHex))
                cornerRadius = dp(11).toFloat()
                setStroke(dp(1), Color.parseColor("#55FFFFFF"))
            }
            setOnClickListener { onClick() }
        }
    }

    private fun addRowButtons(row: LinearLayout, vararg views: View) {
        views.forEachIndexed { idx, v ->
            val lp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                if (idx > 0) marginStart = dp(5)
            }
            row.addView(v, lp)
        }
    }

    private fun netGuardLabel() = if (NetGuardVpnService.isRunning) "NET: ON" else "NET: OFF"
    private fun autoCoachLabel() = if (PrefsStore.isAutoCoachEnabled(this)) "AUTO: ON" else "AUTO: OFF"

    private fun dndLabel(): String {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val active = nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL
        return if (active) "DND: ON" else "DND: OFF"
    }

    private fun toggleNetGuardFromDock() {
        val intent = Intent(this, NetGuardVpnService::class.java)
        if (NetGuardVpnService.isRunning) {
            intent.action = NetGuardVpnService.ACTION_STOP
            startService(intent)
        } else {
            val prep = android.net.VpnService.prepare(this)
            if (prep == null) {
                intent.action = NetGuardVpnService.ACTION_START
                intent.putExtra(NetGuardVpnService.EXTRA_ALLOWED_PACKAGE, currentGamePkg)
                startService(intent)
            } else {
                showMikaCallout("Enable Net Guard once from Mika AI app!", speak = false)
            }
        }
        mainHandler.postDelayed({ btnNetGuard?.text = netGuardLabel() }, 350L)
    }

    private fun toggleDndFromDock() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (!nm.isNotificationPolicyAccessGranted) {
            showMikaCallout("Grant DND permission in Mika AI app!", speak = false)
            return
        }
        val next = if (nm.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_ALL) {
            NotificationManager.INTERRUPTION_FILTER_PRIORITY
        } else {
            NotificationManager.INTERRUPTION_FILTER_ALL
        }
        runCatching { nm.setInterruptionFilter(next) }
        btnDnd?.text = dndLabel()
    }

    private fun showTouchShield() {
        if (touchShieldView != null) return
        val shield = TextView(this).apply {
            text = "GT TOUCH SHIELD ACTIVE" + "\n" + "Double-Tap to Unlock"
            setTextColor(Color.parseColor("#CCFFFFFF"))
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#B0040812"))
            setOnClickListener {
                val now = System.currentTimeMillis()
                if (now - lastShieldTapMs < 420L) {
                    touchShieldView?.let { runCatching { wm.removeView(it) } }
                    touchShieldView = null
                }
                lastShieldTapMs = now
            }
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        )
        touchShieldView = shield
        runCatching { wm.addView(shield, params) }
    }

    private var loopJob: kotlinx.coroutines.Job? = null

    private fun updateCrosshairView() {
        val quickHidden = PrefsStore.getEnergyCube(this).crosshairQuickHide
        if (currentCrosshairStyle == CrosshairStyle.OFF || quickHidden) {
            crosshairView?.let { runCatching { wm.removeView(it) } }
            crosshairView = null
            return
        }
        if (crosshairView == null) {
            val cv = CrosshairCanvasView(this)
            val size = dp(56)
            val params = WindowManager.LayoutParams(
                size,
                size,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.CENTER
            }
            crosshairView = cv
            runCatching { wm.addView(cv, params) }
        }
        crosshairView?.update(
            currentCrosshairStyle,
            crosshairColors[currentCrosshairColorIdx],
            crosshairScales[currentCrosshairScaleIdx]
        )
    }

    private fun formatStats(t: DeviceTelemetry): String {
        val pingStr = if (t.pingMs >= 0) "${t.pingMs}ms" else "--"
        return "${t.refreshRateHz}Hz • ${t.freeRamMb}MB • ${t.batteryTempC}°C • $pingStr"
    }

    private fun formatBottomPillText(t: DeviceTelemetry): String {
        val clock = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(java.util.Date())
        val pingStr = if (t.pingMs >= 0) "${t.pingMs}ms" else "--"
        return "MIKA SPACE  |  ${currentMode.title}  |  $clock  |  ${t.batteryPct}%  |  ${"%.1f".format(t.batteryTempC)}°C  |  $pingStr"
    }

    private fun startLoops() {
        if (loopJob?.isActive == true) return
        loopJob = scope.launch {
            var secTick = 0
            while (isActive) {
                if (timerRunning && stopwatchView != null) {
                    timerSeconds++
                    stopwatchView?.text = "⏱ " + formatTimer(timerSeconds)
                }

                if (secTick % 3 == 0) {
                    if (secTick % 9 == 0) {
                        lastPingMs = TelemetryMonitor.measurePingMs()
                    }
                    lastTelemetry = TelemetryMonitor.sampleFast(this@GameOverlayService, lastPingMs)
                    tvLeftStats?.text = formatStats(lastTelemetry)
                    bottomPillView?.text = formatBottomPillText(lastTelemetry)
                    liveGraphView?.updateTelemetry(lastTelemetry, modeAccentInt())
                    mikaBubbleView?.setImageResource(currentMikaBadgeRes())

                    val ec = PrefsStore.getEnergyCube(this@GameOverlayService)
                    if (ec.chargeBypassAlert && !chargeAlerted && lastTelemetry.batteryPct >= ec.chargeLimitPct) {
                        chargeAlerted = true
                        showMikaCallout("Battery ${lastTelemetry.batteryPct}% — unplug charger to keep thermals low!", speak = PrefsStore.isVoiceEnabled(this@GameOverlayService))
                    } else if (lastTelemetry.batteryPct < ec.chargeLimitPct - 5) {
                        chargeAlerted = false
                    }
                }

                if (secTick > 0 && secTick % 60 == 0) {
                    sessionMinutes++
                    if (currentGamePkg.isNotBlank()) {
                        PrefsStore.addGamePlaytimeMinutes(this@GameOverlayService, currentGamePkg, 1)
                    }
                    val ec = PrefsStore.getEnergyCube(this@GameOverlayService)
                    if (ec.wellbeingBreakReminder && sessionMinutes >= 60 && !breakAlerted) {
                        breakAlerted = true
                        showMikaCallout("1 hour gaming complete! Paani piyo aur 5 min eye break lo!", speak = PrefsStore.isVoiceEnabled(this@GameOverlayService))
                    }
                }

                if (secTick > 0 && secTick % 12 == 0 && PrefsStore.isAutoCoachEnabled(this@GameOverlayService) && ScreenVisionService.isRunning) {
                    triggerMikaScan()
                }

                if (secTick > 0 && secTick % 45 == 0 && PrefsStore.isChatterEnabled(this@GameOverlayService) && mikaBubbleView != null && !isScanning) {
                    val line = MikaAiBrain.ambientChatter(lastTelemetry, currentGameName)
                    showMikaCallout(line, speak = false)
                }

                secTick++
                delay(1000L)
            }
        }
    }

    private fun removeAllViews() {
        loopJob?.cancel()
        loopJob = null
        closeDualWingCockpit()
        hideMikaBubble()
        runCatching {
            loudnessEnhancer?.enabled = false
            loudnessEnhancer?.release()
        }
        loudnessEnhancer = null
        runCatching { overlaySpeechRecognizer?.destroy() }
        overlaySpeechRecognizer = null
        listOf(
            edgeHandleView,
            crosshairView,
            huntFilterView,
            stopwatchView,
            touchShieldView,
            afkDimView,
            mikaToastView,
            rgbEdgeView,
            liveGraphView,
            mika3DContainer,
            miniChatView,
            auxLineView,
            counterView,
            bottomPillView,
            huntSuggestionView
        ).forEach { v -> v?.let { runCatching { wm.removeView(it) } } }
        edgeHandleView = null
        crosshairView = null
        huntFilterView = null
        stopwatchView = null
        touchShieldView = null
        afkDimView = null
        mikaToastView = null
        rgbEdgeView = null
        liveGraphView = null
        mika3DContainer = null
        mika3DCharView = null
        miniChatView = null
        auxLineView = null
        counterView = null
        bottomPillView = null
        huntSuggestionView = null
    }

    override fun onDestroy() {
        isRunning = false
        mainHandler.removeCallbacksAndMessages(null)
        scope.cancel()
        mikaVoice?.shutdown()
        removeAllViews()
        super.onDestroy()
    }

    private class CrosshairCanvasView(ctx: Context) : View(ctx) {
        private var style = CrosshairStyle.GT_RING
        private var scale = 1.0f
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.CYAN
            strokeWidth = 4f
            style = Paint.Style.STROKE
        }
        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.CYAN
            style = Paint.Style.FILL
        }

        fun update(s: CrosshairStyle, c: Int, sc: Float) {
            style = s
            scale = sc
            paint.color = c
            fillPaint.color = c
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val cx = width / 2f
            val cy = height / 2f
            when (style) {
                CrosshairStyle.CYBER_DOT -> canvas.drawCircle(cx, cy, 5.5f * scale, fillPaint)
                CrosshairStyle.REDMAGIC_PLUS -> {
                    val outer = 18f * scale
                    val inner = 5f * scale
                    canvas.drawLine(cx - outer, cy, cx - inner, cy, paint)
                    canvas.drawLine(cx + inner, cy, cx + outer, cy, paint)
                    canvas.drawLine(cx, cy - outer, cx, cy - inner, paint)
                    canvas.drawLine(cx, cy + inner, cx, cy + outer, paint)
                    canvas.drawCircle(cx, cy, 2.5f * scale, fillPaint)
                }
                CrosshairStyle.GT_RING -> {
                    canvas.drawCircle(cx, cy, 14f * scale, paint)
                    canvas.drawCircle(cx, cy, 3f * scale, fillPaint)
                }
                CrosshairStyle.SNIPER_X -> {
                    val d = 16f * scale
                    val g = 5f * scale
                    canvas.drawLine(cx - d, cy - d, cx - g, cy - g, paint)
                    canvas.drawLine(cx + g, cy + g, cx + d, cy + d, paint)
                    canvas.drawLine(cx + d, cy - d, cx + g, cy - g, paint)
                    canvas.drawLine(cx - g, cy + g, cx - d, cy + d, paint)
                    canvas.drawCircle(cx, cy, 2.5f * scale, fillPaint)
                }
                CrosshairStyle.OFF -> Unit
            }
        }
    }

    private class AuxiliaryLineView(ctx: Context, private val lineColor: Int) : View(ctx) {
        private val dashedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(115, Color.red(lineColor), Color.green(lineColor), Color.blue(lineColor))
            style = Paint.Style.STROKE
            strokeWidth = 2f
            pathEffect = android.graphics.DashPathEffect(floatArrayOf(12f, 10f), 0f)
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val cx = width / 2f
            val cy = height / 2f
            canvas.drawLine(0f, cy, width.toFloat(), cy, dashedPaint)
            canvas.drawLine(cx, 0f, cx, height.toFloat(), dashedPaint)
            val r = minOf(width, height) * 0.16f
            canvas.drawCircle(cx, cy, r, dashedPaint)
            canvas.drawCircle(cx, cy, r * 2f, dashedPaint)
        }
    }

    private fun syncAuxLineOverlay() {
        val enabled = PrefsStore.getEnergyCube(this).auxiliaryLineEnabled
        if (!enabled) {
            auxLineView?.let { runCatching { wm.removeView(it) } }
            auxLineView = null
            return
        }
        auxLineView?.let { runCatching { wm.removeView(it) } }
        val v = AuxiliaryLineView(this, modeAccentInt())
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )
        runCatching {
            wm.addView(v, lp)
            auxLineView = v
        }
    }

    private fun syncCounterOverlay() {
        val enabled = PrefsStore.getEnergyCube(this).counterOverlayEnabled
        if (!enabled) {
            counterView?.let { runCatching { wm.removeView(it) } }
            counterView = null
            return
        }
        if (counterView != null) return
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(4), dp(8), dp(4))
            background = liquidGlassDrawable("#DC0E121D", modeStrokeHex(), 14)
        }
        val tvCount = TextView(this).apply {
            text = "$counterValue"
            setTextColor(Color.WHITE)
            textSize = 12f
            typeface = Typeface.MONOSPACE
            setPadding(dp(8), 0, dp(8), 0)
        }
        val btnMinus = makeGlassButton("-", "#33FFFFFF") {
            counterValue = (counterValue - 1).coerceAtLeast(0)
            tvCount.text = "$counterValue"
        }
        val btnPlus = makeGlassButton("+", "#4422C55E") {
            counterValue++
            tvCount.text = "$counterValue"
        }
        val btnReset = makeGlassButton("↺", "#33FF3B5C") {
            counterValue = 0
            tvCount.text = "0"
        }
        row.addView(btnMinus)
        row.addView(tvCount)
        row.addView(btnPlus)
        row.addView(btnReset)

        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = dp(18)
            y = dp(16)
        }
        var dX = 0f; var dY = 0f; var iX = 0; var iY = 0
        row.setOnTouchListener { _, ev ->
            when (ev.action) {
                MotionEvent.ACTION_DOWN -> { dX = ev.rawX; dY = ev.rawY; iX = lp.x; iY = lp.y; true }
                MotionEvent.ACTION_MOVE -> {
                    lp.x = (iX - (ev.rawX - dX).toInt()).coerceAtLeast(0)
                    lp.y = (iY + (ev.rawY - dY).toInt()).coerceAtLeast(0)
                    runCatching { wm.updateViewLayout(row, lp) }
                    true
                }
                else -> false
            }
        }
        runCatching {
            wm.addView(row, lp)
            counterView = row
        }
    }

    private fun syncBottomInfoPill() {
        val enabled = PrefsStore.getEnergyCube(this).infoPillEnabled
        if (!enabled) {
            bottomPillView?.let { runCatching { wm.removeView(it) } }
            bottomPillView = null
            return
        }
        if (bottomPillView != null) {
            bottomPillView?.background = liquidGlassDrawable("#CC0D1019", modeStrokeHex(), 16)
            bottomPillView?.text = formatBottomPillText(lastTelemetry)
            return
        }
        val pill = TextView(this).apply {
            text = formatBottomPillText(lastTelemetry)
            setTextColor(Color.WHITE)
            textSize = 9.5f
            typeface = Typeface.MONOSPACE
            setPadding(dp(12), dp(4), dp(12), dp(4))
            background = liquidGlassDrawable("#CC0D1019", modeStrokeHex(), 16)
        }
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = dp(8)
        }
        runCatching {
            wm.addView(pill, lp)
            bottomPillView = pill
        }
    }

    private fun syncRgbEdgeGlow() {
        val enabled = PrefsStore.isRgbEdgeGlowEnabled(this)
        if (!enabled) {
            rgbEdgeView?.let { runCatching { wm.removeView(it) } }
            rgbEdgeView = null
            return
        }
        rgbEdgeView?.let { runCatching { wm.removeView(it) } }
        rgbEdgeView = null
        val accentInt = modeAccentInt()
        val borderView = View(this).apply {
            background = GradientDrawable().apply {
                setColor(android.graphics.Color.TRANSPARENT)
                setStroke(dp(3), accentInt)
                cornerRadius = dp(18).toFloat()
            }
            alpha = 0.72f
        }
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )
        runCatching {
            wm.addView(borderView, lp)
            rgbEdgeView = borderView
        }
    }

    private fun copySquadCallout(text: String) {
        runCatching {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("LavaTurbo Callout", text))
            showMikaCallout("Copied: \"$text\"", speak = false)
        }
    }


    private fun syncLiveGraphOverlay() {
        val enabled = PrefsStore.isLiveGraphEnabled(this)
        if (!enabled) {
            liveGraphView?.let { runCatching { wm.removeView(it) } }
            liveGraphView = null
            return
        }
        if (liveGraphView != null) return
        val gv = LiveTelemetryGraphView(this)
        val lp = WindowManager.LayoutParams(
            dp(190),
            dp(84),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(56)
            y = dp(12)
        }
        var dX = 0f; var dY = 0f; var iX = 0; var iY = 0
        gv.setOnTouchListener { _, ev ->
            when (ev.action) {
                MotionEvent.ACTION_DOWN -> { dX = ev.rawX; dY = ev.rawY; iX = lp.x; iY = lp.y; true }
                MotionEvent.ACTION_MOVE -> {
                    lp.x = iX + (ev.rawX - dX).toInt()
                    lp.y = iY + (ev.rawY - dY).toInt()
                    runCatching { wm.updateViewLayout(gv, lp) }
                    true
                }
                else -> false
            }
        }
        runCatching {
            wm.addView(gv, lp)
            liveGraphView = gv
        }
    }

    private fun apply3DPoseAndSpeak(pose: Mika3DPose?, message: String, speak: Boolean) {
        if (pose != null) {
            mika3DCharView?.setPose(pose)
        }
        if (speak && PrefsStore.isVoiceEnabled(this)) {
            mika3DCharView?.triggerTalking((message.length * 65L).coerceIn(2200L, 6500L))
        }
        showMikaCallout(message, speak = speak)
    }

    private fun syncMika3DOverlay() {
        val enabled = PrefsStore.isMika3DOverlayEnabled(this)
        if (!enabled) {
            mika3DContainer?.let { runCatching { wm.removeView(it) } }
            mika3DContainer = null
            mika3DCharView = null
            if (PrefsStore.isBubbleEnabled(this) && mikaBubbleView == null) showMikaBubble()
            return
        }
        hideMikaBubble()
        if (mika3DContainer != null) {
            mika3DCharView?.setAppearance(PrefsStore.getMika3DAppearance(this))
            return
        }

        val accentInt = PrefsStore.getResolvedAccentHex(this).toInt()
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }

        val charView = Mika3DCharacterView(this).apply {
            setAppearance(PrefsStore.getMika3DAppearance(this@GameOverlayService))
            setPose(Mika3DPose.WAVE)
        }
        val charLp = LinearLayout.LayoutParams(dp(mika3DSizeDp), dp((mika3DSizeDp * 1.25f).toInt()))
        container.addView(charView, charLp)

        // Sleek floating 3D Mika Control Pill: Sit, Turn Back, Mic Command, Resize -/+, Rotate, Chat, Close
        var rotateMode = false
        val ctrlRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(android.graphics.Color.parseColor("#DD070D1B"))
                setStroke(dp(1), accentInt)
                cornerRadius = dp(16).toFloat()
            }
            setPadding(dp(4), dp(2), dp(4), dp(2))
        }

        val winLp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            x = dp(10)
            y = 0
        }

        fun miniBtn(lbl: String, onTap: () -> Unit): TextView = TextView(this).apply {
            text = lbl
            setTextColor(android.graphics.Color.WHITE)
            textSize = 11f
            setPadding(dp(5), dp(3), dp(5), dp(3))
            setOnClickListener { onTap() }
        }

        ctrlRow.addView(miniBtn("🪑") {
            val next = if (charView.getPose() == Mika3DPose.SIT) Mika3DPose.STAND else Mika3DPose.SIT
            apply3DPoseAndSpeak(next, if (next == Mika3DPose.SIT) "Lo baith gayi Commander!" else "Khadi ho gayi! Ready!", speak = true)
        })
        ctrlRow.addView(miniBtn("↩") {
            val next = if (charView.getPose() == Mika3DPose.TURN_BACK) Mika3DPose.STAND else Mika3DPose.TURN_BACK
            apply3DPoseAndSpeak(next, if (next == Mika3DPose.TURN_BACK) "Peeche mud gayi! Kaisi lag rahi hoon?" else "Wapas samne aa gayi!", speak = true)
        })
        ctrlRow.addView(miniBtn("🔄") {
            rotateMode = !rotateMode
            showMikaCallout(if (rotateMode) "3D Rotate Mode ON! Mika par drag karke 360° ghumao!" else "Move Mode ON! Mika ko screen par kahin bhi drag karo!", speak = false)
        })
        ctrlRow.addView(miniBtn("➖") {
            mika3DSizeDp = (mika3DSizeDp - 24).coerceAtLeast(110)
            charLp.width = dp(mika3DSizeDp)
            charLp.height = dp((mika3DSizeDp * 1.25f).toInt())
            charView.layoutParams = charLp
            runCatching { wm.updateViewLayout(container, winLp) }
        })
        ctrlRow.addView(miniBtn("➕") {
            mika3DSizeDp = (mika3DSizeDp + 24).coerceAtMost(270)
            charLp.width = dp(mika3DSizeDp)
            charLp.height = dp((mika3DSizeDp * 1.25f).toInt())
            charView.layoutParams = charLp
            runCatching { wm.updateViewLayout(container, winLp) }
        })
        var quickRec = false
        ctrlRow.addView(miniBtn("🎤") {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                showMikaCallout("App mein ek baar 🎤 dabakar Mic permission Allow karo!", speak = false)
                return@miniBtn
            }
            if (quickRec) {
                MikaVoiceRecorder.stopEarly()
                return@miniBtn
            }
            quickRec = true
            showMikaCallout("🔴 Bolo! ('baith jao', 'peeche mudo', ya kuch bhi...)", speak = false)
            scope.launch {
                val wav = MikaVoiceRecorder.recordWavBytes(4500L)
                quickRec = false
                if (wav != null) {
                    val t = TelemetryMonitor.sampleFast(this@GameOverlayService, 45)
                    val act = MikaAiBrain.askSmartAudio(this@GameOverlayService, wav, t, currentGameName)
                    executeVoiceSideEffects(act)
                    val suffix = if (act.savedMemory != null) " [🧠 Remembered!]" else ""
                    apply3DPoseAndSpeak(act.pose, act.cleanReply + suffix, speak = true)
                }
            }
        })
        ctrlRow.addView(miniBtn("💬") { showInGameMiniChat() })
        ctrlRow.addView(miniBtn("✕") {
            PrefsStore.setMika3DOverlayEnabled(this, false)
            syncMika3DOverlay()
        })

        container.addView(ctrlRow)

        var dX = 0f; var dY = 0f; var iX = 0; var iY = 0; var lastX = 0f; var lastY = 0f
        charView.setOnTouchListener { _, ev ->
            when (ev.action) {
                MotionEvent.ACTION_DOWN -> {
                    dX = ev.rawX; dY = ev.rawY; lastX = ev.rawX; lastY = ev.rawY
                    iX = winLp.x; iY = winLp.y
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (rotateMode) {
                        charView.nudgeOrbit(ev.rawX - lastX, ev.rawY - lastY)
                    } else {
                        winLp.x = iX - (ev.rawX - dX).toInt()
                        winLp.y = iY + (ev.rawY - dY).toInt()
                        runCatching { wm.updateViewLayout(container, winLp) }
                    }
                    lastX = ev.rawX; lastY = ev.rawY
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (kotlin.math.abs(ev.rawX - dX) < dp(6) && kotlin.math.abs(ev.rawY - dY) < dp(6)) {
                        val q = MikaAiBrain.nextPlayfulQuip(this)
                        apply3DPoseAndSpeak(Mika3DPose.WAVE, q, speak = true)
                    }
                    true
                }
                else -> false
            }
        }

        runCatching {
            wm.addView(container, winLp)
            mika3DContainer = container
            mika3DCharView = charView
        }
    }

    private fun closeInGameMiniChat() {
        miniChatView?.let { runCatching { wm.removeView(it) } }
        miniChatView = null
        runCatching { overlaySpeechRecognizer?.cancel() }
    }

    private fun showInGameMiniChat() {
        if (miniChatView != null) {
            closeInGameMiniChat()
            return
        }
        val accentInt = PrefsStore.getResolvedAccentHex(this).toInt()
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                setColor(android.graphics.Color.parseColor("#E6081020"))
                setStroke(dp(2), accentInt)
                cornerRadius = dp(18).toFloat()
            }
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }

        // Header
        val hdr = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val title = TextView(this).apply {
            text = "✨ MIKA IN-GAME AI (${MikaAiBrain.activeModelName})"
            setTextColor(android.graphics.Color.WHITE)
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val closeBtn = makeGlassButton("✕", "#55FF3B5C") { closeInGameMiniChat() }
        hdr.addView(title)
        hdr.addView(closeBtn)
        card.addView(hdr)

        // Chat log
        val logText = TextView(this).apply {
            text = "Mika: Ready hoon Commander! Type karo ya 🎤 mic dabakar seedha bolo!"
            setTextColor(android.graphics.Color.parseColor("#E2E8F0"))
            textSize = 10.5f
            setPadding(dp(4), dp(6), dp(4), dp(6))
        }
        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(96))
            addView(logText)
        }
        card.addView(scroll)

        fun askFromOverlay(q: String) {
            val clean = q.trim()
            if (clean.isEmpty()) return
            if (checkPendingHuntConfirmation(clean)) {
                logText.text = "You: $clean\n\n${PrefsStore.getAiName(this@GameOverlayService)}: Hunt Night Filter ON kar diya!"
                return
            }
            logText.text = "You: $clean\n\nMika: Soch rahi hoon..."
            scope.launch {
                val t = TelemetryMonitor.sampleFast(this@GameOverlayService, lastPingMs)
                val act = MikaAiBrain.askSmartText(this@GameOverlayService, clean, t, currentGameName)
                executeVoiceSideEffects(act)
                val memTag = if (act.savedMemory != null) "\n[🧠 Saved to memory]" else ""
                logText.text = "You: $clean\n\n${PrefsStore.getAiName(this@GameOverlayService)}: ${act.cleanReply}$memTag"
                if (act.pose != null) mika3DCharView?.setPose(act.pose)
                if (PrefsStore.isVoiceEnabled(this@GameOverlayService)) {
                    mika3DCharView?.triggerTalking((act.cleanReply.length * 65L).coerceIn(2200L, 6500L))
                    mikaVoice?.speak(act.cleanReply)
                }
            }
        }

        // Quick Chips
        val chips = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        chips.addView(makeGlassButton("Lag Fix", "#2238BDF8") { askFromOverlay("lag kam karne ke 2 quick steps batao") })
        chips.addView(makeGlassButton("Sensi", "#22F472B6") { askFromOverlay("BGMI/FF ke liye best zero-recoil sensitivity batao") })
        chips.addView(makeGlassButton("👁 Scan", "#224ADE80") {
            closeInGameMiniChat()
            triggerMikaScan()
        })
        card.addView(chips)

        // Input Row: Mic + EditText + Send
        val inputRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(6), 0, 0)
        }
        val edit = EditText(this).apply {
            hint = "Ask Mika..."
            setHintTextColor(android.graphics.Color.parseColor("#94A3B8"))
            setTextColor(android.graphics.Color.WHITE)
            textSize = 11.5f
            isSingleLine = true
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        var isRecOverlay = false
        val micBtn = makeGlassButton("🎤", "#44F472B6") {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                logText.text = "Mika: Mic permission ke liye Mika AI app mein ek baar 🎤 dabakar Allow karo!"
                return@makeGlassButton
            }
            val useNativeGeminiAudio = PrefsStore.getAiProvider(this) == AiProvider.GEMINI && PrefsStore.getGeminiApiKey(this).isNotBlank()
            if (!useNativeGeminiAudio && SpeechRecognizer.isRecognitionAvailable(this)) {
                runCatching { overlaySpeechRecognizer?.destroy() }
                overlaySpeechRecognizer = SpeechRecognizer.createSpeechRecognizer(this).apply {
                    setRecognitionListener(object : RecognitionListener {
                        override fun onReadyForSpeech(params: Bundle?) { logText.text = "🔴 Sun rahi hoon... bolo!" }
                        override fun onBeginningOfSpeech() {}
                        override fun onRmsChanged(rmsdB: Float) {}
                        override fun onBufferReceived(buffer: ByteArray?) {}
                        override fun onEndOfSpeech() {}
                        override fun onError(error: Int) { logText.text = "Voice samajh nahi aayi — dobara bolo!" }
                        override fun onResults(results: Bundle?) {
                            val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                            if (spoken.isNotBlank()) askFromOverlay(spoken)
                        }
                        override fun onPartialResults(partialResults: Bundle?) {}
                        override fun onEvent(eventType: Int, params: Bundle?) {}
                    })
                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN")
                    }
                    startListening(intent)
                }
                return@makeGlassButton
            }
            if (isRecOverlay) {
                MikaVoiceRecorder.stopEarly()
                return@makeGlassButton
            }
            isRecOverlay = true
            logText.text = "🔴 Mika sun rahi hai (5s)... bolo! (Dobara 🎤 dabao bhejne ke liye)"
            scope.launch {
                val wav = MikaVoiceRecorder.recordWavBytes(5000L)
                isRecOverlay = false
                if (wav == null) {
                    logText.text = "Mic se audio nahi mila — dobara try karo!"
                } else {
                    logText.text = "Mika tumhari voice samajh rahi hai..."
                    val t = TelemetryMonitor.sampleFast(this@GameOverlayService, lastPingMs)
                    val act = MikaAiBrain.askSmartAudio(this@GameOverlayService, wav, t, currentGameName)
                    executeVoiceSideEffects(act)
                    val memTag = if (act.savedMemory != null) "\n[🧠 Saved to memory]" else ""
                    logText.text = "🎤 [Voice]\n\n${PrefsStore.getAiName(this@GameOverlayService)}: ${act.cleanReply}$memTag"
                    if (act.pose != null) mika3DCharView?.setPose(act.pose)
                    if (PrefsStore.isVoiceEnabled(this@GameOverlayService)) {
                        mika3DCharView?.triggerTalking((act.cleanReply.length * 65L).coerceIn(2200L, 6500L))
                        mikaVoice?.speak(act.cleanReply)
                    }
                }
            }
        }
        val sendBtn = makeGlassButton("SEND", "#5538BDF8") {
            val q = edit.text?.toString().orEmpty()
            edit.setText("")
            askFromOverlay(q)
        }
        inputRow.addView(micBtn)
        inputRow.addView(edit)
        inputRow.addView(sendBtn)
        card.addView(inputRow)

        val lp = WindowManager.LayoutParams(
            dp(310),
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        }

        runCatching {
            wm.addView(card, lp)
            miniChatView = card
        }
    }


    private fun executeVoiceSideEffects(act: MikaActionResult) {
        act.songQuery?.let { q -> MikaAiBrain.launchOnlineSong(this, q) }
        act.settingCommand?.let { (key, on) ->
            when (key) {
                "mode_eco", "mode_balance", "mode_rise", "mode_diablo" -> {
                    currentMode = when (key) {
                        "mode_eco" -> PerformanceMode.ECO
                        "mode_balance" -> PerformanceMode.GT_PRO
                        "mode_rise" -> PerformanceMode.RISE
                        else -> PerformanceMode.DIABLO
                    }
                    PrefsStore.setMode(this, currentMode)
                    syncRgbEdgeGlow()
                    syncBottomInfoPill()
                    (edgeHandleView as? TextView)?.apply {
                        text = "${currentMode.title.take(3)} ▸"
                        background = liquidGlassDrawable("#CC0D1019", modeStrokeHex(), 12)
                    }
                }
                "hunt" -> {
                    huntModeIdx = if (on) 0 else 2
                    cycleHuntMode()
                    btnHuntMode?.text = huntLabel()
                    dismissHuntSuggestion()
                }
                "crosshair" -> {
                    currentCrosshairStyle = if (on) CrosshairStyle.REDMAGIC_PLUS else CrosshairStyle.OFF
                    updateCrosshairView()
                }
                "crosshair_hide" -> {
                    val ec = PrefsStore.getEnergyCube(this).copy(crosshairQuickHide = on)
                    PrefsStore.saveEnergyCube(this, ec)
                    btnCrossHide?.text = if (on) "SHOW" else "HIDE"
                    updateCrosshairView()
                }
                "aux_line" -> {
                    val ec = PrefsStore.getEnergyCube(this).copy(auxiliaryLineEnabled = on)
                    PrefsStore.saveEnergyCube(this, ec)
                    syncAuxLineOverlay()
                }
                "counter" -> {
                    val ec = PrefsStore.getEnergyCube(this).copy(counterOverlayEnabled = on)
                    PrefsStore.saveEnergyCube(this, ec)
                    syncCounterOverlay()
                }
                "info_pill" -> {
                    val ec = PrefsStore.getEnergyCube(this).copy(infoPillEnabled = on)
                    PrefsStore.saveEnergyCube(this, ec)
                    syncBottomInfoPill()
                }
                "timer" -> {
                    if (on && stopwatchView == null) toggleStopwatch()
                    else if (!on && stopwatchView != null) toggleStopwatch()
                }
                "touch_lock" -> if (on) showTouchShield() else { touchShieldView?.let { runCatching { wm.removeView(it) } }; touchShieldView = null }
                "afk_dim" -> if (on) showAfkDimmer() else { afkDimView?.let { runCatching { wm.removeView(it) } }; afkDimView = null }
                "footstep" -> {
                    footstepBoostLevel = if (on) 1 else 2
                    cycleFootstepBoost()
                    PrefsStore.setFootstepLevel(this, footstepBoostLevel)
                    btnFootstep?.text = footstepLabel()
                }
                "rgb" -> {
                    PrefsStore.setRgbEdgeGlowEnabled(this, on)
                    syncRgbEdgeGlow()
                }
                "graph" -> {
                    PrefsStore.setLiveGraphEnabled(this, on)
                    syncLiveGraphOverlay()
                }
                "3dmika" -> {
                    PrefsStore.setMika3DOverlayEnabled(this, on)
                    syncMika3DOverlay()
                }
                "voice" -> {
                    PrefsStore.setVoiceEnabled(this, on)
                    btnVoice?.text = if (on) "🔊 ON" else "🔇 OFF"
                }
                "netguard" -> {
                    if (on != NetGuardVpnService.isRunning) toggleNetGuardFromDock()
                }
                "dnd" -> {
                    toggleDndFromDock()
                }
                "brightness_up", "brightness_down" -> if (Settings.System.canWrite(this)) {
                    runCatching {
                        val cur = Settings.System.getInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS, 140)
                        val next = if (key == "brightness_up") (cur + 55).coerceAtMost(255) else (cur - 55).coerceAtLeast(25)
                        Settings.System.putInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
                        Settings.System.putInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS, next)
                    }
                }
                "volume_up", "volume_down" -> {
                    val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
                    am.adjustStreamVolume(
                        AudioManager.STREAM_MUSIC,
                        if (key == "volume_up") AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER,
                        0
                    )
                }
                "fiber_save" -> {
                    val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    val clip = cm?.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString().orEmpty().trim()
                    if (clip.isNotBlank()) PrefsStore.appendFiberNote(this, currentGamePkg, clip)
                }
            }
        }
    }

    private fun checkPendingHuntConfirmation(spokenOrTyped: String): Boolean {
        if (System.currentTimeMillis() <= pendingHuntSuggestionUntilMs && TacticalAudioAnalyzer.isAffirmativeFilterReply(spokenOrTyped)) {
            pendingHuntSuggestionUntilMs = 0L
            huntModeIdx = 0
            cycleHuntMode()
            btnHuntMode?.text = huntLabel()
            dismissHuntSuggestion()
            showMikaCallout("Done ${PrefsStore.getUserName(this)}! Hunt Night Filter ON!", speak = PrefsStore.isVoiceEnabled(this))
            return true
        }
        return false
    }

}
