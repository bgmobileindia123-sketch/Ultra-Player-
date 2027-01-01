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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.example.data.model.MediaItemModel
import com.example.data.model.MediaType
import com.example.data.model.PlaybackHistoryItem
import com.example.data.model.PlaylistWithItems
import com.example.ui.components.AudioTrackRow
import com.example.ui.components.EmptyStateView
import com.example.ui.components.VideoListRow
import kotlinx.coroutines.launch

@Composable
fun PlaylistsScreen(
    playlists: List<PlaylistWithItems>,
    favoriteKeys: Set<String>,
    allMediaMap: Map<String, MediaItemModel>,
    historyMap: Map<String, PlaybackHistoryItem>,
    currentAudioKey: String?,
    hiddenVideos: Set<String> = emptySet(),
    hiddenFolders: Set<String> = emptySet(),
    onCreatePlaylist: () -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    onPlayVideo: (MediaItemModel, List<MediaItemModel>) -> Unit,
    onPlayAudio: (MediaItemModel, List<MediaItemModel>) -> Unit,
    onOpenDetails: (MediaItemModel) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Page 0 = Playlists, Page 1 = Favorites (includes favorite videos + audio)
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 2 })
    val scope = rememberCoroutineScope()
    var openPlaylist by remember { mutableStateOf<PlaylistWithItems?>(null) }

    BackHandler(enabled = openPlaylist != null) {
        openPlaylist = null
    }

    val visibleMap = remember(allMediaMap, hiddenVideos, hiddenFolders) {
        if (hiddenVideos.isEmpty() && hiddenFolders.isEmpty()) allMediaMap
        else allMediaMap.filterNot { (key, item) ->
            val vKey = "V:${item.relativePath.ifBlank { item.folderName }}"
            val aKey = "A:${item.relativePath.ifBlank { item.folderName }}"
            hiddenVideos.contains(key) || hiddenFolders.contains(vKey) || hiddenFolders.contains(aKey)
        }
    }

    val currentOpenPlaylist = remember(openPlaylist, playlists) {
        openPlaylist?.let { prev -> playlists.find { it.id == prev.id } }
    }

    val favoriteVideos = remember(visibleMap, favoriteKeys) {
        visibleMap.values.filter { it.type == MediaType.VIDEO && favoriteKeys.contains(it.key) }
    }
    val favoriteAudio = remember(visibleMap, favoriteKeys) {
        visibleMap.values.filter { it.type == MediaType.AUDIO && favoriteKeys.contains(it.key) }
    }
    val totalFavorites = favoriteVideos.size + favoriteAudio.size

    Column(modifier = modifier.fillMaxSize()) {
        // Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (currentOpenPlaylist != null) {
                IconButton(
                    onClick = { openPlaylist = null },
                    modifier = Modifier.testTag("playlist_back_btn"),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to playlists")
                }
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = if (currentOpenPlaylist == null) 4.dp else 0.dp),
            ) {
                Text(
                    text = currentOpenPlaylist?.name ?: "Playlists",
                    style = MaterialTheme.typography.headlineSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (currentOpenPlaylist != null) {
                        val c = currentOpenPlaylist.mediaKeys.count { visibleMap.containsKey(it) }
                        "$c item(s)"
                    } else {
                        "${playlists.size} playlist(s) • $totalFavorites favorite(s)"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (currentOpenPlaylist == null) {
                IconButton(
                    onClick = onCreatePlaylist,
                    modifier = Modifier.testTag("playlists_create_btn"),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Create playlist")
                }
            }
        }

        if (currentOpenPlaylist != null) {
            val playlistItems = remember(currentOpenPlaylist, visibleMap) {
                currentOpenPlaylist.mediaKeys.mapNotNull { visibleMap[it] }
            }
            if (playlistItems.isEmpty()) {
                EmptyStateView(
                    title = "Empty Playlist",
                    subtitle = "Open any video or song menu (⋮) and choose 'Add to Playlist' to fill it.",
                    actionLabel = "Back to Playlists",
                    onAction = { openPlaylist = null },
                    modifier = Modifier.weight(1f),
                )
            } else {
                val videoQueue = remember(playlistItems) { playlistItems.filter { it.type == MediaType.VIDEO } }
                val audioQueue = remember(playlistItems) { playlistItems.filter { it.type == MediaType.AUDIO } }
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 128.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    items(
                        items = playlistItems,
                        key = { it.key },
                        contentType = { it.type },
                    ) { item ->
                        if (item.type == MediaType.VIDEO) {
                            VideoListRow(
                                item = item,
                                isFavorite = favoriteKeys.contains(item.key),
                                isSelected = false,
                                selectionMode = false,
                                progressFraction = historyMap[item.key]?.progress,
                                isUnwatched = !historyMap.containsKey(item.key),
                                onClick = { onPlayVideo(item, videoQueue) },
                                onLongClick = {},
                                onMoreClick = { onOpenDetails(item) },
                            )
                        } else {
                            AudioTrackRow(
                                item = item,
                                isCurrentTrack = currentAudioKey == item.key,
                                isFavorite = favoriteKeys.contains(item.key),
                                isSelected = false,
                                onClick = { onPlayAudio(item, audioQueue) },
                                onLongClick = {},
                                onMoreClick = { onOpenDetails(item) },
                            )
                        }
                    }
                }
            }
        } else {
            SecondaryTabRow(selectedTabIndex = pagerState.currentPage) {
                Tab(
                    selected = pagerState.currentPage == 0,
                    onClick = { scope.launch { pagerState.animateScrollToPage(0) } },
                    text = { Text("Playlists (${playlists.size})", maxLines = 1) },
                    modifier = Modifier.testTag("tab_playlists_custom"),
                )
                Tab(
                    selected = pagerState.currentPage == 1,
                    onClick = { scope.launch { pagerState.animateScrollToPage(1) } },
                    text = { Text("Favorites ($totalFavorites)", maxLines = 1) },
                    modifier = Modifier.testTag("tab_playlists_favorites"),
                )
            }

            HorizontalPager(
                state = pagerState,
                beyondViewportPageCount = 0,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("playlists_horizontal_pager"),
            ) { page ->
                if (page == 0) {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 128.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        item {
                            // Built-in Favorites quick card right inside Playlists!
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f))
                                    .border(
                                        1.dp,
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                                        RoundedCornerShape(16.dp),
                                    )
                                    .clickable { scope.launch { pagerState.animateScrollToPage(1) } }
                                    .padding(horizontal = 14.dp, vertical = 14.dp)
                                    .testTag("playlists_favorites_card"),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    Icons.Rounded.Favorite,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(28.dp),
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Favorites", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "${favoriteVideos.size} video(s) • ${favoriteAudio.size} song(s)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }

                        item {
                            AssistChip(
                                onClick = onCreatePlaylist,
                                label = { Text("Create New Playlist") },
                                leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                modifier = Modifier.testTag("create_playlist_chip"),
                            )
                        }

                        if (playlists.isEmpty()) {
                            item {
                                EmptyStateView(
                                    title = "No Playlists Yet",
                                    subtitle = "Tap 'Create New Playlist' or add any video/song from its ⋮ menu.",
                                    actionLabel = "Create Playlist",
                                    onAction = onCreatePlaylist,
                                )
                            }
                        } else {
                            items(playlists, key = { it.id }) { p ->
                                val count = p.mediaKeys.count { visibleMap.containsKey(it) }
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
                                        .padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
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
                                        Text(
                                            p.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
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
                                        Icon(
                                            Icons.Rounded.Delete,
                                            contentDescription = "Delete playlist",
                                            tint = MaterialTheme.colorScheme.error,
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    if (favoriteVideos.isEmpty() && favoriteAudio.isEmpty()) {
                        EmptyStateView(
                            title = "No Favorites Yet",
                            subtitle = "Tap the ⋮ menu on any video or song and choose Favorite to save it here.",
                            actionLabel = "Back to Playlists",
                            onAction = { scope.launch { pagerState.animateScrollToPage(0) } },
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 128.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            if (favoriteVideos.isNotEmpty()) {
                                item {
                                    Text(
                                        "Favorite Videos (${favoriteVideos.size})",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                items(favoriteVideos, key = { it.key }) { video ->
                                    VideoListRow(
                                        item = video,
                                        isFavorite = true,
                                        isSelected = false,
                                        selectionMode = false,
                                        progressFraction = historyMap[video.key]?.progress,
                                        isUnwatched = !historyMap.containsKey(video.key),
                                        onClick = { onPlayVideo(video, favoriteVideos) },
                                        onLongClick = {},
                                        onMoreClick = { onOpenDetails(video) },
                                    )
                                }
                            }
                            if (favoriteAudio.isNotEmpty()) {
                                item {
                                    Text(
                                        "Favorite Songs (${favoriteAudio.size})",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.padding(top = if (favoriteVideos.isNotEmpty()) 8.dp else 0.dp),
                                    )
                                }
                                items(favoriteAudio, key = { it.key }) { track ->
                                    AudioTrackRow(
                                        item = track,
                                        isCurrentTrack = currentAudioKey == track.key,
                                        isFavorite = true,
                                        isSelected = false,
                                        onClick = { onPlayAudio(track, favoriteAudio) },
                                        onLongClick = {},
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
}
