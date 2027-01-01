package com.example.ui.screens

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import com.example.data.model.CinematicThemePreset
import com.example.data.model.MediaItemModel
import com.example.data.model.RotationMode
import com.example.data.model.SleepTimerOption
import com.example.data.model.VideoResizeMode
import com.example.data.model.VideoTrackInfo
import com.example.data.prefs.UserSettings
import com.example.player.DecoderMode
import com.example.ui.components.FormatUtils

private enum class SmartCategory(val title: String, val icon: ImageVector, val keywords: String) {
    PLAYBACK("Playback Controls", Icons.Rounded.PlayCircle, "play pause speed repeat shuffle loop sleep frame restart auto next"),
    AUDIO("Audio Controls", Icons.Rounded.Audiotrack, "audio track delay sync equalizer eq bass boost background"),
    SUBTITLE("Subtitle Controls", Icons.Rounded.ClosedCaption, "subtitle caption srt vtt ass delay style encoding"),
    DISPLAY("Video Display", Icons.Rounded.AspectRatio, "aspect ratio crop fit fill stretch zoom screenshot theme color amoled glass"),
    SCREEN("Screen & Rotation", Icons.Rounded.ScreenRotation, "rotation landscape portrait auto pip keep screen on classic ui interface panel thumbnail"),
    GESTURES("Gesture Controls", Icons.Rounded.TouchApp, "gesture swipe brightness volume seek sensitivity double tap"),
    PLAYLIST("Playlist & Queue", Icons.AutoMirrored.Rounded.QueueMusic, "playlist queue next previous video list"),
    FILE_INFO("File Information", Icons.Rounded.Info, "file info resolution codec fps size duration path"),
    DECODER("Decoder & Codec", Icons.Rounded.Memory, "decoder hw sw ffmpeg codec diagnostics hevc av1"),
    ADVANCED("Advanced Settings", Icons.Rounded.Settings, "share external cast display wireless reset"),
}

@Composable
fun CinematicSmartMenu(
    palette: CinematicPalette,
    currentVideo: MediaItemModel,
    queue: List<MediaItemModel>,
    currentIndex: Int,
    userSettings: UserSettings,
    videoTrackInfo: VideoTrackInfo?,
    decoderMode: DecoderMode,
    playbackSpeed: Float,
    repeatMode: Int,
    shuffleEnabled: Boolean,
    loopStartMs: Long?,
    loopEndMs: Long?,
    sleepOption: SleepTimerOption,
    subtitlesEnabled: Boolean,
    audioTrackCount: Int,
    subtitleTrackCount: Int,
    resizeMode: VideoResizeMode,
    zoomScale: Float,
    rotationMode: RotationMode,
    initialExpanded: SmartCategoryKey? = null,
    onClose: () -> Unit,
    onRestartVideo: () -> Unit,
    onFrameStep: () -> Unit,
    onOpenSpeed: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleAbLoop: () -> Unit,
    onToggleAutoNext: (Boolean) -> Unit,
    onOpenSleep: () -> Unit,
    onOpenAudioTracks: () -> Unit,
    onOpenSync: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onPlayInBackground: () -> Unit,
    onToggleSubtitles: () -> Unit,
    onOpenSubtitleTracks: () -> Unit,
    onLoadExternalSubtitle: () -> Unit,
    onOpenSubtitleStyle: () -> Unit,
    onSelectResizeMode: (VideoResizeMode) -> Unit,
    onSelectZoom: (Float) -> Unit,
    onScreenshot: () -> Unit,
    onSelectTheme: (CinematicThemePreset) -> Unit,
    onSelectRotation: (RotationMode) -> Unit,
    onToggleKeepScreenOn: (Boolean) -> Unit,
    onEnterPip: () -> Unit,
    onSwitchToClassicUi: () -> Unit,
    onToggleLeftPanel: (Boolean) -> Unit,
    onToggleRightPanel: (Boolean) -> Unit,
    onToggleSeekThumbnail: (Boolean) -> Unit,
    onToggleGestures: (Boolean) -> Unit,
    onGestureSensitivityChange: (Float) -> Unit,
    onSelectDoubleTapSec: (Int) -> Unit,
    onPlayQueueIndex: (Int) -> Unit,
    onOpenTrackInfo: () -> Unit,
    onOpenDecoder: () -> Unit,
    onOpenCodecDiagnostics: () -> Unit,
    onShare: () -> Unit,
    onOpenExternal: () -> Unit,
    onOpenCast: () -> Unit,
) {
    var searchQuery by remember { mutableStateOf("") }
    var expandedCategory by remember(initialExpanded) {
        mutableStateOf<SmartCategory?>(
            when (initialExpanded) {
                SmartCategoryKey.PLAYLIST -> SmartCategory.PLAYLIST
                else -> SmartCategory.PLAYBACK
            },
        )
    }

    val filteredCategories = remember(searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) SmartCategory.entries
        else SmartCategory.entries.filter {
            it.title.lowercase().contains(q) || it.keywords.contains(q)
        }
    }

    // Dimmed backdrop + right-side glass drawer
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.50f))
            .clickable(onClick = onClose),
    ) {
        Surface(
            shape = RoundedCornerShape(topStart = 28.dp, bottomStart = 28.dp),
            color = palette.glassFillStrong,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .widthIn(min = 310.dp, max = 400.dp)
                .fillMaxWidth(0.86f)
                .border(
                    width = 1.dp,
                    color = palette.glassBorder,
                    shape = RoundedCornerShape(topStart = 28.dp, bottomStart = 28.dp),
                )
                .clickable(enabled = false) {}
                .testTag("cinematic_smart_menu"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                // Header: Back, Title, Close
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = {
                            if (searchQuery.isNotBlank()) searchQuery = ""
                            else onClose()
                        },
                        modifier = Modifier.testTag("smart_menu_back_btn"),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                    Text(
                        text = "Smart Menu",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = onClose, modifier = Modifier.testTag("smart_menu_close_btn")) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close menu", tint = Color.White)
                    }
                }

                // Search Bar
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search settings or controls…", color = palette.textSecondary) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = palette.accent) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = palette.accent,
                        unfocusedBorderColor = palette.glassBorder,
                        focusedContainerColor = Color.White.copy(alpha = 0.06f),
                        unfocusedContainerColor = Color.White.copy(alpha = 0.05f),
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("smart_menu_search"),
                )

                Spacer(modifier = Modifier.height(10.dp))

                // 10 Expandable Categories
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                ) {
                    filteredCategories.forEach { cat ->
                        item(key = cat.name) {
                            val isExpanded = expandedCategory == cat || searchQuery.isNotBlank()
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (isExpanded) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.04f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(
                                        0.8.dp,
                                        if (isExpanded) palette.accent.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.10f),
                                        RoundedCornerShape(16.dp),
                                    ),
                            ) {
                                Column {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 50.dp)
                                            .clickable {
                                                expandedCategory = if (expandedCategory == cat) null else cat
                                            }
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(cat.icon, contentDescription = null, tint = palette.accent, modifier = Modifier.size(20.dp))
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(
                                            text = cat.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = Color.White,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Icon(
                                            imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                            contentDescription = if (isExpanded) "Collapse" else "Expand",
                                            tint = palette.textSecondary,
                                        )
                                    }

                                    AnimatedVisibility(
                                        visible = isExpanded,
                                        enter = expandVertically(),
                                        exit = shrinkVertically(),
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            HorizontalDivider(color = Color.White.copy(alpha = 0.10f))
                                            Spacer(modifier = Modifier.height(2.dp))
                                            when (cat) {
                                                SmartCategory.PLAYBACK -> {
                                                    MenuActionRow("Speed", "${"%.2f".format(playbackSpeed)}x", palette) { onClose(); onOpenSpeed() }
                                                    MenuActionRow("Restart Video", "Jump to 0:00", palette) { onClose(); onRestartVideo() }
                                                    MenuActionRow("Frame Step", "+1 Frame", palette) { onFrameStep() }
                                                    val repLabel = when (repeatMode) {
                                                        Player.REPEAT_MODE_ONE -> "Repeat One"
                                                        Player.REPEAT_MODE_ALL -> "Repeat All"
                                                        else -> "Off"
                                                    }
                                                    MenuActionRow("Repeat Mode", repLabel, palette) { onCycleRepeat() }
                                                    MenuActionRow("Shuffle", if (shuffleEnabled) "On" else "Off", palette) { onToggleShuffle() }
                                                    val abText = when {
                                                        loopStartMs != null && loopEndMs != null -> "Active (Tap to clear)"
                                                        loopStartMs != null -> "Set Point B"
                                                        else -> "Set Point A"
                                                    }
                                                    MenuActionRow("A-B Loop", abText, palette) { onCycleAbLoop() }
                                                    MenuSwitchRow("Auto Play Next", userSettings.autoPlayNextVideo, palette, onToggleAutoNext)
                                                    MenuActionRow("Sleep Timer", sleepOption.label, palette) { onClose(); onOpenSleep() }
                                                }

                                                SmartCategory.AUDIO -> {
                                                    MenuActionRow("Audio Tracks", "$audioTrackCount available", palette) { onClose(); onOpenAudioTracks() }
                                                    MenuActionRow("Audio Delay & Sync", "Adjust live", palette) { onClose(); onOpenSync() }
                                                    MenuActionRow("Equalizer & Bass Boost", if (userSettings.audioFx.enabled) "Active" else "Off", palette) { onClose(); onOpenEqualizer() }
                                                    MenuActionRow("Play in Background", "Hand off to Audio Player", palette) { onClose(); onPlayInBackground() }
                                                }

                                                SmartCategory.SUBTITLE -> {
                                                    MenuSwitchRow("Subtitles Enabled", subtitlesEnabled, palette) { onToggleSubtitles() }
                                                    MenuActionRow("Subtitle Tracks", "$subtitleTrackCount found", palette) { onClose(); onOpenSubtitleTracks() }
                                                    MenuActionRow("Load External File", "SRT / VTT / ASS", palette) { onClose(); onLoadExternalSubtitle() }
                                                    MenuActionRow("Subtitle Delay", "Sync timing live", palette) { onClose(); onOpenSync() }
                                                    MenuActionRow("Subtitle Style", "${userSettings.subFontSizeSp.toInt()}sp • ${userSettings.subEncoding}", palette) { onClose(); onOpenSubtitleStyle() }
                                                }

                                                SmartCategory.DISPLAY -> {
                                                    Text("Aspect Ratio", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                                                    Row(
                                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    ) {
                                                        VideoResizeMode.entries.forEach { mode ->
                                                            GlassFilterChip(
                                                                label = mode.label,
                                                                selected = resizeMode == mode,
                                                                palette = palette,
                                                                onClick = { onSelectResizeMode(mode) },
                                                            )
                                                        }
                                                    }
                                                    Text("Zoom", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                                                    Row(
                                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    ) {
                                                        listOf(1f to "100%", 1.25f to "125%", 1.5f to "150%", 2f to "200%", 3f to "300%").forEach { (z, lbl) ->
                                                            GlassFilterChip(
                                                                label = lbl,
                                                                selected = kotlin.math.abs(zoomScale - z) < 0.08f,
                                                                palette = palette,
                                                                onClick = { onSelectZoom(z) },
                                                            )
                                                        }
                                                    }
                                                    MenuActionRow("Capture Screenshot", "Save to Pictures/UltraPlayer", palette) { onClose(); onScreenshot() }
                                                    Text("Cinematic Player Theme", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                                                    Row(
                                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    ) {
                                                        CinematicThemePreset.entries.forEach { preset ->
                                                            GlassFilterChip(
                                                                label = preset.label,
                                                                selected = userSettings.cinematicTheme == preset,
                                                                palette = palette,
                                                                onClick = { onSelectTheme(preset) },
                                                            )
                                                        }
                                                    }
                                                }

                                                SmartCategory.SCREEN -> {
                                                    Text("Orientation", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                        RotationMode.entries.forEach { r ->
                                                            GlassFilterChip(
                                                                label = r.label,
                                                                selected = rotationMode == r,
                                                                palette = palette,
                                                                onClick = { onSelectRotation(r) },
                                                            )
                                                        }
                                                    }
                                                    MenuSwitchRow("Keep Screen On", userSettings.keepScreenOn, palette, onToggleKeepScreenOn)
                                                    MenuSwitchRow("Top Quick Slider", userSettings.cinematicShowLeftPanel, palette, onToggleLeftPanel)
                                                    MenuSwitchRow("Seek Thumbnail Preview", userSettings.cinematicShowSeekThumbnail, palette, onToggleSeekThumbnail)
                                                    MenuActionRow(
                                                        title = "Picture-in-Picture",
                                                        value = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) "Enter PiP" else "Unsupported",
                                                        palette = palette,
                                                        enabled = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O,
                                                    ) { onClose(); onEnterPip() }
                                                    MenuActionRow("Switch Player UI", "Use Classic Interface", palette) { onClose(); onSwitchToClassicUi() }
                                                }

                                                SmartCategory.GESTURES -> {
                                                    MenuSwitchRow("Touch Gestures", userSettings.gesturesEnabled, palette, onToggleGestures)
                                                    Text(
                                                        "Sensitivity: ${"%.1f".format(userSettings.gestureSensitivity)}x",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = palette.textSecondary,
                                                    )
                                                    Slider(
                                                        value = userSettings.gestureSensitivity,
                                                        onValueChange = onGestureSensitivityChange,
                                                        valueRange = 0.5f..2f,
                                                        enabled = userSettings.gesturesEnabled,
                                                        colors = SliderDefaults.colors(thumbColor = palette.accent, activeTrackColor = palette.accent),
                                                    )
                                                    Text("Double-Tap Seek Step", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                        listOf(5, 10, 15, 30).forEach { sec ->
                                                            GlassFilterChip(
                                                                label = "${sec}s",
                                                                selected = userSettings.doubleTapSeekSeconds == sec,
                                                                palette = palette,
                                                                onClick = { onSelectDoubleTapSec(sec) },
                                                            )
                                                        }
                                                    }
                                                }

                                                SmartCategory.PLAYLIST -> {
                                                    if (queue.isEmpty()) {
                                                        Text("Queue is empty.", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                                                    } else {
                                                        queue.take(25).forEachIndexed { idx, item ->
                                                            val active = idx == currentIndex
                                                            Row(
                                                                modifier = Modifier
                                                                    .fillMaxWidth()
                                                                    .clip(RoundedCornerShape(10.dp))
                                                                    .background(if (active) palette.accent.copy(alpha = 0.22f) else Color.Transparent)
                                                                    .clickable { onClose(); onPlayQueueIndex(idx) }
                                                                    .padding(horizontal = 8.dp, vertical = 8.dp),
                                                                verticalAlignment = Alignment.CenterVertically,
                                                            ) {
                                                                Text(
                                                                    text = "${idx + 1}.",
                                                                    style = MaterialTheme.typography.labelSmall,
                                                                    color = if (active) palette.accent else palette.textSecondary,
                                                                    modifier = Modifier.width(24.dp),
                                                                )
                                                                Column(modifier = Modifier.weight(1f)) {
                                                                    Text(
                                                                        text = item.title,
                                                                        style = MaterialTheme.typography.bodySmall,
                                                                        color = if (active) palette.accent else Color.White,
                                                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                                                        maxLines = 1,
                                                                        overflow = TextOverflow.Ellipsis,
                                                                    )
                                                                    val sub = listOfNotNull(
                                                                        item.extension.takeIf { it.isNotBlank() },
                                                                        FormatUtils.formatDuration(item.durationMs).takeIf { item.durationMs > 0L },
                                                                    ).joinToString(" • ")
                                                                    if (sub.isNotBlank()) {
                                                                        Text(sub, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    }
                                                }

                                                SmartCategory.FILE_INFO -> {
                                                    MenuInfoRow("File", currentVideo.displayName, palette)
                                                    MenuInfoRow("Format", currentVideo.extension.ifBlank { currentVideo.mimeType }, palette)
                                                    if (videoTrackInfo != null) {
                                                        MenuInfoRow("Codec", videoTrackInfo.codecLabel, palette)
                                                        if (videoTrackInfo.width > 0) {
                                                            MenuInfoRow("Resolution", "${videoTrackInfo.width}×${videoTrackInfo.height}", palette)
                                                        }
                                                        if (videoTrackInfo.frameRate > 0f) {
                                                            MenuInfoRow("Frame Rate", "${"%.2f".format(videoTrackInfo.frameRate)} fps", palette)
                                                        }
                                                    }
                                                    MenuInfoRow("Size", FormatUtils.formatBytes(currentVideo.sizeBytes), palette)
                                                    MenuActionRow("Full Media Info", "View all track details", palette) { onClose(); onOpenTrackInfo() }
                                                }

                                                SmartCategory.DECODER -> {
                                                    MenuActionRow("Decoder Mode", decoderMode.label, palette) { onClose(); onOpenDecoder() }
                                                    MenuActionRow("Codec Diagnostics", "Live HW / SW / FFmpeg check", palette) { onClose(); onOpenCodecDiagnostics() }
                                                }

                                                SmartCategory.ADVANCED -> {
                                                    MenuActionRow("Cast / Wireless Display", "Open Android Cast settings", palette) { onClose(); onOpenCast() }
                                                    MenuActionRow("Share Video", currentVideo.extension.ifBlank { "File" }, palette) { onClose(); onShare() }
                                                    MenuActionRow("Open in External Player", "System chooser", palette) { onClose(); onOpenExternal() }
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
        }
    }
}

enum class SmartCategoryKey {
    PLAYLIST,
}

@Composable
private fun MenuActionRow(
    title: String,
    value: String,
    palette: CinematicPalette,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            color = if (enabled) Color.White else Color.White.copy(alpha = 0.40f),
            modifier = Modifier.weight(1f),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall,
            color = if (enabled) palette.accent else Color.White.copy(alpha = 0.35f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun MenuSwitchRow(
    title: String,
    checked: Boolean,
    palette: CinematicPalette,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.bodyMedium, color = Color.White, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = palette.onAccent,
                checkedTrackColor = palette.accent,
            ),
        )
    }
}

@Composable
private fun MenuInfoRow(label: String, value: String, palette: CinematicPalette) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
    }
}

@Composable
private fun GlassFilterChip(
    label: String,
    selected: Boolean,
    palette: CinematicPalette,
    onClick: () -> Unit,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, maxLines = 1) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = palette.accent.copy(alpha = 0.28f),
            selectedLabelColor = palette.accent,
            containerColor = Color.White.copy(alpha = 0.08f),
            labelColor = Color.White,
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            selectedBorderColor = palette.accent.copy(alpha = 0.85f),
            borderColor = Color.White.copy(alpha = 0.16f),
        ),
        modifier = Modifier.heightIn(min = 48.dp),
    )
}
