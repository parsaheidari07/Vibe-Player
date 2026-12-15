package com.example.data.storage

data class FolderItem(
    val path: String,
    val name: String,
    val directSubfolderCount: Int,
    val directVideoCount: Int,
    val totalVideoCount: Int,
    val newVideoCount: Int,
    val lastModified: Long,
    val totalSizeBytes: Long
)

data class VideoItem(
    val path: String,
    val name: String,
    val nameWithoutExtension: String,
    val extension: String,
    val folderPath: String,
    val sizeBytes: Long,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val lastModified: Long,
    val externalSubtitlePath: String?,
    val lastPositionMs: Long = 0L,
    val isWatched: Boolean = false
) {
    val progressFraction: Float
        get() = if (durationMs > 0L && lastPositionMs > 0L) {
            (lastPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        } else 0f

    val isNew: Boolean
        get() = !isWatched && lastPositionMs == 0L

    val resolutionTag: String?
        get() {
            if (width <= 0 && height <= 0) return null
            val maxDim = maxOf(width, height)
            val minDim = minOf(width, height).takeIf { it > 0 } ?: maxDim
            return when {
                maxDim >= 3600 || minDim >= 2100 -> "4K"
                maxDim >= 2400 || minDim >= 1400 -> "2K"
                maxDim >= 1800 || minDim >= 1000 -> "1080p"
                maxDim >= 1200 || minDim >= 700 -> "720p"
                maxDim >= 760 || minDim >= 460 -> "480p"
                maxDim >= 560 || minDim >= 340 -> "360p"
                minDim > 0 -> "${minDim}p"
                else -> null
            }
        }
}

data class FolderNodeSnapshot(
    val path: String,
    val name: String,
    val subfolders: List<FolderItem>,
    val videos: List<VideoItem>,
    val totalVideoCount: Int,
    val totalSizeBytes: Long
)

data class StorageTreeSnapshot(
    val rootPath: String,
    val nodesByPath: Map<String, FolderNodeSnapshot>,
    val allVideos: List<VideoItem>,
    val allFolders: List<FolderItem>
)

data class VideoTechnicalDetails(
    val name: String,
    val path: String,
    val sizeBytes: Long,
    val lastModified: Long,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val mimeType: String,
    val bitrateBps: Long,
    val frameRate: String,
    val hasAudio: Boolean,
    val subtitlePath: String?
)
