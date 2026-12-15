package com.example

import android.Manifest
import android.app.PictureInPictureParams
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.OpenableColumns
import android.provider.Settings
import android.util.Rational
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.player.PlaybackSource
import com.example.player.PlayerViewModel
import com.example.ui.browser.BrowserScreen
import com.example.ui.browser.BrowserViewModel
import com.example.ui.permission.StoragePermissionScreen
import com.example.ui.player.PlayerScreen
import com.example.ui.settings.SettingsScreen
import com.example.ui.theme.PureBlack
import com.example.ui.theme.VibePlayerTheme

private enum class AppScreen {
    BROWSER,
    PLAYER,
    SETTINGS
}

class MainActivity : ComponentActivity() {

    private val browserViewModel: BrowserViewModel by viewModels()
    private val playerViewModel: PlayerViewModel by viewModels()

    private var activeScreenState = mutableStateOf(AppScreen.BROWSER)
    private var hasStoragePermissionState = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.BLACK),
            navigationBarStyle = SystemBarStyle.dark(Color.BLACK)
        )

        hasStoragePermissionState.value = hasAllFilesAccess()
        handleIncomingIntent(intent)

        setContent {
            VibePlayerTheme {
                val lifecycleOwner = LocalLifecycleOwner.current
                val browserUiState by browserViewModel.uiState.collectAsStateWithLifecycle()
                val settings by browserViewModel.settingsFlow.collectAsStateWithLifecycle()
                var hasAutoPromptedManageFiles by rememberSaveable { mutableStateOf(false) }

                val legacyPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestMultiplePermissions()
                ) {
                    val granted = hasAllFilesAccess()
                    hasStoragePermissionState.value = granted
                    if (granted) browserViewModel.refreshStorage()
                }

                fun launchManageAllFilesRequest() {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        val pkgIntent = Intent(
                            Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                            Uri.parse("package:$packageName")
                        )
                        runCatching {
                            startActivity(pkgIntent)
                        }.onFailure {
                            runCatching {
                                startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
                            }
                        }
                    } else {
                        legacyPermissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.READ_EXTERNAL_STORAGE,
                                Manifest.permission.WRITE_EXTERNAL_STORAGE
                            )
                        )
                    }
                }

                // Immediately request "Allow access to manage all files" on very first launch if not granted
                LaunchedEffect(Unit) {
                    val granted = hasAllFilesAccess()
                    hasStoragePermissionState.value = granted
                    if (granted) {
                        browserViewModel.refreshStorage()
                    } else if (!hasAutoPromptedManageFiles && activeScreenState.value != AppScreen.PLAYER) {
                        hasAutoPromptedManageFiles = true
                        launchManageAllFilesRequest()
                    }
                }

                // Automatically detect permission grant upon returning from Android settings
                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) {
                            val granted = hasAllFilesAccess()
                            val wasGranted = hasStoragePermissionState.value
                            hasStoragePermissionState.value = granted
                            if (granted && (!wasGranted || browserUiState.totalStorageVideos == 0)) {
                                browserViewModel.refreshStorage()
                            }
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                }

                // Ensure system bars are always cleanly restored when outside the fullscreen player
                LaunchedEffect(activeScreenState.value) {
                    if (activeScreenState.value != AppScreen.PLAYER) {
                        val controller = WindowCompat.getInsetsController(window, window.decorView)
                        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
                        controller.show(WindowInsetsCompat.Type.systemBars())
                        ViewCompat.requestApplyInsets(window.decorView)
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(PureBlack)
                ) {
                    when {
                        activeScreenState.value == AppScreen.PLAYER -> {
                            PlayerScreen(
                                playerViewModel = playerViewModel,
                                fileOps = browserViewModel.fileOps,
                                onExitPlayer = {
                                    activeScreenState.value = AppScreen.BROWSER
                                    if (hasStoragePermissionState.value) {
                                        browserViewModel.refreshStorage()
                                    }
                                },
                                onRequestPip = { width, height ->
                                    enterVibePipMode(width, height)
                                }
                            )
                        }

                        !hasStoragePermissionState.value -> {
                            StoragePermissionScreen(
                                onRequestManageAllFiles = { launchManageAllFilesRequest() },
                                onRecheckPermission = {
                                    val granted = hasAllFilesAccess()
                                    hasStoragePermissionState.value = granted
                                    if (granted) browserViewModel.refreshStorage()
                                }
                            )
                        }

                        activeScreenState.value == AppScreen.SETTINGS -> {
                            SettingsScreen(
                                settings = settings,
                                hiddenFolders = browserUiState.hiddenFolders,
                                hasAllFilesAccess = hasStoragePermissionState.value,
                                onUpdateSettings = browserViewModel::updateSettings,
                                onUnhideFolder = browserViewModel::unhideFolder,
                                onClearWatchHistory = browserViewModel::clearWatchHistory,
                                onOpenAllFilesSettings = { launchManageAllFilesRequest() },
                                onBack = { activeScreenState.value = AppScreen.BROWSER }
                            )
                        }

                        else -> {
                            BrowserScreen(
                                uiState = browserUiState,
                                viewModel = browserViewModel,
                                onPlayVideo = { path, startFromBeginning ->
                                    val (queue, index) = browserViewModel.getVideoQueueFor(path)
                                    playerViewModel.startPlayback(
                                        PlaybackSource.LocalQueue(
                                            videos = queue,
                                            startIndex = index,
                                            startFromBeginning = startFromBeginning
                                        )
                                    )
                                    activeScreenState.value = AppScreen.PLAYER
                                },
                                onPlayNetworkStream = { url, title, userAgent, referer ->
                                    playerViewModel.startPlayback(
                                        PlaybackSource.NetworkStream(
                                            url = url,
                                            title = title,
                                            userAgent = userAgent,
                                            referer = referer
                                        )
                                    )
                                    activeScreenState.value = AppScreen.PLAYER
                                },
                                onOpenSettings = {
                                    activeScreenState.value = AppScreen.SETTINGS
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.action != Intent.ACTION_VIEW) return
        val dataUri = intent.data ?: return
        val title = resolveDisplayName(dataUri) ?: dataUri.lastPathSegment ?: "Video"
        playerViewModel.startPlayback(
            PlaybackSource.ExternalUri(
                uriString = dataUri.toString(),
                title = title
            )
        )
        activeScreenState.value = AppScreen.PLAYER
    }

    private fun resolveDisplayName(uri: Uri): String? {
        if (uri.scheme == "content") {
            runCatching {
                contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) return c.getString(0)
                }
            }
        }
        return uri.lastPathSegment
    }

    private fun hasAllFilesAccess(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            val read = ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE) ==
                PackageManager.PERMISSION_GRANTED
            val write = ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) ==
                PackageManager.PERMISSION_GRANTED
            read && write
        }
    }

    private fun enterVibePipMode(videoWidth: Int, videoHeight: Int) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val safeW = videoWidth.takeIf { it > 0 } ?: 16
        val safeH = videoHeight.takeIf { it > 0 } ?: 9
        val ratioValue = (safeW.toFloat() / safeH.toFloat()).coerceIn(0.42f, 2.38f)
        val rational = Rational((ratioValue * 100).toInt(), 100)
        val params = PictureInPictureParams.Builder()
            .setAspectRatio(rational)
            .build()
        runCatching {
            enterPictureInPictureMode(params)
        }
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        playerViewModel.setInPipMode(isInPictureInPictureMode)
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        val state = playerViewModel.uiState.value
        if (activeScreenState.value == AppScreen.PLAYER && state.isPlaying && !state.backgroundPlayActive) {
            enterVibePipMode(state.videoWidth, state.videoHeight)
        }
    }

    override fun onStop() {
        super.onStop()
        if (activeScreenState.value == AppScreen.PLAYER) {
            playerViewModel.onActivityBackgrounded()
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (activeScreenState.value == AppScreen.PLAYER && event.action == KeyEvent.ACTION_DOWN) {
            when (event.keyCode) {
                KeyEvent.KEYCODE_VOLUME_UP -> {
                    val cur = playerViewModel.uiState.value.volumePercent
                    playerViewModel.adjustVolumeToPercent(cur + 10)
                    return true
                }

                KeyEvent.KEYCODE_VOLUME_DOWN -> {
                    val cur = playerViewModel.uiState.value.volumePercent
                    playerViewModel.adjustVolumeToPercent(cur - 10)
                    return true
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }
}
