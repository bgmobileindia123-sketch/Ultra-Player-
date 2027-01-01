package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SecondaryScrollableTabRow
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import com.example.data.model.AlbumGroup
import com.example.data.model.ArtistGroup
import com.example.data.model.GenreGroup
import com.example.data.model.MediaFolder
import com.example.data.model.MediaItemModel
import com.example.data.model.PermissionStatus
import com.example.ui.components.AudioTrackRow
import com.example.ui.components.EmptyStateView
import com.example.ui.components.FolderCard
import com.example.ui.components.FormatUtils
import com.example.ui.components.PermissionGateCard
import com.example.ui.components.SelectionActionBar
import com.example.ui.viewmodel.MediaUiState

@Composable
fun MusicScreen(
    state: MediaUiState,
    favoriteKeys: Set<String>,
    currentAudioKey: String?,
    sortItems: (List<MediaItemModel>) -> List<MediaItemModel>,
    onRequestPermissions: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onPickSingleFile: () -> Unit,
    onRefreshScan: () -> Unit,
    onOpenSortSheet: () -> Unit,
    onPlayAudio: (MediaItemModel, List<MediaItemModel>) -> Unit,
    onToggleSelect: (String) -> Unit,
    onSelectAll: (List<String>) -> Unit,
    onClearSelection: () -> Unit,
    onShareSelected: (List<MediaItemModel>) -> Unit,
    onAddSelectedToPlaylist: (List<String>) -> Unit,
    onDeleteSelected: (List<MediaItemModel>) -> Unit,
    onOpenDetails: (MediaItemModel) -> Unit,
    onHideFolder: (String) -> Unit = {},
    hiddenFolders: Set<String> = emptySet(),
    modifier: Modifier = Modifier,
) {
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 5 })
    val scope = rememberCoroutineScope()
    val selectedSubTab = pagerState.currentPage // 0=All, 1=Folders, 2=Albums, 3=Artists, 4=Genres
    var openFolder by remember { mutableStateOf<MediaFolder?>(null) }
    var menuFolder by remember { mutableStateOf<MediaFolder?>(null) }
    var openArtist by remember { mutableStateOf<ArtistGroup?>(null) }
    var openAlbum by remember { mutableStateOf<AlbumGroup?>(null) }
    var openGenre by remember { mutableStateOf<GenreGroup?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var searchExpanded by remember { mutableStateOf(false) }
    val searchFocusRequester = remember { FocusRequester() }

    LaunchedEffect(searchExpanded) {
        if (searchExpanded) {
            searchFocusRequester.requestFocus()
        }
    }

    val hasDrilldown = openFolder != null || openArtist != null || openAlbum != null || openGenre != null

    BackHandler(enabled = searchExpanded || hasDrilldown || state.isSelectionMode) {
        when {
            searchExpanded -> {
                searchExpanded = false
                searchQuery = ""
            }
            state.isSelectionMode -> onClearSelection()
            openFolder != null -> openFolder = null
            openArtist != null -> openArtist = null
            openAlbum != null -> openAlbum = null
            else -> openGenre = null
        }
    }

    val visibleAudio = remember(state.audioTracks, hiddenFolders) {
        if (hiddenFolders.isEmpty()) state.audioTracks
        else state.audioTracks.filterNot { item ->
            hiddenFolders.contains("A:${item.relativePath.ifBlank { item.folderName }}")
        }
    }

    val visibleFolders = remember(state.audioFolders, hiddenFolders) {
        if (hiddenFolders.isEmpty()) state.audioFolders
        else state.audioFolders.filterNot { hiddenFolders.contains(it.pathKey) }
    }

    val visibleAlbums = remember(state.albumGroups, visibleAudio, hiddenFolders) {
        if (hiddenFolders.isEmpty()) state.albumGroups
        else visibleAudio.groupBy { it.album }.entries
            .map { (album, items) -> AlbumGroup(album, items.firstOrNull()?.artist ?: "Unknown Artist", items) }
            .sortedBy { it.name.lowercase() }
    }

    val visibleArtists = remember(state.artistGroups, visibleAudio, hiddenFolders) {
        if (hiddenFolders.isEmpty()) state.artistGroups
        else visibleAudio.groupBy { it.artist }.entries
            .map { (artist, items) -> ArtistGroup(artist, items) }
            .sortedBy { it.name.lowercase() }
    }

    val visibleGenres = remember(state.genreGroups, visibleAudio, hiddenFolders) {
        if (hiddenFolders.isEmpty()) state.genreGroups
        else visibleAudio.groupBy { it.genre.ifBlank { "Unknown Genre" } }.entries
            .map { (genre, items) -> GenreGroup(genre, items) }
            .sortedBy { it.name.lowercase() }
    }

    val activeTracks = remember(openFolder, openArtist, openAlbum, openGenre, visibleAudio, searchQuery, sortItems) {
        val base = openFolder?.items ?: openArtist?.items ?: openAlbum?.items ?: openGenre?.items ?: visibleAudio
        val filtered = if (searchQuery.isBlank()) base else base.filter {
            it.title.contains(searchQuery, ignoreCase = true) ||
                it.artist.contains(searchQuery, ignoreCase = true) ||
                it.album.contains(searchQuery, ignoreCase = true) ||
                it.genre.contains(searchQuery, ignoreCase = true) ||
                it.folderName.contains(searchQuery, ignoreCase = true)
        }
        sortItems(filtered)
    }

    val filteredFolders = remember(visibleFolders, searchQuery) {
        if (searchQuery.isBlank()) visibleFolders
        else visibleFolders.filter { it.name.contains(searchQuery, ignoreCase = true) }
    }

    val filteredAlbums = remember(visibleAlbums, searchQuery) {
        if (searchQuery.isBlank()) visibleAlbums
        else visibleAlbums.filter {
            it.name.contains(searchQuery, ignoreCase = true) || it.artist.contains(searchQuery, ignoreCase = true)
        }
    }

    val filteredArtists = remember(visibleArtists, searchQuery) {
        if (searchQuery.isBlank()) visibleArtists
        else visibleArtists.filter { it.name.contains(searchQuery, ignoreCase = true) }
    }

    val filteredGenres = remember(visibleGenres, searchQuery) {
        if (searchQuery.isBlank()) visibleGenres
        else visibleGenres.filter { it.name.contains(searchQuery, ignoreCase = true) }
    }

    val selectedModels = remember(state.selectedKeys, activeTracks) {
        activeTracks.filter { state.selectedKeys.contains(it.key) }
    }

    Column(modifier = modifier.fillMaxSize()) {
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
                    modifier = Modifier.testTag("music_search_close_btn"),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Close search")
                }
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    singleLine = true,
                    placeholder = {
                        Text(
                            "Search songs, artists, albums…",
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
                        .testTag("music_search_input"),
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (hasDrilldown) {
                    IconButton(
                        onClick = {
                            openFolder = null
                            openArtist = null
                            openAlbum = null
                            openGenre = null
                        },
                        modifier = Modifier.testTag("music_back_btn"),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = openFolder?.name ?: openArtist?.name ?: openAlbum?.name ?: openGenre?.name ?: "Music",
                        style = MaterialTheme.typography.headlineSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${visibleAudio.size} track(s) • ${visibleFolders.size} folder(s)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = { searchExpanded = true },
                    modifier = Modifier.testTag("music_search_btn"),
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = "Search music")
                }
                IconButton(onClick = onOpenSortSheet, modifier = Modifier.testTag("music_sort_btn")) {
                    Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = "Sort audio")
                }
                IconButton(onClick = onRefreshScan, modifier = Modifier.testTag("music_refresh_btn")) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh scan")
                }
            }
        }

        if (state.isSelectionMode) {
            SelectionActionBar(
                count = selectedModels.size,
                onSelectAll = { onSelectAll(activeTracks.map { it.key }) },
                onShare = { onShareSelected(selectedModels) },
                onAddToPlaylist = { onAddSelectedToPlaylist(selectedModels.map { it.key }) },
                onDelete = { onDeleteSelected(selectedModels) },
                onClear = onClearSelection,
            )
        }

        if (!hasDrilldown) {
            SecondaryScrollableTabRow(selectedTabIndex = selectedSubTab, edgePadding = 12.dp) {
                Tab(
                    selected = selectedSubTab == 0,
                    onClick = { scope.launch { pagerState.animateScrollToPage(0) } },
                    text = { Text("All Audio") },
                    modifier = Modifier.testTag("tab_all_audio"),
                )
                Tab(
                    selected = selectedSubTab == 1,
                    onClick = { scope.launch { pagerState.animateScrollToPage(1) } },
                    text = { Text("Folders") },
                    modifier = Modifier.testTag("tab_audio_folders"),
                )
                Tab(
                    selected = selectedSubTab == 2,
                    onClick = { scope.launch { pagerState.animateScrollToPage(2) } },
                    text = { Text("Albums") },
                    modifier = Modifier.testTag("tab_audio_albums"),
                )
                Tab(
                    selected = selectedSubTab == 3,
                    onClick = { scope.launch { pagerState.animateScrollToPage(3) } },
                    text = { Text("Artists") },
                    modifier = Modifier.testTag("tab_audio_artists"),
                )
                Tab(
                    selected = selectedSubTab == 4,
                    onClick = { scope.launch { pagerState.animateScrollToPage(4) } },
                    text = { Text("Genres") },
                    modifier = Modifier.testTag("tab_audio_genres"),
                )
            }
        }


        if (state.permissionStatus == PermissionStatus.DENIED && state.audioTracks.isEmpty()) {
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
        } else if (hasDrilldown) {
            if (activeTracks.isEmpty()) {
                EmptyStateView(
                    title = "No Audio Files Found",
                    subtitle = "No audio files matched inside this collection.",
                    onAction = onRefreshScan,
                    secondaryLabel = "Open Audio File",
                    onSecondary = onPickSingleFile,
                    isAudio = true,
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 128.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Button(
                                onClick = { onPlayAudio(activeTracks.first(), activeTracks) },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("music_play_all_btn"),
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Play All")
                            }
                            OutlinedButton(
                                onClick = {
                                    val shuffled = activeTracks.shuffled()
                                    onPlayAudio(shuffled.first(), shuffled)
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("music_shuffle_btn"),
                            ) {
                                Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Shuffle")
                            }
                        }
                    }
                    items(
                        items = activeTracks,
                        key = { it.key },
                        contentType = { "audio_track" },
                    ) { track ->
                        AudioTrackRow(
                            item = track,
                            isCurrentTrack = currentAudioKey == track.key,
                            isFavorite = favoriteKeys.contains(track.key),
                            isSelected = state.selectedKeys.contains(track.key),
                            onClick = {
                                if (state.isSelectionMode) onToggleSelect(track.key)
                                else onPlayAudio(track, activeTracks)
                            },
                            onLongClick = { onToggleSelect(track.key) },
                            onMoreClick = { onOpenDetails(track) },
                        )
                    }
                }
            }
        } else {
            HorizontalPager(
                state = pagerState,
                beyondViewportPageCount = 0,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("music_horizontal_pager"),
            ) { page ->
                when (page) {
                    1 -> {
                        if (filteredFolders.isEmpty()) {
                            EmptyStateView(
                                title = "No Audio Folders Found",
                                subtitle = "No MP3, M4A, WAV, OGG, AAC, or FLAC folders detected.",
                                onAction = onRefreshScan,
                                secondaryLabel = "Open Audio File",
                                onSecondary = onPickSingleFile,
                                isAudio = true,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 128.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxSize(),
                            ) {
                                items(
                                    items = filteredFolders,
                                    key = { it.pathKey },
                                    contentType = { "audio_folder" },
                                ) { folder ->
                                    FolderCard(
                                        folder = folder,
                                        onClick = { openFolder = folder },
                                        onMoreClick = { menuFolder = folder },
                                    )
                                }
                            }
                        }
                    }
                    2 -> {
                        if (filteredAlbums.isEmpty()) {
                            EmptyStateView(
                                title = "No Albums Found",
                                subtitle = "Audio files grouped by album appear here after scanning.",
                                onAction = onRefreshScan,
                                isAudio = true,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 128.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxSize(),
                            ) {
                                items(
                                    items = filteredAlbums,
                                    key = { "${it.name}|${it.artist}" },
                                    contentType = { "audio_album" },
                                ) { album ->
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
                                            .clickable { openAlbum = album }
                                            .padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(46.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(MaterialTheme.colorScheme.primaryContainer),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(Icons.Rounded.Album, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(album.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(
                                                "${album.artist} • ${album.count} track(s)",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    3 -> {
                        if (filteredArtists.isEmpty()) {
                            EmptyStateView(
                                title = "No Artists Found",
                                subtitle = "Audio files grouped by artist will appear here after scanning.",
                                onAction = onRefreshScan,
                                isAudio = true,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 128.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxSize(),
                            ) {
                                items(
                                    items = filteredArtists,
                                    key = { it.name },
                                    contentType = { "audio_artist" },
                                ) { artist ->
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
                                            .clickable { openArtist = artist }
                                            .padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(46.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.secondaryContainer),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(Icons.Rounded.Person, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(artist.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(
                                                "${artist.count} track(s) • ${FormatUtils.formatDuration(artist.totalDurationMs)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    4 -> {
                        if (filteredGenres.isEmpty()) {
                            EmptyStateView(
                                title = "No Genres Found",
                                subtitle = "Audio files with genre metadata appear here after scanning.",
                                onAction = onRefreshScan,
                                isAudio = true,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 128.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxSize(),
                            ) {
                                items(
                                    items = filteredGenres,
                                    key = { it.name },
                                    contentType = { "audio_genre" },
                                ) { genre ->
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
                                            .clickable { openGenre = genre }
                                            .padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(46.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.tertiaryContainer),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(Icons.Rounded.Category, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(genre.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(
                                                "${genre.count} track(s)",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    else -> {
                        if (activeTracks.isEmpty()) {
                            EmptyStateView(
                                title = "No Audio Files Found",
                                subtitle = "All MP3, M4A, WAV, OGG, AAC, and FLAC files on your device appear here automatically.",
                                onAction = onRefreshScan,
                                secondaryLabel = "Open Audio File",
                                onSecondary = onPickSingleFile,
                                isAudio = true,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 128.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxSize(),
                            ) {
                                item {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Button(
                                            onClick = { onPlayAudio(activeTracks.first(), activeTracks) },
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.weight(1f).height(48.dp).testTag("music_play_all_btn"),
                                        ) {
                                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Play All")
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                val shuffled = activeTracks.shuffled()
                                                onPlayAudio(shuffled.first(), shuffled)
                                            },
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.weight(1f).height(48.dp).testTag("music_shuffle_btn"),
                                        ) {
                                            Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Shuffle")
                                        }
                                    }
                                }
                                items(
                                    items = activeTracks,
                                    key = { it.key },
                                    contentType = { "audio_track" },
                                ) { track ->
                                    AudioTrackRow(
                                        item = track,
                                        isCurrentTrack = currentAudioKey == track.key,
                                        isFavorite = favoriteKeys.contains(track.key),
                                        isSelected = state.selectedKeys.contains(track.key),
                                        onClick = {
                                            if (state.isSelectionMode) onToggleSelect(track.key)
                                            else onPlayAudio(track, activeTracks)
                                        },
                                        onLongClick = { onToggleSelect(track.key) },
                                        onMoreClick = { onOpenDetails(track) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    menuFolder?.let { folder ->
        FolderOptionsSheet(
            folder = folder,
            onDismiss = { menuFolder = null },
            onPlayAll = {
                folder.items.firstOrNull()?.let { onPlayAudio(it, folder.items) }
            },
            onAddToPlaylist = { onAddSelectedToPlaylist(folder.items.map { it.key }) },
            onHideFolder = { onHideFolder(folder.pathKey) },
            onShareFolder = { onShareSelected(folder.items) },
        )
    }
}
