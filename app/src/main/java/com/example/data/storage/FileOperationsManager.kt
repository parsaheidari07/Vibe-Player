package com.example.data.storage

import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.media.MediaScannerConnection
import android.os.Environment
import androidx.core.content.FileProvider
import com.example.data.db.VideoProgressDao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class FileOperationsManager(
    private val context: Context,
    private val progressDao: VideoProgressDao
) {

    suspend fun deletePaths(paths: Collection<String>): Int = withContext(Dispatchers.IO) {
        var deletedCount = 0
        val affectedPaths = mutableListOf<String>()

        for (path in paths) {
            val file = File(path)
            if (!file.exists()) continue
            val isDir = file.isDirectory
            val success = if (isDir) {
                file.deleteRecursively()
            } else {
                file.delete()
            }
            if (success) {
                deletedCount++
                affectedPaths.add(path)
                if (isDir) {
                    progressDao.deleteProgressInFolder(path)
                } else {
                    progressDao.deleteProgress(path)
                }
            }
        }

        if (affectedPaths.isNotEmpty()) {
            MediaScannerConnection.scanFile(context, affectedPaths.toTypedArray(), null, null)
        }
        deletedCount
    }

    suspend fun renamePath(oldPath: String, requestedName: String): Result<String> = withContext(Dispatchers.IO) {
        val trimmed = requestedName.trim()
        if (trimmed.isEmpty() || trimmed.contains('/') || trimmed.contains('\\')) {
            return@withContext Result.failure(IllegalArgumentException("Invalid file name"))
        }

        val source = File(oldPath)
        if (!source.exists()) {
            return@withContext Result.failure(IllegalStateException("File no longer exists"))
        }

        val finalName = if (source.isFile && source.extension.isNotEmpty() && !trimmed.contains('.')) {
            "$trimmed.${source.extension}"
        } else {
            trimmed
        }

        val target = File(source.parentFile, finalName)
        if (target.exists() && target.absolutePath != source.absolutePath) {
            return@withContext Result.failure(IllegalStateException("A file or folder with that name already exists"))
        }

        val renamed = source.renameTo(target)
        if (!renamed) {
            return@withContext Result.failure(IllegalStateException("Rename failed. Verify All Files Access permission."))
        }

        if (source.isFile) {
            progressDao.renameProgress(oldPath, target.absolutePath, target.nameWithoutExtension)
        }
        MediaScannerConnection.scanFile(
            context,
            arrayOf(oldPath, target.absolutePath),
            null,
            null
        )
        Result.success(target.absolutePath)
    }

    suspend fun moveFilesToFolder(paths: Collection<String>, destinationFolderPath: String): Int = withContext(Dispatchers.IO) {
        val destDir = File(destinationFolderPath)
        if (!destDir.exists() || !destDir.isDirectory) return@withContext 0

        var movedCount = 0
        val scanList = mutableListOf<String>()

        for (path in paths) {
            val source = File(path)
            if (!source.exists() || source.parentFile?.absolutePath == destDir.absolutePath) continue

            var target = File(destDir, source.name)
            var suffix = 1
            while (target.exists()) {
                val stem = source.nameWithoutExtension
                val ext = source.extension
                val candidate = if (ext.isNotEmpty()) "${stem}_$suffix.$ext" else "${stem}_$suffix"
                target = File(destDir, candidate)
                suffix++
            }

            val moved = source.renameTo(target) || run {
                try {
                    if (source.isDirectory) {
                        source.copyRecursively(target, overwrite = false) && source.deleteRecursively()
                    } else {
                        source.copyTo(target, overwrite = false)
                        source.delete()
                    }
                } catch (_: Exception) {
                    false
                }
            }

            if (moved) {
                movedCount++
                scanList.add(source.absolutePath)
                scanList.add(target.absolutePath)
                if (target.isFile) {
                    progressDao.renameProgress(source.absolutePath, target.absolutePath, target.nameWithoutExtension)
                }
            }
        }

        if (scanList.isNotEmpty()) {
            MediaScannerConnection.scanFile(context, scanList.toTypedArray(), null, null)
        }
        movedCount
    }

    fun shareVideos(paths: Collection<String>) {
        val uris = ArrayList<android.net.Uri>()
        for (path in paths) {
            val file = File(path)
            if (file.exists() && file.isFile) {
                runCatching {
                    val uri = FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        file
                    )
                    uris.add(uri)
                }
            }
        }
        if (uris.isEmpty()) return

        val intent = if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).apply {
                type = "video/*"
                putExtra(Intent.EXTRA_STREAM, uris.first())
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = "video/*"
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
        val chooser = Intent.createChooser(intent, "Share video").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    suspend fun loadTechnicalDetails(videoPath: String, subtitlePath: String?): VideoTechnicalDetails = withContext(Dispatchers.IO) {
        val file = File(videoPath)
        val retriever = MediaMetadataRetriever()
        var duration = 0L
        var width = 0
        var height = 0
        var mimeType = "video/${file.extension.lowercase()}"
        var bitrate = 0L
        var frameRate = "—"
        var hasAudio = true

        try {
            retriever.setDataSource(videoPath)
            duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE)?.let { mimeType = it }
            bitrate = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toLongOrNull() ?: 0L
            val captureFps = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CAPTURE_FRAMERATE)
            if (!captureFps.isNullOrBlank()) {
                frameRate = "$captureFps fps"
            }
            hasAudio = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO) != null
        } catch (_: Exception) {
            // Fall back to file metadata only
        } finally {
            runCatching { retriever.release() }
        }

        VideoTechnicalDetails(
            name = file.name,
            path = file.absolutePath,
            sizeBytes = file.length(),
            lastModified = file.lastModified(),
            durationMs = duration,
            width = width,
            height = height,
            mimeType = mimeType,
            bitrateBps = bitrate,
            frameRate = frameRate,
            hasAudio = hasAudio,
            subtitlePath = subtitlePath
        )
    }

    suspend fun listWritableDirectories(parentPath: String = Environment.getExternalStorageDirectory().absolutePath): List<File> =
        withContext(Dispatchers.IO) {
            val dir = File(parentPath)
            dir.listFiles()
                ?.filter { it.isDirectory && !it.name.startsWith(".") && it.name != "Android" && it.canWrite() }
                ?.sortedBy { it.name.lowercase() }
                ?: emptyList()
        }

    suspend fun listSubtitleFiles(directoryPath: String): List<File> = withContext(Dispatchers.IO) {
        val dir = File(directoryPath)
        if (!dir.exists() || !dir.isDirectory) return@withContext emptyList()
        dir.listFiles()
            ?.filter { file ->
                (file.isDirectory && !file.name.startsWith(".") && file.name != "Android") ||
                    (file.isFile && file.extension.lowercase() in RootStorageScanner.SUBTITLE_EXTENSIONS)
            }
            ?.sortedWith(compareByDescending<File> { it.isDirectory }.thenBy { it.name.lowercase() })
            ?: emptyList()
    }
}
