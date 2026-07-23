package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.EditorLayer
import com.example.ui.theme.*

@Composable
fun InspectorPanel(
    selectedLayer: EditorLayer?,
    onUpdateLayer: (update: (EditorLayer) -> EditorLayer) -> Unit,
    onRunCutout: (String) -> Unit,
    selectedSpeedCurve: String,
    onApplySpeedCurve: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var transformExpanded by remember { mutableStateOf(true) }
    var adjustExpanded by remember { mutableStateOf(true) }
    var speedExpanded by remember { mutableStateOf(true) }
    var filtersExpanded by remember { mutableStateOf(true) }
    var audioExpanded by remember { mutableStateOf(true) }

    Column(
        modifier = modifier
            .background(StudioCharcoal)
            .border(0.5.dp, StudioBlack)
            .padding(12.dp)
    ) {
        Text(
            text = "PRO PROPERTIES INSPECTOR",
            color = TextMain,
            fontSize = 12.sp,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        if (selectedLayer == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(StudioBlack.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
                    .border(0.5.dp, Color.White.copy(alpha = 0.03f), RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(16.dp)) {
                    Icon(
                        Icons.Default.AdsClick,
                        contentDescription = null,
                        tint = TextMuted,
                        modifier = Modifier.size(36.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "No track selected",
                        color = TextMain,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Select any clip layer on the multi-track timeline to inspect and edit its physical property coordinates or visual color grading profiles.",
                        color = TextMuted,
                        fontSize = 10.sp,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // --- Top Clip Metadata Information ---
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(StudioBlack, RoundedCornerShape(8.dp))
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = when (selectedLayer.type) {
                                "VIDEO" -> Icons.Default.VideoCameraBack
                                "AUDIO" -> Icons.Default.MusicNote
                                "TEXT" -> Icons.Default.Title
                                else -> Icons.Default.AutoAwesome
                            },
                            contentDescription = null,
                            tint = AccentTeal,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(selectedLayer.title, color = TextMain, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Text("Type: ${selectedLayer.type} | Scale: ${String.format("%.1fx", selectedLayer.scaleX)}", color = TextMuted, fontSize = 9.sp)
                        }
                    }
                }

                // --- Text Specific Editor (Always Visible for Text Layer) ---
                if (selectedLayer.type == "TEXT") {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(StudioCard, RoundedCornerShape(8.dp))
                                .padding(10.dp)
                        ) {
                            Text("TITLE TEXT CONTENT", color = AccentTeal, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(6.dp))
                            OutlinedTextField(
                                value = selectedLayer.textContent,
                                onValueChange = { newTxt ->
                                    onUpdateLayer { l -> l.copy(textContent = newTxt, title = if (newTxt.isNotEmpty() && newTxt != "DOUBLE CLICK TO EDIT") newTxt else l.title) }
                                },
                                textStyle = TextStyle(color = TextMain, fontSize = 12.sp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = AccentTeal,
                                    unfocusedBorderColor = Color.DarkGray,
                                    focusedContainerColor = StudioBlack,
                                    unfocusedContainerColor = StudioBlack
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("text_input")
                            )
                        }
                    }
                }

                // --- Subsection 1: Spatial Transforms ---
                if (selectedLayer.type != "AUDIO") {
                    item {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            CollapsibleSectionHeader(
                                title = "TRANSFORM SPATIAL",
                                icon = Icons.Default.CropRotate,
                                expanded = transformExpanded,
                                onToggle = { transformExpanded = !transformExpanded },
                                iconColor = AccentTeal
                            )

                            AnimatedVisibility(
                                visible = transformExpanded,
                                enter = expandVertically(),
                                exit = shrinkVertically()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(StudioCard, RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp))
                                        .padding(10.dp)
                                ) {
                                    // Scale Slider (0.1x to 10.0x)
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("Scale", color = TextMuted, fontSize = 10.sp, modifier = Modifier.width(60.dp))
                                        Slider(
                                            value = selectedLayer.scaleX,
                                            onValueChange = { s -> onUpdateLayer { it.copy(scaleX = s, scaleY = s) } },
                                            valueRange = 0.1f..10.0f,
                                            colors = SliderDefaults.colors(thumbColor = AccentTeal, activeTrackColor = AccentTeal),
                                            modifier = Modifier.weight(1f).testTag("scale_slider")
                                        )
                                        Text(String.format("%.1fx", selectedLayer.scaleX), color = TextMain, fontSize = 10.sp, modifier = Modifier.width(35.dp))
                                    }

                                    // Rotate Slider (-180 to 180)
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("Rotation", color = TextMuted, fontSize = 10.sp, modifier = Modifier.width(60.dp))
                                        Slider(
                                            value = selectedLayer.rotation,
                                            onValueChange = { r -> onUpdateLayer { it.copy(rotation = r) } },
                                            valueRange = -180f..180f,
                                            colors = SliderDefaults.colors(thumbColor = AccentTeal, activeTrackColor = AccentTeal),
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(String.format("%.0f°", selectedLayer.rotation), color = TextMain, fontSize = 10.sp, modifier = Modifier.width(35.dp))
                                    }

                                    // Opacity Slider (0 to 100)
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("Opacity", color = TextMuted, fontSize = 10.sp, modifier = Modifier.width(60.dp))
                                        Slider(
                                            value = selectedLayer.opacity,
                                            onValueChange = { o -> onUpdateLayer { it.copy(opacity = o) } },
                                            valueRange = 0f..1f,
                                            colors = SliderDefaults.colors(thumbColor = AccentTeal, activeTrackColor = AccentTeal),
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(String.format("%.0f%%", selectedLayer.opacity * 100), color = TextMain, fontSize = 10.sp, modifier = Modifier.width(35.dp))
                                    }

                                    // X Position Offset
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("Offset X", color = TextMuted, fontSize = 10.sp, modifier = Modifier.width(60.dp))
                                        Slider(
                                            value = selectedLayer.positionX,
                                            onValueChange = { x -> onUpdateLayer { it.copy(positionX = x) } },
                                            valueRange = -1.5f..1.5f,
                                            colors = SliderDefaults.colors(thumbColor = AccentTeal, activeTrackColor = AccentTeal),
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(String.format("%.1f", selectedLayer.positionX), color = TextMain, fontSize = 10.sp, modifier = Modifier.width(35.dp))
                                    }

                                    // Y Position Offset
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("Offset Y", color = TextMuted, fontSize = 10.sp, modifier = Modifier.width(60.dp))
                                        Slider(
                                            value = selectedLayer.positionY,
                                            onValueChange = { y -> onUpdateLayer { it.copy(positionY = y) } },
                                            valueRange = -1.5f..1.5f,
                                            colors = SliderDefaults.colors(thumbColor = AccentTeal, activeTrackColor = AccentTeal),
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(String.format("%.1f", selectedLayer.positionY), color = TextMain, fontSize = 10.sp, modifier = Modifier.width(35.dp))
                                    }
                                }
                            }
                        }
                    }
                }

                // --- Subsection 2: Basic Color Adjustments ---
                if (selectedLayer.type == "VIDEO") {
                    item {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            CollapsibleSectionHeader(
                                title = "BASIC ADJUST COLOR",
                                icon = Icons.Default.Tune,
                                expanded = adjustExpanded,
                                onToggle = { adjustExpanded = !adjustExpanded },
                                iconColor = AccentMagenta
                            )

                            AnimatedVisibility(
                                visible = adjustExpanded,
                                enter = expandVertically(),
                                exit = shrinkVertically()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(StudioCard, RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp))
                                        .padding(10.dp)
                                ) {
                                    // Brightness / Exposure Slider
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("Exposure", color = TextMuted, fontSize = 10.sp, modifier = Modifier.width(65.dp))
                                        Slider(
                                            value = selectedLayer.exposure,
                                            onValueChange = { e -> onUpdateLayer { it.copy(exposure = e) } },
                                            valueRange = -2.0f..2.0f,
                                            colors = SliderDefaults.colors(thumbColor = AccentMagenta, activeTrackColor = AccentMagenta),
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(String.format("%+.1f", selectedLayer.exposure), color = TextMain, fontSize = 10.sp, modifier = Modifier.width(35.dp))
                                    }

                                    // Contrast Slider
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("Contrast", color = TextMuted, fontSize = 10.sp, modifier = Modifier.width(65.dp))
                                        Slider(
                                            value = selectedLayer.contrast,
                                            onValueChange = { c -> onUpdateLayer { it.copy(contrast = c) } },
                                            valueRange = 0.0f..2.0f,
                                            colors = SliderDefaults.colors(thumbColor = AccentMagenta, activeTrackColor = AccentMagenta),
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(String.format("%.1fx", selectedLayer.contrast), color = TextMain, fontSize = 10.sp, modifier = Modifier.width(35.dp))
                                    }

                                    // Saturation Slider
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("Saturation", color = TextMuted, fontSize = 10.sp, modifier = Modifier.width(65.dp))
                                        Slider(
                                            value = selectedLayer.saturation,
                                            onValueChange = { s -> onUpdateLayer { it.copy(saturation = s) } },
                                            valueRange = 0.0f..2.0f,
                                            colors = SliderDefaults.colors(thumbColor = AccentMagenta, activeTrackColor = AccentMagenta),
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(String.format("%.1fx", selectedLayer.saturation), color = TextMain, fontSize = 10.sp, modifier = Modifier.width(35.dp))
                                    }

                                    // Hue Slider
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("Hue Shift", color = TextMuted, fontSize = 10.sp, modifier = Modifier.width(65.dp))
                                        Slider(
                                            value = selectedLayer.hue,
                                            onValueChange = { h -> onUpdateLayer { it.copy(hue = h) } },
                                            valueRange = -180f..180f,
                                            colors = SliderDefaults.colors(thumbColor = AccentMagenta, activeTrackColor = AccentMagenta),
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(String.format("%.0f°", selectedLayer.hue), color = TextMain, fontSize = 10.sp, modifier = Modifier.width(35.dp))
                                    }

                                    // Temperature Shift Slider
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("Temp Shift", color = TextMuted, fontSize = 10.sp, modifier = Modifier.width(65.dp))
                                        Slider(
                                            value = selectedLayer.temperature,
                                            onValueChange = { t -> onUpdateLayer { it.copy(temperature = t) } },
                                            valueRange = -2.0f..2.0f,
                                            colors = SliderDefaults.colors(thumbColor = AccentMagenta, activeTrackColor = AccentMagenta),
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(String.format("%+.1f", selectedLayer.temperature), color = TextMain, fontSize = 10.sp, modifier = Modifier.width(35.dp))
                                    }
                                }
                            }
                        }
                    }
                }

                // --- Subsection 3: Speed Controls ---
                if (selectedLayer.type == "VIDEO") {
                    item {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            CollapsibleSectionHeader(
                                title = "SPEED PRO CONTROLS",
                                icon = Icons.Default.Speed,
                                expanded = speedExpanded,
                                onToggle = { speedExpanded = !speedExpanded },
                                iconColor = AccentYellow
                            )

                            AnimatedVisibility(
                                visible = speedExpanded,
                                enter = expandVertically(),
                                exit = shrinkVertically()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(StudioCard, RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp))
                                        .padding(10.dp)
                                ) {
                                    // Speed Multiplier Slider (0.25x to 10x)
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("Multiplier", color = TextMuted, fontSize = 10.sp, modifier = Modifier.width(60.dp))
                                        Slider(
                                            value = selectedLayer.speedMultiplier,
                                            onValueChange = { sm ->
                                                onUpdateLayer { layer ->
                                                    layer.copy(
                                                        speedMultiplier = sm,
                                                        durationMs = (layer.durationMs / (sm / layer.speedMultiplier)).toLong()
                                                    )
                                                }
                                            },
                                            valueRange = 0.25f..10.0f,
                                            colors = SliderDefaults.colors(thumbColor = AccentYellow, activeTrackColor = AccentYellow),
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(String.format("%.2fx", selectedLayer.speedMultiplier), color = TextMain, fontSize = 10.sp, modifier = Modifier.width(40.dp))
                                    }

                                    Spacer(modifier = Modifier.height(10.dp))

                                    // Speed curves preset
                                    Text("Curve Presets", color = TextMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        val curves = listOf("None", "Hero", "Bullet Time", "Montage")
                                        curves.forEach { cName ->
                                            val isCurveSel = selectedSpeedCurve == cName
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(if (isCurveSel) AccentYellow else StudioBlack)
                                                    .border(0.5.dp, Color.White.copy(alpha = 0.05f), RoundedCornerShape(6.dp))
                                                    .clickable {
                                                        onApplySpeedCurve(cName)
                                                    }
                                                    .padding(vertical = 6.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = fNameShort(cName),
                                                    color = if (isCurveSel) StudioBlack else TextMain,
                                                    fontSize = 8.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(12.dp))

                                    // One-Click Smooth Slow Motion Button
                                    Button(
                                        onClick = {
                                            // Simulate AI flow interpolation for extreme slow motion
                                            onUpdateLayer { layer ->
                                                layer.copy(
                                                    speedMultiplier = 0.25f,
                                                    durationMs = layer.durationMs * 4,
                                                    title = "${layer.title} (Smooth Slow-Mo)"
                                                )
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = StudioBlack, contentColor = AccentYellow),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(34.dp)
                                            .border(0.5.dp, AccentYellow.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
                                    ) {
                                        Icon(Icons.Default.MotionPhotosAuto, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Smooth Slow Motion (Optical Flow)", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }

                // --- Subsection 4: Cinematic Filters ---
                if (selectedLayer.type == "VIDEO") {
                    item {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            CollapsibleSectionHeader(
                                title = "CINEMATIC FILTER LUT",
                                icon = Icons.Default.FilterBAndW,
                                expanded = filtersExpanded,
                                onToggle = { filtersExpanded = !filtersExpanded },
                                iconColor = AccentBlue
                            )

                            AnimatedVisibility(
                                visible = filtersExpanded,
                                enter = expandVertically(),
                                exit = shrinkVertically()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(StudioCard, RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp))
                                        .padding(10.dp)
                                ) {
                                    val filters = listOf("None", "Retro", "Cyberpunk", "Vintage", "B&W", "Cinematic")
                                    LazyVerticalGrid(
                                        columns = GridCells.Fixed(3),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(70.dp)
                                    ) {
                                        items(filters) { fName ->
                                            val isFilterSel = selectedLayer.colorFilterName == fName
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(if (isFilterSel) AccentBlue else StudioBlack)
                                                    .border(0.5.dp, Color.White.copy(alpha = 0.05f), RoundedCornerShape(6.dp))
                                                    .clickable {
                                                        onUpdateLayer { it.copy(colorFilterName = fName) }
                                                    }
                                                    .padding(vertical = 8.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = fName,
                                                    color = if (isFilterSel) StudioBlack else TextMain,
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(10.dp))

                                    // One-Click Background Cutout
                                    Button(
                                        onClick = { onRunCutout(selectedLayer.id) },
                                        colors = ButtonDefaults.buttonColors(containerColor = StudioBlack, contentColor = AccentMagenta),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(34.dp)
                                            .border(1.dp, AccentMagenta.copy(alpha = 0.2f), RoundedCornerShape(8.dp))
                                    ) {
                                        Icon(Icons.Default.ContentCut, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Apply AI Background Removal", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }

                // --- Subsection 5: Audio Controls ---
                if (selectedLayer.type == "AUDIO" || selectedLayer.type == "VIDEO") {
                    item {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            CollapsibleSectionHeader(
                                title = "AUDIO MIXER & FADES",
                                icon = Icons.Default.VolumeUp,
                                expanded = audioExpanded,
                                onToggle = { audioExpanded = !audioExpanded },
                                iconColor = AccentTeal
                            )

                            AnimatedVisibility(
                                visible = audioExpanded,
                                enter = expandVertically(),
                                exit = shrinkVertically()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(StudioCard, RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp))
                                        .padding(10.dp)
                                ) {
                                    // Volume Control
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("Volume", color = TextMuted, fontSize = 10.sp, modifier = Modifier.width(60.dp))
                                        Slider(
                                            value = selectedLayer.volume,
                                            onValueChange = { v -> onUpdateLayer { it.copy(volume = v) } },
                                            valueRange = 0f..2f,
                                            colors = SliderDefaults.colors(thumbColor = AccentTeal, activeTrackColor = AccentTeal),
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(String.format("%.0f%%", selectedLayer.volume * 100), color = TextMain, fontSize = 10.sp, modifier = Modifier.width(35.dp))
                                    }

                                    // Fade-In Time Slider (0 to 5s)
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("Fade In", color = TextMuted, fontSize = 10.sp, modifier = Modifier.width(60.dp))
                                        Slider(
                                            value = selectedLayer.fadeInSec,
                                            onValueChange = { fi -> onUpdateLayer { it.copy(fadeInSec = fi) } },
                                            valueRange = 0f..5.0f,
                                            colors = SliderDefaults.colors(thumbColor = AccentTeal, activeTrackColor = AccentTeal),
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(String.format("%.1fs", selectedLayer.fadeInSec), color = TextMain, fontSize = 10.sp, modifier = Modifier.width(35.dp))
                                    }

                                    // Fade-Out Time Slider (0 to 5s)
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("Fade Out", color = TextMuted, fontSize = 10.sp, modifier = Modifier.width(60.dp))
                                        Slider(
                                            value = selectedLayer.fadeOutSec,
                                            onValueChange = { fo -> onUpdateLayer { it.copy(fadeOutSec = fo) } },
                                            valueRange = 0f..5.0f,
                                            colors = SliderDefaults.colors(thumbColor = AccentTeal, activeTrackColor = AccentTeal),
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(String.format("%.1fs", selectedLayer.fadeOutSec), color = TextMain, fontSize = 10.sp, modifier = Modifier.width(35.dp))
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
fun CollapsibleSectionHeader(
    title: String,
    icon: ImageVector,
    expanded: Boolean,
    onToggle: () -> Unit,
    iconColor: Color = AccentTeal
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .clickable { onToggle() }
            .background(StudioBlack)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = iconColor, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(10.dp))
            Text(title, color = TextMain, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
        Icon(
            imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
            contentDescription = if (expanded) "Toggle Collapse" else "Toggle Expand",
            tint = TextMuted,
            modifier = Modifier.size(14.dp)
        )
    }
}

private fun fNameShort(name: String): String {
    return when (name) {
        "Bullet Time" -> "Slo-Mo"
        else -> name
    }
}
