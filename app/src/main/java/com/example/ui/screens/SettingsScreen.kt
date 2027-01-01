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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.model.CinematicThemePreset
import com.example.data.model.NotchMode
import com.example.data.model.PermissionStatus
import com.example.data.model.PlayerInterfaceStyle
import com.example.data.model.StorageStats
import com.example.data.prefs.UserSettings
import com.example.player.AudioFxSettings
import com.example.player.DecoderMode
import com.example.player.MediaCodecSupport
import com.example.ui.components.CodecDiagnosticsDialog
import com.example.ui.components.EqualizerDialog
import com.example.ui.components.StorageCard
import com.example.ui.components.SubtitleStyleDialog
import com.example.ui.theme.AccentPresets
import com.example.ui.theme.UltraThemeMode
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    settings: UserSettings,
    permissionStatus: PermissionStatus,
    storageStats: StorageStats,
    onSelectTheme: (UltraThemeMode) -> Unit,
    onSelectAccent: (Long) -> Unit,
    onToggleAutoResume: (Boolean) -> Unit,
    onToggleBackgroundAudio: (Boolean) -> Unit,
    onSelectDoubleTapSeconds: (Int) -> Unit,
    onSelectDecoderMode: (DecoderMode) -> Unit,
    onRequestPermissions: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onRefreshScan: () -> Unit,
    onClearHistory: () -> Unit,
    onSelectDefaultSpeed: (Float) -> Unit = {},
    onSelectDefaultBrightness: (Float) -> Unit = {},
    onSelectDefaultVolume: (Float) -> Unit = {},
    onToggleAutoPlayNext: (Boolean) -> Unit = {},
    onToggleKeepScreenOn: (Boolean) -> Unit = {},
    onSelectNotchMode: (NotchMode) -> Unit = {},
    onToggleGesturesEnabled: (Boolean) -> Unit = {},
    onSelectGestureSensitivity: (Float) -> Unit = {},
    onUpdateSubtitleStyle: (Float?, Long?, Long?, Int?, Float?, String?) -> Unit = { _, _, _, _, _, _ -> },
    onAudioFxChange: (AudioFxSettings) -> Unit = {},
    onSelectPlayerInterface: (PlayerInterfaceStyle) -> Unit = {},
    onSelectCinematicTheme: (CinematicThemePreset) -> Unit = {},
    onToggleCinematicLeftPanel: (Boolean) -> Unit = {},
    onToggleCinematicRightPanel: (Boolean) -> Unit = {},
    onToggleCinematicSeekThumb: (Boolean) -> Unit = {},
    onToggleCinematicAutoLandscape: (Boolean) -> Unit = {},
    onClearCache: () -> Unit = {},
    onResetSettings: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var showCodecDialog by remember { mutableStateOf(false) }
    var showEqDialog by remember { mutableStateOf(false) }
    var showSubStyleDialog by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }
    val ffmpegAvailable = remember { MediaCodecSupport.isFfmpegExtensionAvailable() }
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Text("Settings", style = MaterialTheme.typography.headlineSmall)
            Text(
                "Customize themes, playback engine, and offline storage.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // Theme Studio Card
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(20.dp)),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Theme Studio", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(UltraThemeMode.entries) { mode ->
                            val selected = mode == settings.themeMode
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectTheme(mode) },
                                label = { Text(mode.label) },
                                modifier = Modifier.testTag("theme_chip_${mode.name.lowercase()}"),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        "Custom Accent Color",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(AccentPresets) { hex ->
                            val color = Color(hex or 0xFF000000)
                            val isSelected = settings.customAccentHex == hex
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(color)
                                    .border(
                                        width = if (isSelected) 3.dp else 1.dp,
                                        color = if (isSelected) MaterialTheme.colorScheme.onBackground else Color.White.copy(alpha = 0.25f),
                                        shape = CircleShape,
                                    )
                                    .clickable { onSelectAccent(hex) }
                                    .testTag("accent_swatch_${hex.toString(16)}"),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (isSelected) {
                                    Icon(
                                        Icons.Rounded.Check,
                                        contentDescription = "Selected accent",
                                        tint = Color(0xFF041016),
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Player Interface Switcher Card (Classic vs Premium Cinematic)
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(20.dp)),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.PlayCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Video Player Interface", style = MaterialTheme.typography.titleMedium)
                    }
                    PlayerInterfaceStyle.entries.forEach { style ->
                        val selected = settings.playerInterfaceStyle == style
                        Surface(
                            onClick = { onSelectPlayerInterface(style) },
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                            else MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    width = if (selected) 1.5.dp else 0.8.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                    shape = RoundedCornerShape(14.dp),
                                )
                                .testTag("player_ui_style_${style.name.lowercase()}"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = style.label,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = style.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (selected) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Icon(Icons.Rounded.Check, contentDescription = "Active interface", tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                    if (settings.playerInterfaceStyle == PlayerInterfaceStyle.CINEMATIC) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                "Cinematic Player Theme",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(CinematicThemePreset.entries) { preset ->
                                    FilterChip(
                                        selected = settings.cinematicTheme == preset,
                                        onClick = { onSelectCinematicTheme(preset) },
                                        label = { Text(preset.label) },
                                        modifier = Modifier.testTag("cinematic_theme_chip_${preset.name.lowercase()}"),
                                    )
                                }
                            }
                        }
                        ToggleRow(
                            title = "Top Quick Controls Slider",
                            subtitle = "Show floating horizontal controls slider directly below the video title.",
                            checked = settings.cinematicShowLeftPanel,
                            onCheckedChange = onToggleCinematicLeftPanel,
                            testTag = "toggle_cinematic_quick_slider",
                        )
                        ToggleRow(
                            title = "Seek Thumbnail Preview",
                            subtitle = "Show live video frame preview above seekbar while dragging.",
                            checked = settings.cinematicShowSeekThumbnail,
                            onCheckedChange = onToggleCinematicSeekThumb,
                            testTag = "toggle_cinematic_seek_thumb",
                        )
                        ToggleRow(
                            title = "Auto-Landscape Fullscreen",
                            subtitle = "Start Cinematic Player in landscape orientation automatically.",
                            checked = settings.cinematicAutoLandscape,
                            onCheckedChange = onToggleCinematicAutoLandscape,
                            testTag = "toggle_cinematic_auto_landscape",
                        )
                    }
                }
            }
        }

        // Playback Preferences Card
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(20.dp)),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.PlayCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Playback Engine", style = MaterialTheme.typography.titleMedium)
                    }
                    ToggleRow(
                        title = "Resume Playback",
                        subtitle = "Automatically resume videos from your last watched position.",
                        checked = settings.autoResume,
                        onCheckedChange = onToggleAutoResume,
                        testTag = "toggle_auto_resume",
                    )
                    ToggleRow(
                        icon = Icons.Rounded.Headphones,
                        title = "Background Audio",
                        subtitle = "Keep music playing via Media3 service when minimized.",
                        checked = settings.backgroundAudio,
                        onCheckedChange = onToggleBackgroundAudio,
                        testTag = "toggle_bg_audio",
                    )
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.FastForward, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Double-Tap Seek Step", style = MaterialTheme.typography.titleSmall)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(5, 10, 15, 30).forEach { sec ->
                                FilterChip(
                                    selected = settings.doubleTapSeekSeconds == sec,
                                    onClick = { onSelectDoubleTapSeconds(sec) },
                                    label = { Text("${sec}s") },
                                )
                            }
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Video Decoder Mode", style = MaterialTheme.typography.titleSmall)
                        Text(
                            settings.decoderMode.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(DecoderMode.entries) { mode ->
                                FilterChip(
                                    selected = settings.decoderMode == mode,
                                    onClick = { onSelectDecoderMode(mode) },
                                    label = { Text(mode.shortLabel) },
                                    modifier = Modifier.testTag("decoder_chip_${mode.name.lowercase()}"),
                                )
                            }
                        }
                        Text(
                            text = if (ffmpegAvailable) "FFmpeg Extension (NextLib): Active (Video + Audio)"
                            else "FFmpeg Extension (NextLib): Standby",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (ffmpegAvailable) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedButton(
                            onClick = { showCodecDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_check_codecs_btn"),
                        ) {
                            Text("Check Device Codecs")
                        }
                    }
                    ToggleRow(
                        title = "Auto-Play Next Video",
                        subtitle = "Automatically advance through the folder or queue.",
                        checked = settings.autoPlayNextVideo,
                        onCheckedChange = onToggleAutoPlayNext,
                        testTag = "toggle_auto_play_next",
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Default Video Speed: ${"%.2f".format(settings.defaultPlaybackSpeed)}x", style = MaterialTheme.typography.titleSmall)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f)) { spd ->
                                FilterChip(
                                    selected = kotlin.math.abs(settings.defaultPlaybackSpeed - spd) < 0.01f,
                                    onClick = { onSelectDefaultSpeed(spd) },
                                    label = { Text("${spd}x") },
                                )
                            }
                        }
                    }
                    Column {
                        val bLabel = if (settings.defaultBrightness < 0f) "System" else "${(settings.defaultBrightness * 100).roundToInt()}%"
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Default Brightness", style = MaterialTheme.typography.titleSmall)
                            Text(bLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                        Slider(
                            value = settings.defaultBrightness.coerceIn(-0.05f, 1f),
                            onValueChange = { raw -> onSelectDefaultBrightness(if (raw < 0.02f) -1f else raw) },
                            valueRange = -0.05f..1f,
                        )
                    }
                    Column {
                        val vLabel = if (settings.defaultVolume < 0f) "System" else "${(settings.defaultVolume * 100).roundToInt()}%"
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Default Volume", style = MaterialTheme.typography.titleSmall)
                            Text(vLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                        Slider(
                            value = settings.defaultVolume.coerceIn(-0.05f, 1f),
                            onValueChange = { raw -> onSelectDefaultVolume(if (raw < 0.02f) -1f else raw) },
                            valueRange = -0.05f..1f,
                        )
                    }
                }
            }
        }

        // Gestures, Screen & Notch Card
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(20.dp)),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.TouchApp, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Gestures & Screen", style = MaterialTheme.typography.titleMedium)
                    }
                    ToggleRow(
                        title = "Enable Touch Gestures",
                        subtitle = "Swipe for brightness/volume/seek, pinch zoom, double-tap & long-press 2x.",
                        checked = settings.gesturesEnabled,
                        onCheckedChange = onToggleGesturesEnabled,
                        testTag = "toggle_gestures_enabled",
                    )
                    Column {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Gesture Sensitivity", style = MaterialTheme.typography.titleSmall)
                            Text("${"%.1f".format(settings.gestureSensitivity)}x", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                        Slider(
                            value = settings.gestureSensitivity,
                            onValueChange = onSelectGestureSensitivity,
                            valueRange = 0.5f..2.0f,
                            enabled = settings.gesturesEnabled,
                        )
                    }
                    ToggleRow(
                        title = "Keep Screen On",
                        subtitle = "Prevent the display from sleeping during video playback.",
                        checked = settings.keepScreenOn,
                        onCheckedChange = onToggleKeepScreenOn,
                        testTag = "toggle_keep_screen_on",
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Display Cutout / Notch Mode", style = MaterialTheme.typography.titleSmall)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(NotchMode.entries) { mode ->
                                FilterChip(
                                    selected = settings.notchMode == mode,
                                    onClick = { onSelectNotchMode(mode) },
                                    label = { Text(mode.label) },
                                )
                            }
                        }
                    }
                }
            }
        }

        // Subtitles & Audio FX Card
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(20.dp)),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Subtitles & Audio FX", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        "Subtitles: ${settings.subFontSizeSp.roundToInt()}sp • ${settings.subEncoding}   |   EQ: ${if (settings.audioFx.enabled) "Active" else "Off"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { showSubStyleDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("settings_sub_style_btn"),
                        ) {
                            Icon(Icons.Rounded.Subtitles, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Subtitles")
                        }
                        OutlinedButton(
                            onClick = { showEqDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("settings_eq_btn"),
                        ) {
                            Icon(Icons.Rounded.GraphicEq, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Equalizer")
                        }
                    }
                }
            }
        }

        // Storage & Permissions Card
        item {
            StorageCard(stats = storageStats)
        }

        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(20.dp)),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("MediaStore Scanner & Permissions", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = when (permissionStatus) {
                            PermissionStatus.GRANTED -> "Full media access granted. Auto-refresh is active for added or deleted files."
                            PermissionStatus.PARTIAL -> "Partial access granted. Grant full access to scan all device folders."
                            PermissionStatus.DENIED -> "Permission denied. Grant READ_MEDIA_VIDEO & READ_MEDIA_AUDIO to scan your device."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = if (permissionStatus == PermissionStatus.GRANTED) onRefreshScan else onRequestPermissions,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("settings_scan_or_grant_btn"),
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (permissionStatus == PermissionStatus.GRANTED) "Refresh Scan" else "Grant Access")
                        }
                        OutlinedButton(
                            onClick = onOpenAppSettings,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f).height(48.dp),
                        ) {
                            Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("App Settings")
                        }
                    }
                    OutlinedButton(
                        onClick = onClearHistory,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_clear_history_btn"),
                    ) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Clear Playback History")
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = onClearCache,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("settings_clear_cache_btn"),
                        ) {
                            Text("Clear Cache")
                        }
                        OutlinedButton(
                            onClick = { showResetConfirm = true },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("settings_reset_all_btn"),
                        ) {
                            Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Reset All")
                        }
                    }
                }
            }
        }

        // Offline Info & Supported Formats
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(20.dp)),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("About Ultra Player", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        "Version ${BuildConfig.VERSION_NAME} • 100% Offline • No Account • No Uploads",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        "Powered by native Android MediaStore, Jetpack Media3 (ExoPlayer + MediaSessionService), and Room local storage.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "Supported formats (device decoder dependent): MKV, MP4, AVI, MOV, FLV, WebM, TS, M4V, 3GP • Video: H.264, H.265/HEVC, VP8/VP9, AV1, MPEG-4, MPEG-2, DivX/Xvid • Audio: MP3, AAC, AC-3, E-AC-3, DTS, DTS-HD, FLAC, WAV, OGG, Opus, ALAC • Subtitles: SRT, VTT, ASS/SSA, TTML.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }

    if (showCodecDialog) {
        CodecDiagnosticsDialog(onDismiss = { showCodecDialog = false })
    }
    if (showEqDialog) {
        EqualizerDialog(
            settings = settings.audioFx,
            onChange = onAudioFxChange,
            onDismiss = { showEqDialog = false },
        )
    }
    if (showSubStyleDialog) {
        SubtitleStyleDialog(
            fontSizeSp = settings.subFontSizeSp,
            colorArgb = settings.subColorArgb,
            bgColorArgb = settings.subBgColorArgb,
            edgeType = settings.subEdgeType,
            bottomPadding = settings.subBottomPadding,
            encoding = settings.subEncoding,
            onUpdate = onUpdateSubtitleStyle,
            onDismiss = { showSubStyleDialog = false },
        )
    }
    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text("Reset All Settings?") },
            text = { Text("This restores theme, playback defaults, gestures, subtitle styles, Equalizer, and clears hidden-folder PIN settings. Your media files and playlists stay untouched.") },
            confirmButton = {
                Button(
                    onClick = {
                        showResetConfirm = false
                        onResetSettings()
                    },
                ) { Text("Reset") }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(title, style = MaterialTheme.typography.titleSmall)
            }
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
        )
    }
}
