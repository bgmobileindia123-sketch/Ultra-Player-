package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.AssistChip
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.MediaFolder
import com.example.data.model.MediaItemModel
import com.example.data.model.PermissionStatus
import com.example.data.model.PlaybackHistoryItem
import com.example.data.model.VideoFilter
import com.example.data.model.ViewMode
import com.example.data.prefs.UserSettings
import com.example.player.AudioFxSettings
import com.example.ui.components.EmptyStateView
import com.example.ui.components.EqualizerDialog
import com.example.ui.components.FolderCard
import com.example.ui.components.PermissionGateCard
import com.example.ui.components.PinLockDialog
import com.example.ui.components.SelectionActionBar
import com.example.ui.components.VideoGridCard
import com.example.ui.components.VideoListRow
import com.example.ui.theme.UltraThemeMode
import com.example.ui.viewmodel.MediaUiState
import kotlinx.coroutines.launch

@Composable
fun VideosScreen(
    state: MediaUiState,
    settings: UserSettings,
    favoriteKeys: Set<String>,
    historyMap: Map<String, PlaybackHistoryItem>,
    sortItems: (List<MediaItemModel>) -> List<MediaItemModel>,
    onRequestPermissions: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onPickSingleFile: () -> Unit,
    onRefreshScan: () -> Unit,
    onToggleViewMode: () -> Unit,
    onOpenSortSheet: () -> Unit,
    onPlayVideo: (MediaItemModel, List<MediaItemModel>) -> Unit,
    onToggleSelect: (String) -> Unit,
    onSelectAll: (List<String>) -> Unit,
    onClearSelection: () -> Unit,
    onShareSelected: (List<MediaItemModel>) -> Unit,
    onAddSelectedToPlaylist: (List<String>) -> Unit,
    onDeleteSelected: (List<MediaItemModel>) -> Unit,
    onOpenDetails: (MediaItemModel) -> Unit,
    onClearHistory: () -> Unit = {},
    onHideFolder: (String) -> Unit = {},
    hiddenFolders: Set<String> = emptySet(),
    hiddenVideos: Set<String> = emptySet(),
    hasPrivatePin: Boolean = false,
    onHideVideos: (Collection<String>) -> Unit = {},
    onUnhideVideo: (String) -> Unit = {},
    onUnhideFolder: (String) -> Unit = {},
    onSetPin: (String) -> Unit = {},
    onVerifyPin: (String) -> Boolean = { true },
    onSelectTheme: (UltraThemeMode) -> Unit = {},
    onSelectAccent: (Long) -> Unit = {},
    onAudioFxChange: (AudioFxSettings) -> Unit = {},
    onRequestWidget: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    // 0 = Video Folders (default), 1 = All Videos, 2 = History (Favorites moved into Playlists tab)
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 3 })
    val scope = rememberCoroutineScope()
    val selectedSubTab = pagerState.currentPage
    var selectedFilter by remember { mutableStateOf(VideoFilter.ALL) }
    var openFolder by remember { mutableStateOf<MediaFolder?>(null) }
    var menuFolder by remember { mutableStateOf<MediaFolder?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var searchExpanded by remember { mutableStateOf(false) }
    val searchFocusRequester = remember { FocusRequester() }

    LaunchedEffect(searchExpanded) {
        if (searchExpanded) {
            searchFocusRequester.requestFocus()
        }
    }

    var showOverflowMenu by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }
    var showEqDialog by remember { mutableStateOf(false) }

    var showPrivateVault by remember { mutableStateOf(false) }
    var vaultUnlocked by remember { mutableStateOf(false) }
    var showUnlockPinDialog by remember { mutableStateOf(false) }
    var showSetPinDialog by remember { mutableStateOf(false) }
    var pinError by remember { mutableStateOf<String?>(null) }

    BackHandler(enabled = !showPrivateVault && (searchExpanded || openFolder != null || state.isSelectionMode)) {
        when {
            searchExpanded -> {
                searchExpanded = false
                searchQuery = ""
            }
            state.isSelectionMode -> onClearSelection()
            else -> openFolder = null
        }
    }

    val visibleVideos = remember(state.videos, hiddenFolders, hiddenVideos) {
        if (hiddenFolders.isEmpty() && hiddenVideos.isEmpty()) state.videos
        else state.videos.filterNot { item ->
            val pathKey = "V:${item.relativePath.ifBlank { item.folderName }}"
            hiddenFolders.contains(pathKey) || hiddenVideos.contains(item.key)
        }
    }

    val visibleFolders = remember(state.videoFolders, hiddenFolders, hiddenVideos) {
        if (hiddenFolders.isEmpty() && hiddenVideos.isEmpty()) state.videoFolders
        else state.videoFolders.mapNotNull { folder ->
            if (hiddenFolders.contains(folder.pathKey)) null
            else {
                val filteredItems = if (hiddenVideos.isEmpty()) folder.items
                else folder.items.filterNot { hiddenVideos.contains(it.key) }
                if (filteredItems.isEmpty()) null else folder.copy(items = filteredItems)
            }
        }
    }

    val hiddenVideoItems = remember(state.videos, hiddenVideos) {
        if (hiddenVideos.isEmpty()) emptyList()
        else state.videos.filter { hiddenVideos.contains(it.key) }
    }

    val hiddenVideoFolders = remember(state.videoFolders, hiddenFolders) {
        if (hiddenFolders.isEmpty()) emptyList()
        else state.videoFolders.filter { hiddenFolders.contains(it.pathKey) }
    }

    val availableToHide = remember(state.videos, hiddenVideos) {
        if (hiddenVideos.isEmpty()) state.videos
        else state.videos.filterNot { hiddenVideos.contains(it.key) }
    }

    val currentOpenFolder = remember(openFolder, visibleFolders) {
        openFolder?.let { prev -> visibleFolders.find { it.pathKey == prev.pathKey } }
    }

    val historyDep = if (selectedFilter == VideoFilter.RECENTLY_PLAYED || selectedFilter == VideoFilter.CONTINUE_WATCHING) {
        historyMap
    } else {
        Unit
    }
    val favoriteDep = if (selectedFilter == VideoFilter.FAVORITES) favoriteKeys else Unit

    val activeSource = remember(currentOpenFolder, visibleVideos, searchQuery, selectedFilter, favoriteDep, historyDep, sortItems) {
        val base = currentOpenFolder?.items ?: visibleVideos
        val nowSec = System.currentTimeMillis() / 1000L
        val byFilter = when (selectedFilter) {
            VideoFilter.ALL -> base
            VideoFilter.RECENTLY_ADDED -> base.filter { nowSec - it.dateAddedSec <= 7L * 24L * 3600L }
            VideoFilter.RECENTLY_PLAYED -> base.filter { historyMap.containsKey(it.key) }
                .sortedByDescending { historyMap[it.key]?.lastPlayedAt ?: 0L }
            VideoFilter.CONTINUE_WATCHING -> base.filter {
                val p = historyMap[it.key]?.progress ?: 0f
                p > 0.02f && p < 0.96f
            }
            VideoFilter.LARGE_FILES -> base.filter { it.sizeBytes >= 50L * 1024L * 1024L }
            VideoFilter.SHORT_VIDEOS -> base.filter { it.durationMs in 1L..60_000L }
            VideoFilter.FAVORITES -> base.filter { favoriteKeys.contains(it.key) }
        }
        val filtered = if (searchQuery.isBlank()) byFilter else byFilter.filter {
            it.title.contains(searchQuery, ignoreCase = true) ||
                it.folderName.contains(searchQuery, ignoreCase = true) ||
                it.displayName.contains(searchQuery, ignoreCase = true)
        }
        if (selectedFilter == VideoFilter.RECENTLY_PLAYED) filtered else sortItems(filtered)
    }

    val filteredFolders = remember(visibleFolders, searchQuery) {
        if (searchQuery.isBlank()) visibleFolders
        else visibleFolders.filter {
            it.name.contains(searchQuery, ignoreCase = true) ||
                it.relativePath.contains(searchQuery, ignoreCase = true)
        }
    }

    val folderNewCounts = remember(filteredFolders, historyMap) {
        HashMap<String, Int>(filteredFolders.size).apply {
            for (folder in filteredFolders) {
                put(folder.pathKey, folder.items.count { !historyMap.containsKey(it.key) })
            }
        }
    }

    val historyVideos = remember(visibleVideos, historyMap, searchQuery) {
        val played = visibleVideos.filter { historyMap.containsKey(it.key) }
            .sortedByDescending { historyMap[it.key]?.lastPlayedAt ?: 0L }
        if (searchQuery.isBlank()) played else played.filter {
            it.title.contains(searchQuery, ignoreCase = true) ||
                it.folderName.contains(searchQuery, ignoreCase = true)
        }
    }

    val selectedModels = remember(state.selectedKeys, activeSource, historyVideos, selectedSubTab, currentOpenFolder) {
        val pool = when {
            currentOpenFolder != null -> activeSource
            selectedSubTab == 2 -> historyVideos
            else -> activeSource
        }
        pool.filter { state.selectedKeys.contains(it.key) }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header Bar — Refresh & Lock moved inside top-right 3-dot menu, Search icon expands inline
            if (searchExpanded) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = {
                            searchExpanded = false
                            searchQuery = ""
                        },
                        modifier = Modifier.testTag("videos_search_close_btn"),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Close search",
                        )
                    }
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        placeholder = {
                            Text(
                                when {
                                    currentOpenFolder != null -> "Search in ${currentOpenFolder.name}…"
                                    selectedSubTab == 0 -> "Search video folders…"
                                    selectedSubTab == 2 -> "Search watch history…"
                                    else -> "Search videos…"
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Rounded.Clear, contentDescription = "Clear search")
                                }
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 4.dp)
                            .focusRequester(searchFocusRequester)
                            .testTag("videos_search_input"),
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (currentOpenFolder != null) {
                        IconButton(onClick = { openFolder = null }, modifier = Modifier.testTag("video_folder_back")) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to folders")
                        }
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = if (currentOpenFolder == null) 4.dp else 0.dp),
                    ) {
                        Text(
                            text = currentOpenFolder?.name ?: "Videos",
                            style = MaterialTheme.typography.headlineSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = currentOpenFolder?.relativePath
                                ?: "${visibleFolders.size} folder(s) • ${visibleVideos.size} video(s)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(
                        onClick = { searchExpanded = true },
                        modifier = Modifier.testTag("videos_search_btn"),
                    ) {
                        Icon(Icons.Rounded.Search, contentDescription = "Search videos")
                    }
                    IconButton(onClick = onOpenSortSheet, modifier = Modifier.testTag("videos_sort_btn")) {
                        Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = "Sort videos")
                    }
                    IconButton(onClick = onToggleViewMode, modifier = Modifier.testTag("videos_view_mode_btn")) {
                        Icon(
                            if (settings.viewMode == ViewMode.LIST) Icons.Rounded.GridView else Icons.AutoMirrored.Rounded.ViewList,
                            contentDescription = "Toggle grid or list view",
                        )
                    }
                    Box {
                        IconButton(
                            onClick = { showOverflowMenu = true },
                            modifier = Modifier.testTag("videos_top_more_btn"),
                        ) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = "More options")
                        }
                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text("Refresh") },
                                leadingIcon = { Icon(Icons.Rounded.Refresh, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    onRefreshScan()
                                },
                                modifier = Modifier.testTag("menu_videos_refresh"),
                            )
                            DropdownMenuItem(
                                text = { Text("Select") },
                                leadingIcon = { Icon(Icons.Rounded.CheckBox, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    val pool = when {
                                        currentOpenFolder != null -> activeSource
                                        selectedSubTab == 2 -> historyVideos
                                        else -> {
                                            if (selectedSubTab == 0) {
                                                scope.launch { pagerState.animateScrollToPage(1) }
                                            }
                                            activeSource
                                        }
                                    }
                                    pool.firstOrNull()?.let { onToggleSelect(it.key) }
                                },
                                modifier = Modifier.testTag("menu_videos_select"),
                            )
                            DropdownMenuItem(
                                text = { Text("Theme") },
                                leadingIcon = { Icon(Icons.Rounded.Palette, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    showThemeDialog = true
                                },
                                modifier = Modifier.testTag("menu_videos_theme"),
                            )
                            DropdownMenuItem(
                                text = { Text("Widget") },
                                leadingIcon = { Icon(Icons.Rounded.Widgets, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    onRequestWidget()
                                },
                                modifier = Modifier.testTag("menu_videos_widget"),
                            )
                            DropdownMenuItem(
                                text = { Text("Equalizer") },
                                leadingIcon = { Icon(Icons.Rounded.GraphicEq, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    showEqDialog = true
                                },
                                modifier = Modifier.testTag("menu_videos_equalizer"),
                            )
                            DropdownMenuItem(
                                text = { Text("Hidden Videos (Lock)") },
                                leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    if (hasPrivatePin && !vaultUnlocked) {
                                        pinError = null
                                        showUnlockPinDialog = true
                                    } else {
                                        showPrivateVault = true
                                    }
                                },
                                modifier = Modifier.testTag("menu_videos_lock"),
                            )
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text("Settings") },
                                leadingIcon = { Icon(Icons.Rounded.Settings, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    onOpenSettings()
                                },
                                modifier = Modifier.testTag("menu_videos_settings"),
                            )
                        }
                    }
                }
            }

            if (state.isSelectionMode) {
                val selectAllKeys = when {
                    currentOpenFolder != null -> activeSource
                    selectedSubTab == 2 -> historyVideos
                    else -> activeSource
                }.map { it.key }
                SelectionActionBar(
                    count = selectedModels.size,
                    onSelectAll = { onSelectAll(selectAllKeys) },
                    onShare = { onShareSelected(selectedModels) },
                    onAddToPlaylist = { onAddSelectedToPlaylist(selectedModels.map { it.key }) },
                    onDelete = { onDeleteSelected(selectedModels) },
                    onClear = onClearSelection,
                )
            }

            // Tabs: Video Folders | All Videos | History
            if (currentOpenFolder == null) {
                SecondaryTabRow(selectedTabIndex = selectedSubTab) {
                    Tab(
                        selected = selectedSubTab == 0,
                        onClick = { scope.launch { pagerState.animateScrollToPage(0) } },
                        text = { Text("Folders (${visibleFolders.size})", maxLines = 1) },
                        modifier = Modifier.testTag("tab_video_folders"),
                    )
                    Tab(
                        selected = selectedSubTab == 1,
                        onClick = { scope.launch { pagerState.animateScrollToPage(1) } },
                        text = { Text("All Videos (${visibleVideos.size})", maxLines = 1) },
                        modifier = Modifier.testTag("tab_all_videos"),
                    )
                    Tab(
                        selected = selectedSubTab == 2,
                        onClick = { scope.launch { pagerState.animateScrollToPage(2) } },
                        text = { Text("History (${historyVideos.size})", maxLines = 1) },
                        modifier = Modifier.testTag("tab_video_history"),
                    )
                }
            }

            // Filter chips on All Videos tab
            if (currentOpenFolder == null && selectedSubTab == 1) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 8.dp, bottom = 8.dp),
                ) {
                    items(VideoFilter.entries) { filter ->
                        FilterChip(
                            selected = selectedFilter == filter,
                            onClick = { selectedFilter = filter },
                            label = { Text(filter.label) },
                            modifier = Modifier.testTag("video_filter_${filter.name.lowercase()}"),
                        )
                    }
                }
            }

            if (state.permissionStatus == PermissionStatus.DENIED && state.videos.isEmpty()) {
                LazyColumn(contentPadding = PaddingValues(16.dp)) {
                    item {
                        PermissionGateCard(
                            status = state.permissionStatus,
                            onGrantClick = onRequestPermissions,
                            onOpenSettingsClick = onOpenAppSettings,
                            onPickFileClick = onPickSingleFile,
                        )
                    }
                }
            } else if (currentOpenFolder != null) {
                VideoItemsCollection(
                    items = activeSource,
                    viewMode = settings.viewMode,
                    favoriteKeys = favoriteKeys,
                    historyMap = historyMap,
                    selectedKeys = state.selectedKeys,
                    selectionMode = state.isSelectionMode,
                    emptyTitle = "No Videos Found",
                    emptySubtitle = "No visible videos found inside this folder.",
                    onRefreshScan = onRefreshScan,
                    onPickSingleFile = onPickSingleFile,
                    onPlayVideo = onPlayVideo,
                    onToggleSelect = onToggleSelect,
                    onOpenDetails = onOpenDetails,
                    modifier = Modifier.weight(1f),
                )
            } else {
                HorizontalPager(
                    state = pagerState,
                    beyondViewportPageCount = 0,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("videos_horizontal_pager"),
                ) { page ->
                    when (page) {
                        0 -> {
                            if (filteredFolders.isEmpty()) {
                                EmptyStateView(
                                    title = "No Video Folders Found",
                                    subtitle = "No video folders were detected in MediaStore. Tap the ⋮ menu and choose Refresh.",
                                    onAction = onRefreshScan,
                                    secondaryLabel = "Open Video File",
                                    onSecondary = onPickSingleFile,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                LazyColumn(
                                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 112.dp, top = 4.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxSize(),
                                ) {
                                    items(
                                        items = filteredFolders,
                                        key = { it.pathKey },
                                        contentType = { "video_folder" },
                                    ) { folder ->
                                        val newCount = folderNewCounts[folder.pathKey] ?: 0
                                        FolderCard(
                                            folder = folder,
                                            newCount = newCount,
                                            onClick = { openFolder = folder },
                                            onMoreClick = { menuFolder = folder },
                                        )
                                    }
                                }
                            }
                        }
                        1 -> {
                            VideoItemsCollection(
                                items = activeSource,
                                viewMode = settings.viewMode,
                                favoriteKeys = favoriteKeys,
                                historyMap = historyMap,
                                selectedKeys = state.selectedKeys,
                                selectionMode = state.isSelectionMode,
                                emptyTitle = "No Videos Found",
                                emptySubtitle = "Videos stored in Camera, Movies, Download, WhatsApp, and SD card appear here automatically after scanning.",
                                onRefreshScan = onRefreshScan,
                                onPickSingleFile = onPickSingleFile,
                                onPlayVideo = onPlayVideo,
                                onToggleSelect = onToggleSelect,
                                onOpenDetails = onOpenDetails,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        else -> {
                            if (historyVideos.isEmpty()) {
                                EmptyStateView(
                                    title = "No Watch History",
                                    subtitle = "Videos you play will appear here so you can easily resume where you left off.",
                                    actionLabel = "Browse Folders",
                                    onAction = { scope.launch { pagerState.animateScrollToPage(0) } },
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                Column(modifier = Modifier.fillMaxSize()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 2.dp),
                                        horizontalArrangement = Arrangement.End,
                                    ) {
                                        AssistChip(
                                            onClick = onClearHistory,
                                            label = { Text("Clear History") },
                                            leadingIcon = {
                                                Icon(
                                                    Icons.Rounded.DeleteSweep,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            },
                                            modifier = Modifier.testTag("video_clear_history_btn"),
                                        )
                                    }
                                    VideoItemsCollection(
                                        items = historyVideos,
                                        viewMode = settings.viewMode,
                                        favoriteKeys = favoriteKeys,
                                        historyMap = historyMap,
                                        selectedKeys = state.selectedKeys,
                                        selectionMode = state.isSelectionMode,
                                        emptyTitle = "No Watch History",
                                        emptySubtitle = "",
                                        onRefreshScan = onRefreshScan,
                                        onPickSingleFile = onPickSingleFile,
                                        onPlayVideo = onPlayVideo,
                                        onToggleSelect = onToggleSelect,
                                        onOpenDetails = onOpenDetails,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Full-screen Private / Hidden Videos Lock Vault Overlay
        if (showPrivateVault) {
            PrivateVideosVaultOverlay(
                hiddenVideoItems = hiddenVideoItems,
                hiddenVideoFolders = hiddenVideoFolders,
                availableVideosToHide = availableToHide,
                hasPrivatePin = hasPrivatePin,
                favoriteKeys = favoriteKeys,
                onPlayVideo = { video, queue -> onPlayVideo(video, queue) },
                onHideVideos = onHideVideos,
                onUnhideVideo = onUnhideVideo,
                onUnhideFolder = onUnhideFolder,
                onOpenSetPin = { showSetPinDialog = true },
                onLockNow = {
                    vaultUnlocked = false
                    showPrivateVault = false
                },
                onClose = { showPrivateVault = false },
                onOpenDetails = onOpenDetails,
            )
        }
    }

    menuFolder?.let { folder ->
        FolderOptionsSheet(
            folder = folder,
            newCount = folder.items.count { !historyMap.containsKey(it.key) },
            onDismiss = { menuFolder = null },
            onPlayAll = {
                folder.items.firstOrNull()?.let { onPlayVideo(it, folder.items) }
            },
            onAddToPlaylist = { onAddSelectedToPlaylist(folder.items.map { it.key }) },
            onHideFolder = { onHideFolder(folder.pathKey) },
            onShareFolder = { onShareSelected(folder.items) },
        )
    }

    if (showThemeDialog) {
        QuickThemeDialog(
            currentTheme = settings.themeMode,
            currentAccentHex = settings.customAccentHex,
            onSelectTheme = onSelectTheme,
            onSelectAccent = onSelectAccent,
            onDismiss = { showThemeDialog = false },
        )
    }

    if (showEqDialog) {
        EqualizerDialog(
            settings = settings.audioFx,
            onChange = onAudioFxChange,
            onDismiss = { showEqDialog = false },
        )
    }

    if (showUnlockPinDialog) {
        PinLockDialog(
            title = "Unlock Hidden Videos",
            subtitle = "Enter your local PIN to open your private video vault.",
            confirmLabel = "Unlock",
            errorMessage = pinError,
            onConfirm = { entered ->
                if (onVerifyPin(entered)) {
                    vaultUnlocked = true
                    showUnlockPinDialog = false
                    pinError = null
                    showPrivateVault = true
                } else {
                    pinError = "Incorrect PIN. Try again."
                }
            },
            onDismiss = { showUnlockPinDialog = false },
        )
    }

    if (showSetPinDialog) {
        PinLockDialog(
            title = if (hasPrivatePin) "Update Private PIN" else "Set Private PIN",
            subtitle = "Protects your Hidden Videos vault locally on this device.",
            confirmLabel = "Save PIN",
            onConfirm = { pin ->
                onSetPin(pin)
                vaultUnlocked = true
                showSetPinDialog = false
            },
            onRemovePin = if (hasPrivatePin) {
                {
                    onSetPin("")
                    vaultUnlocked = false
                    showSetPinDialog = false
                }
            } else null,
            onDismiss = { showSetPinDialog = false },
        )
    }
}

@Composable
private fun VideoItemsCollection(
    items: List<MediaItemModel>,
    viewMode: ViewMode,
    favoriteKeys: Set<String>,
    historyMap: Map<String, PlaybackHistoryItem>,
    selectedKeys: Set<String>,
    selectionMode: Boolean,
    emptyTitle: String,
    emptySubtitle: String,
    onRefreshScan: () -> Unit,
    onPickSingleFile: () -> Unit,
    onPlayVideo: (MediaItemModel, List<MediaItemModel>) -> Unit,
    onToggleSelect: (String) -> Unit,
    onOpenDetails: (MediaItemModel) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) {
        EmptyStateView(
            title = emptyTitle,
            subtitle = emptySubtitle,
            onAction = onRefreshScan,
            secondaryLabel = "Open Video File",
            onSecondary = onPickSingleFile,
            modifier = modifier.fillMaxSize(),
        )
    } else if (viewMode == ViewMode.GRID) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 164.dp),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 112.dp, top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = modifier.fillMaxSize(),
        ) {
            items(
                items = items,
                key = { it.key },
                contentType = { "video_grid" },
            ) { video ->
                VideoGridCard(
                    item = video,
                    isSelected = selectedKeys.contains(video.key),
                    isUnwatched = !historyMap.containsKey(video.key),
                    onClick = {
                        if (selectionMode) onToggleSelect(video.key)
                        else onPlayVideo(video, items)
                    },
                    onLongClick = { onToggleSelect(video.key) },
                    onMoreClick = { onOpenDetails(video) },
                )
            }
        }
    } else {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 112.dp, top = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = modifier.fillMaxSize(),
        ) {
            items(
                items = items,
                key = { it.key },
                contentType = { "video_row" },
            ) { video ->
                VideoListRow(
                    item = video,
                    isFavorite = favoriteKeys.contains(video.key),
                    isSelected = selectedKeys.contains(video.key),
                    selectionMode = selectionMode,
                    progressFraction = historyMap[video.key]?.progress,
                    isUnwatched = !historyMap.containsKey(video.key),
                    onClick = {
                        if (selectionMode) onToggleSelect(video.key)
                        else onPlayVideo(video, items)
                    },
                    onLongClick = { onToggleSelect(video.key) },
                    onMoreClick = { onOpenDetails(video) },
                )
            }
        }
    }
}
