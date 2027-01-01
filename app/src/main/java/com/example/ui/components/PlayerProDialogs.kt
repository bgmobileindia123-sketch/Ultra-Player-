package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.player.AudioFxSettings
import com.example.player.EqPreset
import kotlin.math.roundToInt

private val BAND_LABELS = listOf("60 Hz", "230 Hz", "910 Hz", "3.6 kHz", "14 kHz")
private val SUB_TEXT_COLORS = listOf(0xFFFFFFFFL, 0xFFFFEB3BL, 0xFF00E5FFL, 0xFF69F0AEL, 0xFFFFAB40L)
private val SUB_BG_COLORS = listOf(0x00000000L, 0x80000000L, 0xCC000000L, 0x80102030L)
val SUB_ENCODINGS = listOf("UTF-8", "ISO-8859-1", "Windows-1252", "Windows-1256", "Shift-JIS", "UTF-16")

@Composable
fun EqualizerDialog(
    settings: AudioFxSettings,
    onChange: (AudioFxSettings) -> Unit,
    onDismiss: () -> Unit,
) {
    val bands = remember(settings.bandLevelsNormalized) {
        List(5) { idx -> settings.bandLevelsNormalized.getOrElse(idx) { 0 } }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Equalizer & Audio FX")
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Enable Audio FX", style = MaterialTheme.typography.titleSmall)
                    Switch(
                        checked = settings.enabled,
                        onCheckedChange = { onChange(settings.copy(enabled = it)) },
                        modifier = Modifier.testTag("eq_enable_switch"),
                    )
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(EqPreset.entries) { preset ->
                        FilterChip(
                            selected = settings.enabled && bands == preset.bands,
                            onClick = { onChange(settings.copy(enabled = true, bandLevelsNormalized = preset.bands)) },
                            label = { Text(preset.label) },
                        )
                    }
                }

                bands.forEachIndexed { idx, value ->
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(BAND_LABELS.getOrElse(idx) { "Band ${idx + 1}" }, style = MaterialTheme.typography.labelMedium)
                            Text(
                                "${if (value > 0) "+" else ""}${(value / 100f).roundToInt()} dB",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Slider(
                            value = value.toFloat().coerceIn(-1000f, 1000f),
                            onValueChange = { raw ->
                                val next = bands.toMutableList()
                                next[idx] = raw.roundToInt()
                                onChange(settings.copy(enabled = true, bandLevelsNormalized = next))
                            },
                            valueRange = -1000f..1000f,
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                FxSliderRow("Bass Boost", "${settings.bassBoostStrength / 10}%", settings.bassBoostStrength.toFloat(), 0f..1000f) {
                    onChange(settings.copy(enabled = true, bassBoostStrength = it.roundToInt()))
                }
                FxSliderRow("Virtualizer", "${settings.virtualizerStrength / 10}%", settings.virtualizerStrength.toFloat(), 0f..1000f) {
                    onChange(settings.copy(enabled = true, virtualizerStrength = it.roundToInt()))
                }
                FxSliderRow("Amplification", "+${settings.loudnessGainMb / 100} dB", settings.loudnessGainMb.toFloat(), 0f..1500f) {
                    onChange(settings.copy(enabled = true, loudnessGainMb = it.roundToInt()))
                }
                FxSliderRow(
                    label = "Stereo Balance",
                    valueText = when {
                        settings.balance < -0.05f -> "L ${(kotlin.math.abs(settings.balance) * 100).roundToInt()}%"
                        settings.balance > 0.05f -> "R ${(settings.balance * 100).roundToInt()}%"
                        else -> "Center"
                    },
                    value = settings.balance,
                    range = -1f..1f,
                ) {
                    val snapped = if (kotlin.math.abs(it) < 0.05f) 0f else it
                    onChange(settings.copy(balance = snapped))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Mono Audio Output", style = MaterialTheme.typography.titleSmall)
                    Switch(
                        checked = settings.mono,
                        onCheckedChange = { onChange(settings.copy(mono = it)) },
                    )
                }
                Text(
                    "Note: Equalizer, Bass Boost, Virtualizer & Amplification use Android audiofx and depend on device chipset support. Stereo Balance & Mono work via ExoPlayer PCM processor.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            Row {
                TextButton(onClick = { onChange(AudioFxSettings()) }) {
                    Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Reset")
                }
                TextButton(onClick = onDismiss) { Text("Done") }
            }
        },
    )
}

@Composable
private fun FxSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelMedium)
            Text(valueText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        }
        Slider(value = value.coerceIn(range.start, range.endInclusive), onValueChange = onValueChange, valueRange = range)
    }
}

@Composable
fun SubtitleStyleDialog(
    fontSizeSp: Float,
    colorArgb: Long,
    bgColorArgb: Long,
    edgeType: Int,
    bottomPadding: Float,
    encoding: String,
    onUpdate: (Float?, Long?, Long?, Int?, Float?, String?) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Subtitle Style & Encoding") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(400.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Live Preview Box
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(68.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF1A202C)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Sample Subtitle Preview",
                        fontSize = fontSizeSp.coerceIn(12f, 26f).sp,
                        color = Color(colorArgb or 0xFF000000L),
                        modifier = Modifier
                            .background(Color(bgColorArgb), RoundedCornerShape(4.dp))
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }

                FxSliderRow("Font Size", "${fontSizeSp.roundToInt()} sp", fontSizeSp, 12f..36f) {
                    onUpdate(it, null, null, null, null, null)
                }
                FxSliderRow("Vertical Position", "${(bottomPadding * 100).roundToInt()}%", bottomPadding, 0.02f..0.38f) {
                    onUpdate(null, null, null, null, it, null)
                }

                Text("Text Color", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SUB_TEXT_COLORS.forEach { hex ->
                        val active = hex == colorArgb
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color(hex))
                                .border(if (active) 3.dp else 1.dp, if (active) MaterialTheme.colorScheme.primary else Color.Gray, CircleShape)
                                .clickable { onUpdate(null, hex, null, null, null, null) },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (active) Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                Text("Background Box", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val labels = listOf("None", "50%", "80%", "Tint")
                    SUB_BG_COLORS.forEachIndexed { i, hex ->
                        FilterChip(
                            selected = hex == bgColorArgb,
                            onClick = { onUpdate(null, null, hex, null, null, null) },
                            label = { Text(labels[i]) },
                        )
                    }
                }

                Text("Edge / Outline", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("None", "Outline", "Shadow").forEachIndexed { i, label ->
                        FilterChip(
                            selected = edgeType == i,
                            onClick = { onUpdate(null, null, null, i, null, null) },
                            label = { Text(label) },
                        )
                    }
                }

                Text("External Subtitle Encoding", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(SUB_ENCODINGS) { enc ->
                        FilterChip(
                            selected = encoding.equals(enc, ignoreCase = true),
                            onClick = { onUpdate(null, null, null, null, null, enc) },
                            label = { Text(enc) },
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
    )
}

@Composable
fun PinLockDialog(
    title: String,
    subtitle: String,
    confirmLabel: String = "Confirm",
    errorMessage: String? = null,
    onConfirm: (String) -> Unit,
    onRemovePin: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    var pin by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Text(title)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(
                    value = pin,
                    onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) pin = it },
                    label = { Text("4–6 digit PIN") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth().testTag("private_pin_input"),
                )
                if (!errorMessage.isNullOrBlank()) {
                    Text(errorMessage, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                }
                if (onRemovePin != null) {
                    TextButton(onClick = onRemovePin) {
                        Text("Remove PIN Lock", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(pin) },
                enabled = pin.length in 4..6,
                modifier = Modifier.testTag("private_pin_confirm"),
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
fun LyricsDialog(
    trackTitle: String,
    lyricsText: String?,
    onLoadLyricsFile: () -> Unit,
    onClearLyrics: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Lyrics, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Lyrics", maxLines = 1)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Text(trackTitle, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                if (lyricsText.isNullOrBlank()) {
                    Text(
                        "No lyrics loaded for this song. Tap below to open a local .lrc or .txt lyrics file.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth().height(260.dp),
                    ) {
                        LazyColumn(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            val lines = lyricsText.lines()
                            items(lines) { line ->
                                val cleaned = line.replace(Regex("^\\[\\d{2}:\\d{2}(\\.\\d+)?]"), "").trim()
                                if (cleaned.isNotEmpty()) {
                                    Text(cleaned, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = onLoadLyricsFile,
                        modifier = Modifier.weight(1f).height(48.dp).testTag("lyrics_load_btn"),
                    ) {
                        Text("Load .LRC / .TXT")
                    }
                    if (!lyricsText.isNullOrBlank()) {
                        OutlinedButton(onClick = onClearLyrics, modifier = Modifier.height(48.dp)) {
                            Text("Clear")
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}
