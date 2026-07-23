package com.example.ui.components

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.service.AiGenResult
import com.example.ui.theme.*
import com.example.viewmodel.UploadedMedia

@Composable
fun MediaLibraryPanel(
    onAddMedia: (type: String, title: String, mediaRef: String) -> Unit,
    uploadedMediaList: List<UploadedMedia>,
    onUploadMedia: (name: String, type: String, durationMs: Long, thumbnailUri: String, mediaRef: String) -> Unit,
    aiGenImageResult: AiGenResult,
    aiGenVideoResult: AiGenResult,
    onGenerateImage: (String) -> Unit,
    onGenerateVideo: (String) -> Unit,
    onApplyBeatSync: () -> Unit,
    onAutoCaptions: () -> Unit,
    hasAudioLayer: Boolean,
    hasSelectedLayer: Boolean,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableStateOf(0) }
    val tabs = listOf("Project Media", "Pro Templates", "Stock Media", "AI Tool Center")
    var showUploadDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .background(StudioCharcoal)
            .border(0.5.dp, StudioBlack)
            .padding(8.dp)
    ) {
        // --- Tab Header Row ---
        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = Color.Transparent,
            contentColor = AccentTeal,
            divider = {}
        ) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    modifier = Modifier.testTag("tab_$index")
                ) {
                    Box(modifier = Modifier.padding(vertical = 10.dp)) {
                        Text(
                            text = title,
                            fontSize = 10.sp,
                            fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Medium,
                            color = if (selectedTab == index) TextMain else TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // --- Tab Content Box ---
        Box(modifier = Modifier.weight(1f)) {
            when (selectedTab) {
                0 -> ProjectMediaTab(
                    uploadedMediaList = uploadedMediaList,
                    onAddMedia = onAddMedia,
                    onUploadMedia = onUploadMedia,
                    onUploadClick = { showUploadDialog = true }
                )
                1 -> ProTemplatesTab(onAddMedia)
                2 -> StockMediaTab(onAddMedia)
                3 -> AiToolCenterTab(
                    aiGenImageResult = aiGenImageResult,
                    aiGenVideoResult = aiGenVideoResult,
                    onGenerateImage = onGenerateImage,
                    onGenerateVideo = onGenerateVideo,
                    onAutoCaptions = onAutoCaptions,
                    onApplyBeatSync = onApplyBeatSync,
                    hasAudioLayer = hasAudioLayer,
                    hasSelectedLayer = hasSelectedLayer
                )
            }
        }
    }

    if (showUploadDialog) {
        UploadDialog(
            onDismiss = { showUploadDialog = false },
            onUpload = onUploadMedia
        )
    }
}

// --- 1. Project Media Tab (Grid of Uploads & Upload Button) ---
@Composable
fun ProjectMediaTab(
    uploadedMediaList: List<UploadedMedia>,
    onAddMedia: (type: String, title: String, mediaRef: String) -> Unit,
    onUploadMedia: (name: String, type: String, durationMs: Long, thumbnailUri: String, mediaRef: String) -> Unit,
    onUploadClick: () -> Unit
) {
    val context = LocalContext.current
    val contentResolver = context.contentResolver

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents()
    ) { uris: List<Uri> ->
        uris.forEach { uri ->
            var fileName = "Gallery_Media_${System.currentTimeMillis() % 10000}"
            var type = "IMAGE"
            var durationMs = 0L

            val mimeType = try { contentResolver.getType(uri) } catch (e: Exception) { null }
            if (mimeType != null) {
                when {
                    mimeType.startsWith("video/") -> {
                        type = "VIDEO"
                        durationMs = 5000L
                    }
                    mimeType.startsWith("audio/") -> {
                        type = "AUDIO"
                        durationMs = 10000L
                    }
                    mimeType.startsWith("image/") -> {
                        type = "IMAGE"
                        durationMs = 0L
                    }
                }
            }

            try {
                contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIndex != -1 && cursor.moveToFirst()) {
                        val displayName = cursor.getString(nameIndex)
                        if (!displayName.isNullOrBlank()) {
                            fileName = displayName
                            val lower = displayName.lowercase()
                            if (lower.endsWith(".mp4") || lower.endsWith(".mov") || lower.endsWith(".mkv") || lower.endsWith(".webm") || lower.endsWith(".avi") || lower.endsWith(".3gp")) {
                                type = "VIDEO"
                            } else if (lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".png") || lower.endsWith(".webp") || lower.endsWith(".gif") || lower.endsWith(".bmp")) {
                                type = "IMAGE"
                                durationMs = 0L
                            } else if (lower.endsWith(".mp3") || lower.endsWith(".wav") || lower.endsWith(".m4a") || lower.endsWith(".aac") || lower.endsWith(".ogg")) {
                                type = "AUDIO"
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }

            if (type == "VIDEO" || type == "AUDIO") {
                try {
                    val retriever = android.media.MediaMetadataRetriever()
                    retriever.setDataSource(context, uri)
                    val dur = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)
                    dur?.toLongOrNull()?.let {
                        if (it > 0) durationMs = it
                    }
                    retriever.release()
                } catch (e: Exception) {
                    if (type == "VIDEO") durationMs = 5000L else durationMs = 10000L
                }
            }

            onUploadMedia(
                fileName,
                type,
                if (type == "IMAGE") 0L else durationMs,
                uri.toString(),
                uri.toString()
            )
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Hero Primary CTA for Device / Gallery Upload
        Button(
            onClick = { galleryLauncher.launch("image/*, video/*, audio/*") },
            colors = ButtonDefaults.buttonColors(containerColor = AccentTeal, contentColor = StudioBlack),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
                .testTag("upload_gallery_button")
        ) {
            Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("📱 Upload from Device / Gallery", fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Quick Pickers Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            OutlinedButton(
                onClick = { galleryLauncher.launch("video/*") },
                colors = ButtonDefaults.outlinedButtonColors(contentColor = TextMain),
                border = BorderStroke(0.5.dp, AccentTeal),
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                modifier = Modifier.weight(1f).height(26.dp)
            ) {
                Icon(Icons.Default.Movie, contentDescription = null, modifier = Modifier.size(11.dp), tint = AccentTeal)
                Spacer(modifier = Modifier.width(3.dp))
                Text("Videos", fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
            }

            OutlinedButton(
                onClick = { galleryLauncher.launch("image/*") },
                colors = ButtonDefaults.outlinedButtonColors(contentColor = TextMain),
                border = BorderStroke(0.5.dp, AccentYellow),
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                modifier = Modifier.weight(1f).height(26.dp)
            ) {
                Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(11.dp), tint = AccentYellow)
                Spacer(modifier = Modifier.width(3.dp))
                Text("Photos", fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
            }

            OutlinedButton(
                onClick = { galleryLauncher.launch("audio/*") },
                colors = ButtonDefaults.outlinedButtonColors(contentColor = TextMain),
                border = BorderStroke(0.5.dp, AccentMagenta),
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                modifier = Modifier.weight(1f).height(26.dp)
            ) {
                Icon(Icons.Default.MusicNote, contentDescription = null, modifier = Modifier.size(11.dp), tint = AccentMagenta)
                Spacer(modifier = Modifier.width(3.dp))
                Text("Audio", fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
            }

            OutlinedButton(
                onClick = onUploadClick,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = TextMain),
                border = BorderStroke(0.5.dp, Color.Gray),
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                modifier = Modifier.weight(1f).height(26.dp)
            ) {
                Icon(Icons.Default.MoreHoriz, contentDescription = null, modifier = Modifier.size(11.dp), tint = Color.LightGray)
                Spacer(modifier = Modifier.width(3.dp))
                Text("Presets", fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (uploadedMediaList.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.FolderOpen, contentDescription = null, tint = TextMuted, modifier = Modifier.size(36.dp))
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("No local media uploaded yet", color = TextMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Text("Tap 'Upload from Device / Gallery' to pick videos & photos.", color = Color.Gray, fontSize = 9.sp, textAlign = TextAlign.Center)
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(uploadedMediaList) { media ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = StudioCard),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(0.5.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(8.dp))
                    ) {
                        Column(modifier = Modifier.padding(6.dp)) {
                            // Thumbnail / Image Representation
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(65.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(StudioBlack),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = when (media.type) {
                                        "VIDEO" -> Icons.Default.Movie
                                        "AUDIO" -> Icons.Default.MusicNote
                                        else -> Icons.Default.Image
                                    },
                                    contentDescription = null,
                                    tint = if (media.isAiGenerated) AccentMagenta else AccentTeal,
                                    modifier = Modifier.size(24.dp)
                                )

                                if (media.thumbnailUri.startsWith("content://") || media.thumbnailUri.startsWith("file://") || media.thumbnailUri.startsWith("http")) {
                                    AsyncImage(
                                        model = ImageRequest.Builder(LocalContext.current)
                                            .data(media.thumbnailUri)
                                            .crossfade(true)
                                            .build(),
                                        contentDescription = media.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }

                                // Duration Tag
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(4.dp)
                                        .background(Color.Black.copy(alpha = 0.75f), RoundedCornerShape(4.dp))
                                        .padding(horizontal = 4.dp, vertical = 1.dp)
                                ) {
                                    Text(
                                        text = if (media.type == "IMAGE") "IMAGE" else "${media.durationMs / 1000}s",
                                        color = TextMain,
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                // AI or GALLERY Badge
                                if (media.isAiGenerated) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .padding(4.dp)
                                            .background(AccentMagenta, RoundedCornerShape(4.dp))
                                            .padding(horizontal = 4.dp, vertical = 1.dp)
                                    ) {
                                        Text(
                                            text = "AI",
                                            color = StudioBlack,
                                            fontSize = 7.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }
                                } else if (media.thumbnailUri.startsWith("content://")) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .padding(4.dp)
                                            .background(AccentTeal, RoundedCornerShape(4.dp))
                                            .padding(horizontal = 4.dp, vertical = 1.dp)
                                    ) {
                                        Text(
                                            text = "GALLERY",
                                            color = StudioBlack,
                                            fontSize = 7.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(4.dp))

                            Text(
                                text = media.name,
                                color = TextMain,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            Spacer(modifier = Modifier.height(4.dp))

                            Button(
                                onClick = { onAddMedia(media.type, media.name, media.mediaRef) },
                                colors = ButtonDefaults.buttonColors(containerColor = StudioBlack, contentColor = AccentTeal),
                                contentPadding = PaddingValues(0.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(24.dp)
                            ) {
                                Text("+ ADD", fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

// --- 2. Pro Templates Tab ---
@Composable
fun ProTemplatesTab(
    onAddMedia: (type: String, title: String, mediaRef: String) -> Unit
) {
    val templates = listOf(
        TemplateItem("Synthwave Neon Opener", "VIDEO", "synthwave_sunset", Icons.Default.WbSunny, AccentMagenta, "Retro preset grading with procedural neon suns."),
        TemplateItem("Cyberpunk Intro Cut", "VIDEO", "cyberpunk_city", Icons.Default.LocationCity, AccentTeal, "High-density glitch filters and strobe transitions."),
        TemplateItem("Cosmic Nebula Backdrop", "VIDEO", "cosmic_nebula", Icons.Default.BlurOn, AccentBlue, "Abstract deep space color fields and organic particles."),
        TemplateItem("Lofi Forest Walk", "VIDEO", "mystic_forest", Icons.Default.Landscape, AccentYellow, "Chilled warm tint grading with slow organic pacing.")
    )

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Text("Pro Transition Templates", color = TextMain, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text("One-click functional project compositions with presets applied.", color = TextMuted, fontSize = 9.sp)
            Spacer(modifier = Modifier.height(4.dp))
        }

        items(templates) { template ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(StudioCard, RoundedCornerShape(8.dp))
                    .border(0.5.dp, Color.White.copy(alpha = 0.05f), RoundedCornerShape(8.dp))
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(template.accentColor.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(template.icon, contentDescription = null, tint = template.accentColor, modifier = Modifier.size(20.dp))
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(template.name, color = TextMain, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text(template.description, color = TextMuted, fontSize = 8.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                Spacer(modifier = Modifier.width(4.dp))

                Button(
                    onClick = { onAddMedia(template.type, template.name, template.mediaRef) },
                    colors = ButtonDefaults.buttonColors(containerColor = StudioBlack, contentColor = AccentTeal),
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier.height(28.dp)
                ) {
                    Text("USE", fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

// --- 3. Stock Media Tab ---
@Composable
fun StockMediaTab(
    onAddMedia: (type: String, title: String, mediaRef: String) -> Unit
) {
    val stockAudioAndClips = listOf(
        StockClip("Cyberpunk Synth Beats", "AUDIO", "cyberpunk_audio", Icons.Default.MusicNote, AccentTeal, "Sound Effect (12s)"),
        StockClip("Acoustic Chill Acoustic", "AUDIO", "acoustic_audio", Icons.Default.MusicNote, AccentBlue, "Background Theme (10s)"),
        StockClip("Cinematic Swish Transition", "AUDIO", "swish_sfx", Icons.Default.VolumeUp, AccentYellow, "SFX (2s)"),
        StockClip("Vinyl Crackle Loop", "AUDIO", "vinyl_sfx", Icons.Default.Audiotrack, AccentMagenta, "Overlay Loop (15s)")
    )

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Text("Stock Sound Effects & Music", color = TextMain, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text("Import professional audio tracks and transient overlays to your sound timeline.", color = TextMuted, fontSize = 9.sp)
            Spacer(modifier = Modifier.height(4.dp))
        }

        items(stockAudioAndClips) { clip ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(StudioCard, RoundedCornerShape(8.dp))
                    .border(0.5.dp, Color.White.copy(alpha = 0.05f), RoundedCornerShape(8.dp))
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(clip.accentColor.copy(alpha = 0.1f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(clip.icon, contentDescription = null, tint = clip.accentColor, modifier = Modifier.size(18.dp))
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(clip.name, color = TextMain, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text(clip.category, color = TextMuted, fontSize = 8.sp)
                    }
                }

                Button(
                    onClick = { onAddMedia(clip.type, clip.name, clip.mediaRef) },
                    colors = ButtonDefaults.buttonColors(containerColor = StudioBlack, contentColor = AccentBlue),
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier.height(26.dp)
                ) {
                    Text("+ ADD", fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

// --- 4. AI Tool Center Tab ---
@Composable
fun AiToolCenterTab(
    aiGenImageResult: AiGenResult,
    aiGenVideoResult: AiGenResult,
    onGenerateImage: (String) -> Unit,
    onGenerateVideo: (String) -> Unit,
    onAutoCaptions: () -> Unit,
    onApplyBeatSync: () -> Unit,
    hasAudioLayer: Boolean,
    hasSelectedLayer: Boolean
) {
    var imagePrompt by remember { mutableStateOf("Neon futuristic sports car driving on grid road, synthwave retro art") }
    var videoPrompt by remember { mutableStateOf("Slow motion ink drop spreading in clear water, photorealistic 4k") }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Text("AI Production & Editing Suite", color = TextMain, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text("Automate creation of media and subtitle layers using professional models.", color = TextMuted, fontSize = 9.sp)
        }

        // Text-to-Image
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(StudioCard, RoundedCornerShape(8.dp))
                    .padding(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Image, contentDescription = null, tint = AccentTeal, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("AI Text-to-Image (DALL-E 3 / Imagen)", color = TextMain, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(6.dp))

                OutlinedTextField(
                    value = imagePrompt,
                    onValueChange = { imagePrompt = it },
                    textStyle = TextStyle(color = TextMain, fontSize = 10.sp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AccentTeal,
                        unfocusedBorderColor = Color.DarkGray,
                        focusedContainerColor = StudioBlack,
                        unfocusedContainerColor = StudioBlack
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(55.dp)
                )
                Spacer(modifier = Modifier.height(6.dp))

                when (aiGenImageResult) {
                    is AiGenResult.Idle -> {
                        Button(
                            onClick = { onGenerateImage(imagePrompt) },
                            colors = ButtonDefaults.buttonColors(containerColor = AccentTeal, contentColor = StudioBlack),
                            modifier = Modifier.fillMaxWidth().height(28.dp),
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Text("Generate Image & Register", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    is AiGenResult.Loading -> {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                            CircularProgressIndicator(color = AccentTeal, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(aiGenImageResult.statusText, color = AccentTeal, fontSize = 9.sp, textAlign = TextAlign.Center)
                        }
                    }
                    is AiGenResult.Success -> {
                        Text("Success! Generated image added to Project Media.", color = AccentTeal, fontSize = 9.sp)
                    }
                    is AiGenResult.Error -> {
                        Text("Error: ${aiGenImageResult.errorMessage}", color = AccentMagenta, fontSize = 9.sp)
                    }
                }
            }
        }

        // Text-to-Video
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(StudioCard, RoundedCornerShape(8.dp))
                    .padding(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Movie, contentDescription = null, tint = AccentMagenta, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("AI Text-to-Video (Veo / Runway Gen-2)", color = TextMain, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(6.dp))

                OutlinedTextField(
                    value = videoPrompt,
                    onValueChange = { videoPrompt = it },
                    textStyle = TextStyle(color = TextMain, fontSize = 10.sp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AccentMagenta,
                        unfocusedBorderColor = Color.DarkGray,
                        focusedContainerColor = StudioBlack,
                        unfocusedContainerColor = StudioBlack
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(55.dp)
                )
                Spacer(modifier = Modifier.height(6.dp))

                when (aiGenVideoResult) {
                    is AiGenResult.Idle -> {
                        Button(
                            onClick = { onGenerateVideo(videoPrompt) },
                            colors = ButtonDefaults.buttonColors(containerColor = AccentMagenta, contentColor = StudioBlack),
                            modifier = Modifier.fillMaxWidth().height(28.dp),
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Text("Generate Video & Register", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    is AiGenResult.Loading -> {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                            CircularProgressIndicator(color = AccentMagenta, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(aiGenVideoResult.statusText, color = AccentMagenta, fontSize = 9.sp, textAlign = TextAlign.Center)
                        }
                    }
                    is AiGenResult.Success -> {
                        Text("Success! Generated video added to Project Media.", color = AccentTeal, fontSize = 9.sp)
                    }
                    is AiGenResult.Error -> {
                        Text("Error: ${aiGenVideoResult.errorMessage}", color = AccentMagenta, fontSize = 9.sp)
                    }
                }
            }
        }

        // Auto Captions Whisper
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(StudioCard, RoundedCornerShape(8.dp))
                    .padding(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.TextFields, contentDescription = null, tint = AccentYellow, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Auto Subtitles (Whisper AI)", color = TextMain, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text("Transcribes audio tracks and aligns subtitle cards directly above video layers.", color = TextMuted, fontSize = 8.sp)
                Spacer(modifier = Modifier.height(8.dp))

                Button(
                    onClick = onAutoCaptions,
                    enabled = hasSelectedLayer,
                    colors = ButtonDefaults.buttonColors(containerColor = AccentYellow, contentColor = StudioBlack),
                    modifier = Modifier.fillMaxWidth().height(28.dp),
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Text(
                        text = if (hasSelectedLayer) "Generate Auto-Captions" else "Select a Clip on Timeline",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Beat-Sync Alignment
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(StudioCard, RoundedCornerShape(8.dp))
                    .padding(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = AccentTeal, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Peak Beat-Sync Engine", color = TextMain, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text("Aligns timeline cuts to bass/melody drops for musical edits.", color = TextMuted, fontSize = 8.sp)
                Spacer(modifier = Modifier.height(8.dp))

                Button(
                    onClick = onApplyBeatSync,
                    enabled = hasAudioLayer,
                    colors = ButtonDefaults.buttonColors(containerColor = AccentTeal, contentColor = StudioBlack),
                    modifier = Modifier.fillMaxWidth().height(28.dp),
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Text(
                        text = if (hasAudioLayer) "Apply Beat-Sync Cuts" else "Import Audio Track First",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

// --- Upload Simulation & Device Gallery Dialog ---
@Composable
fun UploadDialog(
    onDismiss: () -> Unit,
    onUpload: (name: String, type: String, durationMs: Long, thumbnailUri: String, mediaRef: String) -> Unit
) {
    val context = LocalContext.current
    val contentResolver = context.contentResolver

    var customName by remember { mutableStateOf("Vlog Beach.mp4") }
    var selectedType by remember { mutableStateOf("VIDEO") }
    var customDurationSec by remember { mutableStateOf("6") }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents()
    ) { uris: List<Uri> ->
        uris.forEach { uri ->
            var fileName = "Gallery_Media_${System.currentTimeMillis() % 10000}"
            var type = "IMAGE"
            var durationMs = 0L

            val mimeType = try { contentResolver.getType(uri) } catch (e: Exception) { null }
            if (mimeType != null) {
                when {
                    mimeType.startsWith("video/") -> {
                        type = "VIDEO"
                        durationMs = 5000L
                    }
                    mimeType.startsWith("audio/") -> {
                        type = "AUDIO"
                        durationMs = 10000L
                    }
                    mimeType.startsWith("image/") -> {
                        type = "IMAGE"
                        durationMs = 0L
                    }
                }
            }

            try {
                contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIndex != -1 && cursor.moveToFirst()) {
                        val displayName = cursor.getString(nameIndex)
                        if (!displayName.isNullOrBlank()) {
                            fileName = displayName
                            val lower = displayName.lowercase()
                            if (lower.endsWith(".mp4") || lower.endsWith(".mov") || lower.endsWith(".mkv") || lower.endsWith(".webm") || lower.endsWith(".avi") || lower.endsWith(".3gp")) {
                                type = "VIDEO"
                            } else if (lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".png") || lower.endsWith(".webp") || lower.endsWith(".gif") || lower.endsWith(".bmp")) {
                                type = "IMAGE"
                                durationMs = 0L
                            } else if (lower.endsWith(".mp3") || lower.endsWith(".wav") || lower.endsWith(".m4a") || lower.endsWith(".aac") || lower.endsWith(".ogg")) {
                                type = "AUDIO"
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }

            if (type == "VIDEO" || type == "AUDIO") {
                try {
                    val retriever = android.media.MediaMetadataRetriever()
                    retriever.setDataSource(context, uri)
                    val dur = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)
                    dur?.toLongOrNull()?.let {
                        if (it > 0) durationMs = it
                    }
                    retriever.release()
                } catch (e: Exception) {
                    if (type == "VIDEO") durationMs = 5000L else durationMs = 10000L
                }
            }

            onUpload(
                fileName,
                type,
                if (type == "IMAGE") 0L else durationMs,
                uri.toString(),
                uri.toString()
            )
        }
        if (uris.isNotEmpty()) {
            onDismiss()
        }
    }

    val presetFiles = listOf(
        PresetUpload("My Skate Jump.mp4", "VIDEO", 5000L, "stock_skate", "skate_ref"),
        PresetUpload("Drone Forest Cinematic.mp4", "VIDEO", 8000L, "stock_forest", "forest_ref"),
        PresetUpload("Beat Drop Remix.wav", "AUDIO", 10000L, "stock_audio", "melody_ref"),
        PresetUpload("Selfie Portrait.jpg", "IMAGE", 0L, "stock_logo", "logo_ref")
    )

    Dialog(onDismissRequest = onDismiss) {
        Card(
            colors = CardDefaults.cardColors(containerColor = StudioCharcoal),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
                .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Upload Media Asset", color = TextMain, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(10.dp))

                // Section 1: Phone Gallery Picker
                Text("📱 Device Gallery Import:", color = AccentTeal, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))

                Button(
                    onClick = { galleryLauncher.launch("image/*, video/*, audio/*") },
                    colors = ButtonDefaults.buttonColors(containerColor = AccentTeal, contentColor = StudioBlack),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth().height(36.dp)
                ) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Select Photos & Videos from Gallery", fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    OutlinedButton(
                        onClick = { galleryLauncher.launch("video/*") },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = TextMain),
                        border = BorderStroke(0.5.dp, AccentTeal),
                        modifier = Modifier.weight(1f).height(28.dp),
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Icon(Icons.Default.Movie, contentDescription = null, modifier = Modifier.size(11.dp), tint = AccentTeal)
                        Spacer(modifier = Modifier.width(3.dp))
                        Text("Videos", fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = { galleryLauncher.launch("image/*") },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = TextMain),
                        border = BorderStroke(0.5.dp, AccentYellow),
                        modifier = Modifier.weight(1f).height(28.dp),
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(11.dp), tint = AccentYellow)
                        Spacer(modifier = Modifier.width(3.dp))
                        Text("Photos", fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = { galleryLauncher.launch("audio/*") },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = TextMain),
                        border = BorderStroke(0.5.dp, AccentMagenta),
                        modifier = Modifier.weight(1f).height(28.dp),
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Icon(Icons.Default.MusicNote, contentDescription = null, modifier = Modifier.size(11.dp), tint = AccentMagenta)
                        Spacer(modifier = Modifier.width(3.dp))
                        Text("Audio", fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Divider(color = Color.DarkGray)
                Spacer(modifier = Modifier.height(10.dp))

                // Section 2: Presets
                Text("Pick a high-quality preset clip:", color = TextMuted, fontSize = 10.sp)
                Spacer(modifier = Modifier.height(6.dp))

                presetFiles.forEach { preset ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                            .background(StudioCard, RoundedCornerShape(8.dp))
                            .clickable {
                                onUpload(preset.name, preset.type, preset.durationMs, preset.thumbnailUri, preset.mediaRef)
                                onDismiss()
                            }
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = when (preset.type) {
                                    "VIDEO" -> Icons.Default.Movie
                                    "AUDIO" -> Icons.Default.MusicNote
                                    else -> Icons.Default.Image
                                },
                                contentDescription = null,
                                tint = AccentTeal,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(preset.name, color = TextMain, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    text = if (preset.type == "IMAGE") "Image Asset" else "${preset.durationMs / 1000}s Clip",
                                    color = TextMuted,
                                    fontSize = 8.sp
                                )
                            }
                        }
                        Icon(Icons.Default.ArrowForward, contentDescription = null, tint = AccentTeal, modifier = Modifier.size(14.dp))
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Divider(color = Color.DarkGray)
                Spacer(modifier = Modifier.height(10.dp))

                // Section 3: Custom Manual Entry
                Text("Or specify custom entry:", color = TextMain, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))

                OutlinedTextField(
                    value = customName,
                    onValueChange = { customName = it },
                    label = { Text("Filename", color = TextMuted, fontSize = 10.sp) },
                    textStyle = TextStyle(color = TextMain, fontSize = 11.sp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AccentTeal,
                        unfocusedBorderColor = Color.DarkGray,
                        focusedContainerColor = StudioBlack,
                        unfocusedContainerColor = StudioBlack
                    ),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                )

                Spacer(modifier = Modifier.height(6.dp))

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Button(
                        onClick = { selectedType = "VIDEO" },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (selectedType == "VIDEO") AccentTeal else StudioCard,
                            contentColor = if (selectedType == "VIDEO") StudioBlack else TextMain
                        ),
                        modifier = Modifier.weight(1f).height(28.dp),
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Text("Video", fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = { selectedType = "AUDIO" },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (selectedType == "AUDIO") AccentTeal else StudioCard,
                            contentColor = if (selectedType == "AUDIO") StudioBlack else TextMain
                        ),
                        modifier = Modifier.weight(1f).height(28.dp),
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Text("Audio", fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = { selectedType = "IMAGE" },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (selectedType == "IMAGE") AccentTeal else StudioCard,
                            contentColor = if (selectedType == "IMAGE") StudioBlack else TextMain
                        ),
                        modifier = Modifier.weight(1f).height(28.dp),
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Text("Image", fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    }
                }

                if (selectedType != "IMAGE") {
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = customDurationSec,
                        onValueChange = { customDurationSec = it },
                        label = { Text("Duration (seconds)", color = TextMuted, fontSize = 10.sp) },
                        textStyle = TextStyle(color = TextMain, fontSize = 11.sp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = AccentTeal,
                            unfocusedBorderColor = Color.DarkGray,
                            focusedContainerColor = StudioBlack,
                            unfocusedContainerColor = StudioBlack
                        ),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel", color = TextMuted, fontSize = 11.sp)
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Button(
                        onClick = {
                            val durationMs = (customDurationSec.toLongOrNull() ?: 5L) * 1000L
                            val thumb = when (selectedType) {
                                "VIDEO" -> "stock_skate"
                                "AUDIO" -> "stock_audio"
                                else -> "stock_logo"
                            }
                            onUpload(customName, selectedType, if (selectedType == "IMAGE") 0L else durationMs, thumb, "custom_ref")
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AccentTeal, contentColor = StudioBlack),
                        modifier = Modifier.height(32.dp)
                    ) {
                        Text("Upload", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

data class PresetUpload(
    val name: String,
    val type: String,
    val durationMs: Long,
    val thumbnailUri: String,
    val mediaRef: String
)

data class TemplateItem(
    val name: String,
    val type: String,
    val mediaRef: String,
    val icon: ImageVector,
    val accentColor: Color,
    val description: String
)

data class StockClip(
    val name: String,
    val type: String,
    val mediaRef: String,
    val icon: ImageVector,
    val accentColor: Color,
    val category: String
)
