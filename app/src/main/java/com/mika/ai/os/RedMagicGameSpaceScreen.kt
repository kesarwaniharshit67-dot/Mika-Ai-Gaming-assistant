package com.mika.ai.os

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.mika.ai.core.character.FilamentMika3DView
import com.mika.ai.core.character.FilamentModelStore
import com.mika.ai.core.uipcb.HapticPattern
import com.mika.ai.core.uipcb.SciFiSfx
import com.mika.ai.core.uipcb.SciFiSfxEngine
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

private val RmBgDark = Color(0xFF0B0D14)
private val RmBgMid = Color(0xFF141824)
private val RmSurface = Color(0xE6151926)
private val RmSurfaceSoft = Color(0xCC1B2030)
private val RmBorderMuted = Color(0x33FFFFFF)
private val RmTextMuted = Color(0xFF9CA3AF)

private fun chamfer(topStart: Dp = 12.dp, bottomEnd: Dp = 12.dp, small: Dp = 4.dp) =
    CutCornerShape(topStart = topStart, topEnd = small, bottomEnd = bottomEnd, bottomStart = small)

@Composable
fun RedMagicGameSpaceRoot(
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
    onToggleAuxLine: () -> Unit,
    onToggleCounter: () -> Unit,
    onToggleCrosshairHide: () -> Unit,
    onRequestVision: () -> Unit,
    onPlayQuickSong: () -> Unit,
    onTapMika: () -> Unit,
    onToggleDashboard3D: () -> Unit,
    onStartVoiceInput: () -> Unit,
    onOpenUniverse: () -> Unit,
    onOpenFeatureInventory: () -> Unit,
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
    onClearCover: () -> Unit,
    onUpdateEnergyCube: (EnergyCubeConfig) -> Unit,
    onApplyTriggerProfile: (TriggerProfile) -> Unit,
    onSaveFiberNote: (String) -> Unit,
    onPasteFiberClipboard: () -> Unit
) {
    val ctx = LocalContext.current
    val modeAccent = Color(state.resolvedAccentHex())
    val modeGlow = Color(state.resolvedGlowHex())
    val selectedGame = state.games.firstOrNull { it.packageName == state.selectedGamePkg } ?: state.games.firstOrNull()
    val selectedIconDrawable = remember(selectedGame?.packageName) {
        selectedGame?.let { runCatching { ctx.packageManager.getApplicationIcon(it.packageName) }.getOrNull() }
    }
    val readiness = remember(
        state.telemetry,
        state.mode,
        state.netGuardActive,
        state.dndActive,
        state.footstepBoostLevel,
        selectedGame?.genreTag
    ) {
        WinRatePredictor.estimate(
            telemetry = state.telemetry,
            mode = state.mode,
            netGuardActive = state.netGuardActive,
            dndActive = state.dndActive,
            footstepBoostLevel = state.footstepBoostLevel,
            gameGenre = selectedGame?.genreTag.orEmpty()
        )
    }

    var activeBottomTab by remember { mutableStateOf(GameSpaceTab.LOBBY) }
    var showEnergyCube by remember { mutableStateOf(false) }
    var showPlugins by remember { mutableStateOf(false) }
    var showCenterSfx by remember { mutableStateOf(false) }
    var clockText by remember { mutableStateOf(currentClock()) }
    var sfxOn by remember { mutableStateOf(SciFiSfxEngine.enabled) }

    LaunchedEffect(Unit) {
        while (true) {
            clockText = currentClock()
            delay(15_000L)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    colors = listOf(RmBgDark, RmBgMid, Color(0xFF0A0C12))
                )
            )
    ) {
        // Subtle RedMagic carbon / angular light grid backdrop
        RedMagicGridBackdrop(
            accent = modeAccent,
            glow = modeGlow,
            animate = state.ambientParticles && state.telemetry.thermalSeverity < 2
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            // === TOP REDMAGIC STATUS BAR ===
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Geometric Wordmark
                    Box(
                        modifier = Modifier
                            .clip(chamfer(8.dp, 8.dp, 2.dp))
                            .background(Brush.horizontalGradient(listOf(modeAccent.copy(alpha = 0.25f), Color.Transparent)))
                            .border(1.dp, modeAccent.copy(alpha = 0.85f), chamfer(8.dp, 8.dp, 2.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CutCornerShape(2.dp))
                                    .background(modeAccent)
                            )
                            Text(
                                "${state.aiName.uppercase()} SPACE",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 1.6.sp
                            )
                        }
                    }

                    // Live Clock
                    Text(
                        clockText,
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )

                    // Battery Pill (green like RedMagic OS!)
                    val batColor = when {
                        state.telemetry.batteryPct <= 20 -> Color(0xFFFF3B5C)
                        state.telemetry.batteryTempC >= 41.5f -> Color(0xFFF59E0B)
                        else -> Color(0xFF22C55E)
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(batColor.copy(alpha = 0.16f))
                            .border(1.dp, batColor.copy(alpha = 0.8f), RoundedCornerShape(50))
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("${state.telemetry.batteryPct}%", color = batColor, fontSize = 9.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace)
                        Text("${"%.1f".format(state.telemetry.batteryTempC)}°C", color = Color.White, fontSize = 8.5.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                    }

                    // Circular Mora/Mika Avatar Pill
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color(0xBB111624))
                            .border(1.dp, modeAccent.copy(alpha = 0.7f), RoundedCornerShape(50))
                            .clickable {
                                SciFiSfxEngine.play(ctx, SciFiSfx.MIKA_CHIME)
                                onTapMika()
                            }
                            .padding(start = 2.dp, end = 8.dp, top = 2.dp, bottom = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.mika_badge),
                            contentDescription = state.aiName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(22.dp).clip(CircleShape)
                        )
                        Text(
                            if (MikaLiveBridge.speakingLive.value) "SPEAKING" else "LV.${MikaLiveBridge.bondLevel.intValue}",
                            color = Color.White,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                }

                // Right Navigation Pills
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    TopActionChip("ENERGY CUBE", modeAccent, true) {
                        SciFiSfxEngine.play(ctx, SciFiSfx.SIDEBAR_SLIDE)
                        showEnergyCube = true
                    }
                    TopActionChip("PLUGINS", Color(0xFF38BDF8), false) {
                        SciFiSfxEngine.play(ctx, SciFiSfx.TOGGLE_CLICK)
                        showPlugins = true
                    }
                    TopActionChip("210+ ?", Color(0xFF22C55E), false) {
                        SciFiSfxEngine.play(ctx, SciFiSfx.HOLOGRAM_PING)
                        onOpenFeatureInventory()
                    }
                    TopActionChip("SFX & 3D", Color(0xFFF472B6), false) {
                        SciFiSfxEngine.play(ctx, SciFiSfx.HOLOGRAM_PING)
                        showCenterSfx = true
                    }
                    TopActionChip("CENTER", Color.White, false) {
                        SciFiSfxEngine.play(ctx, SciFiSfx.SIDEBAR_SLIDE)
                        onOpenStudio(0)
                    }
                    TopActionChip("+ GAME", modeGlow, false) {
                        SciFiSfxEngine.play(ctx, SciFiSfx.TOGGLE_CLICK)
                        onOpenAddGame()
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            // === MAIN STAGE: LEFT FEATURES | CENTER 3D MIKA | RIGHT CONTROLS ===
            if (activeBottomTab == GameSpaceTab.LOBBY) {
                Row(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // LEFT FLANKING COLUMN: Games Rail + Left Tactical Boosts (each with ? + POINT_LEFT!)
                    Column(
                        modifier = Modifier.weight(0.28f).fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        GameListRail(
                            games = state.games,
                            selectedPkg = selectedGame?.packageName.orEmpty(),
                            accent = modeAccent,
                            onSelect = { pkg ->
                                SciFiSfxEngine.play(ctx, SciFiSfx.TOGGLE_CLICK)
                                onSelectGame(pkg)
                            },
                            onAddGame = {
                                SciFiSfxEngine.play(ctx, SciFiSfx.TOGGLE_CLICK)
                                onOpenAddGame()
                            },
                            modifier = Modifier.fillMaxWidth().weight(0.56f)
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(0.44f)
                                .clip(chamfer(12.dp, 12.dp, 4.dp))
                                .background(RmSurface)
                                .border(1.dp, RmBorderMuted, chamfer(12.dp, 12.dp, 4.dp))
                                .padding(7.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text("LEFT BOOSTS", color = modeAccent, fontSize = 7.2.sp, fontWeight = FontWeight.Black, letterSpacing = 0.9.sp)
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                ToggleTile("NET GUARD", if (state.netGuardActive) "ON" else "OFF", state.netGuardActive, modeAccent, Modifier.weight(1f), onHelp = { onPointFeature("LEFT", "net_guard") }) {
                                    SciFiSfxEngine.play(ctx, SciFiSfx.TOGGLE_CLICK); onPointFeature("LEFT", null); onToggleNetGuard()
                                }
                                ToggleTile("DND", if (state.dndActive) "ON" else "OFF", state.dndActive, modeAccent, Modifier.weight(1f), onHelp = { onPointFeature("LEFT", "dnd") }) {
                                    SciFiSfxEngine.play(ctx, SciFiSfx.TOGGLE_CLICK); onPointFeature("LEFT", null); onToggleDnd()
                                }
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                ToggleTile("PRO AIM", if (state.crosshairQuickHide) "HIDE" else state.crosshairStyle.label, state.crosshairStyle != CrosshairStyle.OFF && !state.crosshairQuickHide, modeAccent, Modifier.weight(1f), onHelp = { onPointFeature("LEFT", "pro_aim") }) {
                                    SciFiSfxEngine.play(ctx, SciFiSfx.TOGGLE_CLICK); onPointFeature("LEFT", null); onCycleCrosshair()
                                }
                                ToggleTile("EQ", when (state.footstepBoostLevel) { 1 -> "+6dB"; 2 -> "+12dB"; else -> "OFF" }, state.footstepBoostLevel > 0, modeAccent, Modifier.weight(1f), onHelp = { onPointFeature("LEFT", "footstep") }) {
                                    SciFiSfxEngine.play(ctx, SciFiSfx.FOOTSTEP_SONAR); onPointFeature("LEFT", null); onCycleFootstep()
                                }
                            }
                        }
                    }

                    // CENTERPIECE: FULL-HEIGHT 3D FILAMENT MIKA (or optional Turbine View!)
                    CenterTurbineStage(
                        state = state,
                        accent = modeAccent,
                        glow = modeGlow,
                        readiness = readiness,
                        activeOutfitId = activeOutfitId,
                        filamentModelVersion = filamentModelVersion,
                        onToggleDashboard3D = {
                            SciFiSfxEngine.play(ctx, SciFiSfx.TOGGLE_CLICK)
                            onToggleDashboard3D()
                        },
                        onTapMika = onTapMika,
                        onSelectPose = onSelectPose,
                        onOpenChat = {
                            SciFiSfxEngine.play(ctx, SciFiSfx.HOLOGRAM_PING)
                            onOpenChat()
                        },
                        onStartVoiceInput = {
                            SciFiSfxEngine.play(ctx, SciFiSfx.HOLOGRAM_PING)
                            onStartVoiceInput()
                        },
                        modifier = Modifier.weight(0.44f).fillMaxHeight()
                    )

                    // RIGHT FLANKING COLUMN: 4 Modes + Right Controls (each with ? + POINT_RIGHT!) + START GAME
                    RightLaunchDeck(
                        state = state,
                        selectedGame = selectedGame,
                        selectedIcon = selectedIconDrawable,
                        accent = modeAccent,
                        glow = modeGlow,
                        readiness = readiness,
                        onSelectMode = { m ->
                            SciFiSfxEngine.play(ctx, SciFiSfx.MODE_SHIFT)
                            onPointFeature("RIGHT", null)
                            onSelectMode(m)
                        },
                        onLaunchGame = { g ->
                            SciFiSfxEngine.play(ctx, SciFiSfx.IGNITION, HapticPattern.IGNITION)
                            onLaunchGame(g)
                        },
                        onOpenAddGame = onOpenAddGame,
                        onOpenEnergyCube = {
                            SciFiSfxEngine.play(ctx, SciFiSfx.SIDEBAR_SLIDE)
                            onPointFeature("RIGHT", null)
                            showEnergyCube = true
                        },
                        onToggleHud = { SciFiSfxEngine.play(ctx, SciFiSfx.SIDEBAR_SLIDE); onPointFeature("RIGHT", null); onToggleHud() },
                        onToggleRgbEdge = { SciFiSfxEngine.play(ctx, SciFiSfx.CHARGE_CHIME); onPointFeature("RIGHT", null); onToggleRgbEdge() },
                        onToggleLiveGraph = { SciFiSfxEngine.play(ctx, SciFiSfx.TOGGLE_CLICK); onPointFeature("RIGHT", null); onToggleLiveGraph() },
                        onToggleAuxLine = { SciFiSfxEngine.play(ctx, SciFiSfx.TOGGLE_CLICK); onPointFeature("RIGHT", null); onToggleAuxLine() },
                        onToggleCounter = { SciFiSfxEngine.play(ctx, SciFiSfx.TOGGLE_CLICK); onPointFeature("RIGHT", null); onToggleCounter() },
                        onToggle3DMika = { SciFiSfxEngine.play(ctx, SciFiSfx.TOGGLE_CLICK); onPointFeature("RIGHT", null); onToggle3DMika() },
                        onRequestVision = { SciFiSfxEngine.play(ctx, SciFiSfx.HOLOGRAM_PING); onPointFeature("RIGHT", null); onRequestVision() },
                        onOpenChat = { SciFiSfxEngine.play(ctx, SciFiSfx.HOLOGRAM_PING); onPointFeature("RIGHT", null); onOpenChat() },
                        onHelpFeature = { id -> onPointFeature("RIGHT", id) },
                        modifier = Modifier.weight(0.28f).fillMaxHeight()
                    )
                }
            } else {
                // SUPER BASE TAB: Trigger Profiles | Fiber Catcher Notes | Playtime & Universe
                SuperBaseDashboard(
                    state = state,
                    selectedGame = selectedGame,
                    accent = modeAccent,
                    onApplyTriggerProfile = { tp ->
                        SciFiSfxEngine.play(ctx, SciFiSfx.MODE_SHIFT)
                        onApplyTriggerProfile(tp)
                    },
                    onSaveFiberNote = onSaveFiberNote,
                    onPasteFiberClipboard = onPasteFiberClipboard,
                    onToggleWellbeing = { en ->
                        onUpdateEnergyCube(state.energyCube.copy(wellbeingBreakReminder = en))
                    },
                    onToggleChargeAlert = { en ->
                        onUpdateEnergyCube(state.energyCube.copy(chargeBypassAlert = en))
                    },
                    onOpenUniverse = {
                        SciFiSfxEngine.play(ctx, SciFiSfx.HOLOGRAM_PING)
                        onOpenUniverse()
                    },
                    onPlayQuickSong = {
                        SciFiSfxEngine.play(ctx, SciFiSfx.TOGGLE_CLICK)
                        onPlayQuickSong()
                    },
                    onOpenProProfile = {
                        SciFiSfxEngine.play(ctx, SciFiSfx.SIDEBAR_SLIDE)
                        onOpenStudio(4)
                    },
                    modifier = Modifier.fillMaxWidth().weight(1f)
                )
            }

            Spacer(Modifier.height(6.dp))

            // === BOTTOM REDMAGIC CAPSULE BAR ===
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color(0xCC0E111B))
                        .border(1.dp, RmBorderMuted, RoundedCornerShape(50))
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    GameSpaceTab.entries.forEach { tab ->
                        val active = activeBottomTab == tab
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (active) modeAccent else Color.Transparent)
                                .clickable {
                                    SciFiSfxEngine.play(ctx, SciFiSfx.TOGGLE_CLICK)
                                    onPointFeature("DOWN", null)
                                    activeBottomTab = tab
                                }
                                .padding(horizontal = 12.dp, vertical = 5.dp)
                        ) {
                            Text(
                                tab.label,
                                color = if (active) Color(0xFF06070B) else Color(0xFFCBD5E1),
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 0.8.sp
                            )
                        }
                    }
                    TopActionChip("MIC", Color(0xFF22C55E), false) {
                        SciFiSfxEngine.play(ctx, SciFiSfx.HOLOGRAM_PING); onPointFeature("DOWN", null); onStartVoiceInput()
                    }
                    TopActionChip("SONG", Color(0xFFF472B6), false) {
                        SciFiSfxEngine.play(ctx, SciFiSfx.MIKA_CHIME); onPointFeature("DOWN", null); onPlayQuickSong()
                    }
                    TopActionChip("MEM ${state.memories.size}", Color(0xFFC084FC), false) {
                        SciFiSfxEngine.play(ctx, SciFiSfx.TOGGLE_CLICK); onPointFeature("DOWN", null); onOpenStudio(3)
                    }
                }

                // Bottom-right quick telemetry & SFX toggle
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    BottomTelemetryChip("RAM", "${state.telemetry.freeRamMb}M", Color(0xFF38BDF8))
                    BottomTelemetryChip("HZ", "${state.telemetry.refreshRateHz}", modeAccent)
                    BottomTelemetryChip("PING", if (state.telemetry.pingMs > 0) "${state.telemetry.pingMs}ms" else "--", if (state.telemetry.pingMs > 110) Color(0xFFFF3B5C) else Color(0xFF22C55E))
                    Box(
                        modifier = Modifier
                            .clip(chamfer(6.dp, 6.dp, 2.dp))
                            .background(if (sfxOn) modeAccent.copy(alpha = 0.22f) else Color(0x33FFFFFF))
                            .border(1.dp, if (sfxOn) modeAccent else RmBorderMuted, chamfer(6.dp, 6.dp, 2.dp))
                            .clickable {
                                onPointFeature("DOWN", null)
                                sfxOn = !sfxOn
                                SciFiSfxEngine.enabled = sfxOn
                                if (sfxOn) SciFiSfxEngine.play(ctx, SciFiSfx.TOGGLE_CLICK)
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(if (sfxOn) "SFX ON" else "MUTE", color = Color.White, fontSize = 8.sp, fontWeight = FontWeight.Black)
                    }
                }
            }
        }

        // === SCRIM & MODALS ===
        val anyModal = showEnergyCube || showPlugins || showCenterSfx || showChat || showStudio || showAddGame
        AnimatedVisibility(visible = anyModal, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xC805070D))
                    .clickable {
                        showEnergyCube = false
                        showPlugins = false
                        showCenterSfx = false
                        onCloseChat()
                        onCloseStudio()
                        onCloseAddGame()
                    }
            )
        }

        if (showEnergyCube) {
            EnergyCubeModal(
                state = state,
                accent = modeAccent,
                onSelectMode = {
                    SciFiSfxEngine.play(ctx, SciFiSfx.MODE_SHIFT)
                    onSelectMode(it)
                },
                onUpdateEnergyCube = onUpdateEnergyCube,
                onCycleCrosshair = onCycleCrosshair,
                onToggleNetGuard = onToggleNetGuard,
                onToggleDnd = onToggleDnd,
                onClose = { showEnergyCube = false }
            )
        }

        if (showPlugins) {
            PluginLibraryModal(
                state = state,
                accent = modeAccent,
                onCycleCrosshair = onCycleCrosshair,
                onToggleCrosshairHide = onToggleCrosshairHide,
                onToggleAuxLine = onToggleAuxLine,
                onToggleCounter = onToggleCounter,
                onCycleFootstep = onCycleFootstep,
                onToggleLiveGraph = onToggleLiveGraph,
                onToggleRgbEdge = onToggleRgbEdge,
                onToggleNetGuard = onToggleNetGuard,
                onToggleDnd = onToggleDnd,
                onToggle3DMika = onToggle3DMika,
                onRequestVision = onRequestVision,
                onToggleHud = onToggleHud,
                onPointFeature = { id -> onPointFeature("LEFT", id) },
                onClose = { showPlugins = false }
            )
        }

        if (showCenterSfx) {
            WardrobeAndSfxModal(
                state = state,
                accent = modeAccent,
                activeOutfitId = activeOutfitId,
                onSelectOutfit = onSelectOutfit,
                onSelectPose = onSelectPose,
                onClose = { showCenterSfx = false }
            )
        }

        state.activeFeatureHelp?.let { info ->
            Box(
                modifier = Modifier.fillMaxSize().background(Color(0xAA02050E)).clickable(onClick = onDismissHelp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.56f)
                        .clip(chamfer(16.dp, 16.dp, 4.dp))
                        .background(RmSurface)
                        .border(1.2.dp, modeAccent, chamfer(16.dp, 16.dp, 4.dp))
                        .clickable(enabled = false) {}
                        .padding(14.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(info.title.uppercase(), color = modeAccent, fontSize = 12.sp, fontWeight = FontWeight.Black)
                            Text("✕", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Black, modifier = Modifier.clickable(onClick = onDismissHelp))
                        }
                        Text(info.shortDesc, color = Color.White, fontSize = 10.5.sp, lineHeight = 14.sp)
                        Text("Tip: ${info.whenToUse}", color = RmTextMuted, fontSize = 9.5.sp, lineHeight = 13.sp)
                        Button(
                            onClick = { onAskLiveFeatureExample(info) },
                            colors = ButtonDefaults.buttonColors(containerColor = modeAccent, contentColor = Color(0xFF06070B)),
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("ASK ${state.aiName.uppercase()} AI", fontSize = 9.5.sp, fontWeight = FontWeight.Black) }
                    }
                }
            }
        }

        if (showChat) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .fillMaxWidth(0.58f)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(8.dp)
            ) {
                RedMagicChatSheet(state, modeAccent, onSendChat, onStartVoiceInput, onClearChat, onCloseChat)
            }
        }

        if (showStudio) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .fillMaxWidth(0.68f)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(8.dp)
            ) {
                RedMagicCenterSheet(
                    state = state,
                    activeTab = studioTab,
                    accent = modeAccent,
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
        }

        if (showAddGame) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .fillMaxWidth(0.52f)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(8.dp)
            ) {
                RedMagicAddGameSheet(modeAccent, allApps, onAddGamePkg, onCloseAddGame)
            }
        }
    }
}

@Composable
private fun RedMagicGridBackdrop(accent: Color, glow: Color, animate: Boolean) {
    val drift = if (animate) {
        val tr = rememberInfiniteTransition(label = "rm_bg")
        val v by tr.animateFloat(0f, 1f, infiniteRepeatable(tween(6000, easing = LinearEasing), RepeatMode.Restart), label = "drift")
        v
    } else 0.25f

    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        // Diagonal mecha glow wash
        drawCircle(
            brush = Brush.radialGradient(
                listOf(accent.copy(alpha = 0.20f), glow.copy(alpha = 0.06f), Color.Transparent),
                center = Offset(w * 0.48f, h * 0.48f),
                radius = size.maxDimension * 0.44f
            ),
            radius = size.maxDimension * 0.44f,
            center = Offset(w * 0.48f, h * 0.48f)
        )
        // Subtle hexagonal / diagonal technical lines
        val gridColor = Color.White.copy(alpha = 0.035f)
        var x = 0f
        while (x < w) {
            drawLine(gridColor, Offset(x, 0f), Offset(x, h), strokeWidth = 1f)
            x += 48.dp.toPx()
        }
        var y = 0f
        while (y < h) {
            drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 1f)
            y += 48.dp.toPx()
        }
        // Animated LED side rail accent bars
        val pulseY = h * (0.18f + 0.64f * drift)
        drawLine(accent.copy(alpha = 0.5f), Offset(2f, 24.dp.toPx()), Offset(2f, h - 24.dp.toPx()), strokeWidth = 3f)
        drawLine(accent.copy(alpha = 0.5f), Offset(w - 2f, 24.dp.toPx()), Offset(w - 2f, h - 24.dp.toPx()), strokeWidth = 3f)
        drawCircle(Color.White.copy(alpha = 0.85f), radius = 3.5f, center = Offset(2f, pulseY))
        drawCircle(Color.White.copy(alpha = 0.85f), radius = 3.5f, center = Offset(w - 2f, h - pulseY))
    }
}

@Composable
private fun TopActionChip(label: String, accent: Color, filled: Boolean, onClick: () -> Unit) {
    val shape = chamfer(7.dp, 7.dp, 2.dp)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(if (filled) accent.copy(alpha = 0.24f) else Color(0xAA131722))
            .border(1.dp, if (filled) accent else accent.copy(alpha = 0.48f), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 4.dp)
    ) {
        Text(label, color = if (filled) Color.White else accent, fontSize = 8.sp, fontWeight = FontWeight.Black, letterSpacing = 0.8.sp, maxLines = 1)
    }
}

@Composable
private fun BottomTelemetryChip(label: String, value: String, accent: Color) {
    Row(
        modifier = Modifier
            .clip(chamfer(6.dp, 6.dp, 2.dp))
            .background(Color(0xBB10141F))
            .border(0.8.dp, accent.copy(alpha = 0.45f), chamfer(6.dp, 6.dp, 2.dp))
            .padding(horizontal = 7.dp, vertical = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = RmTextMuted, fontSize = 7.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
        Text(value, color = accent, fontSize = 8.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace)
    }
}

@Composable
private fun GameListRail(
    games: List<GameAppInfo>,
    selectedPkg: String,
    accent: Color,
    onSelect: (String) -> Unit,
    onAddGame: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ctx = LocalContext.current
    Column(
        modifier = modifier
            .clip(chamfer(14.dp, 14.dp, 4.dp))
            .background(RmSurface)
            .border(1.dp, RmBorderMuted, chamfer(14.dp, 14.dp, 4.dp))
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("GAMES (${games.size})", color = accent, fontSize = 8.5.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
            Text("+ ADD", color = Color.White, fontSize = 8.sp, fontWeight = FontWeight.Black, modifier = Modifier.clickable(onClick = onAddGame).padding(horizontal = 4.dp, vertical = 2.dp))
        }

        if (games.isEmpty()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("No games yet", color = RmTextMuted, fontSize = 9.5.sp)
                    Box(
                        modifier = Modifier
                            .clip(chamfer(8.dp, 8.dp, 2.dp))
                            .background(accent)
                            .clickable(onClick = onAddGame)
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text("+ ADD GAME", color = Color(0xFF06070B), fontSize = 8.5.sp, fontWeight = FontWeight.Black)
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                items(games, key = { it.packageName }) { game ->
                    val selected = game.packageName == selectedPkg
                    val iconDrawable = remember(game.packageName) {
                        runCatching { ctx.packageManager.getApplicationIcon(game.packageName) }.getOrNull()
                    }
                    val playMin = remember(game.packageName) { PrefsStore.getGamePlaytimeMinutes(ctx, game.packageName) }
                    val shape = chamfer(9.dp, 9.dp, 3.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .background(
                                if (selected) Brush.horizontalGradient(listOf(accent.copy(alpha = 0.28f), Color(0xCC181E2E)))
                                else Brush.horizontalGradient(listOf(Color(0x661C2234), Color(0x44101520)))
                            )
                            .border(if (selected) 1.2.dp else 0.7.dp, if (selected) accent else Color.White.copy(alpha = 0.12f), shape)
                            .clickable { onSelect(game.packageName) }
                            .padding(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        if (iconDrawable != null) {
                            Image(
                                bitmap = iconDrawable.toBitmap(64, 64).asImageBitmap(),
                                contentDescription = game.name,
                                modifier = Modifier.size(30.dp).clip(RoundedCornerShape(7.dp))
                            )
                        } else {
                            Box(
                                modifier = Modifier.size(30.dp).clip(RoundedCornerShape(7.dp)).background(accent.copy(alpha = 0.25f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(game.name.take(1).uppercase(), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Black)
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(game.name, color = Color.White, fontSize = 9.5.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                if (playMin > 0) "${game.genreTag} • ${GameSpaceHelpers.formatPlaytime(playMin)}" else game.genreTag,
                                color = if (selected) accent else RmTextMuted,
                                fontSize = 7.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CenterTurbineStage(
    state: TurboUiState,
    accent: Color,
    glow: Color,
    readiness: ReadinessScore,
    activeOutfitId: String,
    filamentModelVersion: Int,
    onToggleDashboard3D: () -> Unit,
    onTapMika: () -> Unit,
    onSelectPose: (Mika3DPose) -> Unit,
    onOpenChat: () -> Unit,
    onStartVoiceInput: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tr = rememberInfiniteTransition(label = "turbine")
    val spin by tr.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(if (state.mode == PerformanceMode.DIABLO) 3200 else 9000, easing = LinearEasing), RepeatMode.Restart),
        label = "spin"
    )

    Box(
        modifier = modifier
            .clip(chamfer(18.dp, 18.dp, 6.dp))
            .background(
                Brush.radialGradient(
                    listOf(accent.copy(alpha = 0.14f), Color(0xEE101420), Color(0xF5090B12))
                )
            )
            .border(1.1.dp, Brush.horizontalGradient(listOf(accent.copy(alpha = 0.8f), glow.copy(alpha = 0.4f))), chamfer(18.dp, 18.dp, 6.dp))
    ) {
        // Concentric RedMagic Cybernetic Turbine Canvas (always behind either emblem or 3D Mika!)
        Canvas(modifier = Modifier.fillMaxSize().padding(18.dp)) {
            val cx = size.width / 2f
            val cy = size.height * 0.46f
            val rOuter = minOf(size.width, size.height) * 0.42f

            // Outer dashed segmented LED ring
            drawCircle(accent.copy(alpha = 0.22f), radius = rOuter, center = Offset(cx, cy), style = Stroke(width = 2.dp.toPx()))
            rotate(degrees = if (state.ambientParticles) spin else 20f, pivot = Offset(cx, cy)) {
                for (i in 0 until 24) {
                    val angle = (i * 15.0) * Math.PI / 180.0
                    val innerR = rOuter * 0.88f
                    val outerR = rOuter * 0.96f
                    val sx = cx + (cos(angle) * innerR).toFloat()
                    val sy = cy + (sin(angle) * innerR).toFloat()
                    val ex = cx + (cos(angle) * outerR).toFloat()
                    val ey = cy + (sin(angle) * outerR).toFloat()
                    drawLine(
                        color = if (i % 3 == 0) accent.copy(alpha = 0.9f) else Color.White.copy(alpha = 0.16f),
                        start = Offset(sx, sy),
                        end = Offset(ex, ey),
                        strokeWidth = if (i % 3 == 0) 3.dp.toPx() else 1.5.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }
            // Counter-rotating inner telemetry ring
            rotate(degrees = if (state.ambientParticles) -spin * 0.7f else 0f, pivot = Offset(cx, cy)) {
                drawArc(
                    color = accent.copy(alpha = 0.75f),
                    startAngle = 20f,
                    sweepAngle = 110f,
                    useCenter = false,
                    topLeft = Offset(cx - rOuter * 0.74f, cy - rOuter * 0.74f),
                    size = Size(rOuter * 1.48f, rOuter * 1.48f),
                    style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Square)
                )
                drawArc(
                    color = glow.copy(alpha = 0.55f),
                    startAngle = 200f,
                    sweepAngle = 110f,
                    useCenter = false,
                    topLeft = Offset(cx - rOuter * 0.74f, cy - rOuter * 0.74f),
                    size = Size(rOuter * 1.48f, rOuter * 1.48f),
                    style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Square)
                )
            }
        }

        // Top Toggle Bar: TURBINE vs 3D MIKA
        Row(
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 8.dp).fillMaxWidth().padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .clip(chamfer(6.dp, 6.dp, 2.dp))
                    .background(accent.copy(alpha = 0.2f))
                    .border(1.dp, accent, chamfer(6.dp, 6.dp, 2.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text("${state.mode.title} • ${state.mode.badgeTag}", color = Color.White, fontSize = 8.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xCC0D111C))
                    .border(1.dp, RmBorderMuted, RoundedCornerShape(50))
                    .clickable(onClick = onToggleDashboard3D)
                    .padding(horizontal = 10.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(if (state.mika3DModeOnDashboard) "TURBINE VIEW" else "3D MIKA 360°", color = accent, fontSize = 8.sp, fontWeight = FontWeight.Black)
            }
        }

        if (state.mika3DModeOnDashboard) {
            // Live Full-Height 3D Filament VRoid Mika over the Turbine
            Box(modifier = Modifier.fillMaxSize().padding(top = 28.dp, bottom = 56.dp)) {
                FilamentMika3DView(
                    outfitId = activeOutfitId,
                    poseId = state.mika3DPose.id,
                    emotionId = MikaLiveBridge.emotionId.value,
                    isSpeaking = MikaLiveBridge.speakingLive.value,
                    headPatSignal = MikaLiveBridge.headPatSignal.intValue,
                    spinBounceSignal = MikaLiveBridge.spinBounceSignal.intValue,
                    modelVersion = filamentModelVersion,
                    onTapModel = onTapMika,
                    modifier = Modifier.fillMaxSize()
                )
            }
        } else {
            // Pure RedMagic Core Emblem + Readiness + Live Dual Telemetry Rings
            Column(
                modifier = Modifier.align(Alignment.Center).padding(bottom = 30.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(Color(0xDD0B0E17))
                        .border(2.dp, accent, CircleShape)
                        .clickable(onClick = onTapMika),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${readiness.scorePct}%", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace)
                        Text("READY", color = accent, fontSize = 7.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                    }
                }
                Text(readiness.tierLabel, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 1.8.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MiniDialReadout("RAM FREE", "${state.telemetry.freeRamMb}M", accent)
                    MiniDialReadout("DISPLAY", "${state.telemetry.refreshRateHz}Hz", glow)
                    MiniDialReadout("THERMAL", state.telemetry.thermalStatusLabel, if (state.telemetry.batteryTempC >= 41.5f) Color(0xFFFF3B5C) else Color(0xFF22C55E))
                }
            }
        }

        // Bottom Mika Coach Subtitle + Quick AI Buttons
        Column(
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(chamfer(8.dp, 8.dp, 2.dp))
                    .background(Color(0xD90A0D16))
                    .border(0.8.dp, accent.copy(alpha = 0.45f), chamfer(8.dp, 8.dp, 2.dp))
                    .padding(horizontal = 9.dp, vertical = 5.dp)
            ) {
                Text(
                    if (state.mika3DModeOnDashboard) state.mikaStatusLine else "AI COACH • ${readiness.primaryTip}",
                    color = Color(0xFFE5E7EB),
                    fontSize = 8.2.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                StageQuickBtn("PAT", accent, Modifier.weight(1f)) {
                    MikaLiveBridge.moodLabel.value = "Happy"
                    onTapMika()
                }
                StageQuickBtn("SPIN", glow, Modifier.weight(1f)) {
                    MikaLiveBridge.spinBounceSignal.intValue += 1
                    onSelectPose(Mika3DPose.DANCE)
                }
                StageQuickBtn("AI CHAT", Color(0xFF38BDF8), Modifier.weight(1f), onOpenChat)
                StageQuickBtn("MIC", Color(0xFF22C55E), Modifier.weight(1f), onStartVoiceInput)
            }
        }
    }
}

@Composable
private fun MiniDialReadout(label: String, value: String, color: Color) {
    Column(
        modifier = Modifier
            .clip(chamfer(6.dp, 6.dp, 2.dp))
            .background(Color(0xCC0D101B))
            .border(0.8.dp, color.copy(alpha = 0.55f), chamfer(6.dp, 6.dp, 2.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, color = Color.White, fontSize = 9.5.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace)
        Text(label, color = color, fontSize = 6.5.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun StageQuickBtn(label: String, tint: Color, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .clip(chamfer(6.dp, 6.dp, 2.dp))
            .background(tint.copy(alpha = 0.20f))
            .border(0.9.dp, tint.copy(alpha = 0.78f), chamfer(6.dp, 6.dp, 2.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = Color.White, fontSize = 8.sp, fontWeight = FontWeight.Black, maxLines = 1)
    }
}

@Composable
private fun RightLaunchDeck(
    state: TurboUiState,
    selectedGame: GameAppInfo?,
    selectedIcon: android.graphics.drawable.Drawable?,
    accent: Color,
    glow: Color,
    readiness: ReadinessScore,
    onSelectMode: (PerformanceMode) -> Unit,
    onLaunchGame: (GameAppInfo) -> Unit,
    onOpenAddGame: () -> Unit,
    onOpenEnergyCube: () -> Unit,
    onToggleHud: () -> Unit,
    onToggleRgbEdge: () -> Unit,
    onToggleLiveGraph: () -> Unit,
    onToggleAuxLine: () -> Unit,
    onToggleCounter: () -> Unit,
    onToggle3DMika: () -> Unit,
    onRequestVision: () -> Unit,
    onOpenChat: () -> Unit,
    onHelpFeature: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // 4-Mode Performance Strip: ECO | BALANCE | RISE | DIABLO
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(chamfer(10.dp, 10.dp, 3.dp))
                .background(RmSurface)
                .border(1.dp, RmBorderMuted, chamfer(10.dp, 10.dp, 3.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            PerformanceMode.entries.forEach { m ->
                val active = state.mode == m
                val mc = Color(m.accentHex)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(chamfer(6.dp, 6.dp, 2.dp))
                        .background(if (active) mc.copy(alpha = 0.28f) else Color.Transparent)
                        .border(1.dp, if (active) mc else Color.Transparent, chamfer(6.dp, 6.dp, 2.dp))
                        .clickable { onSelectMode(m) }
                        .padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(m.title, color = if (active) Color.White else RmTextMuted, fontSize = 7.2.sp, fontWeight = FontWeight.Black, maxLines = 1)
                }
            }
        }

        // Right-Wing Tactical Overlay & AI Controls (each with ? icon!)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(chamfer(12.dp, 12.dp, 4.dp))
                .background(RmSurface)
                .border(1.dp, RmBorderMuted, chamfer(12.dp, 12.dp, 4.dp))
                .padding(7.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text("RIGHT CONTROLS", color = accent, fontSize = 7.2.sp, fontWeight = FontWeight.Black, letterSpacing = 0.9.sp)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                ToggleTile("WING HUD", if (state.hudActive) "ON" else "OFF", state.hudActive, accent, Modifier.weight(1f), onHelp = { onHelpFeature("cockpit") }, onClick = onToggleHud)
                ToggleTile("3D FLOAT", if (state.mika3DOverlayEnabled) "LIVE" else "OFF", state.mika3DOverlayEnabled, accent, Modifier.weight(1f), onHelp = { onHelpFeature("3d_mika") }, onClick = onToggle3DMika)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                ToggleTile("LED EDGE", if (state.rgbEdgeGlow) "ON" else "OFF", state.rgbEdgeGlow, accent, Modifier.weight(1f), onHelp = { onHelpFeature("rgb_edge") }, onClick = onToggleRgbEdge)
                ToggleTile("FPS GRAPH", if (state.liveGraphEnabled) "ON" else "OFF", state.liveGraphEnabled, accent, Modifier.weight(1f), onHelp = { onHelpFeature("live_graph") }, onClick = onToggleLiveGraph)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                ToggleTile("AUX LINE", if (state.auxLineEnabled) "ON" else "OFF", state.auxLineEnabled, accent, Modifier.weight(1f), onHelp = { onHelpFeature("pro_aim") }, onClick = onToggleAuxLine)
                ToggleTile("COUNTER", if (state.counterOverlayEnabled) "ON" else "OFF", state.counterOverlayEnabled, accent, Modifier.weight(1f), onHelp = { onHelpFeature("cockpit") }, onClick = onToggleCounter)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                ToggleTile("AI VISION", if (state.visionActive) "LIVE" else "OFF", state.visionActive, Color(0xFF38BDF8), Modifier.weight(1f), onHelp = { onHelpFeature("vision") }, onClick = onRequestVision)
                ToggleTile("AI COACH", "CHAT", false, glow, Modifier.weight(1f), onHelp = { onHelpFeature("memory") }, onClick = onOpenChat)
            }
        }

        // Bottom-Right Selected Game + RedMagic Angular >> START GAME << CTA
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(chamfer(14.dp, 14.dp, 4.dp))
                .background(Brush.linearGradient(listOf(Color(0xEE181D2C), Color(0xEE0F121C))))
                .border(1.2.dp, accent.copy(alpha = 0.78f), chamfer(14.dp, 14.dp, 4.dp))
                .padding(9.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (selectedIcon != null) {
                    Image(
                        bitmap = selectedIcon.toBitmap(72, 72).asImageBitmap(),
                        contentDescription = null,
                        modifier = Modifier.size(34.dp).clip(RoundedCornerShape(8.dp))
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(selectedGame?.name ?: "Select Game", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${readiness.tierLabel} • ${state.mode.title}", color = accent, fontSize = 7.5.sp, fontWeight = FontWeight.Bold)
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(chamfer(10.dp, 10.dp, 2.dp))
                        .background(Brush.horizontalGradient(listOf(accent, glow)))
                        .clickable { selectedGame?.let(onLaunchGame) ?: onOpenAddGame() }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        if (selectedGame != null) "» START GAME «" else "+ ADD GAME",
                        color = if (state.mode == PerformanceMode.GT_PRO) Color(0xFF0A0B0F) else Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.sp
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(chamfer(8.dp, 8.dp, 2.dp))
                        .background(Color(0xFF1D2335))
                        .border(1.dp, accent, chamfer(8.dp, 8.dp, 2.dp))
                        .clickable(onClick = onOpenEnergyCube)
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("›", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Black)
                }
            }
        }
    }
}

@Composable
private fun ToggleTile(
    title: String,
    status: String,
    active: Boolean,
    accent: Color,
    modifier: Modifier,
    onHelp: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    val shape = chamfer(8.dp, 8.dp, 2.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(if (active) accent.copy(alpha = 0.24f) else Color(0x8810141E))
            .border(0.9.dp, if (active) accent else Color.White.copy(alpha = 0.14f), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 7.4.sp, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(status, color = if (active) accent else RmTextMuted, fontSize = 6.8.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
        if (onHelp != null) {
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.10f))
                    .border(0.7.dp, accent.copy(alpha = 0.72f), CircleShape)
                    .clickable(onClick = onHelp),
                contentAlignment = Alignment.Center
            ) {
                Text("?", color = accent, fontSize = 8.sp, fontWeight = FontWeight.Black)
            }
        }
    }
}

@Composable
private fun SuperBaseDashboard(
    state: TurboUiState,
    selectedGame: GameAppInfo?,
    accent: Color,
    onApplyTriggerProfile: (TriggerProfile) -> Unit,
    onSaveFiberNote: (String) -> Unit,
    onPasteFiberClipboard: () -> Unit,
    onToggleWellbeing: (Boolean) -> Unit,
    onToggleChargeAlert: (Boolean) -> Unit,
    onOpenUniverse: () -> Unit,
    onPlayQuickSong: () -> Unit,
    onOpenProProfile: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ctx = LocalContext.current
    var noteDraft by remember(state.selectedGamePkg, state.selectedGameFiberNotes) { mutableStateOf(state.selectedGameFiberNotes) }

    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        // Trigger / HUD Scenario Profiles
        Column(
            modifier = Modifier
                .weight(0.36f)
                .fillMaxHeight()
                .clip(chamfer(14.dp, 14.dp, 4.dp))
                .background(RmSurface)
                .border(1.dp, RmBorderMuted, chamfer(14.dp, 14.dp, 4.dp))
                .padding(10.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text("SCENARIO TRIGGER PROFILES (5)", color = accent, fontSize = 8.8.sp, fontWeight = FontWeight.Black, letterSpacing = 0.8.sp)
            GameSpacePluginCatalog.defaultTriggerProfiles.forEach { tp ->
                val active = state.activeTriggerProfileId == tp.id
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(chamfer(8.dp, 8.dp, 2.dp))
                        .background(if (active) accent.copy(alpha = 0.22f) else Color(0x8810141F))
                        .border(1.dp, if (active) accent else Color.White.copy(alpha = 0.14f), chamfer(8.dp, 8.dp, 2.dp))
                        .clickable { onApplyTriggerProfile(tp) }
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(tp.name, color = Color.White, fontSize = 9.5.sp, fontWeight = FontWeight.Black)
                        Text("${tp.mode.title} • ${tp.crosshair.label} • ${tp.rapidFireCpsLabel}", color = if (active) accent else RmTextMuted, fontSize = 7.5.sp)
                    }
                    Text(if (active) "ACTIVE" else "APPLY", color = accent, fontSize = 7.5.sp, fontWeight = FontWeight.Black)
                }
            }
        }

        // Fiber Catcher Notes
        Column(
            modifier = Modifier
                .weight(0.34f)
                .fillMaxHeight()
                .clip(chamfer(14.dp, 14.dp, 4.dp))
                .background(RmSurface)
                .border(1.dp, RmBorderMuted, chamfer(14.dp, 14.dp, 4.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("FIBER CATCHER • ${selectedGame?.name?.uppercase()?.take(12) ?: "NOTES"}", color = accent, fontSize = 8.5.sp, fontWeight = FontWeight.Black)
                Box(
                    modifier = Modifier
                        .clip(chamfer(5.dp, 5.dp, 2.dp))
                        .background(accent.copy(alpha = 0.2f))
                        .border(0.8.dp, accent, chamfer(5.dp, 5.dp, 2.dp))
                        .clickable(onClick = onPasteFiberClipboard)
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                ) { Text("PASTE", color = Color.White, fontSize = 7.5.sp, fontWeight = FontWeight.Black) }
            }
            OutlinedTextField(
                value = noteDraft,
                onValueChange = { noteDraft = it.take(240) },
                placeholder = { Text("Sensitivity, combo notes, codes...", fontSize = 9.sp, color = RmTextMuted) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accent,
                    unfocusedBorderColor = RmBorderMuted,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White
                ),
                modifier = Modifier.fillMaxWidth().weight(1f)
            )
            Button(
                onClick = { onSaveFiberNote(noteDraft) },
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color(0xFF06070B)),
                modifier = Modifier.fillMaxWidth()
            ) { Text("SAVE GAME NOTES", fontSize = 9.sp, fontWeight = FontWeight.Black) }
        }

        // Session Wellbeing & Ecosystem
        Column(
            modifier = Modifier
                .weight(0.30f)
                .fillMaxHeight()
                .clip(chamfer(14.dp, 14.dp, 4.dp))
                .background(RmSurface)
                .border(1.dp, RmBorderMuted, chamfer(14.dp, 14.dp, 4.dp))
                .padding(10.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Text("WELLBEING & HUB", color = accent, fontSize = 8.8.sp, fontWeight = FontWeight.Black, letterSpacing = 0.8.sp)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Game Playtime", color = RmTextMuted, fontSize = 9.sp)
                Text(GameSpaceHelpers.formatPlaytime(state.selectedGamePlaytimeMin), color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace)
            }
            CompactSwitchRow("1h Break Reminder", state.energyCube.wellbeingBreakReminder, accent, onToggleWellbeing)
            CompactSwitchRow("80% Charge Alert", state.energyCube.chargeBypassAlert, accent, onToggleChargeAlert)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(chamfer(7.dp, 7.dp, 2.dp))
                    .background(Color(0x3338BDF8))
                    .border(0.9.dp, Color(0xFF38BDF8), chamfer(7.dp, 7.dp, 2.dp))
                    .clickable {
                        runCatching { ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
                            .onFailure { Toast.makeText(ctx, "Open Notification Access settings", Toast.LENGTH_SHORT).show() }
                    }
                    .padding(vertical = 7.dp),
                contentAlignment = Alignment.Center
            ) { Text("BULLET ALERTS ACCESS", color = Color.White, fontSize = 8.sp, fontWeight = FontWeight.Black) }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(chamfer(7.dp, 7.dp, 2.dp))
                    .background(accent.copy(alpha = 0.22f))
                    .border(0.9.dp, accent, chamfer(7.dp, 7.dp, 2.dp))
                    .clickable(onClick = onOpenProProfile)
                    .padding(vertical = 7.dp),
                contentAlignment = Alignment.Center
            ) { Text("PER-GAME PRO PROFILE", color = Color.White, fontSize = 8.sp, fontWeight = FontWeight.Black) }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(chamfer(7.dp, 7.dp, 2.dp))
                    .background(Color(0x337C3AED))
                    .border(0.9.dp, Color(0xFFC084FC), chamfer(7.dp, 7.dp, 2.dp))
                    .clickable(onClick = onOpenUniverse)
                    .padding(vertical = 7.dp),
                contentAlignment = Alignment.Center
            ) { Text("MIKA UNIVERSE (13 MODULES)", color = Color.White, fontSize = 8.sp, fontWeight = FontWeight.Black) }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(chamfer(7.dp, 7.dp, 2.dp))
                    .background(Color(0x2822C55E))
                    .border(0.9.dp, Color(0xFF22C55E), chamfer(7.dp, 7.dp, 2.dp))
                    .clickable(onClick = onPlayQuickSong)
                    .padding(vertical = 7.dp),
                contentAlignment = Alignment.Center
            ) { Text("PLAY GAMING MUSIC", color = Color.White, fontSize = 8.sp, fontWeight = FontWeight.Black) }
        }
    }
}

@Composable
private fun EnergyCubeModal(
    state: TurboUiState,
    accent: Color,
    onSelectMode: (PerformanceMode) -> Unit,
    onUpdateEnergyCube: (EnergyCubeConfig) -> Unit,
    onCycleCrosshair: () -> Unit,
    onToggleNetGuard: () -> Unit,
    onToggleDnd: () -> Unit,
    onClose: () -> Unit
) {
    var tab by remember { mutableIntStateOf(0) }
    val cfg = state.energyCube
    val tabs = listOf("Performance", "Touch & Aim", "GPU & Display", "Net & Power", "Anti-Mistouch")

    Box(modifier = Modifier.fillMaxSize().padding(18.dp), contentAlignment = Alignment.Center) {
        Row(
            modifier = Modifier
                .fillMaxWidth(0.90f)
                .fillMaxHeight(0.86f)
                .clip(chamfer(18.dp, 18.dp, 6.dp))
                .background(Color(0xF5121622))
                .border(1.4.dp, accent, chamfer(18.dp, 18.dp, 6.dp))
        ) {
            // Left Vertical Rail (signature RedMagic slate-to-crimson gradient)
            Column(
                modifier = Modifier
                    .weight(0.28f)
                    .fillMaxHeight()
                    .background(Color(0xFF0C0F18))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text("ENERGY CUBE", color = accent, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 1.4.sp)
                Text("Engine 4.0 • Non-Root", color = RmTextMuted, fontSize = 7.5.sp)
                Spacer(Modifier.height(4.dp))
                tabs.forEachIndexed { idx, label ->
                    val active = tab == idx
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(chamfer(7.dp, 7.dp, 2.dp))
                            .background(
                                if (active) Brush.horizontalGradient(listOf(Color(0xFF282E42), accent.copy(alpha = 0.58f)))
                                else Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                            )
                            .border(0.8.dp, if (active) accent else Color.Transparent, chamfer(7.dp, 7.dp, 2.dp))
                            .clickable { tab = idx }
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Text(label, color = if (active) Color.White else RmTextMuted, fontSize = 9.sp, fontWeight = FontWeight.Black)
                    }
                }
                Spacer(Modifier.weight(1f))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(chamfer(7.dp, 7.dp, 2.dp))
                        .background(Color(0x33FF3B5C))
                        .border(1.dp, Color(0xFFFF3B5C), chamfer(7.dp, 7.dp, 2.dp))
                        .clickable(onClick = onClose)
                        .padding(vertical = 7.dp),
                    contentAlignment = Alignment.Center
                ) { Text("CLOSE", color = Color.White, fontSize = 8.5.sp, fontWeight = FontWeight.Black) }
            }

            // Right Control Body
            Column(
                modifier = Modifier
                    .weight(0.72f)
                    .fillMaxHeight()
                    .padding(14.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                when (tab) {
                    0 -> {
                        Text("PERFORMANCE ENGINE", color = accent, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            PerformanceMode.entries.forEach { m ->
                                val active = state.mode == m
                                val mc = Color(m.accentHex)
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(chamfer(9.dp, 9.dp, 3.dp))
                                        .background(if (active) mc.copy(alpha = 0.28f) else RmSurfaceSoft)
                                        .border(1.1.dp, if (active) mc else RmBorderMuted, chamfer(9.dp, 9.dp, 3.dp))
                                        .clickable { onSelectMode(m) }
                                        .padding(8.dp)
                                ) {
                                    Text(m.title, color = Color.White, fontSize = 9.5.sp, fontWeight = FontWeight.Black)
                                    Text(m.subtitle, color = if (active) mc else RmTextMuted, fontSize = 7.2.sp)
                                }
                            }
                        }
                        if (state.mode == PerformanceMode.DIABLO) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(chamfer(7.dp, 7.dp, 2.dp))
                                    .background(Color(0x33FF3B5C))
                                    .border(1.dp, Color(0xFFFF3B5C), chamfer(7.dp, 7.dp, 2.dp))
                                    .padding(8.dp)
                            ) {
                                Text("DIABLO thermal notice: Peak focus preset raises heat quickly — use a cooler for long sessions.", color = Color(0xFFFFCBD4), fontSize = 8.2.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            NeonReactorGauge(1f - (state.telemetry.ramUsedPercent / 100f), "RAM FREE", "${state.telemetry.freeRamMb}MB", accent, state.themeStyle)
                            NeonReactorGauge((state.telemetry.refreshRateHz / 144f).coerceIn(0.2f, 1f), "DISPLAY", "${state.telemetry.refreshRateHz}Hz", Color(0xFF38BDF8), state.themeStyle)
                            NeonReactorGauge(((state.telemetry.batteryTempC - 25f) / 25f).coerceIn(0.1f, 1f), "THERMAL", "${"%.1f".format(state.telemetry.batteryTempC)}°C", if (state.telemetry.batteryTempC >= 41.5f) Color(0xFFFF3B5C) else Color(0xFF22C55E), state.themeStyle)
                        }
                        Text("THERMAL TREND", color = RmTextMuted, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                        LiveThermalSparkline(state.tempHistory, accent, modifier = Modifier.fillMaxWidth().height(56.dp))
                    }
                    1 -> {
                        Text("ADJUST OPERATION & AIM", color = accent, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            TouchSamplingMode.entries.forEach { sm ->
                                val active = cfg.touchSampling == sm
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(chamfer(8.dp, 8.dp, 2.dp))
                                        .background(if (active) accent.copy(alpha = 0.25f) else RmSurfaceSoft)
                                        .border(1.dp, if (active) accent else RmBorderMuted, chamfer(8.dp, 8.dp, 2.dp))
                                        .clickable { onUpdateEnergyCube(cfg.copy(touchSampling = sm)) }
                                        .padding(8.dp)
                                ) {
                                    Text(sm.label, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Black)
                                    Text(sm.detail, color = RmTextMuted, fontSize = 7.2.sp)
                                }
                            }
                        }
                        TouchSliderRow("Sensitivity", cfg.touchSensitivity, accent) { onUpdateEnergyCube(cfg.copy(touchSensitivity = it)) }
                        TouchSliderRow("Smoothness", cfg.touchSmoothness, accent) { onUpdateEnergyCube(cfg.copy(touchSmoothness = it)) }
                        TouchSliderRow("Stabilization", cfg.touchStabilization, accent) { onUpdateEnergyCube(cfg.copy(touchStabilization = it)) }
                        Text("EDGE ACCIDENTAL TOUCH PROTECTION", color = RmTextMuted, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            EdgeProtectionLevel.entries.forEach { lv ->
                                val active = cfg.edgeProtection == lv
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(chamfer(6.dp, 6.dp, 2.dp))
                                        .background(if (active) accent.copy(alpha = 0.25f) else RmSurfaceSoft)
                                        .border(1.dp, if (active) accent else RmBorderMuted, chamfer(6.dp, 6.dp, 2.dp))
                                        .clickable { onUpdateEnergyCube(cfg.copy(edgeProtection = lv)) }
                                        .padding(vertical = 7.dp),
                                    contentAlignment = Alignment.Center
                                ) { Text(lv.label, color = Color.White, fontSize = 8.5.sp, fontWeight = FontWeight.Black) }
                            }
                        }
                        CompactSwitchRow("Crosshair Quick Hide", cfg.crosshairQuickHide, accent) {
                            onUpdateEnergyCube(cfg.copy(crosshairQuickHide = it))
                        }
                        Button(onClick = onCycleCrosshair, colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color(0xFF06070B))) {
                            Text("CYCLE CROSSHAIR (${state.crosshairStyle.label})", fontSize = 9.sp, fontWeight = FontWeight.Black)
                        }
                    }
                    2 -> {
                        Text("GPU & DISPLAY PRESETS", color = accent, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                        Text("Saved as non-root profile guidance for your device.", color = RmTextMuted, fontSize = 7.8.sp)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            GpuPreset.entries.forEach { preset ->
                                val active = cfg.gpuPreset == preset
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(chamfer(6.dp, 6.dp, 2.dp))
                                        .background(if (active) accent.copy(alpha = 0.25f) else RmSurfaceSoft)
                                        .border(1.dp, if (active) accent else RmBorderMuted, chamfer(6.dp, 6.dp, 2.dp))
                                        .clickable { onUpdateEnergyCube(cfg.copy(gpuPreset = preset)) }
                                        .padding(vertical = 7.dp),
                                    contentAlignment = Alignment.Center
                                ) { Text(preset.label, color = Color.White, fontSize = 7.8.sp, fontWeight = FontWeight.Black) }
                            }
                        }
                        Text("TARGET REFRESH RATE", color = RmTextMuted, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(60, 90, 120, 144).forEach { hz ->
                                val active = cfg.targetRefreshHz == hz
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(chamfer(6.dp, 6.dp, 2.dp))
                                        .background(if (active) accent.copy(alpha = 0.28f) else RmSurfaceSoft)
                                        .border(1.dp, if (active) accent else RmBorderMuted, chamfer(6.dp, 6.dp, 2.dp))
                                        .clickable { onUpdateEnergyCube(cfg.copy(targetRefreshHz = hz)) }
                                        .padding(vertical = 7.dp),
                                    contentAlignment = Alignment.Center
                                ) { Text("${hz}Hz", color = Color.White, fontSize = 8.8.sp, fontWeight = FontWeight.Black) }
                            }
                        }
                        CompactSwitchRow("AutoVRS Profile Hint", cfg.autoVrs, accent) { onUpdateEnergyCube(cfg.copy(autoVrs = it)) }
                        CompactSwitchRow("Enhanced Color Mode", cfg.enhancedColorMode, accent) { onUpdateEnergyCube(cfg.copy(enhancedColorMode = it)) }
                        CompactSwitchRow("In-Game Bottom Info Pill", cfg.infoPillEnabled, accent) { onUpdateEnergyCube(cfg.copy(infoPillEnabled = it)) }
                    }
                    3 -> {
                        Text("NETWORK & POWER GUARD", color = accent, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                        CompactSwitchRow("Net Guard Local VPN", state.netGuardActive, accent) { onToggleNetGuard() }
                        CompactSwitchRow("Wi-Fi Low Latency Checklist", cfg.wifiLowLatencyHint, accent) { onUpdateEnergyCube(cfg.copy(wifiLowLatencyHint = it)) }
                        CompactSwitchRow("Network Change Protection Note", cfg.netChangeGuard, accent) { onUpdateEnergyCube(cfg.copy(netChangeGuard = it)) }
                        CompactSwitchRow("Charge Separation Reminder", cfg.chargeBypassAlert, accent) { onUpdateEnergyCube(cfg.copy(chargeBypassAlert = it)) }
                        Text("CHARGE ALERT LIMIT: ${cfg.chargeLimitPct}%", color = Color.White, fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
                        Slider(
                            value = cfg.chargeLimitPct.toFloat(),
                            onValueChange = { onUpdateEnergyCube(cfg.copy(chargeLimitPct = it.toInt())) },
                            valueRange = 60f..100f,
                            colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent)
                        )
                        CompactSwitchRow("Digital Wellbeing (1h Break Alert)", cfg.wellbeingBreakReminder, accent) { onUpdateEnergyCube(cfg.copy(wellbeingBreakReminder = it)) }
                    }
                    else -> {
                        Text("ANTI-MISTOUCH & DISTRACTIONS", color = accent, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                        CompactSwitchRow("Bullet Shield (Gaming DND)", state.dndActive, accent) { onToggleDnd() }
                        CompactSwitchRow("Secondary Exit Confirmation", cfg.antiMistouchSecondaryExit, accent) { onUpdateEnergyCube(cfg.copy(antiMistouchSecondaryExit = it)) }
                        CompactSwitchRow("Hide Status Bar Guide", cfg.antiMistouchNoStatusBar, accent) { onUpdateEnergyCube(cfg.copy(antiMistouchNoStatusBar = it)) }
                        CompactSwitchRow("Disable 3-Finger Gesture Note", cfg.antiMistouchNoThreeFinger, accent) { onUpdateEnergyCube(cfg.copy(antiMistouchNoThreeFinger = it)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun TouchSliderRow(label: String, value: Int, accent: Color, onChange: (Int) -> Unit) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = Color.White, fontSize = 8.8.sp, fontWeight = FontWeight.Bold)
            Text(if (value > 0) "+$value" else "$value", color = accent, fontSize = 9.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace)
        }
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange(it.toInt().coerceIn(-2, 2)) },
            valueRange = -2f..2f,
            steps = 3,
            colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent)
        )
    }
}

@Composable
private fun PluginLibraryModal(
    state: TurboUiState,
    accent: Color,
    onCycleCrosshair: () -> Unit,
    onToggleCrosshairHide: () -> Unit,
    onToggleAuxLine: () -> Unit,
    onToggleCounter: () -> Unit,
    onCycleFootstep: () -> Unit,
    onToggleLiveGraph: () -> Unit,
    onToggleRgbEdge: () -> Unit,
    onToggleNetGuard: () -> Unit,
    onToggleDnd: () -> Unit,
    onToggle3DMika: () -> Unit,
    onRequestVision: () -> Unit,
    onToggleHud: () -> Unit,
    onPointFeature: (String) -> Unit,
    onClose: () -> Unit
) {
    val ctx = LocalContext.current
    Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .fillMaxHeight(0.88f)
                .clip(chamfer(18.dp, 18.dp, 6.dp))
                .background(Color(0xF5111521))
                .border(1.4.dp, accent, chamfer(18.dp, 18.dp, 6.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("REDMAGIC PLUGIN LIBRARY", color = accent, fontSize = 11.5.sp, fontWeight = FontWeight.Black, letterSpacing = 1.4.sp)
                    Text("Tap any plugin to toggle in floating overlay • STRAT / OP / DIFFC ratings", color = RmTextMuted, fontSize = 7.8.sp)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TopActionChip(if (state.hudActive) "HUD LIVE" else "START HUD", accent, state.hudActive, onToggleHud)
                    TopActionChip("CLOSE", Color(0xFFFF3B5C), false, onClose)
                }
            }

            Column(
                modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                GameSpacePluginCatalog.all.chunked(2).forEach { pair ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        pair.forEach { plugin ->
                            val isActive = when (plugin.id) {
                                "crosshair" -> state.crosshairStyle != CrosshairStyle.OFF && !state.crosshairQuickHide
                                "aux_line" -> state.auxLineEnabled
                                "counter" -> state.counterOverlayEnabled
                                "footstep" -> state.footstepBoostLevel > 0
                                "live_graph" -> state.liveGraphEnabled
                                "rgb_edge" -> state.rgbEdgeGlow
                                "net_guard" -> state.netGuardActive
                                "dnd" -> state.dndActive
                                "mika_3d" -> state.mika3DOverlayEnabled
                                "screen_vision" -> state.visionActive
                                else -> false
                            }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(chamfer(10.dp, 10.dp, 3.dp))
                                    .background(if (isActive) accent.copy(alpha = 0.20f) else RmSurfaceSoft)
                                    .border(1.dp, if (isActive) accent else RmBorderMuted, chamfer(10.dp, 10.dp, 3.dp))
                                    .clickable {
                                        SciFiSfxEngine.play(ctx, SciFiSfx.TOGGLE_CLICK)
                                        when (plugin.id) {
                                            "crosshair" -> onCycleCrosshair()
                                            "aux_line" -> onToggleAuxLine()
                                            "counter" -> onToggleCounter()
                                            "footstep" -> onCycleFootstep()
                                            "live_graph" -> onToggleLiveGraph()
                                            "rgb_edge" -> onToggleRgbEdge()
                                            "net_guard" -> onToggleNetGuard()
                                            "dnd" -> onToggleDnd()
                                            "mika_3d" -> onToggle3DMika()
                                            "screen_vision" -> onRequestVision()
                                            else -> onPointFeature(plugin.id)
                                        }
                                    }
                                    .padding(9.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(plugin.title.uppercase(), color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Black)
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        if (plugin.id == "crosshair" && state.crosshairStyle != CrosshairStyle.OFF) {
                                            Text(
                                                if (state.crosshairQuickHide) "SHOW" else "HIDE",
                                                color = Color(0xFFFBBF24),
                                                fontSize = 7.sp,
                                                fontWeight = FontWeight.Black,
                                                modifier = Modifier.clickable { onToggleCrosshairHide() }
                                            )
                                        }
                                        Text(
                                            if (isActive) "ON" else plugin.category,
                                            color = if (isActive) accent else RmTextMuted,
                                            fontSize = 7.2.sp,
                                            fontWeight = FontWeight.Black
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(16.dp)
                                                .clip(CircleShape)
                                                .background(Color.White.copy(alpha = 0.10f))
                                                .border(0.7.dp, accent.copy(alpha = 0.72f), CircleShape)
                                                .clickable { onPointFeature(plugin.id) },
                                            contentAlignment = Alignment.Center
                                        ) { Text("?", color = accent, fontSize = 8.sp, fontWeight = FontWeight.Black) }
                                    }
                                }
                                Text(plugin.description, color = Color(0xFFD1D5DB), fontSize = 7.6.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    RatingBars("STRAT", plugin.stratRating, accent)
                                    RatingBars("OP", plugin.opRating, Color(0xFF38BDF8))
                                    RatingBars("DIFFC", plugin.diffcRating, Color(0xFFF59E0B))
                                }
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun RatingBars(label: String, level: Int, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, color = RmTextMuted, fontSize = 6.2.sp, fontWeight = FontWeight.Bold)
        repeat(3) { idx ->
            Box(
                modifier = Modifier
                    .width(7.dp)
                    .height(4.dp)
                    .background(if (idx < level) color else Color.White.copy(alpha = 0.14f))
            )
        }
    }
}

@Composable
private fun WardrobeAndSfxModal(
    state: TurboUiState,
    accent: Color,
    activeOutfitId: String,
    onSelectOutfit: (String) -> Unit,
    onSelectPose: (Mika3DPose) -> Unit,
    onClose: () -> Unit
) {
    val ctx = LocalContext.current
    Box(modifier = Modifier.fillMaxSize().padding(18.dp), contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.86f)
                .fillMaxHeight(0.84f)
                .clip(chamfer(18.dp, 18.dp, 6.dp))
                .background(Color(0xF5111521))
                .border(1.4.dp, accent, chamfer(18.dp, 18.dp, 6.dp))
                .padding(12.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("MORA / MIKA 3D WARDROBE & CYBER SFX", color = accent, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                TopActionChip("CLOSE", Color(0xFFFF3B5C), false, onClose)
            }
            Text("3D OUTFITS", color = RmTextMuted, fontSize = 8.sp, fontWeight = FontWeight.Bold)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilamentModelStore.bundledOutfits.forEach { outfit ->
                    val sel = activeOutfitId == outfit.id
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(chamfer(7.dp, 7.dp, 2.dp))
                            .background(if (sel) accent.copy(alpha = 0.28f) else RmSurfaceSoft)
                            .border(1.dp, if (sel) accent else RmBorderMuted, chamfer(7.dp, 7.dp, 2.dp))
                            .clickable {
                                SciFiSfxEngine.play(ctx, SciFiSfx.HOLOGRAM_PING)
                                onSelectOutfit(outfit.id)
                            }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) { Text(outfit.label, color = Color.White, fontSize = 8.2.sp, fontWeight = FontWeight.Black) }
                }
            }
            Text("POSES", color = RmTextMuted, fontSize = 8.sp, fontWeight = FontWeight.Bold)
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Mika3DPose.entries.forEach { pose ->
                    val sel = state.mika3DPose == pose
                    Box(
                        modifier = Modifier
                            .clip(chamfer(7.dp, 7.dp, 2.dp))
                            .background(if (sel) accent.copy(alpha = 0.28f) else RmSurfaceSoft)
                            .border(1.dp, if (sel) accent else RmBorderMuted, chamfer(7.dp, 7.dp, 2.dp))
                            .clickable {
                                SciFiSfxEngine.play(ctx, SciFiSfx.MIKA_CHIME)
                                onSelectPose(pose)
                            }
                            .padding(horizontal = 10.dp, vertical = 7.dp)
                    ) { Text(pose.label.uppercase(), color = Color.White, fontSize = 8.sp, fontWeight = FontWeight.Black) }
                }
            }
            Text("NEURAL VOICE CLIPS (LIVE LIP-SYNC)", color = Color(0xFFF472B6), fontSize = 8.sp, fontWeight = FontWeight.Bold)
            listOf(
                Triple("GREET HI", "JOY", "greet"),
                Triple("HEAD PAT", "FUN", "headpat"),
                Triple("360 DANCE", "SURPRISED", "dance"),
                Triple("SHY BLUSH", "SORROW", "shy"),
                Triple("COMBAT", "ANGRY", "combat"),
                Triple("AI BRAIN", "NEUTRAL", "brain")
            ).chunked(3).forEach { rowItems ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    rowItems.forEach { (label, emo, clip) ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(chamfer(7.dp, 7.dp, 2.dp))
                                .background(Color(0x33EC4899))
                                .border(1.dp, Color(0xFFF472B6), chamfer(7.dp, 7.dp, 2.dp))
                                .clickable {
                                    MikaLiveBridge.emotionId.value = emo
                                    MikaLiveBridge.moodLabel.value = label
                                    SciFiSfxEngine.play(ctx, SciFiSfx.MIKA_CHIME)
                                    MikaLiveBridge.voiceTrigger?.invoke("Mika $label", clip)
                                }
                                .padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) { Text(label, color = Color.White, fontSize = 8.sp, fontWeight = FontWeight.Black) }
                    }
                }
            }
            Text("REDMAGIC SYNTH SFX BOARD", color = Color(0xFF38BDF8), fontSize = 8.sp, fontWeight = FontWeight.Bold)
            SciFiSfx.entries.chunked(3).forEach { rowItems ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    rowItems.forEach { sfx ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(chamfer(6.dp, 6.dp, 2.dp))
                                .background(Color(0x2838BDF8))
                                .border(0.8.dp, Color(0xFF38BDF8), chamfer(6.dp, 6.dp, 2.dp))
                                .clickable { SciFiSfxEngine.play(ctx, sfx) }
                                .padding(vertical = 6.dp, horizontal = 4.dp),
                            contentAlignment = Alignment.Center
                        ) { Text(sfx.name.replace("_", " "), color = Color.White, fontSize = 7.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactSwitchRow(label: String, checked: Boolean, accent: Color, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(chamfer(7.dp, 7.dp, 2.dp))
            .background(Color(0x661C2233))
            .padding(horizontal = 9.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = Color.White, fontSize = 8.6.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF06070B), checkedTrackColor = accent)
        )
    }
}

@Composable
private fun RedMagicChatSheet(
    state: TurboUiState,
    accent: Color,
    onSend: (String) -> Unit,
    onVoice: () -> Unit,
    onClear: () -> Unit,
    onClose: () -> Unit
) {
    var input by remember { mutableStateOf("") }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .clip(chamfer(16.dp, 16.dp, 4.dp))
            .background(Color(0xF5111521))
            .border(1.2.dp, accent, chamfer(16.dp, 16.dp, 4.dp))
            .padding(12.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text("${state.aiName.uppercase()} AI COACH • ${state.mikaPersonality.label}", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Black)
                Text("${state.aiProvider.label} • ${state.mikaModelLabel}", color = accent, fontSize = 8.sp, fontWeight = FontWeight.Bold)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("CLEAR", color = RmTextMuted, fontSize = 8.5.sp, modifier = Modifier.clickable(onClick = onClear))
                Text("✕", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Black, modifier = Modifier.clickable(onClick = onClose))
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            listOf("BGMI Sensi" to "best bgmi zero recoil sensitivity batao", "Lag Fix" to "lag kam karne ke quick tips batao", "Baith Jao" to "baith jao", "Joke" to "ek mast hinglish chutkula sunao").forEach { (lbl, p) ->
                TopActionChip(lbl, accent, false) { onSend(p) }
            }
        }
        Spacer(Modifier.height(6.dp))
        LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            items(state.chatMessages, key = { it.id }) { msg ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = if (msg.isMika) Arrangement.Start else Arrangement.End) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.86f)
                            .clip(chamfer(9.dp, 9.dp, 2.dp))
                            .background(if (msg.isMika) Color(0xFF1A2033) else accent.copy(alpha = 0.28f))
                            .border(0.8.dp, if (msg.isMika) RmBorderMuted else accent, chamfer(9.dp, 9.dp, 2.dp))
                            .padding(horizontal = 9.dp, vertical = 6.dp)
                    ) { Text(msg.text, color = Color.White, fontSize = 10.sp, lineHeight = 13.5.sp) }
                }
            }
            if (state.isMikaThinking) item { Text("${state.aiName} thinking...", color = accent, fontSize = 9.sp, fontWeight = FontWeight.Bold) }
        }
        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            TopActionChip("MIC", accent, true, onVoice)
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text("Ask strategy, voice command, or chat...", color = RmTextMuted, fontSize = 9.5.sp) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = accent, unfocusedBorderColor = RmBorderMuted, focusedTextColor = Color.White, unfocusedTextColor = Color.White),
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = { if (input.isNotBlank()) { onSend(input); input = "" } },
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color(0xFF06070B))
            ) { Text("SEND", fontSize = 9.sp, fontWeight = FontWeight.Black) }
        }
    }
}

@Composable
private fun RedMagicCenterSheet(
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .clip(chamfer(16.dp, 16.dp, 4.dp))
            .background(Color(0xF5111521))
            .border(1.2.dp, accent, chamfer(16.dp, 16.dp, 4.dp))
            .padding(12.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                listOf("THEME", "3D", "AI", "MEMORY", "PRO").forEachIndexed { idx, lbl ->
                    TopActionChip(lbl, accent, activeTab == idx) { onSelectTab(idx) }
                }
            }
            Text("✕", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Black, modifier = Modifier.clickable(onClick = onClose).padding(4.dp))
        }
        Spacer(Modifier.height(8.dp))
        Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when (activeTab) {
                0 -> {
                    Text(state.hardwareProfile.recommendation, color = Color(0xFFCBD5E1), fontSize = 8.8.sp)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        UiThemeStyle.entries.forEach { st ->
                            val sel = state.themeStyle == st
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(chamfer(7.dp, 7.dp, 2.dp))
                                    .background(if (sel) accent.copy(alpha = 0.25f) else RmSurfaceSoft)
                                    .border(1.dp, if (sel) accent else RmBorderMuted, chamfer(7.dp, 7.dp, 2.dp))
                                    .clickable { onUpdateTheme(st) }
                                    .padding(7.dp)
                            ) {
                                Text(st.title, color = Color.White, fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
                                Text(st.subtitle, color = RmTextMuted, fontSize = 7.sp)
                            }
                        }
                    }
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AccentPalette.entries.forEach { pal ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { onUpdateAccent(pal) }) {
                                Box(modifier = Modifier.size(24.dp).clip(CircleShape).background(Color(pal.primaryHex)).border(if (state.accentPalette == pal) 2.dp else 1.dp, Color.White, CircleShape))
                                Text(pal.label, color = RmTextMuted, fontSize = 7.5.sp)
                            }
                        }
                    }
                    Text("GLASS OPACITY ${(state.glassOpacity * 100).toInt()}%", color = accent, fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
                    Slider(value = state.glassOpacity, onValueChange = onUpdateGlassOpacity, valueRange = 0.45f..0.92f, colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent))
                    CompactSwitchRow("Turbine & Signal Animations", state.ambientParticles, accent, onToggleParticles)
                }
                1 -> {
                    val curApp = state.mika3DAppearance
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Mika3DPose.entries.forEach { p ->
                            TopActionChip(p.label.uppercase(), accent, state.mika3DPose == p) { onSelectPose(p) }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0xFFE2E8F0L, 0xFFF472B6L, 0xFF38BDF8L, 0xFFFF3B5CL, 0xFFA78BFAL, 0xFFFBBF24L).forEach { hex ->
                            Box(modifier = Modifier.size(24.dp).clip(CircleShape).background(Color(hex)).border(if (curApp.hairColorHex == hex) 2.dp else 1.dp, Color.White, CircleShape).clickable { onUpdate3DAppearance(curApp.copy(hairColorHex = hex)) })
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Mika3DAccessory.entries.forEach { acc ->
                            Box(modifier = Modifier.weight(1f).clip(chamfer(6.dp, 6.dp, 2.dp)).background(if (curApp.accessory == acc) accent.copy(alpha = 0.25f) else RmSurfaceSoft).clickable { onUpdate3DAppearance(curApp.copy(accessory = acc)) }.padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
                                Text(acc.label, color = Color.White, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    CompactSwitchRow("Autonomous Talk & Idle Reactions", state.autonomousTalkEnabled, accent, onToggleAutonomousTalk)
                }
                2 -> {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(value = aiName, onValueChange = { aiName = it }, label = { Text("AI Name", fontSize = 9.sp) }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = userName, onValueChange = { userName = it }, label = { Text("Your Name", fontSize = 9.sp) }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        AiProvider.entries.forEach { p -> TopActionChip(p.label, accent, provider == p) { provider = p } }
                    }
                    OutlinedTextField(value = apiKey, onValueChange = { apiKey = it }, label = { Text("API Key (${provider.keyHint})", fontSize = 8.5.sp) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    if (provider != AiProvider.GEMINI) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(value = customModel, onValueChange = { customModel = it }, label = { Text("Model", fontSize = 8.5.sp) }, singleLine = true, modifier = Modifier.weight(1f))
                            if (provider == AiProvider.CUSTOM) {
                                OutlinedTextField(value = customUrl, onValueChange = { customUrl = it }, label = { Text("Base URL", fontSize = 8.5.sp) }, singleLine = true, modifier = Modifier.weight(1f))
                            }
                        }
                    }
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        MikaPersonality.entries.forEach { p -> TopActionChip(p.label, accent, personality == p) { personality = p } }
                    }
                    CompactSwitchRow("Voice TTS Callouts", voiceOn, accent) { voiceOn = it }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(onClick = { onSaveIdentityAndAi(aiName, userName, provider, apiKey, customUrl, customModel, personality, pitch, speed, voiceOn) }, colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color(0xFF06070B)), modifier = Modifier.weight(1f)) { Text("SAVE AI", fontSize = 9.sp, fontWeight = FontWeight.Black) }
                        Button(onClick = { onSaveIdentityAndAi(aiName, userName, provider, apiKey, customUrl, customModel, personality, pitch, speed, voiceOn); onTestAi() }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF22C55E), contentColor = Color(0xFF06070B)), modifier = Modifier.weight(1f)) { Text("TEST LIVE", fontSize = 9.sp, fontWeight = FontWeight.Black) }
                    }
                }
                3 -> {
                    var memInput by remember { mutableStateOf("") }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(value = memInput, onValueChange = { memInput = it }, placeholder = { Text("Add memory fact...", fontSize = 9.sp) }, singleLine = true, modifier = Modifier.weight(1f))
                        Button(onClick = { if (memInput.isNotBlank()) { onAddMemory(memInput); memInput = "" } }, colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color(0xFF06070B))) { Text("+ ADD", fontSize = 8.5.sp, fontWeight = FontWeight.Black) }
                    }
                    state.memories.forEach { m ->
                        Row(modifier = Modifier.fillMaxWidth().clip(chamfer(6.dp, 6.dp, 2.dp)).background(RmSurfaceSoft).padding(7.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(m.text, color = Color.White, fontSize = 9.sp, modifier = Modifier.weight(1f))
                            Text("DEL", color = Color(0xFFFF3B5C), fontSize = 8.sp, fontWeight = FontWeight.Black, modifier = Modifier.clickable { onDeleteMemory(m.id) })
                        }
                    }
                    if (state.memories.isNotEmpty()) {
                        Button(onClick = onClearMemories, colors = ButtonDefaults.buttonColors(containerColor = Color(0x44FF3B5C), contentColor = Color.White), modifier = Modifier.fillMaxWidth()) { Text("CLEAR ALL", fontSize = 8.5.sp) }
                    }
                }
                else -> {
                    Text("PRO PROFILE: $selectedGameName", color = accent, fontSize = 9.5.sp, fontWeight = FontWeight.Black)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        PerformanceMode.entries.forEach { m ->
                            Box(modifier = Modifier.weight(1f).clip(chamfer(6.dp, 6.dp, 2.dp)).background(if (gpMode == m) Color(m.accentHex).copy(alpha = 0.28f) else RmSurfaceSoft).clickable { gpMode = m }.padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
                                Text(m.title, color = Color.White, fontSize = 7.6.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    Text(if (gpBright < 20f) "AUTO BRIGHTNESS: OFF" else "AUTO BRIGHTNESS: ${gpBright.toInt()}%", color = RmTextMuted, fontSize = 8.sp)
                    Slider(value = gpBright, onValueChange = { gpBright = it }, valueRange = 0f..100f, colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent))
                    CompactSwitchRow("Auto 3D Avatar", gp3D, accent) { gp3D = it }
                    CompactSwitchRow("Auto Info Graph", gpGraph, accent) { gpGraph = it }
                    CompactSwitchRow("Auto LED Edge", gpRgb, accent) { gpRgb = it }
                    CompactSwitchRow("Auto Bullet Shield (DND)", gpDnd, accent) { gpDnd = it }
                    CompactSwitchRow("Auto Net Guard VPN", gpNet, accent) { gpNet = it }
                    CompactSwitchRow("Entry Voice Hype", gpBrief, accent) { gpBrief = it }
                    OutlinedTextField(value = gpNote, onValueChange = { gpNote = it }, label = { Text("Strategy Note", fontSize = 8.5.sp) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(onClick = onPickCover, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF283044), contentColor = Color.White), modifier = Modifier.weight(1f)) { Text("COVER IMAGE", fontSize = 8.5.sp) }
                        if (state.selectedGameProfile.coverImagePath.isNotBlank()) {
                            Button(onClick = onClearCover, colors = ButtonDefaults.buttonColors(containerColor = Color(0x55FF3B5C), contentColor = Color.White)) { Text("CLEAR", fontSize = 8.5.sp) }
                        }
                    }
                    Button(
                        onClick = {
                            onSaveGameProfile(GameProfileConfig(state.selectedGamePkg, gpMode, gpCrosshair, gpFoot, if (gpBright < 20f) -1 else gpBright.toInt(), gpDnd, gpNet, gpRgb, gpGraph, gp3D, gpBrief, gpNote, state.selectedGameProfile.coverImagePath))
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color(0xFF06070B)),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("SAVE PRO PROFILE", fontSize = 9.sp, fontWeight = FontWeight.Black) }
                }
            }
        }
    }
}

@Composable
private fun RedMagicAddGameSheet(accent: Color, apps: List<Pair<String, String>>, onPick: (String) -> Unit, onClose: () -> Unit) {
    var q by remember { mutableStateOf("") }
    val filtered = remember(apps, q) { if (q.isBlank()) apps else apps.filter { it.second.contains(q, true) } }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .clip(chamfer(16.dp, 16.dp, 4.dp))
            .background(Color(0xF5111521))
            .border(1.2.dp, accent, chamfer(16.dp, 16.dp, 4.dp))
            .padding(12.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("ADD TO GAME SPACE", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Black)
            Text("✕", color = Color.White, fontSize = 12.sp, modifier = Modifier.clickable(onClick = onClose))
        }
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(value = q, onValueChange = { q = it }, placeholder = { Text("Search installed app...", fontSize = 9.5.sp) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(6.dp))
        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            items(filtered, key = { it.first }) { (pkg, lbl) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(chamfer(7.dp, 7.dp, 2.dp))
                        .background(RmSurfaceSoft)
                        .clickable { onPick(pkg) }
                        .padding(9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(lbl, color = Color.White, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Text("+ ADD", color = accent, fontSize = 8.5.sp, fontWeight = FontWeight.Black)
                }
            }
        }
    }
}

private fun currentClock(): String = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
