package com.example.player

import java.io.File
import java.nio.charset.Charset

data class SubtitleCue(
    val startMs: Long,
    val endMs: Long,
    val text: String
)

object SubtitleParser {

    private val SRT_TIME_REGEX = Regex(
        """(\d{1,2}):(\d{2}):(\d{2})[,.](\d{1,3})\s*-->\s*(\d{1,2}):(\d{2}):(\d{2})[,.](\d{1,3})"""
    )
    private val VTT_SHORT_TIME_REGEX = Regex(
        """(\d{1,2}):(\d{2})\.(\d{1,3})\s*-->\s*(\d{1,2}):(\d{2})\.(\d{1,3})"""
    )
    private val ASS_DIALOGUE_REGEX = Regex(
        """^Dialogue:\s*\d+,(\d+):(\d{2}):(\d{2})\.(\d{2}),(\d+):(\d{2}):(\d{2})\.(\d{2}),[^,]*,[^,]*,[^,]*,[^,]*,[^,]*,[^,]*,(.*)$"""
    )
    private val HTML_TAG_REGEX = Regex("""<[^>]*>""")
    private val ASS_TAG_REGEX = Regex("""\{[^}]*\}""")

    fun parseFile(path: String, charsetName: String = "UTF-8"): List<SubtitleCue> {
        val file = File(path)
        if (!file.exists() || !file.canRead()) return emptyList()

        val charset = runCatching { Charset.forName(charsetName) }.getOrDefault(Charsets.UTF_8)
        val raw = runCatching { file.readBytes().toString(charset) }.getOrElse { return emptyList() }
        val normalized = raw.removePrefix("\uFEFF").replace("\r\n", "\n").replace("\r", "\n")

        return when (file.extension.lowercase()) {
            "ass", "ssa" -> parseAss(normalized)
            "vtt" -> parseSrtOrVtt(normalized)
            else -> parseSrtOrVtt(normalized)
        }.sortedBy { it.startMs }
    }

    private fun parseSrtOrVtt(content: String): List<SubtitleCue> {
        val cues = mutableListOf<SubtitleCue>()
        val blocks = content.split(Regex("""\n{2,}"""))

        for (block in blocks) {
            val lines = block.trim().lines()
            if (lines.isEmpty()) continue

            var timeLineIndex = -1
            var startMs = 0L
            var endMs = 0L

            for (i in lines.indices) {
                val line = lines[i].trim()
                val fullMatch = SRT_TIME_REGEX.find(line)
                if (fullMatch != null) {
                    timeLineIndex = i
                    val g = fullMatch.groupValues
                    startMs = toMs(g[1].toLong(), g[2].toLong(), g[3].toLong(), padMillis(g[4]))
                    endMs = toMs(g[5].toLong(), g[6].toLong(), g[7].toLong(), padMillis(g[8]))
                    break
                }
                val shortMatch = VTT_SHORT_TIME_REGEX.find(line)
                if (shortMatch != null) {
                    timeLineIndex = i
                    val g = shortMatch.groupValues
                    startMs = toMs(0L, g[1].toLong(), g[2].toLong(), padMillis(g[3]))
                    endMs = toMs(0L, g[4].toLong(), g[5].toLong(), padMillis(g[6]))
                    break
                }
            }

            if (timeLineIndex >= 0 && timeLineIndex + 1 < lines.size) {
                val rawText = lines.subList(timeLineIndex + 1, lines.size).joinToString("\n")
                val cleaned = cleanText(rawText)
                if (cleaned.isNotEmpty() && endMs > startMs) {
                    cues.add(SubtitleCue(startMs, endMs, cleaned))
                }
            }
        }
        return cues
    }

    private fun parseAss(content: String): List<SubtitleCue> {
        val cues = mutableListOf<SubtitleCue>()
        for (line in content.lines()) {
            val match = ASS_DIALOGUE_REGEX.matchEntire(line.trim()) ?: continue
            val g = match.groupValues
            val startMs = toMs(g[1].toLong(), g[2].toLong(), g[3].toLong(), g[4].toLong() * 10L)
            val endMs = toMs(g[5].toLong(), g[6].toLong(), g[7].toLong(), g[8].toLong() * 10L)
            val text = cleanText(g[9].replace("\\N", "\n").replace("\\n", "\n"))
            if (text.isNotEmpty() && endMs > startMs) {
                cues.add(SubtitleCue(startMs, endMs, text))
            }
        }
        return cues
    }

    private fun cleanText(raw: String): String {
        return raw
            .replace(ASS_TAG_REGEX, "")
            .replace(HTML_TAG_REGEX, "")
            .trim()
    }

    private fun padMillis(raw: String): Long {
        return when (raw.length) {
            1 -> raw.toLong() * 100L
            2 -> raw.toLong() * 10L
            else -> raw.take(3).toLong()
        }
    }

    private fun toMs(h: Long, m: Long, s: Long, ms: Long): Long {
        return ((h * 3600L) + (m * 60L) + s) * 1000L + ms
    }

    fun findActiveText(cues: List<SubtitleCue>, positionMs: Long, syncOffsetMs: Long): String? {
        if (cues.isEmpty()) return null
        val adjustedPos = positionMs - syncOffsetMs
        if (adjustedPos < 0L) return null

        // Binary search for last cue starting <= adjustedPos
        var low = 0
        var high = cues.lastIndex
        var candidate = -1
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (cues[mid].startMs <= adjustedPos) {
                candidate = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        if (candidate < 0) return null

        // Collect overlapping cues around candidate (handles dual-speaker subtitles)
        val activeLines = mutableListOf<String>()
        var idx = candidate
        while (idx >= 0 && cues[idx].endMs >= adjustedPos) {
            if (cues[idx].startMs <= adjustedPos && adjustedPos <= cues[idx].endMs) {
                activeLines.add(0, cues[idx].text)
            }
            if (adjustedPos - cues[idx].startMs > 15_000L) break
            idx--
        }
        return activeLines.takeIf { it.isNotEmpty() }?.joinToString("\n")
    }

    fun findAdjacentCueStart(
        cues: List<SubtitleCue>,
        currentPositionMs: Long,
        syncOffsetMs: Long,
        next: Boolean
    ): Long? {
        if (cues.isEmpty()) return null
        val adjusted = currentPositionMs - syncOffsetMs
        val targetCue = if (next) {
            cues.firstOrNull { it.startMs > adjusted + 250L }
        } else {
            cues.lastOrNull { it.startMs < adjusted - 600L }
        }
        return targetCue?.let { (it.startMs + syncOffsetMs).coerceAtLeast(0L) }
    }
}
