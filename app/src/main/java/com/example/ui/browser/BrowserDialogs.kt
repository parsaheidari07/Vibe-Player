package com.example.ui.browser

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.db.NetworkStreamEntity
import com.example.data.prefs.SortField
import com.example.data.storage.FileOperationsManager
import com.example.data.storage.FormatUtils
import com.example.data.storage.VideoTechnicalDetails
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
fun NetworkStreamSheet(
    recentStreams: List<NetworkStreamEntity>,
    onDismiss: () -> Unit,
    onPlayStream: (url: String, title: String, userAgent: String, referer: String) -> Unit,
    onDeleteStream: (Long) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var url by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var userAgent by remember { mutableStateOf("") }
    var referer by remember { mutableStateOf("") }
    var showAdvanced by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SheetBlack,
        contentColor = PureWhite,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(vertical = 12.dp)
                    .width(36.dp)
                    .height(3.dp)
                    .background(SubtleBorder, RoundedCornerShape(2.dp))
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.Public,
                    contentDescription = null,
                    tint = PureWhite,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Network Stream",
                    style = MaterialTheme.typography.titleLarge,
                    color = PureWhite
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Supports HTTP/HTTPS, HLS (.m3u8), DASH (.mpd), SmoothStreaming, and RTSP.",
                style = MaterialTheme.typography.bodySmall,
                color = MutedSilver
            )

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = url,
                onValueChange = {
                    url = it
                    errorText = null
                },
                label = { Text("Stream URL") },
                placeholder = { Text("https://example.com/stream.m3u8", color = DimGray) },
                singleLine = true,
                isError = errorText != null,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("network_stream_url_input"),
                colors = vibeTextFieldColors()
            )

            if (errorText != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = errorText.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = PureWhite
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showAdvanced = !showAdvanced }
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Optional Title & HTTP Headers",
                    style = MaterialTheme.typography.titleSmall,
                    color = MutedSilver
                )
                Icon(
                    imageVector = if (showAdvanced) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    tint = MutedSilver
                )
            }

            if (showAdvanced) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Custom Title (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = vibeTextFieldColors()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = userAgent,
                    onValueChange = { userAgent = it },
                    label = { Text("User-Agent (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = vibeTextFieldColors()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = referer,
                    onValueChange = { referer = it },
                    label = { Text("Referer (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = vibeTextFieldColors()
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = {
                    val trimmed = url.trim()
                    if (trimmed.isEmpty() || !trimmed.contains("://")) {
                        errorText = "Enter a valid stream URL (e.g. https://... or rtsp://...)"
                    } else {
                        onPlayStream(trimmed, title.trim(), userAgent.trim(), referer.trim())
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("play_network_stream_button"),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PureWhite, contentColor = PureBlack)
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Play Stream", style = MaterialTheme.typography.labelLarge)
            }

            if (recentStreams.isNotEmpty()) {
                Spacer(modifier = Modifier.height(22.dp))
                Text(
                    text = "RECENT STREAMS",
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedSilver
                )
                Spacer(modifier = Modifier.height(8.dp))
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 220.dp)
                ) {
                    items(recentStreams, key = { it.id }) { stream ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onPlayStream(stream.url, stream.title, stream.userAgent, stream.referer)
                                }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stream.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = PureWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = stream.url,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MutedSilver,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(onClick = { onDeleteStream(stream.id) }) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = "Remove saved stream",
                                    tint = MutedSilver,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        HorizontalDivider(color = HairlineBorder, thickness = 0.5.dp)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SortBottomSheet(
    currentField: SortField,
    ascending: Boolean,
    onSelectSort: (SortField, Boolean) -> Unit,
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
            Text(
                text = "Sort By",
                style = MaterialTheme.typography.titleLarge,
                color = PureWhite
            )
            Spacer(modifier = Modifier.height(14.dp))

            SortField.entries.forEach { field ->
                val selected = field == currentField
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectSort(field, ascending) }
                        .padding(vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = field.label,
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (selected) PureWhite else MutedSilver
                    )
                    if (selected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Selected",
                            tint = PureWhite,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                HorizontalDivider(color = HairlineBorder, thickness = 0.5.dp)
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SortOrderButton(
                    label = "Ascending",
                    selected = ascending,
                    onClick = { onSelectSort(currentField, true) },
                    modifier = Modifier.weight(1f)
                )
                SortOrderButton(
                    label = "Descending",
                    selected = !ascending,
                    onClick = { onSelectSort(currentField, false) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun SortOrderButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (selected) {
        Button(
            onClick = onClick,
            modifier = modifier.height(44.dp),
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(containerColor = PureWhite, contentColor = PureBlack)
        ) {
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
    } else {
        OutlinedButton(
            onClick = onClick,
            modifier = modifier.height(44.dp),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, SubtleBorder),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = PureWhite)
        ) {
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
fun DeleteConfirmDialog(
    itemCount: Int,
    singleItemName: String?,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SheetBlack,
        titleContentColor = PureWhite,
        textContentColor = MutedSilver,
        shape = RoundedCornerShape(16.dp),
        title = {
            Text(
                text = if (itemCount == 1) "Delete Permanently?" else "Delete $itemCount Items?",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            val detail = if (itemCount == 1 && singleItemName != null) {
                "\"$singleItemName\" will be permanently removed from your device storage. This cannot be undone."
            } else {
                "$itemCount selected items will be permanently removed from your device storage. This cannot be undone."
            }
            Text(text = detail, style = MaterialTheme.typography.bodyMedium)
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                modifier = Modifier.testTag("confirm_delete_button"),
                colors = ButtonDefaults.buttonColors(containerColor = PureWhite, contentColor = PureBlack)
            ) {
                Text("Delete")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = MutedSilver)
            }
        }
    )
}

@Composable
fun RenameItemDialog(
    initialName: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember(initialName) { mutableStateOf(initialName) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SheetBlack,
        titleContentColor = PureWhite,
        shape = RoundedCornerShape(16.dp),
        title = { Text("Rename", style = MaterialTheme.typography.titleLarge) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                label = { Text("New name") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("rename_input"),
                colors = vibeTextFieldColors()
            )
        },
        confirmButton = {
            Button(
                onClick = { if (name.isNotBlank()) onConfirm(name.trim()) },
                colors = ButtonDefaults.buttonColors(containerColor = PureWhite, contentColor = PureBlack)
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = MutedSilver)
            }
        }
    )
}

@Composable
fun MoveToFolderDialog(
    rootPath: String,
    fileOps: FileOperationsManager,
    onSelectDestination: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var currentDir by remember { mutableStateOf(rootPath) }
    var subdirs by remember { mutableStateOf<List<File>>(emptyList()) }

    LaunchedEffect(currentDir) {
        subdirs = fileOps.listWritableDirectories(currentDir)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SheetBlack,
        titleContentColor = PureWhite,
        shape = RoundedCornerShape(16.dp),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (currentDir != rootPath) {
                    IconButton(
                        onClick = {
                            val parent = File(currentDir).parentFile?.absolutePath ?: rootPath
                            currentDir = if (parent.startsWith(rootPath)) parent else rootPath
                        }
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Parent directory",
                            tint = PureWhite
                        )
                    }
                }
                Column {
                    Text("Move To Folder", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = currentDir.removePrefix(rootPath).ifEmpty { "Internal Storage" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedSilver,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 120.dp, max = 300.dp)
            ) {
                if (subdirs.isEmpty()) {
                    item {
                        Text(
                            text = "No subfolders here",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedSilver,
                            modifier = Modifier.padding(vertical = 20.dp)
                        )
                    }
                }
                items(subdirs, key = { it.absolutePath }) { folder ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { currentDir = folder.absolutePath }
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Folder,
                            contentDescription = null,
                            tint = PureWhite,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = folder.name,
                            style = MaterialTheme.typography.bodyMedium,
                            color = PureWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    HorizontalDivider(color = HairlineBorder, thickness = 0.5.dp)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSelectDestination(currentDir) },
                colors = ButtonDefaults.buttonColors(containerColor = PureWhite, contentColor = PureBlack)
            ) {
                Text("Move Here")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = MutedSilver)
            }
        }
    )
}

@Composable
fun VideoPropertiesDialog(
    details: VideoTechnicalDetails,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SheetBlack,
        titleContentColor = PureWhite,
        shape = RoundedCornerShape(16.dp),
        title = {
            Text(
                text = "Properties",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PropertyRow("File", details.name)
                PropertyRow("Location", details.path)
                PropertyRow("Size", FormatUtils.formatFileSize(details.sizeBytes))
                PropertyRow("Duration", FormatUtils.formatDuration(details.durationMs))
                PropertyRow(
                    "Resolution",
                    if (details.width > 0 && details.height > 0) "${details.width} × ${details.height}" else "Unknown"
                )
                PropertyRow("Format", details.mimeType)
                PropertyRow("Bitrate", FormatUtils.formatBitrate(details.bitrateBps))
                PropertyRow("Frame Rate", details.frameRate)
                PropertyRow("Audio", if (details.hasAudio) "Present" else "None")
                PropertyRow("Subtitle", details.subtitlePath?.substringAfterLast('/') ?: "None")
                PropertyRow("Modified", FormatUtils.formatDate(details.lastModified))
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = PureWhite, contentColor = PureBlack)
            ) {
                Text("Close")
            }
        }
    )
}

@Composable
private fun PropertyRow(label: String, value: String) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = MutedSilver
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = PureWhite
        )
    }
}

@Composable
fun vibeTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = PureWhite,
    unfocusedBorderColor = SubtleBorder,
    focusedLabelColor = PureWhite,
    unfocusedLabelColor = MutedSilver,
    cursorColor = PureWhite,
    focusedTextColor = PureWhite,
    unfocusedTextColor = PureWhite,
    focusedContainerColor = ElevatedBlack,
    unfocusedContainerColor = PureBlack
)
