package com.example.viewmodel

import android.app.Application
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppDatabase
import com.example.data.EditorLayer
import com.example.data.EditorProject
import com.example.data.EditorRepository
import com.example.service.AiCutoutResult
import com.example.service.AiGenResult
import com.example.service.AiService
import com.example.service.AutoCaption
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.util.UUID

data class UploadedMedia(
    val id: String,
    val name: String,
    val type: String, // "VIDEO", "AUDIO", "IMAGE"
    val durationMs: Long,
    val thumbnailUri: String,
    val mediaRef: String,
    val isAiGenerated: Boolean = false
)

class EditorViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getDatabase(application)
    private val repository = EditorRepository(db.editorDao())
    private val aiService = AiService()

    // Uploaded Media State (Prepopulated with some amazing clips!)
    private val _uploadedMediaList = MutableStateFlow<List<UploadedMedia>>(
        listOf(
            UploadedMedia("u1", "My Skate Jump.mp4", "VIDEO", 5000L, "stock_skate", "skate_ref"),
            UploadedMedia("u2", "Vocal Melody.wav", "AUDIO", 10000L, "stock_audio", "melody_ref"),
            UploadedMedia("u3", "Sunset Vibe.png", "IMAGE", 0L, "stock_sunset_thumb", "sunset_ref")
        )
    )
    val uploadedMediaList: StateFlow<List<UploadedMedia>> = _uploadedMediaList.asStateFlow()

    // Track locks state
    private val _lockedTracks = MutableStateFlow<Set<String>>(emptySet())
    val lockedTracks: StateFlow<Set<String>> = _lockedTracks.asStateFlow()

    // Clipboard for timeline copy & paste
    private val _copiedLayer = MutableStateFlow<EditorLayer?>(null)
    val copiedLayer: StateFlow<EditorLayer?> = _copiedLayer.asStateFlow()

    // Active project state
    private val _activeProject = MutableStateFlow<EditorProject?>(null)
    val activeProject: StateFlow<EditorProject?> = _activeProject.asStateFlow()

    // Layers state (real-time Zustand-style multi-track layers)
    private val _layers = MutableStateFlow<List<EditorLayer>>(emptyList())
    val layers: StateFlow<List<EditorLayer>> = _layers.asStateFlow()

    // Selection
    private val _selectedLayerId = MutableStateFlow<String?>(null)
    val selectedLayerId: StateFlow<String?> = _selectedLayerId.asStateFlow()

    // Playback Engine state
    private val _currentTimeMs = MutableStateFlow(0L)
    val currentTimeMs: StateFlow<Long> = _currentTimeMs.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    // Undo/Redo Stacks
    private val undoStack = mutableListOf<List<EditorLayer>>()
    private val redoStack = mutableListOf<List<EditorLayer>>()

    // AI states
    private val _aiGenImageResult = MutableStateFlow<AiGenResult>(AiGenResult.Idle)
    val aiGenImageResult: StateFlow<AiGenResult> = _aiGenImageResult.asStateFlow()

    private val _aiGenVideoResult = MutableStateFlow<AiGenResult>(AiGenResult.Idle)
    val aiGenVideoResult: StateFlow<AiGenResult> = _aiGenVideoResult.asStateFlow()

    private val _aiCutoutResult = MutableStateFlow<AiCutoutResult>(AiCutoutResult.Idle)
    val aiCutoutResult: StateFlow<AiCutoutResult> = _aiCutoutResult.asStateFlow()

    private val _autoCaptions = MutableStateFlow<List<AutoCaption>>(emptyList())
    val autoCaptions: StateFlow<List<AutoCaption>> = _autoCaptions.asStateFlow()

    // Project Gallery
    val projects: StateFlow<List<EditorProject>> = repository.allProjects
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Timeline Snapping state (snaps clips to playhead, grid, or neighbor clips)
    var isSnappingEnabled = mutableStateOf(true)

    // Speed curve preset selection
    private val _selectedSpeedCurve = MutableStateFlow("None") // "None", "Hero", "Bullet Time", "Montage"
    val selectedSpeedCurve: StateFlow<String> = _selectedSpeedCurve.asStateFlow()

    // Export pipeline status
    private val _exportProgress = MutableStateFlow<Int?>(null) // null means not exporting
    val exportProgress: StateFlow<Int?> = _exportProgress.asStateFlow()
    
    private val _exportFormat = MutableStateFlow("MP4") // "MP4", "WebM", "GIF"
    val exportFormat: StateFlow<String> = _exportFormat.asStateFlow()

    private val _exportFps = MutableStateFlow(60) // 30, 60
    val exportFps: StateFlow<Int> = _exportFps.asStateFlow()

    private val _exportResolution = MutableStateFlow("1080p") // "720p", "1080p", "4K"
    val exportResolution: StateFlow<String> = _exportResolution.asStateFlow()

    private var playbackJob: Job? = null

    init {
        // Create an initial template project if none exists, to let the user start playing instantly!
        viewModelScope.launch {
            repository.allProjects.first().let { existingProjects ->
                if (existingProjects.isEmpty()) {
                    createAndLoadDemoProject("AI Cinematic Intro")
                } else {
                    loadProject(existingProjects.first())
                }
            }
        }
    }

    // --- Project Actions ---

    fun createAndLoadDemoProject(name: String) {
        viewModelScope.launch {
            val project = EditorProject(
                name = name,
                thumbnailUri = "stock_retro",
                durationMs = 12000L
            )
            val projectId = repository.insertProject(project)
            val savedProject = project.copy(id = projectId.toInt())
            
            // Generate some beautiful starter multi-track layers
            val demoLayers = listOf(
                EditorLayer(
                    id = "v1",
                    projectId = savedProject.id,
                    type = "VIDEO",
                    title = "Synthwave Neon Sunset Clip",
                    startTimeMs = 0L,
                    durationMs = 6000L,
                    mediaResIdOrUrl = "synthwave_sunset",
                    scaleX = 1f,
                    scaleY = 1f,
                    colorFilterName = "Retro"
                ),
                EditorLayer(
                    id = "v2",
                    projectId = savedProject.id,
                    type = "VIDEO",
                    title = "Cyberpunk Streetscape",
                    startTimeMs = 6000L,
                    durationMs = 6000L,
                    mediaResIdOrUrl = "cyberpunk_city",
                    scaleX = 1f,
                    scaleY = 1f,
                    colorFilterName = "Cyberpunk"
                ),
                EditorLayer(
                    id = "a1",
                    projectId = savedProject.id,
                    type = "AUDIO",
                    title = "Cyberpunk Beats Sound Effect",
                    startTimeMs = 0L,
                    durationMs = 12000L,
                    mediaResIdOrUrl = "cyberpunk_audio"
                ),
                EditorLayer(
                    id = "t1",
                    projectId = savedProject.id,
                    type = "TEXT",
                    title = "Title Text",
                    startTimeMs = 1000L,
                    durationMs = 4000L,
                    textContent = "AI STUDIO PRO",
                    positionY = -0.4f,
                    scaleX = 1.2f,
                    scaleY = 1.2f
                ),
                EditorLayer(
                    id = "e1",
                    projectId = savedProject.id,
                    type = "EFFECT",
                    title = "Glitch Leak Vignette",
                    startTimeMs = 4500L,
                    durationMs = 3000L,
                    opacity = 0.6f
                )
            )
            repository.saveProjectState(savedProject, demoLayers)
            loadProject(savedProject)
        }
    }

    fun loadProject(project: EditorProject) {
        _activeProject.value = project
        _currentTimeMs.value = 0L
        _isPlaying.value = false
        _selectedLayerId.value = null
        playbackJob?.cancel()

        // Fetch layers and load into state
        viewModelScope.launch {
            repository.getLayers(project.id).collect { loadedLayers ->
                _layers.value = loadedLayers
                // Reset history stack
                undoStack.clear()
                redoStack.clear()
            }
        }
    }

    fun deleteProject(projectId: Int) {
        viewModelScope.launch {
            repository.deleteProject(projectId)
            if (_activeProject.value?.id == projectId) {
                _activeProject.value = null
                _layers.value = emptyList()
            }
        }
    }

    // --- State Mutations (with Undo/Redo) ---

    private fun pushStateToHistory() {
        // Save copy of current layers for undo action
        val currentCopy = _layers.value.map { it.copy() }
        undoStack.add(currentCopy)
        redoStack.clear() // clear redo on new operation
        if (undoStack.size > 50) {
            undoStack.removeAt(0) // keep maximum 50 history steps
        }
    }

    fun undo() {
        if (undoStack.isNotEmpty()) {
            val previousState = undoStack.removeLast()
            redoStack.add(_layers.value.map { it.copy() })
            _layers.value = previousState
            saveCurrentStateToDb()
        }
    }

    fun redo() {
        if (redoStack.isNotEmpty()) {
            val nextState = redoStack.removeLast()
            undoStack.add(_layers.value.map { it.copy() })
            _layers.value = nextState
            saveCurrentStateToDb()
        }
    }

    fun saveCurrentStateToDb() {
        val proj = _activeProject.value ?: return
        val layersList = _layers.value
        viewModelScope.launch {
            repository.saveProjectState(proj.copy(lastModified = System.currentTimeMillis()), layersList)
        }
    }

    // --- Layer Operations ---

    fun uploadMedia(name: String, type: String, durationMs: Long, thumbnailUri: String, mediaRef: String, isAiGenerated: Boolean = false) {
        val newMedia = UploadedMedia(
            id = UUID.randomUUID().toString(),
            name = name,
            type = type,
            durationMs = durationMs,
            thumbnailUri = thumbnailUri,
            mediaRef = mediaRef,
            isAiGenerated = isAiGenerated
        )
        _uploadedMediaList.value = _uploadedMediaList.value + newMedia
    }

    fun removeUploadedMedia(id: String) {
        _uploadedMediaList.value = _uploadedMediaList.value.filterNot { it.id == id }
    }

    fun toggleTrackLock(trackType: String) {
        _lockedTracks.value = if (_lockedTracks.value.contains(trackType)) {
            _lockedTracks.value - trackType
        } else {
            _lockedTracks.value + trackType
        }
    }

    fun isTrackLocked(trackType: String): Boolean {
        return _lockedTracks.value.contains(trackType)
    }

    fun copyLayer(layer: EditorLayer) {
        _copiedLayer.value = layer
    }

    fun pasteLayer() {
        val copied = _copiedLayer.value ?: return
        if (isTrackLocked(copied.type)) return
        val activeProj = _activeProject.value ?: return
        pushStateToHistory()
        val newLayer = copied.copy(
            id = UUID.randomUUID().toString(),
            startTimeMs = _currentTimeMs.value,
            projectId = activeProj.id,
            title = "${copied.title} (Copy)"
        )
        _layers.value = _layers.value + newLayer
        saveCurrentStateToDb()
    }

    fun addLayer(type: String, title: String, mediaRef: String = "", duration: Long = 3000L) {
        if (isTrackLocked(type)) return
        val proj = _activeProject.value ?: return
        pushStateToHistory()

        val newLayer = EditorLayer(
            id = UUID.randomUUID().toString(),
            projectId = proj.id,
            type = type,
            title = title,
            startTimeMs = _currentTimeMs.value,
            durationMs = duration,
            mediaResIdOrUrl = mediaRef,
            textContent = if (type == "TEXT") "DOUBLE CLICK TO EDIT" else ""
        )

        _layers.value = _layers.value + newLayer
        _selectedLayerId.value = newLayer.id
        saveCurrentStateToDb()
    }

    fun deleteLayer(layerId: String) {
        val layer = _layers.value.find { it.id == layerId } ?: return
        if (isTrackLocked(layer.type)) return
        pushStateToHistory()
        _layers.value = _layers.value.filter { it.id != layerId }
        if (_selectedLayerId.value == layerId) {
            _selectedLayerId.value = null
        }
        saveCurrentStateToDb()
    }

    fun selectLayer(layerId: String?) {
        _selectedLayerId.value = layerId
    }

    fun updateSelectedLayer(update: (EditorLayer) -> EditorLayer) {
        val selectedId = _selectedLayerId.value ?: return
        val currentLayer = _layers.value.find { it.id == selectedId } ?: return
        if (isTrackLocked(currentLayer.type)) return
        pushStateToHistory()
        _layers.value = _layers.value.map { layer ->
            if (layer.id == selectedId) {
                update(layer)
            } else {
                layer
            }
        }
        saveCurrentStateToDb()
    }

    // --- Visual Editing & Multi-track timeline operations ---

    fun splitLayerAtPlayhead(layerId: String) {
        val layer = _layers.value.find { it.id == layerId } ?: return
        if (isTrackLocked(layer.type)) return
        val playhead = _currentTimeMs.value
        
        // Ensure playhead cuts inside the clip bounds
        if (playhead > layer.startTimeMs && playhead < (layer.startTimeMs + layer.durationMs)) {
            pushStateToHistory()
            val leftDuration = playhead - layer.startTimeMs
            val rightDuration = layer.durationMs - leftDuration

            val leftClip = layer.copy(durationMs = leftDuration)
            val rightClip = layer.copy(
                id = UUID.randomUUID().toString(),
                startTimeMs = playhead,
                durationMs = rightDuration,
                title = "${layer.title} (Part 2)"
            )

            _layers.value = _layers.value.filter { it.id != layerId } + listOf(leftClip, rightClip)
            _selectedLayerId.value = rightClip.id
            saveCurrentStateToDb()
        }
    }

    fun trimLayer(layerId: String, newStartMs: Long, newDurationMs: Long) {
        val layer = _layers.value.find { it.id == layerId } ?: return
        if (isTrackLocked(layer.type)) return
        pushStateToHistory()
        _layers.value = _layers.value.map { layer ->
            if (layer.id == layerId) {
                layer.copy(startTimeMs = newStartMs, durationMs = newDurationMs)
            } else {
                layer
            }
        }
        saveCurrentStateToDb()
    }

    fun changeLayerTimelineTrackPosition(layerId: String, newStartMs: Long) {
        val layer = _layers.value.find { it.id == layerId } ?: return
        if (isTrackLocked(layer.type)) return
        var finalStartMs = newStartMs.coerceAtLeast(0L)
        
        // Timeline clip snapping logic (to clips or playhead within a 200ms threshold)
        if (isSnappingEnabled.value) {
            val playhead = _currentTimeMs.value
            if (kotlin.math.abs(finalStartMs - playhead) < 200) {
                finalStartMs = playhead
            } else {
                // snap to start/end points of other clips
                for (other in _layers.value) {
                    if (other.id == layerId) continue
                    val otherEnd = other.startTimeMs + other.durationMs
                    if (kotlin.math.abs(finalStartMs - otherEnd) < 200) {
                        finalStartMs = otherEnd
                        break
                    }
                    if (kotlin.math.abs((finalStartMs + _layers.value.find { it.id == layerId }!!.durationMs) - other.startTimeMs) < 200) {
                        finalStartMs = other.startTimeMs - _layers.value.find { it.id == layerId }!!.durationMs
                        break
                    }
                }
            }
        }

        pushStateToHistory()
        _layers.value = _layers.value.map { layer ->
            if (layer.id == layerId) {
                layer.copy(startTimeMs = finalStartMs)
            } else {
                layer
            }
        }
        saveCurrentStateToDb()
    }

    // --- Speed Curve Logic ---
    fun applySpeedRampingPreset(presetName: String) {
        _selectedSpeedCurve.value = presetName
        
        val multiplier = when (presetName) {
            "Hero" -> 2.0f // Speed up, then normal
            "Bullet Time" -> 0.2f // Dynamic super slo-mo
            "Montage" -> 1.5f // Energetic pace
            else -> 1.0f // Normal
        }
        
        updateSelectedLayer { layer ->
            layer.copy(
                speedMultiplier = multiplier,
                durationMs = (layer.durationMs / multiplier).toLong()
            )
        }
    }

    // --- Playback Engine ---

    fun togglePlayback() {
        if (_isPlaying.value) {
            pausePlayback()
        } else {
            startPlayback()
        }
    }

    private fun startPlayback() {
        val proj = _activeProject.value ?: return
        _isPlaying.value = true
        playbackJob?.cancel()
        
        playbackJob = viewModelScope.launch(Dispatchers.Main) {
            val frameTimeMs = 33L // ~30fps visual tick loop
            while (isActive && _isPlaying.value) {
                val nextTime = _currentTimeMs.value + frameTimeMs
                if (nextTime >= proj.durationMs) {
                    _currentTimeMs.value = 0L // Loop
                } else {
                    _currentTimeMs.value = nextTime
                }
                delay(frameTimeMs)
            }
        }
    }

    fun pausePlayback() {
        _isPlaying.value = false
        playbackJob?.cancel()
    }

    fun seekTo(timeMs: Long) {
        val proj = _activeProject.value ?: return
        _currentTimeMs.value = timeMs.coerceIn(0L, proj.durationMs)
    }

    // --- AI-Powered Smart Tools Integrations ---

    fun generateImageWithAi(prompt: String) {
        viewModelScope.launch {
            aiService.generateTextToImage(prompt).collect { result ->
                _aiGenImageResult.value = result
                if (result is AiGenResult.Success) {
                    val title = if (result.prompt.length > 20) result.prompt.take(17) + "..." else result.prompt
                    uploadMedia(
                        name = "AI: $title",
                        type = "VIDEO",
                        durationMs = 4000L,
                        thumbnailUri = result.mediaUri,
                        mediaRef = result.mediaUri,
                        isAiGenerated = true
                    )
                    // Automatically add the generated asset as a video/image layer!
                    addLayer("VIDEO", "AI: ${result.prompt}", mediaRef = result.mediaUri, duration = 4000L)
                }
            }
        }
    }

    fun generateVideoWithAi(prompt: String) {
        viewModelScope.launch {
            aiService.generateTextToVideo(prompt).collect { result ->
                _aiGenVideoResult.value = result
                if (result is AiGenResult.Success) {
                    val title = if (result.prompt.length > 20) result.prompt.take(17) + "..." else result.prompt
                    uploadMedia(
                        name = "AI Video: $title",
                        type = "VIDEO",
                        durationMs = 4000L,
                        thumbnailUri = result.mediaUri,
                        mediaRef = result.mediaUri,
                        isAiGenerated = true
                    )
                    addLayer("VIDEO", "AI-Video: ${result.prompt}", mediaRef = result.mediaUri, duration = 4000L)
                }
            }
        }
    }

    fun runAutoCutout(layerId: String) {
        viewModelScope.launch {
            aiService.removeBackgroundOneClick(layerId).collect { result ->
                _aiCutoutResult.value = result
                if (result is AiCutoutResult.Success) {
                    updateSelectedLayer { layer ->
                        layer.copy(
                            title = "${layer.title} (Isolated)",
                            colorFilterName = "Isolated" // Simulation tag
                        )
                    }
                }
            }
        }
    }

    fun generateAutoCaptionsForTrack() {
        val selectedId = _selectedLayerId.value ?: return
        val layer = _layers.value.find { it.id == selectedId } ?: return
        
        viewModelScope.launch {
            aiService.generateSpeechToTextCaptions(layer.title).collect { captions ->
                _autoCaptions.value = captions
                
                // Convert auto captions into Text tracks automatically on the timeline!
                pushStateToHistory()
                val projectVal = _activeProject.value ?: return@collect
                val textLayers = captions.map { caption ->
                    EditorLayer(
                        id = UUID.randomUUID().toString(),
                        projectId = projectVal.id,
                        type = "TEXT",
                        title = "Subtitle Clip",
                        startTimeMs = layer.startTimeMs + caption.startTimeMs,
                        durationMs = caption.durationMs,
                        textContent = caption.text,
                        positionY = 0.5f, // subtitling on the lower portion of screen
                        scaleX = 0.8f,
                        scaleY = 0.8f
                    )
                }
                _layers.value = _layers.value + textLayers
                saveCurrentStateToDb()
            }
        }
    }

    fun applyBeatSyncTemplate() {
        val audioLayer = _layers.value.find { it.type == "AUDIO" } ?: return
        val peaks = aiService.detectAudioPeaksMs(audioLayer.title)
        if (peaks.isEmpty()) return

        pushStateToHistory()
        // Reposition all VIDEO clips to trigger transitions or scale effects precisely at beat drop peaks!
        val videoClips = _layers.value.filter { it.type == "VIDEO" }.sortedBy { it.startTimeMs }
        if (videoClips.isEmpty()) return

        var nextClipStart = 0L
        val updatedLayers = _layers.value.map { layer ->
            if (layer.type == "VIDEO") {
                // Place each video clip to align to a beat peak marker
                val clipIndex = videoClips.indexOf(layer)
                val peakIndex = clipIndex.coerceAtMost(peaks.size - 1)
                val startTime = if (clipIndex == 0) 0L else peaks[peakIndex - 1]
                val endTime = peaks[peakIndex]
                val duration = endTime - startTime
                
                layer.copy(
                    startTimeMs = startTime,
                    durationMs = duration,
                    scaleX = 1.15f, // Apply subtle beat hit scaling!
                    scaleY = 1.15f
                )
            } else {
                layer
            }
        }
        
        _layers.value = updatedLayers
        saveCurrentStateToDb()
    }

    // --- Compilation & Rendering Export Pipeline ---

    fun selectExportFormat(format: String) {
        _exportFormat.value = format
    }

    fun selectExportFps(fps: Int) {
        _exportFps.value = fps
    }

    fun selectExportResolution(res: String) {
        _exportResolution.value = res
    }

    fun startExportingPipeline() {
        if (_exportProgress.value != null) return // Already running
        
        viewModelScope.launch {
            _exportProgress.value = 0
            val totalSteps = 100
            val fpsVal = _exportFps.value
            val resVal = _exportResolution.value
            val formatVal = _exportFormat.value
            
            // Client-side non-blocking frame buffer compiler simulation
            for (step in 1..totalSteps) {
                delay(if (resVal == "4K") 45L else if (resVal == "1080p") 20L else 10L) // 4K encoding takes longer
                _exportProgress.value = step
            }
            delay(500)
            _exportProgress.value = null // Done
        }
    }

    fun resetExportStatus() {
        _exportProgress.value = null
    }

    override fun onCleared() {
        super.onCleared()
        playbackJob?.cancel()
    }
}
