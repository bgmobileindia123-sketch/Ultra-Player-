package com.example.ui.screens

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.data.model.UltraAppTab

data class NavTabSpec(
    val tab: UltraAppTab,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

val UltraNavTabs = listOf(
    NavTabSpec(UltraAppTab.VIDEOS, Icons.Rounded.VideoLibrary, Icons.Outlined.VideoLibrary),
    NavTabSpec(UltraAppTab.MUSIC, Icons.Rounded.LibraryMusic, Icons.Outlined.LibraryMusic),
    NavTabSpec(UltraAppTab.PLAYLISTS, Icons.AutoMirrored.Rounded.QueueMusic, Icons.AutoMirrored.Outlined.QueueMusic),
)
