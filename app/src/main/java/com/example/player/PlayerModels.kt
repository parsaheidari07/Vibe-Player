package com.example.player

import com.example.data.prefs.AspectRatioMode
import com.example.data.prefs.DecoderMode
import com.example.data.storage.VideoItem

sealed class PlaybackSource {
    data class LocalQueue(
        val videos: List<VideoItem>,
        val startIndex: Int,
        val startFromBeginning: Boolean = false
    ) : PlaybackSource()

    data class NetworkStream(
        val url: String,
        val title: String,
        val userAgent: String = "",
        val referer: String = ""
    ) : PlaybackSource()

    data class ExternalUri(
        val uriString: String,
        val title: String
    ) : PlaybackSource()
}

enum class RepeatModeOption(val label: String) {
    OFF("Repeat Off"),
    REPEAT_ONE("Repeat One"),
    REPEAT_ALL("Repeat All")
}

data class MediaTrackOption(
    val id: String,
    val groupIndex: Int,
    val trackIndex: Int,
    val label: String,
    val language: String?,
    val codec: String?,
    val channels: Int = 0,
    val isSelected: Boolean = false
)

sealed class GestureHudState {
    data class Volume(val percent: Int) : GestureHudState() // 0..200
    data class Brightness(val percent: Int) : GestureHudState() // 0..100
    data class Seek(val targetMs: Long, val deltaMs: Long, val durationMs: Long) : GestureHudState()
    data class DoubleTapSkip(val isForward: Boolean, val accumulatedSec: Int) : GestureHudState()
    data class Zoom(val percent: Int) : GestureHudState()
    data class SpeedHold(val speed: Float) : GestureHudState()
    data class Toast(val message: String) : GestureHudState()
}

data class PlayerUiState(
    val title: String = "",
    val currentPathOrUrl: String = "",
    val currentFolderPath: String = "",
    val isNetworkStream: Boolean = false,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val bufferedPositionMs: Long = 0L,
    val playbackSpeed: Float = 1.0f,
    val isTemporary2xActive: Boolean = false,
    val isMuted: Boolean = false,
    val decoderMode: DecoderMode = DecoderMode.HW,
    val aspectRatioMode: AspectRatioMode = AspectRatioMode.FIT,
    val zoomScale: Float = 1f,
    val panOffsetX: Float = 0f,
    val panOffsetY: Float = 0f,
    val isLocked: Boolean = false,
    val controlsVisible: Boolean = true,
    val showRemainingTime: Boolean = false,
    val repeatMode: RepeatModeOption = RepeatModeOption.OFF,
    val shuffleEnabled: Boolean = false,
    val backgroundPlayActive: Boolean = false,
    val isInPipMode: Boolean = false,
    val abPointA: Long? = null,
    val abPointB: Long? = null,
    val sleepTimerRemainingMs: Long? = null,
    val sleepAfterCurrentVideo: Boolean = false,
    val audioTracks: List<MediaTrackOption> = emptyList(),
    val audioDelayMs: Long = 0L,
    val embeddedSubtitles: List<MediaTrackOption> = emptyList(),
    val externalSubtitlePath: String? = null,
    val subtitleEnabled: Boolean = true,
    val subtitleSyncMs: Long = 0L,
    val currentSubtitleText: String? = null,
    val effectsState: AudioEffectsState = AudioEffectsState(),
    val volumePercent: Int = 50,
    val brightnessPercent: Int = 50,
    val videoWidth: Int = 0,
    val videoHeight: Int = 0,
    val hasNext: Boolean = false,
    val hasPrevious: Boolean = false,
    val queueIndex: Int = 0,
    val queueSize: Int = 1,
    val hudState: GestureHudState? = null,
    val errorMessage: String? = null,
    val pendingResumePromptMs: Long? = null
)
