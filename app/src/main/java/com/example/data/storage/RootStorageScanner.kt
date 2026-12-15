package com.example.data.storage

import android.content.Context
import android.media.MediaMetadataRetriever
import android.os.Environment
import android.provider.MediaStore
import com.example.data.db.VideoProgressEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class RootStorageScanner(private val context: Context) {

    companion object {
        val VIDEO_EXTENSIONS = setOf(
            "mp4", "mkv", "avi", "mov", "wmv", "flv", "webm", "m4v",
            "3gp", "3g2", "ts", "m2ts", "mts", "mpg", "mpeg", "vob",
            "ogv", "f4v", "rmvb", "rm", "divx", "asf", "mxf"
        )

        val SUBTITLE_EXTENSIONS = setOf("srt", "vtt", "ass", "ssa", "sub")

        private val SKIPPED_TOP_DIRS = setOf("Android")
    }

    private data class MediaStoreMeta(
        val durationMs: Long,
        val width: Int,
        val height: Int
    )

    fun getRootStoragePath(): String {
        return Environment.getExternalStorageDirectory().absolutePath
    }

    suspend fun scanFromRoot(
        hiddenFolders: Set<String>,
        progressByPath: Map<String, VideoProgressEntity>
    ): StorageTreeSnapshot = withContext(Dispatchers.IO) {
        val rootDir = Environment.getExternalStorageDirectory()
        val rootPath = rootDir.absolutePath
        val mediaMetaMap = loadMediaStoreMetadata()

        val nodesByPath = mutableMapOf<String, FolderNodeSnapshot>()
        val allVideos = mutableListOf<VideoItem>()
        val allFolders = mutableListOf<FolderItem>()

        fun scanDir(dir: File, isRoot: Boolean): FolderItem? {
            val dirPath = dir.absolutePath
            if (!isRoot && dirPath in hiddenFolders) return null
            if (!dir.exists() || !dir.isDirectory || !dir.canRead()) return null

            val children = dir.listFiles() ?: return null

            // Index subtitle files in this directory for fast sidecar auto-matching
            val subtitleFilesByStem = mutableMapOf<String, String>()
            for (child in children) {
                if (child.isFile) {
                    val ext = child.extension.lowercase()
                    if (ext in SUBTITLE_EXTENSIONS) {
                        subtitleFilesByStem[child.nameWithoutExtension.lowercase()] = child.absolutePath
                    }
                }
            }

            val directVideos = mutableListOf<VideoItem>()
            val childFolderItems = mutableListOf<FolderItem>()

            for (child in children) {
                val name = child.name
                if (name.startsWith(".")) continue

                if (child.isDirectory) {
                    if (isRoot && name in SKIPPED_TOP_DIRS) continue
                    val subItem = scanDir(child, isRoot = false)
                    if (subItem != null) {
                        childFolderItems.add(subItem)
                        allFolders.add(subItem)
                    }
                } else if (child.isFile) {
                    val ext = child.extension.lowercase()
                    if (ext in VIDEO_EXTENSIONS && child.length() > 0L) {
                        val filePath = child.absolutePath
                        val cachedMeta = mediaMetaMap[filePath] ?: extractFallbackMetadata(filePath)
                        val progress = progressByPath[filePath]
                        val sidecarSub = findMatchingSubtitle(
                            stemLower = child.nameWithoutExtension.lowercase(),
                            subtitleFilesByStem = subtitleFilesByStem
                        )

                        val videoItem = VideoItem(
                            path = filePath,
                            name = name,
                            nameWithoutExtension = child.nameWithoutExtension,
                            extension = ext,
                            folderPath = dirPath,
                            sizeBytes = child.length(),
                            durationMs = cachedMeta.durationMs.takeIf { it > 0L } ?: (progress?.durationMs ?: 0L),
                            width = cachedMeta.width,
                            height = cachedMeta.height,
                            lastModified = child.lastModified(),
                            externalSubtitlePath = sidecarSub,
                            lastPositionMs = progress?.positionMs ?: 0L,
                            isWatched = progress?.isWatched ?: false
                        )
                        directVideos.add(videoItem)
                        allVideos.add(videoItem)
                    }
                }
            }

            // Prune folders that contain neither direct videos nor video-bearing child folders
            val totalVideos = directVideos.size + childFolderItems.sumOf { it.totalVideoCount }
            if (!isRoot && totalVideos == 0) {
                return null
            }

            val totalSize = directVideos.sumOf { it.sizeBytes } + childFolderItems.sumOf { it.totalSizeBytes }
            val newCount = directVideos.count { it.isNew } + childFolderItems.sumOf { it.newVideoCount }
            val latestModified = maxOf(
                dir.lastModified(),
                directVideos.maxOfOrNull { it.lastModified } ?: 0L,
                childFolderItems.maxOfOrNull { it.lastModified } ?: 0L
            )

            nodesByPath[dirPath] = FolderNodeSnapshot(
                path = dirPath,
                name = if (isRoot) "Internal Storage" else dir.name,
                subfolders = childFolderItems,
                videos = directVideos,
                totalVideoCount = totalVideos,
                totalSizeBytes = totalSize
            )

            return FolderItem(
                path = dirPath,
                name = if (isRoot) "Internal Storage" else dir.name,
                directSubfolderCount = childFolderItems.size,
                directVideoCount = directVideos.size,
                totalVideoCount = totalVideos,
                newVideoCount = newCount,
                lastModified = latestModified,
                totalSizeBytes = totalSize
            )
        }

        scanDir(rootDir, isRoot = true)

        StorageTreeSnapshot(
            rootPath = rootPath,
            nodesByPath = nodesByPath,
            allVideos = allVideos,
            allFolders = allFolders
        )
    }

    private fun findMatchingSubtitle(
        stemLower: String,
        subtitleFilesByStem: Map<String, String>
    ): String? {
        subtitleFilesByStem[stemLower]?.let { return it }
        // Match language suffixes like "movie.en.srt" or "movie.fa.srt"
        return subtitleFilesByStem.entries.firstOrNull { (subStem, _) ->
            subStem.startsWith("$stemLower.") || subStem.startsWith("${stemLower}_")
        }?.value
    }

    private fun loadMediaStoreMetadata(): Map<String, MediaStoreMeta> {
        val result = mutableMapOf<String, MediaStoreMeta>()
        val projection = arrayOf(
            MediaStore.Video.Media.DATA,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.WIDTH,
            MediaStore.Video.Media.HEIGHT
        )
        runCatching {
            context.contentResolver.query(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                projection,
                null,
                null,
                null
            )?.use { cursor ->
                val dataCol = cursor.getColumnIndex(MediaStore.Video.Media.DATA)
                val durCol = cursor.getColumnIndex(MediaStore.Video.Media.DURATION)
                val widthCol = cursor.getColumnIndex(MediaStore.Video.Media.WIDTH)
                val heightCol = cursor.getColumnIndex(MediaStore.Video.Media.HEIGHT)
                while (cursor.moveToNext()) {
                    val path = if (dataCol >= 0) cursor.getString(dataCol) else null
                    if (!path.isNullOrBlank()) {
                        result[path] = MediaStoreMeta(
                            durationMs = if (durCol >= 0) cursor.getLong(durCol) else 0L,
                            width = if (widthCol >= 0) cursor.getInt(widthCol) else 0,
                            height = if (heightCol >= 0) cursor.getInt(heightCol) else 0
                        )
                    }
                }
            }
        }
        return result
    }

    private fun extractFallbackMetadata(filePath: String): MediaStoreMeta {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(filePath)
            val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            MediaStoreMeta(durationMs = duration, width = width, height = height)
        } catch (_: Exception) {
            MediaStoreMeta(0L, 0, 0)
        } finally {
            runCatching { retriever.release() }
        }
    }
}
