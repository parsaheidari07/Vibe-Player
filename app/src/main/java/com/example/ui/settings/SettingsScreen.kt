package com.example.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.db.HiddenFolderEntity
import com.example.data.prefs.DecoderMode
import com.example.data.prefs.OrientationPreference
import com.example.data.prefs.PlayerSettings
import com.example.data.prefs.ResumeBehavior
import com.example.data.prefs.SubtitleEncoding
import com.example.ui.player.vibeSliderColors
import com.example.ui.player.vibeSwitchColors
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.MutedSilver
import com.example.ui.theme.PureBlack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SheetBlack
import com.example.ui.theme.SubtleBorder
import java.io.File

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: PlayerSettings,
    hiddenFolders: List<HiddenFolderEntity>,
    hasAllFilesAccess: Boolean,
    onUpdateSettings: ((PlayerSettings) -> PlayerSettings) -> Unit,
    onUnhideFolder: (String) -> Unit,
    onClearWatchHistory: () -> Unit,
    onOpenAllFilesSettings: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    var showDecoderDialog by remember { mutableStateOf(false) }
    var showResumeDialog by remember { mutableStateOf(false) }
    var showOrientationDialog by remember { mutableStateOf(false) }
    var showSeekIntervalDialog by remember { mutableStateOf(false) }
    var showEncodingDialog by remember { mutableStateOf(false) }
    var showHiddenFoldersDialog by remember { mutableStateOf(false) }
    var showClearHistoryDialog by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .background(PureBlack),
        containerColor = PureBlack,
        contentColor = PureWhite,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PureBlack)
                    .windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility)
            ) {
                TopAppBar(
                    windowInsets = WindowInsets(0, 0, 0, 0),
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = PureBlack,
                        titleContentColor = PureWhite,
                        navigationIconContentColor = PureWhite
                    ),
                    navigationIcon = {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("settings_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.cd_back)
                            )
                        }
                    },
                    title = {
                        Text(
                            text = stringResource(R.string.settings_title),
                            style = MaterialTheme.typography.titleLarge
                        )
                    }
                )
                HorizontalDivider(color = HairlineBorder, thickness = 0.75.dp)
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(PureBlack),
            contentPadding = PaddingValues(bottom = 48.dp)
        ) {
            // --- LIST ---
            item { SettingsSectionHeader("LIST") }
            item {
                SettingsToggleItem(
                    title = "Show Video Thumbnails",
                    subtitle = "Render frame previews in the video list",
                    checked = settings.showThumbnails,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(showThumbnails = v) } }
                )
            }
            item {
                SettingsToggleItem(
                    title = "Show File Extensions",
                    subtitle = "Display .mp4, .mkv, .webm extensions next to titles",
                    checked = settings.showFileExtension,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(showFileExtension = v) } }
                )
            }
            item {
                SettingsToggleItem(
                    title = "Show NEW Tag",
                    subtitle = "Highlight unwatched videos and folders",
                    checked = settings.showNewBadge,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(showNewBadge = v) } }
                )
            }
            item {
                SettingsActionItem(
                    title = "Hidden Folders",
                    subtitle = if (hiddenFolders.isEmpty()) "No hidden folders" else "${hiddenFolders.size} hidden (tap to restore)",
                    onClick = { showHiddenFoldersDialog = true }
                )
            }

            // --- PLAYER ---
            item { SettingsSectionHeader("PLAYER & CONTROLS") }
            item {
                SettingsActionItem(
                    title = "Screen Orientation",
                    subtitle = settings.orientationPreference.label,
                    onClick = { showOrientationDialog = true }
                )
            }
            item {
                SettingsActionItem(
                    title = "Resume Playback",
                    subtitle = settings.resumeBehavior.label,
                    onClick = { showResumeDialog = true }
                )
            }
            item {
                SettingsActionItem(
                    title = "Double-Tap Seek Interval",
                    subtitle = "${settings.doubleTapSeekSec} seconds",
                    onClick = { showSeekIntervalDialog = true }
                )
            }
            item {
                SettingsToggleItem(
                    title = "Auto-Play Next Video",
                    subtitle = "Continue sequentially through folder queue",
                    checked = settings.autoPlayNext,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(autoPlayNext = v) } }
                )
            }
            item {
                SettingsToggleItem(
                    title = "Keep Screen On",
                    subtitle = "Prevent display sleep during playback",
                    checked = settings.keepScreenOn,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(keepScreenOn = v) } }
                )
            }
            item {
                SettingsToggleItem(
                    title = "Background Play by Default",
                    subtitle = "Continue audio when switching apps",
                    checked = settings.backgroundPlayEnabled,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(backgroundPlayEnabled = v) } }
                )
            }

            // --- GESTURES ---
            item { SettingsSectionHeader("GESTURES") }
            item {
                SettingsToggleItem(
                    title = "Left-Side Brightness Swipe",
                    subtitle = "Swipe vertically on left half to adjust screen brightness",
                    checked = settings.gestureBrightness,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(gestureBrightness = v) } }
                )
            }
            item {
                SettingsToggleItem(
                    title = "Right-Side Volume Swipe",
                    subtitle = "Swipe vertically on right half to adjust volume",
                    checked = settings.gestureVolume,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(gestureVolume = v) } }
                )
            }
            item {
                SettingsToggleItem(
                    title = "Horizontal Seek Scrubbing",
                    subtitle = "Drag left or right anywhere to scrub timeline",
                    checked = settings.gestureHorizontalSeek,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(gestureHorizontalSeek = v) } }
                )
            }
            item {
                SettingsToggleItem(
                    title = "Double-Tap Skip & Play/Pause",
                    subtitle = "Double-tap left/right to seek, center to pause",
                    checked = settings.gestureDoubleTapSeek,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(gestureDoubleTapSeek = v) } }
                )
            }
            item {
                SettingsToggleItem(
                    title = "Pinch-to-Zoom & Pan",
                    subtitle = "Zoom from 25% to 400% with two fingers",
                    checked = settings.gesturePinchZoom,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(gesturePinchZoom = v) } }
                )
            }
            item {
                SettingsToggleItem(
                    title = "Long-Press 2.0x Fast Forward",
                    subtitle = "Hold anywhere on video for temporary 2.0x speed",
                    checked = settings.gestureLongPress2x,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(gestureLongPress2x = v) } }
                )
            }
            item {
                SettingsToggleItem(
                    title = "Subtitle Cue Swipe",
                    subtitle = "Swipe horizontally on bottom subtitle area to jump cues",
                    checked = settings.gestureSubtitleDrag,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(gestureSubtitleDrag = v) } }
                )
            }

            // --- DECODER ---
            item { SettingsSectionHeader("DECODER") }
            item {
                SettingsActionItem(
                    title = "Default Decoder",
                    subtitle = settings.decoderMode.label,
                    onClick = { showDecoderDialog = true }
                )
            }
            item {
                SettingsToggleItem(
                    title = "Automatic SW Fallback",
                    subtitle = "Switch to software decoding if hardware codec fails",
                    checked = settings.swFallbackOnError,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(swFallbackOnError = v) } }
                )
            }

            // --- AUDIO ---
            item { SettingsSectionHeader("AUDIO") }
            item {
                SettingsToggleItem(
                    title = "200% Software Volume Boost",
                    subtitle = "Allow volume gestures above 100% using LoudnessEnhancer",
                    checked = settings.hardwareVolumeBoost200,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(hardwareVolumeBoost200 = v) } }
                )
            }

            // --- SUBTITLE (MONOCHROME) ---
            item { SettingsSectionHeader("SUBTITLE (MONOCHROME)") }
            item {
                SettingsToggleItem(
                    title = "Auto-Load Matching Local Subtitles",
                    subtitle = "Automatically detect .srt, .vtt, and .ass files in video folder",
                    checked = settings.autoLoadExternalSubtitles,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(autoLoadExternalSubtitles = v) } }
                )
            }
            item {
                SettingsActionItem(
                    title = "Default Text Encoding",
                    subtitle = settings.subtitleEncoding.label,
                    onClick = { showEncodingDialog = true }
                )
            }
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Subtitle Font Size", style = MaterialTheme.typography.titleMedium, color = PureWhite)
                        Text("${settings.subtitleFontSizeSp.toInt()}sp", style = MaterialTheme.typography.labelMedium, color = MutedSilver)
                    }
                    Slider(
                        value = settings.subtitleFontSizeSp,
                        onValueChange = { v -> onUpdateSettings { it.copy(subtitleFontSizeSp = v) } },
                        valueRange = 12f..44f,
                        colors = vibeSliderColors()
                    )
                }
                HorizontalDivider(color = HairlineBorder, thickness = 0.5.dp)
            }
            item {
                SettingsToggleItem(
                    title = "Bold Subtitle Font",
                    subtitle = "Pure white semi-bold text for maximum OLED legibility",
                    checked = settings.subtitleBold,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(subtitleBold = v) } }
                )
            }
            item {
                SettingsToggleItem(
                    title = "Pure Black Subtitle Box",
                    subtitle = "Display dark translucent monochrome backdrop behind text",
                    checked = settings.subtitleBackgroundBox,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(subtitleBackgroundBox = v) } }
                )
            }

            // --- GENERAL ---
            item { SettingsSectionHeader("GENERAL & STORAGE") }
            item {
                SettingsActionItem(
                    title = "All Files Access Permission",
                    subtitle = if (hasAllFilesAccess) "Granted — full root folder browsing & delete enabled" else "Not granted — tap to enable",
                    onClick = onOpenAllFilesSettings
                )
            }
            item {
                SettingsActionItem(
                    title = "Clear Playback History",
                    subtitle = "Reset all saved resume positions and watched indicators",
                    onClick = { showClearHistoryDialog = true }
                )
            }
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 18.dp)
                ) {
                    Text("Vibe Player", style = MaterialTheme.typography.titleMedium, color = PureWhite)
                    Spacer(modifier = Modifier.height(2.dp))
                    Text("Version 1.0 · Pure AMOLED Minimal Edition", style = MaterialTheme.typography.bodySmall, color = MutedSilver)
                }
            }
        }
    }

    // Picker Dialogs
    if (showDecoderDialog) {
        OptionPickerDialog(
            title = "Default Decoder",
            options = DecoderMode.entries.map { it to it.label },
            selected = settings.decoderMode,
            onSelect = { mode ->
                onUpdateSettings { it.copy(decoderMode = mode) }
                showDecoderDialog = false
            },
            onDismiss = { showDecoderDialog = false }
        )
    }

    if (showResumeDialog) {
        OptionPickerDialog(
            title = "Resume Playback",
            options = ResumeBehavior.entries.map { it to it.label },
            selected = settings.resumeBehavior,
            onSelect = { behavior ->
                onUpdateSettings { it.copy(resumeBehavior = behavior) }
                showResumeDialog = false
            },
            onDismiss = { showResumeDialog = false }
        )
    }

    if (showOrientationDialog) {
        OptionPickerDialog(
            title = "Screen Orientation",
            options = OrientationPreference.entries.map { it to it.label },
            selected = settings.orientationPreference,
            onSelect = { pref ->
                onUpdateSettings { it.copy(orientationPreference = pref) }
                showOrientationDialog = false
            },
            onDismiss = { showOrientationDialog = false }
        )
    }

    if (showSeekIntervalDialog) {
        OptionPickerDialog(
            title = "Double-Tap Seek Interval",
            options = listOf(5 to "5 seconds", 10 to "10 seconds", 15 to "15 seconds", 30 to "30 seconds"),
            selected = settings.doubleTapSeekSec,
            onSelect = { sec ->
                onUpdateSettings { it.copy(doubleTapSeekSec = sec) }
                showSeekIntervalDialog = false
            },
            onDismiss = { showSeekIntervalDialog = false }
        )
    }

    if (showEncodingDialog) {
        OptionPickerDialog(
            title = "Default Subtitle Encoding",
            options = SubtitleEncoding.entries.map { it to it.label },
            selected = settings.subtitleEncoding,
            onSelect = { enc ->
                onUpdateSettings { it.copy(subtitleEncoding = enc) }
                showEncodingDialog = false
            },
            onDismiss = { showEncodingDialog = false }
        )
    }

    if (showHiddenFoldersDialog) {
        AlertDialog(
            onDismissRequest = { showHiddenFoldersDialog = false },
            containerColor = SheetBlack,
            titleContentColor = PureWhite,
            title = { Text("Hidden Folders") },
            text = {
                if (hiddenFolders.isEmpty()) {
                    Text("No hidden folders.", color = MutedSilver)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        hiddenFolders.forEach { folder ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, SubtleBorder, RoundedCornerShape(8.dp))
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Outlined.FolderOpen, null, tint = PureWhite, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(File(folder.folderPath).name, style = MaterialTheme.typography.titleSmall, color = PureWhite)
                                    Text(
                                        folder.folderPath,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MutedSilver,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(onClick = { onUnhideFolder(folder.folderPath) }) {
                                    Icon(Icons.Outlined.Restore, contentDescription = "Restore folder", tint = PureWhite)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { showHiddenFoldersDialog = false },
                    colors = ButtonDefaults.buttonColors(containerColor = PureWhite, contentColor = PureBlack)
                ) {
                    Text("Done")
                }
            }
        )
    }

    if (showClearHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showClearHistoryDialog = false },
            containerColor = SheetBlack,
            titleContentColor = PureWhite,
            textContentColor = MutedSilver,
            title = { Text("Clear Playback History?") },
            text = { Text("All saved resume timestamps and watched badges will be reset. Video files on storage will not be affected.") },
            confirmButton = {
                Button(
                    onClick = {
                        onClearWatchHistory()
                        showClearHistoryDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PureWhite, contentColor = PureBlack)
                ) {
                    Icon(Icons.Outlined.DeleteOutline, null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Clear")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearHistoryDialog = false }) {
                    Text("Cancel", color = MutedSilver)
                }
            }
        )
    }
}

@Composable
private fun SettingsSectionHeader(title: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 22.dp, bottom = 8.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            color = MutedSilver
        )
    }
}

@Composable
private fun SettingsToggleItem(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = PureWhite)
            Spacer(modifier = Modifier.height(2.dp))
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MutedSilver)
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = vibeSwitchColors()
        )
    }
    HorizontalDivider(color = HairlineBorder, thickness = 0.5.dp, modifier = Modifier.padding(start = 16.dp))
}

@Composable
private fun SettingsActionItem(
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = PureWhite)
        Spacer(modifier = Modifier.height(2.dp))
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MutedSilver)
    }
    HorizontalDivider(color = HairlineBorder, thickness = 0.5.dp, modifier = Modifier.padding(start = 16.dp))
}

@Composable
private fun <T> OptionPickerDialog(
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SheetBlack,
        titleContentColor = PureWhite,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column {
                options.forEach { (value, label) ->
                    val isSelected = value == selected
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(value) }
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (isSelected) PureWhite else MutedSilver
                        )
                        if (isSelected) {
                            Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = PureWhite, modifier = Modifier.size(18.dp))
                        }
                    }
                    HorizontalDivider(color = HairlineBorder, thickness = 0.5.dp)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = PureWhite)
            }
        }
    )
}
