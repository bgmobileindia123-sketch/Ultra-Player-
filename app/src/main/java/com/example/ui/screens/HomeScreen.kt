package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.MediaItemModel
import com.example.data.model.MediaType
import com.example.data.model.PermissionStatus
import com.example.data.model.PlaybackHistoryItem
import com.example.data.model.PlaylistWithItems
import com.example.data.model.UltraAppTab
import com.example.ui.components.AudioTrackRow
import com.example.ui.components.FormatUtils
import com.example.ui.components.PermissionGateCard
import com.example.ui.components.StorageCard
import com.example.ui.components.VideoListRow
import com.example.ui.components.VideoThumbnail
import com.example.ui.viewmodel.MediaUiState

@Composable
fun HomeScreen(
    state: MediaUiState,
    favoriteKeys: Set<String>,
    historyItems: List<PlaybackHistoryItem>,
    playlists: List<PlaylistWithItems>,
    allMediaMap: Map<String, MediaItemModel>,
    currentAudioKey: String?,
    onRequestPermissions: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onPickSingleFile: () -> Unit,
    onRefreshScan: () -> Unit,
    onSearchChange: (String) -> Unit,
    onNavigateTab: (UltraAppTab) -> Unit,
    onPlayVideo: (MediaItemModel, List<MediaItemModel>) -> Unit,
    onPlayAudio: (MediaItemModel, List<MediaItemModel>) -> Unit,
    onOpenDetails: (MediaItemModel) -> Unit,
    onCreatePlaylist: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showFavoritesOnly by remember { mutableStateOf(false) }

    val query = state.searchQuery.trim().lowercase()
    val searchResults = remember(query, state.videos, state.audioTracks) {
        if (query.isEmpty()) emptyList()
        else (state.videos + state.audioTracks).filter {
            it.title.lowercase().contains(query) ||
                it.displayName.lowercase().contains(query) ||
                it.folderName.lowercase().contains(query) ||
                it.artist.lowercase().contains(query)
        }
    }

    val continueWatching = remember(historyItems, allMediaMap) {
        historyItems
            .filter { it.type == MediaType.VIDEO && it.progress > 0.01f && it.progress < 0.96f }
            .mapNotNull { h -> allMediaMap[h.mediaKey]?.let { it to h } }
            .take(10)
    }

    val recentlyPlayed = remember(historyItems, allMediaMap) {
        historyItems.mapNotNull { h -> allMediaMap[h.mediaKey]?.let { it to h } }.take(12)
    }

    val favoriteMedia = remember(favoriteKeys, allMediaMap) {
        favoriteKeys.mapNotNull { allMediaMap[it] }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Ultra Player Hero Banner
        item {
            HeroBannerCard(
                videoCount = state.videos.size,
                audioCount = state.audioTracks.size,
                folderCount = state.videoFolders.size + state.audioFolders.size,
                isScanning = state.isScanning,
                onRefreshClick = onRefreshScan,
                onOpenFileClick = onPickSingleFile,
            )
        }

        // Real Search Bar
        item {
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("Search videos, music, folders…") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (state.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Rounded.Clear, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_search_input"),
            )
        }

        // If searching, show unified instant results
        if (query.isNotEmpty()) {
            item {
                Text(
                    text = "Search Results (${searchResults.size})",
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            if (searchResults.isEmpty()) {
                item {
                    Text(
                        text = "No matching media files found for \"$query\".",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 12.dp),
                    )
                }
            } else {
                items(searchResults, key = { it.key }) { item ->
                    if (item.type == MediaType.VIDEO) {
                        VideoListRow(
                            item = item,
                            isFavorite = favoriteKeys.contains(item.key),
                            isSelected = false,
                            selectionMode = false,
                            onClick = { onPlayVideo(item, state.videos) },
                            onLongClick = { onOpenDetails(item) },
                            onMoreClick = { onOpenDetails(item) },
                        )
                    } else {
                        AudioTrackRow(
                            item = item,
                            isCurrentTrack = currentAudioKey == item.key,
                            isFavorite = favoriteKeys.contains(item.key),
                            isSelected = false,
                            onClick = { onPlayAudio(item, state.audioTracks) },
                            onLongClick = { onOpenDetails(item) },
                            onMoreClick = { onOpenDetails(item) },
                        )
                    }
                }
            }
            return@LazyColumn
        }

        // Permission banner when denied or partial
        if (state.permissionStatus != PermissionStatus.GRANTED) {
            item {
                PermissionGateCard(
                    status = state.permissionStatus,
                    onGrantClick = onRequestPermissions,
                    onOpenSettingsClick = onOpenAppSettings,
                    onPickFileClick = onPickSingleFile,
                )
            }
        }

        // Quick Category Grid (All Videos, All Music, Folders, Favorites)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    QuickCategoryTile(
                        icon = Icons.Rounded.VideoLibrary,
                        title = "All Videos",
                        subtitle = "${state.videos.size} files",
                        accent = MaterialTheme.colorScheme.primary,
                        onClick = { onNavigateTab(UltraAppTab.VIDEOS) },
                        modifier = Modifier.weight(1f).testTag("home_all_videos_tile"),
                    )
                    QuickCategoryTile(
                        icon = Icons.Rounded.LibraryMusic,
                        title = "All Music",
                        subtitle = "${state.audioTracks.size} tracks",
                        accent = MaterialTheme.colorScheme.secondary,
                        onClick = { onNavigateTab(UltraAppTab.MUSIC) },
                        modifier = Modifier.weight(1f).testTag("home_all_music_tile"),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    QuickCategoryTile(
                        icon = Icons.Rounded.Folder,
                        title = "Folders",
                        subtitle = "${state.videoFolders.size + state.audioFolders.size} folders",
                        accent = MaterialTheme.colorScheme.tertiary,
                        onClick = { onNavigateTab(UltraAppTab.FOLDERS) },
                        modifier = Modifier.weight(1f).testTag("home_folders_tile"),
                    )
                    QuickCategoryTile(
                        icon = Icons.Rounded.Favorite,
                        title = "Favorites",
                        subtitle = "${favoriteMedia.size} saved",
                        accent = MaterialTheme.colorScheme.error,
                        onClick = { showFavoritesOnly = !showFavoritesOnly },
                        modifier = Modifier.weight(1f).testTag("home_favorites_tile"),
                    )
                }
            }
        }

        // Expandable Favorites section when tapped
        if (showFavoritesOnly) {
            item {
                SectionHeader("Favorites", "${favoriteMedia.size} items") {
                    TextButton(onClick = { showFavoritesOnly = false }) { Text("Hide") }
                }
            }
            if (favoriteMedia.isEmpty()) {
                item {
                    Text(
                        text = "No favorites saved yet. Tap the menu on any video or song to favorite it.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                items(favoriteMedia, key = { "fav_${it.key}" }) { item ->
                    if (item.type == MediaType.VIDEO) {
                        VideoListRow(
                            item = item,
                            isFavorite = true,
                            isSelected = false,
                            selectionMode = false,
                            onClick = { onPlayVideo(item, state.videos) },
                            onLongClick = { onOpenDetails(item) },
                            onMoreClick = { onOpenDetails(item) },
                        )
                    } else {
                        AudioTrackRow(
                            item = item,
                            isCurrentTrack = currentAudioKey == item.key,
                            isFavorite = true,
                            isSelected = false,
                            onClick = { onPlayAudio(item, state.audioTracks) },
                            onLongClick = { onOpenDetails(item) },
                            onMoreClick = { onOpenDetails(item) },
                        )
                    }
                }
            }
        }

        // Continue Watching Carousel
        if (continueWatching.isNotEmpty()) {
            item {
                SectionHeader("Continue Watching", "${continueWatching.size} active")
            }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(continueWatching, key = { it.first.key }) { (video, history) ->
                        ContinueWatchingCard(
                            item = video,
                            progress = history.progress,
                            remainingMs = (video.durationMs - history.positionMs).coerceAtLeast(0L),
                            onClick = { onPlayVideo(video, state.videos) },
                        )
                    }
                }
            }
        }

        // Device Storage Info Card
        item {
            StorageCard(stats = state.storageStats)
        }

        // Playlists Section
        item {
            SectionHeader("Playlists", "${playlists.size} lists") {
                AssistChip(
                    onClick = onCreatePlaylist,
                    label = { Text("New") },
                    leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("home_new_playlist_chip"),
                )
            }
            if (playlists.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onCreatePlaylist),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.PlaylistPlay,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(26.dp),
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Create your first playlist", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Group offline videos and songs into custom lists.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(playlists, key = { it.id }) { p ->
                        val itemsInList = p.mediaKeys.mapNotNull { allMediaMap[it] }
                        Surface(
                            onClick = {
                                val first = itemsInList.firstOrNull()
                                if (first != null) {
                                    if (first.type == MediaType.VIDEO) {
                                        onPlayVideo(first, itemsInList.filter { it.type == MediaType.VIDEO })
                                    } else {
                                        onPlayAudio(first, itemsInList.filter { it.type == MediaType.AUDIO })
                                    }
                                } else {
                                    onNavigateTab(UltraAppTab.FOLDERS)
                                }
                            },
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.width(164.dp),
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.PlaylistPlay,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(28.dp),
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(p.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${itemsInList.size} item(s)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Recently Played
        if (recentlyPlayed.isNotEmpty()) {
            item {
                SectionHeader("Recently Played", "${recentlyPlayed.size} recent")
            }
            items(recentlyPlayed.take(6), key = { "recent_${it.first.key}" }) { (item, history) ->
                if (item.type == MediaType.VIDEO) {
                    VideoListRow(
                        item = item,
                        isFavorite = favoriteKeys.contains(item.key),
                        isSelected = false,
                        selectionMode = false,
                        progressFraction = history.progress,
                        onClick = { onPlayVideo(item, state.videos) },
                        onLongClick = { onOpenDetails(item) },
                        onMoreClick = { onOpenDetails(item) },
                    )
                } else {
                    AudioTrackRow(
                        item = item,
                        isCurrentTrack = currentAudioKey == item.key,
                        isFavorite = favoriteKeys.contains(item.key),
                        isSelected = false,
                        onClick = { onPlayAudio(item, state.audioTracks) },
                        onLongClick = { onOpenDetails(item) },
                        onMoreClick = { onOpenDetails(item) },
                    )
                }
            }
        }

        item { Spacer(modifier = Modifier.height(84.dp)) }
    }
}

@Composable
private fun HeroBannerCard(
    videoCount: Int,
    audioCount: Int,
    folderCount: Int,
    isScanning: Boolean,
    onRefreshClick: () -> Unit,
    onOpenFileClick: () -> Unit,
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_hero_stage_1798226301171)
    } else {
        null
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(168.dp)
            .clip(RoundedCornerShape(24.dp))
            .border(
                1.dp,
                MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                RoundedCornerShape(24.dp),
            ),
    ) {
        AsyncImage(
            model = R.drawable.img_hero_stage_1798226301171,
            contentDescription = "Ultra Player banner",
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color(0xE6090B12),
                            Color(0x99090B12),
                            Color(0x33090B12),
                        ),
                    ),
                ),
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(18.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF00E5FF)),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "OFFLINE MEDIA ENGINE",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF9DF0FF),
                        fontWeight = FontWeight.Bold,
                    )
                }
                IconButton(
                    onClick = onRefreshClick,
                    modifier = Modifier.testTag("hero_refresh_scan_btn"),
                ) {
                    if (isScanning) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = Color(0xFF00E5FF),
                        )
                    } else {
                        Icon(
                            Icons.Rounded.Refresh,
                            contentDescription = "Refresh Scan",
                            tint = Color.White,
                        )
                    }
                }
            }

            Column {
                Text(
                    text = "Ultra Player",
                    style = MaterialTheme.typography.displaySmall,
                    color = Color.White,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "$videoCount Videos • $audioCount Music • $folderCount Folders",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.85f),
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Tap to open any local file →",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFF00E5FF),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onOpenFileClick)
                        .padding(vertical = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun QuickCategoryTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.border(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
            RoundedCornerShape(18.dp),
        ),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
        }
    }
}

@Composable
private fun ContinueWatchingCard(
    item: MediaItemModel,
    progress: Float,
    remainingMs: Long,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(188.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(onClick = onClick)
            .padding(8.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(104.dp)
                .clip(RoundedCornerShape(12.dp)),
        ) {
            VideoThumbnail(
                item = item,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.58f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = "Resume", tint = Color.White, modifier = Modifier.size(22.dp))
            }
            LinearProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(3.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = Color.Black.copy(alpha = 0.45f),
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(item.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            text = "${FormatUtils.formatDuration(remainingMs)} left",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun SectionHeader(
    title: String,
    badge: String,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = badge,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        trailing?.invoke()
    }
}
