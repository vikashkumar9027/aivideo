# CapCut Pro & VN Style Video/Photo Editor: Architecture & Data Flow

This document details the architectural layout, core technical systems, and end-to-end data flows within our high-performance AI-powered editing platform.

---

## 1. Core Architecture Pattern (MVVM & Single-Source-of-Truth)

The application adheres to modern Android development standards, utilizing **Jetpack Compose** for a modular, responsive workspace layout, and a reactive **ViewModel** backing local state via Kotlin Coroutines `StateFlow`. Persistent project records are safely serialized in an offline-first SQLite database via the **Room** ORM.

```
+---------------------------------------------------------------------------------------------------------+
|                                        UI LAYOUT (Jetpack Compose)                                      |
|                                                                                                         |
|   +------------------------------------+   +-----------------------+   +----------------------------+   |
|   |         MediaLibraryPanel          |   |      VideoCanvas      |   |       InspectorPanel       |   |
|   |   (Project, Stock, AI Suite, etc)  |   | (WebGL-like rendering)|   | (Collapsible Subsections)  |   |
|   +-----------------+------------------+   +-----------+-----------+   +-------------+--------------+   |
|                     |                                  |                             |                  |
|                     | Clicks/Uploads                   | Seeks/Pointers              | Edits/Sliders    |
|                     v                                  v                             v                  |
|   +----------------------------------------------------+--------------------------------------------+   |
|   |                                         MultiTrackTimeline                                          |
|   |                      (Track Lock headers, Trim handles, Context menu)                               |
|   +----------------------------------------------------+--------------------------------------------+   |
+--------------------------------------------------------|------------------------------------------------+
                                                         | User Intents (UDF)
                                                         v
+---------------------------------------------------------------------------------------------------------+
|                                         EditorViewModel (State Engine)                                  |
|                                                                                                         |
|   - _activeProject: MutableStateFlow<EditorProject?>                                                    |
|   - _layers: MutableStateFlow<List<EditorLayer>>         <-- (Tracks timeline sequence)                 |
|   - _uploadedMediaList: MutableStateFlow<List<UploadedMedia>>                                           |
|   - _lockedTracks: MutableStateFlow<Set<String>>         <-- (Blocks actions on locked layers)           |
|   - _copiedLayer: MutableStateFlow<EditorLayer?>         <-- (System Clipboard state)                   |
|                                                                                                         |
|   Methods: addLayer(), trimLayer(), splitLayerAtPlayhead(), copyLayer(), pasteLayer(), toggleTrackLock()|
+------------------------------------+------------------------------------+-------------------------------+
                                     |                                    |
                    Syncs State      v                                    v     Launches Co-routines
+----------------------------------------------------+   +------------------------------------------------+
|             Room Database / Repository             |   |            AiService (REST Simulation)         |
|                                                    |   |                                                |
|   - EditorProject Entity                           |   |   - generateTextToImage()                      |
|   - EditorLayer Entity (volume, fadeIn/Out, HSL)   |   |   - generateTextToVideo()                      |
|   - AppDatabase (with schema fallback)             |   |   - SpeechToTextCaptions() / Auto-Cutout       |
+----------------------------------------------------+   +------------------------------------------------+
```

---

## 2. End-to-End Media Lifecycle Data Flow

The flow chart below traces the full lifecycle of a media asset—from simulated **local file upload** or **AI Generation**, through **Timeline placement** with locking checks, into **Color and Audio parameter adjustment**, and finally compiling via the **Export Engine**.

```
  [ LOCAL FILE SELECTION ]               [ AI GENERATION SUITE ]
 (E.g. presets or custom filename)      (Text-to-Image / Text-to-Video Prompts)
            │                                      │
            v                                      v
  ┌─────────────────────────────────────────────────────────────────┐
  │ 1. EditorViewModel.uploadMedia()                                │
  │    Registers metadata under _uploadedMediaList StateFlow         │
  └────────────────────────┬────────────────────────────────────────┘
                           │
                           v (Appears in default grid view)
  ┌─────────────────────────────────────────────────────────────────┐
  │ 2. Project Media Tab ("+ ADD" clicked)                          │
  │    Triggers EditorViewModel.addLayer()                          │
  └────────────────────────┬────────────────────────────────────────┘
                           │
                           v (Applies safety block checks)
                           ├───────────────────[ Is Track Type Locked? ]
                           │                   ├──► YES: Action Ignored / Blocked
                           │                   └──► NO: Proceed
                           v
  ┌─────────────────────────────────────────────────────────────────┐
  │ 3. Active Timeline Tracks (_layers StateFlow updated)            │
  │    Clip rendered dynamically with interactive handle controls.   │
  └────────────────────────┬────────────────────────────────────────┘
                           ├────────► User Trims: trimLayer(startTime, duration)
                           ├────────► User Splits: splitLayerAtPlayhead()
                           ├────────► User Context Clicks: copyLayer() / pasteLayer()
                           │
                           v (Selection exposes properties)
  ┌─────────────────────────────────────────────────────────────────┐
  │ 4. Pro Properties Inspector (Collapsible Subsections)            │
  │    - Transform (Scale, Rotation, XY Offset, Opacity)            │
  │    - Color Adjustments (Exposure, Contrast, Saturation, Temp)    │
  │    - Speed Controls (Multiplier & Curves, Smooth Optical Flow)   │
  │    - Audio Mixer (Volume, Fade-In / Fade-Out duration seconds)   │
  │                                                                 │
  │    State is committed back via updateSelectedLayer()            │
  └────────────────────────┬────────────────────────────────────────┘
                           │
                           v (Commit final export)
  ┌─────────────────────────────────────────────────────────────────┐
  │ 5. Export Panel Selection                                       │
  │    Options: MP4/WebM/GIF | 30/60 FPS | 720p/1080p/4K             │
  │    Triggers EditorViewModel.startExportingPipeline()             │
  └────────────────────────┬────────────────────────────────────────┘
                           │
                           v (Non-blocking frame compiler simulation)
  ┌─────────────────────────────────────────────────────────────────┐
  │ 6. Final Render Completed & Saved to Local Database             │
  └─────────────────────────────────────────────────────────────────┘
```

---

## 3. Notable Architectural Safety Features

- **Unidirectional Data Flow (UDF):** Every interaction in the Compose UI—whether sliding an audio fade in `InspectorPanel` or toggling a track lock in `MultiTrackTimeline`—translates to a ViewModel event. The ViewModel updates its StateFlow, which triggers efficient visual recomposition.
- **Track Level Locking:** Drag, split, copy, paste, delete, and trim events inspect the target track lock status via `isTrackLocked()`. This mimics professional NLE behavior (VN/CapCut), preventing accidental edits.
- **Undo/Redo History:** The state engine retains deep copies of track configurations on critical operations, enabling instant timeline undo/redo.
