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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.MediaFolder
import com.example.data.model.MediaItemModel
import com.example.ui.components.EmptyStateView
import com.example.ui.components.FolderCard
import com.example.ui.components.FormatUtils
import com.example.ui.components.VideoListRow
import com.example.ui.components.VideoThumbnail

@Composable
fun PrivateVideosVaultOverlay(
    hiddenVideoItems: List<MediaItemModel>,
    hiddenVideoFolders: List<MediaFolder>,
    availableVideosToHide: List<MediaItemModel>,
    hasPrivatePin: Boolean,
    favoriteKeys: Set<String>,
    onPlayVideo: (MediaItemModel, List<MediaItemModel>) -> Unit,
    onHideVideos: (Collection<String>) -> Unit,
    onUnhideVideo: (String) -> Unit,
    onUnhideFolder: (String) -> Unit,
    onOpenSetPin: () -> Unit,
    onLockNow: () -> Unit,
    onClose: () -> Unit,
    onOpenDetails: (MediaItemModel) -> Unit,
) {
    var pickingToHide by remember { mutableStateOf(false) }
    var pickedKeys by remember { mutableStateOf<Set<String>>(emptySet()) }

    BackHandler {
        if (pickingToHide) {
            pickingToHide = false
            pickedKeys = emptySet()
        } else {
            onClose()
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier
            .fillMaxSize()
            // Consume all unhandled pointer events so nothing behind the vault can be tapped or swiped.
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        event.changes.forEach { it.consume() }
                    }
                }
            },
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = {
                        if (pickingToHide) {
                            pickingToHide = false
                            pickedKeys = emptySet()
                        } else {
                            onClose()
                        }
                    },
                    modifier = Modifier.testTag("vault_back_btn"),
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = if (pickingToHide) "Back to hidden vault" else "Close hidden vault",
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (pickingToHide) "Select Videos to Hide" else "Hidden Videos",
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (pickingToHide) {
                            "${pickedKeys.size} selected"
                        } else {
                            "${hiddenVideoItems.size} video(s) • ${hiddenVideoFolders.size} folder(s)"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (!pickingToHide && hasPrivatePin) {
                    IconButton(
                        onClick = onLockNow,
                        modifier = Modifier.testTag("vault_lock_now_btn"),
                    ) {
                        Icon(
                            Icons.Rounded.Lock,
                            contentDescription = "Lock vault",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            if (pickingToHide) {
                if (availableVideosToHide.isEmpty()) {
                    EmptyStateView(
                        title = "All Videos Hidden",
                        subtitle = "Every scanned video is already inside your Hidden Vault.",
                        actionLabel = "Done",
                        onAction = { pickingToHide = false },
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        items(availableVideosToHide, key = { it.key }) { video ->
                            val selected = pickedKeys.contains(video.key)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                                        else MaterialTheme.colorScheme.surfaceContainer,
                                    )
                                    .border(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = if (selected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                                        shape = RoundedCornerShape(14.dp),
                                    )
                                    .clickable {
                                        pickedKeys = if (selected) pickedKeys - video.key else pickedKeys + video.key
                                    }
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                VideoThumbnail(
                                    item = video,
                                    modifier = Modifier
                                        .size(width = 88.dp, height = 52.dp)
                                        .clip(RoundedCornerShape(10.dp)),
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = video.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${video.folderName} • ${FormatUtils.formatDuration(video.durationMs)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Icon(
                                    imageVector = if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                    contentDescription = if (selected) "Selected" else "Not selected",
                                    tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    Surface(
                        tonalElevation = 3.dp,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Button(
                            onClick = {
                                if (pickedKeys.isNotEmpty()) {
                                    onHideVideos(pickedKeys)
                                }
                                pickedKeys = emptySet()
                                pickingToHide = false
                            },
                            enabled = pickedKeys.isNotEmpty(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                                .height(48.dp)
                                .testTag("vault_confirm_hide_btn"),
                        ) {
                            Icon(Icons.Rounded.VisibilityOff, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (pickedKeys.isEmpty()) "Select videos to hide" else "Hide ${pickedKeys.size} Video(s)",
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 112.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    item {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            AssistChip(
                                onClick = {
                                    pickedKeys = emptySet()
                                    pickingToHide = true
                                },
                                label = { Text("Hide Videos") },
                                leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                modifier = Modifier.testTag("vault_add_hidden_videos_btn"),
                            )
                            AssistChip(
                                onClick = onOpenSetPin,
                                label = { Text(if (hasPrivatePin) "Change PIN" else "Set PIN") },
                                leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                modifier = Modifier.testTag("vault_set_pin_btn"),
                            )
                        }
                    }

                    if (hiddenVideoItems.isEmpty() && hiddenVideoFolders.isEmpty()) {
                        item {
                            EmptyStateView(
                                title = "No Hidden Videos",
                                subtitle = "Tap 'Hide Videos' above or open any video's menu (⋮) and select 'Hide Video' to keep it locked here.",
                                actionLabel = "Hide Videos",
                                onAction = {
                                    pickedKeys = emptySet()
                                    pickingToHide = true
                                },
                            )
                        }
                    } else {
                        if (hiddenVideoItems.isNotEmpty()) {
                            item {
                                Text(
                                    text = "Hidden Videos (${hiddenVideoItems.size})",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            items(hiddenVideoItems, key = { it.key }) { video ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Box(modifier = Modifier.weight(1f)) {
                                        VideoListRow(
                                            item = video,
                                            isFavorite = favoriteKeys.contains(video.key),
                                            isSelected = false,
                                            selectionMode = false,
                                            onClick = { onPlayVideo(video, hiddenVideoItems) },
                                            onLongClick = {},
                                            onMoreClick = { onOpenDetails(video) },
                                        )
                                    }
                                    IconButton(
                                        onClick = { onUnhideVideo(video.key) },
                                        modifier = Modifier.testTag("unhide_video_${video.id}"),
                                    ) {
                                        Icon(
                                            Icons.Rounded.Visibility,
                                            contentDescription = "Unhide video",
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                            }
                        }

                        if (hiddenVideoFolders.isNotEmpty()) {
                            item {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Hidden Folders (${hiddenVideoFolders.size})",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.secondary,
                                )
                            }
                            items(hiddenVideoFolders, key = { it.pathKey }) { folder ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    FolderCard(
                                        folder = folder,
                                        onClick = {
                                            if (folder.items.isNotEmpty()) {
                                                onPlayVideo(folder.items.first(), folder.items)
                                            }
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                    IconButton(
                                        onClick = { onUnhideFolder(folder.pathKey) },
                                        modifier = Modifier.testTag("unhide_folder_${folder.pathKey}"),
                                    ) {
                                        Icon(
                                            Icons.Rounded.Visibility,
                                            contentDescription = "Restore folder",
                                            tint = MaterialTheme.colorScheme.primary,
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
}
