package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.db.LocalLibraryRepository
import com.example.data.db.UltraDatabase
import com.example.data.model.ActiveVideoRequest
import com.example.data.model.AlbumGroup
import com.example.data.model.ArtistGroup
import com.example.data.model.GenreGroup
import com.example.data.model.MediaFolder
import com.example.data.model.MediaItemModel
import com.example.data.model.MediaType
import com.example.data.model.CinematicThemePreset
import com.example.data.model.NotchMode
import com.example.data.model.PermissionStatus
import com.example.data.model.PlaybackHistoryItem
import com.example.data.model.PlayerInterfaceStyle
import com.example.data.model.PlaylistWithItems
import com.example.data.model.SleepTimerOption
import com.example.data.model.SortField
import com.example.data.model.StorageStats
import com.example.data.model.UltraAppTab
import com.example.data.model.ViewMode
import com.example.data.prefs.SettingsRepository
import com.example.data.prefs.UserSettings
import com.example.data.scanner.FileOpResult
import com.example.data.scanner.FileOperationsHelper
import com.example.data.scanner.MediaPermissionHelper
import com.example.data.scanner.MediaScannerRepository
import com.example.data.scanner.MediaThumbnailLoader
import com.example.player.AudioFxSettings
import com.example.player.AudioPlaybackState
import com.example.player.AudioPlayerController
import com.example.player.AudioProgress
import com.example.player.LiveAudioFxBridge
import com.example.ui.theme.UltraThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface UiEvent {
    data class Snackbar(val message: String) : UiEvent
    data class LaunchIntentSender(val result: FileOpResult.NeedsIntentApproval, val onDoneAction: String) : UiEvent
}

private data class GroupedMediaCollections(
    val videoFolders: List<MediaFolder>,
    val audioFolders: List<MediaFolder>,
    val artistGroups: List<ArtistGroup>,
    val albumGroups: List<AlbumGroup>,
    val genreGroups: List<GenreGroup>,
)

data class MediaUiState(
    val permissionStatus: PermissionStatus = PermissionStatus.DENIED,
    val isScanning: Boolean = false,
    val videos: List<MediaItemModel> = emptyList(),
    val audioTracks: List<MediaItemModel> = emptyList(),
    val videoFolders: List<MediaFolder> = emptyList(),
    val audioFolders: List<MediaFolder> = emptyList(),
    val artistGroups: List<ArtistGroup> = emptyList(),
    val albumGroups: List<AlbumGroup> = emptyList(),
    val genreGroups: List<GenreGroup> = emptyList(),
    val storageStats: StorageStats = StorageStats(),
    val selectedTab: UltraAppTab = UltraAppTab.VIDEOS,
    val searchQuery: String = "",
    val selectedKeys: Set<String> = emptySet(),
    val activeVideoRequest: ActiveVideoRequest? = null,
    val showFullAudioPlayer: Boolean = false,
    val detailItem: MediaItemModel? = null,
    val renameItem: MediaItemModel? = null,
    val showPlaylistPickerForKeys: List<String>? = null,
    val showCreatePlaylistDialog: Boolean = false,
    val showSortSheet: Boolean = false,
    val pendingCopyItems: List<MediaItemModel>? = null,
    val pendingCopyIsMove: Boolean = false,
    val lastScanTimestamp: Long = 0L,
) {
    val isSelectionMode: Boolean get() = selectedKeys.isNotEmpty()
}

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val context = application.applicationContext
    private val scanner = MediaScannerRepository(context)
    private val db = UltraDatabase.getInstance(context)
    private val libraryRepo = LocalLibraryRepository(db.libraryDao())
    private val settingsRepo = SettingsRepository(context)

    val audioController = AudioPlayerController(context) { track, posMs, durMs ->
        viewModelScope.launch {
            libraryRepo.saveProgress(
                mediaKey = track.key,
                mediaId = track.id,
                type = MediaType.AUDIO,
                title = track.title,
                uriString = track.uri.toString(),
                positionMs = posMs,
                durationMs = durMs,
            )
        }
    }

    val audioState: StateFlow<AudioPlaybackState> = audioController.state
    val audioProgress: StateFlow<AudioProgress> = audioController.progress

    val settings: StateFlow<UserSettings> = settingsRepo.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = UserSettings(),
    )

    val favoriteKeys: StateFlow<Set<String>> = libraryRepo.favoriteKeys.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptySet(),
    )

    val historyItems: StateFlow<List<PlaybackHistoryItem>> = libraryRepo.historyItems.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    val playlists: StateFlow<List<PlaylistWithItems>> = libraryRepo.playlists.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    private val _uiState = MutableStateFlow(MediaUiState())
    val uiState: StateFlow<MediaUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    private var observerJob: Job? = null
    private var scanJob: Job? = null
    private var thumbnailPrewarmJob: Job? = null
    private var pendingRenameItem: Pair<MediaItemModel, String>? = null
    private var lastKnownPermission: PermissionStatus? = null

    val allMediaMap: StateFlow<Map<String, MediaItemModel>> = _uiState
        .map { it.videos to it.audioTracks }
        .distinctUntilChanged()
        .map { (videos, audio) ->
            val map = HashMap<String, MediaItemModel>(videos.size + audio.size)
            for (v in videos) map[v.key] = v
            for (a in audio) map[a.key] = a
            map
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    init {
        viewModelScope.launch {
            settings.collect { LiveAudioFxBridge.update(it.audioFx) }
        }
        refreshPermissionAndScan(fromResume = false)
    }

    fun refreshPermissionAndScan(fromResume: Boolean = false) {
        val status = MediaPermissionHelper.checkStatus(context)
        val permChanged = lastKnownPermission != null && lastKnownPermission != status
        lastKnownPermission = status
        _uiState.update { it.copy(permissionStatus = status) }
        if (status != PermissionStatus.DENIED) {
            startMediaStoreObserver()
            val lastScan = _uiState.value.lastScanTimestamp
            val shouldScan = !fromResume || permChanged || lastScan == 0L ||
                (System.currentTimeMillis() - lastScan > 60_000L)
            if (shouldScan) {
                refreshScan(silent = fromResume && lastScan > 0L)
            }
        }
    }

    private fun startMediaStoreObserver() {
        if (observerJob != null) return
        observerJob = viewModelScope.launch {
            scanner.observeMediaStoreChanges().collect {
                refreshScan(silent = true)
            }
        }
    }

    fun refreshScan(silent: Boolean = false) {
        scanJob?.cancel()
        scanJob = viewModelScope.launch {
            val status = MediaPermissionHelper.checkStatus(context)
            _uiState.update { it.copy(permissionStatus = status, isScanning = !silent) }
            if (status == PermissionStatus.DENIED) {
                _uiState.update { it.copy(isScanning = false) }
                return@launch
            }
            if (!silent) {
                MediaThumbnailLoader.clearFailureCooldowns()
            }
            val result = scanner.scanAllMedia()
            val (vFolders, aFolders, artists, albums, genres) = withContext(Dispatchers.Default) {
                val videoFolders = result.videos
                    .groupBy { it.relativePath.ifBlank { it.folderName } }
                    .entries
                    .map { (path, items) ->
                        val folderName = items.firstOrNull()?.folderName ?: path.substringAfterLast('/')
                        MediaFolder(
                            pathKey = "V:$path",
                            name = folderName,
                            relativePath = path,
                            type = MediaType.VIDEO,
                            items = items,
                        )
                    }
                    .sortedBy { it.name.lowercase() }

                val audioFolders = result.audio
                    .groupBy { it.relativePath.ifBlank { it.folderName } }
                    .entries
                    .map { (path, items) ->
                        val folderName = items.firstOrNull()?.folderName ?: path.substringAfterLast('/')
                        MediaFolder(
                            pathKey = "A:$path",
                            name = folderName,
                            relativePath = path,
                            type = MediaType.AUDIO,
                            items = items,
                        )
                    }
                    .sortedBy { it.name.lowercase() }

                val artistGroups = result.audio
                    .groupBy { it.artist }
                    .entries
                    .map { (artist, items) -> ArtistGroup(name = artist, items = items) }
                    .sortedBy { it.name.lowercase() }

                val albumGroups = result.audio
                    .groupBy { it.album }
                    .entries
                    .map { (album, items) ->
                        AlbumGroup(
                            name = album,
                            artist = items.firstOrNull()?.artist ?: "Unknown Artist",
                            items = items,
                        )
                    }
                    .sortedBy { it.name.lowercase() }

                val genreGroups = result.audio
                    .groupBy { it.genre.ifBlank { "Unknown Genre" } }
                    .entries
                    .map { (genre, items) -> GenreGroup(name = genre, items = items) }
                    .sortedBy { it.name.lowercase() }

                GroupedMediaCollections(
                    videoFolders = videoFolders,
                    audioFolders = audioFolders,
                    artistGroups = artistGroups,
                    albumGroups = albumGroups,
                    genreGroups = genreGroups,
                )
            }

            _uiState.update {
                it.copy(
                    isScanning = false,
                    videos = result.videos,
                    audioTracks = result.audio,
                    videoFolders = vFolders,
                    audioFolders = aFolders,
                    artistGroups = artists,
                    albumGroups = albums,
                    genreGroups = genres,
                    storageStats = result.storageStats,
                    lastScanTimestamp = System.currentTimeMillis(),
                )
            }
            if (!silent) {
                val total = result.videos.size + result.audio.size
                _events.tryEmit(UiEvent.Snackbar("Scanned $total media item(s) across ${vFolders.size + aFolders.size} folder(s)"))
            }
            if (result.videos.isNotEmpty()) {
                thumbnailPrewarmJob?.cancel()
                thumbnailPrewarmJob = viewModelScope.launch {
                    MediaThumbnailLoader.prewarmThumbnails(context, result.videos)
                }
            }
        }
    }

    fun selectTab(tab: UltraAppTab) {
        val allowed = if (tab == UltraAppTab.HOME || tab == UltraAppTab.FOLDERS || tab == UltraAppTab.SETTINGS) {
            UltraAppTab.VIDEOS
        } else {
            tab
        }
        _uiState.update { it.copy(selectedTab = allowed, selectedKeys = emptySet()) }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun toggleSelection(mediaKey: String) {
        _uiState.update { state ->
            val updated = state.selectedKeys.toMutableSet()
            if (!updated.add(mediaKey)) updated.remove(mediaKey)
            state.copy(selectedKeys = updated)
        }
    }

    fun selectAll(keys: Collection<String>) {
        _uiState.update { it.copy(selectedKeys = keys.toSet()) }
    }

    fun clearSelection() {
        _uiState.update { it.copy(selectedKeys = emptySet()) }
    }

    fun openVideo(item: MediaItemModel, queue: List<MediaItemModel> = listOf(item)) {
        // Pause background audio when launching a video
        if (audioState.value.isPlaying) {
            audioController.pause()
        }
        viewModelScope.launch {
            val savedPos = if (settings.value.autoResume) {
                libraryRepo.getSavedPosition(item.key)
            } else {
                0L
            }
            _uiState.update {
                it.copy(
                    activeVideoRequest = ActiveVideoRequest(
                        media = item,
                        queue = queue.ifEmpty { listOf(item) },
                        startPositionMs = savedPos,
                    ),
                )
            }
        }
    }

    fun openExternalUri(uri: Uri, mimeType: String?) {
        var displayName: String? = null
        var fileSize = 0L
        runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(android.provider.OpenableColumns.DISPLAY_NAME, android.provider.OpenableColumns.SIZE),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(android.provider.OpenableColumns.SIZE)
                    if (nameIdx >= 0) displayName = cursor.getString(nameIdx)
                    if (sizeIdx >= 0) fileSize = cursor.getLong(sizeIdx).coerceAtLeast(0L)
                }
            }
        }
        val resolvedName = displayName?.takeIf { it.isNotBlank() }
            ?: uri.lastPathSegment?.substringAfterLast('/')
            ?: "Media File"
        val resolvedMime = mimeType?.takeIf { it.isNotBlank() }
            ?: runCatching { context.contentResolver.getType(uri) }.getOrNull()
        val lower = resolvedName.lowercase()
        val audioExts = listOf(".mp3", ".m4a", ".wav", ".flac", ".ogg", ".oga", ".aac", ".opus", ".ac3", ".eac3", ".ec3", ".dts", ".alac", ".mka")
        val isAudio = resolvedMime?.startsWith("audio/") == true || audioExts.any { lower.endsWith(it) }
        val synthetic = MediaItemModel(
            id = uri.toString().hashCode().toLong(),
            title = resolvedName.substringBeforeLast('.').ifBlank { resolvedName },
            displayName = resolvedName,
            uri = uri,
            type = if (isAudio) MediaType.AUDIO else MediaType.VIDEO,
            mimeType = resolvedMime ?: if (isAudio) "audio/*" else "video/*",
            sizeBytes = fileSize,
            durationMs = 0L,
            dateAddedSec = System.currentTimeMillis() / 1000L,
            dateModifiedSec = System.currentTimeMillis() / 1000L,
            folderName = "Opened File",
            relativePath = "External Picker",
        )
        if (isAudio) {
            audioController.playQueue(listOf(synthetic), 0, 0L)
            _uiState.update { it.copy(showFullAudioPlayer = true) }
        } else {
            openVideo(synthetic, listOf(synthetic))
        }
    }

    fun handoffVideoToBackgroundAudio(video: MediaItemModel, positionMs: Long) {
        val asAudio = video.copy(type = MediaType.AUDIO)
        audioController.playQueue(listOf(asAudio), 0, positionMs.coerceAtLeast(0L))
        _uiState.update { it.copy(activeVideoRequest = null, showFullAudioPlayer = false) }
        _events.tryEmit(UiEvent.Snackbar("Playing \"${video.title}\" in background"))
    }

    fun closeVideoPlayer() {
        _uiState.update { it.copy(activeVideoRequest = null) }
    }

    fun saveVideoProgress(item: MediaItemModel, positionMs: Long, durationMs: Long) {
        viewModelScope.launch {
            libraryRepo.saveProgress(
                mediaKey = item.key,
                mediaId = item.id,
                type = MediaType.VIDEO,
                title = item.title,
                uriString = item.uri.toString(),
                positionMs = positionMs,
                durationMs = durationMs,
            )
        }
    }

    fun playAudio(item: MediaItemModel, queue: List<MediaItemModel> = listOf(item), openSheet: Boolean = false) {
        val list = queue.ifEmpty { listOf(item) }
        val index = list.indexOfFirst { it.key == item.key }.coerceAtLeast(0)
        audioController.playQueue(list, index)
        if (openSheet) {
            _uiState.update { it.copy(showFullAudioPlayer = true) }
        }
    }

    fun setFullAudioPlayerVisible(visible: Boolean) {
        _uiState.update { it.copy(showFullAudioPlayer = visible) }
    }

    fun setSleepTimer(option: SleepTimerOption) {
        audioController.setSleepTimer(option)
        val msg = if (option == SleepTimerOption.OFF) "Sleep timer off" else "Sleep timer: ${option.label}"
        _events.tryEmit(UiEvent.Snackbar(msg))
    }

    fun toggleFavorite(item: MediaItemModel) {
        viewModelScope.launch {
            val isFav = favoriteKeys.value.contains(item.key)
            libraryRepo.toggleFavorite(item.key, item.id, item.type, isFav)
            _events.tryEmit(
                UiEvent.Snackbar(if (isFav) "Removed from favorites" else "Added to favorites"),
            )
        }
    }

    fun openDetails(item: MediaItemModel?) {
        _uiState.update { it.copy(detailItem = item) }
    }

    fun openRename(item: MediaItemModel?) {
        _uiState.update { it.copy(renameItem = item) }
    }

    fun openPlaylistPicker(mediaKeys: List<String>?) {
        _uiState.update { it.copy(showPlaylistPickerForKeys = mediaKeys) }
    }

    fun setCreatePlaylistDialogVisible(visible: Boolean) {
        _uiState.update { it.copy(showCreatePlaylistDialog = visible) }
    }

    fun setSortSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(showSortSheet = visible) }
    }

    fun createPlaylist(name: String, initialKeys: List<String> = emptyList()) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            val id = libraryRepo.createPlaylist(trimmed)
            if (initialKeys.isNotEmpty()) {
                libraryRepo.addToPlaylist(id, initialKeys)
            }
            _uiState.update { it.copy(showCreatePlaylistDialog = false, showPlaylistPickerForKeys = null, selectedKeys = emptySet()) }
            _events.tryEmit(UiEvent.Snackbar("Created playlist \"$trimmed\""))
        }
    }

    fun deletePlaylist(id: Long) {
        viewModelScope.launch {
            libraryRepo.deletePlaylist(id)
            _events.tryEmit(UiEvent.Snackbar("Playlist deleted"))
        }
    }

    fun addKeysToPlaylist(playlistId: Long, mediaKeys: List<String>) {
        viewModelScope.launch {
            libraryRepo.addToPlaylist(playlistId, mediaKeys)
            _uiState.update { it.copy(showPlaylistPickerForKeys = null, selectedKeys = emptySet()) }
            _events.tryEmit(UiEvent.Snackbar("Added ${mediaKeys.size} item(s) to playlist"))
        }
    }

    fun requestDelete(items: List<MediaItemModel>) {
        if (items.isEmpty()) return
        when (val result = FileOperationsHelper.deleteItems(context, items)) {
            is FileOpResult.Success -> {
                _uiState.update { it.copy(selectedKeys = emptySet(), detailItem = null) }
                _events.tryEmit(UiEvent.Snackbar(result.message))
                refreshScan(silent = true)
            }
            is FileOpResult.NeedsIntentApproval -> {
                _events.tryEmit(UiEvent.LaunchIntentSender(result, "delete"))
            }
            is FileOpResult.Error -> {
                _events.tryEmit(UiEvent.Snackbar(result.message))
            }
        }
    }

    fun requestRename(item: MediaItemModel, newName: String) {
        pendingRenameItem = item to newName
        when (val result = FileOperationsHelper.requestRenamePermissionOrRename(context, item, newName)) {
            is FileOpResult.Success -> {
                pendingRenameItem = null
                _uiState.update { it.copy(renameItem = null, detailItem = null) }
                _events.tryEmit(UiEvent.Snackbar(result.message))
                refreshScan(silent = true)
            }
            is FileOpResult.NeedsIntentApproval -> {
                _uiState.update { it.copy(renameItem = null) }
                _events.tryEmit(UiEvent.LaunchIntentSender(result, "rename"))
            }
            is FileOpResult.Error -> {
                pendingRenameItem = null
                _events.tryEmit(UiEvent.Snackbar(result.message))
            }
        }
    }

    fun onIntentSenderResult(approved: Boolean, actionTag: String) {
        if (!approved) {
            pendingRenameItem = null
            _events.tryEmit(UiEvent.Snackbar("Action cancelled by user"))
            return
        }
        if (actionTag == "delete") {
            _uiState.update { it.copy(selectedKeys = emptySet(), detailItem = null) }
            _events.tryEmit(UiEvent.Snackbar("Selected media deleted"))
            refreshScan(silent = true)
        } else if (actionTag == "rename") {
            val (item, name) = pendingRenameItem ?: return
            pendingRenameItem = null
            val res = FileOperationsHelper.requestRenamePermissionOrRename(context, item, name)
            when (res) {
                is FileOpResult.Success -> {
                    _events.tryEmit(UiEvent.Snackbar(res.message))
                    refreshScan(silent = true)
                }
                is FileOpResult.Error -> _events.tryEmit(UiEvent.Snackbar(res.message))
                is FileOpResult.NeedsIntentApproval -> _events.tryEmit(UiEvent.Snackbar("Write permission needed again"))
            }
        }
    }

    fun prepareCopyItems(items: List<MediaItemModel>) {
        _uiState.update { it.copy(pendingCopyItems = items, pendingCopyIsMove = false) }
    }

    fun prepareMoveItems(items: List<MediaItemModel>) {
        _uiState.update { it.copy(pendingCopyItems = items, pendingCopyIsMove = true) }
    }

    fun copyPendingItemsToTree(treeUri: Uri) {
        val items = _uiState.value.pendingCopyItems.orEmpty()
        val isMove = _uiState.value.pendingCopyIsMove
        _uiState.update { it.copy(pendingCopyItems = null, pendingCopyIsMove = false) }
        if (items.isEmpty()) return
        viewModelScope.launch {
            val res = FileOperationsHelper.copyItemsToTree(context, items, treeUri)
            when (res) {
                is FileOpResult.Success -> {
                    _uiState.update { it.copy(selectedKeys = emptySet()) }
                    if (isMove) {
                        _events.tryEmit(UiEvent.Snackbar("Copied. Confirm delete to finish moving."))
                        requestDelete(items)
                    } else {
                        _events.tryEmit(UiEvent.Snackbar(res.message))
                        refreshScan(silent = true)
                    }
                }
                is FileOpResult.Error -> _events.tryEmit(UiEvent.Snackbar(res.message))
                else -> Unit
            }
        }
    }

    fun createFolderInTree(treeUri: Uri, folderName: String) {
        viewModelScope.launch {
            val res = FileOperationsHelper.createSubfolderInTree(context, treeUri, folderName)
            when (res) {
                is FileOpResult.Success -> _events.tryEmit(UiEvent.Snackbar(res.message))
                is FileOpResult.Error -> _events.tryEmit(UiEvent.Snackbar(res.message))
                else -> Unit
            }
        }
    }

    fun shareItems(items: List<MediaItemModel>) {
        if (items.isEmpty()) return
        val ok = FileOperationsHelper.shareMedia(context, items)
        if (!ok) {
            _events.tryEmit(UiEvent.Snackbar("Unable to share selected file(s) on this device"))
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            libraryRepo.clearHistory()
            _events.tryEmit(UiEvent.Snackbar("Playback history cleared"))
        }
    }

    // Settings updates
    fun setThemeMode(mode: UltraThemeMode) {
        viewModelScope.launch { settingsRepo.setThemeMode(mode) }
    }

    fun setCustomAccent(hex: Long) {
        viewModelScope.launch { settingsRepo.setCustomAccent(hex) }
    }

    fun setSort(field: SortField, ascending: Boolean) {
        viewModelScope.launch { settingsRepo.setSort(field, ascending) }
    }

    fun toggleViewMode() {
        val next = if (settings.value.viewMode == ViewMode.LIST) ViewMode.GRID else ViewMode.LIST
        viewModelScope.launch { settingsRepo.setViewMode(next) }
    }

    fun setAutoResume(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setAutoResume(enabled) }
    }

    fun setBackgroundAudio(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setBackgroundAudio(enabled) }
    }

    fun setDoubleTapSeekSeconds(seconds: Int) {
        viewModelScope.launch { settingsRepo.setDoubleTapSeekSeconds(seconds) }
    }

    fun removeFromHistory(mediaKey: String) {
        viewModelScope.launch {
            libraryRepo.removeHistoryItem(mediaKey)
            _events.tryEmit(UiEvent.Snackbar("Removed from history"))
        }
    }

    fun setDecoderMode(mode: com.example.player.DecoderMode) {
        viewModelScope.launch { settingsRepo.setDecoderMode(mode) }
    }

    fun setDefaultPlaybackSpeed(speed: Float) {
        viewModelScope.launch { settingsRepo.setDefaultSpeed(speed) }
    }

    fun setDefaultBrightness(value: Float) {
        viewModelScope.launch { settingsRepo.setDefaultBrightness(value) }
    }

    fun setDefaultVolume(value: Float) {
        viewModelScope.launch { settingsRepo.setDefaultVolume(value) }
    }

    fun setAutoPlayNext(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setAutoPlayNext(enabled) }
    }

    fun setKeepScreenOn(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setKeepScreenOn(enabled) }
    }

    fun setNotchMode(mode: NotchMode) {
        viewModelScope.launch { settingsRepo.setNotchMode(mode) }
    }

    fun setGesturesEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setGesturesEnabled(enabled) }
    }

    fun setGestureSensitivity(value: Float) {
        viewModelScope.launch { settingsRepo.setGestureSensitivity(value) }
    }

    fun updateSubtitleStyle(
        fontSizeSp: Float? = null,
        colorArgb: Long? = null,
        bgColorArgb: Long? = null,
        edgeType: Int? = null,
        bottomPadding: Float? = null,
        encoding: String? = null,
    ) {
        viewModelScope.launch {
            settingsRepo.updateSubtitleStyle(fontSizeSp, colorArgb, bgColorArgb, edgeType, bottomPadding, encoding)
        }
    }

    fun setFolderHidden(pathKey: String, hidden: Boolean) {
        viewModelScope.launch {
            settingsRepo.setFolderHidden(pathKey, hidden)
            _events.tryEmit(
                UiEvent.Snackbar(if (hidden) "Folder moved to Hidden" else "Folder restored"),
            )
        }
    }

    fun setVideoHidden(mediaKey: String, hidden: Boolean) {
        viewModelScope.launch {
            settingsRepo.setVideoHidden(mediaKey, hidden)
            _events.tryEmit(
                UiEvent.Snackbar(if (hidden) "Video moved to Hidden Vault" else "Video restored"),
            )
        }
    }

    fun setVideosHidden(mediaKeys: Collection<String>, hidden: Boolean) {
        if (mediaKeys.isEmpty()) return
        viewModelScope.launch {
            settingsRepo.setVideosHidden(mediaKeys, hidden)
            val msg = if (hidden) {
                if (mediaKeys.size == 1) "1 video moved to Hidden Vault"
                else "${mediaKeys.size} videos moved to Hidden Vault"
            } else {
                if (mediaKeys.size == 1) "1 video restored"
                else "${mediaKeys.size} videos restored"
            }
            _events.tryEmit(UiEvent.Snackbar(msg))
        }
    }

    fun setPrivatePin(rawPin: String) {
        viewModelScope.launch {
            settingsRepo.setPrivatePin(rawPin)
            _events.tryEmit(
                UiEvent.Snackbar(if (rawPin.isBlank()) "Private folder PIN removed" else "Private folder PIN saved"),
            )
        }
    }

    fun verifyPrivatePin(rawPin: String): Boolean {
        val currentHash = settings.value.privatePinHash
        if (currentHash.isBlank()) return true
        return SettingsRepository.hashPin(rawPin) == currentHash
    }

    fun setAudioFx(fx: AudioFxSettings) {
        LiveAudioFxBridge.update(fx)
        viewModelScope.launch { settingsRepo.setAudioFx(fx) }
    }

    fun setPlayerInterfaceStyle(style: PlayerInterfaceStyle) {
        viewModelScope.launch {
            settingsRepo.setPlayerInterfaceStyle(style)
            _events.tryEmit(UiEvent.Snackbar("Player UI: ${style.label}"))
        }
    }

    fun setCinematicTheme(theme: CinematicThemePreset) {
        viewModelScope.launch { settingsRepo.setCinematicTheme(theme) }
    }

    fun setCinematicShowLeftPanel(show: Boolean) {
        viewModelScope.launch { settingsRepo.setCinematicShowLeftPanel(show) }
    }

    fun setCinematicShowRightPanel(show: Boolean) {
        viewModelScope.launch { settingsRepo.setCinematicShowRightPanel(show) }
    }

    fun setCinematicShowSeekThumbnail(show: Boolean) {
        viewModelScope.launch { settingsRepo.setCinematicShowSeekThumbnail(show) }
    }

    fun setCinematicAutoLandscape(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setCinematicAutoLandscape(enabled) }
    }

    fun clearAppCache() {
        viewModelScope.launch {
            val cleared = runCatching {
                val bytes = context.cacheDir.walkBottomUp().filter { it.isFile }.sumOf { it.length() }
                context.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
                bytes
            }.getOrDefault(0L)
            val mb = cleared / (1024.0 * 1024.0)
            _events.tryEmit(UiEvent.Snackbar("Cleared ${"%.1f".format(mb)} MB of cache"))
        }
    }

    fun resetAllSettings() {
        LiveAudioFxBridge.update(AudioFxSettings())
        viewModelScope.launch {
            settingsRepo.resetAll()
            _events.tryEmit(UiEvent.Snackbar("All settings reset to defaults"))
        }
    }

    fun sortItems(items: List<MediaItemModel>, userSettings: UserSettings): List<MediaItemModel> {
        val sorted = when (userSettings.sortField) {
            SortField.NAME -> items.sortedBy { it.title.lowercase() }
            SortField.DATE -> items.sortedBy { it.dateModifiedSec }
            SortField.SIZE -> items.sortedBy { it.sizeBytes }
            SortField.DURATION -> items.sortedBy { it.durationMs }
        }
        return if (userSettings.sortAscending) sorted else sorted.reversed()
    }

    override fun onCleared() {
        observerJob?.cancel()
        audioController.release()
        super.onCleared()
    }
}
