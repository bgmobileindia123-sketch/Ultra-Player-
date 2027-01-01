package com.example.ui.screens

import android.graphics.Bitmap
import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeMute
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.BrightnessLow
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.ClosedCaptionDisabled
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import com.example.data.model.CinematicThemePreset
import com.example.data.model.MediaItemModel
import com.example.data.model.RotationMode
import com.example.data.model.SleepTimerOption
import com.example.data.model.VideoResizeMode
import com.example.ui.components.FormatUtils
import kotlin.math.roundToInt

data class CinematicPalette(
    val accent: Color,
    val accentSecondary: Color,
    val onAccent: Color,
    val glassFill: Color,
    val glassFillStrong: Color,
    val glassBorder: Color,
    val scrimTop: Color,
    val scrimBottom: Color,
    val badgeFill: Color,
    val trackBuffered: Color,
    val trackInactive: Color,
    val textPrimary: Color = Color.White,
    val textSecondary: Color = Color.White.copy(alpha = 0.74f),
)

fun resolveCinematicPalette(preset: CinematicThemePreset, customAccentHex: Long): CinematicPalette {
    val customAccent = Color(customAccentHex or 0xFF000000L)
    val customOnAccent = if (customAccent.luminance() > 0.45f) Color(0xFF050B14) else Color.White
    return when (preset) {
        CinematicThemePreset.AMOLED_BLACK -> CinematicPalette(
            accent = customAccent,
            accentSecondary = Color.White,
            onAccent = customOnAccent,
            glassFill = Color(0xD8000000),
            glassFillStrong = Color(0xF0050507),
            glassBorder = Color.White.copy(alpha = 0.16f),
            scrimTop = Color(0xEB000000),
            scrimBottom = Color(0xF2000000),
            badgeFill = Color(0xC8141418),
            trackBuffered = Color.White.copy(alpha = 0.34f),
            trackInactive = Color.White.copy(alpha = 0.18f),
        )
        CinematicThemePreset.DARK_GLASS -> CinematicPalette(
            accent = Color(0xFF00E5FF),
            accentSecondary = Color(0xFF60A5FA),
            onAccent = Color(0xFF04121A),
            glassFill = Color(0x99121826),
            glassFillStrong = Color(0xD90E1422),
            glassBorder = Color.White.copy(alpha = 0.22f),
            scrimTop = Color(0xB8050810),
            scrimBottom = Color(0xD9060913),
            badgeFill = Color(0x991C2436),
            trackBuffered = Color.White.copy(alpha = 0.40f),
            trackInactive = Color.White.copy(alpha = 0.22f),
        )
        CinematicThemePreset.TRANSPARENT_BLACK -> CinematicPalette(
            accent = Color.White,
            accentSecondary = Color(0xFFCBD5E1),
            onAccent = Color(0xFF090B10),
            glassFill = Color(0x66000000),
            glassFillStrong = Color(0xAD000000),
            glassBorder = Color.White.copy(alpha = 0.20f),
            scrimTop = Color(0x80000000),
            scrimBottom = Color(0xA6000000),
            badgeFill = Color(0x73000000),
            trackBuffered = Color.White.copy(alpha = 0.44f),
            trackInactive = Color.White.copy(alpha = 0.20f),
        )
        CinematicThemePreset.PREMIUM_BLUE -> CinematicPalette(
            accent = Color(0xFF38BDF8),
            accentSecondary = Color(0xFF6366F1),
            onAccent = Color(0xFF041224),
            glassFill = Color(0xA60A192F),
            glassFillStrong = Color(0xE0071226),
            glassBorder = Color(0xFF38BDF8).copy(alpha = 0.34f),
            scrimTop = Color(0xC2040D1C),
            scrimBottom = Color(0xDF050F21),
            badgeFill = Color(0xAD0F294A),
            trackBuffered = Color(0xFF7DD3FC).copy(alpha = 0.38f),
            trackInactive = Color.White.copy(alpha = 0.20f),
        )
        CinematicThemePreset.PURPLE_NEON -> CinematicPalette(
            accent = Color(0xFFC084FC),
            accentSecondary = Color(0xFFF472B6),
            onAccent = Color(0xFF1A072E),
            glassFill = Color(0xA6190D2E),
            glassFillStrong = Color(0xE0130926),
            glassBorder = Color(0xFFC084FC).copy(alpha = 0.38f),
            scrimTop = Color(0xC4110620),
            scrimBottom = Color(0xE0120724),
            badgeFill = Color(0xB3281447),
            trackBuffered = Color(0xFFE879F9).copy(alpha = 0.38f),
            trackInactive = Color.White.copy(alpha = 0.20f),
        )
        CinematicThemePreset.CUSTOM -> CinematicPalette(
            accent = customAccent,
            accentSecondary = customAccent.copy(alpha = 0.72f),
            onAccent = customOnAccent,
            glassFill = Color(0xA610141F),
            glassFillStrong = Color(0xDE0B0F1A),
            glassBorder = customAccent.copy(alpha = 0.38f),
            scrimTop = Color(0xBF070A12),
            scrimBottom = Color(0xDE070A12),
            badgeFill = customAccent.copy(alpha = 0.22f),
            trackBuffered = customAccent.copy(alpha = 0.38f),
            trackInactive = Color.White.copy(alpha = 0.22f),
        )
    }
}

@Composable
fun GlassCircleButton(
    icon: ImageVector,
    contentDescription: String,
    palette: CinematicPalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    iconSize: Dp = 20.dp,
    active: Boolean = false,
    enabled: Boolean = true,
    label: String? = null,
    testTag: String? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.90f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "glassBtnScale",
    )
    val bgColor = when {
        !enabled -> palette.glassFill.copy(alpha = 0.32f)
        active -> palette.accent.copy(alpha = 0.28f)
        else -> palette.glassFill
    }
    val borderColor = when {
        !enabled -> Color.White.copy(alpha = 0.08f)
        active -> palette.accent.copy(alpha = 0.85f)
        else -> palette.glassBorder
    }
    val tintColor = when {
        !enabled -> Color.White.copy(alpha = 0.35f)
        active -> palette.accent
        else -> palette.textPrimary
    }

    Box(
        modifier = modifier
            .scale(scale)
            .size(size.coerceAtLeast(48.dp))
            .clip(CircleShape)
            .background(bgColor)
            .border(1.dp, borderColor, CircleShape)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (label != null) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(icon, contentDescription = contentDescription, tint = tintColor, modifier = Modifier.size(iconSize))
                Text(
                    text = label,
                    fontSize = 8.sp,
                    lineHeight = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = tintColor,
                    maxLines = 1,
                )
            }
        } else {
            Icon(icon, contentDescription = contentDescription, tint = tintColor, modifier = Modifier.size(iconSize))
        }
    }
}

@Composable
fun GlassBadge(
    text: String,
    palette: CinematicPalette,
    highlighted: Boolean = false,
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = if (highlighted) palette.accent.copy(alpha = 0.22f) else palette.badgeFill,
        modifier = Modifier.border(
            width = 0.8.dp,
            color = if (highlighted) palette.accent.copy(alpha = 0.65f) else palette.glassBorder,
            shape = RoundedCornerShape(6.dp),
        ),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = if (highlighted) palette.accent else palette.textPrimary,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}

@Composable
fun CinematicTopHeader(
    video: MediaItemModel,
    resolutionBadge: String,
    formatBadge: String,
    audioTrackCount: Int,
    palette: CinematicPalette,
    onBack: () -> Unit,
    onOpenMenu: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val textShadow = Shadow(
        color = Color.Black.copy(alpha = 0.78f),
        offset = Offset(0f, 1.5f),
        blurRadius = 5f,
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        GlassCircleButton(
            icon = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = "Back",
            palette = palette.copy(glassFill = Color.Black.copy(alpha = 0.30f)),
            onClick = onBack,
            size = 48.dp,
            iconSize = 20.dp,
            testTag = "cinematic_back_btn",
        )
        Column(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
            Text(
                text = video.title,
                style = MaterialTheme.typography.titleMedium.copy(shadow = textShadow),
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (resolutionBadge.isNotBlank() || formatBadge.isNotBlank() || audioTrackCount > 1) {
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (resolutionBadge.isNotBlank()) {
                        GlassBadge(text = resolutionBadge, palette = palette, highlighted = true)
                    }
                    if (formatBadge.isNotBlank()) {
                        GlassBadge(text = formatBadge, palette = palette)
                    }
                    if (audioTrackCount > 1) {
                        GlassBadge(text = "$audioTrackCount AUD", palette = palette)
                    }
                }
            }
        }

        GlassCircleButton(
            icon = Icons.Rounded.MoreVert,
            contentDescription = "Three dot menu",
            palette = palette.copy(glassFill = Color.Black.copy(alpha = 0.30f)),
            onClick = onOpenMenu,
            size = 48.dp,
            iconSize = 22.dp,
            testTag = "cinematic_menu_btn",
        )
    }
}

@Composable
fun CinematicCenterPanel(
    isPlaying: Boolean,
    hasPrevious: Boolean,
    hasNext: Boolean,
    seekStepSec: Int,
    palette: CinematicPalette,
    onPrevious: () -> Unit,
    onRewind: () -> Unit,
    onTogglePlay: () -> Unit,
    onForward: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val playInteraction = remember { MutableInteractionSource() }
    val playPressed by playInteraction.collectIsPressedAsState()
    val playScale by animateFloatAsState(
        targetValue = if (playPressed) 0.90f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "centerPlayScale",
    )

    val softPalette = palette.copy(
        glassFill = Color.Black.copy(alpha = 0.28f),
        glassBorder = Color.White.copy(alpha = 0.26f),
    )

    Row(
        modifier = modifier
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlassCircleButton(
            icon = Icons.Rounded.SkipPrevious,
            contentDescription = "Previous video",
            palette = softPalette,
            enabled = hasPrevious,
            onClick = onPrevious,
            size = 48.dp,
            iconSize = 24.dp,
            testTag = "cinematic_prev_btn",
        )
        GlassCircleButton(
            icon = Icons.Rounded.Replay10,
            contentDescription = "Rewind ${seekStepSec}s",
            palette = softPalette,
            onClick = onRewind,
            size = 52.dp,
            iconSize = 24.dp,
            label = "${seekStepSec}s",
            testTag = "cinematic_rew_btn",
        )
        // Large Circular Glass Play/Pause Button with subtle glow rim
        Box(
            modifier = Modifier
                .scale(playScale)
                .size(72.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        listOf(
                            palette.accent.copy(alpha = 0.88f),
                            palette.accentSecondary.copy(alpha = 0.78f),
                        ),
                    ),
                )
                .border(1.8.dp, Color.White.copy(alpha = 0.55f), CircleShape)
                .testTag("cinematic_play_pause_btn")
                .clickable(
                    interactionSource = playInteraction,
                    indication = null,
                    onClick = onTogglePlay,
                ),
            contentAlignment = Alignment.Center,
        ) {
            AnimatedContent(
                targetState = isPlaying,
                transitionSpec = { (fadeIn(tween(150)) + scaleIn(tween(150))) togetherWith (fadeOut(tween(120)) + scaleOut(tween(120))) },
                label = "playIconMorph",
            ) { playing ->
                Icon(
                    imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (playing) "Pause" else "Play",
                    tint = palette.onAccent,
                    modifier = Modifier.size(38.dp),
                )
            }
        }
        GlassCircleButton(
            icon = Icons.Rounded.Forward10,
            contentDescription = "Forward ${seekStepSec}s",
            palette = softPalette,
            onClick = onForward,
            size = 52.dp,
            iconSize = 24.dp,
            label = "${seekStepSec}s",
            testTag = "cinematic_ff_btn",
        )
        GlassCircleButton(
            icon = Icons.Rounded.SkipNext,
            contentDescription = "Next video",
            palette = softPalette,
            enabled = hasNext,
            onClick = onNext,
            size = 48.dp,
            iconSize = 24.dp,
            testTag = "cinematic_next_btn",
        )
    }
}

@Composable
private fun QuickSliderCompactCircle(
    icon: ImageVector? = null,
    circleText: String? = null,
    contentDescription: String,
    palette: CinematicPalette,
    active: Boolean = false,
    iconRotationDeg: Float = 0f,
    testTag: String,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "quickCompactBtnScale",
    )
    val bgColor = if (active) palette.accent.copy(alpha = 0.46f) else Color.Black.copy(alpha = 0.44f)
    val borderColor = if (active) palette.accent.copy(alpha = 0.92f) else Color.White.copy(alpha = 0.24f)

    Box(
        modifier = Modifier
            .size(48.dp)
            .scale(scale)
            .clip(CircleShape)
            .testTag(testTag)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(bgColor)
                .border(if (active) 1.4.dp else 1.dp, borderColor, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (circleText != null) {
                Text(
                    text = circleText,
                    style = TextStyle(
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 1,
                    softWrap = false,
                )
            } else if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = Color.White,
                    modifier = Modifier
                        .size(20.dp)
                        .graphicsLayer { rotationZ = iconRotationDeg },
                )
            }
        }
    }
}

@Composable
private fun QuickSliderCircleItem(
    icon: ImageVector? = null,
    circleText: String? = null,
    label: String,
    contentDescription: String,
    palette: CinematicPalette,
    active: Boolean = false,
    enabled: Boolean = true,
    testTag: String,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.90f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "quickSliderBtnScale",
    )
    val bgColor = when {
        !enabled -> Color.Black.copy(alpha = 0.20f)
        active -> palette.accent.copy(alpha = 0.44f)
        else -> Color.Black.copy(alpha = 0.40f)
    }
    val borderColor = when {
        !enabled -> Color.White.copy(alpha = 0.12f)
        active -> palette.accent.copy(alpha = 0.92f)
        else -> Color.White.copy(alpha = 0.26f)
    }
    val contentTint = if (enabled) Color.White else Color.White.copy(alpha = 0.40f)
    val labelShadow = Shadow(
        color = Color.Black.copy(alpha = 0.90f),
        offset = Offset(0f, 1.2f),
        blurRadius = 4f,
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .scale(scale)
            .widthIn(min = 56.dp)
            .clip(RoundedCornerShape(14.dp))
            .testTag(testTag)
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 2.dp, vertical = 2.dp),
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(bgColor)
                .border(if (active) 1.5.dp else 1.dp, borderColor, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (circleText != null) {
                Text(
                    text = circleText,
                    style = TextStyle(
                        color = contentTint,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 1,
                    softWrap = false,
                )
            } else if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = contentTint,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            style = TextStyle(
                color = contentTint,
                fontSize = 10.sp,
                lineHeight = 12.sp,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                shadow = labelShadow,
            ),
            maxLines = 1,
            softWrap = false,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun CinematicQuickControlsSlider(
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    listState: LazyListState = rememberLazyListState(),
    isMuted: Boolean,
    brightness: Float,
    volume: Float,
    playbackSpeed: Float,
    rotationMode: RotationMode,
    resizeMode: VideoResizeMode,
    zoomScale: Float,
    audioTrackCount: Int,
    subtitlesEnabled: Boolean,
    pipSupported: Boolean,
    isFullscreen: Boolean,
    repeatMode: Int,
    sleepOption: SleepTimerOption,
    sleepRemainingSec: Int,
    loopStartMs: Long?,
    loopEndMs: Long?,
    palette: CinematicPalette,
    onLockClick: () -> Unit,
    onToggleMute: () -> Unit,
    onAudioOutputClick: () -> Unit,
    onSpeedClick: () -> Unit,
    onBrightnessClick: () -> Unit,
    onVolumeClick: () -> Unit,
    onScreenshotClick: () -> Unit,
    onRotationClick: () -> Unit,
    onAspectRatioClick: () -> Unit,
    onZoomClick: () -> Unit,
    onAudioTrackClick: () -> Unit,
    onSubtitleClick: () -> Unit,
    onPipClick: () -> Unit,
    onFullscreenClick: () -> Unit,
    onRepeatClick: () -> Unit,
    onSleepTimerClick: () -> Unit,
    onAbRepeatClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val speedLabel = if (playbackSpeed % 1f == 0f) {
        "${playbackSpeed.toInt()}X"
    } else {
        "${"%.2f".format(playbackSpeed).trimEnd('0').trimEnd('.')}X"
    }
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "sliderChevronRotation",
    )

    // Floating transparent quick-controls slider: compact icons + '>' when collapsed,
    // expands horizontally into full scrollable icon+label row with pinned '<' collapse button.
    AnimatedContent(
        targetState = expanded,
        transitionSpec = {
            (fadeIn(tween(180)) + expandHorizontally(tween(220), expandFrom = Alignment.Start)) togetherWith
                (fadeOut(tween(140)) + shrinkHorizontally(tween(180), shrinkTowards = Alignment.Start))
        },
        label = "quickSliderExpandCollapse",
        modifier = modifier
            .fillMaxWidth()
            .testTag("cinematic_top_quick_slider"),
    ) { isExpanded ->
        if (!isExpanded) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                QuickSliderCompactCircle(
                    icon = if (isMuted || volume <= 0.01f) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = if (isMuted) "Unmute audio" else "Mute audio",
                    palette = palette,
                    active = isMuted,
                    testTag = "slider_compact_mute",
                    onClick = onToggleMute,
                )
                QuickSliderCompactCircle(
                    icon = Icons.Rounded.Headphones,
                    contentDescription = "Audio output device",
                    palette = palette,
                    testTag = "slider_compact_audio_output",
                    onClick = onAudioOutputClick,
                )
                QuickSliderCompactCircle(
                    circleText = speedLabel,
                    contentDescription = "Playback speed $speedLabel",
                    palette = palette,
                    active = kotlin.math.abs(playbackSpeed - 1f) > 0.01f,
                    testTag = "slider_compact_speed",
                    onClick = onSpeedClick,
                )
                QuickSliderCompactCircle(
                    icon = Icons.Rounded.ChevronRight,
                    contentDescription = "Expand quick controls",
                    palette = palette,
                    iconRotationDeg = chevronRotation,
                    testTag = "slider_expand_toggle",
                    onClick = onToggleExpanded,
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 6.dp),
                verticalAlignment = Alignment.Top,
            ) {
                LazyRow(
                    state = listState,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(start = 10.dp, end = 6.dp, top = 2.dp, bottom = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    item(key = "lock") {
                        QuickSliderCircleItem(
                            icon = Icons.Rounded.Lock,
                            label = "Lock",
                            contentDescription = "Screen lock",
                            palette = palette,
                            testTag = "slider_lock",
                            onClick = onLockClick,
                        )
                    }
                    item(key = "ab_repeat") {
                        val abLabel = when {
                            loopStartMs != null && loopEndMs != null -> "A-B On"
                            loopStartMs != null -> "Set B"
                            else -> "A-B Repeat"
                        }
                        QuickSliderCircleItem(
                            icon = Icons.Rounded.Replay,
                            label = abLabel,
                            contentDescription = "A-B repeat",
                            palette = palette,
                            active = loopStartMs != null,
                            testTag = "slider_ab_repeat",
                            onClick = onAbRepeatClick,
                        )
                    }
                    item(key = "pip") {
                        QuickSliderCircleItem(
                            icon = Icons.Rounded.PictureInPictureAlt,
                            label = "Pop-up",
                            contentDescription = if (pipSupported) "Picture in picture" else "PiP unsupported",
                            palette = palette,
                            enabled = pipSupported,
                            testTag = "slider_pip",
                            onClick = onPipClick,
                        )
                    }
                    item(key = "rotation") {
                        val rotLabel = when (rotationMode) {
                            RotationMode.AUTO -> "Rotate"
                            RotationMode.LANDSCAPE -> "Landscape"
                            RotationMode.PORTRAIT -> "Portrait"
                        }
                        QuickSliderCircleItem(
                            icon = Icons.Rounded.ScreenRotation,
                            label = rotLabel,
                            contentDescription = "Screen rotation ${rotationMode.label}",
                            palette = palette,
                            active = rotationMode != RotationMode.AUTO,
                            testTag = "slider_rotation",
                            onClick = onRotationClick,
                        )
                    }
                    item(key = "mute") {
                        QuickSliderCircleItem(
                            icon = if (isMuted || volume <= 0.01f) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                            label = if (isMuted) "Unmute" else "Mute",
                            contentDescription = if (isMuted) "Unmute audio" else "Mute audio",
                            palette = palette,
                            active = isMuted,
                            testTag = "slider_mute",
                            onClick = onToggleMute,
                        )
                    }
                    item(key = "audio_output") {
                        QuickSliderCircleItem(
                            icon = Icons.Rounded.Headphones,
                            label = "Output",
                            contentDescription = "Audio output device",
                            palette = palette,
                            testTag = "slider_audio_output",
                            onClick = onAudioOutputClick,
                        )
                    }
                    item(key = "speed") {
                        QuickSliderCircleItem(
                            circleText = speedLabel,
                            label = "Speed",
                            contentDescription = "Playback speed $speedLabel",
                            palette = palette,
                            active = kotlin.math.abs(playbackSpeed - 1f) > 0.01f,
                            testTag = "slider_speed",
                            onClick = onSpeedClick,
                        )
                    }
                    item(key = "brightness") {
                        QuickSliderCircleItem(
                            icon = if (brightness < 0.45f) Icons.Rounded.BrightnessLow else Icons.Rounded.BrightnessHigh,
                            label = "${(brightness * 100).roundToInt()}%",
                            contentDescription = "Brightness ${(brightness * 100).roundToInt()}%",
                            palette = palette,
                            testTag = "slider_brightness",
                            onClick = onBrightnessClick,
                        )
                    }
        item(key = "volume") {
            val volIcon = when {
                isMuted || volume <= 0.01f -> Icons.AutoMirrored.Rounded.VolumeMute
                volume < 0.5f -> Icons.AutoMirrored.Rounded.VolumeDown
                else -> Icons.AutoMirrored.Rounded.VolumeUp
            }
            QuickSliderCircleItem(
                icon = volIcon,
                label = "${(volume * 100).roundToInt()}%",
                contentDescription = "Volume ${(volume * 100).roundToInt()}%",
                palette = palette,
                active = !isMuted && volume > 0.85f,
                testTag = "slider_volume",
                onClick = onVolumeClick,
            )
        }
        item(key = "screenshot") {
            QuickSliderCircleItem(
                icon = Icons.Rounded.CameraAlt,
                label = "Shot",
                contentDescription = "Take screenshot",
                palette = palette,
                testTag = "slider_screenshot",
                onClick = onScreenshotClick,
            )
        }
        item(key = "aspect") {
            QuickSliderCircleItem(
                icon = Icons.Rounded.AspectRatio,
                label = resizeMode.label,
                contentDescription = "Aspect ratio ${resizeMode.label}",
                palette = palette,
                active = resizeMode != VideoResizeMode.FIT,
                testTag = "slider_aspect",
                onClick = onAspectRatioClick,
            )
        }
        item(key = "zoom") {
            QuickSliderCircleItem(
                icon = Icons.Rounded.ZoomIn,
                label = if (zoomScale > 1.05f) "${"%.1f".format(zoomScale)}x" else "Zoom",
                contentDescription = "Zoom ${(zoomScale * 100).roundToInt()}%",
                palette = palette,
                active = zoomScale > 1.05f,
                testTag = "slider_zoom",
                onClick = onZoomClick,
            )
        }
        item(key = "audio_track") {
            QuickSliderCircleItem(
                icon = Icons.Rounded.Audiotrack,
                label = "Audio",
                contentDescription = "Audio track",
                palette = palette,
                active = audioTrackCount > 1,
                testTag = "slider_audio_track",
                onClick = onAudioTrackClick,
            )
        }
        item(key = "subtitle") {
            QuickSliderCircleItem(
                icon = if (subtitlesEnabled) Icons.Rounded.ClosedCaption else Icons.Rounded.ClosedCaptionDisabled,
                label = "Subtitle",
                contentDescription = "Subtitles",
                palette = palette,
                active = subtitlesEnabled,
                testTag = "slider_subtitle",
                onClick = onSubtitleClick,
            )
        }
        item(key = "fullscreen") {
            QuickSliderCircleItem(
                icon = if (isFullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                label = if (isFullscreen) "Exit Full" else "Full",
                contentDescription = if (isFullscreen) "Exit fullscreen" else "Enter fullscreen",
                palette = palette,
                active = isFullscreen,
                testTag = "slider_fullscreen",
                onClick = onFullscreenClick,
            )
        }
        item(key = "repeat") {
            val repIcon = if (repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat
            val repLabel = when (repeatMode) {
                Player.REPEAT_MODE_ONE -> "Rep 1"
                Player.REPEAT_MODE_ALL -> "Rep All"
                else -> "Repeat"
            }
            QuickSliderCircleItem(
                icon = repIcon,
                label = repLabel,
                contentDescription = repLabel,
                palette = palette,
                active = repeatMode != Player.REPEAT_MODE_OFF,
                testTag = "slider_repeat",
                onClick = onRepeatClick,
            )
        }
        item(key = "sleep") {
            val sleepLabel = when {
                sleepOption == SleepTimerOption.END_OF_MEDIA -> "End"
                sleepOption != SleepTimerOption.OFF && sleepRemainingSec > 0 -> "${(sleepRemainingSec + 59) / 60}m"
                sleepOption != SleepTimerOption.OFF -> "${sleepOption.minutes}m"
                else -> "Sleep"
            }
            QuickSliderCircleItem(
                icon = Icons.Rounded.Bedtime,
                label = sleepLabel,
                contentDescription = "Sleep timer",
                palette = palette,
                active = sleepOption != SleepTimerOption.OFF,
                testTag = "slider_sleep",
                onClick = onSleepTimerClick,
            )
        }
    }
                QuickSliderCompactCircle(
                    icon = Icons.Rounded.ChevronRight,
                    contentDescription = "Collapse quick controls",
                    palette = palette,
                    iconRotationDeg = chevronRotation,
                    testTag = "slider_expand_toggle",
                    onClick = onToggleExpanded,
                )
            }
        }
    }
}

@Composable
fun CinematicBottomPanel(
    positionMs: Long,
    bufferedMs: Long,
    durationMs: Long,
    seekPreviewMs: Long?,
    seekThumbnail: Bitmap?,
    showSeekThumbnail: Boolean,
    showRemainingTime: Boolean,
    playbackSpeed: Float,
    repeatMode: Int,
    loopStartMs: Long?,
    loopEndMs: Long?,
    autoPlayNext: Boolean,
    palette: CinematicPalette,
    onToggleRemaining: () -> Unit,
    onSeekPreview: (Long) -> Unit,
    onSeekCommit: (Long) -> Unit,
    onSpeedClick: () -> Unit,
    onRepeatClick: () -> Unit,
    onAbLoopClick: () -> Unit,
    onAutoNextToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activePos = seekPreviewMs ?: positionMs
    val progressFrac = if (durationMs > 0L) (activePos.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
    val bufferedFrac = if (durationMs > 0L) (bufferedMs.toFloat() / durationMs.toFloat()).coerceIn(progressFrac, 1f) else 0f
    val loopAFrac = if (durationMs > 0L && loopStartMs != null) (loopStartMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else null
    val loopBFrac = if (durationMs > 0L && loopEndMs != null) (loopEndMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else null

    Column(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // Floating Seek Thumbnail Preview positioned dynamically above the seek thumb
        if (seekPreviewMs != null && durationMs > 0L) {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val density = LocalDensity.current
                val thumbCardWidth = if (showSeekThumbnail) 156.dp else 92.dp
                val maxOffsetPx = with(density) { (maxWidth - thumbCardWidth).coerceAtLeast(0.dp).toPx() }
                val targetX = (progressFrac * maxOffsetPx).roundToInt().coerceIn(0, maxOffsetPx.roundToInt())

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.glassFillStrong,
                    modifier = Modifier
                        .offset { IntOffset(targetX, 0) }
                        .width(thumbCardWidth)
                        .border(1.2.dp, palette.accent.copy(alpha = 0.72f), RoundedCornerShape(14.dp)),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        if (showSeekThumbnail) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(84.dp)
                                    .clip(RoundedCornerShape(topStart = 13.dp, topEnd = 13.dp))
                                    .background(Color.Black),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (seekThumbnail != null && !seekThumbnail.isRecycled) {
                                    Image(
                                        bitmap = seekThumbnail.asImageBitmap(),
                                        contentDescription = "Seek preview frame",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    CircularProgressIndicator(
                                        color = palette.accent,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }
                        Text(
                            text = FormatUtils.formatDuration(seekPreviewMs),
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.accent,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }
        }

        // Transparent floating bottom seekbar — NO solid black rectangle or toolbar.
        val timeShadow = Shadow(
            color = Color.Black.copy(alpha = 0.82f),
            offset = Offset(0f, 1.2f),
            blurRadius = 4f,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = FormatUtils.formatDuration(activePos),
                style = MaterialTheme.typography.labelMedium.copy(shadow = timeShadow),
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
            )

            CinematicBufferedSeekbar(
                progressFrac = progressFrac,
                bufferedFrac = bufferedFrac,
                loopAFrac = loopAFrac,
                loopBFrac = loopBFrac,
                isDragging = seekPreviewMs != null,
                durationMs = durationMs,
                palette = palette,
                onSeekPreview = onSeekPreview,
                onSeekCommit = onSeekCommit,
                modifier = Modifier.weight(1f).testTag("cinematic_seekbar"),
            )

            val rightLabel = if (showRemainingTime && durationMs > 0L) {
                "-${FormatUtils.formatDuration((durationMs - activePos).coerceAtLeast(0L))}"
            } else {
                FormatUtils.formatDuration(durationMs)
            }
            Text(
                text = rightLabel,
                style = MaterialTheme.typography.labelMedium.copy(shadow = timeShadow),
                color = if (showRemainingTime) palette.accent else Color.White,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onToggleRemaining)
                    .padding(horizontal = 4.dp, vertical = 6.dp),
            )
        }
    }
}

@Composable
private fun CinematicBufferedSeekbar(
    progressFrac: Float,
    bufferedFrac: Float,
    loopAFrac: Float?,
    loopBFrac: Float?,
    isDragging: Boolean,
    durationMs: Long,
    palette: CinematicPalette,
    onSeekPreview: (Long) -> Unit,
    onSeekCommit: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val thumbRadius by animateFloatAsState(
        targetValue = if (isDragging) 9.5f else 6.5f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "seekThumbRadius",
    )
    Box(
        modifier = modifier
            .height(36.dp)
            .pointerInput(durationMs) {
                if (durationMs <= 0L) return@pointerInput
                detectTapGestures { offset ->
                    val frac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                    onSeekCommit((frac * durationMs).toLong())
                }
            }
            .pointerInput(durationMs) {
                if (durationMs <= 0L) return@pointerInput
                var lastFrac = 0f
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        lastFrac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                        onSeekPreview((lastFrac * durationMs).toLong())
                    },
                    onDragEnd = { onSeekCommit((lastFrac * durationMs).toLong()) },
                    onDragCancel = { onSeekCommit((lastFrac * durationMs).toLong()) },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        lastFrac = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                        onSeekPreview((lastFrac * durationMs).toLong())
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxWidth().height(24.dp)) {
            val centerY = size.height / 2f
            val trackH = if (isDragging) 6.dp.toPx() else 4.dp.toPx()
            val top = centerY - trackH / 2f
            val r = CornerRadius(trackH / 2f, trackH / 2f)

            // Inactive background track
            drawRoundRect(
                color = palette.trackInactive,
                topLeft = Offset(0f, top),
                size = Size(size.width, trackH),
                cornerRadius = r,
            )
            // Buffered track
            if (bufferedFrac > 0f) {
                drawRoundRect(
                    color = palette.trackBuffered,
                    topLeft = Offset(0f, top),
                    size = Size(size.width * bufferedFrac, trackH),
                    cornerRadius = r,
                )
            }
            // Active played track
            if (progressFrac > 0f) {
                drawRoundRect(
                    brush = Brush.horizontalGradient(listOf(palette.accent, palette.accentSecondary)),
                    topLeft = Offset(0f, top),
                    size = Size(size.width * progressFrac, trackH),
                    cornerRadius = r,
                )
            }
            // A-B Loop markers
            if (loopAFrac != null && loopBFrac != null && loopBFrac > loopAFrac) {
                drawRoundRect(
                    color = Color(0xFFFFC107).copy(alpha = 0.55f),
                    topLeft = Offset(size.width * loopAFrac, top - 2.dp.toPx()),
                    size = Size(size.width * (loopBFrac - loopAFrac), trackH + 4.dp.toPx()),
                    cornerRadius = r,
                )
            }
            loopAFrac?.let {
                drawCircle(Color(0xFFFFC107), radius = 4.dp.toPx(), center = Offset(size.width * it, centerY))
            }
            loopBFrac?.let {
                drawCircle(Color(0xFFFFC107), radius = 4.dp.toPx(), center = Offset(size.width * it, centerY))
            }
            // Glowing Thumb
            val thumbX = (size.width * progressFrac).coerceIn(0f, size.width)
            drawCircle(
                color = palette.accent.copy(alpha = 0.30f),
                radius = (thumbRadius + 5f).dp.toPx(),
                center = Offset(thumbX, centerY),
            )
            drawCircle(
                color = palette.accent,
                radius = thumbRadius.dp.toPx(),
                center = Offset(thumbX, centerY),
            )
            drawCircle(
                color = Color.White,
                radius = (thumbRadius * 0.42f).dp.toPx(),
                center = Offset(thumbX, centerY),
            )
        }
    }
}

@Composable
private fun CinematicActionPill(
    icon: ImageVector,
    label: String,
    active: Boolean,
    palette: CinematicPalette,
    onClick: () -> Unit,
    testTag: String,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (active) palette.accent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.08f),
        modifier = Modifier
            .heightIn(min = 48.dp)
            .border(
                width = 0.8.dp,
                color = if (active) palette.accent.copy(alpha = 0.72f) else Color.White.copy(alpha = 0.14f),
                shape = RoundedCornerShape(14.dp),
            )
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = if (active) palette.accent else palette.textPrimary,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (active) palette.accent else palette.textPrimary,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun VerticalLevelMeter(
    icon: ImageVector,
    label: String,
    level: Float,
    palette: CinematicPalette,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = palette.glassFillStrong,
        modifier = modifier
            .border(1.dp, palette.glassBorder, RoundedCornerShape(22.dp)),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(icon, contentDescription = label, tint = palette.accent, modifier = Modifier.size(20.dp))
            Box(
                modifier = Modifier
                    .width(8.dp)
                    .height(104.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.20f)),
                contentAlignment = Alignment.BottomCenter,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(level.coerceIn(0f, 1f))
                        .clip(CircleShape)
                        .background(
                            Brush.verticalGradient(listOf(palette.accent, palette.accentSecondary)),
                        ),
                )
            }
            Text(
                text = "${(level.coerceIn(0f, 1f) * 100).roundToInt()}%",
                style = MaterialTheme.typography.labelSmall,
                color = palette.textPrimary,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
fun DoubleTapRippleBadge(
    side: Int, // -1 left, 0 center, 1 right
    seconds: Int,
    palette: CinematicPalette,
    modifier: Modifier = Modifier,
) {
    val icon = when (side) {
        -1 -> Icons.Rounded.FastRewind
        1 -> Icons.Rounded.FastForward
        else -> Icons.Rounded.PlayArrow
    }
    val text = when (side) {
        -1 -> "-${seconds}s"
        1 -> "+${seconds}s"
        else -> "Play / Pause"
    }
    Surface(
        shape = CircleShape,
        color = palette.glassFillStrong.copy(alpha = 0.85f),
        modifier = modifier
            .size(110.dp)
            .border(1.5.dp, palette.accent.copy(alpha = 0.72f), CircleShape),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(icon, contentDescription = text, tint = palette.accent, modifier = Modifier.size(34.dp))
            Text(text, style = MaterialTheme.typography.labelMedium, color = Color.White, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun VideoEndNextCard(
    nextVideo: MediaItemModel?,
    countdownSec: Int,
    palette: CinematicPalette,
    onPlayNext: () -> Unit,
    onReplay: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = palette.glassFillStrong,
        modifier = modifier
            .widthIn(max = 360.dp)
            .padding(24.dp)
            .border(1.2.dp, palette.accent.copy(alpha = 0.65f), RoundedCornerShape(24.dp)),
    ) {
        Column(
            modifier = Modifier.padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = if (nextVideo != null) "Up Next in ${countdownSec}s" else "Playback Complete",
                style = MaterialTheme.typography.titleLarge,
                color = palette.accent,
                fontWeight = FontWeight.Bold,
            )
            if (nextVideo != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color.White.copy(alpha = 0.08f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = nextVideo.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val info = listOfNotNull(
                            nextVideo.extension.takeIf { it.isNotBlank() },
                            nextVideo.resolutionLabel.takeIf { it.isNotBlank() },
                            FormatUtils.formatDuration(nextVideo.durationMs).takeIf { nextVideo.durationMs > 0L },
                        ).joinToString(" • ")
                        if (info.isNotBlank()) {
                            Text(info, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                        }
                    }
                }
                Button(
                    onClick = onPlayNext,
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.onAccent),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("cinematic_end_next_btn"),
                ) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Play Next Now", fontWeight = FontWeight.Bold)
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onReplay,
                    modifier = Modifier.weight(1f).height(48.dp).testTag("cinematic_end_replay_btn"),
                ) {
                    Icon(Icons.Rounded.Replay, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Replay", color = Color.White)
                }
                OutlinedButton(
                    onClick = onClose,
                    modifier = Modifier.weight(1f).height(48.dp),
                ) {
                    Text("Close", color = Color.White)
                }
            }
        }
    }
}
