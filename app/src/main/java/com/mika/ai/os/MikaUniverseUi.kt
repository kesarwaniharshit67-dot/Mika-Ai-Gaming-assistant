package com.mika.ai.os

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.TrafficStats
import android.net.Uri
import android.os.Build
import android.app.WallpaperManager
import android.content.ComponentName
import android.widget.Toast
import com.mika.ai.core.character.FilamentMika3DView
import com.mika.ai.core.character.FilamentModelStore
import com.mika.ai.core.character.MikaLiveWallpaperService
import com.mika.ai.core.uipcb.HapticPattern
import com.mika.ai.core.uipcb.SciFiSfx
import com.mika.ai.core.uipcb.SciFiSfxEngine
import com.mika.ai.feature.ecosystem.MoraCareAlertsEngine
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

@Composable
fun MikaUniverseHubModal(
    state: TurboUiState,
    accent: Color,
    initialMode: String, // "HUB" or "FEATURES"
    activeOutfitId: String,
    filamentModelVersion: Int,
    onSelectOutfit: (String) -> Unit,
    capturedCameraBitmap: Bitmap?,
    cameraPermissionGranted: Boolean,
    onImportGlbModel: () -> Unit,
    onRequestCameraCapture: () -> Unit,
    onAskMikaText: (String) -> Unit,
    onSpeak: (String) -> Unit,
    onRefreshMainState: () -> Unit,
    onClose: () -> Unit
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var activeSection by remember { mutableStateOf(initialMode) } // "HUB", "FEATURES", or UniverseModule.id
    var hubSearch by remember { mutableStateOf("") }
    var hubCategory by remember { mutableStateOf("All") }
    var favs by remember { mutableStateOf(UniverseHubPrefs.getFavourites(ctx)) }
    var recent by remember { mutableStateOf(UniverseHubPrefs.getRecent(ctx)) }
    var activeModuleHelp by remember { mutableStateOf<UniverseModule?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xEE040814))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(8.dp)
    ) {
        PcbGlassPanel(
            modifier = Modifier.fillMaxSize(),
            themeStyle = state.themeStyle,
            accentColor = accent,
            glassOpacity = 0.96f,
            radiusDp = 18.dp
        ) {
            Column(modifier = Modifier.fillMaxSize().padding(10.dp)) {
                // Top Header Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (activeSection != "HUB") {
                            SmallCyberPill("← HUB", true, accent) { activeSection = "HUB" }
                        }
                        Column {
                            val titleText = when (activeSection) {
                                "HUB" -> "🌌 MIKA UNIVERSE • 13 MODULES"
                                "FEATURES" -> "📋 FEATURE INVENTORY (${FeatureInventory210.allFeatures.size}+)"
                                else -> {
                                    val m = UniverseModule.values().firstOrNull { it.id == activeSection }
                                    "${m?.icon ?: "⚡"} ${m?.title?.uppercase() ?: "MODULE"}"
                                }
                            }
                            Text(titleText, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Black, letterSpacing = 0.8.sp)
                            Text("Your AI. Your Companion. Your World. • Mika AI v1.0", color = accent, fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        SmallCyberPill("🌌 13 MODULES", activeSection == "HUB", accent) { activeSection = "HUB" }
                        SmallCyberPill("❓ ${FeatureInventory210.allFeatures.size} FEATURES", activeSection == "FEATURES", accent) { activeSection = "FEATURES" }
                        SmallCyberPill("✕ CLOSE", false, Color(0xFFFF3B5C)) { onClose() }
                    }
                }

                Spacer(Modifier.height(8.dp))

                // Active Body
                Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                    when (activeSection) {
                        "HUB" -> UniverseDirectoryView(
                            search = hubSearch,
                            onSearchChange = { hubSearch = it },
                            category = hubCategory,
                            onCategoryChange = { hubCategory = it },
                            favs = favs,
                            recent = recent,
                            accent = accent,
                            onToggleFav = { id -> favs = UniverseHubPrefs.toggleFavourite(ctx, id) },
                            onOpenModule = { m ->
                                UniverseHubPrefs.recordVisit(ctx, m.id)
                                recent = UniverseHubPrefs.getRecent(ctx)
                                activeSection = m.id
                            },
                            onShowHelp = { activeModuleHelp = it }
                        )
                        "FEATURES" -> FeatureInventoryExplorerView(
                            accent = accent,
                            aiName = state.aiName,
                            onAskLiveAi = { entry ->
                                onAskMikaText("Explain '${entry.name}' (${entry.category}) in simple Hinglish with a real gaming or daily example.")
                                Toast.makeText(ctx, "Asked ${state.aiName} for live examples! Check Chat.", Toast.LENGTH_SHORT).show()
                            }
                        )
                        UniverseModule.KNOWLEDGE.id -> MikaKnowledgeScreen(state, accent)
                        UniverseModule.HUD.id -> MikaHudScreen(state, accent)
                        UniverseModule.WIDGET_STUDIO.id -> MikaWidgetStudioScreen(state, accent, onAskMikaText)
                        UniverseModule.PERSONALITY_STUDIO.id -> MikaPersonalityStudioScreen(accent)
                        UniverseModule.OUTFIT_STUDIO.id -> MikaOutfitStudioScreen(accent, activeOutfitId, filamentModelVersion, onSelectOutfit, onImportGlbModel, onRefreshMainState)
                        UniverseModule.MEMORY_TIMELINE.id -> MikaMemoryTimelineScreen(state, accent, onRefreshMainState)
                        UniverseModule.SMART_ROUTINE.id -> MikaSmartRoutineScreen(accent, onRefreshMainState)
                        UniverseModule.FOCUS_MODE.id -> MikaFocusModeScreen(accent, onSpeak)
                        UniverseModule.COMPANION_CAMERA.id -> MikaCompanionCameraScreen(
                            state = state,
                            accent = accent,
                            capturedBitmap = capturedCameraBitmap,
                            cameraGranted = cameraPermissionGranted,
                            onRequestCapture = onRequestCameraCapture
                        )
                        UniverseModule.CLOUD_SYNC.id -> MikaCloudSyncScreen(accent, onRefreshMainState)
                        UniverseModule.MINI_MODE.id -> MikaMiniModeScreen(state, accent, onRefreshMainState)
                        UniverseModule.DEVELOPER_MODE.id -> MikaDeveloperModeScreen(state, accent, onSpeak)
                        UniverseModule.PLUGIN_SYSTEM.id -> MikaPluginSystemScreen(accent)
                        UniverseModule.MORA_SUITE.id -> MoraDailyLifeAndSfxScreen(accent)
                    }
                }
            }
        }

        // Module Help Pop-Card
        activeModuleHelp?.let { mod ->
            Box(
                modifier = Modifier.fillMaxSize().background(Color(0xB002050E)).clickable { activeModuleHelp = null },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.55f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF0A1228))
                        .border(1.2.dp, accent, RoundedCornerShape(16.dp))
                        .clickable(enabled = false) {}
                        .padding(14.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${mod.icon} ${mod.title}", color = accent, fontSize = 13.sp, fontWeight = FontWeight.Black)
                            Text("✕", color = Color.White, modifier = Modifier.clickable { activeModuleHelp = null })
                        }
                        Text("Status: ${mod.status.label} • Category: ${mod.category}", color = Color(mod.status.badgeHex), fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                        Text(mod.helpText, color = Color.White, fontSize = 11.sp, lineHeight = 15.sp)
                        Button(
                            onClick = {
                                scope.launch { onSpeak(mod.helpText) }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color(0xFF040814)),
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("🔊 Listen to ${state.aiName}", fontSize = 10.sp, fontWeight = FontWeight.Black) }
                    }
                }
            }
        }
    }
}

@Composable
private fun SmallCyberPill(text: String, active: Boolean, accent: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (active) accent.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.07f))
            .border(1.dp, if (active) accent else Color.White.copy(alpha = 0.22f), RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 4.dp)
    ) {
        Text(text, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun UniverseDirectoryView(
    search: String,
    onSearchChange: (String) -> Unit,
    category: String,
    onCategoryChange: (String) -> Unit,
    favs: Set<String>,
    recent: List<String>,
    accent: Color,
    onToggleFav: (String) -> Unit,
    onOpenModule: (UniverseModule) -> Unit,
    onShowHelp: (UniverseModule) -> Unit
) {
    val cats = listOf("All", "Favourites", "Intelligence", "Gaming", "Companion", "Personalize", "Automation", "Productivity", "System")
    val filtered = UniverseModule.values().filter { m ->
        val matchCat = when (category) {
            "All" -> true
            "Favourites" -> favs.contains(m.id)
            else -> m.category == category
        }
        val matchSearch = search.isBlank() || m.title.contains(search, true) || m.subtitle.contains(search, true) || m.category.contains(search, true)
        matchCat && matchSearch
    }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = search,
                onValueChange = onSearchChange,
                placeholder = { Text("Search 13 Mika Universe modules...", fontSize = 10.sp, color = Color(0xFF94A3B8)) },
                singleLine = true,
                modifier = Modifier.weight(0.42f).height(46.dp),
                textStyle = LocalTextStyle.current.copy(color = Color.White, fontSize = 11.sp)
            )
            Row(modifier = Modifier.weight(0.58f).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                cats.forEach { c -> SmallCyberPill(c, category == c, accent) { onCategoryChange(c) } }
            }
        }

        if (recent.isNotEmpty() && search.isBlank() && category == "All") {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                Text("🕒 Recent:", color = Color(0xFF94A3B8), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                recent.mapNotNull { id -> UniverseModule.values().firstOrNull { it.id == id } }.forEach { m ->
                    SmallCyberPill("${m.icon} ${m.title}", false, accent) { onOpenModule(m) }
                }
            }
        }

        // 3-Column Grid of Modules
        filtered.chunked(3).forEach { rowMods ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                rowMods.forEach { m ->
                    val isFav = favs.contains(m.id)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF0B142C))
                            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                            .clickable { onOpenModule(m) }
                            .padding(10.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("${m.icon} ${m.title}", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(if (isFav) "★" else "☆", color = if (isFav) Color(0xFFFACC15) else Color(0xFF64748B), fontSize = 12.sp, modifier = Modifier.clickable { onToggleFav(m.id) })
                                    Text("?", color = accent, fontSize = 11.sp, fontWeight = FontWeight.Black, modifier = Modifier.clickable { onShowHelp(m) })
                                }
                            }
                            Text(m.subtitle, color = Color(0xFFCBD5E1), fontSize = 9.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(modifier = Modifier.clip(RoundedCornerShape(4.dp)).background(Color(m.status.badgeHex).copy(alpha = 0.2f)).padding(horizontal = 5.dp, vertical = 1.dp)) {
                                    Text(m.status.label, color = Color(m.status.badgeHex), fontSize = 7.5.sp, fontWeight = FontWeight.Bold)
                                }
                                Text(m.category, color = Color(0xFF64748B), fontSize = 7.5.sp)
                            }
                        }
                    }
                }
                repeat(3 - rowMods.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

// === 204+ FEATURE INVENTORY EXPLORER ===
@Composable
private fun FeatureInventoryExplorerView(accent: Color, aiName: String, onAskLiveAi: (MasterFeatureEntry) -> Unit) {
    var search by remember { mutableStateOf("") }
    var selectedCat by remember { mutableStateOf("All") }
    var selectedStatus by remember { mutableStateOf<FeatureStatus?>(null) }
    var activeFeature by remember { mutableStateOf<MasterFeatureEntry?>(null) }

    val filtered = remember(search, selectedCat, selectedStatus) {
        FeatureInventory210.allFeatures.filter { f ->
            (selectedCat == "All" || f.category == selectedCat) &&
                (selectedStatus == null || f.status == selectedStatus) &&
                (search.isBlank() || f.name.contains(search, true) || f.whatItDoes.contains(search, true) || f.category.contains(search, true))
        }
    }

    Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(modifier = Modifier.weight(0.62f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = search, onValueChange = { search = it },
                    placeholder = { Text("Search ${FeatureInventory210.allFeatures.size} features...", fontSize = 10.sp, color = Color(0xFF94A3B8)) },
                    singleLine = true, modifier = Modifier.weight(1f).height(46.dp),
                    textStyle = LocalTextStyle.current.copy(color = Color.White, fontSize = 11.sp)
                )
                Text("${filtered.size} shown", color = accent, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
            }
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                SmallCyberPill("All Status", selectedStatus == null, accent) { selectedStatus = null }
                FeatureStatus.values().forEach { st ->
                    SmallCyberPill("${st.label} (${FeatureInventory210.countByStatus(st)})", selectedStatus == st, Color(st.badgeHex)) { selectedStatus = st }
                }
            }
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                SmallCyberPill("All 25 Categories", selectedCat == "All", accent) { selectedCat = "All" }
                FeatureInventory210.categories.forEach { c -> SmallCyberPill(c, selectedCat == c, accent) { selectedCat = c } }
            }
            Column(modifier = Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                filtered.forEach { f ->
                    val sel = activeFeature?.id == f.id
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (sel) accent.copy(alpha = 0.2f) else Color(0xFF0A1228))
                            .border(1.dp, if (sel) accent else Color.White.copy(alpha = 0.12f), RoundedCornerShape(10.dp))
                            .clickable { activeFeature = f }
                            .padding(8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("#${f.id} ${f.name}", color = Color.White, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                            Text("${f.category} • ${f.whatItDoes}", color = Color(0xFF94A3B8), fontSize = 8.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(Color(f.status.badgeHex).copy(alpha = 0.2f)).padding(horizontal = 6.dp, vertical = 2.dp)) {
                                Text(f.status.label, color = Color(f.status.badgeHex), fontSize = 8.sp, fontWeight = FontWeight.Bold)
                            }
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(accent.copy(alpha = 0.22f))
                                    .border(0.8.dp, accent, RoundedCornerShape(10.dp))
                                    .clickable { activeFeature = f },
                                contentAlignment = Alignment.Center
                            ) { Text("?", color = accent, fontSize = 9.5.sp, fontWeight = FontWeight.Black) }
                        }
                    }
                }
            }
        }

        // Right 10-Field Inspector Panel
        Box(
            modifier = Modifier
                .weight(0.38f)
                .fillMaxHeight()
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF081024))
                .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                .padding(10.dp)
        ) {
            val f = activeFeature ?: filtered.firstOrNull()
            if (f == null) {
                Text("Select any feature to inspect full details.", color = Color(0xFF94A3B8), fontSize = 10.sp)
            } else {
                Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("#${f.id} ${f.name}", color = accent, fontSize = 12.sp, fontWeight = FontWeight.Black)
                    Text("${f.category} • ${f.status.label}", color = Color(f.status.badgeHex), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    DetailLine("What it does", f.whatItDoes)
                    DetailLine("Why useful", f.whyUseful)
                    DetailLine("Where to use", f.whereToUse)
                    DetailLine("How to activate", f.howToActivate)
                    DetailLine("Example", f.practicalExample)
                    DetailLine("Permissions", f.permissions)
                    DetailLine("Compatibility", f.compatibility)
                    DetailLine("Limitations", f.limitations)
                    Spacer(Modifier.height(4.dp))
                    Button(
                        onClick = { onAskLiveAi(f) },
                        colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color(0xFF040814)),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("✨ Ask $aiName Live Examples", fontSize = 9.5.sp, fontWeight = FontWeight.Black) }
                }
            }
        }
    }
}

@Composable
private fun DetailLine(label: String, value: String) {
    Column {
        Text(label.uppercase(), color = Color(0xFF94A3B8), fontSize = 7.5.sp, fontWeight = FontWeight.Bold)
        Text(value, color = Color.White, fontSize = 9.5.sp, lineHeight = 13.sp)
    }
}

// === 24.1 MIKA KNOWLEDGE ===
@Composable
private fun MikaKnowledgeScreen(state: TurboUiState, accent: Color) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var summary by remember { mutableStateOf("") }
    var sources by remember { mutableStateOf<List<ResearchSource>>(emptyList()) }
    var saved by remember { mutableStateOf(KnowledgeEngine.getSavedArticles(ctx)) }

    Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(modifier = Modifier.weight(0.64f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = query, onValueChange = { query = it },
                    placeholder = { Text("Research any topic (e.g., Dimensity 700 vs Snapdragon 695)...", fontSize = 10.sp, color = Color(0xFF94A3B8)) },
                    singleLine = true, modifier = Modifier.weight(1f).height(48.dp),
                    textStyle = LocalTextStyle.current.copy(color = Color.White, fontSize = 11.sp)
                )
                Button(
                    onClick = {
                        if (query.isBlank() || loading) return@Button
                        loading = true
                        scope.launch {
                            val srcs = withContext(Dispatchers.IO) { KnowledgeEngine.searchLiveWeb(query) }
                            sources = srcs
                            val ctxText = srcs.joinToString("\n") { "- ${it.title}: ${it.snippet}" }
                            summary = if (srcs.isEmpty()) {
                                "No instant web sources returned. Check internet connection or rephrase your topic."
                            } else {
                                withContext(Dispatchers.IO) {
                                    MikaAiBrain.askSmartText(
                                        ctx,
                                        "Summarize these verified web findings for '$query' in clear Hinglish. Clearly separate verified facts from general advice:\n$ctxText",
                                        state.telemetry,
                                        "Mika Knowledge"
                                    ).cleanReply
                                }
                            }
                            loading = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color(0xFF040814))
                ) { Text(if (loading) "SEARCHING..." else "RESEARCH", fontSize = 10.sp, fontWeight = FontWeight.Black) }
            }

            Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (summary.isNotBlank()) {
                    Box(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xFF0B142C)).border(1.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(12.dp)).padding(10.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("✨ MIKA SYNTHESIS", color = accent, fontSize = 10.sp, fontWeight = FontWeight.Black)
                                SmallCyberPill("💾 SAVE ARTICLE", true, accent) {
                                    KnowledgeEngine.saveArticle(ctx, query, summary, sources)
                                    saved = KnowledgeEngine.getSavedArticles(ctx)
                                    Toast.makeText(ctx, "Saved to Mika Knowledge!", Toast.LENGTH_SHORT).show()
                                }
                            }
                            Text(summary, color = Color.White, fontSize = 10.5.sp, lineHeight = 15.sp)
                        }
                    }
                }
                sources.forEach { s ->
                    Box(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color(0xFF081024)).border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(10.dp))
                            .clickable { runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(s.url))) } }
                            .padding(8.dp)
                    ) {
                        Column {
                            Text("🔗 ${s.title}", color = accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Text(s.snippet, color = Color(0xFFCBD5E1), fontSize = 9.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(s.url, color = Color(0xFF64748B), fontSize = 8.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }

        // Saved Articles Rail
        Column(modifier = Modifier.weight(0.36f).fillMaxHeight().clip(RoundedCornerShape(12.dp)).background(Color(0xFF081024)).padding(8.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("📚 SAVED ARTICLES (${saved.size})", color = accent, fontSize = 10.sp, fontWeight = FontWeight.Black)
            if (saved.isEmpty()) Text("Save any researched topic to read offline.", color = Color(0xFF94A3B8), fontSize = 9.sp)
            saved.forEach { a ->
                Box(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(Color(0xFF0F1B38)).clickable { query = a.query; summary = a.summary; sources = a.sources }.padding(7.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(a.query, color = Color.White, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("✕", color = Color(0xFFFF3B5C), fontSize = 10.sp, modifier = Modifier.clickable { KnowledgeEngine.deleteArticle(ctx, a.id); saved = KnowledgeEngine.getSavedArticles(ctx) })
                    }
                }
            }
        }
    }
}

// === 24.2 MIKA HUD ===
@Composable
private fun MikaHudScreen(state: TurboUiState, accent: Color) {
    var showRam by remember { mutableStateOf(true) }
    var showTemp by remember { mutableStateOf(true) }
    var showPing by remember { mutableStateOf(true) }
    var showTraffic by remember { mutableStateOf(true) }
    var compact by remember { mutableStateOf(false) }

    val rxMb = remember(state.telemetry) { TrafficStats.getTotalRxBytes().coerceAtLeast(0L) / (1024L * 1024L) }
    val txMb = remember(state.telemetry) { TrafficStats.getTotalTxBytes().coerceAtLeast(0L) / (1024L * 1024L) }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            SmallCyberPill("RAM", showRam, accent) { showRam = !showRam }
            SmallCyberPill("Temp/Battery", showTemp, accent) { showTemp = !showTemp }
            SmallCyberPill("Ping", showPing, accent) { showPing = !showPing }
            SmallCyberPill("Traffic", showTraffic, accent) { showTraffic = !showTraffic }
            SmallCyberPill(if (compact) "Compact: ON" else "Compact: OFF", compact, accent) { compact = !compact }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (showRam) HudMetricCard("FREE RAM", "${state.telemetry.freeRamMb} MB", "Used ${state.telemetry.ramUsedPercent}%", accent, Modifier.weight(1f))
            if (showTemp) HudMetricCard("THERMAL", "${"%.1f".format(state.telemetry.batteryTempC)}°C", "Battery ${state.telemetry.batteryPct}%", if (state.telemetry.batteryTempC >= 41f) Color(0xFFFF3B5C) else Color(0xFF4ADE80), Modifier.weight(1f))
            HudMetricCard("DISPLAY HZ", "${state.telemetry.refreshRateHz} Hz", "Hardware Mode", Color(0xFF38BDF8), Modifier.weight(1f))
            if (showPing) HudMetricCard("LATENCY", "${state.telemetry.pingMs} ms", if (state.netGuardActive) "Net Guard ON" else "Direct Net", Color(0xFF2EE6D6), Modifier.weight(1f))
        }
        if (!compact) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (showTraffic) HudMetricCard("NETWORK I/O", "↓${rxMb}MB / ↑${txMb}MB", "Session Total", Color(0xFFA78BFA), Modifier.weight(1f))
                HudMetricCard("GPU LOAD %", "Unavailable", "Blocked on Non-Root Android", Color(0xFF94A3B8), Modifier.weight(1f))
                HudMetricCard("EXTERNAL GAME FPS", "Unavailable", "Requires Root/Shizuku (Honest)", Color(0xFF94A3B8), Modifier.weight(1f))
                HudMetricCard("AI & OVERLAY", if (state.hudActive) "SIDEBAR ON" else "STANDBY", state.mikaModelLabel, accent, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun HudMetricCard(title: String, value: String, sub: String, color: Color, modifier: Modifier) {
    Box(modifier = modifier.clip(RoundedCornerShape(12.dp)).background(Color(0xFF0A1228)).border(1.dp, color.copy(alpha = 0.5f), RoundedCornerShape(12.dp)).padding(10.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, color = Color(0xFF94A3B8), fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
            Text(value, color = color, fontSize = 15.sp, fontWeight = FontWeight.Black)
            Text(sub, color = Color(0xFFCBD5E1), fontSize = 8.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

// === 24.3 MIKA WIDGET STUDIO ===
@Composable
private fun MikaWidgetStudioScreen(state: TurboUiState, accent: Color, onAskMika: (String) -> Unit) {
    val ctx = LocalContext.current
    var widgets by remember { mutableStateOf(WidgetStudioStore.getWidgets(ctx)) }
    var newTitle by remember { mutableStateOf("") }
    var newType by remember { mutableStateOf("CUSTOM_TEXT") }
    var newNote by remember { mutableStateOf("") }
    var importText by remember { mutableStateOf("") }
    val types = listOf("CLOCK", "BATTERY", "GAMING_HUD", "AI_SHORTCUT", "MUSIC", "CUSTOM_TEXT")

    Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(modifier = Modifier.weight(0.58f).fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("YOUR CUSTOM WIDGETS (${widgets.size})", color = accent, fontSize = 10.sp, fontWeight = FontWeight.Black)
            widgets.forEach { w ->
                val c = Color(w.accentHex)
                Box(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xFF0A1228)).border(1.dp, c.copy(alpha = 0.6f), RoundedCornerShape(12.dp)).padding(9.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("${w.title} • [${w.type}]", color = c, fontSize = 10.5.sp, fontWeight = FontWeight.Black)
                            val livePreview = when (w.type) {
                                "CLOCK" -> SimpleDateFormat("HH:mm • dd MMM", Locale.US).format(Date())
                                "BATTERY" -> "Battery ${state.telemetry.batteryPct}% • ${"%.1f".format(state.telemetry.batteryTempC)}°C"
                                "GAMING_HUD" -> "RAM ${state.telemetry.freeRamMb}MB • ${state.telemetry.refreshRateHz}Hz • ${state.telemetry.pingMs}ms"
                                "AI_SHORTCUT" -> "Tap 'Run' to greet ${state.aiName}"
                                "MUSIC" -> "Tap 'Run' to play Gaming Phonk"
                                else -> w.customNote.ifBlank { "Custom PCB Widget" }
                            }
                            Text(livePreview, color = Color.White, fontSize = 9.5.sp)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            if (w.type == "AI_SHORTCUT" || w.type == "MUSIC") {
                                SmallCyberPill("▶", true, c) {
                                    if (w.type == "MUSIC") MikaAiBrain.launchOnlineSong(ctx, "energetic gaming phonk")
                                    else onAskMika("Give me a quick hype gaming tip!")
                                }
                            }
                            SmallCyberPill("⧉", false, accent) {
                                val copy = w.copy(id = "w_" + UUID.randomUUID().toString().take(5), title = "${w.title} Copy")
                                widgets = widgets + copy
                                WidgetStudioStore.saveWidgets(ctx, widgets)
                            }
                            SmallCyberPill("✕", false, Color(0xFFFF3B5C)) {
                                widgets = widgets.filterNot { it.id == w.id }
                                WidgetStudioStore.saveWidgets(ctx, widgets)
                            }
                        }
                    }
                }
            }
        }

        Column(modifier = Modifier.weight(0.42f).fillMaxHeight().clip(RoundedCornerShape(12.dp)).background(Color(0xFF081024)).padding(9.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("+ CREATE SAFE WIDGET", color = accent, fontSize = 10.sp, fontWeight = FontWeight.Black)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                types.forEach { t -> SmallCyberPill(t, newType == t, accent) { newType = t } }
            }
            OutlinedTextField(value = newTitle, onValueChange = { newTitle = it }, placeholder = { Text("Widget Title", fontSize = 9.5.sp) }, singleLine = true, modifier = Modifier.fillMaxWidth().height(46.dp), textStyle = LocalTextStyle.current.copy(color = Color.White, fontSize = 10.sp))
            OutlinedTextField(value = newNote, onValueChange = { newNote = it }, placeholder = { Text("Custom Note / Label", fontSize = 9.5.sp) }, singleLine = true, modifier = Modifier.fillMaxWidth().height(46.dp), textStyle = LocalTextStyle.current.copy(color = Color.White, fontSize = 10.sp))
            Button(
                onClick = {
                    val item = CustomWidgetConfig("w_" + UUID.randomUUID().toString().take(5), newTitle.ifBlank { "$newType Card" }, newType, "PCB_NEON", 0xFF00F0FF, newNote, false)
                    widgets = listOf(item) + widgets
                    WidgetStudioStore.saveWidgets(ctx, widgets)
                    newTitle = ""; newNote = ""
                },
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color(0xFF040814)),
                modifier = Modifier.fillMaxWidth()
            ) { Text("ADD WIDGET", fontSize = 10.sp, fontWeight = FontWeight.Black) }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SmallCyberPill("📋 Export JSON", true, accent) {
                    val json = WidgetStudioStore.exportJson(ctx)
                    copyToClipboard(ctx, "MikaWidgets", json)
                    Toast.makeText(ctx, "Widgets JSON copied!", Toast.LENGTH_SHORT).show()
                }
                SmallCyberPill("📥 Import JSON", false, accent) {
                    if (WidgetStudioStore.importJson(ctx, importText)) {
                        widgets = WidgetStudioStore.getWidgets(ctx)
                        Toast.makeText(ctx, "Imported widgets!", Toast.LENGTH_SHORT).show()
                    } else Toast.makeText(ctx, "Paste valid widget JSON below first.", Toast.LENGTH_SHORT).show()
                }
            }
            OutlinedTextField(value = importText, onValueChange = { importText = it }, placeholder = { Text("Paste Widget JSON to import...", fontSize = 9.sp) }, singleLine = true, modifier = Modifier.fillMaxWidth().height(44.dp), textStyle = LocalTextStyle.current.copy(color = Color.White, fontSize = 9.sp))
        }
    }
}

// === 24.4 MIKA PERSONALITY STUDIO ===
@Composable
private fun MikaPersonalityStudioScreen(accent: Color) {
    val ctx = LocalContext.current
    var cfg by remember { mutableStateOf(PersonalityStudioStore.load(ctx)) }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("PRESETS (LIVE-INJECTED INTO AI SYSTEM PROMPT)", color = accent, fontSize = 10.sp, fontWeight = FontWeight.Black)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            PersonalityStudioStore.presets.forEach { p ->
                SmallCyberPill(p.presetName, cfg.presetName == p.presetName, accent) {
                    cfg = p
                    PersonalityStudioStore.save(ctx, p)
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
                TraitSlider("Humour", cfg.humour, accent) { cfg = cfg.copy(presetName = "Custom", humour = it); PersonalityStudioStore.save(ctx, cfg) }
                TraitSlider("Playfulness", cfg.playfulness, accent) { cfg = cfg.copy(presetName = "Custom", playfulness = it); PersonalityStudioStore.save(ctx, cfg) }
                TraitSlider("Sarcasm", cfg.sarcasm, accent) { cfg = cfg.copy(presetName = "Custom", sarcasm = it); PersonalityStudioStore.save(ctx, cfg) }
                TraitSlider("Formality", cfg.formality, accent) { cfg = cfg.copy(presetName = "Custom", formality = it); PersonalityStudioStore.save(ctx, cfg) }
            }
            Column(Modifier.weight(1f)) {
                TraitSlider("Friendliness", cfg.friendliness, accent) { cfg = cfg.copy(presetName = "Custom", friendliness = it); PersonalityStudioStore.save(ctx, cfg) }
                TraitSlider("Proactivity", cfg.proactivity, accent) { cfg = cfg.copy(presetName = "Custom", proactivity = it); PersonalityStudioStore.save(ctx, cfg) }
                TraitSlider("Reaction Intensity", cfg.reactionIntensity, accent) { cfg = cfg.copy(presetName = "Custom", reactionIntensity = it); PersonalityStudioStore.save(ctx, cfg) }
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Lang:", color = Color(0xFF94A3B8), fontSize = 9.sp)
                    listOf("Hinglish", "Hindi", "English").forEach { l ->
                        SmallCyberPill(l, cfg.language == l, accent) { cfg = cfg.copy(language = l); PersonalityStudioStore.save(ctx, cfg) }
                    }
                }
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Length:", color = Color(0xFF94A3B8), fontSize = 9.sp)
                    listOf("Concise", "Balanced", "Detailed").forEach { l ->
                        SmallCyberPill(l, cfg.responseLength == l, accent) { cfg = cfg.copy(responseLength = l); PersonalityStudioStore.save(ctx, cfg) }
                    }
                }
            }
        }
    }
}

@Composable
private fun TraitSlider(label: String, value: Float, accent: Color, onChange: (Float) -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = Color.White, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
            Text("${(value * 100).toInt()}%", color = accent, fontSize = 9.sp, fontWeight = FontWeight.Bold)
        }
        Slider(value = value, onValueChange = onChange, valueRange = 0f..1f, modifier = Modifier.height(28.dp))
    }
}

// === 24.5 MIKA OUTFIT STUDIO ===
@Composable
private fun MikaOutfitStudioScreen(accent: Color, activeOutfitId: String, filamentModelVersion: Int, onSelectOutfit: (String) -> Unit, onImportGlbModel: () -> Unit, onRefresh: () -> Unit) {
    val ctx = LocalContext.current
    var cfg by remember { mutableStateOf(OutfitStudioStore.load(ctx)) }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("3D FILAMENT / VRM & OUTFIT STUDIO", color = accent, fontSize = 10.sp, fontWeight = FontWeight.Black)
                SmallCyberPill("IMPORT .GLB / .VRM", true, Color(0xFF00F0FF)) { onImportGlbModel() }
                if (FilamentModelStore.hasCustomModel(ctx)) {
                    SmallCyberPill("RESET RIG", false, Color(0xFFFF3B5C)) {
                        FilamentModelStore.clearCustomModel(ctx)
                        onSelectOutfit("casual")
                        onRefresh()
                    }
                }
            }
            SmallCyberPill("🎲 RANDOMIZE LOOK", true, accent) {
                cfg = OutfitStudioConfig(
                    hairstyle = OutfitStudioStore.hairstyles.random(),
                    hairColorHex = OutfitStudioStore.hairColors.random().second,
                    eyeColorHex = OutfitStudioStore.eyeColors.random().second,
                    outfitStyle = OutfitStudioStore.outfits.random(),
                    accessory = OutfitStudioStore.accessories.random(),
                    scaleFactor = 1.0f
                )
                OutfitStudioStore.save(ctx, cfg)
                onRefresh()
                Toast.makeText(ctx, "Applied random look: ${cfg.outfitStyle} + ${cfg.hairstyle}!", Toast.LENGTH_SHORT).show()
            }
        }
        Text("HAIRSTYLE", color = Color(0xFF94A3B8), fontSize = 9.sp, fontWeight = FontWeight.Bold)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            OutfitStudioStore.hairstyles.forEach { h -> SmallCyberPill(h, cfg.hairstyle == h, accent) { cfg = cfg.copy(hairstyle = h); OutfitStudioStore.save(ctx, cfg); onRefresh() } }
        }
        Text("HAIR COLOR", color = Color(0xFF94A3B8), fontSize = 9.sp, fontWeight = FontWeight.Bold)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            OutfitStudioStore.hairColors.forEach { (name, hex) -> SmallCyberPill(name, cfg.hairColorHex == hex, Color(hex)) { cfg = cfg.copy(hairColorHex = hex); OutfitStudioStore.save(ctx, cfg); onRefresh() } }
        }
        Text("EYE COLOR", color = Color(0xFF94A3B8), fontSize = 9.sp, fontWeight = FontWeight.Bold)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            OutfitStudioStore.eyeColors.forEach { (name, hex) -> SmallCyberPill(name, cfg.eyeColorHex == hex, Color(hex)) { cfg = cfg.copy(eyeColorHex = hex); OutfitStudioStore.save(ctx, cfg); onRefresh() } }
        }
        Text("OUTFIT COLLECTION", color = Color(0xFF94A3B8), fontSize = 9.sp, fontWeight = FontWeight.Bold)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            OutfitStudioStore.outfits.forEach { o -> SmallCyberPill(o, cfg.outfitStyle == o, accent) { cfg = cfg.copy(outfitStyle = o); OutfitStudioStore.save(ctx, cfg); onRefresh() } }
        }
        Text("ACCESSORIES", color = Color(0xFF94A3B8), fontSize = 9.sp, fontWeight = FontWeight.Bold)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            OutfitStudioStore.accessories.forEach { a -> SmallCyberPill(a, cfg.accessory == a, accent) { cfg = cfg.copy(accessory = a); OutfitStudioStore.save(ctx, cfg); onRefresh() } }
        }
        Text("BUILT-IN 3D ANIME OUTFITS (FILAMENT 1.57.1)", color = Color(0xFF94A3B8), fontSize = 9.sp, fontWeight = FontWeight.Bold)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            FilamentModelStore.bundledOutfits.forEach { outfit ->
                SmallCyberPill(outfit.label, activeOutfitId == outfit.id, accent) {
                    onSelectOutfit(outfit.id)
                    onRefresh()
                }
            }
            if (FilamentModelStore.hasCustomModel(ctx)) {
                SmallCyberPill("CUSTOM .GLB", activeOutfitId == FilamentModelStore.CUSTOM_OUTFIT_ID, Color(0xFF00F0FF)) {
                    onSelectOutfit(FilamentModelStore.CUSTOM_OUTFIT_ID)
                    onRefresh()
                }
            }
        }
        Box(modifier = Modifier.fillMaxWidth().height(190.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFF050A18)).border(1.2.dp, accent, RoundedCornerShape(14.dp))) {
            FilamentMika3DView(
                outfitId = activeOutfitId,
                poseId = "WAVE",
                modelVersion = filamentModelVersion,
                modifier = Modifier.fillMaxSize()
            )
        }
        Text("Active Look: ${cfg.hairstyle} • ${cfg.outfitStyle} • ${cfg.accessory}", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
    }
}

// === 24.6 MIKA MEMORY TIMELINE ===
@Composable
private fun MikaMemoryTimelineScreen(state: TurboUiState, accent: Color, onRefresh: () -> Unit) {
    val ctx = LocalContext.current
    var memories by remember { mutableStateOf(MikaMemoryStore.getMemories(ctx)) }
    var search by remember { mutableStateOf("") }
    var newFact by remember { mutableStateOf("") }
    var conflictMsg by remember { mutableStateOf("") }

    val filtered = memories.filter { search.isBlank() || it.text.contains(search, true) }

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(value = search, onValueChange = { search = it }, placeholder = { Text("Search timeline...", fontSize = 9.5.sp) }, singleLine = true, modifier = Modifier.weight(0.4f).height(46.dp), textStyle = LocalTextStyle.current.copy(color = Color.White, fontSize = 10.sp))
            OutlinedTextField(value = newFact, onValueChange = { newFact = it }, placeholder = { Text("Add new memory fact...", fontSize = 9.5.sp) }, singleLine = true, modifier = Modifier.weight(0.4f).height(46.dp), textStyle = LocalTextStyle.current.copy(color = Color.White, fontSize = 10.sp))
            SmallCyberPill("+ ADD", true, accent) {
                if (newFact.isNotBlank()) {
                    MikaMemoryStore.addMemory(ctx, newFact)
                    newFact = ""
                    memories = MikaMemoryStore.getMemories(ctx)
                    onRefresh()
                }
            }
            SmallCyberPill("🔍 SCAN", false, accent) {
                val dupes = memories.groupBy { it.text.lowercase().take(18) }.filter { it.value.size > 1 }.size
                conflictMsg = if (dupes == 0) "Clean! Zero duplicate memories found." else "Found $dupes similar memory clusters."
            }
            SmallCyberPill("📋 EXPORT", false, accent) {
                val json = CloudSyncManager.buildSyncBundle(ctx, includeMemory = true, includeWidgets = false, includeRoutines = false)
                copyToClipboard(ctx, "MikaMemories", json)
                Toast.makeText(ctx, "Memory timeline JSON copied!", Toast.LENGTH_SHORT).show()
            }
        }
        if (conflictMsg.isNotBlank()) Text(conflictMsg, color = accent, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
        Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            if (filtered.isEmpty()) Text("No saved memories yet. Chat with ${state.aiName} or add one above!", color = Color(0xFF94A3B8), fontSize = 10.sp)
            filtered.forEach { m ->
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color(0xFF0A1228)).border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(10.dp)).padding(8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("MEMORY • ${SimpleDateFormat("dd MMM HH:mm", Locale.US).format(Date(m.createdAt))}", color = accent, fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
                        Text(m.text, color = Color.White, fontSize = 10.sp)
                    }
                    SmallCyberPill("DELETE", false, Color(0xFFFF3B5C)) {
                        MikaMemoryStore.deleteMemory(ctx, m.id)
                        memories = MikaMemoryStore.getMemories(ctx)
                        onRefresh()
                    }
                }
            }
        }
    }
}

// === 24.7 MIKA SMART ROUTINE ===
@Composable
private fun MikaSmartRoutineScreen(accent: Color, onRefresh: () -> Unit) {
    val ctx = LocalContext.current
    var rules by remember { mutableStateOf(SmartRoutineEngine.getRules(ctx)) }
    var history by remember { mutableStateOf(SmartRoutineEngine.getHistory(ctx)) }
    var newName by remember { mutableStateOf("") }
    var newTrigger by remember { mutableStateOf("Battery < 25%") }
    var newAction by remember { mutableStateOf("Enable Mini Mode") }

    Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(modifier = Modifier.weight(0.62f).fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("IF / THEN AUTOMATION RULES (${rules.size})", color = accent, fontSize = 10.sp, fontWeight = FontWeight.Black)
            rules.forEach { r ->
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color(0xFF0A1228)).border(1.dp, if (r.enabled) accent.copy(alpha = 0.5f) else Color.White.copy(alpha = 0.1f), RoundedCornerShape(10.dp)).padding(8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(r.name, color = Color.White, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                        Text("IF ${r.trigger}  →  THEN ${r.action}", color = accent, fontSize = 9.sp)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        SmallCyberPill("▶ RUN", true, accent) {
                            if (r.action.contains("Mini", true)) MiniModeManager.setMiniModeEnabled(ctx, true)
                            SmartRoutineEngine.logExecution(ctx, "Ran '${r.name}': ${r.action}")
                            history = SmartRoutineEngine.getHistory(ctx)
                            onRefresh()
                            Toast.makeText(ctx, "Executed: ${r.name}", Toast.LENGTH_SHORT).show()
                        }
                        SmallCyberPill(if (r.enabled) "ON" else "OFF", r.enabled, accent) {
                            rules = rules.map { if (it.id == r.id) it.copy(enabled = !it.enabled) else it }
                            SmartRoutineEngine.saveRules(ctx, rules)
                        }
                    }
                }
            }
        }
        Column(modifier = Modifier.weight(0.38f).fillMaxHeight().clip(RoundedCornerShape(12.dp)).background(Color(0xFF081024)).padding(8.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("+ NEW ROUTINE", color = accent, fontSize = 9.5.sp, fontWeight = FontWeight.Black)
            OutlinedTextField(value = newName, onValueChange = { newName = it }, placeholder = { Text("Rule Name", fontSize = 9.sp) }, singleLine = true, modifier = Modifier.fillMaxWidth().height(44.dp), textStyle = LocalTextStyle.current.copy(color = Color.White, fontSize = 9.5.sp))
            OutlinedTextField(value = newTrigger, onValueChange = { newTrigger = it }, placeholder = { Text("IF Trigger", fontSize = 9.sp) }, singleLine = true, modifier = Modifier.fillMaxWidth().height(44.dp), textStyle = LocalTextStyle.current.copy(color = Color.White, fontSize = 9.5.sp))
            OutlinedTextField(value = newAction, onValueChange = { newAction = it }, placeholder = { Text("THEN Action", fontSize = 9.sp) }, singleLine = true, modifier = Modifier.fillMaxWidth().height(44.dp), textStyle = LocalTextStyle.current.copy(color = Color.White, fontSize = 9.5.sp))
            Button(
                onClick = {
                    val rule = SmartRoutineRule("r_" + UUID.randomUUID().toString().take(5), newName.ifBlank { "Custom Rule" }, newTrigger, newAction, true, "Ready")
                    rules = listOf(rule) + rules
                    SmartRoutineEngine.saveRules(ctx, rules)
                    newName = ""
                },
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color(0xFF040814)),
                modifier = Modifier.fillMaxWidth()
            ) { Text("SAVE RULE", fontSize = 9.5.sp, fontWeight = FontWeight.Black) }
            Spacer(Modifier.height(4.dp))
            Text("HISTORY LOG", color = Color(0xFF94A3B8), fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
            history.take(8).forEach { h -> Text(h, color = Color(0xFFCBD5E1), fontSize = 8.5.sp) }
        }
    }
}

// === 24.8 MIKA FOCUS MODE ===
@Composable
private fun MikaFocusModeScreen(accent: Color, onSpeak: (String) -> Unit) {
    val ctx = LocalContext.current
    var profiles by remember { mutableStateOf(FocusModeStore.getProfiles(ctx)) }
    var activeId by remember { mutableStateOf(FocusModeStore.getActiveId(ctx)) }
    val active = profiles.firstOrNull { it.id == activeId } ?: profiles.first()
    var remainingSec by remember(active.id) { mutableStateOf(active.durationMinutes * 60) }
    var running by remember { mutableStateOf(false) }
    var sessions by remember { mutableStateOf(FocusModeStore.getCompletedSessions(ctx)) }
    var note by remember(active.id) { mutableStateOf(active.quickNote) }

    LaunchedEffect(running, remainingSec) {
        if (running && remainingSec > 0) {
            delay(1000L)
            remainingSec -= 1
            if (remainingSec == 0) {
                running = false
                FocusModeStore.incrementSessions(ctx)
                sessions = FocusModeStore.getCompletedSessions(ctx)
                onSpeak("${active.name} session complete! Great focus!")
            }
        }
    }

    Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(modifier = Modifier.weight(0.5f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                profiles.forEach { p ->
                    SmallCyberPill(p.name, p.id == activeId, accent) {
                        activeId = p.id; FocusModeStore.setActiveId(ctx, p.id); running = false
                    }
                }
            }
            Box(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color(0xFF0A1228)).border(1.dp, accent, RoundedCornerShape(14.dp)).padding(14.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(active.name.uppercase(), color = accent, fontSize = 11.sp, fontWeight = FontWeight.Black)
                    Text("%02d:%02d".format(remainingSec / 60, remainingSec % 60), color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Black)
                    Text("Personality: ${active.personalityPreset} • Quiet: ${if (active.quietCompanion) "ON" else "OFF"} • Completed: $sessions", color = Color(0xFFCBD5E1), fontSize = 9.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { running = !running }, colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color(0xFF040814))) {
                            Text(if (running) "PAUSE" else "START FOCUS", fontSize = 10.sp, fontWeight = FontWeight.Black)
                        }
                        SmallCyberPill("RESET", false, accent) { running = false; remainingSec = active.durationMinutes * 60 }
                    }
                }
            }
        }
        Column(modifier = Modifier.weight(0.5f).fillMaxHeight().clip(RoundedCornerShape(12.dp)).background(Color(0xFF081024)).padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("QUICK NOTES (${active.name})", color = accent, fontSize = 10.sp, fontWeight = FontWeight.Black)
            OutlinedTextField(value = note, onValueChange = { note = it }, modifier = Modifier.fillMaxWidth().weight(1f), textStyle = LocalTextStyle.current.copy(color = Color.White, fontSize = 10.5.sp))
            Button(
                onClick = {
                    profiles = profiles.map { if (it.id == active.id) it.copy(quickNote = note) else it }
                    FocusModeStore.saveProfiles(ctx, profiles)
                    Toast.makeText(ctx, "Focus notes saved!", Toast.LENGTH_SHORT).show()
                },
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color(0xFF040814)),
                modifier = Modifier.fillMaxWidth()
            ) { Text("SAVE NOTES", fontSize = 10.sp, fontWeight = FontWeight.Black) }
        }
    }
}

// === 24.9 MIKA COMPANION CAMERA ===
@Composable
private fun MikaCompanionCameraScreen(
    state: TurboUiState,
    accent: Color,
    capturedBitmap: Bitmap?,
    cameraGranted: Boolean,
    onRequestCapture: () -> Unit
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var question by remember { mutableStateOf("Mika, ye kya hai? Short Hinglish mein explain karo.") }
    var answer by remember { mutableStateOf("") }
    var analyzing by remember { mutableStateOf(false) }

    Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(modifier = Modifier.weight(0.45f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.clip(RoundedCornerShape(50)).background(if (cameraGranted) Color(0x334ADE80) else Color(0x33FACC15)).padding(horizontal = 8.dp, vertical = 3.dp)) {
                    Text(if (cameraGranted) "● CAMERA READY (EXPLICIT)" else "● CAMERA PERMISSION NEEDED", color = if (cameraGranted) Color(0xFF4ADE80) else Color(0xFFFACC15), fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
                }
                SmallCyberPill("📷 CAPTURE", true, accent) { onRequestCapture() }
            }
            Box(modifier = Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(12.dp)).background(Color(0xFF081024)).border(1.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                if (capturedBitmap != null) {
                    Image(bitmap = capturedBitmap.asImageBitmap(), contentDescription = "Captured preview", modifier = Modifier.fillMaxSize())
                } else {
                    Text("No image captured.\nTap '📷 CAPTURE' to take a photo.\nZero background recording.", color = Color(0xFF94A3B8), fontSize = 10.sp)
                }
            }
        }
        Column(modifier = Modifier.weight(0.55f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                SmallCyberPill("Ye kya hai?", false, accent) { question = "Mika, ye kya hai? Simple Hinglish mein batao." }
                SmallCyberPill("OCR / Read Text", false, accent) { question = "Is image mein likha hua text accurately read aur translate karo." }
                SmallCyberPill("Explain Study Problem", false, accent) { question = "Is photo mein dikh rahe question/diagram ko step-by-step samjhao." }
            }
            OutlinedTextField(value = question, onValueChange = { question = it }, modifier = Modifier.fillMaxWidth().height(54.dp), textStyle = LocalTextStyle.current.copy(color = Color.White, fontSize = 10.5.sp))
            Button(
                onClick = {
                    val bmp = capturedBitmap
                    if (bmp == null) { Toast.makeText(ctx, "Pehle 📷 CAPTURE se photo lo!", Toast.LENGTH_SHORT).show(); return@Button }
                    analyzing = true
                    scope.launch {
                        answer = withContext(Dispatchers.IO) {
                            MikaAiBrain.analyzeCameraPhoto(ctx, bmp, question)
                        }
                        analyzing = false
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color(0xFF040814)),
                modifier = Modifier.fillMaxWidth()
            ) { Text(if (analyzing) "ANALYZING WITH AI VISION..." else "✨ ASK ${state.aiName.uppercase()} VISION", fontSize = 10.sp, fontWeight = FontWeight.Black) }
            Box(modifier = Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(12.dp)).background(Color(0xFF0A1228)).padding(10.dp).verticalScroll(rememberScrollState())) {
                Text(answer.ifBlank { "AI Vision answer will appear here. Note: Direct Vision uses your configured Gemini API key." }, color = Color.White, fontSize = 10.5.sp, lineHeight = 15.sp)
            }
        }
    }
}

// === 24.10 MIKA CLOUD SYNC ===
@Composable
private fun MikaCloudSyncScreen(accent: Color, onRefresh: () -> Unit) {
    val ctx = LocalContext.current
    var endpoint by remember { mutableStateOf(CloudSyncManager.getEndpoint(ctx)) }
    var policy by remember { mutableStateOf(CloudSyncManager.getConflictPolicy(ctx)) }
    var lastSync by remember { mutableStateOf(CloudSyncManager.getLastSync(ctx)) }
    var bundleBox by remember { mutableStateOf("") }
    var statusMsg by remember { mutableStateOf("Security Guarantee: Plaintext API keys are NEVER included in sync bundles.") }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Text("LAST SYNC: $lastSync • CONFLICT POLICY: $policy", color = accent, fontSize = 10.sp, fontWeight = FontWeight.Black)
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            listOf("Merge Memories", "Local Wins", "Cloud Wins").forEach { p ->
                SmallCyberPill(p, policy == p, accent) { policy = p; CloudSyncManager.setConflictPolicy(ctx, p) }
            }
        }
        OutlinedTextField(value = endpoint, onValueChange = { endpoint = it; CloudSyncManager.setEndpoint(ctx, it) }, placeholder = { Text("Optional Custom HTTPS Sync Endpoint URL...", fontSize = 9.5.sp) }, singleLine = true, modifier = Modifier.fillMaxWidth().height(46.dp), textStyle = LocalTextStyle.current.copy(color = Color.White, fontSize = 10.sp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    bundleBox = CloudSyncManager.buildSyncBundle(ctx)
                    copyToClipboard(ctx, "MikaSyncBundle", bundleBox)
                    lastSync = CloudSyncManager.getLastSync(ctx)
                    statusMsg = "Exported & copied portable JSON sync bundle (Zero API keys)."
                },
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color(0xFF040814))
            ) { Text("☁️ EXPORT SYNC BUNDLE", fontSize = 10.sp, fontWeight = FontWeight.Black) }
            Button(
                onClick = {
                    statusMsg = CloudSyncManager.importSyncBundle(ctx, bundleBox)
                    lastSync = CloudSyncManager.getLastSync(ctx)
                    onRefresh()
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E293B), contentColor = Color.White)
            ) { Text("📥 IMPORT BUNDLE", fontSize = 10.sp, fontWeight = FontWeight.Black) }
        }
        Text(statusMsg, color = Color(0xFF4ADE80), fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
        OutlinedTextField(value = bundleBox, onValueChange = { bundleBox = it }, placeholder = { Text("Sync JSON bundle preview / paste here to restore...", fontSize = 9.sp) }, modifier = Modifier.fillMaxWidth().height(110.dp), textStyle = LocalTextStyle.current.copy(color = Color(0xFFCBD5E1), fontSize = 9.sp))
    }
}

// === 24.11 MIKA MINI MODE ===
@Composable
private fun MikaMiniModeScreen(state: TurboUiState, accent: Color, onRefresh: () -> Unit) {
    val ctx = LocalContext.current
    var miniOn by remember { mutableStateOf(MiniModeManager.isMiniModeEnabled(ctx)) }
    var renderTier by remember { mutableStateOf(MiniModeManager.getRenderTier(ctx)) }
    var batteryMode by remember { mutableStateOf(MiniModeManager.getBatteryMode(ctx)) }
    var autoSwitch by remember { mutableStateOf(MiniModeManager.isAutoSwitchEnabled(ctx)) }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text("MIKA MINI MODE (ENTRY-LEVEL 4GB RAM SAVER)", color = accent, fontSize = 11.sp, fontWeight = FontWeight.Black)
                Text("Detected Hardware: ${state.hardwareProfile.socLabel} • ${state.hardwareProfile.totalRamGb}GB RAM (${state.hardwareProfile.tierLabel})", color = Color(0xFFCBD5E1), fontSize = 9.5.sp)
            }
            Switch(checked = miniOn, onCheckedChange = { miniOn = it; MiniModeManager.setMiniModeEnabled(ctx, it); onRefresh() })
        }
        Text("RENDERING QUALITY MODE", color = Color(0xFF94A3B8), fontSize = 9.sp, fontWeight = FontWeight.Bold)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            RenderTier.values().forEach { t ->
                SmallCyberPill("${t.label} (${t.desc})", renderTier == t, accent) { renderTier = t; MiniModeManager.setRenderTier(ctx, t); onRefresh() }
            }
        }
        Text("BATTERY & POLLING MODE", color = Color(0xFF94A3B8), fontSize = 9.sp, fontWeight = FontWeight.Bold)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            BatteryMode.values().forEach { b ->
                SmallCyberPill("${b.label} (${b.pollMs / 1000}s)", batteryMode == b, accent) { batteryMode = b; MiniModeManager.setBatteryMode(ctx, b) }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Switch(checked = autoSwitch, onCheckedChange = { autoSwitch = it; MiniModeManager.setAutoSwitchEnabled(ctx, it) })
            Text("Auto-recommend Mini Mode on low RAM (<700MB) or heat (>42°C)", color = Color.White, fontSize = 10.sp)
        }
    }
}

// === 24.12 MIKA DEVELOPER MODE ===
@Composable
private fun MikaDeveloperModeScreen(state: TurboUiState, accent: Color, onSpeak: (String) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var logs by remember { mutableStateOf(DeveloperDiagnostics.getLogs()) }
    var testResult by remember { mutableStateOf("") }
    val perms = remember { SecurityManager.auditPermissions(ctx) }

    Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(modifier = Modifier.weight(0.46f).fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("SUBSYSTEM SELF-TESTS", color = accent, fontSize = 10.sp, fontWeight = FontWeight.Black)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                SmallCyberPill("Test AI", true, accent) {
                    testResult = "Testing ${PrefsStore.getAiProvider(ctx).label}..."
                    scope.launch {
                        testResult = withContext(Dispatchers.IO) { MikaAiBrain.testConnection(ctx) }
                        logs = DeveloperDiagnostics.getLogs()
                    }
                }
                SmallCyberPill("Test Voice", false, accent) {
                    onSpeak("Mika Developer Mode voice test OK!")
                    DeveloperDiagnostics.log("VOICE", "TTS self-test triggered")
                    logs = DeveloperDiagnostics.getLogs()
                    testResult = "Voice TTS test triggered."
                }
                SmallCyberPill("Test Memory", false, accent) {
                    val c = MikaMemoryStore.getMemories(ctx).size
                    DeveloperDiagnostics.log("MEMORY", "Memory store healthy ($c items)")
                    logs = DeveloperDiagnostics.getLogs()
                    testResult = "Memory healthy ($c items)."
                }
                SmallCyberPill("📋 Export Redacted", false, Color(0xFF4ADE80)) {
                    val rep = DeveloperDiagnostics.exportRedactedReport(ctx, state.hardwareProfile)
                    copyToClipboard(ctx, "MikaDiagReport", rep)
                    Toast.makeText(ctx, "Redacted diagnostics copied (zero API keys)!", Toast.LENGTH_SHORT).show()
                }
            }
            if (testResult.isNotBlank()) Text(testResult, color = Color(0xFF4ADE80), fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
            Text("HARDWARE: ${Build.MANUFACTURER} ${Build.MODEL} • ${state.hardwareProfile.socLabel} • ABI ${Build.SUPPORTED_ABIS.firstOrNull()} • Est Tokens: ${DeveloperDiagnostics.estimatedTokens}", color = Color(0xFFCBD5E1), fontSize = 8.5.sp)
            Text("PERMISSION AUDIT", color = accent, fontSize = 9.5.sp, fontWeight = FontWeight.Black)
            perms.forEach { p ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(p.name, color = Color.White, fontSize = 9.sp)
                    Text(if (p.granted) "GRANTED" else "MISSING", color = if (p.granted) Color(0xFF4ADE80) else Color(0xFFFACC15), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        Column(modifier = Modifier.weight(0.54f).fillMaxHeight().clip(RoundedCornerShape(12.dp)).background(Color(0xFF081024)).padding(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("REDACTED LIVE LOGS (${logs.size})", color = accent, fontSize = 9.5.sp, fontWeight = FontWeight.Black)
                SmallCyberPill("CLEAR", false, Color(0xFFFF3B5C)) { DeveloperDiagnostics.clearLogs(); logs = emptyList() }
            }
            Spacer(Modifier.height(4.dp))
            Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                if (logs.isEmpty()) Text("No diagnostic logs yet. Run Test AI or chat with Mika.", color = Color(0xFF94A3B8), fontSize = 9.sp)
                logs.forEach { l ->
                    Text("[${l.time}] [${l.tag}] ${l.message} (${l.latencyMs}ms)", color = if (l.isError) Color(0xFFFF3B5C) else Color(0xFFCBD5E1), fontSize = 8.5.sp)
                }
            }
        }
    }
}

// === 24.13 MIKA PLUGIN SYSTEM ===
@Composable
private fun MikaPluginSystemScreen(accent: Color) {
    val ctx = LocalContext.current
    var plugins by remember { mutableStateOf(PluginRegistry.getPlugins(ctx)) }
    var manifestJson by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf("Sandboxed declarative plugins only — zero arbitrary executable code.") }

    Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(modifier = Modifier.weight(0.62f).fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("INSTALLED SANDBOXED PLUGINS (${plugins.size})", color = accent, fontSize = 10.sp, fontWeight = FontWeight.Black)
            plugins.forEach { p ->
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color(0xFF0A1228)).border(1.dp, if (p.enabled) accent.copy(alpha = 0.5f) else Color.White.copy(alpha = 0.1f), RoundedCornerShape(10.dp)).padding(8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("${p.name} v${p.version} • ${p.category}", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Text("${p.description} [Scope: ${p.permissionScope}]", color = Color(0xFF94A3B8), fontSize = 8.5.sp)
                    }
                    SmallCyberPill(if (p.enabled) "ACTIVE" else "DISABLED", p.enabled, accent) {
                        plugins = plugins.map { if (it.id == p.id) it.copy(enabled = !it.enabled) else it }
                        PluginRegistry.savePlugins(ctx, plugins)
                    }
                }
            }
        }
        Column(modifier = Modifier.weight(0.38f).fillMaxHeight().clip(RoundedCornerShape(12.dp)).background(Color(0xFF081024)).padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("IMPORT PLUGIN MANIFEST (JSON)", color = accent, fontSize = 9.5.sp, fontWeight = FontWeight.Black)
            Text(msg, color = Color(0xFF4ADE80), fontSize = 8.5.sp)
            OutlinedTextField(
                value = manifestJson, onValueChange = { manifestJson = it },
                placeholder = { Text("{\"name\":\"My Plugin\",\"category\":\"Gaming Tools\",\"description\":\"...\"}", fontSize = 8.5.sp) },
                modifier = Modifier.fillMaxWidth().weight(1f),
                textStyle = LocalTextStyle.current.copy(color = Color.White, fontSize = 9.sp)
            )
            Button(
                onClick = {
                    msg = PluginRegistry.installFromJson(ctx, manifestJson)
                    plugins = PluginRegistry.getPlugins(ctx)
                    manifestJson = ""
                },
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color(0xFF040814)),
                modifier = Modifier.fillMaxWidth()
            ) { Text("INSTALL MANIFEST", fontSize = 9.5.sp, fontWeight = FontWeight.Black) }
        }
    }
}

private fun copyToClipboard(ctx: Context, label: String, text: String) {
    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
}

// === SECTION 12 & 13: MORA DAILY LIFE SUITE + SCI-FI SFX & HAPTICS MIXER ===
@Composable
private fun MoraDailyLifeAndSfxScreen(accent: Color) {
    val ctx = LocalContext.current
    var care by remember { mutableStateOf(MoraCareAlertsEngine.load(ctx)) }
    var sfxOn by remember { mutableStateOf(SciFiSfxEngine.enabled) }
    var hapticsOn by remember { mutableStateOf(SciFiSfxEngine.hapticsEnabled) }
    var sfxVol by remember { mutableStateOf(SciFiSfxEngine.volume) }

    Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(modifier = Modifier.weight(0.52f).fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text("✨ MORA DAILY LIFE & IMMERSION SUITE", color = accent, fontSize = 10.5.sp, fontWeight = FontWeight.Black)
            Button(
                onClick = {
                    SciFiSfxEngine.play(ctx, SciFiSfx.HOLOGRAM_PING, HapticPattern.TICK)
                    val i = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).apply {
                        putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, ComponentName(ctx, MikaLiveWallpaperService::class.java))
                    }
                    runCatching { ctx.startActivity(i) }.onFailure { Toast.makeText(ctx, "Live Wallpaper picker unavailable on this launcher.", Toast.LENGTH_SHORT).show() }
                },
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color(0xFF040814)),
                modifier = Modifier.fillMaxWidth()
            ) { Text("🖼️ SET MIKA 3D LIVE WALLPAPER", fontSize = 10.sp, fontWeight = FontWeight.Black) }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Button(
                    onClick = { ctx.startActivity(Intent(ctx, EnergyChargingPodActivity::class.java)) },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E293B), contentColor = Color.White),
                    modifier = Modifier.weight(1f)
                ) { Text("⚡ PREVIEW CHARGING POD", fontSize = 9.sp, fontWeight = FontWeight.Bold) }
                Button(
                    onClick = { ctx.startActivity(Intent(ctx, MikaAwakeningAlarmActivity::class.java)) },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E293B), contentColor = Color.White),
                    modifier = Modifier.weight(1f)
                ) { Text("⏰ PREVIEW 3D ALARM", fontSize = 9.sp, fontWeight = FontWeight.Bold) }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Auto-Launch Energy Pod on Plug-In", color = Color.White, fontSize = 10.sp)
                Switch(checked = care.chargingPodEnabled, onCheckedChange = { care = care.copy(chargingPodEnabled = it); MoraCareAlertsEngine.save(ctx, care) })
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("100% Full-Charge Voice Alert", color = Color.White, fontSize = 10.sp)
                Switch(checked = care.fullChargeVoiceAlert, onCheckedChange = { care = care.copy(fullChargeVoiceAlert = it); MoraCareAlertsEngine.save(ctx, care) })
            }
            Text("Care Alert Thresholds: Low Battery <= ${care.lowBatteryAlertPct}% • Break Reminder >= ${care.longSessionMinutes}m", color = Color(0xFF94A3B8), fontSize = 9.sp)
        }

        Column(modifier = Modifier.weight(0.48f).fillMaxHeight().clip(RoundedCornerShape(12.dp)).background(Color(0xFF081024)).padding(9.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("🔊 SCI-FI SFX & TACTILE HAPTICS", color = accent, fontSize = 10.sp, fontWeight = FontWeight.Black)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                SmallCyberPill(if (sfxOn) "SFX: ON" else "SFX: MUTED", sfxOn, accent) { sfxOn = !sfxOn; SciFiSfxEngine.enabled = sfxOn }
                SmallCyberPill(if (hapticsOn) "HAPTICS: ON" else "HAPTICS: OFF", hapticsOn, accent) { hapticsOn = !hapticsOn; SciFiSfxEngine.hapticsEnabled = hapticsOn }
            }
            Slider(value = sfxVol, onValueChange = { sfxVol = it; SciFiSfxEngine.volume = it }, valueRange = 0f..1f, modifier = Modifier.height(28.dp))
            Text("TAP TO TEST PROCEDURAL CYBER-MECHA SFX:", color = Color(0xFF94A3B8), fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
            SciFiSfx.values().forEach { sfx ->
                SmallCyberPill("▶ ${sfx.label}", false, accent) {
                    SciFiSfxEngine.play(ctx, sfx, if (sfx == SciFiSfx.IGNITION) HapticPattern.IGNITION else HapticPattern.TICK)
                }
            }
        }
    }
}
