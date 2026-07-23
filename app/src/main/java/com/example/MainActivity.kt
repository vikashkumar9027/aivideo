package com.example

import android.app.Activity
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.viewmodel.EditorViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    contentWindowInsets = WindowInsets.safeDrawing
                ) { innerPadding ->
                    Box(modifier = Modifier.padding(innerPadding)) {
                        StudioWorkspace()
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudioWorkspace(
    viewModel: EditorViewModel = viewModel()
) {
    val activeProject by viewModel.activeProject.collectAsState()
    val layers by viewModel.layers.collectAsState()
    val selectedLayerId by viewModel.selectedLayerId.collectAsState()
    val currentTimeMs by viewModel.currentTimeMs.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val isSnappingEnabled by viewModel.isSnappingEnabled
    val selectedSpeedCurve by viewModel.selectedSpeedCurve.collectAsState()

    // Media and locks states
    val uploadedMediaList by viewModel.uploadedMediaList.collectAsState()
    val lockedTracks by viewModel.lockedTracks.collectAsState()
    val copiedLayer by viewModel.copiedLayer.collectAsState()

    // AI states
    val aiGenImageResult by viewModel.aiGenImageResult.collectAsState()
    val aiGenVideoResult by viewModel.aiGenVideoResult.collectAsState()

    // Export state
    var showExportDialog by remember { mutableStateOf(false) }
    val exportProgress by viewModel.exportProgress.collectAsState()
    val exportFormat by viewModel.exportFormat.collectAsState()
    val exportFps by viewModel.exportFps.collectAsState()
    val exportResolution by viewModel.exportResolution.collectAsState()

    // State for creating new projects
    var showProjectGallery by remember { mutableStateOf(false) }
    val projectGalleryList by viewModel.projects.collectAsState()

    // Privacy Policy and Monetization Guide dialog states
    var showPrivacyPolicyDialog by remember { mutableStateOf(false) }
    var showMonetizationGuide by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val activity = context as? Activity
    val adMobHelper = rememberAdMobInterstitial()

    val selectedLayer = remember(layers, selectedLayerId) {
        layers.find { it.id == selectedLayerId }
    }

    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioBlack)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // --- 1. Top Global Control Bar ---
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = activeProject?.name ?: "No Project Loaded",
                            color = TextMain,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "Advanced AI Multi-Track Editing Suite",
                            color = AccentTeal,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                },
                actions = {
                    // Privacy Policy Button
                    IconButton(onClick = { showPrivacyPolicyDialog = true }) {
                        Icon(Icons.Default.Security, contentDescription = "Privacy Policy", tint = AccentTeal)
                    }

                    // Monetization Guide Button
                    IconButton(onClick = { showMonetizationGuide = true }) {
                        Icon(Icons.Default.MonetizationOn, contentDescription = "Monetization Guide", tint = AccentYellow)
                    }

                    // Projects Gallery Toggle
                    IconButton(
                        onClick = { showProjectGallery = true },
                        modifier = Modifier.testTag("gallery_button")
                    ) {
                        Icon(Icons.Default.Folder, contentDescription = "Projects Gallery", tint = TextMain)
                    }

                    Spacer(modifier = Modifier.width(4.dp))

                    // Undo Action
                    IconButton(onClick = { viewModel.undo() }) {
                        Icon(Icons.Default.Undo, contentDescription = "Undo", tint = TextMain)
                    }

                    // Redo Action
                    IconButton(onClick = { viewModel.redo() }) {
                        Icon(Icons.Default.Redo, contentDescription = "Redo", tint = TextMain)
                    }

                    Spacer(modifier = Modifier.width(4.dp))

                    // Save State Button
                    Button(
                        onClick = { viewModel.saveCurrentStateToDb() },
                        colors = ButtonDefaults.buttonColors(containerColor = StudioCard, contentColor = TextMain),
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier.height(32.dp)
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(13.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text("Save", fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                    }

                    Spacer(modifier = Modifier.width(4.dp))

                    // Export compilation button (shows Interstitial Ad first!)
                    Button(
                        onClick = {
                            adMobHelper.showInterstitial(activity) {
                                showExportDialog = true
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AccentMagenta, contentColor = StudioBlack),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier
                            .height(32.dp)
                            .testTag("export_button")
                    ) {
                        Icon(Icons.Default.MovieFilter, contentDescription = null, modifier = Modifier.size(13.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Export Pro", fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = StudioCharcoal),
                modifier = Modifier.height(55.dp)
            )

            // --- 2. Core Editing Workspace (Adaptive Split) ---
            if (isLandscape) {
                // LANDSCAPE MODE: 3-Column Studio Dashboard (Media library | Canvas | Inspector)
                Row(
                    modifier = Modifier
                        .weight(0.55f)
                        .fillMaxWidth()
                ) {
                    // Left Panel
                    MediaLibraryPanel(
                        onAddMedia = { type, title, mediaRef ->
                            viewModel.addLayer(type, title, mediaRef)
                        },
                        uploadedMediaList = uploadedMediaList,
                        onUploadMedia = { name, type, durationMs, thumb, mediaRef ->
                            viewModel.uploadMedia(name, type, durationMs, thumb, mediaRef)
                        },
                        aiGenImageResult = aiGenImageResult,
                        aiGenVideoResult = aiGenVideoResult,
                        onGenerateImage = { prompt -> viewModel.generateImageWithAi(prompt) },
                        onGenerateVideo = { prompt -> viewModel.generateVideoWithAi(prompt) },
                        onApplyBeatSync = { viewModel.applyBeatSyncTemplate() },
                        onAutoCaptions = { viewModel.generateAutoCaptionsForTrack() },
                        hasAudioLayer = layers.any { it.type == "AUDIO" },
                        hasSelectedLayer = selectedLayerId != null,
                        modifier = Modifier
                            .weight(0.3f)
                            .fillMaxHeight()
                    )

                    // Center Canvas
                    Column(
                        modifier = Modifier
                            .weight(0.42f)
                            .fillMaxHeight()
                            .border(0.5.dp, StudioBlack)
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            VideoCanvas(
                                currentTimeMs = currentTimeMs,
                                layers = layers,
                                selectedLayerId = selectedLayerId,
                                onSelectLayer = { id -> viewModel.selectLayer(id) },
                                onMoveLayer = { id, x, y ->
                                    viewModel.updateSelectedLayer { it.copy(positionX = x, positionY = y) }
                                }
                            )
                        }

                        PlaybackControlBar(
                            isPlaying = isPlaying,
                            currentTimeMs = currentTimeMs,
                            projectDurationMs = activeProject?.durationMs ?: 12000L,
                            onTogglePlay = { viewModel.togglePlayback() },
                            onSeek = { ms -> viewModel.seekTo(ms) }
                        )
                    }

                    // Right Inspector Panel
                    InspectorPanel(
                        selectedLayer = selectedLayer,
                        onUpdateLayer = { update -> viewModel.updateSelectedLayer(update) },
                        onRunCutout = { id -> viewModel.runAutoCutout(id) },
                        selectedSpeedCurve = selectedSpeedCurve,
                        onApplySpeedCurve = { name -> viewModel.applySpeedRampingPreset(name) },
                        modifier = Modifier
                            .weight(0.28f)
                            .fillMaxHeight()
                    )
                }
            } else {
                // PORTRAIT MODE: Stacked Studio Dashboard
                Column(
                    modifier = Modifier
                        .weight(0.55f)
                        .fillMaxWidth()
                ) {
                    // Top Canvas
                    Box(
                        modifier = Modifier
                            .weight(0.45f)
                            .fillMaxWidth()
                    ) {
                        VideoCanvas(
                            currentTimeMs = currentTimeMs,
                            layers = layers,
                            selectedLayerId = selectedLayerId,
                            onSelectLayer = { id -> viewModel.selectLayer(id) },
                            onMoveLayer = { id, x, y ->
                                viewModel.updateSelectedLayer { it.copy(positionX = x, positionY = y) }
                            }
                        )
                    }

                    PlaybackControlBar(
                        isPlaying = isPlaying,
                        currentTimeMs = currentTimeMs,
                        projectDurationMs = activeProject?.durationMs ?: 12000L,
                        onTogglePlay = { viewModel.togglePlayback() },
                        onSeek = { ms -> viewModel.seekTo(ms) }
                    )

                    TabRow(
                        selectedTabIndex = if (selectedLayerId != null) 1 else 0,
                        containerColor = StudioCharcoal,
                        contentColor = AccentTeal,
                        modifier = Modifier.height(40.dp)
                    ) {
                        Tab(
                            selected = selectedLayerId == null,
                            onClick = { viewModel.selectLayer(null) }
                        ) {
                            Text("Asset Library & AI Tools", color = TextMain, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                        Tab(
                            selected = selectedLayerId != null,
                            onClick = {}
                        ) {
                            Text("Layer Inspector", color = if (selectedLayerId != null) AccentTeal else Color.Gray, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    Box(modifier = Modifier.weight(0.55f)) {
                        if (selectedLayerId == null) {
                            MediaLibraryPanel(
                                onAddMedia = { type, title, mediaRef ->
                                    viewModel.addLayer(type, title, mediaRef)
                                },
                                uploadedMediaList = uploadedMediaList,
                                onUploadMedia = { name, type, durationMs, thumb, mediaRef ->
                                    viewModel.uploadMedia(name, type, durationMs, thumb, mediaRef)
                                },
                                aiGenImageResult = aiGenImageResult,
                                aiGenVideoResult = aiGenVideoResult,
                                onGenerateImage = { prompt -> viewModel.generateImageWithAi(prompt) },
                                onGenerateVideo = { prompt -> viewModel.generateVideoWithAi(prompt) },
                                onApplyBeatSync = { viewModel.applyBeatSyncTemplate() },
                                onAutoCaptions = { viewModel.generateAutoCaptionsForTrack() },
                                hasAudioLayer = layers.any { it.type == "AUDIO" },
                                hasSelectedLayer = false,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            InspectorPanel(
                                selectedLayer = selectedLayer,
                                onUpdateLayer = { update -> viewModel.updateSelectedLayer(update) },
                                onRunCutout = { id -> viewModel.runAutoCutout(id) },
                                selectedSpeedCurve = selectedSpeedCurve,
                                onApplySpeedCurve = { name -> viewModel.applySpeedRampingPreset(name) },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }

            // --- 3. Bottom Timeline ---
            MultiTrackTimeline(
                projectDurationMs = activeProject?.durationMs ?: 12000L,
                currentTimeMs = currentTimeMs,
                layers = layers,
                selectedLayerId = selectedLayerId,
                isSnappingEnabled = isSnappingEnabled,
                lockedTracks = lockedTracks,
                copiedLayer = copiedLayer,
                onSelectLayer = { id -> viewModel.selectLayer(id) },
                onSeek = { ms -> viewModel.seekTo(ms) },
                onMoveLayer = { id, start -> viewModel.changeLayerTimelineTrackPosition(id, start) },
                onTrimLayer = { id, start, dur -> viewModel.trimLayer(id, start, dur) },
                onSplitLayer = { id -> viewModel.splitLayerAtPlayhead(id) },
                onDeleteLayer = { id -> viewModel.deleteLayer(id) },
                onToggleSnap = { viewModel.isSnappingEnabled.value = !viewModel.isSnappingEnabled.value },
                onToggleTrackLock = { trackType -> viewModel.toggleTrackLock(trackType) },
                onCopyLayer = { layer -> viewModel.copyLayer(layer) },
                onPasteLayer = { viewModel.pasteLayer() },
                onRunCutout = { id -> viewModel.runAutoCutout(id) },
                modifier = Modifier
                    .weight(0.45f)
                    .fillMaxWidth()
            )

            // Bottom Monetization Banner (AdMob)
            AdMobBanner()
        }

        // --- 4. Floating Dialogs & Overlays ---

        if (showPrivacyPolicyDialog) {
            PrivacyPolicyDialog(
                onDismiss = { showPrivacyPolicyDialog = false }
            )
        }

        if (showMonetizationGuide) {
            MonetizationGuideDialog(
                onDismiss = { showMonetizationGuide = false }
            )
        }

        if (showExportDialog) {
            ExportPanel(
                exportProgress = exportProgress,
                exportFormat = exportFormat,
                exportFps = exportFps,
                exportResolution = exportResolution,
                onSelectFormat = { viewModel.selectExportFormat(it) },
                onSelectFps = { viewModel.selectExportFps(it) },
                onSelectResolution = { viewModel.selectExportResolution(it) },
                onStartExport = { viewModel.startExportingPipeline() },
                onClose = {
                    viewModel.resetExportStatus()
                    showExportDialog = false
                }
            )
        }

        if (showProjectGallery) {
            Dialog(onDismissRequest = { showProjectGallery = false }) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = StudioCharcoal),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                        .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Saved Video Projects", color = TextMain, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            IconButton(onClick = { showProjectGallery = false }) {
                                Icon(Icons.Default.Close, contentDescription = "Close", tint = TextMuted)
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Button(
                            onClick = {
                                viewModel.createAndLoadDemoProject("New Pro Cinematic Edit")
                                showProjectGallery = false
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = AccentTeal, contentColor = StudioBlack),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth().height(36.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("CREATE NEW PROJECT", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(projectGalleryList) { proj ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(StudioCard, RoundedCornerShape(8.dp))
                                        .clickable {
                                            viewModel.loadProject(proj)
                                            showProjectGallery = false
                                        }
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.VideoLibrary, contentDescription = null, tint = AccentMagenta, modifier = Modifier.size(24.dp))
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column {
                                            Text(proj.name, color = TextMain, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                            Text("Duration: ${proj.durationMs / 1000}s", color = TextMuted, fontSize = 9.sp)
                                        }
                                    }

                                    IconButton(onClick = { viewModel.deleteProject(proj.id) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color.Gray, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PlaybackControlBar(
    isPlaying: Boolean,
    currentTimeMs: Long,
    projectDurationMs: Long,
    onTogglePlay: () -> Unit,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .background(StudioBlack)
            .border(0.5.dp, StudioCharcoal)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        IconButton(
            onClick = onTogglePlay,
            modifier = Modifier
                .size(36.dp)
                .background(StudioCard, RoundedCornerShape(18.dp))
                .testTag("play_button")
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                contentDescription = if (isPlaying) "Pause" else "Play",
                tint = AccentTeal,
                modifier = Modifier.size(18.dp)
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp)
        ) {
            Text(
                text = formatTimecode(currentTimeMs),
                color = AccentTeal,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = " / " + formatTimecode(projectDurationMs),
                color = TextMuted,
                fontSize = 11.sp
            )
        }

        Slider(
            value = currentTimeMs.toFloat(),
            onValueChange = { onSeek(it.toLong()) },
            valueRange = 0f..projectDurationMs.toFloat(),
            colors = SliderDefaults.colors(
                thumbColor = AccentTeal,
                activeTrackColor = AccentTeal,
                inactiveTrackColor = Color.DarkGray
            ),
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp)
        )
    }
}

private fun formatTimecode(ms: Long): String {
    val totalSec = ms / 1000
    val min = totalSec / 60
    val sec = totalSec % 60
    val frames = (ms % 1000) / 33
    return String.format("%02d:%02d:%02d", min, sec, frames)
}
