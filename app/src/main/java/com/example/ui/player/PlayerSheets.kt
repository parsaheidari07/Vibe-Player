package com.example.ui.player

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Audiotrack
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.PictureInPictureAlt
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.RepeatOne
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.outlined.VolumeOff
import androidx.compose.material.icons.outlined.ZoomOutMap
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.prefs.DecoderMode
import com.example.data.prefs.PlayerSettings
import com.example.data.prefs.SubtitleEncoding
import com.example.data.storage.FileOperationsManager
import com.example.data.storage.FormatUtils
import com.example.player.EqPreset
import com.example.player.MediaTrackOption
import com.example.player.PlayerUiState
import com.example.player.RepeatModeOption
import com.example.ui.theme.DimGray
import com.example.ui.theme.ElevatedBlack
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.MutedSilver
import com.example.ui.theme.PureBlack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SheetBlack
import com.example.ui.theme.SubtleBorder
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DecoderSheet(
    currentMode: DecoderMode,
    onSelect: (DecoderMode) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = SheetBlack,
        contentColor = PureWhite
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Text("Decoder", style = MaterialTheme.typography.titleLarge, color = PureWhite)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                "Choose hardware acceleration or software decoding fallback.",
                style = MaterialTheme.typography.bodySmall,
                color = MutedSilver
            )
            Spacer(modifier = Modifier.height(14.dp))

            val descriptions = mapOf(
                DecoderMode.HW to "Best battery efficiency using device hardware MediaCodec.",
                DecoderMode.HW_PLUS to "Hardware decoding with extended codec fallback support.",
                DecoderMode.SW to "Pure software decoding for high compatibility with uncommon streams."
            )

            DecoderMode.entries.forEach { mode ->
                val selected = mode == currentMode
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelect(mode) }
                        .padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .width(48.dp)
                            .background(if (selected) PureWhite else PureBlack, RoundedCornerShape(6.dp))
                            .border(1.dp, if (selected) PureWhite else SubtleBorder, RoundedCornerShape(6.dp))
                            .padding(vertical = 5.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = mode.shortLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) PureBlack else PureWhite
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(mode.label, style = MaterialTheme.typography.titleSmall, color = PureWhite)
                        Text(descriptions[mode].orEmpty(), style = MaterialTheme.typography.bodySmall, color = MutedSilver)
                    }
                    if (selected) {
                        Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = PureWhite)
                    }
                }
                HorizontalDivider(color = HairlineBorder, thickness = 0.5.dp)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioAndEqualizerSheet(
    uiState: PlayerUiState,
    onSelectAudioTrack: (MediaTrackOption?) -> Unit,
    onAdjustAudioDelay: (Long) -> Unit,
    onAdjustVolumePercent: (Int) -> Unit,
    onToggleEq: (Boolean) -> Unit,
    onSelectEqPreset: (EqPreset) -> Unit,
    onBandLevelChange: (Short, Short) -> Unit,
    onBassBoostChange: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by remember { mutableStateOf(0) } // 0 = Tracks & Sync, 1 = Equalizer

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SheetBlack,
        contentColor = PureWhite
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MonochromeTabChip(
                    label = "Audio Tracks",
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    modifier = Modifier.weight(1f)
                )
                MonochromeTabChip(
                    label = "Equalizer & Boost",
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            if (selectedTab == 0) {
                Text("AUDIO TRACKS", style = MaterialTheme.typography.labelSmall, color = MutedSilver)
                Spacer(modifier = Modifier.height(8.dp))

                if (uiState.audioTracks.isEmpty()) {
                    Text(
                        "Default audio stream active",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedSilver,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                } else {
                    uiState.audioTracks.forEach { track ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectAudioTrack(track) }
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Audiotrack,
                                contentDescription = null,
                                tint = if (track.isSelected) PureWhite else MutedSilver,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = track.label,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (track.isSelected) PureWhite else MutedSilver,
                                modifier = Modifier.weight(1f)
                            )
                            if (track.isSelected) {
                                Icon(Icons.Rounded.Check, null, tint = PureWhite, modifier = Modifier.size(18.dp))
                            }
                        }
                        HorizontalDivider(color = HairlineBorder, thickness = 0.5.dp)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectAudioTrack(null) }
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Outlined.VolumeOff, null, tint = MutedSilver, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(12.dp))
                        Text("Disable Audio Track", style = MaterialTheme.typography.bodyMedium, color = MutedSilver)
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))
                Text("AUDIO SYNCHRONIZATION", style = MaterialTheme.typography.labelSmall, color = MutedSilver)
                Spacer(modifier = Modifier.height(10.dp))

                SyncStepperRow(
                    valueLabel = FormatUtils.formatSyncMs(uiState.audioDelayMs),
                    onMinusLarge = { onAdjustAudioDelay(uiState.audioDelayMs - 250L) },
                    onMinusSmall = { onAdjustAudioDelay(uiState.audioDelayMs - 50L) },
                    onReset = { onAdjustAudioDelay(0L) },
                    onPlusSmall = { onAdjustAudioDelay(uiState.audioDelayMs + 50L) },
                    onPlusLarge = { onAdjustAudioDelay(uiState.audioDelayMs + 250L) }
                )

                Spacer(modifier = Modifier.height(18.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("SW VOLUME (UP TO 200%)", style = MaterialTheme.typography.labelSmall, color = MutedSilver)
                    Text("${uiState.volumePercent}%", style = MaterialTheme.typography.labelMedium, color = PureWhite)
                }
                Slider(
                    value = uiState.volumePercent.toFloat(),
                    onValueChange = { onAdjustVolumePercent(it.toInt()) },
                    valueRange = 0f..200f,
                    colors = vibeSliderColors()
                )
            } else {
                // Equalizer & Bass Boost tab
                val fx = uiState.effectsState
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Audio Equalizer", style = MaterialTheme.typography.titleMedium, color = PureWhite)
                    Switch(
                        checked = fx.eqEnabled,
                        onCheckedChange = onToggleEq,
                        colors = vibeSwitchColors()
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    EqPreset.entries.filter { it != EqPreset.CUSTOM }.forEach { preset ->
                        val active = fx.preset == preset && fx.eqEnabled
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) PureWhite else PureBlack)
                                .border(1.dp, if (active) PureWhite else SubtleBorder, RoundedCornerShape(8.dp))
                                .clickable { onSelectEqPreset(preset) }
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = preset.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) PureBlack else PureWhite
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                fx.bands.forEach { band ->
                    val db = band.levelMb / 100f
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${band.freqLabel}Hz",
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedSilver,
                            modifier = Modifier.width(52.dp)
                        )
                        Slider(
                            value = band.levelMb.toFloat(),
                            onValueChange = { onBandLevelChange(band.index, it.toInt().toShort()) },
                            valueRange = band.minMb.toFloat()..band.maxMb.toFloat(),
                            modifier = Modifier.weight(1f),
                            colors = vibeSliderColors()
                        )
                        Text(
                            text = String.format("%+.0fdB", db),
                            style = MaterialTheme.typography.labelSmall,
                            color = PureWhite,
                            modifier = Modifier.width(42.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("BASS BOOST", style = MaterialTheme.typography.labelSmall, color = MutedSilver)
                    Text("${fx.bassBoostStrength / 10}%", style = MaterialTheme.typography.labelMedium, color = PureWhite)
                }
                Slider(
                    value = fx.bassBoostStrength.toFloat(),
                    onValueChange = { onBassBoostChange(it.toInt()) },
                    valueRange = 0f..1000f,
                    colors = vibeSliderColors()
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubtitleSheet(
    uiState: PlayerUiState,
    settings: PlayerSettings,
    fileOps: FileOperationsManager,
    onToggleEnabled: (Boolean) -> Unit,
    onSelectEmbedded: (MediaTrackOption) -> Unit,
    onLoadExternalFile: (String) -> Unit,
    onAdjustSync: (deltaOrAbs: Long, isDelta: Boolean) -> Unit,
    onOpenLiveSync: () -> Unit,
    onSelectEncoding: (SubtitleEncoding) -> Unit,
    onUpdateSettings: ((PlayerSettings) -> PlayerSettings) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var tab by remember { mutableStateOf(0) } // 0 = Tracks & Sync, 1 = Open File, 2 = Minimal Style
    var browseDir by remember(uiState.currentFolderPath) { mutableStateOf(uiState.currentFolderPath) }
    var browseEntries by remember { mutableStateOf<List<File>>(emptyList()) }

    LaunchedEffect(browseDir, tab) {
        if (tab == 1) {
            browseEntries = fileOps.listSubtitleFiles(browseDir)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SheetBlack,
        contentColor = PureWhite
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Subtitles", style = MaterialTheme.typography.titleLarge, color = PureWhite)
                Switch(
                    checked = uiState.subtitleEnabled,
                    onCheckedChange = onToggleEnabled,
                    colors = vibeSwitchColors()
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MonochromeTabChip("Tracks & Sync", tab == 0, { tab = 0 }, Modifier.weight(1f))
                MonochromeTabChip("Open File", tab == 1, { tab = 1 }, Modifier.weight(1f))
                MonochromeTabChip("Style", tab == 2, { tab = 2 }, Modifier.weight(1f))
            }

            Spacer(modifier = Modifier.height(16.dp))

            when (tab) {
                0 -> {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                        if (uiState.externalSubtitlePath != null) {
                            Text("EXTERNAL SUBTITLE", style = MaterialTheme.typography.labelSmall, color = MutedSilver)
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(ElevatedBlack, RoundedCornerShape(8.dp))
                                    .border(1.dp, SubtleBorder, RoundedCornerShape(8.dp))
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Outlined.Subtitles, null, tint = PureWhite, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = File(uiState.externalSubtitlePath).name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = PureWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(Icons.Rounded.Check, null, tint = PureWhite, modifier = Modifier.size(18.dp))
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                        }

                        Text("EMBEDDED TRACKS", style = MaterialTheme.typography.labelSmall, color = MutedSilver)
                        Spacer(modifier = Modifier.height(6.dp))

                        if (uiState.embeddedSubtitles.isEmpty()) {
                            Text(
                                "No embedded subtitle tracks in this video.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedSilver,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        } else {
                            uiState.embeddedSubtitles.forEach { track ->
                                val active = track.isSelected && uiState.externalSubtitlePath == null && uiState.subtitleEnabled
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onSelectEmbedded(track) }
                                        .padding(vertical = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = track.label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (active) PureWhite else MutedSilver,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (active) {
                                        Icon(Icons.Rounded.Check, null, tint = PureWhite, modifier = Modifier.size(18.dp))
                                    }
                                }
                                HorizontalDivider(color = HairlineBorder, thickness = 0.5.dp)
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("SUBTITLE SYNCHRONIZATION", style = MaterialTheme.typography.labelSmall, color = MutedSilver)
                            Text(
                                text = FormatUtils.formatSyncMs(uiState.subtitleSyncMs),
                                style = MaterialTheme.typography.labelMedium,
                                color = PureWhite
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = {
                                onDismiss()
                                onOpenLiveSync()
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PureWhite, contentColor = PureBlack)
                        ) {
                            Text("Adjust Sync Live on Video", style = MaterialTheme.typography.labelLarge)
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        SyncStepperRow(
                            valueLabel = FormatUtils.formatSyncMs(uiState.subtitleSyncMs),
                            onMinusLarge = { onAdjustSync(-500L, true) },
                            onMinusSmall = { onAdjustSync(-100L, true) },
                            onReset = { onAdjustSync(0L, false) },
                            onPlusSmall = { onAdjustSync(100L, true) },
                            onPlusLarge = { onAdjustSync(500L, true) }
                        )

                        Spacer(modifier = Modifier.height(18.dp))
                        Text("TEXT ENCODING (PERSIAN / UNICODE)", style = MaterialTheme.typography.labelSmall, color = MutedSilver)
                        Spacer(modifier = Modifier.height(8.dp))
                        SubtitleEncoding.entries.forEach { enc ->
                            val selected = enc == settings.subtitleEncoding
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectEncoding(enc) }
                                    .padding(vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = enc.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (selected) PureWhite else MutedSilver
                                )
                                if (selected) {
                                    Icon(Icons.Rounded.Check, null, tint = PureWhite, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }

                1 -> {
                    // External Subtitle File Picker from storage
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = {
                            val parent = File(browseDir).parentFile?.absolutePath
                            if (parent != null) browseDir = parent
                        }) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Up", tint = PureWhite)
                        }
                        Text(
                            text = browseDir,
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedSilver,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    HorizontalDivider(color = HairlineBorder, thickness = 0.5.dp)

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 160.dp, max = 300.dp)
                    ) {
                        if (browseEntries.isEmpty()) {
                            item {
                                Text(
                                    "No .srt, .vtt, or .ass files in this folder.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MutedSilver,
                                    modifier = Modifier.padding(vertical = 24.dp)
                                )
                            }
                        }
                        items(browseEntries, key = { it.absolutePath }) { entry ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (entry.isDirectory) {
                                            browseDir = entry.absolutePath
                                        } else {
                                            onLoadExternalFile(entry.absolutePath)
                                            onDismiss()
                                        }
                                    }
                                    .padding(vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (entry.isDirectory) Icons.Outlined.Folder else Icons.Outlined.Subtitles,
                                    contentDescription = null,
                                    tint = PureWhite,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = entry.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = PureWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            HorizontalDivider(color = HairlineBorder, thickness = 0.5.dp)
                        }
                    }
                }

                2 -> {
                    // Ultra-minimal strictly black & white subtitle appearance controls (NO color options)
                    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("FONT SIZE", style = MaterialTheme.typography.labelSmall, color = MutedSilver)
                            Text("${settings.subtitleFontSizeSp.toInt()}sp", style = MaterialTheme.typography.labelMedium, color = PureWhite)
                        }
                        Slider(
                            value = settings.subtitleFontSizeSp,
                            onValueChange = { v -> onUpdateSettings { it.copy(subtitleFontSizeSp = v) } },
                            valueRange = 12f..44f,
                            colors = vibeSliderColors()
                        )

                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("BOTTOM POSITION", style = MaterialTheme.typography.labelSmall, color = MutedSilver)
                            Text("${settings.subtitleBottomMarginDp.toInt()}dp", style = MaterialTheme.typography.labelMedium, color = PureWhite)
                        }
                        Slider(
                            value = settings.subtitleBottomMarginDp,
                            onValueChange = { v -> onUpdateSettings { it.copy(subtitleBottomMarginDp = v) } },
                            valueRange = 8f..140f,
                            colors = vibeSliderColors()
                        )

                        Spacer(modifier = Modifier.height(8.dp))
                        MonochromeToggleRow(
                            title = "Bold Text",
                            checked = settings.subtitleBold,
                            onCheckedChange = { b -> onUpdateSettings { it.copy(subtitleBold = b) } }
                        )
                        MonochromeToggleRow(
                            title = "Drop Shadow Outline",
                            checked = settings.subtitleOutlineShadow,
                            onCheckedChange = { b -> onUpdateSettings { it.copy(subtitleOutlineShadow = b) } }
                        )
                        MonochromeToggleRow(
                            title = "Pure Black Background Box",
                            checked = settings.subtitleBackgroundBox,
                            onCheckedChange = { b -> onUpdateSettings { it.copy(subtitleBackgroundBox = b) } }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpeedControlSheet(
    currentSpeed: Float,
    onSpeedChange: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    val presets = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f, 3.0f)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = SheetBlack,
        contentColor = PureWhite
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Playback Speed", style = MaterialTheme.typography.titleLarge, color = PureWhite)
                Text(
                    text = String.format("%.2fx", currentSpeed),
                    style = MaterialTheme.typography.titleLarge,
                    color = PureWhite
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { onSpeedChange(currentSpeed - 0.05f) }) {
                    Icon(Icons.Rounded.Remove, contentDescription = "Decrease speed", tint = PureWhite)
                }
                Slider(
                    value = currentSpeed,
                    onValueChange = onSpeedChange,
                    valueRange = 0.25f..4.0f,
                    modifier = Modifier.weight(1f),
                    colors = vibeSliderColors()
                )
                IconButton(onClick = { onSpeedChange(currentSpeed + 0.05f) }) {
                    Icon(Icons.Rounded.Add, contentDescription = "Increase speed", tint = PureWhite)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                presets.forEach { preset ->
                    val active = kotlin.math.abs(currentSpeed - preset) < 0.03f
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (active) PureWhite else PureBlack)
                            .border(1.dp, if (active) PureWhite else SubtleBorder, RoundedCornerShape(8.dp))
                            .clickable { onSpeedChange(preset) }
                            .padding(horizontal = 14.dp, vertical = 9.dp)
                    ) {
                        Text(
                            text = "${preset}x",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (active) PureBlack else PureWhite
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SleepTimerSheet(
    remainingMs: Long?,
    sleepAfterVideo: Boolean,
    onSelectMinutes: (Int?) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = SheetBlack,
        contentColor = PureWhite
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Sleep Timer", style = MaterialTheme.typography.titleLarge, color = PureWhite)
                if (remainingMs != null) {
                    Text(
                        text = FormatUtils.formatDuration(remainingMs),
                        style = MaterialTheme.typography.labelLarge,
                        color = PureWhite
                    )
                } else if (sleepAfterVideo) {
                    Text("End of video", style = MaterialTheme.typography.labelMedium, color = PureWhite)
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            val options = listOf(
                null to "Off",
                15 to "15 minutes",
                30 to "30 minutes",
                45 to "45 minutes",
                60 to "60 minutes",
                90 to "90 minutes",
                -1 to "End of current video"
            )

            options.forEach { (mins, label) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onSelectMinutes(mins)
                            onDismiss()
                        }
                        .padding(vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(label, style = MaterialTheme.typography.bodyLarge, color = PureWhite)
                    if ((mins == null && remainingMs == null && !sleepAfterVideo) || (mins == -1 && sleepAfterVideo)) {
                        Icon(Icons.Rounded.Check, null, tint = PureWhite, modifier = Modifier.size(18.dp))
                    }
                }
                HorizontalDivider(color = HairlineBorder, thickness = 0.5.dp)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PlayerToolsSheet(
    uiState: PlayerUiState,
    onToggleABRepeat: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onToggleBackgroundPlay: () -> Unit,
    onEnterPip: () -> Unit,
    onCaptureScreenshot: () -> Unit,
    onStepPrevFrame: () -> Unit,
    onStepNextFrame: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleMute: () -> Unit,
    onResetZoom: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = SheetBlack,
        contentColor = PureWhite
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Text("Player Tools", style = MaterialTheme.typography.titleLarge, color = PureWhite)
            Spacer(modifier = Modifier.height(16.dp))

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                maxItemsInEachRow = 3
            ) {
                ToolTile(
                    icon = Icons.Outlined.Repeat,
                    label = when {
                        uiState.abPointA != null && uiState.abPointB != null -> "A-B Active"
                        uiState.abPointA != null -> "Set Point B"
                        else -> "A-B Repeat"
                    },
                    active = uiState.abPointA != null,
                    onClick = { onToggleABRepeat(); onDismiss() },
                    modifier = Modifier.weight(1f)
                )
                ToolTile(
                    icon = Icons.Outlined.Headphones,
                    label = "BG Play",
                    active = uiState.backgroundPlayActive,
                    onClick = { onToggleBackgroundPlay(); onDismiss() },
                    modifier = Modifier.weight(1f)
                )
                ToolTile(
                    icon = Icons.Outlined.PictureInPictureAlt,
                    label = "PiP",
                    active = false,
                    onClick = { onDismiss(); onEnterPip() },
                    modifier = Modifier.weight(1f)
                )
                ToolTile(
                    icon = Icons.Outlined.Bedtime,
                    label = "Sleep Timer",
                    active = uiState.sleepTimerRemainingMs != null || uiState.sleepAfterCurrentVideo,
                    onClick = { onDismiss(); onOpenSleepTimer() },
                    modifier = Modifier.weight(1f)
                )
                ToolTile(
                    icon = Icons.Outlined.CameraAlt,
                    label = "Screenshot",
                    active = false,
                    onClick = { onDismiss(); onCaptureScreenshot() },
                    modifier = Modifier.weight(1f)
                )
                ToolTile(
                    icon = if (uiState.repeatMode == RepeatModeOption.REPEAT_ONE) Icons.Outlined.RepeatOne else Icons.Outlined.Repeat,
                    label = uiState.repeatMode.label,
                    active = uiState.repeatMode != RepeatModeOption.OFF,
                    onClick = { onCycleRepeat() },
                    modifier = Modifier.weight(1f)
                )
                ToolTile(
                    icon = Icons.Outlined.Shuffle,
                    label = "Shuffle",
                    active = uiState.shuffleEnabled,
                    onClick = { onToggleShuffle() },
                    modifier = Modifier.weight(1f)
                )
                ToolTile(
                    icon = Icons.Outlined.VolumeOff,
                    label = if (uiState.isMuted) "Unmute" else "Mute",
                    active = uiState.isMuted,
                    onClick = { onToggleMute() },
                    modifier = Modifier.weight(1f)
                )
                ToolTile(
                    icon = Icons.Outlined.ZoomOutMap,
                    label = "Reset Zoom",
                    active = kotlin.math.abs(uiState.zoomScale - 1f) > 0.05f,
                    onClick = { onResetZoom(); onDismiss() },
                    modifier = Modifier.weight(1f)
                )
                ToolTile(
                    icon = Icons.Outlined.SkipPrevious,
                    label = "Frame -1",
                    active = false,
                    onClick = onStepPrevFrame,
                    modifier = Modifier.weight(1f)
                )
                ToolTile(
                    icon = Icons.Outlined.SkipNext,
                    label = "Frame +1",
                    active = false,
                    onClick = onStepNextFrame,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun ToolTile(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (active) PureWhite else PureBlack)
            .border(1.dp, if (active) PureWhite else SubtleBorder, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) PureBlack else PureWhite,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) PureBlack else PureWhite,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun MonochromeTabChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) PureWhite else PureBlack)
            .border(1.dp, if (selected) PureWhite else SubtleBorder, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) PureBlack else MutedSilver,
            maxLines = 1
        )
    }
}

@Composable
private fun SyncStepperRow(
    valueLabel: String,
    onMinusLarge: () -> Unit,
    onMinusSmall: () -> Unit,
    onReset: () -> Unit,
    onPlusSmall: () -> Unit,
    onPlusLarge: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        StepChip("−−", onMinusLarge)
        StepChip("−", onMinusSmall)
        Box(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(8.dp))
                .background(PureBlack)
                .border(1.dp, SubtleBorder, RoundedCornerShape(8.dp))
                .clickable(onClick = onReset)
                .padding(vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(valueLabel, style = MaterialTheme.typography.labelLarge, color = PureWhite)
        }
        StepChip("+", onPlusSmall)
        StepChip("++", onPlusLarge)
    }
}

@Composable
private fun StepChip(text: String, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, SubtleBorder),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = PureWhite)
    ) {
        Text(text, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun MonochromeToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.bodyMedium, color = PureWhite)
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = vibeSwitchColors()
        )
    }
}

@Composable
fun vibeSliderColors() = SliderDefaults.colors(
    thumbColor = PureWhite,
    activeTrackColor = PureWhite,
    inactiveTrackColor = SubtleBorder,
    activeTickColor = PureBlack,
    inactiveTickColor = DimGray
)

@Composable
fun vibeSwitchColors() = SwitchDefaults.colors(
    checkedThumbColor = PureBlack,
    checkedTrackColor = PureWhite,
    uncheckedThumbColor = MutedSilver,
    uncheckedTrackColor = PureBlack,
    uncheckedBorderColor = SubtleBorder
)
