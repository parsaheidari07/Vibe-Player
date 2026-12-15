package com.example.ui.player

import android.app.Activity
import android.content.ContentValues
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.view.PixelCopy
import android.view.SurfaceView
import android.view.View
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.Audiotrack
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.PictureInPictureAlt
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.ScreenRotation
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay5
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.data.prefs.AspectRatioMode
import com.example.data.prefs.OrientationPreference
import com.example.data.prefs.PlayerSettings
import com.example.data.storage.FileOperationsManager
import com.example.data.storage.FormatUtils
import com.example.player.GestureHudState
import com.example.player.PlayerUiState
import com.example.player.PlayerViewModel
import com.example.ui.theme.DeepScrimBlack
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.MutedSilver
import com.example.ui.theme.PureBlack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SheetBlack
import com.example.ui.theme.SubtleBorder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

private enum class GestureAxis { NONE, HORIZONTAL, BRIGHTNESS, VOLUME, PINCH, SUBTITLE_SWIPE }

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    playerViewModel: PlayerViewModel,
    fileOps: FileOperationsManager,
    onExitPlayer: () -> Unit,
    onRequestPip: (videoWidth: Int, videoHeight: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val uiState by playerViewModel.uiState.collectAsStateWithLifecycle()
    val settings by playerViewModel.settingsFlow.collectAsStateWithLifecycle()
    val exoPlayer by playerViewModel.playerInstance.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    var playerViewRef by remember { mutableStateOf<PlayerView?>(null) }
    var showUnlockButton by remember { mutableStateOf(false) }

    var showDecoderSheet by remember { mutableStateOf(false) }
    var showAudioSheet by remember { mutableStateOf(false) }
    var showSubtitleSheet by remember { mutableStateOf(false) }
    var showLiveSubSyncOverlay by remember { mutableStateOf(false) }
    var showSpeedSheet by remember { mutableStateOf(false) }
    var showSleepSheet by remember { mutableStateOf(false) }
    var showToolsSheet by remember { mutableStateOf(false) }

    // Manage orientation, keep screen on, and immersive fullscreen bars
    DisposableEffect(activity, settings.keepScreenOn) {
        val window = activity?.window
        if (window != null) {
            if (settings.keepScreenOn) {
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            if (window != null) {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                val lp = window.attributes
                lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                window.attributes = lp
                WindowCompat.getInsetsController(window, window.decorView)
                    .show(WindowInsetsCompat.Type.systemBars())
            }
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    // Apply initial orientation preference when video dimensions become known
    LaunchedEffect(uiState.videoWidth, uiState.videoHeight, settings.orientationPreference) {
        val act = activity ?: return@LaunchedEffect
        when (settings.orientationPreference) {
            OrientationPreference.LANDSCAPE -> act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            OrientationPreference.PORTRAIT -> act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            OrientationPreference.SENSOR -> act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
            OrientationPreference.AUTO_VIDEO -> {
                if (uiState.videoWidth > 0 && uiState.videoHeight > 0) {
                    act.requestedOrientation = if (uiState.videoWidth >= uiState.videoHeight) {
                        ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                    } else {
                        ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                    }
                }
            }
        }
    }

    // Sync system bar visibility with player controls
    LaunchedEffect(uiState.controlsVisible, uiState.isLocked, uiState.isInPipMode) {
        val window = activity?.window ?: return@LaunchedEffect
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        if (uiState.controlsVisible && !uiState.isLocked && !uiState.isInPipMode) {
            controller.show(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    // Back handling: close live sync bar first, prompt unlock if locked, else exit
    BackHandler {
        when {
            showLiveSubSyncOverlay -> showLiveSubSyncOverlay = false
            uiState.isLocked -> showUnlockButton = true
            else -> {
                playerViewModel.stopAndRelease()
                onExitPlayer()
            }
        }
    }

    // Double-tap tracking state
    var lastTapTimeMs by remember { mutableLongStateOf(0L) }
    var lastTapZone by remember { mutableIntStateOf(-1) } // 0=left, 1=center, 2=right
    var accumulatedSkipSec by remember { mutableIntStateOf(0) }
    var singleTapJob by remember { mutableStateOf<Job?>(null) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(PureBlack)
            .testTag("player_root")
    ) {
        // 1. Video Surface Layer with Aspect Ratio & Pinch-to-Zoom/Pan
        val videoContainerModifier = when (uiState.aspectRatioMode) {
            AspectRatioMode.RATIO_16_9 -> Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
            AspectRatioMode.RATIO_4_3 -> Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .aspectRatio(4f / 3f)
            else -> Modifier.fillMaxSize()
        }

        Box(
            modifier = videoContainerModifier.graphicsLayer {
                scaleX = uiState.zoomScale
                scaleY = uiState.zoomScale
                translationX = uiState.panOffsetX
                translationY = uiState.panOffsetY
            }
        ) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        setShutterBackgroundColor(android.graphics.Color.BLACK)
                        subtitleView?.visibility = View.GONE
                        playerViewRef = this
                    }
                },
                update = { view ->
                    if (view.player !== exoPlayer) {
                        view.player = exoPlayer
                    }
                    view.resizeMode = when (uiState.aspectRatioMode) {
                        AspectRatioMode.FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                        AspectRatioMode.STRETCH -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                        AspectRatioMode.CROP -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                        AspectRatioMode.ORIGINAL -> AspectRatioFrameLayout.RESIZE_MODE_FIXED_HEIGHT
                        AspectRatioMode.RATIO_16_9, AspectRatioMode.RATIO_4_3 -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        // 2. Unified MX-Style Touch & Gesture Layer (disabled in PiP)
        if (!uiState.isInPipMode) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(uiState.isLocked, settings, uiState.durationMs) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val startX = down.position.x
                            val startY = down.position.y
                            val widthPx = size.width.toFloat().coerceAtLeast(1f)
                            val heightPx = size.height.toFloat().coerceAtLeast(1f)

                            if (uiState.isLocked) {
                                // Only handle simple tap to reveal unlock icon
                                var moved = false
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull() ?: break
                                    if (!change.pressed) break
                                    if ((change.position - down.position).getDistance() > 24f) moved = true
                                }
                                if (!moved) {
                                    showUnlockButton = !showUnlockButton
                                }
                                return@awaitEachGesture
                            }

                            var axis = GestureAxis.NONE
                            var isLongPressActive = false
                            val initialVolume = uiState.volumePercent.toFloat()
                            val initialBrightness = run {
                                val winAttr = activity?.window?.attributes?.screenBrightness ?: -1f
                                if (winAttr > 0f) winAttr * 100f else uiState.brightnessPercent.toFloat()
                            }
                            val initialSeekPos = uiState.positionMs
                            var targetSeekPos = initialSeekPos

                            // Schedule long-press 2.0x speed detection
                            val longPressJob = scope.launch {
                                delay(420L)
                                if (axis == GestureAxis.NONE && settings.gestureLongPress2x) {
                                    isLongPressActive = true
                                    playerViewModel.setTemporary2xHold(true)
                                }
                            }

                            var totalDx = 0f
                            var totalDy = 0f

                            while (true) {
                                val event = awaitPointerEvent()
                                val pressedPointers = event.changes.filter { it.pressed }
                                if (pressedPointers.isEmpty()) break

                                // Multi-touch Pinch-to-Zoom & Pan
                                if (pressedPointers.size >= 2 && settings.gesturePinchZoom) {
                                    longPressJob.cancel()
                                    axis = GestureAxis.PINCH
                                    val zoom = event.calculateZoom()
                                    val pan = event.calculatePan()
                                    if (zoom != 1f || pan != Offset.Zero) {
                                        playerViewModel.updateZoomAndPan(zoom, pan.x, pan.y)
                                    }
                                    event.changes.forEach { it.consume() }
                                    continue
                                }

                                val change = pressedPointers.first()
                                val delta = change.position - change.previousPosition
                                totalDx += delta.x
                                totalDy += delta.y

                                if (axis == GestureAxis.NONE && !isLongPressActive) {
                                    val absX = abs(totalDx)
                                    val absY = abs(totalDy)
                                    if (absX > 22f || absY > 22f) {
                                        longPressJob.cancel()
                                        axis = when {
                                            absX > absY -> {
                                                // Subtitle horizontal cue swipe if dragging in bottom 18% with external subtitle
                                                if (settings.gestureSubtitleDrag &&
                                                    startY > heightPx * 0.80f &&
                                                    uiState.externalSubtitlePath != null
                                                ) {
                                                    GestureAxis.SUBTITLE_SWIPE
                                                } else if (settings.gestureHorizontalSeek) {
                                                    GestureAxis.HORIZONTAL
                                                } else {
                                                    GestureAxis.NONE
                                                }
                                            }
                                            startX < widthPx * 0.5f && settings.gestureBrightness -> GestureAxis.BRIGHTNESS
                                            startX >= widthPx * 0.5f && settings.gestureVolume -> GestureAxis.VOLUME
                                            else -> GestureAxis.NONE
                                        }
                                    }
                                }

                                when (axis) {
                                    GestureAxis.HORIZONTAL -> {
                                        val seekRangeMs = minOf(uiState.durationMs.takeIf { it > 0L } ?: 120_000L, 120_000L)
                                        val deltaMs = ((totalDx / widthPx) * seekRangeMs).toLong()
                                        targetSeekPos = (initialSeekPos + deltaMs)
                                            .coerceIn(0L, uiState.durationMs.coerceAtLeast(1L))
                                        playerViewModel.showHud(
                                            GestureHudState.Seek(
                                                targetMs = targetSeekPos,
                                                deltaMs = targetSeekPos - initialSeekPos,
                                                durationMs = uiState.durationMs
                                            ),
                                            autoClearMs = 0L
                                        )
                                        change.consume()
                                    }

                                    GestureAxis.BRIGHTNESS -> {
                                        val pctChange = (-totalDy / (heightPx * 0.65f)) * 100f
                                        val newPct = (initialBrightness + pctChange).toInt().coerceIn(1, 100)
                                        activity?.window?.let { win ->
                                            val lp = win.attributes
                                            lp.screenBrightness = newPct / 100f
                                            win.attributes = lp
                                        }
                                        playerViewModel.updateBrightnessPercent(newPct)
                                        change.consume()
                                    }

                                    GestureAxis.VOLUME -> {
                                        val maxVol = if (settings.hardwareVolumeBoost200) 200f else 100f
                                        val pctChange = (-totalDy / (heightPx * 0.65f)) * maxVol
                                        val newPct = (initialVolume + pctChange).toInt().coerceIn(0, maxVol.toInt())
                                        playerViewModel.adjustVolumeToPercent(newPct)
                                        change.consume()
                                    }

                                    GestureAxis.SUBTITLE_SWIPE -> {
                                        change.consume()
                                    }

                                    else -> Unit
                                }
                            }

                            longPressJob.cancel()

                            if (isLongPressActive) {
                                playerViewModel.setTemporary2xHold(false)
                                return@awaitEachGesture
                            }

                            when (axis) {
                                GestureAxis.HORIZONTAL -> {
                                    playerViewModel.seekTo(targetSeekPos)
                                    playerViewModel.clearHud()
                                }

                                GestureAxis.SUBTITLE_SWIPE -> {
                                    if (abs(totalDx) > 48f) {
                                        playerViewModel.jumpSubtitleCue(next = totalDx > 0f)
                                    }
                                }

                                GestureAxis.NONE -> {
                                    // Single-tap vs Double-tap resolution
                                    val now = System.currentTimeMillis()
                                    val zone = when {
                                        startX < widthPx * 0.32f -> 0
                                        startX > widthPx * 0.68f -> 2
                                        else -> 1
                                    }

                                    if (now - lastTapTimeMs < 290L && zone == lastTapZone) {
                                        singleTapJob?.cancel()
                                        lastTapTimeMs = now
                                        when (zone) {
                                            0 -> if (settings.gestureDoubleTapSeek) {
                                                accumulatedSkipSec += settings.doubleTapSeekSec
                                                playerViewModel.seekBy(-settings.doubleTapSeekSec * 1000L)
                                                playerViewModel.showHud(
                                                    GestureHudState.DoubleTapSkip(
                                                        isForward = false,
                                                        accumulatedSec = accumulatedSkipSec
                                                    ),
                                                    autoClearMs = 850L
                                                )
                                            }
                                            2 -> if (settings.gestureDoubleTapSeek) {
                                                accumulatedSkipSec += settings.doubleTapSeekSec
                                                playerViewModel.seekBy(settings.doubleTapSeekSec * 1000L)
                                                playerViewModel.showHud(
                                                    GestureHudState.DoubleTapSkip(
                                                        isForward = true,
                                                        accumulatedSec = accumulatedSkipSec
                                                    ),
                                                    autoClearMs = 850L
                                                )
                                            }
                                            else -> {
                                                accumulatedSkipSec = 0
                                                playerViewModel.togglePlayPause()
                                            }
                                        }
                                    } else {
                                        lastTapTimeMs = now
                                        lastTapZone = zone
                                        accumulatedSkipSec = 0
                                        singleTapJob?.cancel()
                                        singleTapJob = scope.launch {
                                            delay(260L)
                                            playerViewModel.toggleControlsVisibility()
                                        }
                                    }
                                }

                                else -> Unit
                            }
                        }
                    }
            )
        }

        // 3. Ultra-Minimal Monochrome Subtitle Overlay (Pure White / Pure Black Only)
        val subtitleText = uiState.currentSubtitleText
        if (uiState.subtitleEnabled && !subtitleText.isNullOrBlank()) {
            val bottomOffset = if (uiState.controlsVisible && !uiState.isLocked && !uiState.isInPipMode) {
                (settings.subtitleBottomMarginDp + 108f).dp
            } else {
                settings.subtitleBottomMarginDp.dp
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 24.dp)
                    .padding(bottom = bottomOffset)
                    .then(
                        if (settings.subtitleBackgroundBox) {
                            Modifier
                                .background(PureBlack.copy(alpha = 0.80f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        } else {
                            Modifier
                        }
                    )
            ) {
                Text(
                    text = subtitleText,
                    style = TextStyle(
                        fontFamily = InterFontFamily,
                        fontWeight = if (settings.subtitleBold) FontWeight.SemiBold else FontWeight.Normal,
                        fontSize = settings.subtitleFontSizeSp.sp,
                        lineHeight = (settings.subtitleFontSizeSp * 1.32f).sp,
                        color = PureWhite,
                        textAlign = TextAlign.Center,
                        shadow = if (settings.subtitleOutlineShadow) {
                            Shadow(color = PureBlack, offset = Offset(1.5f, 1.5f), blurRadius = 4f)
                        } else {
                            null
                        }
                    )
                )
            }
        }

        // 4. Buffering Indicator
        if (uiState.isBuffering) {
            CircularProgressIndicator(
                color = PureWhite,
                strokeWidth = 2.5.dp,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(38.dp)
            )
        }

        // 5. Gesture HUD Overlays (Brightness, Volume 200%, Seek Delta, Zoom, 2x Hold, Toast)
        uiState.hudState?.let { hud ->
            PlayerGestureHud(
                hud = hud,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        // 6. Screen Lock Floating Unlock Button
        if (uiState.isLocked && !uiState.isInPipMode) {
            AnimatedVisibility(
                visible = showUnlockButton,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .safeDrawingPadding()
                    .padding(16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(DeepScrimBlack)
                        .border(1.dp, PureWhite, CircleShape)
                        .clickable {
                            showUnlockButton = false
                            playerViewModel.toggleLock()
                        }
                        .testTag("unlock_screen_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LockOpen,
                        contentDescription = stringResource(R.string.cd_unlock_screen),
                        tint = PureWhite,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }

        // 6.5. Floating Live Subtitle Sync Bar (unobstructed scene + bottom subtitles stay fully visible!)
        AnimatedVisibility(
            visible = showLiveSubSyncOverlay && !uiState.isLocked && !uiState.isInPipMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .safeDrawingPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            LiveSubtitleSyncFloatingBar(
                syncMs = uiState.subtitleSyncMs,
                isPlaying = uiState.isPlaying,
                hasExternalSub = uiState.externalSubtitlePath != null,
                onAdjust = { delta, isDelta ->
                    playerViewModel.adjustSubtitleSync(delta, isDelta = isDelta, showToast = false)
                },
                onReplay5s = { playerViewModel.seekBy(-5000L) },
                onTogglePlayPause = playerViewModel::togglePlayPause,
                onDone = { showLiveSubSyncOverlay = false }
            )
        }

        // 7. Fullscreen Minimal Monochrome Controls Overlay
        AnimatedVisibility(
            visible = uiState.controlsVisible && !uiState.isLocked && !uiState.isInPipMode && !showLiveSubSyncOverlay,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            PlayerControlsOverlay(
                uiState = uiState,
                settings = settings,
                onBack = {
                    playerViewModel.stopAndRelease()
                    onExitPlayer()
                },
                onOpenDecoder = { showDecoderSheet = true },
                onOpenAudio = { showAudioSheet = true },
                onOpenSubtitle = { showSubtitleSheet = true },
                onOpenLiveSubSync = {
                    playerViewModel.hideControls()
                    showLiveSubSyncOverlay = true
                },
                onOpenSpeed = { showSpeedSheet = true },
                onOpenSleep = { showSleepSheet = true },
                onOpenTools = { showToolsSheet = true },
                onRotate = {
                    val act = activity ?: return@PlayerControlsOverlay
                    val currentOrientation = act.resources.configuration.orientation
                    act.requestedOrientation = if (currentOrientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE) {
                        ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                    } else {
                        ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                    }
                    playerViewModel.showControlsTemporarily()
                },
                onToggleLock = {
                    showUnlockButton = false
                    playerViewModel.toggleLock()
                },
                onTogglePlayPause = playerViewModel::togglePlayPause,
                onSeekTo = playerViewModel::seekTo,
                onSeekBy = playerViewModel::seekBy,
                onPrevious = playerViewModel::playPrevious,
                onNext = playerViewModel::playNext,
                onCycleAspectRatio = playerViewModel::cycleAspectRatio,
                onToggleRemainingTime = playerViewModel::toggleRemainingTime,
                onToggleABRepeat = playerViewModel::toggleABRepeatStep,
                onToggleBackgroundPlay = playerViewModel::toggleBackgroundPlay,
                onEnterPip = { onRequestPip(uiState.videoWidth, uiState.videoHeight) },
                onCaptureScreenshot = {
                    captureVideoScreenshot(
                        context = context,
                        playerView = playerViewRef,
                        onResult = { msg -> playerViewModel.showHud(GestureHudState.Toast(msg), 1800L) }
                    )
                }
            )
        }

        // 8. Playback Error Overlay
        uiState.errorMessage?.let { error ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(PureBlack.copy(alpha = 0.88f))
                    .padding(28.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Playback Error", style = MaterialTheme.typography.titleLarge, color = PureWhite)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedSilver,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(
                            onClick = { playerViewModel.cycleDecoder() },
                            colors = ButtonDefaults.buttonColors(containerColor = PureWhite, contentColor = PureBlack)
                        ) {
                            Text("Try Next Decoder")
                        }
                        TextButton(onClick = {
                            playerViewModel.stopAndRelease()
                            onExitPlayer()
                        }) {
                            Text("Close", color = PureWhite)
                        }
                    }
                }
            }
        }
    }

    // Resume Prompt Dialog (when user chooses "Ask Before Resuming" in Settings)
    uiState.pendingResumePromptMs?.let { savedPos ->
        AlertDialog(
            onDismissRequest = playerViewModel::dismissResumePrompt,
            containerColor = SheetBlack,
            titleContentColor = PureWhite,
            textContentColor = MutedSilver,
            title = { Text("Resume Playback?") },
            text = { Text("Continue watching from ${FormatUtils.formatDuration(savedPos)}?") },
            confirmButton = {
                Button(
                    onClick = playerViewModel::acceptResumePrompt,
                    colors = ButtonDefaults.buttonColors(containerColor = PureWhite, contentColor = PureBlack)
                ) {
                    Text("Resume")
                }
            },
            dismissButton = {
                TextButton(onClick = playerViewModel::dismissResumePrompt) {
                    Text("Start Over", color = MutedSilver)
                }
            }
        )
    }

    // Bottom Sheets
    if (showDecoderSheet) {
        DecoderSheet(
            currentMode = uiState.decoderMode,
            onSelect = {
                playerViewModel.switchDecoder(it)
                showDecoderSheet = false
            },
            onDismiss = { showDecoderSheet = false }
        )
    }

    if (showAudioSheet) {
        AudioAndEqualizerSheet(
            uiState = uiState,
            onSelectAudioTrack = playerViewModel::selectAudioTrack,
            onAdjustAudioDelay = playerViewModel::adjustAudioDelay,
            onAdjustVolumePercent = playerViewModel::adjustVolumeToPercent,
            onToggleEq = playerViewModel::toggleEqEnabled,
            onSelectEqPreset = playerViewModel::applyEqPreset,
            onBandLevelChange = playerViewModel::setEqBandLevel,
            onBassBoostChange = playerViewModel::setBassBoost,
            onDismiss = { showAudioSheet = false }
        )
    }

    if (showSubtitleSheet) {
        SubtitleSheet(
            uiState = uiState,
            settings = settings,
            fileOps = fileOps,
            onToggleEnabled = playerViewModel::setSubtitleEnabled,
            onSelectEmbedded = playerViewModel::selectEmbeddedSubtitle,
            onLoadExternalFile = playerViewModel::loadExternalSubtitle,
            onAdjustSync = { delta, isDelta ->
                playerViewModel.adjustSubtitleSync(delta, isDelta = isDelta, showToast = true)
            },
            onOpenLiveSync = {
                playerViewModel.hideControls()
                showLiveSubSyncOverlay = true
            },
            onSelectEncoding = playerViewModel::reloadSubtitleEncoding,
            onUpdateSettings = playerViewModel::updateSubtitlePreferences,
            onDismiss = { showSubtitleSheet = false }
        )
    }

    if (showSpeedSheet) {
        SpeedControlSheet(
            currentSpeed = uiState.playbackSpeed,
            onSpeedChange = playerViewModel::setPlaybackSpeed,
            onDismiss = { showSpeedSheet = false }
        )
    }

    if (showSleepSheet) {
        SleepTimerSheet(
            remainingMs = uiState.sleepTimerRemainingMs,
            sleepAfterVideo = uiState.sleepAfterCurrentVideo,
            onSelectMinutes = playerViewModel::setSleepTimerMinutes,
            onDismiss = { showSleepSheet = false }
        )
    }

    if (showToolsSheet) {
        PlayerToolsSheet(
            uiState = uiState,
            onToggleABRepeat = playerViewModel::toggleABRepeatStep,
            onOpenSleepTimer = { showSleepSheet = true },
            onToggleBackgroundPlay = playerViewModel::toggleBackgroundPlay,
            onEnterPip = { onRequestPip(uiState.videoWidth, uiState.videoHeight) },
            onCaptureScreenshot = {
                captureVideoScreenshot(
                    context = context,
                    playerView = playerViewRef,
                    onResult = { msg -> playerViewModel.showHud(GestureHudState.Toast(msg), 1800L) }
                )
            },
            onStepPrevFrame = { playerViewModel.stepFrame(forward = false) },
            onStepNextFrame = { playerViewModel.stepFrame(forward = true) },
            onCycleRepeat = playerViewModel::cycleRepeatMode,
            onToggleShuffle = playerViewModel::toggleShuffle,
            onToggleMute = playerViewModel::toggleMute,
            onResetZoom = playerViewModel::resetZoom,
            onDismiss = { showToolsSheet = false }
        )
    }
}

@Composable
private fun PlayerControlsOverlay(
    uiState: PlayerUiState,
    settings: PlayerSettings,
    onBack: () -> Unit,
    onOpenDecoder: () -> Unit,
    onOpenAudio: () -> Unit,
    onOpenSubtitle: () -> Unit,
    onOpenLiveSubSync: () -> Unit,
    onOpenSpeed: () -> Unit,
    onOpenSleep: () -> Unit,
    onOpenTools: () -> Unit,
    onRotate: () -> Unit,
    onToggleLock: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekBy: (Long) -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onCycleAspectRatio: () -> Unit,
    onToggleRemainingTime: () -> Unit,
    onToggleABRepeat: () -> Unit,
    onToggleBackgroundPlay: () -> Unit,
    onEnterPip: () -> Unit,
    onCaptureScreenshot: () -> Unit
) {
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubPosition by remember { mutableFloatStateOf(0f) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0.0f to Color.Black.copy(alpha = 0.85f),
                    0.26f to Color.Transparent,
                    0.70f to Color.Transparent,
                    1.0f to Color.Black.copy(alpha = 0.90f)
                )
            )
            .safeDrawingPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // TOP BAR + QUICK MX PILLS ROW
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("player_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back),
                        tint = PureWhite
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = uiState.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = PureWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (uiState.queueSize > 1) {
                        Text(
                            text = "${uiState.queueIndex + 1} / ${uiState.queueSize}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedSilver
                        )
                    }
                }

                // HW / HW+ / SW Decoder Pill (signature MX Player button)
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(PureBlack.copy(alpha = 0.7f))
                        .border(1.dp, PureWhite, RoundedCornerShape(6.dp))
                        .clickable(onClick = onOpenDecoder)
                        .padding(horizontal = 9.dp, vertical = 5.dp)
                        .testTag("decoder_pill_button")
                ) {
                    Text(
                        text = uiState.decoderMode.shortLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = PureWhite
                    )
                }

                IconButton(onClick = onOpenAudio, modifier = Modifier.testTag("audio_track_button")) {
                    Icon(Icons.Outlined.Audiotrack, contentDescription = stringResource(R.string.cd_audio_tracks), tint = PureWhite)
                }
                IconButton(onClick = onOpenSubtitle, modifier = Modifier.testTag("subtitle_button")) {
                    Icon(Icons.Outlined.Subtitles, contentDescription = stringResource(R.string.cd_subtitles), tint = PureWhite)
                }
                IconButton(onClick = onRotate, modifier = Modifier.testTag("rotate_button")) {
                    Icon(Icons.Outlined.ScreenRotation, contentDescription = stringResource(R.string.cd_rotate_screen), tint = PureWhite)
                }
                IconButton(onClick = onOpenTools, modifier = Modifier.testTag("player_tools_button")) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = stringResource(R.string.cd_more_options), tint = PureWhite)
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // MX-Style Horizontal Quick Pills Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuickPlayerPill(
                    icon = Icons.Outlined.Speed,
                    label = String.format("%.2gx", uiState.playbackSpeed),
                    active = abs(uiState.playbackSpeed - 1.0f) > 0.02f,
                    onClick = onOpenSpeed
                )
                QuickPlayerPill(
                    icon = Icons.Rounded.Tune,
                    label = if (uiState.subtitleSyncMs != 0L) {
                        "Sync ${FormatUtils.formatSyncMs(uiState.subtitleSyncMs)}"
                    } else {
                        "Sub Sync"
                    },
                    active = uiState.subtitleSyncMs != 0L,
                    onClick = onOpenLiveSubSync
                )
                QuickPlayerPill(
                    icon = Icons.Outlined.Headphones,
                    label = "BG Play",
                    active = uiState.backgroundPlayActive,
                    onClick = onToggleBackgroundPlay
                )
                QuickPlayerPill(
                    icon = Icons.Outlined.PictureInPictureAlt,
                    label = "PiP",
                    active = false,
                    onClick = onEnterPip
                )
                QuickPlayerPill(
                    icon = Icons.Outlined.Repeat,
                    label = when {
                        uiState.abPointA != null && uiState.abPointB != null -> "A-B ON"
                        uiState.abPointA != null -> "Set B"
                        else -> "A-B"
                    },
                    active = uiState.abPointA != null,
                    onClick = onToggleABRepeat
                )
                QuickPlayerPill(
                    icon = Icons.Outlined.Bedtime,
                    label = uiState.sleepTimerRemainingMs?.let { FormatUtils.formatDuration(it) }
                        ?: if (uiState.sleepAfterCurrentVideo) "End" else "Sleep",
                    active = uiState.sleepTimerRemainingMs != null || uiState.sleepAfterCurrentVideo,
                    onClick = onOpenSleep
                )
                QuickPlayerPill(
                    icon = Icons.Outlined.CameraAlt,
                    label = "Capture",
                    active = false,
                    onClick = onCaptureScreenshot
                )
            }
        }

        // BOTTOM CONTROL DECK (Timeline + Lock + Transport + Aspect Ratio)
        Column(modifier = Modifier.fillMaxWidth()) {
            val duration = uiState.durationMs.coerceAtLeast(1L)
            val sliderValue = if (isScrubbing) scrubPosition else uiState.positionMs.toFloat().coerceIn(0f, duration.toFloat())

            // Timecodes row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = FormatUtils.formatDuration(sliderValue.toLong()),
                    style = MaterialTheme.typography.labelMedium,
                    color = PureWhite
                )

                val rightLabel = if (uiState.showRemainingTime && uiState.durationMs > 0L) {
                    "-${FormatUtils.formatDuration((uiState.durationMs - sliderValue.toLong()).coerceAtLeast(0L))}"
                } else {
                    FormatUtils.formatDuration(uiState.durationMs)
                }
                Text(
                    text = rightLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MutedSilver,
                    modifier = Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onToggleRemainingTime
                    )
                )
            }

            // Seekbar with A-B Repeat Markers overlay
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp),
                contentAlignment = Alignment.Center
            ) {
                if (uiState.abPointA != null && uiState.durationMs > 0L) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp)
                            .height(14.dp)
                    ) {
                        val aFrac = (uiState.abPointA.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
                        val ax = size.width * aFrac
                        drawLine(PureWhite, Offset(ax, 0f), Offset(ax, size.height), strokeWidth = 4f)
                        if (uiState.abPointB != null) {
                            val bFrac = (uiState.abPointB.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
                            val bx = size.width * bFrac
                            drawLine(PureWhite, Offset(bx, 0f), Offset(bx, size.height), strokeWidth = 4f)
                        }
                    }
                }

                Slider(
                    value = sliderValue,
                    onValueChange = {
                        isScrubbing = true
                        scrubPosition = it
                    },
                    onValueChangeFinished = {
                        onSeekTo(scrubPosition.toLong())
                        isScrubbing = false
                    },
                    valueRange = 0f..duration.toFloat(),
                    colors = vibeSliderColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("player_seekbar")
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Transport Controls Row: Lock | Prev / Rew / PlayPause / Fwd / Next | Aspect Ratio
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = onToggleLock,
                    modifier = Modifier.testTag("lock_screen_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = stringResource(R.string.cd_lock_screen),
                        tint = PureWhite
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = onPrevious,
                        enabled = uiState.hasPrevious || uiState.positionMs > 5000L
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipPrevious,
                            contentDescription = stringResource(R.string.cd_previous_video),
                            tint = if (uiState.hasPrevious || uiState.positionMs > 5000L) PureWhite else MutedSilver.copy(alpha = 0.4f),
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    IconButton(onClick = { onSeekBy(-settings.doubleTapSeekSec * 1000L) }) {
                        Icon(
                            imageVector = Icons.Rounded.FastRewind,
                            contentDescription = stringResource(R.string.cd_rewind),
                            tint = PureWhite,
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(PureWhite)
                            .clickable(onClick = onTogglePlayPause)
                            .testTag("play_pause_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (uiState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = stringResource(R.string.cd_play_pause),
                            tint = PureBlack,
                            modifier = Modifier.size(34.dp)
                        )
                    }

                    IconButton(onClick = { onSeekBy(settings.doubleTapSeekSec * 1000L) }) {
                        Icon(
                            imageVector = Icons.Rounded.FastForward,
                            contentDescription = stringResource(R.string.cd_forward),
                            tint = PureWhite,
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    IconButton(
                        onClick = onNext,
                        enabled = uiState.hasNext
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = stringResource(R.string.cd_next_video),
                            tint = if (uiState.hasNext) PureWhite else MutedSilver.copy(alpha = 0.4f),
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                IconButton(
                    onClick = onCycleAspectRatio,
                    modifier = Modifier.testTag("aspect_ratio_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AspectRatio,
                        contentDescription = stringResource(R.string.cd_aspect_ratio),
                        tint = PureWhite
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickPlayerPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(if (active) PureWhite else PureBlack.copy(alpha = 0.65f))
            .border(1.dp, if (active) PureWhite else SubtleBorder, RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) PureBlack else PureWhite,
            modifier = Modifier.size(15.dp)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) PureBlack else PureWhite
        )
    }
}

@Composable
private fun PlayerGestureHud(
    hud: GestureHudState,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .background(DeepScrimBlack, RoundedCornerShape(12.dp))
            .border(1.dp, SubtleBorder, RoundedCornerShape(12.dp))
            .padding(horizontal = 20.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        when (hud) {
            is GestureHudState.Volume -> {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.AutoMirrored.Rounded.VolumeUp, null, tint = PureWhite, modifier = Modifier.size(26.dp))
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (hud.percent > 100) "${hud.percent}% BOOST" else "${hud.percent}%",
                        style = MaterialTheme.typography.titleMedium,
                        color = PureWhite
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    MonochromeGaugeBar(fraction = (hud.percent / 200f).coerceIn(0f, 1f))
                }
            }

            is GestureHudState.Brightness -> {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Outlined.WbSunny, null, tint = PureWhite, modifier = Modifier.size(26.dp))
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("${hud.percent}%", style = MaterialTheme.typography.titleMedium, color = PureWhite)
                    Spacer(modifier = Modifier.height(8.dp))
                    MonochromeGaugeBar(fraction = (hud.percent / 100f).coerceIn(0f, 1f))
                }
            }

            is GestureHudState.Seek -> {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = FormatUtils.formatDuration(hud.targetMs),
                        style = MaterialTheme.typography.headlineSmall,
                        color = PureWhite
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "[ ${FormatUtils.formatDelta(hud.deltaMs)} ]",
                        style = MaterialTheme.typography.labelMedium,
                        color = MutedSilver
                    )
                }
            }

            is GestureHudState.DoubleTapSkip -> {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (hud.isForward) Icons.Rounded.FastForward else Icons.Rounded.FastRewind,
                        contentDescription = null,
                        tint = PureWhite,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (hud.isForward) "+${hud.accumulatedSec}s" else "-${hud.accumulatedSec}s",
                        style = MaterialTheme.typography.titleLarge,
                        color = PureWhite
                    )
                }
            }

            is GestureHudState.Zoom -> {
                Text("${hud.percent}%", style = MaterialTheme.typography.headlineSmall, color = PureWhite)
            }

            is GestureHudState.SpeedHold -> {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.FastForward, null, tint = PureWhite, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("${hud.speed}x", style = MaterialTheme.typography.titleMedium, color = PureWhite)
                }
            }

            is GestureHudState.Toast -> {
                Text(hud.message, style = MaterialTheme.typography.labelLarge, color = PureWhite)
            }
        }
    }
}

@Composable
private fun LiveSubtitleSyncFloatingBar(
    syncMs: Long,
    isPlaying: Boolean,
    hasExternalSub: Boolean,
    onAdjust: (deltaOrAbs: Long, isDelta: Boolean) -> Unit,
    onReplay5s: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onDone: () -> Unit
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(PureBlack.copy(alpha = 0.78f))
            .border(1.dp, SubtleBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "SUB SYNC",
                style = MaterialTheme.typography.labelSmall,
                color = MutedSilver
            )
            Text(
                text = FormatUtils.formatSyncMs(syncMs),
                style = MaterialTheme.typography.titleMedium,
                color = PureWhite
            )
            Spacer(modifier = Modifier.width(6.dp))
            // Quick -5s replay button to re-check the exact spoken line
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .border(1.dp, SubtleBorder, CircleShape)
                    .clickable(onClick = onReplay5s),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Replay5,
                    contentDescription = "Replay 5 seconds",
                    tint = PureWhite,
                    modifier = Modifier.size(18.dp)
                )
            }
            // Play / Pause right from the floating sync bar
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .border(1.dp, SubtleBorder, CircleShape)
                    .clickable(onClick = onTogglePlayPause),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = stringResource(R.string.cd_play_pause),
                    tint = PureWhite,
                    modifier = Modifier.size(18.dp)
                )
            }
            // Done button
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(PureWhite)
                    .clickable(onClick = onDone)
                    .testTag("live_sync_done_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Done syncing subtitle",
                    tint = PureBlack,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        if (!hasExternalSub) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Load an external .srt/.vtt/.ass file for live offset preview",
                style = MaterialTheme.typography.labelSmall,
                color = MutedSilver
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SyncOverlayPill("-1.0s") { onAdjust(-1000L, true) }
            SyncOverlayPill("-0.1s") { onAdjust(-100L, true) }
            SyncOverlayPill("0.0s", highlighted = syncMs == 0L) { onAdjust(0L, false) }
            SyncOverlayPill("+0.1s") { onAdjust(100L, true) }
            SyncOverlayPill("+1.0s") { onAdjust(1000L, true) }
        }
    }
}

@Composable
private fun SyncOverlayPill(
    label: String,
    highlighted: Boolean = false,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (highlighted) PureWhite else PureBlack.copy(alpha = 0.85f))
            .border(1.dp, if (highlighted) PureWhite else SubtleBorder, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (highlighted) PureBlack else PureWhite
        )
    }
}

@Composable
private fun MonochromeGaugeBar(fraction: Float) {
    Box(
        modifier = Modifier
            .width(124.dp)
            .height(4.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(SubtleBorder)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(fraction)
                .height(4.dp)
                .background(PureWhite)
        )
    }
}

@OptIn(UnstableApi::class)
private fun captureVideoScreenshot(
    context: android.content.Context,
    playerView: PlayerView?,
    onResult: (String) -> Unit
) {
    val surfaceView = playerView?.videoSurfaceView as? SurfaceView
    if (surfaceView == null || surfaceView.width <= 0 || surfaceView.height <= 0 || Build.VERSION.SDK_INT < Build.VERSION_CODES.N) {
        onResult("Screenshot unavailable for current surface")
        return
    }

    val bitmap = Bitmap.createBitmap(surfaceView.width, surfaceView.height, Bitmap.Config.ARGB_8888)
    try {
        PixelCopy.request(
            surfaceView,
            bitmap,
            { copyResult ->
                if (copyResult == PixelCopy.SUCCESS) {
                    val saved = saveBitmapToPictures(context, bitmap)
                    onResult(if (saved) "Screenshot saved to Pictures/VibePlayer" else "Failed to save screenshot")
                } else {
                    onResult("Could not capture frame")
                }
                bitmap.recycle()
            },
            Handler(Looper.getMainLooper())
        )
    } catch (_: Exception) {
        bitmap.recycle()
        onResult("Could not capture frame")
    }
}

private fun saveBitmapToPictures(context: android.content.Context, bitmap: Bitmap): Boolean {
    val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
    val filename = "Vibe_$timestamp.png"
    return runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, filename)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/VibePlayer")
            }
            val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
            context.contentResolver.openOutputStream(uri)?.use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            true
        } else {
            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "VibePlayer")
            dir.mkdirs()
            FileOutputStream(File(dir, filename)).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            true
        }
    }.getOrDefault(false)
}
