package com.example.ui.components

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.EditorLayer
import com.example.ui.theme.*
import kotlin.math.roundToLong

@Composable
fun MultiTrackTimeline(
    projectDurationMs: Long,
    currentTimeMs: Long,
    layers: List<EditorLayer>,
    selectedLayerId: String?,
    isSnappingEnabled: Boolean,
    lockedTracks: Set<String>,
    copiedLayer: EditorLayer?,
    onSelectLayer: (String?) -> Unit,
    onSeek: (Long) -> Unit,
    onMoveLayer: (id: String, newStartMs: Long) -> Unit,
    onTrimLayer: (id: String, newStartMs: Long, newDurationMs: Long) -> Unit,
    onSplitLayer: (id: String) -> Unit,
    onDeleteLayer: (id: String) -> Unit,
    onToggleSnap: () -> Unit,
    onToggleTrackLock: (String) -> Unit,
    onCopyLayer: (EditorLayer) -> Unit,
    onPasteLayer: () -> Unit,
    onRunCutout: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val msToDpFactor = 0.05f 
    val timelineWidthDp = (projectDurationMs * msToDpFactor).dp

    val horizontalScrollState = rememberScrollState()

    val videoLayers = layers.filter { it.type == "VIDEO" }
    val audioLayers = layers.filter { it.type == "AUDIO" }
    val textLayers = layers.filter { it.type == "TEXT" }
    val effectLayers = layers.filter { it.type == "EFFECT" }

    Column(
        modifier = modifier
            .background(StudioCharcoal)
            .fillMaxWidth()
            .padding(top = 4.dp)
    ) {
        // --- Timeline Actions Toolbar ---
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp)
                .background(StudioBlack, RoundedCornerShape(8.dp))
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Split Action
                IconButton(
                    onClick = { selectedLayerId?.let { onSplitLayer(it) } },
                    enabled = selectedLayerId != null,
                    modifier = Modifier.size(32.dp).testTag("split_button")
                ) {
                    Icon(
                        Icons.Default.ContentCut,
                        contentDescription = "Split Clip",
                        tint = if (selectedLayerId != null) AccentTeal else Color.Gray,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Text("Split", color = if (selectedLayerId != null) TextMain else Color.Gray, fontSize = 10.sp)

                Spacer(modifier = Modifier.width(10.dp))

                // Delete Action
                IconButton(
                    onClick = { selectedLayerId?.let { onDeleteLayer(it) } },
                    enabled = selectedLayerId != null,
                    modifier = Modifier.size(32.dp).testTag("delete_button")
                ) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = "Delete Clip",
                        tint = if (selectedLayerId != null) AccentMagenta else Color.Gray,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Text("Delete", color = if (selectedLayerId != null) TextMain else Color.Gray, fontSize = 10.sp)

                Spacer(modifier = Modifier.width(10.dp))

                // Paste Clip Button (Next to Cut/Delete)
                IconButton(
                    onClick = onPasteLayer,
                    enabled = copiedLayer != null,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        Icons.Default.ContentPaste,
                        contentDescription = "Paste Clip",
                        tint = if (copiedLayer != null) AccentTeal else Color.Gray,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Text("Paste", color = if (copiedLayer != null) TextMain else Color.Gray, fontSize = 10.sp)
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                // Track Lock Quick Status Indicator
                if (lockedTracks.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .padding(end = 12.dp)
                            .background(AccentMagenta.copy(alpha = 0.2f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Lock, contentDescription = null, tint = AccentMagenta, modifier = Modifier.size(10.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("${lockedTracks.size} Locked", color = AccentMagenta, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Snapping Toggle
                IconButton(onClick = onToggleSnap, modifier = Modifier.size(32.dp)) {
                    Icon(
                        if (isSnappingEnabled) Icons.Default.GridOn else Icons.Default.GridOff,
                        contentDescription = "Toggle Snap",
                        tint = if (isSnappingEnabled) AccentTeal else Color.LightGray,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Text(
                    text = "Snap",
                    color = TextMain,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // --- Core Multi-track Area ---
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .horizontalScroll(horizontalScrollState)
            ) {
                // A. Time Ruler
                Box(
                    modifier = Modifier
                        .width(timelineWidthDp)
                        .height(24.dp)
                        .background(StudioBlack)
                        .pointerInput(projectDurationMs) {
                            detectTapGestures { offset ->
                                val msClicked = (offset.x / msToDpFactor / density).toLong()
                                onSeek(msClicked.coerceIn(0L, projectDurationMs))
                            }
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val tickSpacingMs = 1000L 
                        val stepCount = (projectDurationMs / tickSpacingMs).toInt()
                        for (i in 0..stepCount) {
                            val txMs = i * tickSpacingMs
                            val tx = txMs * msToDpFactor * density
                            val isMajor = i % 5 == 0
                            
                            drawLine(
                                color = if (isMajor) AccentTeal.copy(alpha = 0.8f) else Color.DarkGray,
                                start = Offset(tx, size.height - (if (isMajor) 12f else 6f)),
                                end = Offset(tx, size.height),
                                strokeWidth = if (isMajor) 2f else 1f
                            )
                        }
                    }
                }

                // Scrollable stack of timeline tracks
                Column(
                    modifier = Modifier
                        .width(timelineWidthDp)
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 2.dp)
                ) {
                    // 1. Text Overlay Track
                    TimelineTrackRow(
                        trackTitle = "Text Track",
                        trackType = "TEXT",
                        accentColor = AccentTeal,
                        icon = Icons.Default.TextFields,
                        isLocked = lockedTracks.contains("TEXT"),
                        onToggleLock = { onToggleTrackLock("TEXT") }
                    ) {
                        textLayers.forEach { layer ->
                            TimelineClipCard(
                                layer = layer,
                                isSelected = layer.id == selectedLayerId,
                                isLocked = lockedTracks.contains("TEXT"),
                                factor = msToDpFactor,
                                copiedLayer = copiedLayer,
                                onSelect = { onSelectLayer(layer.id) },
                                onCopy = onCopyLayer,
                                onPaste = onPasteLayer,
                                onRunCutout = onRunCutout,
                                onDelete = onDeleteLayer,
                                onDrag = { deltaMs ->
                                    onMoveLayer(layer.id, layer.startTimeMs + deltaMs)
                                },
                                onTrimLeft = { deltaMs ->
                                    val newStart = (layer.startTimeMs + deltaMs).coerceAtLeast(0L)
                                    val newDur = (layer.durationMs - deltaMs).coerceAtLeast(200L)
                                    onTrimLayer(layer.id, newStart, newDur)
                                },
                                onTrimRight = { deltaMs ->
                                    val newDur = (layer.durationMs + deltaMs).coerceAtLeast(200L)
                                    onTrimLayer(layer.id, layer.startTimeMs, newDur)
                                }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(3.dp))

                    // 2. Video Track
                    TimelineTrackRow(
                        trackTitle = "Video Track",
                        trackType = "VIDEO",
                        accentColor = AccentYellow,
                        icon = Icons.Default.VideoCameraBack,
                        isLocked = lockedTracks.contains("VIDEO"),
                        onToggleLock = { onToggleTrackLock("VIDEO") }
                    ) {
                        videoLayers.forEach { layer ->
                            TimelineClipCard(
                                layer = layer,
                                isSelected = layer.id == selectedLayerId,
                                isLocked = lockedTracks.contains("VIDEO"),
                                factor = msToDpFactor,
                                copiedLayer = copiedLayer,
                                onSelect = { onSelectLayer(layer.id) },
                                onCopy = onCopyLayer,
                                onPaste = onPasteLayer,
                                onRunCutout = onRunCutout,
                                onDelete = onDeleteLayer,
                                onDrag = { deltaMs ->
                                    onMoveLayer(layer.id, layer.startTimeMs + deltaMs)
                                },
                                onTrimLeft = { deltaMs ->
                                    val newStart = (layer.startTimeMs + deltaMs).coerceAtLeast(0L)
                                    val newDur = (layer.durationMs - deltaMs).coerceAtLeast(200L)
                                    onTrimLayer(layer.id, newStart, newDur)
                                },
                                onTrimRight = { deltaMs ->
                                    val newDur = (layer.durationMs + deltaMs).coerceAtLeast(200L)
                                    onTrimLayer(layer.id, layer.startTimeMs, newDur)
                                }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(3.dp))

                    // 3. Audio Track
                    TimelineTrackRow(
                        trackTitle = "Audio Track",
                        trackType = "AUDIO",
                        accentColor = AccentBlue,
                        icon = Icons.Default.MusicNote,
                        isLocked = lockedTracks.contains("AUDIO"),
                        onToggleLock = { onToggleTrackLock("AUDIO") }
                    ) {
                        audioLayers.forEach { layer ->
                            TimelineClipCard(
                                layer = layer,
                                isSelected = layer.id == selectedLayerId,
                                isLocked = lockedTracks.contains("AUDIO"),
                                factor = msToDpFactor,
                                copiedLayer = copiedLayer,
                                onSelect = { onSelectLayer(layer.id) },
                                onCopy = onCopyLayer,
                                onPaste = onPasteLayer,
                                onRunCutout = onRunCutout,
                                onDelete = onDeleteLayer,
                                onDrag = { deltaMs ->
                                    onMoveLayer(layer.id, layer.startTimeMs + deltaMs)
                                },
                                onTrimLeft = { deltaMs ->
                                    val newStart = (layer.startTimeMs + deltaMs).coerceAtLeast(0L)
                                    val newDur = (layer.durationMs - deltaMs).coerceAtLeast(200L)
                                    onTrimLayer(layer.id, newStart, newDur)
                                },
                                onTrimRight = { deltaMs ->
                                    val newDur = (layer.durationMs + deltaMs).coerceAtLeast(200L)
                                    onTrimLayer(layer.id, layer.startTimeMs, newDur)
                                }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(3.dp))

                    // 4. Effects
                    TimelineTrackRow(
                        trackTitle = "Effects Track",
                        trackType = "EFFECT",
                        accentColor = AccentMagenta,
                        icon = Icons.Default.AutoAwesome,
                        isLocked = lockedTracks.contains("EFFECT"),
                        onToggleLock = { onToggleTrackLock("EFFECT") }
                    ) {
                        effectLayers.forEach { layer ->
                            TimelineClipCard(
                                layer = layer,
                                isSelected = layer.id == selectedLayerId,
                                isLocked = lockedTracks.contains("EFFECT"),
                                factor = msToDpFactor,
                                copiedLayer = copiedLayer,
                                onSelect = { onSelectLayer(layer.id) },
                                onCopy = onCopyLayer,
                                onPaste = onPasteLayer,
                                onRunCutout = onRunCutout,
                                onDelete = onDeleteLayer,
                                onDrag = { deltaMs ->
                                    onMoveLayer(layer.id, layer.startTimeMs + deltaMs)
                                },
                                onTrimLeft = { deltaMs ->
                                    val newStart = (layer.startTimeMs + deltaMs).coerceAtLeast(0L)
                                    val newDur = (layer.durationMs - deltaMs).coerceAtLeast(200L)
                                    onTrimLayer(layer.id, newStart, newDur)
                                },
                                onTrimRight = { deltaMs ->
                                    val newDur = (layer.durationMs + deltaMs).coerceAtLeast(200L)
                                    onTrimLayer(layer.id, layer.startTimeMs, newDur)
                                }
                            )
                        }
                    }
                }
            }

            val playheadOffsetDp = (currentTimeMs * msToDpFactor).dp
            Box(
                modifier = Modifier
                    .offset(x = playheadOffsetDp - horizontalScrollState.value.dp)
                    .fillMaxHeight()
                    .width(2.dp)
                    .background(StudioTimelineCursor)
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .background(StudioTimelineCursor, RoundedCornerShape(bottomStart = 5.dp, bottomEnd = 5.dp))
                        .align(Alignment.TopCenter)
                )
            }
        }
    }
}

@Composable
fun TimelineTrackRow(
    trackTitle: String,
    trackType: String,
    accentColor: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    isLocked: Boolean,
    onToggleLock: () -> Unit,
    content: @Composable BoxScope.() -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .background(if (isLocked) StudioBlack.copy(alpha = 0.5f) else StudioTrackBg.copy(alpha = 0.4f))
            .border(0.5.dp, StudioBlack.copy(alpha = 0.3f)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .width(85.dp)
                .fillMaxHeight()
                .background(StudioCharcoal)
                .padding(2.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(icon, contentDescription = trackTitle, tint = if (isLocked) Color.Gray else accentColor, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(4.dp))
                IconButton(
                    onClick = onToggleLock,
                    modifier = Modifier.size(18.dp)
                ) {
                    Icon(
                        imageVector = if (isLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                        contentDescription = "Toggle Lock",
                        tint = if (isLocked) AccentMagenta else Color.Gray,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(trackTitle, color = if (isLocked) AccentMagenta else TextMuted, fontSize = 8.sp, fontWeight = FontWeight.Bold)
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            content = content
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BoxScope.TimelineClipCard(
    layer: EditorLayer,
    isSelected: Boolean,
    isLocked: Boolean,
    factor: Float,
    copiedLayer: EditorLayer?,
    onSelect: () -> Unit,
    onCopy: (EditorLayer) -> Unit,
    onPaste: () -> Unit,
    onRunCutout: (String) -> Unit,
    onDelete: (String) -> Unit,
    onDrag: (deltaMs: Long) -> Unit,
    onTrimLeft: (deltaMs: Long) -> Unit,
    onTrimRight: (deltaMs: Long) -> Unit
) {
    val clipWidthDp = (layer.durationMs * factor).dp
    val clipOffsetDp = (layer.startTimeMs * factor).dp

    val baseColor = when (layer.type) {
        "VIDEO" -> Color(0xFF2B2D42)
        "AUDIO" -> Color(0xFF0F4C5C)
        "TEXT" -> Color(0xFF5F0F40)
        else -> Color(0xFFFB8B24) 
    }

    val finalColor = if (isLocked) {
        Color.DarkGray.copy(alpha = 0.4f)
    } else if (isSelected) {
        baseColor.copy(alpha = 0.95f)
    } else {
        baseColor.copy(alpha = 0.7f)
    }

    var showContextMenu by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .offset(x = clipOffsetDp)
            .width(clipWidthDp)
            .fillMaxHeight()
            .padding(vertical = 4.dp, horizontal = 1.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(finalColor)
            .border(
                width = if (isSelected) 2.dp else 1.dp,
                color = if (isLocked) Color.Gray else if (isSelected) AccentTeal else Color.Transparent,
                shape = RoundedCornerShape(6.dp)
            )
            .combinedClickable(
                onClick = { if (!isLocked) onSelect() },
                onLongClick = {
                    if (!isLocked) {
                        onSelect()
                        showContextMenu = true
                    }
                }
            )
    ) {
        // Render simple lock overlay pattern if locked
        if (isLocked) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val step = 15f
                for (offset in 0..(size.width + size.height).toInt() step step.toInt()) {
                    drawLine(
                        color = Color.White.copy(alpha = 0.05f),
                        start = Offset(offset.toFloat(), 0f),
                        end = Offset(offset - size.height, size.height),
                        strokeWidth = 1.5f
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = when (layer.type) {
                    "VIDEO" -> Icons.Default.VideoCall
                    "AUDIO" -> Icons.Default.VolumeUp
                    "TEXT" -> Icons.Default.Title
                    else -> Icons.Default.FilterFrames
                },
                contentDescription = null,
                tint = if (isLocked) Color.Gray else Color.White,
                modifier = Modifier.size(12.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = layer.title,
                        color = if (isLocked) Color.Gray else Color.White,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                    if (isLocked) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(Icons.Default.Lock, contentDescription = "Locked", tint = AccentMagenta, modifier = Modifier.size(8.dp))
                    }
                }
                if (layer.type == "TEXT" && layer.textContent.isNotEmpty()) {
                    Text(
                        text = "\"${layer.textContent}\"",
                        color = Color.Gray,
                        fontSize = 8.sp,
                        maxLines = 1
                    )
                }
            }
        }

        // Dropdown context menu
        DropdownMenu(
            expanded = showContextMenu,
            onDismissRequest = { showContextMenu = false },
            modifier = Modifier.background(StudioCharcoal)
        ) {
            DropdownMenuItem(
                text = { Text("Copy Clip", color = TextMain, fontSize = 11.sp) },
                leadingIcon = { Icon(Icons.Default.ContentCopy, contentDescription = null, tint = AccentTeal, modifier = Modifier.size(14.dp)) },
                onClick = {
                    onCopy(layer)
                    showContextMenu = false
                }
            )
            DropdownMenuItem(
                text = { Text("Paste Clip (at Playhead)", color = TextMain, fontSize = 11.sp) },
                leadingIcon = { Icon(Icons.Default.ContentPaste, contentDescription = null, tint = AccentTeal, modifier = Modifier.size(14.dp)) },
                enabled = copiedLayer != null,
                onClick = {
                    onPaste()
                    showContextMenu = false
                }
            )
            DropdownMenuItem(
                text = { Text("Apply AI Background Removal", color = TextMain, fontSize = 11.sp) },
                leadingIcon = { Icon(Icons.Default.ContentCut, contentDescription = null, tint = AccentMagenta, modifier = Modifier.size(14.dp)) },
                enabled = layer.type == "VIDEO",
                onClick = {
                    onRunCutout(layer.id)
                    showContextMenu = false
                }
            )
            DropdownMenuItem(
                text = { Text("Delete Clip", color = TextMain, fontSize = 11.sp) },
                leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = AccentMagenta, modifier = Modifier.size(14.dp)) },
                onClick = {
                    onDelete(layer.id)
                    showContextMenu = false
                }
            )
        }

        // Trimming handles
        if (isSelected && !isLocked) {
            // Trim Left Handle
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(12.dp)
                    .background(AccentTeal)
                    .align(Alignment.CenterStart)
                    .pointerInput(factor) {
                        detectDragGestures(
                            onDrag = { change, dragAmount ->
                                change.consume()
                                val deltaMs = (dragAmount.x / factor / density).roundToLong()
                                onTrimLeft(deltaMs)
                            }
                        )
                    }
            ) {
                Icon(Icons.Default.ChevronLeft, contentDescription = null, tint = StudioBlack, modifier = Modifier.align(Alignment.Center).size(12.dp))
            }

            // Trim Right Handle
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(12.dp)
                    .background(AccentTeal)
                    .align(Alignment.CenterEnd)
                    .pointerInput(factor) {
                        detectDragGestures(
                            onDrag = { change, dragAmount ->
                                change.consume()
                                val deltaMs = (dragAmount.x / factor / density).roundToLong()
                                onTrimRight(deltaMs)
                            }
                        )
                    }
            ) {
                Icon(Icons.Default.ChevronRight, contentDescription = null, tint = StudioBlack, modifier = Modifier.align(Alignment.Center).size(12.dp))
            }
        }
    }
}
