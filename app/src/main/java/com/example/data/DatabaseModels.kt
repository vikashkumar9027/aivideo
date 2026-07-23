package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.ForeignKey
import androidx.room.Index

@Entity(tableName = "projects")
data class EditorProject(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val thumbnailUri: String,
    val durationMs: Long = 10000L, // default 10 seconds project duration
    val lastModified: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "layers",
    foreignKeys = [
        ForeignKey(
            entity = EditorProject::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["projectId"])]
)
data class EditorLayer(
    @PrimaryKey val id: String, // uuid
    val projectId: Int,
    val type: String, // "VIDEO", "AUDIO", "TEXT", "EFFECT"
    val title: String,
    val startTimeMs: Long,
    val durationMs: Long,
    val positionX: Float = 0f, // center X coordinate (relative offset -1 to 1)
    val positionY: Float = 0f, // center Y coordinate (relative offset -1 to 1)
    val scaleX: Float = 1f,
    val scaleY: Float = 1f,
    val rotation: Float = 0f,
    val opacity: Float = 1f,
    val speedMultiplier: Float = 1f,
    
    // Professional Color Grading properties (HSL, temperature, exposure, filters)
    val hue: Float = 0f, // -180 to 180 degrees offset
    val saturation: Float = 1f, // 0 to 2
    val contrast: Float = 1f, // 0 to 2
    val exposure: Float = 0f, // -2 to 2
    val temperature: Float = 0f, // -2 to 2
    val colorFilterName: String = "None", // e.g. "Retro", "Cyberpunk", "Cinematic", "Vintage", "B&W"
    
    // Text layers only
    val textContent: String = "",
    val textStyleJson: String = "", // style presets: font, color, anim
    
    // Media reference
    val mediaResIdOrUrl: String = "", // reference to asset
    val isAiGenerated: Boolean = false,
    val aiPrompt: String = "",

    // Audio properties
    val volume: Float = 1f,
    val fadeInSec: Float = 0f,
    val fadeOutSec: Float = 0f
)
