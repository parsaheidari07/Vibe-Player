package com.example.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "video_progress")
data class VideoProgressEntity(
    @PrimaryKey val filePath: String,
    val title: String,
    val positionMs: Long,
    val durationMs: Long,
    val lastPlayedAt: Long,
    val isWatched: Boolean = false,
    val playbackSpeed: Float = 1.0f,
    val audioTrackIndex: Int = -1,
    val externalSubtitlePath: String? = null,
    val subtitleDelayMs: Long = 0L,
    val audioDelayMs: Long = 0L
)

@Entity(tableName = "network_streams")
data class NetworkStreamEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val url: String,
    val title: String,
    val userAgent: String = "",
    val referer: String = "",
    val lastPlayedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "hidden_folders")
data class HiddenFolderEntity(
    @PrimaryKey val folderPath: String,
    val hiddenAt: Long = System.currentTimeMillis()
)
