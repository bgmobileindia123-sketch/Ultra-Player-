package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ClosedCaptionOff
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AudioTrackOption
import com.example.data.model.MediaItemModel
import com.example.data.model.SleepTimerOption
import com.example.data.model.SubtitleTrackOption
import com.example.data.model.VideoTrackInfo
import com.example.player.DecoderMode
import com.example.player.MediaCodecSupport
import kotlin.math.roundToInt

private val SPEED_PRESETS = listOf(0.25f, 0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f, 2.5f, 3f, 4f)

@Composable
fun PlaybackSpeedDialog(
    currentSpeed: Float,
    onSelectSpeed: (Float) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Playback Speed (${String.format("%.2fx", currentSpeed)})") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Slider(
                    value = currentSpeed.coerceIn(0.25f, 4f),
                    onValueChange = { raw ->
                        val snapped = (raw * 20f).roundToInt() / 20f
                        onSelectSpeed(snapped.coerceIn(0.25f, 4f))
                    },
                    valueRange = 0.25f..4f,
                    modifier = Modifier.fillMaxWidth().testTag("speed_slider"),
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(SPEED_PRESETS) { speed ->
                        val selected = kotlin.math.abs(currentSpeed - speed) < 0.01f
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectSpeed(speed) },
                            label = { Text("${if (speed % 1f == 0f) speed.toInt() else speed}x") },
                        )
                    }
                }
            }
        },
        confirmButton = {
            Row {
                TextButton(onClick = { onSelectSpeed(1f) }) { Text("Reset 1x") }
                TextButton(onClick = onDismiss) { Text("Done") }
            }
        },
    )
}

@Composable
fun AudioTracksDialog(
    tracks: List<AudioTrackOption>,
    audioDelayMs: Long,
    onSelectTrack: (AudioTrackOption) -> Unit,
    onOpenSync: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Audio Tracks (${tracks.size})") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (tracks.isEmpty()) {
                    Text(
                        "No alternate audio tracks detected in this file.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth().height((tracks.size * 68).coerceAtMost(240).dp),
                    ) {
                        items(tracks, key = { "${it.groupIndex}:${it.trackIndex}" }) { opt ->
                            val details = buildList {
                                if (opt.codecLabel.isNotBlank()) add(opt.codecLabel)
                                if (opt.channelsLabel.isNotBlank()) add(opt.channelsLabel)
                                if (opt.sampleRateHz > 0) add("${opt.sampleRateHz / 1000} kHz")
                                add(opt.language)
                            }.joinToString(" • ")

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (opt.selected) MaterialTheme.colorScheme.primaryContainer
                                        else MaterialTheme.colorScheme.surfaceContainerHigh,
                                    )
                                    .clickable { onSelectTrack(opt) }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = if (opt.isSupported) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                                    contentDescription = if (opt.isSupported) "Supported" else "Unsupported codec",
                                    tint = when {
                                        !opt.isSupported -> MaterialTheme.colorScheme.error
                                        opt.selected -> MaterialTheme.colorScheme.primary
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = opt.label,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = if (opt.selected) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = details + if (!opt.isSupported) " • Unsupported" else "",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (opt.isSupported) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                OutlinedButton(
                    onClick = onOpenSync,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Text(
                        if (audioDelayMs == 0L) "Audio Delay: 0 ms (Adjust)"
                        else "Audio Delay: ${if (audioDelayMs > 0) "+" else ""}$audioDelayMs ms",
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

@Composable
fun SubtitleTracksDialog(
    tracks: List<SubtitleTrackOption>,
    subtitlesEnabled: Boolean,
    externalSubtitleName: String?,
    subtitleDelayMs: Long,
    onDisableSubtitles: () -> Unit,
    onSelectTrack: (SubtitleTrackOption) -> Unit,
    onLoadExternal: () -> Unit,
    onOpenSync: () -> Unit,
    onOpenStyle: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Subtitles") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (!subtitlesEnabled) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceContainerHigh,
                        )
                        .clickable(onClick = onDisableSubtitles)
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Rounded.ClosedCaptionOff,
                        contentDescription = null,
                        tint = if (!subtitlesEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        "Off",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = if (!subtitlesEnabled) FontWeight.Bold else FontWeight.Medium,
                    )
                }

                if (tracks.isNotEmpty()) {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth().height((tracks.size * 60).coerceAtMost(200).dp),
                    ) {
                        items(tracks, key = { "${it.groupIndex}:${it.trackIndex}" }) { opt ->
                            val active = subtitlesEnabled && opt.selected
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (active) MaterialTheme.colorScheme.primaryContainer
                                        else MaterialTheme.colorScheme.surfaceContainerHigh,
                                    )
                                    .clickable { onSelectTrack(opt) }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = if (opt.isSupported) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    tint = when {
                                        !opt.isSupported -> MaterialTheme.colorScheme.error
                                        active -> MaterialTheme.colorScheme.primary
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = opt.label,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = listOfNotNull(
                                            opt.codecLabel.takeIf { it.isNotBlank() },
                                            opt.language,
                                            if (opt.isExternal) "External" else "Embedded",
                                            if (!opt.isSupported) "Unsupported" else null,
                                        ).joinToString(" • "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (opt.isSupported) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Text(
                        "No embedded subtitles found in this file.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                if (!externalSubtitleName.isNullOrBlank()) {
                    Text(
                        "Loaded file: $externalSubtitleName",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Button(
                    onClick = onLoadExternal,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("subtitle_load_external_btn"),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Load SRT / VTT / ASS")
                }
                OutlinedButton(
                    onClick = onOpenSync,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("subtitle_open_sync_btn"),
                ) {
                    Text(
                        if (subtitleDelayMs == 0L) "Subtitle Delay: 0 ms (Adjust)"
                        else "Subtitle Delay: ${if (subtitleDelayMs > 0) "+" else ""}$subtitleDelayMs ms",
                    )
                }
                if (onOpenStyle != null) {
                    OutlinedButton(
                        onClick = onOpenStyle,
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("subtitle_open_style_btn"),
                    ) {
                        Text("Style & Encoding")
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

@Composable
fun SyncDelayDialog(
    audioDelayMs: Long,
    subtitleDelayMs: Long,
    onAudioDelayChange: (Long) -> Unit,
    onSubtitleDelayChange: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Audio & Subtitle Sync") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                // Audio Delay
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Audio Delay", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "${if (audioDelayMs > 0) "+" else ""}$audioDelayMs ms",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Slider(
                        value = audioDelayMs.toFloat().coerceIn(-2000f, 2000f),
                        onValueChange = { raw ->
                            val stepped = ((raw / 50f).roundToInt() * 50L).coerceIn(-2000L, 2000L)
                            onAudioDelayChange(stepped)
                        },
                        valueRange = -2000f..2000f,
                        modifier = Modifier.fillMaxWidth().testTag("audio_delay_slider"),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = { onAudioDelayChange((audioDelayMs - 100L).coerceIn(-2000L, 2000L)) },
                            modifier = Modifier.weight(1f).height(48.dp),
                        ) { Text("-100ms") }
                        OutlinedButton(
                            onClick = { onAudioDelayChange(0L) },
                            modifier = Modifier.height(48.dp),
                        ) {
                            Icon(Icons.Rounded.RestartAlt, contentDescription = "Reset audio delay", modifier = Modifier.size(18.dp))
                        }
                        OutlinedButton(
                            onClick = { onAudioDelayChange((audioDelayMs + 100L).coerceIn(-2000L, 2000L)) },
                            modifier = Modifier.weight(1f).height(48.dp),
                        ) { Text("+100ms") }
                    }
                    Text(
                        "Positive delays audio after video; negative advances audio.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Subtitle Delay
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Subtitle Delay", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "${if (subtitleDelayMs > 0) "+" else ""}$subtitleDelayMs ms",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Slider(
                        value = subtitleDelayMs.toFloat().coerceIn(-5000f, 5000f),
                        onValueChange = { raw ->
                            val stepped = ((raw / 100f).roundToInt() * 100L).coerceIn(-5000L, 5000L)
                            onSubtitleDelayChange(stepped)
                        },
                        valueRange = -5000f..5000f,
                        modifier = Modifier.fillMaxWidth().testTag("subtitle_delay_slider"),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = { onSubtitleDelayChange((subtitleDelayMs - 250L).coerceIn(-5000L, 5000L)) },
                            modifier = Modifier.weight(1f).height(48.dp),
                        ) { Text("-250ms") }
                        OutlinedButton(
                            onClick = { onSubtitleDelayChange(0L) },
                            modifier = Modifier.height(48.dp),
                        ) {
                            Icon(Icons.Rounded.RestartAlt, contentDescription = "Reset subtitle delay", modifier = Modifier.size(18.dp))
                        }
                        OutlinedButton(
                            onClick = { onSubtitleDelayChange((subtitleDelayMs + 250L).coerceIn(-5000L, 5000L)) },
                            modifier = Modifier.weight(1f).height(48.dp),
                        ) { Text("+250ms") }
                    }
                    Text(
                        "Works live on both embedded MKV/MP4 subtitles and external SRT/VTT files.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
    )
}

@Composable
fun TrackInfoDialog(
    video: MediaItemModel,
    decoderMode: DecoderMode,
    videoTrackInfo: VideoTrackInfo?,
    audioTracks: List<AudioTrackOption>,
    subtitleTracks: List<SubtitleTrackOption>,
    onInspectDeviceCodecs: () -> Unit,
    onDismiss: () -> Unit,
) {
    val activeAudio = audioTracks.firstOrNull { it.selected } ?: audioTracks.firstOrNull()
    val ffmpegActive = MediaCodecSupport.isFfmpegExtensionAvailable()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Media & Track Info") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                InfoKV("File", video.displayName)
                InfoKV("Format", video.extension.ifBlank { video.mimeType })
                InfoKV("Size", FormatUtils.formatBytes(video.sizeBytes))
                InfoKV("Duration", FormatUtils.formatDuration(video.durationMs))
                if (video.bitrate > 0) {
                    InfoKV("Bitrate", "${video.bitrate / 1000} kbps")
                }
                InfoKV("Location", video.relativePath)
                InfoKV("Modified", FormatUtils.formatDate(video.dateModifiedSec))
                InfoKV("Decoder Mode", decoderMode.label)
                InfoKV("FFmpeg Audio", if (ffmpegActive) "Active" else "Unavailable")
                InfoKV("FFmpeg Video", if (MediaCodecSupport.isFfmpegVideoDecoderAvailable()) "Active (NextLib)" else "Unavailable")
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                if (videoTrackInfo != null) {
                    InfoKV("Video Codec", videoTrackInfo.codecLabel + if (!videoTrackInfo.isSupported) " (Unsupported)" else "")
                    if (videoTrackInfo.width > 0 && videoTrackInfo.height > 0) {
                        InfoKV("Resolution", "${videoTrackInfo.width} × ${videoTrackInfo.height}")
                        val g = gcd(videoTrackInfo.width, videoTrackInfo.height).coerceAtLeast(1)
                        InfoKV("Aspect Ratio", "${videoTrackInfo.width / g}:${videoTrackInfo.height / g}")
                    }
                    if (videoTrackInfo.frameRate > 0f) {
                        InfoKV("Frame Rate", "${String.format("%.2f", videoTrackInfo.frameRate)} fps")
                    }
                } else {
                    InfoKV("Video Track", "Detecting…")
                }
                if (activeAudio != null) {
                    InfoKV(
                        "Audio Track",
                        listOfNotNull(
                            activeAudio.codecLabel.takeIf { it.isNotBlank() },
                            activeAudio.channelsLabel.takeIf { it.isNotBlank() },
                            if (activeAudio.sampleRateHz > 0) "${activeAudio.sampleRateHz / 1000} kHz" else null,
                        ).joinToString(" • ").ifBlank { activeAudio.label },
                    )
                    InfoKV("Audio Tracks Found", "${audioTracks.size}")
                }
                InfoKV("Subtitle Tracks", "${subtitleTracks.size}")
            }
        },
        confirmButton = {
            Row {
                TextButton(onClick = {
                    onDismiss()
                    onInspectDeviceCodecs()
                }) { Text("Codecs") }
                TextButton(onClick = onDismiss) { Text("Close") }
            }
        },
    )
}

private fun gcd(a: Int, b: Int): Int {
    var x = kotlin.math.abs(a)
    var y = kotlin.math.abs(b)
    while (y != 0) {
        val t = y
        y = x % y
        x = t
    }
    return x
}

@Composable
private fun InfoKV(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
    }
}

@Composable
fun SleepTimerDialog(
    sleepOption: SleepTimerOption,
    onSelect: (SleepTimerOption) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Sleep Timer") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SleepTimerOption.entries.forEach { opt ->
                    FilterChip(
                        selected = sleepOption == opt,
                        onClick = { onSelect(opt) },
                        label = { Text(opt.label) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

@Composable
fun DecoderModeDialog(
    decoderMode: DecoderMode,
    onSelectMode: (DecoderMode) -> Unit,
    onInspectCodecs: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Decoder Mode") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DecoderMode.entries.forEach { mode ->
                    val active = mode == decoderMode
                    Surface(
                        onClick = { onSelectMode(mode) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (active) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                mode.label,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
                            )
                            Text(
                                mode.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                TextButton(
                    onClick = {
                        onDismiss()
                        onInspectCodecs()
                    },
                    modifier = Modifier.align(Alignment.End),
                ) {
                    Text("Inspect Device Codecs")
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}
