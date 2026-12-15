package com.example.player

import android.app.Application
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import androidx.annotation.OptIn
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.mediacodec.MediaCodecInfo
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import com.example.data.db.VibeDatabase
import com.example.data.db.VideoProgressEntity
import com.example.data.prefs.AspectRatioMode
import com.example.data.prefs.DecoderMode
import com.example.data.prefs.PlayerSettings
import com.example.data.prefs.PreferencesRepository
import com.example.data.prefs.ResumeBehavior
import com.example.data.prefs.SubtitleEncoding
import com.example.data.storage.FormatUtils
import com.example.data.storage.VideoItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.TimeUnit

@OptIn(UnstableApi::class)
class PlayerViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val progressDao = VibeDatabase.getInstance(appContext).videoProgressDao()
    val preferencesRepository = PreferencesRepository(appContext)
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val audioEffects = AudioEffectsController()

    val settingsFlow: StateFlow<PlayerSettings> = preferencesRepository.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = PlayerSettings()
    )

    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    private val _playerInstance = MutableStateFlow<ExoPlayer?>(null)
    val playerInstance: StateFlow<ExoPlayer?> = _playerInstance.asStateFlow()

    private var trackSelector: DefaultTrackSelector? = null
    private var localQueue: List<VideoItem> = emptyList()
    private var queueIndex: Int = 0
    private var currentStreamSource: PlaybackSource.NetworkStream? = null
    private var currentExternalUri: PlaybackSource.ExternalUri? = null

    private var externalSubtitleCues: List<SubtitleCue> = emptyList()
    private var embeddedCueText: String? = null
    private var savedSpeedBefore2x: Float = 1.0f
    private var lastSavedDbTimeMs: Long = 0L

    private var tickerJob: Job? = null
    private var hudClearJob: Job? = null
    private var autoHideControlsJob: Job? = null
    private var sleepEndRealtimeMs: Long? = null

    init {
        syncSystemVolumeToState()
    }

    fun startPlayback(source: PlaybackSource) {
        viewModelScope.launch {
            val settings = preferencesRepository.settingsFlow.first()
            _uiState.update {
                it.copy(
                    decoderMode = settings.decoderMode,
                    showRemainingTime = settings.showRemainingTime,
                    backgroundPlayActive = settings.backgroundPlayEnabled,
                    errorMessage = null,
                    abPointA = null,
                    abPointB = null,
                    zoomScale = 1f,
                    panOffsetX = 0f,
                    panOffsetY = 0f,
                    isLocked = false,
                    controlsVisible = true
                )
            }

            when (source) {
                is PlaybackSource.LocalQueue -> {
                    localQueue = source.videos
                    queueIndex = source.startIndex.coerceIn(0, maxOf(0, localQueue.lastIndex))
                    currentStreamSource = null
                    currentExternalUri = null
                    playCurrentLocalItem(startFromBeginning = source.startFromBeginning, settings = settings)
                }

                is PlaybackSource.NetworkStream -> {
                    localQueue = emptyList()
                    queueIndex = 0
                    currentStreamSource = source
                    currentExternalUri = null
                    playNetworkStream(source, settings)
                }

                is PlaybackSource.ExternalUri -> {
                    localQueue = emptyList()
                    queueIndex = 0
                    currentStreamSource = null
                    currentExternalUri = source
                    playExternalUri(source, settings)
                }
            }
        }
    }

    private suspend fun playCurrentLocalItem(startFromBeginning: Boolean, settings: PlayerSettings) {
        val video = localQueue.getOrNull(queueIndex) ?: return
        val savedProgress = progressDao.getProgress(video.path)

        val resumePos = when {
            startFromBeginning -> 0L
            savedProgress == null -> 0L
            savedProgress.isWatched -> 0L
            settings.resumeBehavior == ResumeBehavior.START_OVER -> 0L
            settings.resumeBehavior == ResumeBehavior.ASK && savedProgress.positionMs > 5_000L -> {
                _uiState.update { it.copy(pendingResumePromptMs = savedProgress.positionMs) }
                0L
            }
            else -> savedProgress.positionMs
        }

        val speed = savedProgress?.playbackSpeed?.coerceIn(0.25f, 4.0f) ?: 1.0f
        val subPath = savedProgress?.externalSubtitlePath?.takeIf { File(it).exists() }
            ?: if (settings.autoLoadExternalSubtitles) video.externalSubtitlePath else null

        val cues = if (subPath != null) {
            withContext(Dispatchers.IO) {
                SubtitleParser.parseFile(subPath, settings.subtitleEncoding.charsetName)
            }
        } else {
            emptyList()
        }
        externalSubtitleCues = cues
        embeddedCueText = null

        _uiState.update {
            it.copy(
                title = if (settings.showFileExtension) video.name else video.nameWithoutExtension,
                currentPathOrUrl = video.path,
                currentFolderPath = video.folderPath,
                isNetworkStream = false,
                playbackSpeed = speed,
                externalSubtitlePath = subPath,
                subtitleSyncMs = savedProgress?.subtitleDelayMs ?: 0L,
                audioDelayMs = savedProgress?.audioDelayMs ?: settings.defaultAudioDelayMs,
                subtitleEnabled = true,
                currentSubtitleText = null,
                abPointA = null,
                abPointB = null,
                hasPrevious = queueIndex > 0,
                hasNext = queueIndex < localQueue.lastIndex,
                queueIndex = queueIndex,
                queueSize = localQueue.size,
                errorMessage = null
            )
        }

        val player = ensurePlayer(
            decoderMode = _uiState.value.decoderMode,
            userAgent = "",
            referer = ""
        )
        val mediaItem = MediaItem.Builder()
            .setUri(Uri.fromFile(File(video.path)))
            .setMediaMetadata(MediaMetadata.Builder().setTitle(video.nameWithoutExtension).build())
            .build()

        player.setMediaItem(mediaItem, resumePos)
        player.playbackParameters = PlaybackParameters(speed)
        player.prepare()
        player.playWhenReady = true
        startTicker()
        scheduleAutoHideControls()
    }

    private suspend fun playNetworkStream(stream: PlaybackSource.NetworkStream, settings: PlayerSettings) {
        externalSubtitleCues = emptyList()
        embeddedCueText = null

        val resolvedTitle = stream.title.ifBlank {
            stream.url.substringAfterLast('/').substringBefore('?').ifBlank { "Network Stream" }
        }

        _uiState.update {
            it.copy(
                title = resolvedTitle,
                currentPathOrUrl = stream.url,
                currentFolderPath = Environment.getExternalStorageDirectory().absolutePath,
                isNetworkStream = true,
                playbackSpeed = 1.0f,
                externalSubtitlePath = null,
                subtitleSyncMs = 0L,
                audioDelayMs = settings.defaultAudioDelayMs,
                currentSubtitleText = null,
                abPointA = null,
                abPointB = null,
                hasPrevious = false,
                hasNext = false,
                queueIndex = 0,
                queueSize = 1,
                errorMessage = null,
                pendingResumePromptMs = null
            )
        }

        val player = ensurePlayer(
            decoderMode = _uiState.value.decoderMode,
            userAgent = stream.userAgent,
            referer = stream.referer
        )
        val mediaItem = MediaItem.Builder()
            .setUri(Uri.parse(stream.url))
            .setMediaMetadata(MediaMetadata.Builder().setTitle(resolvedTitle).build())
            .build()

        player.setMediaItem(mediaItem)
        player.playbackParameters = PlaybackParameters(1.0f)
        player.prepare()
        player.playWhenReady = true
        startTicker()
        scheduleAutoHideControls()
    }

    private suspend fun playExternalUri(source: PlaybackSource.ExternalUri, settings: PlayerSettings) {
        externalSubtitleCues = emptyList()
        embeddedCueText = null

        _uiState.update {
            it.copy(
                title = source.title.ifBlank { "Video" },
                currentPathOrUrl = source.uriString,
                currentFolderPath = Environment.getExternalStorageDirectory().absolutePath,
                isNetworkStream = source.uriString.startsWith("http") || source.uriString.startsWith("rtsp"),
                playbackSpeed = 1.0f,
                externalSubtitlePath = null,
                subtitleSyncMs = 0L,
                audioDelayMs = settings.defaultAudioDelayMs,
                hasPrevious = false,
                hasNext = false,
                queueIndex = 0,
                queueSize = 1,
                errorMessage = null
            )
        }

        val player = ensurePlayer(_uiState.value.decoderMode, "", "")
        val mediaItem = MediaItem.Builder()
            .setUri(Uri.parse(source.uriString))
            .setMediaMetadata(MediaMetadata.Builder().setTitle(source.title).build())
            .build()
        player.setMediaItem(mediaItem)
        player.prepare()
        player.playWhenReady = true
        startTicker()
        scheduleAutoHideControls()
    }

    private fun ensurePlayer(
        decoderMode: DecoderMode,
        userAgent: String,
        referer: String,
        forceRecreate: Boolean = false
    ): ExoPlayer {
        val existing = _playerInstance.value
        if (existing != null && !forceRecreate && userAgent.isEmpty() && referer.isEmpty()) {
            return existing
        }

        existing?.release()

        val selector = DefaultTrackSelector(appContext)
        trackSelector = selector

        val renderersFactory = DefaultRenderersFactory(appContext).apply {
            setEnableDecoderFallback(true)
            when (decoderMode) {
                DecoderMode.HW -> {
                    setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_OFF)
                }
                DecoderMode.HW_PLUS -> {
                    setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)
                }
                DecoderMode.SW -> {
                    setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER)
                    setMediaCodecSelector { mimeType, requiresSecureDecoder, requiresTunnelingDecoder ->
                        val all = MediaCodecSelector.DEFAULT.getDecoderInfos(
                            mimeType,
                            requiresSecureDecoder,
                            requiresTunnelingDecoder
                        )
                        val swFirst = all.sortedByDescending { info: MediaCodecInfo ->
                            info.softwareOnly ||
                                info.name.startsWith("c2.android.", ignoreCase = true) ||
                                info.name.startsWith("OMX.google.", ignoreCase = true)
                        }
                        swFirst
                    }
                }
            }
        }

        val okHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()

        val httpFactory = OkHttpDataSource.Factory(okHttpClient).apply {
            setUserAgent(userAgent.ifBlank { "VibePlayer/1.0 (Android)" })
            if (referer.isNotBlank()) {
                setDefaultRequestProperties(mapOf("Referer" to referer))
            }
        }
        val dataSourceFactory = DefaultDataSource.Factory(appContext, httpFactory)
        val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory)

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()

        val exoPlayer = ExoPlayer.Builder(appContext, renderersFactory)
            .setTrackSelector(selector)
            .setMediaSourceFactory(mediaSourceFactory)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .build()

        exoPlayer.addListener(playerListener)
        _playerInstance.value = exoPlayer
        VibePlaybackService.sharedPlayer = exoPlayer

        if (exoPlayer.audioSessionId != C.AUDIO_SESSION_ID_UNSET) {
            val fx = audioEffects.attachToSession(exoPlayer.audioSessionId)
            _uiState.update { it.copy(effectsState = fx) }
        }

        return exoPlayer
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _uiState.update { it.copy(isPlaying = isPlaying) }
            if (isPlaying) {
                scheduleAutoHideControls()
            } else {
                saveProgressSnapshot()
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val buffering = playbackState == Player.STATE_BUFFERING
            _uiState.update { it.copy(isBuffering = buffering) }

            if (playbackState == Player.STATE_READY) {
                val player = _playerInstance.value ?: return
                val fx = audioEffects.attachToSession(player.audioSessionId)
                _uiState.update {
                    it.copy(
                        durationMs = player.duration.coerceAtLeast(0L),
                        effectsState = fx,
                        errorMessage = null
                    )
                }
            } else if (playbackState == Player.STATE_ENDED) {
                handleVideoEnded()
            }
        }

        override fun onTracksChanged(tracks: Tracks) {
            extractTrackLists(tracks)
        }

        override fun onVideoSizeChanged(videoSize: VideoSize) {
            _uiState.update {
                it.copy(
                    videoWidth = videoSize.width,
                    videoHeight = videoSize.height
                )
            }
        }

        override fun onCues(cueGroup: CueGroup) {
            if (_uiState.value.externalSubtitlePath == null) {
                val text = cueGroup.cues
                    .mapNotNull { it.text?.toString()?.trim() }
                    .filter { it.isNotEmpty() }
                    .joinToString("\n")
                    .ifEmpty { null }
                embeddedCueText = text
                if (_uiState.value.subtitleEnabled) {
                    _uiState.update { it.copy(currentSubtitleText = text) }
                }
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            val state = _uiState.value
            val settings = settingsFlow.value
            // Automatic HW -> SW decoder fallback just like MX Player
            if (settings.swFallbackOnError && state.decoderMode != DecoderMode.SW) {
                showHud(GestureHudState.Toast("Switching to SW Decoder..."))
                switchDecoder(DecoderMode.SW)
            } else {
                _uiState.update {
                    it.copy(
                        isPlaying = false,
                        isBuffering = false,
                        errorMessage = error.localizedMessage ?: "Unable to play this media (${error.errorCodeName})"
                    )
                }
            }
        }
    }

    private fun extractTrackLists(tracks: Tracks) {
        val audioList = mutableListOf<MediaTrackOption>()
        val subList = mutableListOf<MediaTrackOption>()

        tracks.groups.forEachIndexed { groupIdx, group ->
            when (group.type) {
                C.TRACK_TYPE_AUDIO -> {
                    for (trackIdx in 0 until group.length) {
                        val format = group.getTrackFormat(trackIdx)
                        val lang = format.language?.uppercase() ?: "UND"
                        val ch = if (format.channelCount > 0) "${format.channelCount}ch" else ""
                        val codec = format.sampleMimeType?.substringAfter('/')?.uppercase().orEmpty()
                        val label = listOfNotNull(
                            format.label?.takeIf { it.isNotBlank() } ?: "Audio Track ${audioList.size + 1}",
                            lang.takeIf { it != "UND" },
                            codec.takeIf { it.isNotBlank() },
                            ch.takeIf { it.isNotBlank() }
                        ).joinToString(" · ")
                        audioList.add(
                            MediaTrackOption(
                                id = "${groupIdx}_$trackIdx",
                                groupIndex = groupIdx,
                                trackIndex = trackIdx,
                                label = label,
                                language = format.language,
                                codec = codec,
                                channels = format.channelCount,
                                isSelected = group.isTrackSelected(trackIdx)
                            )
                        )
                    }
                }

                C.TRACK_TYPE_TEXT -> {
                    for (trackIdx in 0 until group.length) {
                        val format = group.getTrackFormat(trackIdx)
                        val lang = format.language?.uppercase() ?: ""
                        val label = listOfNotNull(
                            format.label?.takeIf { it.isNotBlank() } ?: "Subtitle ${subList.size + 1}",
                            lang.takeIf { it.isNotBlank() && it != "UND" }
                        ).joinToString(" · ")
                        subList.add(
                            MediaTrackOption(
                                id = "${groupIdx}_$trackIdx",
                                groupIndex = groupIdx,
                                trackIndex = trackIdx,
                                label = label,
                                language = format.language,
                                codec = format.sampleMimeType?.substringAfter('/')?.uppercase(),
                                isSelected = group.isTrackSelected(trackIdx)
                            )
                        )
                    }
                }
            }
        }

        _uiState.update {
            it.copy(
                audioTracks = audioList,
                embeddedSubtitles = subList
            )
        }
    }

    private fun handleVideoEnded() {
        val state = _uiState.value
        saveProgressSnapshot(markWatched = true)

        if (state.sleepAfterCurrentVideo) {
            _uiState.update { it.copy(sleepAfterCurrentVideo = false, isPlaying = false) }
            showHud(GestureHudState.Toast("Sleep timer: paused at end of video"))
            return
        }

        when (state.repeatMode) {
            RepeatModeOption.REPEAT_ONE -> {
                _playerInstance.value?.seekTo(0L)
                _playerInstance.value?.playWhenReady = true
            }

            RepeatModeOption.REPEAT_ALL -> {
                if (localQueue.isNotEmpty()) {
                    queueIndex = if (state.shuffleEnabled && localQueue.size > 1) {
                        (localQueue.indices - queueIndex).random()
                    } else {
                        (queueIndex + 1) % localQueue.size
                    }
                    viewModelScope.launch {
                        playCurrentLocalItem(startFromBeginning = true, settings = settingsFlow.value)
                    }
                } else {
                    _playerInstance.value?.seekTo(0L)
                    _playerInstance.value?.playWhenReady = true
                }
            }

            RepeatModeOption.OFF -> {
                if (settingsFlow.value.autoPlayNext && localQueue.isNotEmpty() && queueIndex < localQueue.lastIndex) {
                    playNext()
                }
            }
        }
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = viewModelScope.launch {
            while (isActive) {
                val player = _playerInstance.value
                if (player != null) {
                    val pos = player.currentPosition.coerceAtLeast(0L)
                    val dur = player.duration.coerceAtLeast(0L)
                    val buf = player.bufferedPosition.coerceAtLeast(0L)
                    val state = _uiState.value

                    // Enforce A-B Repeat loop
                    if (state.abPointA != null && state.abPointB != null && pos >= state.abPointB) {
                        player.seekTo(state.abPointA)
                    }

                    // Enforce Sleep Timer countdown
                    val sleepEnd = sleepEndRealtimeMs
                    var remainingSleep: Long? = null
                    if (sleepEnd != null) {
                        val left = sleepEnd - System.currentTimeMillis()
                        if (left <= 0L) {
                            sleepEndRealtimeMs = null
                            player.playWhenReady = false
                            showHud(GestureHudState.Toast("Sleep timer finished"))
                        } else {
                            remainingSleep = left
                        }
                    }

                    // Live external subtitle cue lookup (instant sync support)
                    val subText = if (!state.subtitleEnabled) {
                        null
                    } else if (state.externalSubtitlePath != null) {
                        SubtitleParser.findActiveText(externalSubtitleCues, pos, state.subtitleSyncMs)
                    } else {
                        embeddedCueText
                    }

                    _uiState.update {
                        it.copy(
                            positionMs = pos,
                            durationMs = dur,
                            bufferedPositionMs = buf,
                            sleepTimerRemainingMs = remainingSleep,
                            currentSubtitleText = subText
                        )
                    }

                    // Periodically save resume position every 4 seconds
                    val now = System.currentTimeMillis()
                    if (player.isPlaying && now - lastSavedDbTimeMs > 4000L) {
                        lastSavedDbTimeMs = now
                        saveProgressSnapshot()
                    }
                }
                delay(100L)
            }
        }
    }

    // --- Playback Controls ---

    fun togglePlayPause() {
        val player = _playerInstance.value ?: return
        if (player.playbackState == Player.STATE_ENDED) {
            player.seekTo(0L)
            player.playWhenReady = true
        } else {
            player.playWhenReady = !player.playWhenReady
        }
        scheduleAutoHideControls()
    }

    fun seekTo(positionMs: Long) {
        val player = _playerInstance.value ?: return
        val duration = player.duration.coerceAtLeast(0L)
        val clamped = if (duration > 0L) positionMs.coerceIn(0L, duration) else positionMs.coerceAtLeast(0L)
        player.seekTo(clamped)
        _uiState.update { it.copy(positionMs = clamped) }
    }

    fun seekBy(deltaMs: Long) {
        val player = _playerInstance.value ?: return
        seekTo(player.currentPosition + deltaMs)
    }

    fun stepFrame(forward: Boolean) {
        val player = _playerInstance.value ?: return
        player.playWhenReady = false
        val stepMs = if (forward) 42L else -42L
        seekTo(player.currentPosition + stepMs)
        showHud(GestureHudState.Toast(if (forward) "Next Frame (+1)" else "Previous Frame (-1)"))
    }

    fun playNext() {
        if (localQueue.isEmpty()) return
        val nextIdx = if (_uiState.value.shuffleEnabled && localQueue.size > 1) {
            (localQueue.indices - queueIndex).random()
        } else {
            queueIndex + 1
        }
        if (nextIdx in localQueue.indices) {
            saveProgressSnapshot()
            queueIndex = nextIdx
            viewModelScope.launch {
                playCurrentLocalItem(startFromBeginning = false, settings = settingsFlow.value)
            }
        }
    }

    fun playPrevious() {
        val player = _playerInstance.value
        if (player != null && player.currentPosition > 5000L) {
            seekTo(0L)
            return
        }
        if (localQueue.isEmpty()) return
        val prevIdx = queueIndex - 1
        if (prevIdx in localQueue.indices) {
            saveProgressSnapshot()
            queueIndex = prevIdx
            viewModelScope.launch {
                playCurrentLocalItem(startFromBeginning = false, settings = settingsFlow.value)
            }
        }
    }

    fun acceptResumePrompt() {
        val pos = _uiState.value.pendingResumePromptMs ?: return
        _uiState.update { it.copy(pendingResumePromptMs = null) }
        seekTo(pos)
    }

    fun dismissResumePrompt() {
        _uiState.update { it.copy(pendingResumePromptMs = null) }
    }

    // --- Decoder (HW / HW+ / SW) ---

    fun switchDecoder(mode: DecoderMode) {
        val player = _playerInstance.value
        val currentPos = player?.currentPosition ?: _uiState.value.positionMs
        val wasPlaying = player?.playWhenReady ?: true

        _uiState.update { it.copy(decoderMode = mode, errorMessage = null) }
        showHud(GestureHudState.Toast("Decoder: ${mode.label}"))

        viewModelScope.launch {
            preferencesRepository.update { it.copy(decoderMode = mode) }
            val stream = currentStreamSource
            val recreated = ensurePlayer(
                decoderMode = mode,
                userAgent = stream?.userAgent.orEmpty(),
                referer = stream?.referer.orEmpty(),
                forceRecreate = true
            )
            val uri = when {
                stream != null -> Uri.parse(stream.url)
                currentExternalUri != null -> Uri.parse(currentExternalUri!!.uriString)
                else -> Uri.fromFile(File(_uiState.value.currentPathOrUrl))
            }
            recreated.setMediaItem(MediaItem.fromUri(uri), currentPos)
            recreated.playbackParameters = PlaybackParameters(_uiState.value.playbackSpeed)
            recreated.prepare()
            recreated.playWhenReady = wasPlaying
        }
    }

    fun cycleDecoder() {
        val next = when (_uiState.value.decoderMode) {
            DecoderMode.HW -> DecoderMode.HW_PLUS
            DecoderMode.HW_PLUS -> DecoderMode.SW
            DecoderMode.SW -> DecoderMode.HW
        }
        switchDecoder(next)
    }

    // --- Speed, Mute, Repeat, Shuffle ---

    fun setPlaybackSpeed(speed: Float) {
        val clamped = (Math.round(speed * 20f) / 20f).coerceIn(0.25f, 4.0f)
        _playerInstance.value?.playbackParameters = PlaybackParameters(clamped)
        _uiState.update { it.copy(playbackSpeed = clamped) }
        showHud(GestureHudState.Toast("Speed: ${String.format("%.2fx", clamped)}"))
    }

    fun setTemporary2xHold(active: Boolean) {
        if (!settingsFlow.value.gestureLongPress2x) return
        val player = _playerInstance.value ?: return
        if (active) {
            if (!_uiState.value.isTemporary2xActive) {
                savedSpeedBefore2x = _uiState.value.playbackSpeed
                player.playbackParameters = PlaybackParameters(2.0f)
                _uiState.update { it.copy(isTemporary2xActive = true, hudState = GestureHudState.SpeedHold(2.0f)) }
            }
        } else if (_uiState.value.isTemporary2xActive) {
            player.playbackParameters = PlaybackParameters(savedSpeedBefore2x)
            _uiState.update { it.copy(isTemporary2xActive = false, hudState = null) }
        }
    }

    fun toggleMute() {
        val player = _playerInstance.value ?: return
        val nextMuted = !_uiState.value.isMuted
        player.volume = if (nextMuted) 0f else 1f
        _uiState.update { it.copy(isMuted = nextMuted) }
        showHud(GestureHudState.Toast(if (nextMuted) "Muted" else "Unmuted"))
    }

    fun cycleRepeatMode() {
        val next = when (_uiState.value.repeatMode) {
            RepeatModeOption.OFF -> RepeatModeOption.REPEAT_ONE
            RepeatModeOption.REPEAT_ONE -> RepeatModeOption.REPEAT_ALL
            RepeatModeOption.REPEAT_ALL -> RepeatModeOption.OFF
        }
        _uiState.update { it.copy(repeatMode = next) }
        showHud(GestureHudState.Toast(next.label))
    }

    fun toggleShuffle() {
        val next = !_uiState.value.shuffleEnabled
        _uiState.update { it.copy(shuffleEnabled = next) }
        showHud(GestureHudState.Toast(if (next) "Shuffle On" else "Shuffle Off"))
    }

    // --- Aspect Ratio, Zoom & Pan ---

    fun cycleAspectRatio() {
        val values = AspectRatioMode.entries
        val nextIndex = (values.indexOf(_uiState.value.aspectRatioMode) + 1) % values.size
        val next = values[nextIndex]
        _uiState.update {
            it.copy(
                aspectRatioMode = next,
                zoomScale = 1f,
                panOffsetX = 0f,
                panOffsetY = 0f
            )
        }
        showHud(GestureHudState.Toast(next.label))
    }

    fun updateZoomAndPan(scaleMultiplier: Float, panDeltaX: Float, panDeltaY: Float) {
        val current = _uiState.value
        val newScale = (current.zoomScale * scaleMultiplier).coerceIn(0.25f, 4.0f)
        val newPanX = if (newScale > 1.02f) (current.panOffsetX + panDeltaX).coerceIn(-1200f, 1200f) else 0f
        val newPanY = if (newScale > 1.02f) (current.panOffsetY + panDeltaY).coerceIn(-1200f, 1200f) else 0f
        _uiState.update {
            it.copy(
                zoomScale = newScale,
                panOffsetX = newPanX,
                panOffsetY = newPanY
            )
        }
        showHud(GestureHudState.Zoom((newScale * 100f).toInt()))
    }

    fun resetZoom() {
        _uiState.update { it.copy(zoomScale = 1f, panOffsetX = 0f, panOffsetY = 0f) }
        showHud(GestureHudState.Toast("Zoom Reset (100%)"))
    }

    // --- Lock, Controls Visibility & Time Format ---

    fun toggleLock() {
        val nextLocked = !_uiState.value.isLocked
        _uiState.update {
            it.copy(
                isLocked = nextLocked,
                controlsVisible = !nextLocked
            )
        }
        if (!nextLocked) scheduleAutoHideControls()
    }

    fun toggleControlsVisibility() {
        if (_uiState.value.isLocked) return
        val next = !_uiState.value.controlsVisible
        _uiState.update { it.copy(controlsVisible = next) }
        if (next) scheduleAutoHideControls() else autoHideControlsJob?.cancel()
    }

    fun showControlsTemporarily() {
        if (_uiState.value.isLocked) return
        _uiState.update { it.copy(controlsVisible = true) }
        scheduleAutoHideControls()
    }

    private fun scheduleAutoHideControls() {
        autoHideControlsJob?.cancel()
        autoHideControlsJob = viewModelScope.launch {
            delay(settingsFlow.value.controlsAutoHideMs)
            if (_uiState.value.isPlaying && !_uiState.value.isLocked) {
                _uiState.update { it.copy(controlsVisible = false) }
            }
        }
    }

    fun toggleRemainingTime() {
        val next = !_uiState.value.showRemainingTime
        _uiState.update { it.copy(showRemainingTime = next) }
        viewModelScope.launch {
            preferencesRepository.update { it.copy(showRemainingTime = next) }
        }
    }

    // --- Volume (0..200% with SW Boost) & Brightness (0..100%) ---

    fun syncSystemVolumeToState() {
        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        val basePct = ((curVol.toFloat() / maxVol.toFloat()) * 100f).toInt().coerceIn(0, 100)
        val total = basePct + _uiState.value.effectsState.volumeBoostPercent
        _uiState.update { it.copy(volumePercent = total) }
    }

    fun adjustVolumeToPercent(targetPercent: Int) {
        val maxAllowed = if (settingsFlow.value.hardwareVolumeBoost200) 200 else 100
        val clamped = targetPercent.coerceIn(0, maxAllowed)
        val maxSys = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)

        if (clamped <= 100) {
            val sysLevel = Math.round((clamped / 100f) * maxSys).coerceIn(0, maxSys)
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, sysLevel, 0)
            val fx = audioEffects.setVolumeBoostPercent(0)
            _uiState.update {
                it.copy(
                    volumePercent = clamped,
                    isMuted = clamped == 0,
                    effectsState = fx
                )
            }
        } else {
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, maxSys, 0)
            val boost = clamped - 100
            val fx = audioEffects.setVolumeBoostPercent(boost)
            _uiState.update {
                it.copy(
                    volumePercent = clamped,
                    isMuted = false,
                    effectsState = fx
                )
            }
        }
        showHud(GestureHudState.Volume(clamped))
    }

    fun updateBrightnessPercent(percent: Int) {
        val clamped = percent.coerceIn(1, 100)
        _uiState.update { it.copy(brightnessPercent = clamped) }
        showHud(GestureHudState.Brightness(clamped))
    }

    // --- Audio Tracks, Audio Sync & Equalizer ---

    fun selectAudioTrack(option: MediaTrackOption?) {
        val player = _playerInstance.value ?: return
        val selector = trackSelector ?: return

        if (option == null) {
            // Disable audio
            selector.setParameters(
                selector.buildUponParameters().setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true)
            )
            showHud(GestureHudState.Toast("Audio Disabled"))
            return
        }

        val group = player.currentTracks.groups.getOrNull(option.groupIndex) ?: return
        selector.setParameters(
            selector.buildUponParameters()
                .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
                .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, option.trackIndex))
        )
        showHud(GestureHudState.Toast("Audio: ${option.label}"))
    }

    fun adjustAudioDelay(delayMs: Long) {
        val clamped = delayMs.coerceIn(-5000L, 5000L)
        _uiState.update { it.copy(audioDelayMs = clamped) }
        showHud(GestureHudState.Toast("Audio Sync: ${FormatUtils.formatSyncMs(clamped)}"))
    }

    fun toggleEqEnabled(enabled: Boolean) {
        val fx = audioEffects.setEqEnabled(enabled)
        _uiState.update { it.copy(effectsState = fx) }
    }

    fun applyEqPreset(preset: EqPreset) {
        val fx = audioEffects.applyPreset(preset)
        _uiState.update { it.copy(effectsState = fx) }
    }

    fun setEqBandLevel(bandIndex: Short, levelMb: Short) {
        val fx = audioEffects.setBandLevel(bandIndex, levelMb)
        _uiState.update { it.copy(effectsState = fx) }
    }

    fun setBassBoost(strength: Int) {
        val fx = audioEffects.setBassBoost(strength)
        _uiState.update { it.copy(effectsState = fx) }
    }

    // --- Subtitles (Embedded + External + Sync + Encoding) ---

    fun setSubtitleEnabled(enabled: Boolean) {
        val selector = trackSelector
        selector?.setParameters(
            selector.buildUponParameters().setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !enabled)
        )
        _uiState.update {
            it.copy(
                subtitleEnabled = enabled,
                currentSubtitleText = if (!enabled) null else it.currentSubtitleText
            )
        }
        showHud(GestureHudState.Toast(if (enabled) "Subtitles On" else "Subtitles Off"))
    }

    fun selectEmbeddedSubtitle(option: MediaTrackOption) {
        val player = _playerInstance.value ?: return
        val selector = trackSelector ?: return
        val group = player.currentTracks.groups.getOrNull(option.groupIndex) ?: return

        externalSubtitleCues = emptyList()
        selector.setParameters(
            selector.buildUponParameters()
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, option.trackIndex))
        )
        _uiState.update {
            it.copy(
                externalSubtitlePath = null,
                subtitleEnabled = true
            )
        }
        showHud(GestureHudState.Toast("Subtitle: ${option.label}"))
    }

    fun loadExternalSubtitle(filePath: String) {
        viewModelScope.launch {
            val encoding = settingsFlow.value.subtitleEncoding
            val cues = withContext(Dispatchers.IO) {
                SubtitleParser.parseFile(filePath, encoding.charsetName)
            }
            externalSubtitleCues = cues
            // Disable embedded text track so external renders cleanly without duplicates
            trackSelector?.let { sel ->
                sel.setParameters(sel.buildUponParameters().setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true))
            }
            _uiState.update {
                it.copy(
                    externalSubtitlePath = filePath,
                    subtitleEnabled = true,
                    subtitleSyncMs = 0L
                )
            }
            showHud(GestureHudState.Toast("Loaded: ${File(filePath).name} (${cues.size} cues)"))
        }
    }

    fun reloadSubtitleEncoding(encoding: SubtitleEncoding) {
        viewModelScope.launch {
            preferencesRepository.update { it.copy(subtitleEncoding = encoding) }
            val subPath = _uiState.value.externalSubtitlePath
            if (subPath != null) {
                val cues = withContext(Dispatchers.IO) {
                    SubtitleParser.parseFile(subPath, encoding.charsetName)
                }
                externalSubtitleCues = cues
                showHud(GestureHudState.Toast("Encoding: ${encoding.label}"))
            }
        }
    }

    fun hideControls() {
        autoHideControlsJob?.cancel()
        _uiState.update { it.copy(controlsVisible = false) }
    }

    fun adjustSubtitleSync(deltaOrAbsoluteMs: Long, isDelta: Boolean = true, showToast: Boolean = true) {
        val next = if (isDelta) _uiState.value.subtitleSyncMs + deltaOrAbsoluteMs else deltaOrAbsoluteMs
        val clamped = next.coerceIn(-60_000L, 60_000L)
        val currentPos = _playerInstance.value?.currentPosition?.coerceAtLeast(0L) ?: _uiState.value.positionMs
        val refreshedText = if (!_uiState.value.subtitleEnabled) {
            null
        } else if (_uiState.value.externalSubtitlePath != null) {
            SubtitleParser.findActiveText(externalSubtitleCues, currentPos, clamped)
        } else {
            embeddedCueText
        }
        _uiState.update {
            it.copy(
                subtitleSyncMs = clamped,
                currentSubtitleText = refreshedText
            )
        }
        if (showToast) {
            showHud(GestureHudState.Toast("Subtitle Sync: ${FormatUtils.formatSyncMs(clamped)}"))
        }
    }

    fun jumpSubtitleCue(next: Boolean) {
        if (externalSubtitleCues.isEmpty()) return
        val target = SubtitleParser.findAdjacentCueStart(
            cues = externalSubtitleCues,
            currentPositionMs = _uiState.value.positionMs,
            syncOffsetMs = _uiState.value.subtitleSyncMs,
            next = next
        )
        if (target != null) {
            seekTo(target)
            showHud(GestureHudState.Toast(if (next) "Next Subtitle Cue" else "Previous Subtitle Cue"))
        }
    }

    fun updateSubtitlePreferences(transform: (PlayerSettings) -> PlayerSettings) {
        viewModelScope.launch {
            preferencesRepository.update(transform)
        }
    }

    // --- A-B Repeat & Sleep Timer ---

    fun toggleABRepeatStep() {
        val state = _uiState.value
        val pos = _playerInstance.value?.currentPosition ?: state.positionMs
        when {
            state.abPointA == null -> {
                _uiState.update { it.copy(abPointA = pos, abPointB = null) }
                showHud(GestureHudState.Toast("A-B Repeat: Point A set (${FormatUtils.formatDuration(pos)})"))
            }

            state.abPointB == null -> {
                if (pos > state.abPointA + 500L) {
                    _uiState.update { it.copy(abPointB = pos) }
                    showHud(
                        GestureHudState.Toast(
                            "A-B Loop: ${FormatUtils.formatDuration(state.abPointA)} → ${FormatUtils.formatDuration(pos)}"
                        )
                    )
                } else {
                    showHud(GestureHudState.Toast("Point B must be after Point A"))
                }
            }

            else -> {
                _uiState.update { it.copy(abPointA = null, abPointB = null) }
                showHud(GestureHudState.Toast("A-B Repeat Cleared"))
            }
        }
    }

    fun clearABRepeat() {
        _uiState.update { it.copy(abPointA = null, abPointB = null) }
    }

    fun setSleepTimerMinutes(minutes: Int?) {
        if (minutes == null) {
            sleepEndRealtimeMs = null
            _uiState.update { it.copy(sleepTimerRemainingMs = null, sleepAfterCurrentVideo = false) }
            showHud(GestureHudState.Toast("Sleep Timer Off"))
        } else if (minutes == -1) {
            sleepEndRealtimeMs = null
            _uiState.update { it.copy(sleepTimerRemainingMs = null, sleepAfterCurrentVideo = true) }
            showHud(GestureHudState.Toast("Sleep after current video"))
        } else {
            val ms = minutes * 60_000L
            sleepEndRealtimeMs = System.currentTimeMillis() + ms
            _uiState.update { it.copy(sleepTimerRemainingMs = ms, sleepAfterCurrentVideo = false) }
            showHud(GestureHudState.Toast("Sleep timer: ${minutes}m"))
        }
    }

    // --- Background Play & PiP ---

    fun toggleBackgroundPlay() {
        val next = !_uiState.value.backgroundPlayActive
        _uiState.update { it.copy(backgroundPlayActive = next) }
        val serviceIntent = Intent(appContext, VibePlaybackService::class.java)
        if (next) {
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    appContext.startForegroundService(serviceIntent)
                } else {
                    appContext.startService(serviceIntent)
                }
            }
            showHud(GestureHudState.Toast("Background Play Enabled"))
        } else {
            runCatching { appContext.stopService(serviceIntent) }
            showHud(GestureHudState.Toast("Background Play Disabled"))
        }
    }

    fun setInPipMode(inPip: Boolean) {
        _uiState.update {
            it.copy(
                isInPipMode = inPip,
                controlsVisible = if (inPip) false else it.controlsVisible
            )
        }
    }

    fun onActivityBackgrounded() {
        saveProgressSnapshot()
        if (!_uiState.value.backgroundPlayActive && !_uiState.value.isInPipMode) {
            _playerInstance.value?.playWhenReady = false
        }
    }

    // --- HUD Helpers ---

    fun showHud(hud: GestureHudState, autoClearMs: Long = 1100L) {
        _uiState.update { it.copy(hudState = hud) }
        hudClearJob?.cancel()
        if (autoClearMs > 0L) {
            hudClearJob = viewModelScope.launch {
                delay(autoClearMs)
                _uiState.update { it.copy(hudState = null) }
            }
        }
    }

    fun clearHud() {
        hudClearJob?.cancel()
        _uiState.update { it.copy(hudState = null) }
    }

    fun saveProgressSnapshot(markWatched: Boolean = false) {
        val state = _uiState.value
        if (state.isNetworkStream || state.currentPathOrUrl.isBlank()) return
        val file = File(state.currentPathOrUrl)
        if (!file.exists()) return

        val player = _playerInstance.value
        val pos = player?.currentPosition?.coerceAtLeast(0L) ?: state.positionMs
        val dur = player?.duration?.coerceAtLeast(0L) ?: state.durationMs
        val watched = markWatched || (dur > 10_000L && pos >= (dur * 0.94f).toLong())

        viewModelScope.launch(Dispatchers.IO) {
            progressDao.upsertProgress(
                VideoProgressEntity(
                    filePath = state.currentPathOrUrl,
                    title = state.title,
                    positionMs = if (watched) 0L else pos,
                    durationMs = dur,
                    lastPlayedAt = System.currentTimeMillis(),
                    isWatched = watched,
                    playbackSpeed = state.playbackSpeed,
                    externalSubtitlePath = state.externalSubtitlePath,
                    subtitleDelayMs = state.subtitleSyncMs,
                    audioDelayMs = state.audioDelayMs
                )
            )
        }
    }

    fun stopAndRelease() {
        saveProgressSnapshot()
        tickerJob?.cancel()
        hudClearJob?.cancel()
        autoHideControlsJob?.cancel()
        audioEffects.release()
        _playerInstance.value?.release()
        _playerInstance.value = null
        VibePlaybackService.sharedPlayer = null
        runCatching { appContext.stopService(Intent(appContext, VibePlaybackService::class.java)) }
    }

    override fun onCleared() {
        stopAndRelease()
        super.onCleared()
    }
}
