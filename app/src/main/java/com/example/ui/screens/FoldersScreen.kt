package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import com.example.data.model.MediaFolder
import com.example.data.model.MediaItemModel
import com.example.data.model.MediaType
import com.example.data.model.PermissionStatus
import com.example.data.model.PlaylistWithItems
import com.example.ui.components.AudioTrackRow
import com.example.ui.components.CreateFolderNameDialog
import com.example.ui.components.EmptyStateView
import com.example.ui.components.FolderCard
import com.example.ui.components.PermissionGateCard
import com.example.ui.components.PinLockDialog
import com.example.ui.components.SelectionActionBar
import com.example.ui.components.StorageCard
import com.example.ui.components.VideoListRow
import com.example.ui.viewmodel.MediaUiState

@Composable
fun FoldersScreen(
    state: MediaUiState,
    playlists: List<PlaylistWithItems>,
    favoriteKeys: Set<String>,
    allMediaMap: Map<String, MediaItemModel>,
    currentAudioKey: String?,
    onRequestPermissions: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onPickSingleFile: () -> Unit,
    onRefreshScan: () -> Unit,
    onCreateFolderRequested: (String) -> Unit,
    onCreatePlaylist: () -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    onPlayVideo: (MediaItemModel, List<MediaItemModel>) -> Unit,
    onPlayAudio: (MediaItemModel, List<MediaItemModel>) -> Unit,
    onToggleSelect: (String) -> Unit,
    onSelectAll: (List<String>) -> Unit,
    onClearSelection: () -> Unit,
    onShareSelected: (List<MediaItemModel>) -> Unit,
    onCopySelected: (List<MediaItemModel>) -> Unit,
    onAddSelectedToPlaylist: (List<String>) -> Unit,
    onDeleteSelected: (List<MediaItemModel>) -> Unit,
    onOpenDetails: (MediaItemModel) -> Unit,
    sortItems: (List<MediaItemModel>) -> List<MediaItemModel> = { it },
    onOpenSortSheet: () -> Unit = {},
    hiddenFolders: Set<String> = emptySet(),
    hasPrivatePin: Boolean = false,
    onToggleHideFolder: (String, Boolean) -> Unit = { _, _ -> },
    onSetPin: (String) -> Unit = {},
    onVerifyPin: (String) -> Boolean = { true },
    modifier: Modifier = Modifier,
) {
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 3 })
    val scope = rememberCoroutineScope()
    val selectedSubTab = pagerState.currentPage // 0=Device Folders, 1=Playlists, 2=Hidden
    var openFolder by remember { mutableStateOf<MediaFolder?>(null) }
    var openPlaylist by remember { mutableStateOf<PlaylistWithItems?>(null) }
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var hiddenUnlocked by remember { mutableStateOf(false) }
    var showUnlockPinDialog by remember { mutableStateOf(false) }
    var showSetPinDialog by remember { mutableStateOf(false) }
    var pinError by remember { mutableStateOf<String?>(null) }

    // Guard Hidden tab against unauthorized swipe when a Private PIN is enabled.
    LaunchedEffect(pagerState.currentPage, hasPrivatePin, hiddenUnlocked) {
        if (pagerState.currentPage == 2 && hasPrivatePin && !hiddenUnlocked) {
            pagerState.scrollToPage(1)
            pinError = null
            showUnlockPinDialog = true
        }
    }

    val visibleVideoFolders = remember(state.videoFolders, hiddenFolders) {
        state.videoFolders.filterNot { hiddenFolders.contains(it.pathKey) }
    }
    val visibleAudioFolders = remember(state.audioFolders, hiddenFolders) {
        state.audioFolders.filterNot { hiddenFolders.contains(it.pathKey) }
    }
    val hiddenFolderList = remember(state.videoFolders, state.audioFolders, hiddenFolders) {
        (state.videoFolders + state.audioFolders).filter { hiddenFolders.contains(it.pathKey) }
    }

    BackHandler(enabled = openFolder != null || openPlaylist != null || state.isSelectionMode) {
        when {
            state.isSelectionMode -> onClearSelection()
            openFolder != null -> openFolder = null
            else -> openPlaylist = null
        }
    }

    val activeItems: List<MediaItemModel> = remember(openFolder, openPlaylist, allMediaMap, sortItems) {
        val raw = when {
            openFolder != null -> openFolder!!.items
            openPlaylist != null -> openPlaylist!!.mediaKeys.mapNotNull { allMediaMap[it] }
            else -> emptyList()
        }
        sortItems(raw)
    }
    val selectedModels = remember(state.selectedKeys, activeItems) {
        activeItems.filter { state.selectedKeys.contains(it.key) }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (openFolder != null || openPlaylist != null) {
                IconButton(
                    onClick = {
                        openFolder = null
                        openPlaylist = null
                    },
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = openFolder?.name ?: openPlaylist?.name ?: "Folders & Files",
                    style = MaterialTheme.typography.headlineSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = openFolder?.relativePath
                        ?: "${visibleVideoFolders.size} video • ${visibleAudioFolders.size} audio • ${playlists.size} playlist(s)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (openFolder != null) {
                val folder = openFolder!!
                val isHidden = hiddenFolders.contains(folder.pathKey)
                IconButton(
                    onClick = {
                        onToggleHideFolder(folder.pathKey, !isHidden)
                        openFolder = null
                    },
                    modifier = Modifier.testTag("folder_toggle_hide_btn"),
                ) {
                    Icon(
                        if (isHidden) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                        contentDescription = if (isHidden) "Unhide folder" else "Hide folder",
                    )
                }
            }
            if (openFolder != null || openPlaylist != null) {
                IconButton(onClick = onOpenSortSheet, modifier = Modifier.testTag("folders_sort_btn")) {
                    Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = "Sort items")
                }
            }
            IconButton(
                onClick = { showCreateFolderDialog = true },
                modifier = Modifier.testTag("create_folder_btn"),
            ) {
                Icon(Icons.Rounded.CreateNewFolder, contentDescription = "Create folder")
            }
            IconButton(onClick = onRefreshScan, modifier = Modifier.testTag("folders_refresh_btn")) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Refresh scan")
            }
        }

        if (state.isSelectionMode && activeItems.isNotEmpty()) {
            SelectionActionBar(
                count = selectedModels.size,
                onSelectAll = { onSelectAll(activeItems.map { it.key }) },
                onShare = { onShareSelected(selectedModels) },
                onCopyToFolder = { onCopySelected(selectedModels) },
                onAddToPlaylist = { onAddSelectedToPlaylist(selectedModels.map { it.key }) },
                onDelete = { onDeleteSelected(selectedModels) },
                onClear = onClearSelection,
            )
        }

        if (openFolder == null && openPlaylist == null) {
            SecondaryTabRow(selectedTabIndex = selectedSubTab) {
                Tab(
                    selected = selectedSubTab == 0,
                    onClick = { scope.launch { pagerState.animateScrollToPage(0) } },
                    text = { Text("Folders") },
                    modifier = Modifier.testTag("tab_device_folders"),
                )
                Tab(
                    selected = selectedSubTab == 1,
                    onClick = { scope.launch { pagerState.animateScrollToPage(1) } },
                    text = { Text("Playlists (${playlists.size})") },
                    modifier = Modifier.testTag("tab_playlists"),
                )
                Tab(
                    selected = selectedSubTab == 2,
                    onClick = {
                        if (hasPrivatePin && !hiddenUnlocked) {
                            pinError = null
                            showUnlockPinDialog = true
                        } else {
                            scope.launch { pagerState.animateScrollToPage(2) }
                        }
                    },
                    text = { Text("Hidden (${hiddenFolderList.size})") },
                    modifier = Modifier.testTag("tab_hidden_folders"),
                )
            }
        }

        if (openFolder != null || openPlaylist != null) {
            if (activeItems.isEmpty()) {
                EmptyStateView(
                    title = "Empty Collection",
                    subtitle = "No media items found here.",
                    onAction = onRefreshScan,
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(activeItems, key = { it.key }) { item ->
                        if (item.type == MediaType.VIDEO) {
                            VideoListRow(
                                item = item,
                                isFavorite = favoriteKeys.contains(item.key),
                                isSelected = state.selectedKeys.contains(item.key),
                                selectionMode = state.isSelectionMode,
                                onClick = {
                                    if (state.isSelectionMode) onToggleSelect(item.key)
                                    else onPlayVideo(item, activeItems.filter { it.type == MediaType.VIDEO })
                                },
                                onLongClick = { onToggleSelect(item.key) },
                                onMoreClick = { onOpenDetails(item) },
                            )
                        } else {
                            AudioTrackRow(
                                item = item,
                                isCurrentTrack = currentAudioKey == item.key,
                                isFavorite = favoriteKeys.contains(item.key),
                                isSelected = state.selectedKeys.contains(item.key),
                                onClick = {
                                    if (state.isSelectionMode) onToggleSelect(item.key)
                                    else onPlayAudio(item, activeItems.filter { it.type == MediaType.AUDIO })
                                },
                                onLongClick = { onToggleSelect(item.key) },
                                onMoreClick = { onOpenDetails(item) },
                            )
                        }
                    }
                }
            }
        } else {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("folders_horizontal_pager"),
            ) { page ->
                when (page) {
                    0 -> {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 128.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            item { StorageCard(stats = state.storageStats) }

                            if (state.permissionStatus == PermissionStatus.DENIED) {
                                item {
                                    PermissionGateCard(
                                        status = state.permissionStatus,
                                        onGrantClick = onRequestPermissions,
                                        onOpenSettingsClick = onOpenAppSettings,
                                        onPickFileClick = onPickSingleFile,
                                    )
                                }
                            }

                            if (visibleVideoFolders.isNotEmpty()) {
                                item {
                                    Text(
                                        "Video Folders (${visibleVideoFolders.size})",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                items(visibleVideoFolders, key = { it.pathKey }) { folder ->
                                    FolderCard(folder = folder, onClick = { openFolder = folder })
                                }
                            }

                            if (visibleAudioFolders.isNotEmpty()) {
                                item {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        "Audio Folders (${visibleAudioFolders.size})",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.secondary,
                                    )
                                }
                                items(visibleAudioFolders, key = { it.pathKey }) { folder ->
                                    FolderCard(folder = folder, onClick = { openFolder = folder })
                                }
                            }

                            if (state.permissionStatus != PermissionStatus.DENIED &&
                                visibleVideoFolders.isEmpty() && visibleAudioFolders.isEmpty()
                            ) {
                                item {
                                    EmptyStateView(
                                        title = "No Visible Folders",
                                        subtitle = "Add media to your device or restore folders from the Hidden tab.",
                                        onAction = onRefreshScan,
                                        secondaryLabel = "Open File",
                                        onSecondary = onPickSingleFile,
                                    )
                                }
                            }
                        }
                    }
                    2 -> {
                        // Hidden / Private Folders tab
                        LazyColumn(
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 128.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            item {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    AssistChip(
                                        onClick = { showSetPinDialog = true },
                                        label = { Text(if (hasPrivatePin) "Change / Remove PIN" else "Set Private PIN") },
                                        leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                        modifier = Modifier.testTag("hidden_set_pin_chip"),
                                    )
                                    if (hasPrivatePin && hiddenUnlocked) {
                                        AssistChip(
                                            onClick = {
                                                hiddenUnlocked = false
                                                scope.launch { pagerState.animateScrollToPage(0) }
                                            },
                                            label = { Text("Lock Now") },
                                        )
                                    }
                                }
                            }
                            if (hiddenFolderList.isEmpty()) {
                                item {
                                    EmptyStateView(
                                        title = "No Hidden Folders",
                                        subtitle = "Open any video or audio folder and tap the eye-off icon in the top bar to hide it here.",
                                        actionLabel = "Back to Folders",
                                        onAction = { scope.launch { pagerState.animateScrollToPage(0) } },
                                    )
                                }
                            } else {
                                items(hiddenFolderList, key = { it.pathKey }) { folder ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        FolderCard(
                                            folder = folder,
                                            onClick = { openFolder = folder },
                                            modifier = Modifier.weight(1f),
                                        )
                                        IconButton(
                                            onClick = { onToggleHideFolder(folder.pathKey, false) },
                                            modifier = Modifier.testTag("unhide_${folder.pathKey}"),
                                        ) {
                                            Icon(Icons.Rounded.Visibility, contentDescription = "Restore folder")
                                        }
                                    }
                                }
                            }
                        }
                    }
                    else -> {
                        // Playlists tab
                        LazyColumn(
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 128.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            item {
                                AssistChip(
                                    onClick = onCreatePlaylist,
                                    label = { Text("Create New Playlist") },
                                    leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                    modifier = Modifier.testTag("folders_create_playlist_chip"),
                                )
                            }
                            if (playlists.isEmpty()) {
                                item {
                                    EmptyStateView(
                                        title = "No Playlists Yet",
                                        subtitle = "Tap above or select any videos/songs to build your first offline playlist.",
                                        actionLabel = "Create Playlist",
                                        onAction = onCreatePlaylist,
                                    )
                                }
                            } else {
                                items(playlists, key = { it.id }) { p ->
                                    val count = p.mediaKeys.count { allMediaMap.containsKey(it) }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(MaterialTheme.colorScheme.surfaceContainer)
                                            .border(
                                                1.dp,
                                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                                                RoundedCornerShape(16.dp),
                                            )
                                            .clickable { openPlaylist = p }
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Rounded.PlaylistPlay,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(30.dp),
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(p.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(
                                                "$count item(s)",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        IconButton(
                                            onClick = { onDeletePlaylist(p.id) },
                                            modifier = Modifier.testTag("delete_playlist_${p.id}"),
                                        ) {
                                            Icon(Icons.Rounded.Delete, contentDescription = "Delete playlist", tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateFolderDialog) {
        CreateFolderNameDialog(
            onDismiss = { showCreateFolderDialog = false },
            onConfirm = { name ->
                showCreateFolderDialog = false
                onCreateFolderRequested(name)
            },
        )
    }

    if (showUnlockPinDialog) {
        PinLockDialog(
            title = "Unlock Hidden Folders",
            subtitle = "Enter your local PIN to view hidden folders.",
            confirmLabel = "Unlock",
            errorMessage = pinError,
            onConfirm = { entered ->
                if (onVerifyPin(entered)) {
                    hiddenUnlocked = true
                    showUnlockPinDialog = false
                    pinError = null
                    scope.launch { pagerState.animateScrollToPage(2) }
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
            subtitle = "Protects your Hidden Folders tab locally on this device.",
            confirmLabel = "Save PIN",
            onConfirm = { pin ->
                onSetPin(pin)
                showSetPinDialog = false
            },
            onRemovePin = if (hasPrivatePin) {
                {
                    onSetPin("")
                    hiddenUnlocked = false
                    showSetPinDialog = false
                }
            } else null,
            onDismiss = { showSetPinDialog = false },
        )
    }
}
