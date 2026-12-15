package com.example.data.storage

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.pow

object FormatUtils {

    fun formatDuration(ms: Long): String {
        if (ms <= 0L) return "00:00"
        val totalSec = ms / 1000L
        val hours = totalSec / 3600L
        val minutes = (totalSec % 3600L) / 60L
        val seconds = totalSec % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    fun formatDelta(deltaMs: Long): String {
        val sign = if (deltaMs >= 0L) "+" else "-"
        return "$sign${formatDuration(abs(deltaMs))}"
    }

    fun formatSyncMs(delayMs: Long): String {
        val sec = delayMs / 1000.0
        val sign = if (delayMs > 0L) "+" else ""
        return String.format(Locale.US, "%s%.2fs", sign, sec)
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        val digitGroups = (log10(bytes.toDouble()) / log10(1024.0)).toInt().coerceIn(0, units.lastIndex)
        val value = bytes / 1024.0.pow(digitGroups.toDouble())
        return if (digitGroups <= 1) {
            String.format(Locale.US, "%.0f %s", value, units[digitGroups])
        } else {
            String.format(Locale.US, "%.1f %s", value, units[digitGroups])
        }
    }

    fun formatBitrate(bps: Long): String {
        if (bps <= 0L) return "Unknown"
        val kbps = bps / 1000.0
        return if (kbps >= 1000.0) {
            String.format(Locale.US, "%.2f Mbps", kbps / 1000.0)
        } else {
            String.format(Locale.US, "%.0f kbps", kbps)
        }
    }

    fun formatDate(timestampMs: Long): String {
        if (timestampMs <= 0L) return ""
        val formatter = SimpleDateFormat("MMM dd, yyyy", Locale.US)
        return formatter.format(Date(timestampMs))
    }

    fun formatFolderSummary(subfolderCount: Int, totalVideos: Int): String {
        val parts = mutableListOf<String>()
        if (subfolderCount > 0) {
            parts.add(if (subfolderCount == 1) "1 folder" else "$subfolderCount folders")
        }
        if (totalVideos > 0) {
            parts.add(if (totalVideos == 1) "1 video" else "$totalVideos videos")
        }
        return if (parts.isEmpty()) "Empty" else parts.joinToString(" · ")
    }
}
