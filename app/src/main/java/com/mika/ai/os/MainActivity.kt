package com.mika.ai.os

import android.Manifest
import android.app.Activity
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.media.projection.MediaProjectionManager
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.mika.ai.core.character.FilamentMika3DView
import com.mika.ai.core.character.FilamentModelStore
import com.mika.ai.core.uipcb.MechaIconType
import com.mika.ai.core.uipcb.MechaVectorIcon
import com.mika.ai.core.uipcb.HapticPattern
import com.mika.ai.core.uipcb.SciFiSfx
import com.mika.ai.core.uipcb.SciFiSfxEngine
import java.io.File

object MikaLiveBridge {
    val speakingLive = mutableStateOf(false)
    val emotionId = mutableStateOf("JOY")
    val moodLabel = mutableStateOf("Happy & Ready")
    val headPatSignal = mutableIntStateOf(0)
    val spinBounceSignal = mutableIntStateOf(0)
    val bondLevel = mutableIntStateOf(3)
    var voiceTrigger: ((String, String?) -> Unit)? = null
}

class MainActivity : ComponentActivity() {

    private val uiState = MutableStateFlow(TurboUiState())
    private var pendingVpnGamePkg: String = ""
    private var mikaVoice: MikaVoice? = null
    private var lastActivityMs: Long = System.currentTimeMillis()
    private var isVoiceRecording: Boolean = false

    private var showStudioDrawer = mutableStateOf(false)
    private var studioTabIndex = mutableIntStateOf(0)
    private var showChatDrawer = mutableStateOf(false)
    private var showAddGameDrawer = mutableStateOf(false)
    private var installableApps = mutableStateOf<List<Pair<String, String>>>(emptyList())
    private var showUniverseModal = mutableStateOf(false)
    private var universeInitialMode = mutableStateOf("HUB")
    private var capturedCameraBitmap = mutableStateOf<android.graphics.Bitmap?>(null)
    private var cameraPermissionGranted = mutableStateOf(false)
    private var filamentModelVersion = mutableIntStateOf(0)
    private var activeFilamentOutfitId = mutableStateOf("casual")

    private val glbModelPickerLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                runCatching {
                    val dest = FilamentModelStore.getCustomModelFile(this)
                    contentResolver.openInputStream(uri)?.use { input ->
                        dest.outputStream().use { out -> input.copyTo(out) }
                    }
                    FilamentModelStore.setActiveOutfitId(this, FilamentModelStore.CUSTOM_OUTFIT_ID)
                    activeFilamentOutfitId.value = FilamentModelStore.CUSTOM_OUTFIT_ID
                    filamentModelVersion.intValue += 1
                    Toast.makeText(this, "3D Filament .GLB/.VRM Avatar Loaded!", Toast.LENGTH_LONG).show()
                }.onFailure {
                    Toast.makeText(this, "Model import failed: ${it.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }

    private val cameraPreviewLauncher =
        registerForActivityResult(ActivityResultContracts.TakePicturePreview()) { bmp ->
            if (bmp != null) {
                capturedCameraBitmap.value = bmp
            }
        }

    private val cameraPermLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            cameraPermissionGranted.value = granted
            if (granted) cameraPreviewLauncher.launch(null)
            else Toast.makeText(this, "Camera permission denied — Companion Camera stays OFF.", Toast.LENGTH_SHORT).show()
        }

    private val vpnPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
            if (res.resultCode == Activity.RESULT_OK) startNetGuardService(pendingVpnGamePkg)
        }

    private val projectionLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
            if (res.resultCode == Activity.RESULT_OK && res.data != null) {
                val i = Intent(this, ScreenVisionService::class.java).apply {
                    action = ScreenVisionService.ACTION_START
                    putExtra(ScreenVisionService.EXTRA_RESULT_CODE, res.resultCode)
                    putExtra(ScreenVisionService.EXTRA_DATA, res.data)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(i) else startService(i)
                val u = PrefsStore.getUserName(this)
                uiState.update { it.copy(visionActive = true, mika3DPose = Mika3DPose.CHEER, mikaStatusLine = "Vision LIVE $u! Ab main live screen dekh kar guide karoongi!") }
                speakIfEnabled("Vision live ho gaya $u! Ab main game dekh kar guide karoongi!")
            }
        }

    private val coverPickerLauncher =
        registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            val pkg = uiState.value.selectedGamePkg
            if (uri != null && pkg.isNotBlank()) {
                lifecycleScope.launch {
                    val saved = withContext(Dispatchers.IO) { PrefsStore.saveGameCoverFromUri(this@MainActivity, pkg, uri) }
                    if (saved != null) {
                        uiState.update { it.copy(selectedGameProfile = PrefsStore.getGameProfile(this@MainActivity, pkg)) }
                        Toast.makeText(this@MainActivity, "Custom game cover applied!", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }

    private val audioPermLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) Toast.makeText(this, "Mic enabled! Ab 🎤 dabakar baat karo!", Toast.LENGTH_SHORT).show()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        mikaVoice = MikaVoice(this) { speaking -> runOnUiThread { MikaLiveBridge.speakingLive.value = speaking } }
        MikaLiveBridge.voiceTrigger = { text, clip -> runOnUiThread { speakIfEnabled(text, clip) } }

        activeFilamentOutfitId.value = FilamentModelStore.getActiveOutfitId(this)
        val hw = DeviceAutoOptimizer.detectAndOptimize(this)
        val aiName = PrefsStore.getAiName(this)
        val userName = PrefsStore.getUserName(this)

        val ec = PrefsStore.getEnergyCube(this)
        uiState.update {
            it.copy(
                aiName = aiName,
                userName = userName,
                aiProvider = PrefsStore.getAiProvider(this),
                customBaseUrl = PrefsStore.getCustomBaseUrl(this),
                customModelName = PrefsStore.getCustomModelName(this),
                hardwareProfile = hw,
                mode = PrefsStore.getMode(this),
                themeStyle = PrefsStore.getThemeStyle(this),
                accentPalette = PrefsStore.getAccentPalette(this),
                glassOpacity = PrefsStore.getGlassOpacity(this),
                ambientParticles = PrefsStore.isAmbientParticlesEnabled(this),
                rgbEdgeGlow = PrefsStore.isRgbEdgeGlowEnabled(this),
                liveGraphEnabled = PrefsStore.isLiveGraphEnabled(this),
                auxLineEnabled = ec.auxiliaryLineEnabled,
                counterOverlayEnabled = ec.counterOverlayEnabled,
                crosshairQuickHide = ec.crosshairQuickHide,
                energyCube = ec,
                activeTriggerProfileId = PrefsStore.getActiveTriggerProfileId(this),
                mika3DOverlayEnabled = PrefsStore.isMika3DOverlayEnabled(this),
                mika3DAppearance = PrefsStore.getMika3DAppearance(this),
                autonomousTalkEnabled = PrefsStore.isAutonomousTalkEnabled(this),
                memories = MikaMemoryStore.getMemories(this),
                mikaPersonality = PrefsStore.getMikaPersonality(this),
                voicePitch = PrefsStore.getVoicePitch(this),
                voiceSpeed = PrefsStore.getVoiceSpeed(this),
                footstepBoostLevel = PrefsStore.getFootstepLevel(this),
                mikaVoiceEnabled = PrefsStore.isVoiceEnabled(this),
                hasApiKey = PrefsStore.getGeminiApiKey(this).isNotBlank(),
                hudActive = GameOverlayService.isRunning,
                netGuardActive = NetGuardVpnService.isRunning,
                visionActive = ScreenVisionService.isRunning,
                mikaStatusLine = "MIKA SPACE v4.0 • ${hw.socLabel} (${hw.totalRamGb}GB) ready!"
            )
        }

        refreshGames()
        startTelemetryAndIdleLoop()

        setContent {
            val state by uiState.collectAsStateWithLifecycle()
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Color(state.resolvedAccentHex()),
                    secondary = Color(state.resolvedGlowHex()),
                    background = Color(0xFF030712),
                    surface = Color(0xFF0B162C)
                )
            ) {
                RedMagicGameSpaceRoot(
                    state = state,
                    activeOutfitId = activeFilamentOutfitId.value,
                    filamentModelVersion = filamentModelVersion.intValue,
                    onSelectOutfit = { id ->
                        markUserActivity()
                        hapticTap()
                        FilamentModelStore.setActiveOutfitId(this@MainActivity, id)
                        activeFilamentOutfitId.value = id
                        val label = FilamentModelStore.bundledOutfits.firstOrNull { it.id == id }?.label ?: "CUSTOM"
                        uiState.update { it.copy(mika3DPose = Mika3DPose.WAVE, mikaStatusLine = "3D Outfit switched to $label! Kaisa lag raha hai?") }
                    },
                    showStudio = showStudioDrawer.value,
                    studioTab = studioTabIndex.intValue,
                    showChat = showChatDrawer.value,
                    showAddGame = showAddGameDrawer.value,
                    allApps = installableApps.value,
                    onPointFeature = { side, featureId ->
                        markUserActivity()
                        hapticTap()
                        val pose = when (side) {
                            "LEFT" -> Mika3DPose.POINT_LEFT
                            "RIGHT" -> Mika3DPose.POINT_RIGHT
                            else -> Mika3DPose.POINT_DOWN
                        }
                        uiState.update { it.copy(mika3DPose = pose, activeWireTarget = side) }
                        if (featureId != null) openFeatureHelp(featureId)
                    },
                    onSelectMode = { markUserActivity(); hapticTap(); selectMode(it) },
                    onSelectGame = { markUserActivity(); hapticTap(); selectGame(it) },
                    onLaunchGame = { markUserActivity(); launchBoostedGame(it) },
                    onToggleHud = { markUserActivity(); hapticTap(); uiState.update { it.copy(mika3DPose = Mika3DPose.POINT_DOWN, activeWireTarget = "DOWN") }; toggleOverlayHud() },
                    onToggle3DMika = { markUserActivity(); hapticTap(); uiState.update { it.copy(mika3DPose = Mika3DPose.WAVE, activeWireTarget = "DOWN") }; toggle3DMikaOverlay() },
                    onToggleNetGuard = { markUserActivity(); hapticTap(); uiState.update { it.copy(mika3DPose = Mika3DPose.POINT_LEFT, activeWireTarget = "LEFT") }; toggleNetGuard() },
                    onToggleDnd = { markUserActivity(); hapticTap(); uiState.update { it.copy(mika3DPose = Mika3DPose.POINT_LEFT, activeWireTarget = "LEFT") }; toggleDnd() },
                    onCycleCrosshair = { markUserActivity(); hapticTap(); uiState.update { it.copy(mika3DPose = Mika3DPose.POINT_LEFT, activeWireTarget = "LEFT") }; cycleCrosshair() },
                    onCycleFootstep = { markUserActivity(); hapticTap(); uiState.update { it.copy(mika3DPose = Mika3DPose.POINT_LEFT, activeWireTarget = "LEFT") }; cycleFootstepBoost() },
                    onToggleRgbEdge = { markUserActivity(); hapticTap(); val n = !uiState.value.rgbEdgeGlow; PrefsStore.setRgbEdgeGlowEnabled(this, n); uiState.update { it.copy(rgbEdgeGlow = n, mika3DPose = Mika3DPose.POINT_LEFT, activeWireTarget = "LEFT") }; syncOverlayNow() },
                    onToggleLiveGraph = { markUserActivity(); hapticTap(); val n = !uiState.value.liveGraphEnabled; PrefsStore.setLiveGraphEnabled(this, n); uiState.update { it.copy(liveGraphEnabled = n, mika3DPose = Mika3DPose.POINT_LEFT, activeWireTarget = "LEFT") }; syncOverlayNow() },
                    onToggleAuxLine = {
                        markUserActivity(); hapticTap()
                        val nextCfg = uiState.value.energyCube.copy(auxiliaryLineEnabled = !uiState.value.auxLineEnabled)
                        PrefsStore.saveEnergyCube(this, nextCfg)
                        uiState.update { it.copy(auxLineEnabled = nextCfg.auxiliaryLineEnabled, energyCube = nextCfg) }
                        syncOverlayNow()
                    },
                    onToggleCounter = {
                        markUserActivity(); hapticTap()
                        val nextCfg = uiState.value.energyCube.copy(counterOverlayEnabled = !uiState.value.counterOverlayEnabled)
                        PrefsStore.saveEnergyCube(this, nextCfg)
                        uiState.update { it.copy(counterOverlayEnabled = nextCfg.counterOverlayEnabled, energyCube = nextCfg) }
                        syncOverlayNow()
                    },
                    onToggleCrosshairHide = {
                        markUserActivity(); hapticTap()
                        val nextCfg = uiState.value.energyCube.copy(crosshairQuickHide = !uiState.value.crosshairQuickHide)
                        PrefsStore.saveEnergyCube(this, nextCfg)
                        uiState.update { it.copy(crosshairQuickHide = nextCfg.crosshairQuickHide, energyCube = nextCfg) }
                        syncOverlayNow()
                    },
                    onRequestVision = { markUserActivity(); hapticTap(); uiState.update { it.copy(mika3DPose = Mika3DPose.POINT_RIGHT, activeWireTarget = "RIGHT") }; toggleScreenVision() },
                    onPlayQuickSong = { markUserActivity(); hapticTap(); showChatDrawer.value = true; askMika("Mika koi trending song play karo") },
                    onTapMika = { markUserActivity(); hapticTap(); onMikaTapped() },
                    onToggleDashboard3D = { markUserActivity(); uiState.update { it.copy(mika3DModeOnDashboard = !it.mika3DModeOnDashboard) } },
                    onStartVoiceInput = { markUserActivity(); hapticTap(); startVoiceInput() },
                    onOpenUniverse = { universeInitialMode.value = "HUB"; showUniverseModal.value = true },
                    onOpenFeatureInventory = { universeInitialMode.value = "FEATURES"; showUniverseModal.value = true },
                    onOpenStudio = { tab -> markUserActivity(); hapticTap(); studioTabIndex.intValue = tab; showChatDrawer.value = false; showAddGameDrawer.value = false; showStudioDrawer.value = true },
                    onCloseStudio = { showStudioDrawer.value = false },
                    onChangeStudioTab = { studioTabIndex.intValue = it },
                    onOpenChat = { markUserActivity(); hapticTap(); showStudioDrawer.value = false; showAddGameDrawer.value = false; showChatDrawer.value = true },
                    onCloseChat = { showChatDrawer.value = false },
                    onOpenAddGame = { markUserActivity(); showStudioDrawer.value = false; showChatDrawer.value = false; loadAllAppsAndOpenDrawer() },
                    onCloseAddGame = { showAddGameDrawer.value = false },
                    onAddGamePkg = { pkg -> PrefsStore.addCustomGame(this, pkg); showAddGameDrawer.value = false; refreshGames() },
                    onSendChat = { markUserActivity(); askMika(it) },
                    onClearChat = { MikaAiBrain.clearChatHistory(); uiState.update { it.copy(chatMessages = emptyList()) } },
                    onDismissHelp = { uiState.update { it.copy(activeFeatureHelp = null) } },
                    onAskLiveFeatureExample = { info ->
                        uiState.update { it.copy(activeFeatureHelp = null) }
                        showChatDrawer.value = true
                        askMika("${info.title} feature kya hota hai? BGMI/Free Fire mein isko kab, kahan aur kyu use karna chahiye — 1 short real example ke saath samjhao!")
                    },
                    onUpdateTheme = { style -> PrefsStore.setThemeStyle(this, style); uiState.update { it.copy(themeStyle = style) }; syncOverlayNow() },
                    onUpdateAccent = { pal -> PrefsStore.setAccentPalette(this, pal); uiState.update { it.copy(accentPalette = pal) }; syncOverlayNow() },
                    onUpdateGlassOpacity = { op -> PrefsStore.setGlassOpacity(this, op); uiState.update { it.copy(glassOpacity = op) } },
                    onToggleParticles = { en -> PrefsStore.setAmbientParticlesEnabled(this, en); uiState.update { it.copy(ambientParticles = en) } },
                    onSelectPose = { p -> markUserActivity(); uiState.update { it.copy(mika3DPose = p) } },
                    onUpdate3DAppearance = { app -> PrefsStore.saveMika3DAppearance(this, app); uiState.update { it.copy(mika3DAppearance = app) }; syncOverlayNow() },
                    onToggleAutonomousTalk = { en -> PrefsStore.setAutonomousTalkEnabled(this, en); uiState.update { it.copy(autonomousTalkEnabled = en) } },
                    onSaveIdentityAndAi = { aiN, userN, prov, key, url, mod, pers, pitch, speed, voice ->
                        PrefsStore.setAiName(this, aiN)
                        PrefsStore.setUserName(this, userN)
                        PrefsStore.setAiProvider(this, prov)
                        PrefsStore.setGeminiApiKey(this, key)
                        PrefsStore.setCustomBaseUrl(this, url)
                        PrefsStore.setCustomModelName(this, mod)
                        PrefsStore.setMikaPersonality(this, pers)
                        PrefsStore.setVoicePitch(this, pitch)
                        PrefsStore.setVoiceSpeed(this, speed)
                        PrefsStore.setVoiceEnabled(this, voice)
                        mikaVoice?.updateTuning(pitch, speed)
                        MikaAiBrain.clearModelCache()
                        uiState.update {
                            it.copy(
                                aiName = PrefsStore.getAiName(this),
                                userName = PrefsStore.getUserName(this),
                                aiProvider = prov,
                                customBaseUrl = url,
                                customModelName = mod,
                                hasApiKey = key.filter { ch -> !ch.isWhitespace() }.isNotBlank(),
                                mikaPersonality = pers,
                                voicePitch = pitch,
                                voiceSpeed = speed,
                                mikaVoiceEnabled = voice,
                                mika3DPose = Mika3DPose.CHEER,
                                mikaStatusLine = "Saved! Ab main $aiN hoon aur tum $userN (${prov.label})!"
                            )
                        }
                        Toast.makeText(this, "AI & Identity saved!", Toast.LENGTH_SHORT).show()
                    },
                    onTestAi = {
                        lifecycleScope.launch {
                            val act = MikaAiBrain.askSmartText(this@MainActivity, "Say hello in 1 energetic line using my name and confirm AI + Voice is working!", uiState.value.telemetry, currentSelectedGameName())
                            uiState.update { it.copy(mika3DPose = Mika3DPose.CHEER, mikaModelLabel = MikaAiBrain.activeModelName, mikaStatusLine = act.cleanReply) }
                            speakIfEnabled(act.cleanReply)
                        }
                    },
                    onAddMemory = { f -> uiState.update { it.copy(memories = MikaMemoryStore.addMemory(this, f)) } },
                    onDeleteMemory = { id -> uiState.update { it.copy(memories = MikaMemoryStore.deleteMemory(this, id)) } },
                    onClearMemories = { uiState.update { it.copy(memories = MikaMemoryStore.clearAll(this)) } },
                    onSaveGameProfile = { prof -> PrefsStore.saveGameProfile(this, prof); uiState.update { it.copy(selectedGameProfile = prof) }; Toast.makeText(this, "Pro Profile saved!", Toast.LENGTH_SHORT).show() },
                    onPickCover = { coverPickerLauncher.launch("image/*") },
                    onClearCover = { val pkg = uiState.value.selectedGamePkg; PrefsStore.clearGameCover(this, pkg); uiState.update { it.copy(selectedGameProfile = PrefsStore.getGameProfile(this, pkg)) } },
                    onUpdateEnergyCube = { cfg ->
                        val clamped = cfg.clamped()
                        PrefsStore.saveEnergyCube(this, clamped)
                        uiState.update {
                            it.copy(
                                energyCube = clamped,
                                auxLineEnabled = clamped.auxiliaryLineEnabled,
                                counterOverlayEnabled = clamped.counterOverlayEnabled,
                                crosshairQuickHide = clamped.crosshairQuickHide
                            )
                        }
                        syncOverlayNow()
                    },
                    onApplyTriggerProfile = { tp ->
                        PrefsStore.setActiveTriggerProfileId(this, tp.id)
                        PrefsStore.setMode(this, tp.mode)
                        PrefsStore.setFootstepLevel(this, tp.footstepLevel)
                        val pkg = uiState.value.selectedGamePkg
                        val note = if (pkg.isNotBlank()) PrefsStore.appendFiberNote(this, pkg, "${tp.name}: ${tp.macroNote}") else uiState.value.selectedGameFiberNotes
                        uiState.update {
                            it.copy(
                                activeTriggerProfileId = tp.id,
                                mode = tp.mode,
                                crosshairStyle = tp.crosshair,
                                footstepBoostLevel = tp.footstepLevel,
                                selectedGameFiberNotes = note,
                                mikaStatusLine = "Scenario ${tp.name} applied (${tp.mode.title})!"
                            )
                        }
                        syncOverlayNow()
                        Toast.makeText(this, "Profile applied: ${tp.name}", Toast.LENGTH_SHORT).show()
                    },
                    onSaveFiberNote = { txt ->
                        val pkg = uiState.value.selectedGamePkg
                        PrefsStore.saveFiberNotes(this, pkg, txt)
                        uiState.update { it.copy(selectedGameFiberNotes = txt.take(240)) }
                        Toast.makeText(this, "Fiber note saved!", Toast.LENGTH_SHORT).show()
                    },
                    onPasteFiberClipboard = {
                        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                        val clip = cm?.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString().orEmpty().trim()
                        val pkg = uiState.value.selectedGamePkg
                        if (clip.isBlank()) {
                            Toast.makeText(this, "Clipboard empty!", Toast.LENGTH_SHORT).show()
                        } else {
                            val merged = PrefsStore.appendFiberNote(this, pkg, clip)
                            uiState.update { it.copy(selectedGameFiberNotes = merged) }
                            Toast.makeText(this, "Captured via Fiber Catcher!", Toast.LENGTH_SHORT).show()
                        }
                    }
                )
                if (showUniverseModal.value) {
                    val accentColor = if (state.accentPalette == AccentPalette.AUTO) Color(state.mode.accentHex) else Color(state.accentPalette.primaryHex)
                    MikaUniverseHubModal(
                        state = state,
                        accent = accentColor,
                        initialMode = universeInitialMode.value,
                        activeOutfitId = activeFilamentOutfitId.value,
                        filamentModelVersion = filamentModelVersion.intValue,
                        onSelectOutfit = { id ->
                            FilamentModelStore.setActiveOutfitId(this@MainActivity, id)
                            activeFilamentOutfitId.value = id
                        },
                        capturedCameraBitmap = capturedCameraBitmap.value,
                        cameraPermissionGranted = ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED || cameraPermissionGranted.value,
                        onImportGlbModel = { glbModelPickerLauncher.launch(arrayOf("application/octet-stream", "model/gltf-binary", "*/*")) },
                        onRequestCameraCapture = {
                            if (ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                                cameraPermissionGranted.value = true
                                cameraPreviewLauncher.launch(null)
                            } else {
                                cameraPermLauncher.launch(Manifest.permission.CAMERA)
                            }
                        },
                        onAskMikaText = { q ->
                            showUniverseModal.value = false
                            showChatDrawer.value = true
                            askMika(q)
                        },
                        onSpeak = { txt -> speakIfEnabled(txt) },
                        onRefreshMainState = {
                            uiState.update {
                                it.copy(
                                    memories = MikaMemoryStore.getMemories(this@MainActivity),
                                    ambientParticles = PrefsStore.isAmbientParticlesEnabled(this@MainActivity)
                                )
                            }
                        },
                        onClose = { showUniverseModal.value = false }
                    )
                }
            }
        }
    }

    override fun onDestroy() {
        mikaVoice?.shutdown()
        super.onDestroy()
    }

    private fun markUserActivity() { lastActivityMs = System.currentTimeMillis() }

    private fun hapticTap(heavy: Boolean = false) {
        runCatching {
            val vib = getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vib.vibrate(VibrationEffect.createOneShot(if (heavy) 55L else 18L, if (heavy) 220 else 95))
            } else {
                @Suppress("DEPRECATION")
                vib.vibrate(if (heavy) 55L else 18L)
            }
        }
    }

    private fun speakIfEnabled(text: String, explicitClip: String? = null) {
        if (PrefsStore.isVoiceEnabled(this)) mikaVoice?.speak(text, explicitClip)
    }

    private fun openFeatureHelp(featureId: String) {
        val info = FeatureCatalog.get(featureId)
        uiState.update { it.copy(activeFeatureHelp = info, mikaStatusLine = "${info.title}: ${info.shortDesc}") }
        speakIfEnabled("${info.title}. ${info.shortDesc}")
    }

    private fun startTelemetryAndIdleLoop() {
        lifecycleScope.launch {
            var idleTriggered = false
            var thermalWarned = false
            while (isActive) {
                val ping = TelemetryMonitor.measurePingMs()
                val t = withContext(Dispatchers.IO) { TelemetryMonitor.sampleFast(this@MainActivity, ping) }
                val idleMs = System.currentTimeMillis() - lastActivityMs

                uiState.update { st ->
                    val hist = (st.tempHistory + t.batteryTempC).takeLast(14)
                    var nextPose = st.mika3DPose
                    var nextLine = st.mikaStatusLine
                    var nextWire = st.activeWireTarget
                    val isPointing = nextPose == Mika3DPose.POINT_LEFT || nextPose == Mika3DPose.POINT_RIGHT || nextPose == Mika3DPose.POINT_DOWN
                    val isMediaTek = st.hardwareProfile.socLabel.contains("MediaTek", true)
                    val warnThreshold = if (isMediaTek) 39.5f else 41.5f

                    if (idleMs in 3500L..6999L && isPointing) {
                        nextPose = Mika3DPose.STAND
                        nextWire = ""
                    }
                    if (idleMs >= 7000L && !idleTriggered && !showChatDrawer.value && !showStudioDrawer.value) {
                        idleTriggered = true
                        nextPose = Mika3DPose.SLEEPY
                        MikaLiveBridge.emotionId.value = "SLEEPY"
                        MikaLiveBridge.moodLabel.value = "Sleepy"
                        val lines = listOf(
                            "Yaaawn... ${st.userName}, neend aa rahi hai! Kuch bolo ya game start karein?",
                            "Oye ${st.userName}, so gaye kya? ${st.aiName} bore ho rahi hai — ek joke sunau?",
                            "${st.userName}, tap karo na ya koi song sunne ka mood hai?"
                        )
                        val pick = lines[((System.currentTimeMillis() / 1000L) % lines.size).toInt()]
                        nextLine = pick
                        if (st.autonomousTalkEnabled) speakIfEnabled(pick)
                    } else if (idleMs < 2500L) {
                        idleTriggered = false
                        if (MikaLiveBridge.emotionId.value == "SLEEPY") {
                            MikaLiveBridge.emotionId.value = "JOY"
                            MikaLiveBridge.moodLabel.value = "Happy & Ready"
                        }
                    }

                    if (t.batteryTempC >= warnThreshold && !thermalWarned) {
                        thermalWarned = true
                        nextLine = "${st.userName}, temp ${"%.1f".format(t.batteryTempC)}°C! ${if (isMediaTek) "MediaTek Mali guard: " else ""}Brightness kam ya ECO mode lagao!"
                        if (st.autonomousTalkEnabled) speakIfEnabled(nextLine)
                    } else if (t.batteryTempC < warnThreshold - 1.5f) {
                        thermalWarned = false
                    }

                    st.copy(
                        telemetry = t,
                        tempHistory = hist,
                        mika3DPose = nextPose,
                        activeWireTarget = nextWire,
                        mikaStatusLine = nextLine,
                        hudActive = GameOverlayService.isRunning,
                        netGuardActive = NetGuardVpnService.isRunning,
                        visionActive = ScreenVisionService.isRunning,
                        mikaModelLabel = MikaAiBrain.activeModelName
                    )
                }
                delay(2200L)
            }
        }
    }

    private fun refreshGames() {
        lifecycleScope.launch {
            val list = withContext(Dispatchers.IO) { GameScanner.scanGames(this@MainActivity) }
            val cur = uiState.value.selectedGamePkg
            val next = if (list.any { it.packageName == cur }) cur else list.firstOrNull()?.packageName.orEmpty()
            uiState.update {
                it.copy(
                    games = list,
                    selectedGamePkg = next,
                    selectedGameProfile = PrefsStore.getGameProfile(this@MainActivity, next),
                    selectedGamePlaytimeMin = PrefsStore.getGamePlaytimeMinutes(this@MainActivity, next),
                    selectedGameFiberNotes = PrefsStore.getFiberNotes(this@MainActivity, next)
                )
            }
        }
    }

    private fun selectGame(pkg: String) {
        uiState.update {
            it.copy(
                selectedGamePkg = pkg,
                selectedGameProfile = PrefsStore.getGameProfile(this, pkg),
                selectedGamePlaytimeMin = PrefsStore.getGamePlaytimeMinutes(this, pkg),
                selectedGameFiberNotes = PrefsStore.getFiberNotes(this, pkg),
                mika3DPose = Mika3DPose.POINT_LEFT,
                activeWireTarget = "LEFT"
            )
        }
    }

    private fun loadAllAppsAndOpenDrawer() {
        lifecycleScope.launch {
            installableApps.value = withContext(Dispatchers.IO) { GameScanner.scanAllLaunchableApps(this@MainActivity) }
            showAddGameDrawer.value = true
        }
    }

    private fun currentSelectedGameName(): String =
        uiState.value.games.firstOrNull { it.packageName == uiState.value.selectedGamePkg }?.name ?: "Mobile Game"

    private fun selectMode(mode: PerformanceMode) {
        PrefsStore.setMode(this, mode)
        val u = PrefsStore.getUserName(this)
        val msg = "$u, ${mode.title} mode active! ${mode.subtitle}"
        uiState.update { it.copy(mode = mode, mika3DPose = Mika3DPose.CHEER, mikaStatusLine = msg) }
        syncOverlayNow()
        speakIfEnabled(msg)
    }

    private fun onMikaTapped() {
        MikaLiveBridge.headPatSignal.intValue += 1
        MikaLiveBridge.bondLevel.intValue += 1
        MikaLiveBridge.emotionId.value = "FUN"
        MikaLiveBridge.moodLabel.value = "Loved (Head Pat)"
        SciFiSfxEngine.play(this, SciFiSfx.HEAD_PAT)
        val u = PrefsStore.getUserName(this)
        val msg = "Ehehe~ $u! Head pat bahut accha laga! Bond Lv.${MikaLiveBridge.bondLevel.intValue} ho gaya!"
        uiState.update { it.copy(mika3DPose = Mika3DPose.WAVE, mikaStatusLine = msg) }
        speakIfEnabled(msg, "headpat")
    }

    private fun executeLocalSideEffects(act: MikaActionResult) {
        act.songQuery?.let { q -> MikaAiBrain.launchOnlineSong(this, q) }
        act.settingCommand?.let { (key, on) ->
            when (key) {
                "mode_eco" -> selectMode(PerformanceMode.ECO)
                "mode_balance" -> selectMode(PerformanceMode.GT_PRO)
                "mode_rise" -> selectMode(PerformanceMode.RISE)
                "mode_diablo" -> selectMode(PerformanceMode.DIABLO)
                "crosshair" -> { uiState.update { it.copy(crosshairStyle = if (on) CrosshairStyle.REDMAGIC_PLUS else CrosshairStyle.OFF) }; syncOverlayNow() }
                "crosshair_hide" -> {
                    val ec = uiState.value.energyCube.copy(crosshairQuickHide = on)
                    PrefsStore.saveEnergyCube(this, ec)
                    uiState.update { it.copy(crosshairQuickHide = on, energyCube = ec) }
                    syncOverlayNow()
                }
                "aux_line" -> {
                    val ec = uiState.value.energyCube.copy(auxiliaryLineEnabled = on)
                    PrefsStore.saveEnergyCube(this, ec)
                    uiState.update { it.copy(auxLineEnabled = on, energyCube = ec) }
                    syncOverlayNow()
                }
                "counter" -> {
                    val ec = uiState.value.energyCube.copy(counterOverlayEnabled = on)
                    PrefsStore.saveEnergyCube(this, ec)
                    uiState.update { it.copy(counterOverlayEnabled = on, energyCube = ec) }
                    syncOverlayNow()
                }
                "info_pill" -> {
                    val ec = uiState.value.energyCube.copy(infoPillEnabled = on)
                    PrefsStore.saveEnergyCube(this, ec)
                    uiState.update { it.copy(energyCube = ec) }
                    syncOverlayNow()
                }
                "footstep" -> { val l = if (on) 2 else 0; PrefsStore.setFootstepLevel(this, l); uiState.update { it.copy(footstepBoostLevel = l) }; syncOverlayNow() }
                "rgb" -> { PrefsStore.setRgbEdgeGlowEnabled(this, on); uiState.update { it.copy(rgbEdgeGlow = on) }; syncOverlayNow() }
                "graph" -> { PrefsStore.setLiveGraphEnabled(this, on); uiState.update { it.copy(liveGraphEnabled = on) }; syncOverlayNow() }
                "3dmika" -> { PrefsStore.setMika3DOverlayEnabled(this, on); uiState.update { it.copy(mika3DOverlayEnabled = on) }; syncOverlayNow() }
                "voice" -> { PrefsStore.setVoiceEnabled(this, on); uiState.update { it.copy(mikaVoiceEnabled = on) } }
                "dnd" -> toggleDnd()
                "netguard" -> if (on != NetGuardVpnService.isRunning) toggleNetGuard()
                "brightness_up", "brightness_down" -> if (Settings.System.canWrite(this)) {
                    runCatching {
                        val cur = Settings.System.getInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS, 140)
                        val next = if (key == "brightness_up") (cur + 55).coerceAtMost(255) else (cur - 55).coerceAtLeast(25)
                        Settings.System.putInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
                        Settings.System.putInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS, next)
                    }
                }
                "volume_up", "volume_down" -> {
                    val am = getSystemService(Context.AUDIO_SERVICE) as android.media.AudioManager
                    am.adjustStreamVolume(
                        android.media.AudioManager.STREAM_MUSIC,
                        if (key == "volume_up") android.media.AudioManager.ADJUST_RAISE else android.media.AudioManager.ADJUST_LOWER,
                        android.media.AudioManager.FLAG_SHOW_UI
                    )
                }
                "fiber_save" -> {
                    val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                    val clip = cm?.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString().orEmpty().trim()
                    val pkg = uiState.value.selectedGamePkg
                    if (clip.isNotBlank() && pkg.isNotBlank()) {
                        val merged = PrefsStore.appendFiberNote(this, pkg, clip)
                        uiState.update { it.copy(selectedGameFiberNotes = merged) }
                    }
                }
            }
        }
    }

    private fun askMika(question: String) {
        val q = question.trim()
        if (q.isEmpty()) return
        uiState.update { it.copy(chatMessages = (it.chatMessages + AiChatItem(System.currentTimeMillis(), false, q)).takeLast(24), isMikaThinking = true) }
        lifecycleScope.launch {
            val act = MikaAiBrain.askSmartText(this@MainActivity, q, uiState.value.telemetry, currentSelectedGameName())
            executeLocalSideEffects(act)
            val disp = if (act.savedMemory != null) "${act.cleanReply}  [🧠 Remembered]" else act.cleanReply
            uiState.update {
                it.copy(
                    chatMessages = (it.chatMessages + AiChatItem(System.currentTimeMillis() + 1, true, disp)).takeLast(24),
                    isMikaThinking = false,
                    mika3DPose = act.pose ?: it.mika3DPose,
                    memories = MikaMemoryStore.getMemories(this@MainActivity),
                    mikaModelLabel = MikaAiBrain.activeModelName,
                    mikaStatusLine = disp
                )
            }
            speakIfEnabled(act.cleanReply)
        }
    }

    private fun startVoiceInput() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            audioPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
            Toast.makeText(this, "Mic permission Allow karo, phir 🎤 dabao!", Toast.LENGTH_SHORT).show()
            return
        }
        if (isVoiceRecording) { MikaVoiceRecorder.stopEarly(); return }
        isVoiceRecording = true
        showChatDrawer.value = true
        uiState.update { it.copy(isMikaThinking = true, mikaStatusLine = "🔴 Sun rahi hoon (5s)... Hinglish mein bolo! (Dobara 🎤 dabao bhejne ke liye)") }
        lifecycleScope.launch {
            val wav = MikaVoiceRecorder.recordWavBytes(5000L)
            isVoiceRecording = false
            if (wav == null) {
                uiState.update { it.copy(isMikaThinking = false, mikaStatusLine = "Voice record nahi hui — dobara try karo!") }
                return@launch
            }
            uiState.update { it.copy(chatMessages = (it.chatMessages + AiChatItem(System.currentTimeMillis(), false, "🎤 [Voice Message]")).takeLast(24)) }
            val act = MikaAiBrain.askSmartAudio(this@MainActivity, wav, uiState.value.telemetry, currentSelectedGameName())
            executeLocalSideEffects(act)
            val disp = if (act.savedMemory != null) "${act.cleanReply}  [🧠 Remembered]" else act.cleanReply
            uiState.update {
                it.copy(
                    chatMessages = (it.chatMessages + AiChatItem(System.currentTimeMillis() + 1, true, disp)).takeLast(24),
                    isMikaThinking = false,
                    mika3DPose = act.pose ?: it.mika3DPose,
                    memories = MikaMemoryStore.getMemories(this@MainActivity),
                    mikaModelLabel = MikaAiBrain.activeModelName,
                    mikaStatusLine = disp
                )
            }
            speakIfEnabled(act.cleanReply)
        }
    }

    private fun launchBoostedGame(game: GameAppInfo) {
        hapticTap(heavy = true)
        val prof = PrefsStore.getGameProfile(this, game.packageName)
        val userName = PrefsStore.getUserName(this)
        PrefsStore.setMode(this, prof.mode)
        PrefsStore.setFootstepLevel(this, prof.footstepLevel)
        PrefsStore.setRgbEdgeGlowEnabled(this, prof.autoRgbEdge)
        PrefsStore.setLiveGraphEnabled(this, prof.autoLiveGraph)
        PrefsStore.setMika3DOverlayEnabled(this, prof.auto3DMika)

        if (prof.autoBrightnessPct in 20..100 && Settings.System.canWrite(this)) {
            runCatching {
                Settings.System.putInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
                Settings.System.putInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS, ((prof.autoBrightnessPct / 100f) * 255f).toInt().coerceIn(25, 255))
            }
        }
        if (prof.autoDnd) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.isNotificationPolicyAccessGranted) nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
        }
        if (prof.autoNetGuard && VpnService.prepare(this) == null) startNetGuardService(game.packageName)

        val entryHype = if (prof.customNote.isNotBlank()) {
            "Let's go $userName! ${game.name} boosted in ${prof.mode.title}! Note: ${prof.customNote}"
        } else {
            "Game entry ready $userName! ${game.name} ke liye 3D Mika aur Sidebar lock ho gaya hai — clutch maarna hai!"
        }
        uiState.update {
            it.copy(
                mode = prof.mode,
                crosshairStyle = prof.crosshair,
                footstepBoostLevel = prof.footstepLevel,
                rgbEdgeGlow = prof.autoRgbEdge,
                liveGraphEnabled = prof.autoLiveGraph,
                mika3DOverlayEnabled = prof.auto3DMika,
                mika3DPose = Mika3DPose.CHEER,
                mikaStatusLine = entryHype
            )
        }
        if (prof.voiceBriefing) speakIfEnabled(entryHype)

        if (Settings.canDrawOverlays(this)) {
            startOverlayService(game.name, prof.crosshair)
        } else {
            Toast.makeText(this, "Allow 'Display over other apps' for 3D Mika & Game Sidebar", Toast.LENGTH_LONG).show()
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION))
            return
        }
        packageManager.getLaunchIntentForPackage(game.packageName)?.let {
            it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(it)
        }
    }

    private fun toggleOverlayHud() {
        if (!Settings.canDrawOverlays(this)) {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION))
            return
        }
        if (GameOverlayService.isRunning) {
            startService(Intent(this, GameOverlayService::class.java).apply { action = GameOverlayService.ACTION_STOP })
            uiState.update { it.copy(hudActive = false) }
        } else {
            startOverlayService(currentSelectedGameName(), uiState.value.crosshairStyle)
            uiState.update { it.copy(hudActive = true) }
        }
    }

    private fun toggle3DMikaOverlay() {
        if (!Settings.canDrawOverlays(this)) {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION))
            return
        }
        val next = !PrefsStore.isMika3DOverlayEnabled(this)
        PrefsStore.setMika3DOverlayEnabled(this, next)
        uiState.update { it.copy(mika3DOverlayEnabled = next, hudActive = true, mikaStatusLine = if (next) "🧊 System-wide 3D Mika LIVE!" else "3D Mika Overlay OFF") }
        startOverlayService(currentSelectedGameName(), uiState.value.crosshairStyle)
    }

    private fun syncOverlayNow() {
        if (GameOverlayService.isRunning) startOverlayService(currentSelectedGameName(), uiState.value.crosshairStyle)
    }

    private fun startOverlayService(gameName: String, crosshair: CrosshairStyle) {
        val intent = Intent(this, GameOverlayService::class.java).apply {
            action = GameOverlayService.ACTION_START
            putExtra(GameOverlayService.EXTRA_GAME_NAME, gameName)
            putExtra(GameOverlayService.EXTRA_GAME_PKG, uiState.value.selectedGamePkg)
            putExtra(GameOverlayService.EXTRA_MODE, uiState.value.mode.id)
            putExtra(GameOverlayService.EXTRA_CROSSHAIR, crosshair.name)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(intent) else startService(intent)
    }

    private fun toggleNetGuard() {
        if (NetGuardVpnService.isRunning) {
            startService(Intent(this, NetGuardVpnService::class.java).apply { action = NetGuardVpnService.ACTION_STOP })
            uiState.update { it.copy(netGuardActive = false) }
            return
        }
        pendingVpnGamePkg = uiState.value.selectedGamePkg
        val prep = VpnService.prepare(this)
        if (prep != null) vpnPermissionLauncher.launch(prep) else startNetGuardService(pendingVpnGamePkg)
    }

    private fun startNetGuardService(gamePkg: String) {
        val i = Intent(this, NetGuardVpnService::class.java).apply {
            action = NetGuardVpnService.ACTION_START
            putExtra(NetGuardVpnService.EXTRA_ALLOWED_PACKAGE, gamePkg)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(i) else startService(i)
        uiState.update { it.copy(netGuardActive = true) }
    }

    private fun toggleDnd() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (!nm.isNotificationPolicyAccessGranted) {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
            return
        }
        val next = !uiState.value.dndActive
        nm.setInterruptionFilter(if (next) NotificationManager.INTERRUPTION_FILTER_PRIORITY else NotificationManager.INTERRUPTION_FILTER_ALL)
        uiState.update { it.copy(dndActive = next) }
    }

    private fun cycleCrosshair() {
        val entries = CrosshairStyle.entries
        val next = entries[(entries.indexOf(uiState.value.crosshairStyle) + 1) % entries.size]
        uiState.update { it.copy(crosshairStyle = next) }
        syncOverlayNow()
    }

    private fun cycleFootstepBoost() {
        val next = (uiState.value.footstepBoostLevel + 1) % 3
        PrefsStore.setFootstepLevel(this, next)
        uiState.update { it.copy(footstepBoostLevel = next) }
        syncOverlayNow()
    }

    private fun toggleScreenVision() {
        if (ScreenVisionService.isRunning) {
            startService(Intent(this, ScreenVisionService::class.java).apply { action = ScreenVisionService.ACTION_STOP })
            uiState.update { it.copy(visionActive = false) }
            return
        }
        val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        projectionLauncher.launch(mpm.createScreenCaptureIntent())
    }
}

@Composable
private fun MikaAiHomeRoot(
    state: TurboUiState,
    activeOutfitId: String,
    filamentModelVersion: Int,
    onSelectOutfit: (String) -> Unit,
    showStudio: Boolean,
    studioTab: Int,
    showChat: Boolean,
    showAddGame: Boolean,
    allApps: List<Pair<String, String>>,
    onPointFeature: (String, String?) -> Unit,
    onSelectMode: (PerformanceMode) -> Unit,
    onSelectGame: (String) -> Unit,
    onLaunchGame: (GameAppInfo) -> Unit,
    onToggleHud: () -> Unit,
    onToggle3DMika: () -> Unit,
    onToggleNetGuard: () -> Unit,
    onToggleDnd: () -> Unit,
    onCycleCrosshair: () -> Unit,
    onCycleFootstep: () -> Unit,
    onToggleRgbEdge: () -> Unit,
    onToggleLiveGraph: () -> Unit,
    onRequestVision: () -> Unit,
    onPlayQuickSong: () -> Unit,
    onTapMika: () -> Unit,
    onToggleDashboard3D: () -> Unit,
    onStartVoiceInput: () -> Unit,
    onOpenUniverse: () -> Unit,
    onOpenStudio: (Int) -> Unit,
    onCloseStudio: () -> Unit,
    onChangeStudioTab: (Int) -> Unit,
    onOpenChat: () -> Unit,
    onCloseChat: () -> Unit,
    onOpenAddGame: () -> Unit,
    onCloseAddGame: () -> Unit,
    onAddGamePkg: (String) -> Unit,
    onSendChat: (String) -> Unit,
    onClearChat: () -> Unit,
    onDismissHelp: () -> Unit,
    onAskLiveFeatureExample: (FeatureInfo) -> Unit,
    onUpdateTheme: (UiThemeStyle) -> Unit,
    onUpdateAccent: (AccentPalette) -> Unit,
    onUpdateGlassOpacity: (Float) -> Unit,
    onToggleParticles: (Boolean) -> Unit,
    onSelectPose: (Mika3DPose) -> Unit,
    onUpdate3DAppearance: (Mika3DAppearance) -> Unit,
    onToggleAutonomousTalk: (Boolean) -> Unit,
    onSaveIdentityAndAi: (String, String, AiProvider, String, String, String, MikaPersonality, Float, Float, Boolean) -> Unit,
    onTestAi: () -> Unit,
    onAddMemory: (String) -> Unit,
    onDeleteMemory: (Long) -> Unit,
    onClearMemories: () -> Unit,
    onSaveGameProfile: (GameProfileConfig) -> Unit,
    onPickCover: () -> Unit,
    onClearCover: () -> Unit
) {
    val ctx = LocalContext.current
    var showSfxLab by remember { mutableStateOf(false) }
    var deckTab by remember { mutableIntStateOf(0) }
    var sfxOn by remember { mutableStateOf(SciFiSfxEngine.enabled) }
    val accent = Color(state.resolvedAccentHex())
    val glow = Color(state.resolvedGlowHex())
    val selectedGame = state.games.firstOrNull { it.packageName == state.selectedGamePkg } ?: state.games.firstOrNull()
    val selectedIconDrawable = remember(selectedGame?.packageName) {
        selectedGame?.let { runCatching { ctx.packageManager.getApplicationIcon(it.packageName) }.getOrNull() }
    }
    val gameAmbientColor = remember(selectedGame?.packageName, accent) { extractDominantIconColor(selectedIconDrawable, accent) }

    Box(modifier = Modifier.fillMaxSize()) {
        PcbFuturisticBackdrop(
            themeStyle = state.themeStyle,
            accent = accent,
            glow = glow,
            activeWireTarget = state.activeWireTarget,
            ambientParticles = state.ambientParticles,
            lowPowerFreeze = state.telemetry.thermalSeverity >= 2
        )

        // === MIKA AI v3.2 FLAGSHIP DEMO-STYLE CYBER-IDOL STUDIO LAYOUT ===
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF060814), Color(0xFF0B0F26), Color(0xFF120B24))
                    )
                )
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            // === SLEEK FLOATING TOP HUD BAR ===
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Brush.horizontalGradient(listOf(Color(0xFFEC4899), Color(0xFF06B6D4))))
                            .padding(1.5.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_launcher_foreground),
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(9.dp))
                        )
                    }
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("${state.aiName.uppercase()} AI", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Black, letterSpacing = 1.2.sp)
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(Brush.horizontalGradient(listOf(Color(0xFFEC4899), Color(0xFF06B6D4))))
                                    .padding(horizontal = 6.dp, vertical = 1.dp)
                            ) {
                                Text("v3.2 LIVE", color = Color.White, fontSize = 7.5.sp, fontWeight = FontWeight.Black)
                            }
                        }
                        Text("VROID 3D • 57 MORPHS • NEURAL VOICE • ${state.hardwareProfile.tierLabel}", color = Color(0xFF38BDF8), fontSize = 7.5.sp, fontWeight = FontWeight.Bold)
                    }
                }

                // Compact Live Telemetry Pills
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    NeonReactorGauge(1f - (state.telemetry.ramUsedPercent / 100f), "RAM", "${state.telemetry.freeRamMb}M", Color(0xFF00F0FF), state.themeStyle)
                    NeonReactorGauge((state.telemetry.batteryTempC - 25f) / 23f, "TEMP", "${"%.1f".format(state.telemetry.batteryTempC)}°C", if (state.telemetry.batteryTempC >= 41f) Color(0xFFFF3B5C) else Color(0xFF4ADE80), state.themeStyle)
                    NeonReactorGauge(state.telemetry.refreshRateHz / 120f, "HZ", "${state.telemetry.refreshRateHz}", Color(0xFF38BDF8), state.themeStyle)
                    NeonReactorGauge((1f - state.telemetry.pingMs / 180f).coerceIn(0.1f, 1f), "PING", "${state.telemetry.pingMs}ms", if (state.telemetry.pingMs > 110) Color(0xFFFF7A18) else Color(0xFF2EE6D6), state.themeStyle)
                }

                // Quick Action Pills (Every tap has crisp RedMagic cyber SFX!)
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Brush.horizontalGradient(listOf(Color(0xFFEC4899).copy(alpha = 0.55f), Color(0xFF06B6D4).copy(alpha = 0.55f))))
                            .border(1.dp, Color(0xFF00F0FF), RoundedCornerShape(50))
                            .clickable {
                                MikaLiveBridge.emotionId.value = "JOY"
                                MikaLiveBridge.moodLabel.value = "Greeting You"
                                SciFiSfxEngine.play(ctx, SciFiSfx.MIKA_CHIME)
                                onSelectPose(Mika3DPose.WAVE)
                                MikaLiveBridge.voiceTrigger?.invoke("Hi Commander! Main Mika hoon, full 3D neural voice ready hai!", "greet")
                            }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(if (MikaLiveBridge.speakingLive.value) "SPEAKING..." else "VOICE HI", color = Color.White, fontSize = 8.5.sp, fontWeight = FontWeight.Black)
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color(0xFF7C3AED).copy(alpha = 0.35f))
                            .border(1.dp, Color(0xFFC084FC), RoundedCornerShape(50))
                            .clickable { SciFiSfxEngine.play(ctx, SciFiSfx.HOLOGRAM_PING); onOpenUniverse() }
                            .padding(horizontal = 9.dp, vertical = 5.dp)
                    ) { Text("UNIVERSE", color = Color.White, fontSize = 8.5.sp, fontWeight = FontWeight.Black) }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(accent.copy(alpha = 0.24f))
                            .border(1.dp, accent, RoundedCornerShape(50))
                            .clickable { SciFiSfxEngine.play(ctx, SciFiSfx.SIDEBAR_SLIDE); onOpenStudio(0) }
                            .padding(horizontal = 9.dp, vertical = 5.dp)
                    ) { Text("STUDIO", color = Color.White, fontSize = 8.5.sp, fontWeight = FontWeight.Black) }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.10f))
                            .border(1.dp, Color.White.copy(alpha = 0.30f), RoundedCornerShape(50))
                            .clickable { SciFiSfxEngine.play(ctx, SciFiSfx.TOGGLE_CLICK); onOpenAddGame() }
                            .padding(horizontal = 9.dp, vertical = 5.dp)
                    ) { Text("+ GAME", color = Color.White, fontSize = 8.5.sp, fontWeight = FontWeight.Bold) }
                }
            }

            Spacer(Modifier.height(8.dp))

            // === 2-ZONE HERO STUDIO STAGE (LEFT 47% FULL-HEIGHT 3D MIKA | RIGHT 53% GLASS COMMAND DECK) ===
            Row(
                modifier = Modifier.fillMaxWidth().weight(1f),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // === LEFT HERO STAGE: FULL-HEIGHT TRANSPARENT 3D VROID MIKA OVER NEON PEDESTAL ===
                Box(
                    modifier = Modifier
                        .weight(0.47f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(24.dp))
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    Color(0xFF2B1654),
                                    Color(0xFF10193B),
                                    Color(0xFF070A18)
                                )
                            )
                        )
                        .border(
                            1.2.dp,
                            Brush.horizontalGradient(listOf(Color(0xFFEC4899).copy(alpha = 0.7f), Color(0xFF00F0FF).copy(alpha = 0.8f))),
                            RoundedCornerShape(24.dp)
                        )
                ) {
                    // Glowing Holographic Floor Halo behind Mika
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 52.dp)
                            .fillMaxWidth(0.74f)
                            .height(42.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    listOf(Color(0x6600F0FF), Color(0x44EC4899), Color.Transparent)
                                )
                            )
                            .border(1.dp, Color(0x5500F0FF), CircleShape)
                    )

                    // Full-Height 3D VRoid Character (Transparent TextureView - Zero Black Box!)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = 44.dp)
                            .let { if (state.mika3DModeOnDashboard) it else it.clickable { SciFiSfxEngine.play(ctx, SciFiSfx.HEAD_PAT); onTapMika() } }
                    ) {
                        if (state.mika3DModeOnDashboard) {
                            FilamentMika3DView(
                                outfitId = activeOutfitId,
                                poseId = state.mika3DPose.id,
                                emotionId = MikaLiveBridge.emotionId.value,
                                isSpeaking = MikaLiveBridge.speakingLive.value,
                                headPatSignal = MikaLiveBridge.headPatSignal.intValue,
                                spinBounceSignal = MikaLiveBridge.spinBounceSignal.intValue,
                                modelVersion = filamentModelVersion,
                                onTapModel = {
                                    SciFiSfxEngine.play(ctx, SciFiSfx.HEAD_PAT)
                                    MikaLiveBridge.moodLabel.value = "Loved (Head Pat)"
                                    onTapMika()
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Image(
                                painter = painterResource(id = R.drawable.mika_avatar),
                                contentDescription = state.aiName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(20.dp))
                            )
                        }
                    }

                    // Floating Top-Left Mood + Bond Badge
                    Row(
                        modifier = Modifier.align(Alignment.TopStart).padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color(0xBB070B1A))
                                .border(1.dp, Color(0xFF00F0FF).copy(alpha = 0.7f), RoundedCornerShape(50))
                                .padding(horizontal = 9.dp, vertical = 3.dp)
                        ) {
                            Text("${state.aiName.uppercase()} • ${MikaLiveBridge.moodLabel.value}", color = Color.White, fontSize = 8.sp, fontWeight = FontWeight.Black)
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color(0x55EC4899))
                                .border(1.dp, Color(0xFFF472B6), RoundedCornerShape(50))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text("BOND Lv.${MikaLiveBridge.bondLevel.intValue}", color = Color(0xFFFBCFE8), fontSize = 8.sp, fontWeight = FontWeight.Black)
                        }
                    }

                    // Floating Top-Right 3D/2D Mode Switcher
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color(0xBB070B1A))
                            .border(1.dp, Color(0xFF00F0FF), RoundedCornerShape(50))
                            .clickable { SciFiSfxEngine.play(ctx, SciFiSfx.TOGGLE_CLICK); onToggleDashboard3D() }
                            .padding(horizontal = 9.dp, vertical = 3.dp)
                    ) {
                        Text(if (state.mika3DModeOnDashboard) "3D 360°" else "2D ART", color = Color(0xFF00F0FF), fontSize = 8.sp, fontWeight = FontWeight.Black)
                    }

                    // Bottom Floating Subtitle + Quick Action Glass Dock
                    Column(
                        modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xCC070B1C))
                                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(12.dp))
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(
                                state.mikaStatusLine,
                                color = Color(0xFFE2E8F0),
                                fontSize = 8.5.sp,
                                lineHeight = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            listOf(
                                Triple("HEAD PAT", Color(0xFFEC4899), 0),
                                Triple("SPIN 360°", Color(0xFF06B6D4), 1),
                                Triple("AI CHAT", Color(0xFF8B5CF6), 2),
                                Triple("MIC TALK", Color(0xFF10B981), 3)
                            ).forEach { (label, tint, idx) ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(tint.copy(alpha = 0.28f))
                                        .border(1.dp, tint.copy(alpha = 0.85f), RoundedCornerShape(10.dp))
                                        .clickable {
                                            when (idx) {
                                                0 -> {
                                                    MikaLiveBridge.moodLabel.value = "Loved (Head Pat)"
                                                    SciFiSfxEngine.play(ctx, SciFiSfx.HEAD_PAT)
                                                    onTapMika()
                                                }
                                                1 -> {
                                                    MikaLiveBridge.spinBounceSignal.intValue += 1
                                                    MikaLiveBridge.emotionId.value = "SURPRISED"
                                                    MikaLiveBridge.moodLabel.value = "360° Spin!"
                                                    SciFiSfxEngine.play(ctx, SciFiSfx.SPIN_BOUNCE)
                                                    onSelectPose(Mika3DPose.DANCE)
                                                    MikaLiveBridge.voiceTrigger?.invoke("Whoa~ 360 spin bounce!", "dance")
                                                }
                                                2 -> {
                                                    SciFiSfxEngine.play(ctx, SciFiSfx.HOLOGRAM_PING)
                                                    onOpenChat()
                                                }
                                                else -> {
                                                    SciFiSfxEngine.play(ctx, SciFiSfx.HOLOGRAM_PING)
                                                    onStartVoiceInput()
                                                }
                                            }
                                        }
                                        .padding(vertical = 6.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(label, color = Color.White, fontSize = 8.sp, fontWeight = FontWeight.Black, maxLines = 1)
                                }
                            }
                        }
                    }
                }

                // === RIGHT GLASSMORPHIC COMMAND DECK (CLEAN 4-TAB REDMAGIC / DEMO PANEL) ===
                Box(
                    modifier = Modifier
                        .weight(0.53f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color(0xCC090F22))
                        .border(1.dp, Color(0xFF38BDF8).copy(alpha = 0.35f), RoundedCornerShape(24.dp))
                        .padding(10.dp)
                ) {
                    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        // 4-Tab Segmented Switcher
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xAA040712))
                                .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(12.dp))
                                .padding(3.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            listOf("GAMES", "MIKA 3D", "VOICE & SFX", "PRO MODS").forEachIndexed { idx, title ->
                                val active = deckTab == idx
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(
                                            if (active) Brush.horizontalGradient(listOf(Color(0xFF06B6D4).copy(alpha = 0.55f), Color(0xFF8B5CF6).copy(alpha = 0.55f)))
                                            else Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                                        )
                                        .border(1.dp, if (active) Color(0xFF00F0FF) else Color.Transparent, RoundedCornerShape(9.dp))
                                        .clickable {
                                            SciFiSfxEngine.play(ctx, SciFiSfx.TOGGLE_CLICK)
                                            deckTab = idx
                                        }
                                        .padding(vertical = 6.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(title, color = if (active) Color.White else Color(0xFF94A3B8), fontSize = 8.5.sp, fontWeight = FontWeight.Black, maxLines = 1)
                                }
                            }
                        }

                        // Tab Content Body
                        Column(
                            modifier = Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            when (deckTab) {
                                0 -> {
                                    // === TAB 0: FLAGSHIP GAME LAUNCHER + PERFORMANCE MODE + QUICK TOOLS ===
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(
                                                Brush.horizontalGradient(
                                                    listOf(gameAmbientColor.copy(alpha = 0.25f), Color(0xDD0B132B))
                                                )
                                            )
                                            .border(1.dp, gameAmbientColor.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                                            .padding(12.dp)
                                    ) {
                                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                                    if (selectedIconDrawable != null) {
                                                        Image(
                                                            bitmap = selectedIconDrawable.toBitmap(96, 96).asImageBitmap(),
                                                            contentDescription = null,
                                                            modifier = Modifier.size(40.dp).clip(RoundedCornerShape(11.dp))
                                                        )
                                                    }
                                                    Column {
                                                        Text(selectedGame?.name ?: "Add a Game", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                        Text("${state.mode.title} • ${state.telemetry.refreshRateHz}Hz READY", color = Color(0xFF4ADE80), fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
                                                    }
                                                }
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(9.dp))
                                                        .background(Color.White.copy(alpha = 0.10f))
                                                        .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(9.dp))
                                                        .clickable { SciFiSfxEngine.play(ctx, SciFiSfx.TOGGLE_CLICK); onOpenStudio(4) }
                                                        .padding(horizontal = 9.dp, vertical = 5.dp)
                                                ) { Text("PRO TUNE", color = Color.White, fontSize = 8.sp, fontWeight = FontWeight.Black) }
                                            }

                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Box(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .clip(RoundedCornerShape(12.dp))
                                                        .background(Brush.horizontalGradient(listOf(Color(0xFF10B981), Color(0xFF06B6D4), Color(0xFF8B5CF6))))
                                                        .clickable {
                                                            SciFiSfxEngine.play(ctx, SciFiSfx.IGNITION, HapticPattern.IGNITION)
                                                            selectedGame?.let(onLaunchGame) ?: onOpenAddGame()
                                                        }
                                                        .padding(vertical = 11.dp),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text("BOOST & PLAY ▶", color = Color(0xFF040712), fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                                                }
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(12.dp))
                                                        .background(Color(0xAA081126))
                                                        .border(1.dp, Color(0xFF00F0FF).copy(alpha = 0.65f), RoundedCornerShape(12.dp))
                                                        .clickable { SciFiSfxEngine.play(ctx, SciFiSfx.HOLOGRAM_PING); onRequestVision() }
                                                        .padding(horizontal = 12.dp, vertical = 11.dp),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text("VISION", color = Color(0xFF00F0FF), fontSize = 9.sp, fontWeight = FontWeight.Black)
                                                }
                                            }
                                        }
                                    }

                                    // Installed Games Carousel
                                    Row(
                                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        state.games.forEach { game ->
                                            val sel = game.packageName == selectedGame?.packageName
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(if (sel) Color(0x4400F0FF) else Color(0xAA060B18))
                                                    .border(1.dp, if (sel) Color(0xFF00F0FF) else Color.White.copy(alpha = 0.14f), RoundedCornerShape(10.dp))
                                                    .clickable {
                                                        SciFiSfxEngine.play(ctx, SciFiSfx.TOGGLE_CLICK)
                                                        onSelectGame(game.packageName)
                                                    }
                                                    .padding(horizontal = 11.dp, vertical = 6.dp)
                                            ) {
                                                Text(game.name, color = Color.White, fontSize = 8.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                            }
                                        }
                                    }

                                    // Performance Mode Bar
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        PerformanceMode.entries.forEach { m ->
                                            val sel = state.mode == m
                                            val mc = when (m) {
                                                PerformanceMode.ECO -> Color(0xFF22C55E)
                                                PerformanceMode.GT_PRO -> Color(0xFFF59E0B)
                                                PerformanceMode.RISE -> Color(0xFFE51E3D)
                                                PerformanceMode.DIABLO -> Color(0xFFFF0033)
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(if (sel) mc.copy(alpha = 0.30f) else Color(0xAA060B18))
                                                    .border(1.dp, if (sel) mc else Color.White.copy(alpha = 0.14f), RoundedCornerShape(10.dp))
                                                    .clickable {
                                                        SciFiSfxEngine.play(ctx, SciFiSfx.MODE_SHIFT)
                                                        onSelectMode(m)
                                                    }
                                                    .padding(vertical = 8.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(m.title, color = if (sel) Color.White else Color(0xFFCBD5E1), fontSize = 8.5.sp, fontWeight = FontWeight.Black, maxLines = 1)
                                            }
                                        }
                                    }

                                    // Compact Floating Quick Tools Row
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        listOf(
                                            Triple("SIDEBAR", if (state.hudActive) "ON" else "OFF", state.hudActive),
                                            Triple("3D FLOAT", if (state.mika3DOverlayEnabled) "LIVE" else "OFF", state.mika3DOverlayEnabled),
                                            Triple("MUSIC", "PLAY", false),
                                            Triple("MEMORY", "${state.memories.size}", false)
                                        ).forEachIndexed { idx, (lbl, sub, active) ->
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clip(RoundedCornerShape(11.dp))
                                                    .background(if (active) Color(0x3300F0FF) else Color(0xAA060B18))
                                                    .border(1.dp, if (active) Color(0xFF00F0FF) else Color.White.copy(alpha = 0.14f), RoundedCornerShape(11.dp))
                                                    .clickable {
                                                        SciFiSfxEngine.play(ctx, if (idx == 0) SciFiSfx.SIDEBAR_SLIDE else SciFiSfx.TOGGLE_CLICK)
                                                        when (idx) {
                                                            0 -> onToggleHud()
                                                            1 -> onToggle3DMika()
                                                            2 -> onPlayQuickSong()
                                                            else -> onOpenStudio(3)
                                                        }
                                                    }
                                                    .padding(vertical = 7.dp, horizontal = 6.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                    Text(lbl, color = Color.White, fontSize = 8.sp, fontWeight = FontWeight.Black)
                                                    Text(sub, color = if (active) Color(0xFF00F0FF) else Color(0xFF94A3B8), fontSize = 7.5.sp, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        }
                                    }
                                }

                                1 -> {
                                    // === TAB 1: MIKA 3D OUTFITS, 57 FACIAL MORPHS & POSES ===
                                    Text("3D OUTFIT WARDROBE", color = Color(0xFF00F0FF), fontSize = 8.5.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        FilamentModelStore.bundledOutfits.forEach { outfit ->
                                            val sel = activeOutfitId == outfit.id
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(if (sel) Color(0x4400F0FF) else Color(0xAA060B18))
                                                    .border(1.dp, if (sel) Color(0xFF00F0FF) else Color.White.copy(alpha = 0.16f), RoundedCornerShape(10.dp))
                                                    .clickable {
                                                        SciFiSfxEngine.play(ctx, SciFiSfx.HOLOGRAM_PING)
                                                        onSelectOutfit(outfit.id)
                                                    }
                                                    .padding(vertical = 8.dp, horizontal = 4.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(outfit.label, color = Color.White, fontSize = 8.sp, fontWeight = FontWeight.Black, maxLines = 1)
                                            }
                                        }
                                    }

                                    Text("FACIAL EXPRESSIONS (57 MORPHS)", color = Color(0xFFF472B6), fontSize = 8.5.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                                    listOf(
                                        "CUTE" to "JOY",
                                        "SMILE" to "FUN",
                                        "SHOCK" to "SURPRISED",
                                        "SHY" to "SORROW",
                                        "POUT" to "ANGRY",
                                        "CALM" to "NEUTRAL"
                                    ).chunked(3).forEach { rowItems ->
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            rowItems.forEach { (lbl, emo) ->
                                                val active = MikaLiveBridge.emotionId.value == emo
                                                Box(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .background(if (active) Color(0x44EC4899) else Color(0xAA060B18))
                                                        .border(1.dp, if (active) Color(0xFFF472B6) else Color.White.copy(alpha = 0.16f), RoundedCornerShape(10.dp))
                                                        .clickable {
                                                            MikaLiveBridge.emotionId.value = emo
                                                            MikaLiveBridge.moodLabel.value = lbl
                                                            SciFiSfxEngine.play(ctx, SciFiSfx.TOGGLE_CLICK)
                                                        }
                                                        .padding(vertical = 8.dp),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(lbl, color = if (active) Color(0xFFFBCFE8) else Color.White, fontSize = 8.5.sp, fontWeight = FontWeight.Black)
                                                }
                                            }
                                        }
                                    }

                                    Text("BODY POSES & PHYSICS", color = Color(0xFF38BDF8), fontSize = 8.5.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                        listOf(
                                            Mika3DPose.STAND,
                                            Mika3DPose.WAVE,
                                            Mika3DPose.DANCE,
                                            Mika3DPose.CHEER,
                                            Mika3DPose.SLEEPY
                                        ).forEach { pose ->
                                            val sel = state.mika3DPose == pose
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(if (sel) Color(0x4438BDF8) else Color(0xAA060B18))
                                                    .border(1.dp, if (sel) Color(0xFF38BDF8) else Color.White.copy(alpha = 0.16f), RoundedCornerShape(10.dp))
                                                    .clickable {
                                                        SciFiSfxEngine.play(ctx, SciFiSfx.MIKA_CHIME)
                                                        onSelectPose(pose)
                                                    }
                                                    .padding(vertical = 8.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(pose.label.uppercase(), color = Color.White, fontSize = 7.8.sp, fontWeight = FontWeight.Black, maxLines = 1)
                                            }
                                        }
                                    }
                                }

                                2 -> {
                                    // === TAB 2: STUDIO NEURAL HINGLISH VOICE + REDMAGIC CYBER SFX LAB ===
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text("NEURAL ANIME VOICE (LIVE LIP-SYNC)", color = Color(0xFFF472B6), fontSize = 8.5.sp, fontWeight = FontWeight.Black, letterSpacing = 0.8.sp)
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(50))
                                                .background(if (sfxOn) Color(0x334ADE80) else Color(0x33FF3B5C))
                                                .border(1.dp, if (sfxOn) Color(0xFF4ADE80) else Color(0xFFFF3B5C), RoundedCornerShape(50))
                                                .clickable {
                                                    sfxOn = !sfxOn
                                                    SciFiSfxEngine.enabled = sfxOn
                                                    if (sfxOn) SciFiSfxEngine.play(ctx, SciFiSfx.CHARGE_CHIME)
                                                }
                                                .padding(horizontal = 9.dp, vertical = 3.dp)
                                        ) {
                                            Text(if (sfxOn) "UI SFX: ON" else "UI SFX: OFF", color = Color.White, fontSize = 7.8.sp, fontWeight = FontWeight.Black)
                                        }
                                    }

                                    listOf(
                                        Triple("GREET HI", "JOY", "greet"),
                                        Triple("HEAD PAT", "FUN", "headpat"),
                                        Triple("360 DANCE", "SURPRISED", "dance"),
                                        Triple("SHY BLUSH", "SORROW", "shy"),
                                        Triple("COMBAT TURBO", "ANGRY", "combat"),
                                        Triple("AI BRAIN", "NEUTRAL", "brain")
                                    ).chunked(3).forEach { rowItems ->
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            rowItems.forEach { (label, emo, clip) ->
                                                Box(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .background(Color(0x33EC4899))
                                                        .border(1.dp, Color(0xFFF472B6), RoundedCornerShape(10.dp))
                                                        .clickable {
                                                            MikaLiveBridge.emotionId.value = emo
                                                            MikaLiveBridge.moodLabel.value = label
                                                            if (clip == "headpat") MikaLiveBridge.headPatSignal.intValue += 1
                                                            if (clip == "dance") MikaLiveBridge.spinBounceSignal.intValue += 1
                                                            SciFiSfxEngine.play(ctx, SciFiSfx.MIKA_CHIME)
                                                            MikaLiveBridge.voiceTrigger?.invoke("Mika voice $label", clip)
                                                        }
                                                        .padding(vertical = 8.dp),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(label, color = Color.White, fontSize = 8.sp, fontWeight = FontWeight.Black, maxLines = 1)
                                                }
                                            }
                                        }
                                    }

                                    Text("REDMAGIC / MORA CLICK & TAP SFX", color = Color(0xFF00F0FF), fontSize = 8.5.sp, fontWeight = FontWeight.Black, letterSpacing = 0.8.sp)
                                    SciFiSfx.entries.chunked(3).forEach { rowItems ->
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                            rowItems.forEach { sfx ->
                                                Box(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .clip(RoundedCornerShape(9.dp))
                                                        .background(Color(0x330EA5E9))
                                                        .border(1.dp, Color(0xFF38BDF8).copy(alpha = 0.7f), RoundedCornerShape(9.dp))
                                                        .clickable { SciFiSfxEngine.play(ctx, sfx) }
                                                        .padding(vertical = 7.dp, horizontal = 4.dp),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(sfx.name.replace("_", " "), color = Color.White, fontSize = 7.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                                }
                                            }
                                        }
                                    }
                                }

                                else -> {
                                    // === TAB 3: PRO GAMING MODULES ===
                                    Text("PRO GAMING MODULES (TAP FOR CLICK SFX)", color = Color(0xFF00F0FF), fontSize = 8.5.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                                    PcbFeatureRowChip("NET GUARD", if (state.netGuardActive) "ACTIVE" else "SAFE OFF", state.netGuardActive, accent, state.themeStyle, { SciFiSfxEngine.play(ctx, SciFiSfx.TOGGLE_CLICK); onToggleNetGuard() }) { SciFiSfxEngine.play(ctx, SciFiSfx.HOLOGRAM_PING); onPointFeature("LEFT", "net_guard") }
                                    PcbFeatureRowChip("GAMING DND", if (state.dndActive) "SILENT" else "OFF", state.dndActive, accent, state.themeStyle, { SciFiSfxEngine.play(ctx, SciFiSfx.TOGGLE_CLICK); onToggleDnd() }) { SciFiSfxEngine.play(ctx, SciFiSfx.HOLOGRAM_PING); onPointFeature("LEFT", "dnd") }
                                    PcbFeatureRowChip("PRO AIM", state.crosshairStyle.label, state.crosshairStyle != CrosshairStyle.OFF, accent, state.themeStyle, { SciFiSfxEngine.play(ctx, SciFiSfx.TOGGLE_CLICK); onCycleCrosshair() }) { SciFiSfxEngine.play(ctx, SciFiSfx.HOLOGRAM_PING); onPointFeature("LEFT", "pro_aim") }
                                    PcbFeatureRowChip("FOOTSTEP", when (state.footstepBoostLevel) { 1 -> "+6 dB"; 2 -> "+12 dB"; else -> "OFF" }, state.footstepBoostLevel > 0, accent, state.themeStyle, { SciFiSfxEngine.play(ctx, SciFiSfx.FOOTSTEP_SONAR); onCycleFootstep() }) { SciFiSfxEngine.play(ctx, SciFiSfx.HOLOGRAM_PING); onPointFeature("LEFT", "footstep") }
                                    PcbFeatureRowChip("FPS GRAPH", if (state.liveGraphEnabled) "LIVE ON" else "OFF", state.liveGraphEnabled, accent, state.themeStyle, { SciFiSfxEngine.play(ctx, SciFiSfx.TOGGLE_CLICK); onToggleLiveGraph() }) { SciFiSfxEngine.play(ctx, SciFiSfx.HOLOGRAM_PING); onPointFeature("LEFT", "live_graph") }
                                    PcbFeatureRowChip("RGB EDGE", if (state.rgbEdgeGlow) "GLOW ON" else "OFF", state.rgbEdgeGlow, accent, state.themeStyle, { SciFiSfxEngine.play(ctx, SciFiSfx.CHARGE_CHIME); onToggleRgbEdge() }) { SciFiSfxEngine.play(ctx, SciFiSfx.HOLOGRAM_PING); onPointFeature("LEFT", "rgb_edge") }
                                }
                            }
                        }
                    }
                }
            }
        }

        // === INTERACTIVE (?) FEATURE EXPLAINER POP-CARD ===
        state.activeFeatureHelp?.let { info ->
            Box(
                modifier = Modifier.fillMaxSize().background(Color(0xAA02050E)).clickable(onClick = onDismissHelp),
                contentAlignment = Alignment.Center
            ) {
                PcbGlassPanel(
                    modifier = Modifier.fillMaxWidth(0.56f).clickable(enabled = false) {},
                    themeStyle = state.themeStyle,
                    accentColor = accent,
                    glassOpacity = 0.96f,
                    radiusDp = 20.dp
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("❓ ${info.title}", color = accent, fontSize = 13.sp, fontWeight = FontWeight.Black)
                            Text("✕", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Black, modifier = Modifier.clickable(onClick = onDismissHelp))
                        }
                        Text(info.shortDesc, color = Color.White, fontSize = 11.sp, lineHeight = 15.sp)
                        Text("Kab use karein: ${info.whenToUse}", color = Color(0xFFCBD5E1), fontSize = 10.sp, lineHeight = 14.sp)
                        Button(
                            onClick = { onAskLiveFeatureExample(info) },
                            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color(0xFF040712)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("✨ Ask ${state.aiName} Live Examples (AI)", fontSize = 10.sp, fontWeight = FontWeight.Black)
                        }
                    }
                }
            }
        }

        // === CRISP DIM SCRIM BEHIND OPEN DRAWERS ===
        AnimatedVisibility(visible = showChat || showStudio || showAddGame || showSfxLab, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.fillMaxSize().background(Color(0xC802050E)).clickable { showSfxLab = false; onCloseChat(); onCloseStudio(); onCloseAddGame() })
        }

        // === MIKA v3.1 NEURAL VOICE + REDMAGIC SFX LAB DRAWER ===
        AnimatedVisibility(
            visible = showSfxLab,
            enter = slideInHorizontally(initialOffsetX = { it }) + fadeIn(),
            exit = slideOutHorizontally(targetOffsetX = { it }) + fadeOut(),
            modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight().fillMaxWidth(0.56f).statusBarsPadding().navigationBarsPadding().padding(8.dp)
        ) {
            PcbGlassPanel(
                modifier = Modifier.fillMaxSize(),
                themeStyle = state.themeStyle,
                accentColor = Color(0xFF00F0FF),
                glassOpacity = 0.92f,
                radiusDp = 18.dp
            ) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(12.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text("MIKA v3.1 NEURAL VOICE & SFX LAB", color = Color(0xFF00F0FF), fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                            Text("6 Studio Hinglish Clips + RedMagic Cyber SFX", color = Color.White.copy(alpha = 0.72f), fontSize = 8.5.sp)
                        }
                        Box(
                            modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(Color(0x33FF3B5C)).border(1.dp, Color(0xFFFF3B5C), RoundedCornerShape(8.dp)).clickable { showSfxLab = false }.padding(horizontal = 10.dp, vertical = 4.dp)
                        ) { Text("CLOSE", color = Color.White, fontSize = 8.5.sp, fontWeight = FontWeight.Black) }
                    }

                    Text("NEURAL ANIME VOICE CLIPS (LIVE 3D LIP-SYNC)", color = Color(0xFFF472B6), fontSize = 8.5.sp, fontWeight = FontWeight.Black, letterSpacing = 0.8.sp)
                    listOf(
                        Triple("GREET HI", "JOY", "greet"),
                        Triple("HEAD PAT", "FUN", "headpat"),
                        Triple("360 DANCE", "SURPRISED", "dance"),
                        Triple("SHY BLUSH", "SORROW", "shy"),
                        Triple("COMBAT TURBO", "ANGRY", "combat"),
                        Triple("AI BRAIN", "NEUTRAL", "brain")
                    ).chunked(2).forEach { pair ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            pair.forEach { (label, emo, clip) ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(Color(0x33EC4899))
                                        .border(1.dp, Color(0xFFF472B6), RoundedCornerShape(9.dp))
                                        .clickable {
                                            MikaLiveBridge.emotionId.value = emo
                                            MikaLiveBridge.moodLabel.value = label
                                            if (clip == "headpat") MikaLiveBridge.headPatSignal.intValue += 1
                                            if (clip == "dance") MikaLiveBridge.spinBounceSignal.intValue += 1
                                            MikaLiveBridge.voiceTrigger?.invoke("Mika voice $label", clip)
                                        }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(label, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Black)
                                }
                            }
                        }
                    }

                    Text("REDMAGIC / MORA SYNTH SFX", color = Color(0xFF38BDF8), fontSize = 8.5.sp, fontWeight = FontWeight.Black, letterSpacing = 0.8.sp)
                    SciFiSfx.entries.chunked(3).forEach { rowItems ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            rowItems.forEach { sfx ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color(0x330EA5E9))
                                        .border(1.dp, Color(0xFF38BDF8).copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                                        .clickable { SciFiSfxEngine.play(ctx, sfx) }
                                        .padding(vertical = 7.dp, horizontal = 4.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(sfx.name.replace("_", " "), color = Color.White, fontSize = 7.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }

        // === ASK MIKA LIVE CHAT DRAWER ===
        AnimatedVisibility(
            visible = showChat,
            enter = slideInHorizontally(initialOffsetX = { it }) + fadeIn(),
            exit = slideOutHorizontally(targetOffsetX = { it }) + fadeOut(),
            modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight().fillMaxWidth(0.58f).statusBarsPadding().navigationBarsPadding().padding(8.dp)
        ) {
            MikaChatDrawer(state, accent, onSendChat, onStartVoiceInput, onClearChat, onCloseChat)
        }

        // === STUDIO CUSTOMIZER DRAWER (STYLE | 3D | AI | MEM | PRO) ===
        AnimatedVisibility(
            visible = showStudio,
            enter = slideInHorizontally(initialOffsetX = { it }) + fadeIn(),
            exit = slideOutHorizontally(targetOffsetX = { it }) + fadeOut(),
            modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight().fillMaxWidth(0.64f).statusBarsPadding().navigationBarsPadding().padding(8.dp)
        ) {
            MikaStudioDrawer(
                state = state,
                activeTab = studioTab,
                accent = accent,
                selectedGameName = selectedGame?.name ?: "No Game",
                onSelectTab = onChangeStudioTab,
                onUpdateTheme = onUpdateTheme,
                onUpdateAccent = onUpdateAccent,
                onUpdateGlassOpacity = onUpdateGlassOpacity,
                onToggleParticles = onToggleParticles,
                onSelectPose = onSelectPose,
                onUpdate3DAppearance = onUpdate3DAppearance,
                onToggleAutonomousTalk = onToggleAutonomousTalk,
                onSaveIdentityAndAi = onSaveIdentityAndAi,
                onTestAi = onTestAi,
                onAddMemory = onAddMemory,
                onDeleteMemory = onDeleteMemory,
                onClearMemories = onClearMemories,
                onSaveGameProfile = onSaveGameProfile,
                onPickCover = onPickCover,
                onClearCover = onClearCover,
                onClose = onCloseStudio
            )
        }

        // === ADD GAME DRAWER ===
        AnimatedVisibility(
            visible = showAddGame,
            enter = slideInHorizontally(initialOffsetX = { it }) + fadeIn(),
            exit = slideOutHorizontally(targetOffsetX = { it }) + fadeOut(),
            modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight().fillMaxWidth(0.52f).statusBarsPadding().navigationBarsPadding().padding(8.dp)
        ) {
            AddGameDrawer(state, accent, allApps, onAddGamePkg, onCloseAddGame)
        }
    }
}

@Composable
private fun DockActionPill(
    title: String,
    sub: String,
    active: Boolean,
    accent: Color,
    modifier: Modifier,
    onClick: () -> Unit,
    onHelp: () -> Unit
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (active) accent.copy(alpha = 0.28f) else Color(0xCC060C18))
            .border(1.dp, if (active) accent else Color.White.copy(alpha = 0.16f), RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 7.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Text(title, color = Color.White, fontSize = 8.8.sp, fontWeight = FontWeight.Black, maxLines = 1)
            Text(sub, color = if (active) accent else Color(0xFF94A3B8), fontSize = 7.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
        Text("?", color = accent, fontSize = 9.sp, fontWeight = FontWeight.Black, modifier = Modifier.clickable(onClick = onHelp).padding(horizontal = 3.dp))
    }
}

@Composable
private fun MikaChatDrawer(
    state: TurboUiState,
    accent: Color,
    onSend: (String) -> Unit,
    onVoice: () -> Unit,
    onClear: () -> Unit,
    onClose: () -> Unit
) {
    var input by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    LaunchedEffect(state.chatMessages.size) { if (state.chatMessages.isNotEmpty()) listState.animateScrollToItem(state.chatMessages.lastIndex) }

    PcbGlassPanel(Modifier.fillMaxSize(), state.themeStyle, accent, 0.96f, 22.dp) {
        Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("${state.aiName} AI • ${state.mikaPersonality.label}", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Black)
                    Text("${state.aiProvider.label} • ${state.mikaModelLabel}", color = accent, fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("CLEAR", color = Color(0xFF94A3B8), fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable(onClick = onClear).padding(4.dp))
                    Text("✕", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Black, modifier = Modifier.clickable(onClick = onClose).padding(4.dp))
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                listOf("Baith Jao" to "baith jao", "Peeche Mudo" to "peeche mudo", "Joke Sunao" to "ek mast hinglish chutkula sunao", "Sad Song" to "sad song sunao", "BGMI Sensi" to "best bgmi sensitivity batao").forEach { (lbl, p) ->
                    Box(modifier = Modifier.clip(RoundedCornerShape(50)).background(accent.copy(alpha = 0.16f)).border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(50)).clickable { onSend(p) }.padding(horizontal = 9.dp, vertical = 4.dp)) {
                        Text(lbl, color = Color.White, fontSize = 8.8.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            LazyColumn(state = listState, modifier = Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(state.chatMessages, key = { it.id }) { msg ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = if (msg.isMika) Arrangement.Start else Arrangement.End) {
                        Box(
                            modifier = Modifier.fillMaxWidth(0.86f).clip(RoundedCornerShape(14.dp))
                                .background(if (msg.isMika) Color(0xDD0F1D38) else accent.copy(alpha = 0.30f))
                                .border(1.dp, if (msg.isMika) Color.White.copy(alpha = 0.18f) else accent, RoundedCornerShape(14.dp))
                                .padding(horizontal = 10.dp, vertical = 7.dp)
                        ) { Text(msg.text, color = Color.White, fontSize = 10.5.sp, lineHeight = 14.sp) }
                    }
                }
                if (state.isMikaThinking) item { Text("${state.aiName} soch rahi hai...", color = accent, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
            }
            Spacer(Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(modifier = Modifier.size(40.dp).clip(CircleShape).background(accent.copy(alpha = 0.28f)).border(1.dp, accent, CircleShape).clickable(onClick = onVoice), contentAlignment = Alignment.Center) { Text("🎤", fontSize = 16.sp) }
                OutlinedTextField(
                    value = input, onValueChange = { input = it },
                    placeholder = { Text("Baith jao, song sunao, ya kuch bhi...", color = Color(0xFF94A3B8), fontSize = 10.5.sp) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = accent, unfocusedBorderColor = Color.White.copy(alpha = 0.25f), focusedTextColor = Color.White, unfocusedTextColor = Color.White),
                    modifier = Modifier.weight(1f)
                )
                Button(onClick = { if (input.isNotBlank()) { onSend(input); input = "" } }, colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color(0xFF040712))) {
                    Text("SEND", fontSize = 10.sp, fontWeight = FontWeight.Black)
                }
            }
        }
    }
}

@Composable
private fun MikaStudioDrawer(
    state: TurboUiState,
    activeTab: Int,
    accent: Color,
    selectedGameName: String,
    onSelectTab: (Int) -> Unit,
    onUpdateTheme: (UiThemeStyle) -> Unit,
    onUpdateAccent: (AccentPalette) -> Unit,
    onUpdateGlassOpacity: (Float) -> Unit,
    onToggleParticles: (Boolean) -> Unit,
    onSelectPose: (Mika3DPose) -> Unit,
    onUpdate3DAppearance: (Mika3DAppearance) -> Unit,
    onToggleAutonomousTalk: (Boolean) -> Unit,
    onSaveIdentityAndAi: (String, String, AiProvider, String, String, String, MikaPersonality, Float, Float, Boolean) -> Unit,
    onTestAi: () -> Unit,
    onAddMemory: (String) -> Unit,
    onDeleteMemory: (Long) -> Unit,
    onClearMemories: () -> Unit,
    onSaveGameProfile: (GameProfileConfig) -> Unit,
    onPickCover: () -> Unit,
    onClearCover: () -> Unit,
    onClose: () -> Unit
) {
    val ctx = LocalContext.current
    var aiName by remember { mutableStateOf(state.aiName) }
    var userName by remember { mutableStateOf(state.userName) }
    var provider by remember { mutableStateOf(state.aiProvider) }
    var apiKey by remember { mutableStateOf(PrefsStore.getGeminiApiKey(ctx)) }
    var customUrl by remember { mutableStateOf(state.customBaseUrl) }
    var customModel by remember { mutableStateOf(state.customModelName) }
    var personality by remember { mutableStateOf(state.mikaPersonality) }
    var pitch by remember { mutableStateOf(state.voicePitch) }
    var speed by remember { mutableStateOf(state.voiceSpeed) }
    var voiceOn by remember { mutableStateOf(state.mikaVoiceEnabled) }

    var gpMode by remember(state.selectedGamePkg, state.selectedGameProfile) { mutableStateOf(state.selectedGameProfile.mode) }
    var gpCrosshair by remember(state.selectedGamePkg, state.selectedGameProfile) { mutableStateOf(state.selectedGameProfile.crosshair) }
    var gpFoot by remember(state.selectedGamePkg, state.selectedGameProfile) { mutableIntStateOf(state.selectedGameProfile.footstepLevel) }
    var gpBright by remember(state.selectedGamePkg, state.selectedGameProfile) { mutableStateOf(if (state.selectedGameProfile.autoBrightnessPct in 20..100) state.selectedGameProfile.autoBrightnessPct.toFloat() else 0f) }
    var gpDnd by remember(state.selectedGamePkg, state.selectedGameProfile) { mutableStateOf(state.selectedGameProfile.autoDnd) }
    var gpNet by remember(state.selectedGamePkg, state.selectedGameProfile) { mutableStateOf(state.selectedGameProfile.autoNetGuard) }
    var gpRgb by remember(state.selectedGamePkg, state.selectedGameProfile) { mutableStateOf(state.selectedGameProfile.autoRgbEdge) }
    var gpGraph by remember(state.selectedGamePkg, state.selectedGameProfile) { mutableStateOf(state.selectedGameProfile.autoLiveGraph) }
    var gp3D by remember(state.selectedGamePkg, state.selectedGameProfile) { mutableStateOf(state.selectedGameProfile.auto3DMika) }
    var gpBrief by remember(state.selectedGamePkg, state.selectedGameProfile) { mutableStateOf(state.selectedGameProfile.voiceBriefing) }
    var gpNote by remember(state.selectedGamePkg, state.selectedGameProfile) { mutableStateOf(state.selectedGameProfile.customNote) }

    PcbGlassPanel(Modifier.fillMaxSize(), state.themeStyle, accent, 0.96f, 22.dp) {
        Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    listOf("🎨 STYLE", "🧊 3D", "✨ AI", "🧠 MEM", "🎮 PRO").forEachIndexed { idx, lbl ->
                        val sel = activeTab == idx
                        Box(modifier = Modifier.clip(RoundedCornerShape(50)).background(if (sel) accent else Color.White.copy(alpha = 0.08f)).clickable { onSelectTab(idx) }.padding(horizontal = 9.dp, vertical = 4.dp)) {
                            Text(lbl, color = if (sel) Color(0xFF040712) else Color.White, fontSize = 9.sp, fontWeight = FontWeight.Black)
                        }
                    }
                }
                Text("✕", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Black, modifier = Modifier.clickable(onClick = onClose).padding(4.dp))
            }
            Spacer(Modifier.height(8.dp))

            Column(modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                when (activeTab) {
                    0 -> {
                        Text("HARDWARE AUTO-OPTIMIZER", color = accent, fontSize = 9.sp, fontWeight = FontWeight.Black)
                        Text(state.hardwareProfile.recommendation, color = Color(0xFFCBD5E1), fontSize = 9.5.sp)
                        Text("FUTURISTIC THEME", color = accent, fontSize = 9.sp, fontWeight = FontWeight.Black)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            UiThemeStyle.entries.forEach { st ->
                                val sel = state.themeStyle == st
                                Column(modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(if (sel) accent.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.06f)).border(1.dp, if (sel) accent else Color.White.copy(alpha = 0.16f), RoundedCornerShape(12.dp)).clickable { onUpdateTheme(st) }.padding(8.dp)) {
                                    Text(st.title, color = Color.White, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                                    Text(st.subtitle, color = Color(0xFF94A3B8), fontSize = 7.5.sp)
                                }
                            }
                        }
                        Text("ACCENT PALETTE", color = accent, fontSize = 9.sp, fontWeight = FontWeight.Black)
                        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AccentPalette.entries.forEach { pal ->
                                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { onUpdateAccent(pal) }) {
                                    Box(modifier = Modifier.size(26.dp).clip(CircleShape).background(Color(pal.primaryHex)).border(if (state.accentPalette == pal) 2.5.dp else 1.dp, Color.White, CircleShape))
                                    Text(pal.label, color = Color(0xFFCBD5E1), fontSize = 8.sp)
                                }
                            }
                        }
                        Text("GLASS OPACITY (${(state.glassOpacity * 100).toInt()}%)", color = accent, fontSize = 9.sp, fontWeight = FontWeight.Black)
                        Slider(value = state.glassOpacity, onValueChange = onUpdateGlassOpacity, valueRange = 0.45f..0.92f, colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent))
                        StudioSwitch("PCB Signal & Particle Animation", state.ambientParticles, accent, onToggleParticles)
                    }

                    1 -> {
                        val curApp = state.mika3DAppearance
                        Text("3D POSES", color = accent, fontSize = 9.sp, fontWeight = FontWeight.Black)
                        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Mika3DPose.entries.forEach { p ->
                                Box(modifier = Modifier.clip(RoundedCornerShape(9.dp)).background(if (state.mika3DPose == p) accent.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.08f)).clickable { onSelectPose(p) }.padding(horizontal = 9.dp, vertical = 5.dp)) {
                                    Text(p.label, color = Color.White, fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        Text("HAIR COLOR", color = accent, fontSize = 9.sp, fontWeight = FontWeight.Black)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(0xFFE2E8F0L, 0xFFF472B6L, 0xFF38BDF8L, 0xFFFF3B5CL, 0xFFA78BFAL, 0xFFFBBF24L).forEach { hex ->
                                Box(modifier = Modifier.size(26.dp).clip(CircleShape).background(Color(hex)).border(if (curApp.hairColorHex == hex) 2.5.dp else 1.dp, Color.White, CircleShape).clickable { onUpdate3DAppearance(curApp.copy(hairColorHex = hex)) })
                            }
                        }
                        Text("OUTFIT COLOR", color = accent, fontSize = 9.sp, fontWeight = FontWeight.Black)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(0xFF0F172AL, 0xFF450A0AL, 0xFFF1F5F9L, 0xFF831843L, 0xFF1E3A8AL).forEach { hex ->
                                Box(modifier = Modifier.size(26.dp).clip(CircleShape).background(Color(hex)).border(if (curApp.outfitColorHex == hex) 2.5.dp else 1.dp, Color.White, CircleShape).clickable { onUpdate3DAppearance(curApp.copy(outfitColorHex = hex)) })
                            }
                        }
                        Text("EYE & NEON TRIM", color = accent, fontSize = 9.sp, fontWeight = FontWeight.Black)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(0xFF00F0FFL, 0xFFFF3B5CL, 0xFF4ADE80L, 0xFFC084FCL, 0xFFFBBF24L).forEach { hex ->
                                Box(modifier = Modifier.size(26.dp).clip(CircleShape).background(Color(hex)).border(if (curApp.eyeColorHex == hex) 2.5.dp else 1.dp, Color.White, CircleShape).clickable { onUpdate3DAppearance(curApp.copy(eyeColorHex = hex, trimColorHex = hex)) })
                            }
                        }
                        Text("ACCESSORY", color = accent, fontSize = 9.sp, fontWeight = FontWeight.Black)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Mika3DAccessory.entries.forEach { acc ->
                                Box(modifier = Modifier.weight(1f).clip(RoundedCornerShape(9.dp)).background(if (curApp.accessory == acc) accent.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.06f)).clickable { onUpdate3DAppearance(curApp.copy(accessory = acc)) }.padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
                                    Text(acc.label, color = Color.White, fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        StudioSwitch("Autonomous Talk & Sleepy Idle Reactions", state.autonomousTalkEnabled, accent, onToggleAutonomousTalk)
                    }

                    2 -> {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(value = aiName, onValueChange = { aiName = it }, label = { Text("AI Name", fontSize = 9.sp) }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = userName, onValueChange = { userName = it }, label = { Text("Your Name", fontSize = 9.sp) }, singleLine = true, modifier = Modifier.weight(1f))
                        }
                        Text("UNIVERSAL AI PROVIDER (ANY API KEY!)", color = accent, fontSize = 9.sp, fontWeight = FontWeight.Black)
                        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            AiProvider.entries.forEach { p ->
                                Box(modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(if (provider == p) accent.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.06f)).border(1.dp, if (provider == p) accent else Color.White.copy(alpha = 0.16f), RoundedCornerShape(10.dp)).clickable { provider = p }.padding(horizontal = 9.dp, vertical = 5.dp)) {
                                    Text(p.label, color = Color.White, fontSize = 8.8.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        OutlinedTextField(value = apiKey, onValueChange = { apiKey = it }, label = { Text("API Key (${provider.keyHint})", fontSize = 9.sp) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        if (provider != AiProvider.GEMINI) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedTextField(value = customModel, onValueChange = { customModel = it }, label = { Text("Model (${provider.defaultModel})", fontSize = 8.5.sp) }, singleLine = true, modifier = Modifier.weight(1f))
                                if (provider == AiProvider.CUSTOM) {
                                    OutlinedTextField(value = customUrl, onValueChange = { customUrl = it }, label = { Text("Base URL", fontSize = 8.5.sp) }, singleLine = true, modifier = Modifier.weight(1f))
                                }
                            }
                        }
                        Text("PERSONALITY", color = accent, fontSize = 9.sp, fontWeight = FontWeight.Black)
                        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            MikaPersonality.entries.forEach { p ->
                                Box(modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(if (personality == p) accent.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.06f)).clickable { personality = p }.padding(horizontal = 9.dp, vertical = 5.dp)) {
                                    Text(p.label, color = Color.White, fontSize = 8.8.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        StudioSwitch("Voice TTS Callouts", voiceOn, accent) { voiceOn = it }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Button(onClick = { onSaveIdentityAndAi(aiName, userName, provider, apiKey, customUrl, customModel, personality, pitch, speed, voiceOn) }, colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color(0xFF040712)), modifier = Modifier.weight(1f)) {
                                Text("SAVE AI", fontSize = 9.5.sp, fontWeight = FontWeight.Black)
                            }
                            Button(onClick = { onSaveIdentityAndAi(aiName, userName, provider, apiKey, customUrl, customModel, personality, pitch, speed, voiceOn); onTestAi() }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981), contentColor = Color(0xFF040712)), modifier = Modifier.weight(1f)) {
                                Text("TEST LIVE", fontSize = 9.5.sp, fontWeight = FontWeight.Black)
                            }
                        }
                    }

                    3 -> {
                        var memInput by remember { mutableStateOf("") }
                        Text("${state.aiName.uppercase()} MEMORY (${state.memories.size})", color = accent, fontSize = 9.5.sp, fontWeight = FontWeight.Black)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(value = memInput, onValueChange = { memInput = it }, placeholder = { Text("Add memory fact...", fontSize = 9.5.sp) }, singleLine = true, modifier = Modifier.weight(1f))
                            Button(onClick = { if (memInput.isNotBlank()) { onAddMemory(memInput); memInput = "" } }, colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color(0xFF040712))) { Text("+ ADD", fontSize = 9.sp, fontWeight = FontWeight.Black) }
                        }
                        state.memories.forEach { m ->
                            Row(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(9.dp)).background(Color.White.copy(alpha = 0.07f)).padding(8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("🧠 ${m.text}", color = Color.White, fontSize = 9.5.sp, modifier = Modifier.weight(1f))
                                Text("🗑", modifier = Modifier.clickable { onDeleteMemory(m.id) })
                            }
                        }
                        if (state.memories.isNotEmpty()) {
                            Button(onClick = onClearMemories, colors = ButtonDefaults.buttonColors(containerColor = Color(0x55FF3B5C), contentColor = Color.White), modifier = Modifier.fillMaxWidth()) { Text("CLEAR ALL", fontSize = 9.sp) }
                        }
                    }

                    else -> {
                        Text("PRO PROFILE: $selectedGameName", color = accent, fontSize = 9.5.sp, fontWeight = FontWeight.Black)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            PerformanceMode.entries.forEach { m ->
                                Box(modifier = Modifier.weight(1f).clip(RoundedCornerShape(9.dp)).background(if (gpMode == m) Color(m.accentHex).copy(alpha = 0.30f) else Color.White.copy(alpha = 0.06f)).clickable { gpMode = m }.padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
                                    Text(m.title, color = Color.White, fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        Text(if (gpBright < 20f) "AUTO BRIGHTNESS: OFF" else "AUTO BRIGHTNESS: ${gpBright.toInt()}%", color = Color(0xFFCBD5E1), fontSize = 8.5.sp)
                        Slider(value = gpBright, onValueChange = { gpBright = it }, valueRange = 0f..100f, colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent))
                        StudioSwitch("Auto 3D ${state.aiName} Avatar", gp3D, accent) { gp3D = it }
                        StudioSwitch("Auto Live FPS/Ping Graph", gpGraph, accent) { gpGraph = it }
                        StudioSwitch("Auto RGB Edge Glow", gpRgb, accent) { gpRgb = it }
                        StudioSwitch("Auto Gaming DND", gpDnd, accent) { gpDnd = it }
                        StudioSwitch("Auto Net Guard", gpNet, accent) { gpNet = it }
                        StudioSwitch("Game Entry Voice Hype", gpBrief, accent) { gpBrief = it }
                        OutlinedTextField(value = gpNote, onValueChange = { gpNote = it }, label = { Text("Sensitivity / Strategy Note", fontSize = 9.sp) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Button(onClick = onPickCover, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF334155), contentColor = Color.White), modifier = Modifier.weight(1f)) { Text("🖼 COVER", fontSize = 9.sp) }
                            if (state.selectedGameProfile.coverImagePath.isNotBlank()) {
                                Button(onClick = onClearCover, colors = ButtonDefaults.buttonColors(containerColor = Color(0x55FF3B5C), contentColor = Color.White)) { Text("CLEAR", fontSize = 9.sp) }
                            }
                        }
                        Button(
                            onClick = {
                                onSaveGameProfile(GameProfileConfig(state.selectedGamePkg, gpMode, gpCrosshair, gpFoot, if (gpBright < 20f) -1 else gpBright.toInt(), gpDnd, gpNet, gpRgb, gpGraph, gp3D, gpBrief, gpNote, state.selectedGameProfile.coverImagePath))
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color(0xFF040712)),
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("SAVE PRO PROFILE", fontSize = 9.5.sp, fontWeight = FontWeight.Black) }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioSwitch(label: String, checked: Boolean, accent: Color, onChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color.White.copy(alpha = 0.05f)).padding(horizontal = 9.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = Color.White, fontSize = 9.8.sp, fontWeight = FontWeight.SemiBold)
        Switch(checked = checked, onCheckedChange = onChange, colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF040712), checkedTrackColor = accent))
    }
}

@Composable
private fun AddGameDrawer(state: TurboUiState, accent: Color, apps: List<Pair<String, String>>, onPick: (String) -> Unit, onClose: () -> Unit) {
    var q by remember { mutableStateOf("") }
    val filtered = remember(apps, q) { if (q.isBlank()) apps else apps.filter { it.second.contains(q, true) } }
    PcbGlassPanel(Modifier.fillMaxSize(), state.themeStyle, accent, 0.96f, 22.dp) {
        Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("ADD GAME", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Black)
                Text("✕", color = Color.White, fontSize = 12.sp, modifier = Modifier.clickable(onClick = onClose))
            }
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(value = q, onValueChange = { q = it }, placeholder = { Text("Search app...", fontSize = 10.sp) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(6.dp))
            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                items(filtered, key = { it.first }) { (pkg, lbl) ->
                    Row(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(9.dp)).background(Color.White.copy(alpha = 0.07f)).clickable { onPick(pkg) }.padding(9.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(lbl, color = Color.White, fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("+ ADD", color = accent, fontSize = 9.sp, fontWeight = FontWeight.Black)
                    }
                }
            }
        }
    }
}
