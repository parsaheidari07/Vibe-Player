package com.example.ui.browser

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.decode.VideoFrameDecoder
import coil.request.ImageRequest
import coil.request.videoFrameMillis
import com.example.R
import com.example.data.storage.FormatUtils
import com.example.data.storage.FolderItem
import com.example.data.storage.VideoItem
import com.example.ui.theme.DimGray
import com.example.ui.theme.ElevatedBlack
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.MutedSilver
import com.example.ui.theme.PureBlack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SheetBlack
import com.example.ui.theme.SubtleBorder
import java.io.File

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BrowserScreen(
    uiState: BrowserUiState,
    viewModel: BrowserViewModel,
    onPlayVideo: (videoPath: String, startFromBeginning: Boolean) -> Unit,
    onPlayNetworkStream: (url: String, title: String, userAgent: String, referer: String) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val videoImageLoader = rememberVideoImageLoader(context)

    var showNetworkSheet by remember { mutableStateOf(false) }
    var showSortSheet by remember { mutableStateOf(false) }
    var pendingDeletePaths by remember { mutableStateOf<List<String>?>(null) }
    var pendingRenamePath by remember { mutableStateOf<String?>(null) }
    var pendingMovePaths by remember { mutableStateOf<List<String>?>(null) }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Intercept system back button when inside subfolder, search, or multi-select
    BackHandler(enabled = !uiState.isAtRoot || uiState.isSelectionMode || uiState.isSearchActive) {
        viewModel.navigateUp()
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .background(PureBlack),
        containerColor = PureBlack,
        contentColor = PureWhite,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PureBlack)
                    .windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility)
            ) {
                when {
                    uiState.isSelectionMode -> {
                        SelectionTopBar(
                            count = uiState.selectedPaths.size,
                            onClose = viewModel::clearSelection,
                            onSelectAll = viewModel::selectAllInCurrentFolder,
                            onRename = {
                                if (uiState.selectedPaths.size == 1) {
                                    pendingRenamePath = uiState.selectedPaths.first()
                                }
                            },
                            onMove = { pendingMovePaths = uiState.selectedPaths.toList() },
                            onShare = { viewModel.sharePaths(uiState.selectedPaths) },
                            onDelete = { pendingDeletePaths = uiState.selectedPaths.toList() }
                        )
                    }

                    uiState.isSearchActive -> {
                        SearchTopBar(
                            query = uiState.searchQuery,
                            onQueryChange = viewModel::updateSearchQuery,
                            onClose = { viewModel.setSearchActive(false) }
                        )
                    }

                    else -> {
                        var topOverflowExpanded by remember { mutableStateOf(false) }
                        TopAppBar(
                            windowInsets = WindowInsets(0, 0, 0, 0),
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = PureBlack,
                                titleContentColor = PureWhite,
                                navigationIconContentColor = PureWhite,
                                actionIconContentColor = PureWhite
                            ),
                            navigationIcon = {
                                if (!uiState.isAtRoot) {
                                    IconButton(
                                        onClick = { viewModel.navigateUp() },
                                        modifier = Modifier.testTag("browser_back_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                            contentDescription = stringResource(R.string.cd_back)
                                        )
                                    }
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .padding(start = 16.dp, end = 6.dp)
                                            .size(30.dp)
                                            .border(1.dp, SubtleBorder, RoundedCornerShape(8.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.PlayArrow,
                                            contentDescription = stringResource(R.string.app_name),
                                            tint = PureWhite,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            },
                            title = {
                                Column {
                                    Text(
                                        text = if (uiState.isAtRoot) stringResource(R.string.app_name) else uiState.currentTitle,
                                        style = MaterialTheme.typography.titleLarge,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (uiState.isAtRoot && !uiState.isLoading) {
                                        Text(
                                            text = FormatUtils.formatFolderSummary(
                                                uiState.folders.size,
                                                uiState.totalStorageVideos
                                            ),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MutedSilver,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            },
                            actions = {
                                IconButton(
                                    onClick = { viewModel.setSearchActive(true) },
                                    modifier = Modifier.testTag("search_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Search,
                                        contentDescription = stringResource(R.string.cd_search)
                                    )
                                }
                                IconButton(
                                    onClick = { showNetworkSheet = true },
                                    modifier = Modifier.testTag("network_stream_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Public,
                                        contentDescription = stringResource(R.string.cd_network_stream)
                                    )
                                }
                                Box {
                                    IconButton(
                                        onClick = { topOverflowExpanded = true },
                                        modifier = Modifier.testTag("top_more_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.MoreVert,
                                            contentDescription = stringResource(R.string.cd_more_options)
                                        )
                                    }
                                    DropdownMenu(
                                        expanded = topOverflowExpanded,
                                        onDismissRequest = { topOverflowExpanded = false },
                                        containerColor = SheetBlack
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text("Sort By", color = PureWhite) },
                                            leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Sort, null, tint = PureWhite) },
                                            onClick = {
                                                topOverflowExpanded = false
                                                showSortSheet = true
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Refresh Storage", color = PureWhite) },
                                            leadingIcon = { Icon(Icons.Outlined.Refresh, null, tint = PureWhite) },
                                            onClick = {
                                                topOverflowExpanded = false
                                                viewModel.refreshStorage()
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Settings", color = PureWhite) },
                                            leadingIcon = { Icon(Icons.Outlined.Settings, null, tint = PureWhite) },
                                            onClick = {
                                                topOverflowExpanded = false
                                                onOpenSettings()
                                            }
                                        )
                                    }
                                }
                            }
                        )
                    }
                }

                // Breadcrumb path bar when browsing inside parent/child folders
                if (!uiState.isAtRoot && !uiState.isSearchActive) {
                    BreadcrumbBar(
                        segments = uiState.breadcrumbs,
                        onSelectSegment = viewModel::navigateToBreadcrumb
                    )
                }

                HorizontalDivider(color = HairlineBorder, thickness = 0.75.dp)
            }
        },
        floatingActionButton = {
            val lastPlayed = uiState.lastPlayed
            if (lastPlayed != null && !uiState.isSelectionMode) {
                FloatingActionButton(
                    onClick = { onPlayVideo(lastPlayed.filePath, false) },
                    containerColor = PureWhite,
                    contentColor = PureBlack,
                    shape = CircleShape,
                    elevation = FloatingActionButtonDefaults.elevation(0.dp, 0.dp),
                    modifier = Modifier
                        .navigationBarsPadding()
                        .testTag("resume_last_fab")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(R.string.cd_resume_last),
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(PureBlack)
        ) {
            when {
                uiState.isLoading -> {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator(
                            color = PureWhite,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "Scanning storage from root...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MutedSilver
                        )
                    }
                }

                uiState.folders.isEmpty() && uiState.videos.isEmpty() -> {
                    EmptyBrowserState(
                        isSearch = uiState.isSearchActive,
                        onOpenStream = { showNetworkSheet = true },
                        onRefresh = { viewModel.refreshStorage() }
                    )
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("browser_list"),
                        contentPadding = PaddingValues(bottom = 96.dp)
                    ) {
                        if (uiState.folders.isNotEmpty()) {
                            items(uiState.folders, key = { "folder_${it.path}" }) { folder ->
                                FolderListRow(
                                    folder = folder,
                                    isSelected = folder.path in uiState.selectedPaths,
                                    selectionMode = uiState.isSelectionMode,
                                    showNewBadge = uiState.settings.showNewBadge,
                                    onClick = {
                                        if (uiState.isSelectionMode) {
                                            viewModel.toggleSelection(folder.path)
                                        } else {
                                            viewModel.openFolder(folder.path)
                                        }
                                    },
                                    onLongClick = { viewModel.toggleSelection(folder.path) },
                                    onRename = { pendingRenamePath = folder.path },
                                    onHide = { viewModel.hideFolder(folder.path) },
                                    onDelete = { pendingDeletePaths = listOf(folder.path) }
                                )
                                HorizontalDivider(
                                    color = HairlineBorder,
                                    thickness = 0.5.dp,
                                    modifier = Modifier.padding(start = 68.dp)
                                )
                            }
                        }

                        if (uiState.videos.isNotEmpty()) {
                            items(uiState.videos, key = { "video_${it.path}" }) { video ->
                                VideoListRow(
                                    video = video,
                                    imageLoader = videoImageLoader,
                                    showThumbnails = uiState.settings.showThumbnails,
                                    showExtension = uiState.settings.showFileExtension,
                                    showNewBadge = uiState.settings.showNewBadge,
                                    isSelected = video.path in uiState.selectedPaths,
                                    selectionMode = uiState.isSelectionMode,
                                    onClick = {
                                        if (uiState.isSelectionMode) {
                                            viewModel.toggleSelection(video.path)
                                        } else {
                                            onPlayVideo(video.path, false)
                                        }
                                    },
                                    onLongClick = { viewModel.toggleSelection(video.path) },
                                    onPlayFromStart = { onPlayVideo(video.path, true) },
                                    onRename = { pendingRenamePath = video.path },
                                    onMove = { pendingMovePaths = listOf(video.path) },
                                    onShare = { viewModel.sharePaths(listOf(video.path)) },
                                    onProperties = { viewModel.inspectVideo(video) },
                                    onDelete = { pendingDeletePaths = listOf(video.path) }
                                )
                                HorizontalDivider(
                                    color = HairlineBorder,
                                    thickness = 0.5.dp,
                                    modifier = Modifier.padding(start = 16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Dialogs & Sheets
    if (showNetworkSheet) {
        NetworkStreamSheet(
            recentStreams = uiState.networkStreams,
            onDismiss = { showNetworkSheet = false },
            onPlayStream = { url, title, ua, referer ->
                showNetworkSheet = false
                viewModel.recordNetworkStream(url, title, ua, referer)
                onPlayNetworkStream(url, title, ua, referer)
            },
            onDeleteStream = viewModel::deleteNetworkStream
        )
    }

    if (showSortSheet) {
        SortBottomSheet(
            currentField = uiState.settings.sortField,
            ascending = uiState.settings.sortAscending,
            onSelectSort = { field, asc ->
                viewModel.updateSort(field, asc)
                showSortSheet = false
            },
            onDismiss = { showSortSheet = false }
        )
    }

    pendingDeletePaths?.let { paths ->
        val singleName = if (paths.size == 1) File(paths.first()).name else null
        DeleteConfirmDialog(
            itemCount = paths.size,
            singleItemName = singleName,
            onConfirm = {
                viewModel.deletePaths(paths)
                pendingDeletePaths = null
            },
            onDismiss = { pendingDeletePaths = null }
        )
    }

    pendingRenamePath?.let { path ->
        val file = File(path)
        RenameItemDialog(
            initialName = if (file.isFile) file.nameWithoutExtension else file.name,
            onConfirm = { newName ->
                viewModel.renameItem(path, newName)
                pendingRenamePath = null
            },
            onDismiss = { pendingRenamePath = null }
        )
    }

    pendingMovePaths?.let { paths ->
        MoveToFolderDialog(
            rootPath = uiState.rootPath,
            fileOps = viewModel.fileOps,
            onSelectDestination = { dest ->
                viewModel.moveItemsToFolder(paths, dest)
                pendingMovePaths = null
            },
            onDismiss = { pendingMovePaths = null }
        )
    }

    uiState.inspectedDetails?.let { details ->
        VideoPropertiesDialog(
            details = details,
            onDismiss = viewModel::dismissInspection
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SelectionTopBar(
    count: Int,
    onClose: () -> Unit,
    onSelectAll: () -> Unit,
    onRename: () -> Unit,
    onMove: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    TopAppBar(
        windowInsets = WindowInsets(0, 0, 0, 0),
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = SheetBlack,
            titleContentColor = PureWhite,
            navigationIconContentColor = PureWhite,
            actionIconContentColor = PureWhite
        ),
        navigationIcon = {
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.Close, contentDescription = "Exit selection")
            }
        },
        title = {
            Text(
                text = "$count selected",
                style = MaterialTheme.typography.titleMedium
            )
        },
        actions = {
            IconButton(onClick = onSelectAll) {
                Icon(Icons.Rounded.SelectAll, contentDescription = "Select all")
            }
            if (count == 1) {
                IconButton(onClick = onRename) {
                    Icon(Icons.Outlined.Edit, contentDescription = "Rename")
                }
            }
            IconButton(onClick = onMove) {
                Icon(Icons.AutoMirrored.Rounded.DriveFileMove, contentDescription = "Move")
            }
            IconButton(onClick = onShare) {
                Icon(Icons.Outlined.Share, contentDescription = "Share")
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("selection_delete_button")
            ) {
                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete selected")
            }
        }
    )
}

@Composable
private fun SearchTopBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(PureBlack)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onClose) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Close search",
                tint = PureWhite
            )
        }
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = { Text("Search folders and videos...", color = DimGray) },
            singleLine = true,
            modifier = Modifier
                .weight(1f)
                .testTag("search_input"),
            colors = vibeTextFieldColors(),
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear search", tint = MutedSilver)
                    }
                }
            }
        )
    }
}

@Composable
private fun BreadcrumbBar(
    segments: List<BreadcrumbSegment>,
    onSelectSegment: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        segments.forEachIndexed { index, segment ->
            val isLast = index == segments.lastIndex
            Text(
                text = segment.label,
                style = MaterialTheme.typography.labelMedium,
                color = if (isLast) PureWhite else MutedSilver,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(enabled = !isLast) { onSelectSegment(segment.path) }
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            )
            if (!isLast) {
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = DimGray,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FolderListRow(
    folder: FolderItem,
    isSelected: Boolean,
    selectionMode: Boolean,
    showNewBadge: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onRename: () -> Unit,
    onHide: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (isSelected) ElevatedBlack else PureBlack)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(start = 16.dp, end = 6.dp, top = 14.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (selectionMode) {
            Icon(
                imageVector = if (isSelected) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                contentDescription = null,
                tint = if (isSelected) PureWhite else MutedSilver,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
        }

        Box(
            modifier = Modifier
                .size(44.dp)
                .border(1.dp, SubtleBorder, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.Folder,
                contentDescription = null,
                tint = PureWhite,
                modifier = Modifier.size(22.dp)
            )
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = folder.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = PureWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (showNewBadge && folder.newVideoCount > 0) {
                    Spacer(modifier = Modifier.width(8.dp))
                    MinimalBadge(text = "NEW")
                }
            }
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = FormatUtils.formatFolderSummary(
                    subfolderCount = folder.directSubfolderCount,
                    totalVideos = folder.totalVideoCount
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MutedSilver,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Box {
            IconButton(onClick = { menuExpanded = true }) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = stringResource(R.string.cd_more_options),
                    tint = MutedSilver,
                    modifier = Modifier.size(20.dp)
                )
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
                containerColor = SheetBlack
            ) {
                DropdownMenuItem(
                    text = { Text("Rename", color = PureWhite) },
                    leadingIcon = { Icon(Icons.Outlined.Edit, null, tint = PureWhite) },
                    onClick = {
                        menuExpanded = false
                        onRename()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Hide Folder", color = PureWhite) },
                    leadingIcon = { Icon(Icons.Outlined.VisibilityOff, null, tint = PureWhite) },
                    onClick = {
                        menuExpanded = false
                        onHide()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Delete Folder", color = PureWhite) },
                    leadingIcon = { Icon(Icons.Outlined.DeleteOutline, null, tint = PureWhite) },
                    onClick = {
                        menuExpanded = false
                        onDelete()
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun VideoListRow(
    video: VideoItem,
    imageLoader: ImageLoader,
    showThumbnails: Boolean,
    showExtension: Boolean,
    showNewBadge: Boolean,
    isSelected: Boolean,
    selectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onPlayFromStart: () -> Unit,
    onRename: () -> Unit,
    onMove: () -> Unit,
    onShare: () -> Unit,
    onProperties: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    var menuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (isSelected) ElevatedBlack else PureBlack)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(start = 16.dp, end = 6.dp, top = 11.dp, bottom = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (selectionMode) {
            Icon(
                imageVector = if (isSelected) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                contentDescription = null,
                tint = if (isSelected) PureWhite else MutedSilver,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
        }

        // Video Thumbnail Frame (16:9 minimal AMOLED frame)
        Box(
            modifier = Modifier
                .width(108.dp)
                .height(62.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(SheetBlack)
                .border(0.75.dp, HairlineBorder, RoundedCornerShape(8.dp))
        ) {
            if (showThumbnails) {
                val frameMs = remember(video.durationMs) {
                    if (video.durationMs > 20_000L) {
                        (video.durationMs / 10L).coerceIn(8_000L, 45_000L)
                    } else {
                        (video.durationMs / 3L).coerceAtLeast(1_000L)
                    }
                }
                val request = remember(video.path, frameMs) {
                    ImageRequest.Builder(context)
                        .data(File(video.path))
                        .videoFrameMillis(frameMs)
                        .crossfade(true)
                        .build()
                }
                AsyncImage(
                    model = request,
                    imageLoader = imageLoader,
                    contentDescription = video.nameWithoutExtension,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = MutedSilver,
                    modifier = Modifier
                        .size(24.dp)
                        .align(Alignment.Center)
                )
            }

            if (video.durationMs > 0L) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(4.dp)
                        .background(PureBlack.copy(alpha = 0.85f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = FormatUtils.formatDuration(video.durationMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = PureWhite
                    )
                }
            }

            // Playback resume progress line
            if (video.progressFraction > 0.01f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .height(2.5.dp)
                        .background(PureBlack.copy(alpha = 0.6f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(video.progressFraction)
                            .height(2.5.dp)
                            .background(PureWhite)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (showExtension) video.name else video.nameWithoutExtension,
                style = MaterialTheme.typography.titleMedium,
                color = if (video.isWatched) MutedSilver else PureWhite,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(5.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = FormatUtils.formatFileSize(video.sizeBytes),
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedSilver
                )
                video.resolutionTag?.let { res ->
                    MinimalBadge(text = res)
                }
                if (video.externalSubtitlePath != null) {
                    MinimalBadge(text = "SUB")
                }
                if (showNewBadge && video.isNew) {
                    MinimalBadge(text = "NEW", filled = true)
                } else if (video.isWatched) {
                    Icon(
                        imageVector = Icons.Outlined.CheckCircle,
                        contentDescription = "Watched",
                        tint = MutedSilver,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }

        Box {
            IconButton(onClick = { menuExpanded = true }) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = stringResource(R.string.cd_more_options),
                    tint = MutedSilver,
                    modifier = Modifier.size(20.dp)
                )
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
                containerColor = SheetBlack
            ) {
                DropdownMenuItem(
                    text = { Text("Play from Start", color = PureWhite) },
                    leadingIcon = { Icon(Icons.Rounded.PlayArrow, null, tint = PureWhite) },
                    onClick = {
                        menuExpanded = false
                        onPlayFromStart()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Rename", color = PureWhite) },
                    leadingIcon = { Icon(Icons.Outlined.Edit, null, tint = PureWhite) },
                    onClick = {
                        menuExpanded = false
                        onRename()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Move to Folder", color = PureWhite) },
                    leadingIcon = { Icon(Icons.AutoMirrored.Rounded.DriveFileMove, null, tint = PureWhite) },
                    onClick = {
                        menuExpanded = false
                        onMove()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Share", color = PureWhite) },
                    leadingIcon = { Icon(Icons.Outlined.Share, null, tint = PureWhite) },
                    onClick = {
                        menuExpanded = false
                        onShare()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Properties", color = PureWhite) },
                    leadingIcon = { Icon(Icons.Outlined.Info, null, tint = PureWhite) },
                    onClick = {
                        menuExpanded = false
                        onProperties()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Delete", color = PureWhite) },
                    leadingIcon = { Icon(Icons.Outlined.DeleteOutline, null, tint = PureWhite) },
                    onClick = {
                        menuExpanded = false
                        onDelete()
                    }
                )
            }
        }
    }
}

@Composable
private fun MinimalBadge(
    text: String,
    filled: Boolean = false
) {
    Box(
        modifier = Modifier
            .background(
                color = if (filled) PureWhite else PureBlack,
                shape = RoundedCornerShape(4.dp)
            )
            .border(
                width = 0.75.dp,
                color = if (filled) PureWhite else SubtleBorder,
                shape = RoundedCornerShape(4.dp)
            )
            .padding(horizontal = 5.dp, vertical = 1.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = if (filled) PureBlack else MutedSilver
        )
    }
}

@Composable
private fun EmptyBrowserState(
    isSearch: Boolean,
    onOpenStream: () -> Unit,
    onRefresh: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = if (isSearch) Icons.Outlined.Search else Icons.Outlined.Folder,
            contentDescription = null,
            tint = DimGray,
            modifier = Modifier.size(48.dp)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = if (isSearch) "No Matching Results" else stringResource(R.string.empty_storage_title),
            style = MaterialTheme.typography.titleLarge,
            color = PureWhite
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = if (isSearch) "Try another folder or video filename." else stringResource(R.string.empty_storage_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MutedSilver
        )
        if (!isSearch) {
            Spacer(modifier = Modifier.height(24.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(
                    onClick = onOpenStream,
                    border = androidx.compose.foundation.BorderStroke(1.dp, PureWhite)
                ) {
                    Icon(Icons.Outlined.Public, null, tint = PureWhite, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Network Stream", color = PureWhite)
                }
                OutlinedButton(
                    onClick = onRefresh,
                    border = androidx.compose.foundation.BorderStroke(1.dp, SubtleBorder)
                ) {
                    Icon(Icons.Outlined.Refresh, null, tint = MutedSilver, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Rescan", color = MutedSilver)
                }
            }
        }
    }
}

@Composable
private fun rememberVideoImageLoader(context: Context): ImageLoader {
    return remember(context) {
        ImageLoader.Builder(context)
            .components {
                add(VideoFrameDecoder.Factory())
            }
            .crossfade(true)
            .build()
    }
}
