package com.example.ui.browser

import android.app.Application
import android.os.Environment
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.db.HiddenFolderEntity
import com.example.data.db.NetworkStreamEntity
import com.example.data.db.VibeDatabase
import com.example.data.db.VideoProgressEntity
import com.example.data.prefs.PlayerSettings
import com.example.data.prefs.PreferencesRepository
import com.example.data.prefs.SortField
import com.example.data.storage.FileOperationsManager
import com.example.data.storage.FolderItem
import com.example.data.storage.RootStorageScanner
import com.example.data.storage.StorageTreeSnapshot
import com.example.data.storage.VideoItem
import com.example.data.storage.VideoTechnicalDetails
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class BreadcrumbSegment(
    val path: String,
    val label: String
)

data class BrowserUiState(
    val isLoading: Boolean = true,
    val rootPath: String = Environment.getExternalStorageDirectory().absolutePath,
    val currentPath: String = Environment.getExternalStorageDirectory().absolutePath,
    val breadcrumbs: List<BreadcrumbSegment> = listOf(
        BreadcrumbSegment(Environment.getExternalStorageDirectory().absolutePath, "Internal Storage")
    ),
    val folders: List<FolderItem> = emptyList(),
    val videos: List<VideoItem> = emptyList(),
    val totalStorageVideos: Int = 0,
    val searchQuery: String = "",
    val isSearchActive: Boolean = false,
    val selectedPaths: Set<String> = emptySet(),
    val lastPlayed: VideoProgressEntity? = null,
    val networkStreams: List<NetworkStreamEntity> = emptyList(),
    val hiddenFolders: List<HiddenFolderEntity> = emptyList(),
    val settings: PlayerSettings = PlayerSettings(),
    val inspectedDetails: VideoTechnicalDetails? = null
) {
    val isAtRoot: Boolean get() = currentPath == rootPath
    val isSelectionMode: Boolean get() = selectedPaths.isNotEmpty()
    val currentTitle: String get() = breadcrumbs.lastOrNull()?.label ?: "Internal Storage"
}

class BrowserViewModel(application: Application) : AndroidViewModel(application) {

    private val database = VibeDatabase.getInstance(application)
    private val progressDao = database.videoProgressDao()
    private val streamDao = database.networkStreamDao()
    private val hiddenFolderDao = database.hiddenFolderDao()
    val preferencesRepository = PreferencesRepository(application)
    private val scanner = RootStorageScanner(application)
    val fileOps = FileOperationsManager(application, progressDao)

    private val rootPath: String = scanner.getRootStoragePath()
    private val _treeSnapshot = MutableStateFlow<StorageTreeSnapshot?>(null)
    private val _isScanning = MutableStateFlow(true)
    private val _currentPath = MutableStateFlow(rootPath)
    private val _searchQuery = MutableStateFlow("")
    private val _isSearchActive = MutableStateFlow(false)
    private val _selectedPaths = MutableStateFlow<Set<String>>(emptySet())
    private val _inspectedDetails = MutableStateFlow<VideoTechnicalDetails?>(null)

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    val settingsFlow: StateFlow<PlayerSettings> = preferencesRepository.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = PlayerSettings()
    )

    private val _allProgress = progressDao.observeAllProgress().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    private val _lastPlayed = progressDao.observeLastPlayed().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = null
    )

    private val _networkStreams = streamDao.observeStreams().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    private val _hiddenFolders = hiddenFolderDao.observeHiddenFolders().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    private data class NavFilterState(
        val path: String,
        val query: String,
        val searchActive: Boolean,
        val selected: Set<String>,
        val details: VideoTechnicalDetails?
    )

    private val navFilterFlow = combine(
        _currentPath,
        _searchQuery,
        _isSearchActive,
        _selectedPaths,
        _inspectedDetails
    ) { path, query, searchActive, selected, details ->
        NavFilterState(path, query, searchActive, selected, details)
    }

    private data class DbOverlayState(
        val progressList: List<VideoProgressEntity>,
        val lastPlayed: VideoProgressEntity?,
        val streams: List<NetworkStreamEntity>,
        val hidden: List<HiddenFolderEntity>,
        val settings: PlayerSettings
    )

    private val dbOverlayFlow = combine(
        _allProgress,
        _lastPlayed,
        _networkStreams,
        _hiddenFolders,
        settingsFlow
    ) { progress, last, streams, hidden, settings ->
        DbOverlayState(progress, last, streams, hidden, settings)
    }

    val uiState: StateFlow<BrowserUiState> = combine(
        _treeSnapshot,
        _isScanning,
        navFilterFlow,
        dbOverlayFlow
    ) { snapshot, scanning, nav, db ->
        val progressByPath = db.progressList.associateBy { it.filePath }
        val activePath = if (snapshot != null && snapshot.nodesByPath.containsKey(nav.path)) {
            nav.path
        } else {
            rootPath
        }
        val currentNode = snapshot?.nodesByPath?.get(activePath)

        val rawFolders: List<FolderItem>
        val rawVideos: List<VideoItem>

        if (nav.searchActive && nav.query.isNotBlank() && snapshot != null) {
            val q = nav.query.trim().lowercase()
            rawFolders = snapshot.allFolders.filter { it.name.lowercase().contains(q) }
            rawVideos = snapshot.allVideos.filter {
                it.name.lowercase().contains(q) || it.folderPath.lowercase().contains(q)
            }
        } else {
            rawFolders = currentNode?.subfolders.orEmpty()
            rawVideos = currentNode?.videos.orEmpty()
        }

        // Overlay real-time playback progress from Room onto scanned videos
        val hydratedVideos = rawVideos.map { video ->
            val p = progressByPath[video.path]
            if (p != null) {
                video.copy(
                    lastPositionMs = p.positionMs,
                    isWatched = p.isWatched,
                    durationMs = video.durationMs.takeIf { it > 0L } ?: p.durationMs
                )
            } else {
                video
            }
        }

        val sortedFolders = sortFolders(rawFolders, db.settings.sortField, db.settings.sortAscending)
        val sortedVideos = sortVideos(hydratedVideos, db.settings.sortField, db.settings.sortAscending)

        BrowserUiState(
            isLoading = scanning && snapshot == null,
            rootPath = rootPath,
            currentPath = activePath,
            breadcrumbs = buildBreadcrumbs(rootPath, activePath),
            folders = sortedFolders,
            videos = sortedVideos,
            totalStorageVideos = snapshot?.allVideos?.size ?: 0,
            searchQuery = nav.query,
            isSearchActive = nav.searchActive,
            selectedPaths = nav.selected,
            lastPlayed = db.lastPlayed?.takeIf { File(it.filePath).exists() },
            networkStreams = db.streams,
            hiddenFolders = db.hidden,
            settings = db.settings,
            inspectedDetails = nav.details
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = BrowserUiState()
    )

    fun refreshStorage() {
        viewModelScope.launch {
            _isScanning.value = true
            val hiddenSet = hiddenFolderDao.observeHiddenFolders().first().map { it.folderPath }.toSet()
            val progressMap = progressDao.observeAllProgress().first().associateBy { it.filePath }
            val snapshot = scanner.scanFromRoot(hiddenSet, progressMap)
            _treeSnapshot.value = snapshot
            if (!snapshot.nodesByPath.containsKey(_currentPath.value)) {
                _currentPath.value = rootPath
            }
            _isScanning.value = false
        }
    }

    fun openFolder(folderPath: String) {
        _selectedPaths.value = emptySet()
        _isSearchActive.value = false
        _searchQuery.value = ""
        _currentPath.value = folderPath
    }

    fun navigateUp(): Boolean {
        if (_selectedPaths.value.isNotEmpty()) {
            _selectedPaths.value = emptySet()
            return true
        }
        if (_isSearchActive.value) {
            _isSearchActive.value = false
            _searchQuery.value = ""
            return true
        }
        val current = _currentPath.value
        if (current == rootPath) return false
        val parent = File(current).parentFile?.absolutePath ?: rootPath
        _currentPath.value = if (parent.startsWith(rootPath)) parent else rootPath
        return true
    }

    fun navigateToBreadcrumb(path: String) {
        _selectedPaths.value = emptySet()
        _currentPath.value = path
    }

    fun setSearchActive(active: Boolean) {
        _isSearchActive.value = active
        if (!active) _searchQuery.value = ""
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun toggleSelection(path: String) {
        _selectedPaths.update { current ->
            if (path in current) current - path else current + path
        }
    }

    fun selectAllInCurrentFolder() {
        val state = uiState.value
        val allPaths = state.folders.map { it.path } + state.videos.map { it.path }
        _selectedPaths.value = allPaths.toSet()
    }

    fun clearSelection() {
        _selectedPaths.value = emptySet()
    }

    fun deletePaths(paths: Collection<String>) {
        if (paths.isEmpty()) return
        viewModelScope.launch {
            val count = fileOps.deletePaths(paths)
            _selectedPaths.value = emptySet()
            if (count > 0) {
                _messages.tryEmit(if (count == 1) "Deleted 1 item" else "Deleted $count items")
                refreshStorage()
            } else {
                _messages.tryEmit("Could not delete item. Check All Files Access permission.")
            }
        }
    }

    fun renameItem(path: String, newName: String) {
        viewModelScope.launch {
            val result = fileOps.renamePath(path, newName)
            _selectedPaths.value = emptySet()
            result.onSuccess {
                _messages.tryEmit("Renamed successfully")
                refreshStorage()
            }.onFailure { err ->
                _messages.tryEmit(err.message ?: "Rename failed")
            }
        }
    }

    fun moveItemsToFolder(paths: Collection<String>, destinationPath: String) {
        if (paths.isEmpty()) return
        viewModelScope.launch {
            val count = fileOps.moveFilesToFolder(paths, destinationPath)
            _selectedPaths.value = emptySet()
            if (count > 0) {
                _messages.tryEmit(if (count == 1) "Moved 1 item" else "Moved $count items")
                refreshStorage()
            } else {
                _messages.tryEmit("No items were moved")
            }
        }
    }

    fun sharePaths(paths: Collection<String>) {
        val videoPaths = paths.filter { File(it).isFile }
        if (videoPaths.isEmpty()) {
            _messages.tryEmit("Select video files to share")
            return
        }
        fileOps.shareVideos(videoPaths)
        _selectedPaths.value = emptySet()
    }

    fun hideFolder(folderPath: String) {
        viewModelScope.launch {
            hiddenFolderDao.hideFolder(HiddenFolderEntity(folderPath))
            _selectedPaths.value = emptySet()
            _messages.tryEmit("Folder hidden (restore anytime in Settings)")
            refreshStorage()
        }
    }

    fun unhideFolder(folderPath: String) {
        viewModelScope.launch {
            hiddenFolderDao.unhideFolder(folderPath)
            _messages.tryEmit("Folder restored")
            refreshStorage()
        }
    }

    fun inspectVideo(video: VideoItem) {
        viewModelScope.launch {
            _inspectedDetails.value = fileOps.loadTechnicalDetails(video.path, video.externalSubtitlePath)
        }
    }

    fun dismissInspection() {
        _inspectedDetails.value = null
    }

    fun updateSort(field: SortField, ascending: Boolean) {
        viewModelScope.launch {
            preferencesRepository.update {
                it.copy(sortField = field, sortAscending = ascending)
            }
        }
    }

    fun updateSettings(transform: (PlayerSettings) -> PlayerSettings) {
        viewModelScope.launch {
            preferencesRepository.update(transform)
        }
    }

    fun recordNetworkStream(url: String, title: String, userAgent: String, referer: String) {
        viewModelScope.launch {
            val existing = streamDao.findByUrl(url)
            val resolvedTitle = title.trim().ifEmpty {
                url.substringAfterLast('/').substringBefore('?').ifBlank { "Network Stream" }
            }
            streamDao.upsertStream(
                NetworkStreamEntity(
                    id = existing?.id ?: 0L,
                    url = url.trim(),
                    title = resolvedTitle,
                    userAgent = userAgent.trim(),
                    referer = referer.trim(),
                    lastPlayedAt = System.currentTimeMillis()
                )
            )
        }
    }

    fun deleteNetworkStream(id: Long) {
        viewModelScope.launch {
            streamDao.deleteById(id)
        }
    }

    fun clearWatchHistory() {
        viewModelScope.launch {
            progressDao.clearAll()
            _messages.tryEmit("Playback history cleared")
            refreshStorage()
        }
    }

    fun getVideoQueueFor(videoPath: String): Pair<List<VideoItem>, Int> {
        val currentVideos = uiState.value.videos
        val idxInCurrent = currentVideos.indexOfFirst { it.path == videoPath }
        if (idxInCurrent >= 0) return currentVideos to idxInCurrent

        val all = _treeSnapshot.value?.allVideos.orEmpty()
        val folderPath = File(videoPath).parentFile?.absolutePath
        val siblings = all.filter { it.folderPath == folderPath }
        val idx = siblings.indexOfFirst { it.path == videoPath }
        if (idx >= 0) return siblings to idx

        val file = File(videoPath)
        val single = VideoItem(
            path = file.absolutePath,
            name = file.name,
            nameWithoutExtension = file.nameWithoutExtension,
            extension = file.extension.lowercase(),
            folderPath = folderPath ?: rootPath,
            sizeBytes = file.length(),
            durationMs = 0L,
            width = 0,
            height = 0,
            lastModified = file.lastModified(),
            externalSubtitlePath = null
        )
        return listOf(single) to 0
    }

    private fun buildBreadcrumbs(root: String, current: String): List<BreadcrumbSegment> {
        val list = mutableListOf(BreadcrumbSegment(root, "Internal Storage"))
        if (current == root || !current.startsWith(root)) return list
        val relative = current.removePrefix(root).trimStart('/')
        if (relative.isEmpty()) return list
        var accum = root
        for (segment in relative.split('/')) {
            if (segment.isBlank()) continue
            accum = "$accum/$segment"
            list.add(BreadcrumbSegment(accum, segment))
        }
        return list
    }

    private fun sortFolders(items: List<FolderItem>, field: SortField, ascending: Boolean): List<FolderItem> {
        val comparator: Comparator<FolderItem> = when (field) {
            SortField.NAME -> compareBy { it.name.lowercase() }
            SortField.DATE -> compareBy { it.lastModified }
            SortField.SIZE -> compareBy { it.totalSizeBytes }
            SortField.DURATION -> compareBy { it.totalVideoCount }
        }
        return if (ascending) items.sortedWith(comparator) else items.sortedWith(comparator.reversed())
    }

    private fun sortVideos(items: List<VideoItem>, field: SortField, ascending: Boolean): List<VideoItem> {
        val comparator: Comparator<VideoItem> = when (field) {
            SortField.NAME -> compareBy { it.name.lowercase() }
            SortField.DATE -> compareBy { it.lastModified }
            SortField.SIZE -> compareBy { it.sizeBytes }
            SortField.DURATION -> compareBy { it.durationMs }
        }
        return if (ascending) items.sortedWith(comparator) else items.sortedWith(comparator.reversed())
    }
}
