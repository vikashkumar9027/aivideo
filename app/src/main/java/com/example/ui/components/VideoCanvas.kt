package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.EditorLayer
import com.example.ui.theme.*
import kotlin.math.cos
import kotlin.math.sin

@OptIn(ExperimentalTextApi::class)
@Composable
fun VideoCanvas(
    currentTimeMs: Long,
    layers: List<EditorLayer>,
    selectedLayerId: String?,
    onSelectLayer: (String?) -> Unit,
    onMoveLayer: (id: String, x: Float, y: Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()
    
    // Filter layers that are currently active at this timestamp
    val activeLayers = layers.filter { layer ->
        currentTimeMs >= layer.startTimeMs && currentTimeMs <= (layer.startTimeMs + layer.durationMs)
    }.sortedBy { layer ->
        // Layer order: Audio (hidden), Effects on top, Text above Video, Video on bottom
        when (layer.type) {
            "VIDEO" -> 1
            "TEXT" -> 2
            "EFFECT" -> 3
            else -> 0
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .background(Color.Black)
            .fillMaxSize()
            .clipToBounds()
            .pointerInput(selectedLayerId, activeLayers) {
                detectDragGestures(
                    onDragStart = { offset ->
                        // Hit test to see if user tapped an active layer
                        val canvasWidth = size.width.toFloat()
                        val canvasHeight = size.height.toFloat()
                        
                        // Check text and video layers from top to bottom
                        val hitLayer = activeLayers.asReversed().find { layer ->
                            if (layer.type == "AUDIO" || layer.type == "EFFECT") return@find false
                            
                            // Calculate layer bounds
                            val absoluteX = canvasWidth / 2 + (layer.positionX * (canvasWidth / 2))
                            val absoluteY = canvasHeight / 2 + (layer.positionY * (canvasHeight / 2))
                            val layerW = 320.dp.toPx() * layer.scaleX
                            val layerH = 180.dp.toPx() * layer.scaleY
                            
                            offset.x >= (absoluteX - layerW / 2) && offset.x <= (absoluteX + layerW / 2) &&
                            offset.y >= (absoluteY - layerH / 2) && offset.y <= (absoluteY + layerH / 2)
                        }
                        
                        onSelectLayer(hitLayer?.id)
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        val selectedId = selectedLayerId ?: return@detectDragGestures
                        val layer = activeLayers.find { it.id == selectedId } ?: return@detectDragGestures
                        
                        val canvasWidth = size.width.toFloat()
                        val canvasHeight = size.height.toFloat()
                        
                        // Convert absolute pixel drag to relative -1f to 1f scale
                        val relativeDragX = (dragAmount.x / (canvasWidth / 2))
                        val relativeDragY = (dragAmount.y / (canvasHeight / 2))
                        
                        onMoveLayer(
                            selectedId,
                            (layer.positionX + relativeDragX).coerceIn(-1.5f, 1.5f),
                            (layer.positionY + relativeDragY).coerceIn(-1.5f, 1.5f)
                        )
                    }
                )
            }
    ) {
        val widthPx = constraints.maxWidth.toFloat()
        val heightPx = constraints.maxHeight.toFloat()

        Canvas(modifier = Modifier.fillMaxSize()) {
            // 1. Draw a clean studio workspace border/grid lines in the background
            drawBackgroundGrid(widthPx, heightPx)

            // 2. Draw active composite layers
            for (layer in activeLayers) {
                val absoluteX = widthPx / 2 + (layer.positionX * (widthPx / 2))
                val absoluteY = heightPx / 2 + (layer.positionY * (heightPx / 2))
                
                when (layer.type) {
                    "VIDEO" -> {
                        drawVideoLayer(layer, currentTimeMs, absoluteX, absoluteY, textMeasurer)
                    }
                    "TEXT" -> {
                        drawTextLayer(layer, absoluteX, absoluteY, textMeasurer)
                    }
                    "EFFECT" -> {
                        // Effects are full-screen overlays
                        drawFullScreenEffect(layer, currentTimeMs, widthPx, heightPx)
                    }
                }
            }

            // 3. Draw active full-screen overlay if an Adjustment layer is present
            val activeGlobalEffects = activeLayers.filter { it.type == "EFFECT" }
            for (effect in activeGlobalEffects) {
                drawFullScreenEffect(effect, currentTimeMs, widthPx, heightPx)
            }

            // 4. Draw transform overlay handles if a layer is selected
            selectedLayerId?.let { selId ->
                activeLayers.find { it.id == selId }?.let { selectedLayer ->
                    val absoluteX = widthPx / 2 + (selectedLayer.positionX * (widthPx / 2))
                    val absoluteY = heightPx / 2 + (selectedLayer.positionY * (heightPx / 2))
                    val layerW = 320.dp.toPx() * selectedLayer.scaleX
                    val layerH = 180.dp.toPx() * selectedLayer.scaleY
                    
                    drawTransformHandles(absoluteX, absoluteY, layerW, layerH, selectedLayer.rotation)
                }
            }
        }
    }
}

private fun DrawScope.drawBackgroundGrid(width: Float, height: Float) {
    val gridCount = 8
    val gridColor = Color(0xFF1F1F24)
    val stepX = width / gridCount
    val stepY = height / gridCount
    
    for (i in 1 until gridCount) {
        drawLine(gridColor, Offset(i * stepX, 0f), Offset(i * stepX, height), strokeWidth = 1f)
        drawLine(gridColor, Offset(0f, i * stepY), Offset(width, i * stepY), strokeWidth = 1f)
    }
}

@OptIn(ExperimentalTextApi::class)
private fun DrawScope.drawVideoLayer(
    layer: EditorLayer,
    currentTimeMs: Long,
    x: Float,
    y: Float,
    textMeasurer: TextMeasurer
) {
    val width = 320.dp.toPx() * layer.scaleX
    val height = 180.dp.toPx() * layer.scaleY
    val rotationRad = Math.toRadians(layer.rotation.toDouble()).toFloat()

    withTransform({
        translate(x, y)
        rotate(layer.rotation, pivot = Offset.Zero)
    }) {
        // Construct standard color matrix with HSL modifications
        val colorMatrix = ColorMatrix().apply {
            setToScale(layer.contrast, layer.contrast, layer.contrast, layer.opacity)
            // Apply exposure translation
            val exp = layer.exposure * 255f
            this[0, 4] = exp
            this[1, 4] = exp
            this[2, 4] = exp
            
            // Basic temperature adjustment (warm = red shift, cool = blue shift)
            this[0, 0] = this[0, 0] + layer.temperature * 0.15f
            this[2, 2] = this[2, 2] - layer.temperature * 0.15f
        }
        
        val paint = Paint().apply {
            colorFilter = ColorFilter.colorMatrix(colorMatrix)
            alpha = layer.opacity
        }

        // Draw video background card
        drawContext.canvas.save()
        
        // Procedural Animation renderers based on asset reference
        when (layer.mediaResIdOrUrl) {
            "synthwave_sunset" -> {
                drawProceduralSynthwave(width, height, currentTimeMs, paint, layer.colorFilterName)
            }
            "cyberpunk_city" -> {
                drawProceduralCyberpunk(width, height, currentTimeMs, paint, layer.colorFilterName)
            }
            "cosmic_nebula" -> {
                drawProceduralCosmic(width, height, currentTimeMs, paint, layer.colorFilterName)
            }
            "mystic_forest" -> {
                drawProceduralMystic(width, height, currentTimeMs, paint, layer.colorFilterName)
            }
            "cyberpunk_city_video" -> {
                drawProceduralCyberpunkVideo(width, height, currentTimeMs, paint, layer.colorFilterName)
            }
            "cosmic_nebula_video" -> {
                drawProceduralCosmicVideo(width, height, currentTimeMs, paint, layer.colorFilterName)
            }
            "dynamic_motion_waves_video" -> {
                drawProceduralMotionWaves(width, height, currentTimeMs, paint, layer.colorFilterName)
            }
            else -> {
                // Default abstract graphic cards
                drawRoundRect(
                    brush = Brush.linearGradient(listOf(StudioCard, StudioTrackBg)),
                    topLeft = Offset(-width / 2, -height / 2),
                    size = Size(width, height),
                    cornerRadius = CornerRadius(12f, 12f),
                    alpha = layer.opacity
                )
                
                val labelLayout = textMeasurer.measure(
                    text = layer.title,
                    style = TextStyle(color = TextMain, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                )
                drawText(
                    textLayoutResult = labelLayout,
                    topLeft = Offset(-labelLayout.size.width / 2f, -labelLayout.size.height / 2f)
                )
            }
        }
        
        drawContext.canvas.restore()
    }
}

@OptIn(ExperimentalTextApi::class)
private fun DrawScope.drawTextLayer(
    layer: EditorLayer,
    x: Float,
    y: Float,
    textMeasurer: TextMeasurer
) {
    withTransform({
        translate(x, y)
        rotate(layer.rotation, pivot = Offset.Zero)
        scale(layer.scaleX, layer.scaleY, pivot = Offset.Zero)
    }) {
        val textLayout = textMeasurer.measure(
            text = layer.textContent,
            style = TextStyle(
                color = AccentTeal.copy(alpha = layer.opacity),
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold,
                shadow = Shadow(Color.Black, Offset(2f, 2f), 4f)
            )
        )
        drawText(
            textLayoutResult = textLayout,
            topLeft = Offset(-textLayout.size.width / 2f, -textLayout.size.height / 2f)
        )
    }
}

private fun DrawScope.drawFullScreenEffect(
    effectLayer: EditorLayer,
    currentTimeMs: Long,
    width: Float,
    height: Float
) {
    // Render overlays (scanlines, glitches, vignettes) across the entire canvas size
    when (effectLayer.title) {
        "Retro VHS scanlines" -> {
            val scanLineSpacing = 12f
            val count = (height / scanLineSpacing).toInt()
            val offset = (currentTimeMs / 4 % scanLineSpacing.toInt()).toFloat()
            for (i in 0 until count) {
                drawLine(
                    color = Color.White.copy(alpha = 0.05f * effectLayer.opacity),
                    start = Offset(0f, i * scanLineSpacing + offset),
                    end = Offset(width, i * scanLineSpacing + offset),
                    strokeWidth = 2f
                )
            }
            // Add purple chromatic tint
            drawRect(
                color = Color(0x11FF00FF).copy(alpha = 0.08f * effectLayer.opacity),
                topLeft = Offset.Zero,
                size = Size(width, height)
            )
        }
        "Cyberpunk glitch leak" -> {
            // Procedural flashing cyan/magenta bar bands representing classic glitch leak
            if ((currentTimeMs / 300) % 2 == 0L) {
                val glitchY = (currentTimeMs / 2) % height
                drawRect(
                    color = AccentMagenta.copy(alpha = 0.2f * effectLayer.opacity),
                    topLeft = Offset(0f, glitchY),
                    size = Size(width, 40f)
                )
                drawRect(
                    color = AccentTeal.copy(alpha = 0.25f * effectLayer.opacity),
                    topLeft = Offset(0f, (glitchY + 120f) % height),
                    size = Size(width, 15f)
                )
            }
        }
        "Cinematic film grain" -> {
            // Simulate organic cinematic grain overlay by drawing subtle randomly distributed particles
            val randomSeed = (currentTimeMs / 16).toInt()
            for (i in 0..15) {
                val rx = ((randomSeed * 37 + i * 21) % width.toInt()).toFloat()
                val ry = ((randomSeed * 17 + i * 43) % height.toInt()).toFloat()
                drawCircle(
                    color = Color.White.copy(alpha = 0.15f * effectLayer.opacity),
                    radius = 2.5f,
                    center = Offset(rx, ry)
                )
            }
        }
    }
}

private fun DrawScope.drawProceduralSynthwave(
    w: Float, h: Float, timeMs: Long, paint: Paint, filter: String
) {
    // Synthwave Sun + Grid road
    val bgBrush = Brush.verticalGradient(listOf(Color(0xFF0F0624), Color(0xFF1E0E3B)))
    drawRoundRect(
        brush = bgBrush,
        topLeft = Offset(-w / 2, -h / 2),
        size = Size(w, h),
        cornerRadius = CornerRadius(12f, 12f)
    )
    
    // Draw Sun
    val sunRadius = h * 0.3f
    val sunY = -h * 0.05f
    val appliedSunColor = when(filter) {
        "Retro" -> AccentMagenta
        "Cyberpunk" -> AccentTeal
        "B&W" -> Color.Gray
        else -> Color(0xFFFF5E00)
    }
    
    drawCircle(
        color = appliedSunColor,
        radius = sunRadius,
        center = Offset(0f, sunY)
    )
    
    // Sun slices
    val sliceSpacing = 16f
    val sliceCount = 8
    for (i in 0 until sliceCount) {
        val sy = sunY + sunRadius - (i * sliceSpacing)
        if (sy > sunY) {
            drawLine(
                color = Color(0xFF0F0624),
                start = Offset(-sunRadius, sy),
                end = Offset(sunRadius, sy),
                strokeWidth = 3f
            )
        }
    }

    // Perspective wireframe grid
    val gridYStart = h * 0.15f
    val gridYEnd = h / 2
    val lineCount = 12
    for (i in 0..lineCount) {
        val progress = i.toFloat() / lineCount
        val xStart = -w / 6 + (progress * w / 3)
        val xEnd = -w / 2 - 50f + (progress * (w + 100f))
        drawLine(
            color = AccentTeal.copy(alpha = 0.4f),
            start = Offset(xStart, gridYStart),
            end = Offset(xEnd, gridYEnd),
            strokeWidth = 2.5f
        )
    }
    
    // Sliding horizon gridlines
    val scrollSpeed = 0.05f
    val scrollOffset = (timeMs * scrollSpeed) % 40f
    for (i in 0..10) {
        val gy = gridYStart + (i * 18f) + scrollOffset
        if (gy < gridYEnd) {
            drawLine(
                color = AccentTeal.copy(alpha = 0.25f),
                start = Offset(-w / 2, gy),
                end = Offset(w / 2, gy),
                strokeWidth = 1.5f
            )
        }
    }
}

private fun DrawScope.drawProceduralCyberpunk(
    w: Float, h: Float, timeMs: Long, paint: Paint, filter: String
) {
    // Dark blueprint canvas with skyscrapers and neon rain
    val bgBrush = Brush.verticalGradient(listOf(Color(0xFF080B10), Color(0xFF0C101B)))
    drawRoundRect(
        brush = bgBrush,
        topLeft = Offset(-w / 2, -h / 2),
        size = Size(w, h),
        cornerRadius = CornerRadius(12f, 12f)
    )

    val skyscraperColor = Color(0xFF131A26)
    // Draw simple background blocks (buildings)
    drawRect(skyscraperColor, Offset(-w / 2 + 20f, -10f), Size(50f, h / 2 + 10f))
    drawRect(skyscraperColor, Offset(-w / 2 + 90f, -50f), Size(65f, h / 2 + 50f))
    drawRect(skyscraperColor, Offset(10f, -70f), Size(80f, h / 2 + 70f))
    drawRect(skyscraperColor, Offset(110f, -30f), Size(50f, h / 2 + 30f))

    // Neon signs/lines
    val neonColor = if (filter == "Cyberpunk") AccentMagenta else AccentTeal
    drawLine(neonColor, Offset(-w / 2 + 120f, -40f), Offset(-w / 2 + 120f, 20f), strokeWidth = 3f)
    drawLine(AccentYellow, Offset(50f, -60f), Offset(50f, -10f), strokeWidth = 3f)

    // Falling rain vectors
    val speed = 0.25f
    val rainCount = 14
    for (i in 0 until rainCount) {
        val rx = ((-w / 2 + (i * 31)) % w) - w / 2
        val ry = ((-h / 2 + (i * 17) + (timeMs * speed).toInt()) % h) - h / 2
        drawLine(
            color = AccentBlue.copy(alpha = 0.7f),
            start = Offset(rx, ry),
            end = Offset(rx - 5f, ry + 15f),
            strokeWidth = 2f
        )
    }
}

private fun DrawScope.drawProceduralCosmic(
    w: Float, h: Float, timeMs: Long, paint: Paint, filter: String
) {
    // Beautiful celestial starfield with nebulas
    val bgColors = listOf(Color(0xFF01020A), Color(0xFF0D0214), Color(0xFF030E1F))
    drawRoundRect(
        brush = Brush.radialGradient(bgColors, radius = w),
        topLeft = Offset(-w / 2, -h / 2),
        size = Size(w, h),
        cornerRadius = CornerRadius(12f, 12f)
    )

    // Nebulous cosmic glow center pulsing
    val scalePulse = 1f + 0.15f * sin(timeMs.toFloat() / 1200f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(AccentMagenta.copy(alpha = 0.25f), Color.Transparent),
            radius = h * 0.4f * scalePulse
        ),
        radius = h * 0.4f * scalePulse,
        center = Offset(-w * 0.1f, -h * 0.05f)
    )

    // Star points twinkling
    for (i in 0..30) {
        val sx = (Math.sin((i * 45).toDouble()).toFloat() * (w / 2.2f))
        val sy = (Math.cos((i * 87).toDouble()).toFloat() * (h / 2.2f))
        val twinkleAlpha = 0.3f + 0.7f * (0.5f + 0.5f * sin((timeMs / 200f) + i))
        drawCircle(
            color = Color.White.copy(alpha = twinkleAlpha),
            radius = if (i % 5 == 0) 2.5f else 1.2f,
            center = Offset(sx, sy)
        )
    }
}

private fun DrawScope.drawProceduralMystic(
    w: Float, h: Float, timeMs: Long, paint: Paint, filter: String
) {
    // Mystic organic layout with glowing leaves and spores drifting
    val bgBrush = Brush.verticalGradient(listOf(Color(0xFF051610), Color(0xFF0A2B20)))
    drawRoundRect(
        brush = bgBrush,
        topLeft = Offset(-w / 2, -h / 2),
        size = Size(w, h),
        cornerRadius = CornerRadius(12f, 12f)
    )

    // Giant backdrop plant leaves using simple curves
    val plantColor = Color(0xFF134533)
    drawCircle(plantColor, radius = h * 0.5f, center = Offset(-w / 2, h / 2))
    drawCircle(plantColor, radius = h * 0.35f, center = Offset(w / 2, h / 3))

    // Drifting spores/fireflies floating up
    for (i in 0..12) {
        val sx = ((-w / 2 + (i * 35f)) % w) - w / 2
        val sy = ((h / 2 - (i * 19f) - (timeMs * 0.03f)) % h) - h / 2
        val pulse = 0.4f + 0.6f * (0.5f + 0.5f * sin((timeMs / 150f) + i))
        drawCircle(
            color = AccentTeal.copy(alpha = pulse),
            radius = 4f,
            center = Offset(sx, sy)
        )
        drawCircle(
            color = AccentYellow.copy(alpha = pulse * 0.3f),
            radius = 10f,
            center = Offset(sx, sy)
        )
    }
}

private fun DrawScope.drawProceduralCyberpunkVideo(
    w: Float, h: Float, timeMs: Long, paint: Paint, filter: String
) {
    drawProceduralCyberpunk(w, h, timeMs, paint, filter)
    // Add flashing cyber bars
    drawRect(
        color = AccentTeal.copy(alpha = 0.15f),
        topLeft = Offset(-w / 2, -h / 2 + 10f),
        size = Size(w, 20f)
    )
}

private fun DrawScope.drawProceduralCosmicVideo(
    w: Float, h: Float, timeMs: Long, paint: Paint, filter: String
) {
    drawProceduralCosmic(w, h, timeMs, paint, filter)
    // Add pulsing laser line
    val pulseX = (sin(timeMs / 400f) * (w / 2))
    drawLine(
        color = AccentMagenta.copy(alpha = 0.5f),
        start = Offset(pulseX, -h / 2),
        end = Offset(pulseX, h / 2),
        strokeWidth = 3f
    )
}

private fun DrawScope.drawProceduralMotionWaves(
    w: Float, h: Float, timeMs: Long, paint: Paint, filter: String
) {
    // Beautiful math flow waves
    drawRoundRect(
        color = Color(0xFF0F172A),
        topLeft = Offset(-w / 2, -h / 2),
        size = Size(w, h),
        cornerRadius = CornerRadius(12f, 12f)
    )

    // Render sinewaves
    val waveSteps = 80
    val waveStepWidth = w / waveSteps
    val points = mutableListOf<Offset>()
    
    for (i in 0..waveSteps) {
        val wx = -w / 2 + (i * waveStepWidth)
        val phase = timeMs * 0.005f
        val wy = sin((i * 0.1f) + phase) * (h * 0.25f)
        points.add(Offset(wx, wy))
    }

    for (i in 0 until points.size - 1) {
        drawLine(
            color = AccentTeal,
            start = points[i],
            end = points[i + 1],
            strokeWidth = 4f
        )
        drawLine(
            color = AccentMagenta.copy(alpha = 0.5f),
            start = Offset(points[i].x, points[i].y + 15f),
            end = Offset(points[i + 1].x, points[i + 1].y + 15f),
            strokeWidth = 2f
        )
    }
}

private fun DrawScope.drawTransformHandles(
    x: Float,
    y: Float,
    w: Float,
    h: Float,
    rotation: Float
) {
    withTransform({
        translate(x, y)
        rotate(rotation, pivot = Offset.Zero)
    }) {
        // Draw dashed bounding box
        drawRoundRect(
            color = AccentTeal,
            topLeft = Offset(-w / 2, -h / 2),
            size = Size(w, h),
            cornerRadius = CornerRadius(8f, 8f),
            style = Stroke(width = 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(15f, 10f), 0f))
        )

        // Draw solid corners representing adjustment points
        val handleSize = 12.dp.toPx()
        val locations = listOf(
            Offset(-w / 2, -h / 2), // Top-Left
            Offset(w / 2, -h / 2),  // Top-Right
            Offset(-w / 2, h / 2),  // Bottom-Left
            Offset(w / 2, h / 2)    // Bottom-Right
        )
        
        for (corner in locations) {
            drawCircle(
                color = Color.White,
                radius = handleSize / 2f,
                center = corner
            )
            drawCircle(
                color = AccentTeal,
                radius = handleSize / 2f,
                center = corner,
                style = Stroke(width = 2.dp.toPx())
            )
        }
    }
}
