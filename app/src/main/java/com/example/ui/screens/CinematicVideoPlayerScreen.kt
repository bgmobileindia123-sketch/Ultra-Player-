package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.LruCache
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import com.example.data.model.ActiveVideoRequest
import com.example.data.model.AudioTrackOption
import com.example.data.model.CinematicThemePreset
import com.example.data.model.MediaItemModel
import com.example.data.model.NotchMode
import com.example.data.model.RotationMode
import com.example.data.model.SleepTimerOption
import com.example.data.model.SubtitleTrackOption
import com.example.data.model.VideoResizeMode
import com.example.data.model.VideoTrackInfo
import com.example.data.prefs.UserSettings
import com.example.player.AudioFxManager
import com.example.player.AudioFxSettings
import com.example.player.DecoderMode
import com.example.player.MediaCodecSupport
import com.example.player.PlaybackErrorInfo
import com.example.player.SyncOffsets
import com.example.ui.components.AudioTracksDialog
import com.example.ui.components.CodecDiagnosticsDialog
import com.example.ui.components.DecoderModeDialog
import com.example.ui.components.EqualizerDialog
import com.example.ui.components.FormatUtils
import com.example.ui.components.PlaybackSpeedDialog
import com.example.ui.components.SleepTimerDialog
import com.example.ui.components.SubtitleStyleDialog
import com.example.ui.components.SubtitleTracksDialog
import com.example.ui.components.SyncDelayDialog
import com.example.ui.components.TrackInfoDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(UnstableApi::class)
@Composable
fun CinematicVideoPlayerScreen(
    request: ActiveVideoRequest,
    userSettings: UserSettings,
    isInPipMode: Boolean = false,
    onDecoderModeChange: (DecoderMode) -> Unit = {},
    onAudioFxChange: (AudioFxSettings) -> Unit = {},
    onSubtitleStyleChange: (Float?, Long?, Long?, Int?, Float?, String?) -> Unit = { _, _, _, _, _, _ -> },
    onAutoPlayNextChange: (Boolean) -> Unit = {},
    onKeepScreenOnChange: (Boolean) -> Unit = {},
    onGesturesEnabledChange: (Boolean) -> Unit = {},
    onGestureSensitivityChange: (Float) -> Unit = {},
    onDoubleTapSecondsChange: (Int) -> Unit = {},
    onCinematicThemeChange: (CinematicThemePreset) -> Unit = {},
    onLeftPanelToggle: (Boolean) -> Unit = {},
    onRightPanelToggle: (Boolean) -> Unit = {},
    onSeekThumbnailToggle: (Boolean) -> Unit = {},
    onSwitchToClassicUi: () -> Unit = {},
    onAspectRatioChange: (Float) -> Unit = {},
    onPlayingStateChange: (Boolean) -> Unit = {},
    onPlayInBackground: (MediaItemModel, Long) -> Unit = { _, _ -> },
    onShare: (MediaItemModel) -> Unit,
    onSaveProgress: (MediaItemModel, Long, Long) -> Unit,
    onEnterPip: () -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val activity = context as? Activity
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVolume = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }

    val palette = remember(userSettings.cinematicTheme, userSettings.customAccentHex) {
        resolveCinematicPalette(userSettings.cinematicTheme, userSettings.customAccentHex)
    }

    var currentIndex by remember(request) {
        mutableIntStateOf(
            request.queue.indexOfFirst { it.key == request.media.key }.coerceAtLeast(0),
        )
    }
    val currentVideo = request.queue.getOrNull(currentIndex) ?: request.media
    val nextVideo = if (currentIndex + 1 < request.queue.size) request.queue[currentIndex + 1] else null

    // Playback state
    var isPlaying by remember { mutableStateOf(true) }
    var isBuffering by remember { mutableStateOf(false) }
    var isEnded by remember { mutableStateOf(false) }
    var endCountdownSec by remember { mutableIntStateOf(5) }
    var positionMs by remember { mutableLongStateOf(request.startPositionMs) }
    var bufferedMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(currentVideo.durationMs) }
    var showRemainingTime by remember { mutableStateOf(false) }
    var controlsVisible by remember { mutableStateOf(true) }
    var isLocked by remember { mutableStateOf(false) }
    var playbackSpeed by remember { mutableFloatStateOf(userSettings.defaultPlaybackSpeed) }
    var tempSpeedActive by remember { mutableStateOf(false) }
    var savedSpeedBeforeHold by remember { mutableFloatStateOf(userSettings.defaultPlaybackSpeed) }
    var repeatMode by remember { mutableIntStateOf(Player.REPEAT_MODE_OFF) }
    var shuffleEnabled by remember { mutableStateOf(false) }

    // A-B Loop
    var loopStartMs by remember(currentVideo.key) { mutableStateOf<Long?>(null) }
    var loopEndMs by remember(currentVideo.key) { mutableStateOf<Long?>(null) }

    // Display / Zoom / Pan / Rotation
    var resizeMode by remember { mutableStateOf(VideoResizeMode.FIT) }
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var panX by remember { mutableFloatStateOf(0f) }
    var panY by remember { mutableFloatStateOf(0f) }
    var rotationMode by remember {
        mutableStateOf(if (userSettings.cinematicAutoLandscape) RotationMode.LANDSCAPE else RotationMode.AUTO)
    }
    var decoderMode by remember { mutableStateOf(userSettings.decoderMode) }
    var isAutoFallbackActive by remember { mutableStateOf(false) }
    var attemptedSwFallbackForKey by remember { mutableStateOf<String?>(null) }
    var errorInfo by remember { mutableStateOf<PlaybackErrorInfo?>(null) }
    var resumeOnRebuildMs by remember { mutableLongStateOf(request.startPositionMs) }
    var playerViewRef by remember { mutableStateOf<PlayerView?>(null) }

    // Sync offsets
    val syncOffsets = remember { SyncOffsets() }
    var audioDelayMs by remember { mutableLongStateOf(0L) }
    var subtitleDelayMs by remember { mutableLongStateOf(0L) }

    // Tracks & Subtitles
    var rawSubtitleUri by remember(currentVideo.key) { mutableStateOf<Uri?>(null) }
    var subtitleUri by remember(currentVideo.key) { mutableStateOf<Uri?>(null) }
    var externalSubtitleName by remember(currentVideo.key) { mutableStateOf<String?>(null) }
    var subtitlesEnabled by remember { mutableStateOf(true) }
    var audioTracks by remember { mutableStateOf<List<AudioTrackOption>>(emptyList()) }
    var subtitleTracks by remember { mutableStateOf<List<SubtitleTrackOption>>(emptyList()) }
    var videoTrackInfo by remember { mutableStateOf<VideoTrackInfo?>(null) }
    var cachedTracks by remember { mutableStateOf<Tracks?>(null) }

    // Overlays & Dialogs
    var showSmartMenu by remember { mutableStateOf(false) }
    var smartMenuInitialCategory by remember { mutableStateOf<SmartCategoryKey?>(null) }
    var showSpeedDialog by remember { mutableStateOf(false) }
    var showAudioDialog by remember { mutableStateOf(false) }
    var showSubtitleDialog by remember { mutableStateOf(false) }
    var showSubStyleDialog by remember { mutableStateOf(false) }
    var showSyncDialog by remember { mutableStateOf(false) }
    var showEqDialog by remember { mutableStateOf(false) }
    var showTrackInfoDialog by remember { mutableStateOf(false) }
    var showSleepDialog by remember { mutableStateOf(false) }
    var showDecoderDialog by remember { mutableStateOf(false) }
    var showCodecDialog by remember { mutableStateOf(false) }
    var sleepOption by remember { mutableStateOf(SleepTimerOption.OFF) }
    var sleepRemainingSec by remember { mutableIntStateOf(0) }

    // Feedback indicators
    var toastText by remember { mutableStateOf<String?>(null) }
    var toastStamp by remember { mutableLongStateOf(0L) }
    var doubleTapSide by remember { mutableStateOf<Int?>(null) }
    var doubleTapStamp by remember { mutableLongStateOf(0L) }
    var showBrightnessMeter by remember { mutableStateOf(false) }
    var showVolumeMeter by remember { mutableStateOf(false) }
    var meterStamp by remember { mutableLongStateOf(0L) }
    var seekPreviewMs by remember { mutableStateOf<Long?>(null) }
    var seekThumbnail by remember { mutableStateOf<Bitmap?>(null) }

    var brightness by remember {
        mutableFloatStateOf(
            when {
                userSettings.defaultBrightness in 0.05f..1f -> userSettings.defaultBrightness
                activity?.window?.attributes?.screenBrightness?.let { it in 0f..1f } == true ->
                    activity.window.attributes.screenBrightness
                else -> 0.65f
            },
        )
    }
    var volumeLevel by remember {
        mutableFloatStateOf(
            if (userSettings.defaultVolume in 0f..1f) userSettings.defaultVolume
            else audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVolume,
        )
    }
    var isMuted by remember { mutableStateOf(volumeLevel <= 0.01f) }
    var volumeBeforeMute by remember { mutableFloatStateOf(volumeLevel.takeIf { it > 0.05f } ?: 0.65f) }
    var isFullscreen by remember { mutableStateOf(true) }
    val sliderListState = rememberLazyListState()
    var sliderExpanded by remember { mutableStateOf(false) }

    // Small LRU cache for smooth, leak-free seekbar thumbnail previews
    val thumbnailCache = remember(currentVideo.key) {
        object : LruCache<Long, Bitmap>(16) {}
    }

    val exoPlayer = remember(decoderMode) {
        MediaCodecSupport.buildVideoExoPlayer(context, decoderMode, syncOffsets).apply {
            playWhenReady = true
            setPlaybackSpeed(playbackSpeed)
        }
    }

    DisposableEffect(exoPlayer) {
        val fx = AudioFxManager(exoPlayer.audioSessionId)
        onDispose { fx.release() }
    }

    // Cleanly release cached thumbnail bitmaps when video changes or closes
    DisposableEffect(thumbnailCache) {
        onDispose {
            thumbnailCache.evictAll()
        }
    }

    fun showToast(msg: String) {
        toastText = msg
        toastStamp = System.currentTimeMillis()
    }

    fun applyBrightness(value: Float, showHudBar: Boolean = true) {
        val clamped = value.coerceIn(0.05f, 1f)
        brightness = clamped
        activity?.window?.attributes = activity?.window?.attributes?.apply {
            screenBrightness = clamped
        }
        if (showHudBar) {
            showBrightnessMeter = true
            showVolumeMeter = false
            meterStamp = System.currentTimeMillis()
        }
    }

    fun applyVolume(value: Float, showHudBar: Boolean = true) {
        val clamped = value.coerceIn(0f, 1f)
        volumeLevel = clamped
        isMuted = clamped <= 0.005f
        if (!isMuted) {
            volumeBeforeMute = clamped
        }
        exoPlayer.volume = if (isMuted) 0f else 1f
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, (clamped * maxVolume).roundToInt(), 0)
        if (showHudBar) {
            showVolumeMeter = true
            showBrightnessMeter = false
            meterStamp = System.currentTimeMillis()
        }
    }

    fun toggleMute() {
        if (isMuted) {
            val restore = volumeBeforeMute.coerceIn(0.1f, 1f)
            applyVolume(restore)
            showToast("Unmuted (${(restore * 100).roundToInt()}%)")
        } else {
            if (volumeLevel > 0.05f) volumeBeforeMute = volumeLevel
            applyVolume(0f)
            showToast("Muted")
        }
    }

    fun openAudioOutputSettings() {
        val activeOutputLabel = runCatching {
            val outputs = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            when {
                outputs.any { it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP || it.type == AudioDeviceInfo.TYPE_BLE_HEADSET } ->
                    "Bluetooth Audio"
                outputs.any { it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET || it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES || it.type == AudioDeviceInfo.TYPE_USB_HEADSET } ->
                    "Headphones"
                outputs.any { it.type == AudioDeviceInfo.TYPE_HDMI || it.type == AudioDeviceInfo.TYPE_HDMI_ARC } ->
                    "HDMI Audio"
                else -> "Phone Speaker"
            }
        }.getOrDefault("Default Output")

        val intents = listOf(
            Intent("android.settings.AUDIO_OUTPUT_SETTINGS"),
            Intent(Settings.ACTION_BLUETOOTH_SETTINGS),
            Intent(Settings.ACTION_SOUND_SETTINGS),
        )
        val launched = intents.any { intent ->
            runCatching {
                context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                true
            }.getOrDefault(false)
        }
        showToast(if (launched) "Output: $activeOutputLabel" else "Active Output: $activeOutputLabel")
    }

    fun toggleFullscreen() {
        isFullscreen = !isFullscreen
        val controller = activity?.window?.let { WindowCompat.getInsetsController(it, view) }
        controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (isFullscreen) {
            controller?.hide(WindowInsetsCompat.Type.systemBars())
            showToast("Fullscreen On")
        } else {
            controller?.show(WindowInsetsCompat.Type.systemBars())
            showToast("System Bars Shown")
        }
    }

    // Immersive fullscreen + landscape default + notch cutout + keep screen on
    DisposableEffect(activity, view, userSettings.keepScreenOn, userSettings.notchMode) {
        val window = activity?.window
        if (userSettings.keepScreenOn) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && window != null) {
            val attrs = window.attributes
            attrs.layoutInDisplayCutoutMode = when (userSettings.notchMode) {
                NotchMode.SHORT_EDGES -> WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                NotchMode.DEFAULT -> WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_DEFAULT
                NotchMode.NEVER -> WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_NEVER
            }
            window.attributes = attrs
        }
        if (userSettings.cinematicAutoLandscape && rotationMode == RotationMode.LANDSCAPE) {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (isFullscreen) {
            controller?.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            controller?.show(WindowInsetsCompat.Type.systemBars())
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    // Throttled background seek thumbnail frame extraction
    LaunchedEffect(seekPreviewMs, currentVideo.uri, userSettings.cinematicShowSeekThumbnail) {
        val target = seekPreviewMs ?: run {
            seekThumbnail = null
            return@LaunchedEffect
        }
        if (!userSettings.cinematicShowSeekThumbnail) {
            seekThumbnail = null
            return@LaunchedEffect
        }
        val bucketMs = (target / 2000L) * 2000L
        val cached = thumbnailCache.get(bucketMs)
        if (cached != null && !cached.isRecycled) {
            seekThumbnail = cached
            return@LaunchedEffect
        }
        delay(120L)
        val bmp = withContext(Dispatchers.IO) {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, currentVideo.uri)
                val raw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                    retriever.getScaledFrameAtTime(
                        bucketMs * 1000L,
                        MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                        240,
                        135,
                    )
                } else {
                    retriever.getFrameAtTime(bucketMs * 1000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)?.let {
                        Bitmap.createScaledBitmap(it, 240, 135, true)
                    }
                }
                raw
            } catch (_: Throwable) {
                null
            } finally {
                runCatching { retriever.release() }
            }
        }
        if (bmp != null) {
            thumbnailCache.put(bucketMs, bmp)
            seekThumbnail = bmp
        }
    }

    fun switchDecoderMode(
        newMode: DecoderMode,
        fromPositionMs: Long,
        announce: String? = null,
        persistGlobally: Boolean = true,
    ) {
        if (newMode == decoderMode) return
        resumeOnRebuildMs = fromPositionMs.coerceAtLeast(0L)
        errorInfo = null
        decoderMode = newMode
        if (persistGlobally) {
            isAutoFallbackActive = false
            onDecoderModeChange(newMode)
        }
        showToast(announce ?: "Decoder: ${newMode.shortLabel}")
    }

    fun buildMediaItem(video: MediaItemModel, subUri: Uri?): MediaItem {
        val builder = MediaItem.Builder()
            .setMediaId(video.key)
            .setUri(video.uri)
        MediaCodecSupport.sanitizeMediaItemMime(video.mimeType)?.let { safeMime ->
            builder.setMimeType(safeMime)
        }
        if (subUri != null) {
            val mime = MediaCodecSupport.detectSubtitleMime(context, subUri)
            val label = externalSubtitleName?.let { "External: $it" } ?: "External Subtitle"
            val subConfig = MediaItem.SubtitleConfiguration.Builder(subUri)
                .setId("external_subtitle")
                .setMimeType(mime)
                .setLabel(label)
                .setLanguage("en")
                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                .build()
            builder.setSubtitleConfigurations(listOf(subConfig))
        }
        return builder.build()
    }

    val subtitleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val displayName = MediaCodecSupport.resolveDisplayName(context, uri)
            val encodedUri = MediaCodecSupport.transcodeSubtitleToUtf8(context, uri, userSettings.subEncoding)
            rawSubtitleUri = uri
            subtitleUri = encodedUri
            externalSubtitleName = displayName
            subtitlesEnabled = true
            val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
            exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                .buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                .build()
            exoPlayer.setMediaItem(buildMediaItem(currentVideo, encodedUri), pos)
            exoPlayer.prepare()
            exoPlayer.play()
            showToast("Subtitle loaded${displayName?.let { ": $it" } ?: ""}")
        }
    }

    fun goNextVideo() {
        if (request.queue.size <= 1) return
        attemptedSwFallbackForKey = null
        isAutoFallbackActive = false
        isEnded = false
        resumeOnRebuildMs = 0L
        currentIndex = if (shuffleEnabled) {
            val choices = request.queue.indices.filter { it != currentIndex }
            choices.randomOrNull() ?: currentIndex
        } else {
            (currentIndex + 1) % request.queue.size
        }
    }

    fun goPrevVideo() {
        isEnded = false
        if (currentIndex > 0) {
            attemptedSwFallbackForKey = null
            isAutoFallbackActive = false
            resumeOnRebuildMs = 0L
            currentIndex--
        } else {
            exoPlayer.seekTo(0L)
            exoPlayer.play()
            showToast("Restarted")
        }
    }

    fun applyRotation(mode: RotationMode) {
        rotationMode = mode
        activity?.requestedOrientation = when (mode) {
            RotationMode.AUTO -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            RotationMode.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            RotationMode.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
        showToast("Rotation: ${mode.label}")
    }

    fun cycleRepeatMode() {
        repeatMode = when (repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ONE
            Player.REPEAT_MODE_ONE -> Player.REPEAT_MODE_ALL
            else -> Player.REPEAT_MODE_OFF
        }
        exoPlayer.repeatMode = if (repeatMode == Player.REPEAT_MODE_ONE) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
        val label = when (repeatMode) {
            Player.REPEAT_MODE_ONE -> "Repeat One"
            Player.REPEAT_MODE_ALL -> "Repeat All"
            else -> "Repeat Off"
        }
        showToast(label)
    }

    fun cycleAbLoop() {
        when {
            loopStartMs == null -> {
                loopStartMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                showToast("Loop A: ${FormatUtils.formatDuration(loopStartMs!!)}")
            }
            loopEndMs == null -> {
                val cur = exoPlayer.currentPosition.coerceAtLeast(0L)
                if (cur > loopStartMs!! + 300L) {
                    loopEndMs = cur
                    showToast("A-B Loop Active")
                } else {
                    showToast("Point B must be after A")
                }
            }
            else -> {
                loopStartMs = null
                loopEndMs = null
                showToast("A-B Loop Cleared")
            }
        }
    }

    fun openSystemCastSettings() {
        val launched = runCatching {
            val intent = Intent(Settings.ACTION_CAST_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        }.getOrDefault(false)
        if (!launched) {
            showToast("Wireless Cast settings unavailable on this device")
        }
    }

    // Load video whenever currentVideo or decoder engine changes
    LaunchedEffect(currentVideo.key, exoPlayer) {
        errorInfo = null
        isEnded = false
        videoTrackInfo = null
        audioTracks = emptyList()
        subtitleTracks = emptyList()
        cachedTracks = null
        val startAt = if (resumeOnRebuildMs > 0L) {
            resumeOnRebuildMs
        } else if (currentVideo.key == request.media.key) {
            request.startPositionMs
        } else {
            0L
        }
        resumeOnRebuildMs = 0L
        exoPlayer.setMediaItem(buildMediaItem(currentVideo, subtitleUri), startAt)
        exoPlayer.setPlaybackSpeed(playbackSpeed)
        exoPlayer.repeatMode = if (repeatMode == Player.REPEAT_MODE_ONE) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
        exoPlayer.prepare()
        exoPlayer.play()
        if (startAt > 2000L) {
            showToast("Resumed at ${FormatUtils.formatDuration(startAt)}")
        }
    }

    // Player listener
    DisposableEffect(exoPlayer, userSettings.autoPlayNextVideo, repeatMode, shuffleEnabled) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
                onPlayingStateChange(playing)
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    val rawRatio = (videoSize.width * videoSize.pixelWidthHeightRatio) / videoSize.height.toFloat()
                    onAspectRatioChange(rawRatio)
                }
            }

            override fun onPlaybackStateChanged(state: Int) {
                isBuffering = state == Player.STATE_BUFFERING
                if (state == Player.STATE_READY) {
                    durationMs = exoPlayer.duration.takeIf { it > 0 } ?: currentVideo.durationMs
                    errorInfo = null
                    isEnded = false
                } else if (state == Player.STATE_ENDED) {
                    onSaveProgress(currentVideo, durationMs, durationMs)
                    if (sleepOption == SleepTimerOption.END_OF_MEDIA) {
                        sleepOption = SleepTimerOption.OFF
                        isEnded = true
                    } else if (repeatMode == Player.REPEAT_MODE_ALL && request.queue.size > 1) {
                        goNextVideo()
                    } else {
                        endCountdownSec = 5
                        isEnded = true
                    }
                }
            }

            override fun onTracksChanged(tracks: Tracks) {
                cachedTracks = tracks
                videoTrackInfo = MediaCodecSupport.extractVideoTrackInfo(tracks)
                audioTracks = MediaCodecSupport.extractAudioTracks(tracks)
                subtitleTracks = MediaCodecSupport.extractSubtitleTracks(tracks, subtitleUri)
            }

            override fun onPlayerError(error: PlaybackException) {
                val diagnosed = MediaCodecSupport.diagnosePlaybackError(
                    error = error,
                    video = currentVideo,
                    tracks = cachedTracks,
                    currentMode = decoderMode,
                )
                if (diagnosed.canRetryWithSoftware && attemptedSwFallbackForKey != currentVideo.key) {
                    attemptedSwFallbackForKey = currentVideo.key
                    isAutoFallbackActive = true
                    val pos = exoPlayer.currentPosition.coerceAtLeast(positionMs)
                    switchDecoderMode(
                        newMode = DecoderMode.SW_FFMPEG,
                        fromPositionMs = pos,
                        announce = "Retrying with FFmpeg Video + Audio…",
                        persistGlobally = false,
                    )
                    return
                }
                onPlayingStateChange(false)
                errorInfo = diagnosed
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            onPlayingStateChange(false)
            onSaveProgress(currentVideo, exoPlayer.currentPosition.coerceAtLeast(0L), durationMs)
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    // Periodic progress, buffered position & A-B loop enforcement
    LaunchedEffect(isPlaying, currentVideo.key, exoPlayer, loopStartMs, loopEndMs) {
        if (!isPlaying && (loopStartMs == null || loopEndMs == null)) {
            positionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            bufferedMs = exoPlayer.bufferedPosition.coerceAtLeast(positionMs)
            durationMs = exoPlayer.duration.takeIf { it > 0 } ?: durationMs
            return@LaunchedEffect
        }
        while (true) {
            val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
            positionMs = pos
            bufferedMs = exoPlayer.bufferedPosition.coerceAtLeast(pos)
            durationMs = exoPlayer.duration.takeIf { it > 0 } ?: durationMs
            val a = loopStartMs
            val b = loopEndMs
            if (a != null && b != null && b > a + 300L && pos >= b) {
                exoPlayer.seekTo(a)
            }
            delay(if (a != null && b != null) 120L else 350L)
        }
    }

    // Capture a real thumbnail frame if MediaStore / MediaMetadataRetriever couldn't decode it (e.g., MKV/HEVC)
    LaunchedEffect(currentVideo.key, isPlaying, playerViewRef) {
        if (isPlaying && playerViewRef != null) {
            delay(1200L)
            MediaCodecSupport.captureThumbnailIfMissing(context, playerViewRef, currentVideo)
        }
    }

    // Auto-play next countdown when video ends
    LaunchedEffect(isEnded, userSettings.autoPlayNextVideo, nextVideo?.key) {
        if (isEnded && userSettings.autoPlayNextVideo && nextVideo != null) {
            endCountdownSec = 5
            while (endCountdownSec > 0 && isEnded) {
                delay(1000L)
                endCountdownSec--
            }
            if (isEnded) goNextVideo()
        }
    }

    // Auto-hide controls smoothly (never hide while user is scrolling the top quick slider)
    LaunchedEffect(controlsVisible, isPlaying, showSmartMenu, sliderListState.isScrollInProgress, sliderExpanded) {
        if (controlsVisible && isPlaying && !showSmartMenu && !sliderListState.isScrollInProgress) {
            delay(4800L)
            controlsVisible = false
        }
    }

    // Auto-hide feedback toast
    LaunchedEffect(toastStamp) {
        if (toastText != null && !tempSpeedActive) {
            delay(1600L)
            toastText = null
        }
    }

    // Auto-hide double-tap ripple
    LaunchedEffect(doubleTapStamp) {
        if (doubleTapSide != null) {
            delay(650L)
            doubleTapSide = null
        }
    }

    // Auto-hide brightness / volume vertical level meters
    LaunchedEffect(meterStamp) {
        if (showBrightnessMeter || showVolumeMeter) {
            delay(1100L)
            showBrightnessMeter = false
            showVolumeMeter = false
        }
    }

    // Sleep timer countdown
    LaunchedEffect(sleepOption, exoPlayer) {
        if (sleepOption == SleepTimerOption.OFF || sleepOption == SleepTimerOption.END_OF_MEDIA) {
            sleepRemainingSec = 0
            return@LaunchedEffect
        }
        sleepRemainingSec = sleepOption.minutes * 60
        while (sleepRemainingSec > 0) {
            delay(1000L)
            sleepRemainingSec--
        }
        exoPlayer.pause()
        sleepOption = SleepTimerOption.OFF
        showToast("Sleep timer paused playback")
    }

    BackHandler {
        when {
            showSmartMenu -> showSmartMenu = false
            isLocked -> showToast("Screen is locked — tap Unlock")
            else -> {
                onSaveProgress(currentVideo, exoPlayer.currentPosition.coerceAtLeast(0L), durationMs)
                onClose()
            }
        }
    }

    val seekStepSec = userSettings.doubleTapSeekSeconds
    val resolutionBadge = remember(videoTrackInfo, currentVideo.resolutionLabel) {
        val h = videoTrackInfo?.height ?: 0
        when {
            h >= 2160 -> "4K"
            h >= 1440 -> "2K"
            h >= 1080 -> "1080p"
            h >= 720 -> "720p"
            h > 0 -> "${h}p"
            else -> currentVideo.resolutionLabel
        }
    }
    val formatBadge = remember(currentVideo.extension, videoTrackInfo, isAutoFallbackActive) {
        listOfNotNull(
            currentVideo.extension.takeIf { it.isNotBlank() },
            videoTrackInfo?.codecLabel?.takeIf { it.isNotBlank() },
            if (isAutoFallbackActive) "FF" else null,
        ).joinToString(" • ")
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
        contentAlignment = Alignment.Center,
    ) {
        // Edge-to-Edge Video Surface
        val surfaceModifier = resizeMode.targetAspectRatio?.let { ratio ->
            Modifier
                .fillMaxWidth()
                .aspectRatio(ratio)
                .graphicsLayer(
                    scaleX = zoomScale,
                    scaleY = zoomScale,
                    translationX = panX,
                    translationY = panY,
                )
        } ?: Modifier
            .fillMaxSize()
            .graphicsLayer(
                scaleX = zoomScale,
                scaleY = zoomScale,
                translationX = panX,
                translationY = panY,
            )

        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = false
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                    playerViewRef = this
                }
            },
            update = { pv ->
                playerViewRef = pv
                if (pv.player !== exoPlayer) pv.player = exoPlayer
                pv.resizeMode = when (resizeMode) {
                    VideoResizeMode.FIT, VideoResizeMode.ORIGINAL -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                    VideoResizeMode.FILL, VideoResizeMode.CROP -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    else -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                }
                pv.subtitleView?.let { sv ->
                    val edge = when (userSettings.subEdgeType) {
                        0 -> CaptionStyleCompat.EDGE_TYPE_NONE
                        2 -> CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW
                        else -> CaptionStyleCompat.EDGE_TYPE_OUTLINE
                    }
                    sv.setStyle(
                        CaptionStyleCompat(
                            (userSettings.subColorArgb or 0xFF000000L).toInt(),
                            userSettings.subBgColorArgb.toInt(),
                            android.graphics.Color.TRANSPARENT,
                            edge,
                            android.graphics.Color.BLACK,
                            null,
                        ),
                    )
                    sv.setFixedTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, userSettings.subFontSizeSp)
                    sv.setBottomPaddingFraction(userSettings.subBottomPadding)
                }
            },
            modifier = surfaceModifier,
        )

        if (!isInPipMode) {
            // Conflict-free gesture layer
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(isLocked, userSettings.gesturesEnabled, seekStepSec, exoPlayer) {
                        detectTapGestures(
                            onTap = { controlsVisible = !controlsVisible },
                            onDoubleTap = { offset ->
                                if (isLocked || !userSettings.gesturesEnabled) return@detectTapGestures
                                val w = size.width.toFloat()
                                val stepMs = seekStepSec * 1000L
                                when {
                                    offset.x < w * 0.35f -> {
                                        exoPlayer.seekTo((exoPlayer.currentPosition - stepMs).coerceAtLeast(0L))
                                        doubleTapSide = -1
                                        doubleTapStamp = System.currentTimeMillis()
                                    }
                                    offset.x > w * 0.65f -> {
                                        exoPlayer.seekTo((exoPlayer.currentPosition + stepMs).coerceAtMost(durationMs.coerceAtLeast(0L)))
                                        doubleTapSide = 1
                                        doubleTapStamp = System.currentTimeMillis()
                                    }
                                    else -> {
                                        if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                                        doubleTapSide = 0
                                        doubleTapStamp = System.currentTimeMillis()
                                    }
                                }
                            },
                            onLongPress = {
                                if (isLocked || !userSettings.gesturesEnabled) return@detectTapGestures
                                savedSpeedBeforeHold = playbackSpeed
                                tempSpeedActive = true
                                exoPlayer.setPlaybackSpeed(2f)
                                showToast("2.0x Speed")
                            },
                            onPress = {
                                tryAwaitRelease()
                                if (tempSpeedActive) {
                                    tempSpeedActive = false
                                    exoPlayer.setPlaybackSpeed(savedSpeedBeforeHold)
                                    toastText = null
                                }
                            },
                        )
                    }
                    .pointerInput(isLocked, userSettings.gesturesEnabled) {
                        if (isLocked || !userSettings.gesturesEnabled) return@pointerInput
                        awaitEachGesture {
                            do {
                                val event = awaitPointerEvent()
                                if (event.changes.count { it.pressed } >= 2) {
                                    val zoomChange = event.calculateZoom()
                                    val panChange = event.calculatePan()
                                    if (zoomChange != 1f) {
                                        zoomScale = (zoomScale * zoomChange).coerceIn(1f, 3.5f)
                                        if (zoomScale <= 1.02f) { panX = 0f; panY = 0f }
                                        showToast("Zoom ${(zoomScale * 100).roundToInt()}%")
                                    }
                                    if (zoomScale > 1.05f && (panChange.x != 0f || panChange.y != 0f)) {
                                        panX = (panX + panChange.x).coerceIn(-size.width * 0.6f, size.width * 0.6f)
                                        panY = (panY + panChange.y).coerceIn(-size.height * 0.6f, size.height * 0.6f)
                                    }
                                    event.changes.forEach { if (it.positionChanged()) it.consume() }
                                }
                            } while (event.changes.any { it.pressed })
                        }
                    }
                    .pointerInput(isLocked, userSettings.gesturesEnabled, userSettings.gestureSensitivity, exoPlayer) {
                        if (isLocked || !userSettings.gesturesEnabled) return@pointerInput
                        var dragMode = 0 // 1=brightness, 2=volume, 3=seek
                        var startSeek = 0L
                        val sens = userSettings.gestureSensitivity
                        detectDragGestures(
                            onDragStart = {
                                dragMode = 0
                                startSeek = exoPlayer.currentPosition
                            },
                            onDragEnd = {
                                if (dragMode == 3 && seekPreviewMs != null) {
                                    exoPlayer.seekTo(seekPreviewMs!!)
                                }
                                seekPreviewMs = null
                                dragMode = 0
                            },
                            onDragCancel = { seekPreviewMs = null; dragMode = 0 },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                if (dragMode == 0) {
                                    dragMode = if (abs(dragAmount.x) > abs(dragAmount.y)) {
                                        3
                                    } else if (change.position.x < size.width / 2f) {
                                        1
                                    } else {
                                        2
                                    }
                                }
                                when (dragMode) {
                                    1 -> applyBrightness(brightness - (dragAmount.y / size.height) * sens)
                                    2 -> applyVolume(volumeLevel - (dragAmount.y / size.height) * sens)
                                    3 -> if (durationMs > 0L) {
                                        val deltaMs = ((dragAmount.x / size.width) * 90_000f * sens).toLong()
                                        seekPreviewMs = ((seekPreviewMs ?: startSeek) + deltaMs).coerceIn(0L, durationMs)
                                    }
                                }
                            },
                        )
                    },
            )

            // Double-Tap Feedback Ripples (Left / Center / Right)
            AnimatedVisibility(
                visible = doubleTapSide != null,
                enter = fadeIn(tween(120)) + scaleIn(tween(120)),
                exit = fadeOut(tween(240)) + scaleOut(tween(240)),
                modifier = Modifier.align(
                    when (doubleTapSide) {
                        -1 -> Alignment.CenterStart
                        1 -> Alignment.CenterEnd
                        else -> Alignment.Center
                    },
                ).padding(horizontal = 42.dp),
            ) {
                DoubleTapRippleBadge(side = doubleTapSide ?: 0, seconds = seekStepSec, palette = palette)
            }

            // Vertical Brightness & Volume Pill Indicators
            AnimatedVisibility(
                visible = showBrightnessMeter,
                enter = fadeIn() + scaleIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.CenterStart).padding(start = 76.dp),
            ) {
                VerticalLevelMeter(Icons.Rounded.BrightnessHigh, "Brightness", brightness, palette)
            }
            AnimatedVisibility(
                visible = showVolumeMeter,
                enter = fadeIn() + scaleIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.CenterEnd).padding(end = 76.dp),
            ) {
                VerticalLevelMeter(Icons.AutoMirrored.Rounded.VolumeUp, "Volume", volumeLevel, palette)
            }

            // Buffering Spinner
            if (isBuffering && errorInfo == null) {
                Surface(
                    shape = CircleShape,
                    color = palette.glassFillStrong,
                    modifier = Modifier.align(Alignment.Center).size(64.dp).border(1.dp, palette.glassBorder, CircleShape),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = palette.accent, strokeWidth = 3.dp, modifier = Modifier.size(34.dp))
                    }
                }
            }

            // Video End / Next Video Preview Card
            AnimatedVisibility(
                visible = isEnded && errorInfo == null,
                enter = fadeIn() + scaleIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.Center),
            ) {
                VideoEndNextCard(
                    nextVideo = nextVideo,
                    countdownSec = endCountdownSec,
                    palette = palette,
                    onPlayNext = ::goNextVideo,
                    onReplay = {
                        isEnded = false
                        exoPlayer.seekTo(0L)
                        exoPlayer.play()
                    },
                    onClose = onClose,
                )
            }

            // Playback Error Card
            val currentError = errorInfo
            if (currentError != null) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = palette.glassFillStrong,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp)
                        .border(1.dp, Color(0xFFFF5C75).copy(alpha = 0.65f), RoundedCornerShape(24.dp)),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(currentError.title, style = MaterialTheme.typography.titleLarge, color = Color(0xFFFF5C75))
                        Text(currentError.message, style = MaterialTheme.typography.bodyMedium, color = Color.White)
                        Text(
                            text = "Error: ${currentError.errorCodeName}" + (currentError.failingMime?.let { " • $it" } ?: ""),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary,
                        )
                        if (decoderMode != DecoderMode.SW_FFMPEG) {
                            Button(
                                onClick = {
                                    attemptedSwFallbackForKey = currentVideo.key
                                    switchDecoderMode(DecoderMode.SW_FFMPEG, positionMs, "Switched to FFmpeg Video + Audio", persistGlobally = false)
                                    isAutoFallbackActive = true
                                },
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("cinematic_retry_sw_btn"),
                            ) { Text("Retry with FFmpeg (SW)") }
                        } else {
                            Button(
                                onClick = {
                                    attemptedSwFallbackForKey = currentVideo.key
                                    switchDecoderMode(DecoderMode.HW_PLUS, positionMs, "Retrying with HW+ Auto", persistGlobally = false)
                                    isAutoFallbackActive = false
                                },
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("cinematic_retry_hw_btn"),
                            ) { Text("Retry with HW+ Auto") }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { showCodecDialog = true }, modifier = Modifier.weight(1f).height(48.dp)) {
                                Text("Codecs", color = Color.White, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = {
                                    if (!MediaCodecSupport.openWithExternalPlayer(context, currentVideo)) {
                                        showToast("No external player found")
                                    }
                                },
                                modifier = Modifier.weight(1f).height(48.dp),
                            ) { Text("External", color = Color.White, maxLines = 1) }
                        }
                        TextButton(onClick = onClose) { Text("Close Player", color = palette.accent) }
                    }
                }
            }

            // Toast Notification Pill (positioned below the Top Overlay Slider so controls remain visible)
            AnimatedVisibility(
                visible = toastText != null,
                enter = fadeIn(tween(140)) + scaleIn(tween(140)),
                exit = fadeOut(tween(180)),
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 154.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = palette.glassFillStrong,
                    modifier = Modifier.border(1.dp, palette.accent.copy(alpha = 0.55f), RoundedCornerShape(18.dp)),
                ) {
                    Text(
                        text = toastText.orEmpty(),
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp),
                    )
                }
            }

            // Screen Lock Indicator Pill
            if (isLocked && controlsVisible) {
                Surface(
                    onClick = { isLocked = false; showToast("Unlocked") },
                    shape = CircleShape,
                    color = palette.glassFillStrong,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 20.dp)
                        .border(1.2.dp, palette.accent.copy(alpha = 0.8f), CircleShape)
                        .testTag("cinematic_unlock_btn"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.LockOpen, contentDescription = "Unlock screen", tint = palette.accent)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Screen Locked • Tap to Unlock", color = Color.White, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            // Full Transparent Cinematic Overlay (Video visible edge-to-edge behind all controls)
            AnimatedVisibility(
                visible = controlsVisible && !isLocked && !isEnded && !showSmartMenu,
                enter = fadeIn(tween(200)),
                exit = fadeOut(tween(200)),
                modifier = Modifier.fillMaxSize(),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color.Black.copy(alpha = 0.40f),
                                0.28f to Color.Transparent,
                                0.76f to Color.Transparent,
                                1.0f to Color.Black.copy(alpha = 0.44f),
                            ),
                        ),
                ) {
                    // TOP + TOP OVERLAY SLIDER floating directly over the video
                    Column(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth(),
                    ) {
                        // 1. Top Header: Back, Video Title + badges, Three Dot Menu
                        CinematicTopHeader(
                            video = currentVideo,
                            resolutionBadge = resolutionBadge,
                            formatBadge = formatBadge,
                            audioTrackCount = audioTracks.size,
                            palette = palette,
                            onBack = {
                                onSaveProgress(currentVideo, exoPlayer.currentPosition.coerceAtLeast(0L), durationMs)
                                onClose()
                            },
                            onOpenMenu = {
                                smartMenuInitialCategory = null
                                showSmartMenu = true
                            },
                        )

                        // 2. Top Overlay Quick Controls Slider (all 17 Left & Right Controls in one transparent horizontal row)
                        if (userSettings.cinematicShowLeftPanel) {
                            CinematicQuickControlsSlider(
                                expanded = sliderExpanded,
                                onToggleExpanded = { sliderExpanded = !sliderExpanded },
                                listState = sliderListState,
                                isMuted = isMuted,
                                brightness = brightness,
                                volume = volumeLevel,
                                playbackSpeed = playbackSpeed,
                                rotationMode = rotationMode,
                                resizeMode = resizeMode,
                                zoomScale = zoomScale,
                                audioTrackCount = audioTracks.size,
                                subtitlesEnabled = subtitlesEnabled,
                                pipSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O,
                                isFullscreen = isFullscreen,
                                repeatMode = repeatMode,
                                sleepOption = sleepOption,
                                sleepRemainingSec = sleepRemainingSec,
                                loopStartMs = loopStartMs,
                                loopEndMs = loopEndMs,
                                palette = palette,
                                onLockClick = { isLocked = true; showToast("Screen Locked") },
                                onToggleMute = ::toggleMute,
                                onAudioOutputClick = ::openAudioOutputSettings,
                                onSpeedClick = { showSpeedDialog = true },
                                onBrightnessClick = { applyBrightness(if (brightness > 0.85f) 0.25f else brightness + 0.20f) },
                                onVolumeClick = {
                                    val base = if (isMuted) 0f else volumeLevel
                                    applyVolume(if (base > 0.85f) 0.2f else base + 0.20f)
                                },
                                onScreenshotClick = {
                                    val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                                    MediaCodecSupport.saveVideoScreenshot(context, playerViewRef, currentVideo, pos) { _, msg ->
                                        showToast(msg)
                                    }
                                },
                                onRotationClick = {
                                    val next = RotationMode.entries[(rotationMode.ordinal + 1) % RotationMode.entries.size]
                                    applyRotation(next)
                                },
                                onAspectRatioClick = {
                                    resizeMode = VideoResizeMode.entries[(resizeMode.ordinal + 1) % VideoResizeMode.entries.size]
                                    zoomScale = 1f; panX = 0f; panY = 0f
                                    showToast("Aspect: ${resizeMode.label}")
                                },
                                onZoomClick = {
                                    zoomScale = when {
                                        zoomScale < 1.2f -> 1.5f
                                        zoomScale < 1.8f -> 2.0f
                                        else -> { panX = 0f; panY = 0f; 1.0f }
                                    }
                                    showToast("Zoom ${(zoomScale * 100).roundToInt()}%")
                                },
                                onAudioTrackClick = { showAudioDialog = true },
                                onSubtitleClick = { showSubtitleDialog = true },
                                onPipClick = {
                                    controlsVisible = false
                                    onEnterPip()
                                },
                                onFullscreenClick = ::toggleFullscreen,
                                onRepeatClick = ::cycleRepeatMode,
                                onSleepTimerClick = { showSleepDialog = true },
                                onAbRepeatClick = ::cycleAbLoop,
                            )
                        }
                    }

                    // 3. Center Playback Panel (no side panels on Left or Right edges)
                    CinematicCenterPanel(
                        isPlaying = isPlaying,
                        hasPrevious = currentIndex > 0 || positionMs > 2000L,
                        hasNext = request.queue.size > 1,
                        seekStepSec = seekStepSec,
                        palette = palette,
                        onPrevious = ::goPrevVideo,
                        onRewind = {
                            exoPlayer.seekTo((exoPlayer.currentPosition - seekStepSec * 1000L).coerceAtLeast(0L))
                            doubleTapSide = -1
                            doubleTapStamp = System.currentTimeMillis()
                        },
                        onTogglePlay = {
                            if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                        },
                        onForward = {
                            exoPlayer.seekTo((exoPlayer.currentPosition + seekStepSec * 1000L).coerceAtMost(durationMs.coerceAtLeast(0L)))
                            doubleTapSide = 1
                            doubleTapStamp = System.currentTimeMillis()
                        },
                        onNext = ::goNextVideo,
                        modifier = Modifier.align(Alignment.Center),
                    )

                    // 4. Floating Transparent Bottom Seekbar (Current Time, Seekbar, Total/Remaining Time)
                    CinematicBottomPanel(
                        positionMs = positionMs,
                        bufferedMs = bufferedMs,
                        durationMs = durationMs,
                        seekPreviewMs = seekPreviewMs,
                        seekThumbnail = seekThumbnail,
                        showSeekThumbnail = userSettings.cinematicShowSeekThumbnail,
                        showRemainingTime = showRemainingTime,
                        playbackSpeed = playbackSpeed,
                        repeatMode = repeatMode,
                        loopStartMs = loopStartMs,
                        loopEndMs = loopEndMs,
                        autoPlayNext = userSettings.autoPlayNextVideo,
                        palette = palette,
                        onToggleRemaining = { showRemainingTime = !showRemainingTime },
                        onSeekPreview = { ms -> seekPreviewMs = ms },
                        onSeekCommit = { ms ->
                            exoPlayer.seekTo(ms)
                            positionMs = ms
                            seekPreviewMs = null
                        },
                        onSpeedClick = { showSpeedDialog = true },
                        onRepeatClick = ::cycleRepeatMode,
                        onAbLoopClick = ::cycleAbLoop,
                        onAutoNextToggle = {
                            onAutoPlayNextChange(!userSettings.autoPlayNextVideo)
                            showToast(if (!userSettings.autoPlayNextVideo) "Auto Next On" else "Auto Next Off")
                        },
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }
            }

            // 6. Smart Three Dot Menu Sliding Glass Drawer
            AnimatedVisibility(
                visible = showSmartMenu,
                enter = fadeIn(tween(150)) + slideInHorizontally { it / 2 },
                exit = fadeOut(tween(150)) + slideOutHorizontally { it / 2 },
                modifier = Modifier.fillMaxSize(),
            ) {
                CinematicSmartMenu(
                    palette = palette,
                    currentVideo = currentVideo,
                    queue = request.queue,
                    currentIndex = currentIndex,
                    userSettings = userSettings,
                    videoTrackInfo = videoTrackInfo,
                    decoderMode = decoderMode,
                    playbackSpeed = playbackSpeed,
                    repeatMode = repeatMode,
                    shuffleEnabled = shuffleEnabled,
                    loopStartMs = loopStartMs,
                    loopEndMs = loopEndMs,
                    sleepOption = sleepOption,
                    subtitlesEnabled = subtitlesEnabled,
                    audioTrackCount = audioTracks.size,
                    subtitleTrackCount = subtitleTracks.size,
                    resizeMode = resizeMode,
                    zoomScale = zoomScale,
                    rotationMode = rotationMode,
                    initialExpanded = smartMenuInitialCategory,
                    onClose = { showSmartMenu = false },
                    onRestartVideo = { exoPlayer.seekTo(0L); exoPlayer.play(); showToast("Restarted") },
                    onFrameStep = {
                        exoPlayer.pause()
                        val fps = videoTrackInfo?.frameRate?.takeIf { it > 1f } ?: 25f
                        val frameMs = (1000f / fps).roundToInt().coerceIn(16, 100).toLong()
                        exoPlayer.seekTo((exoPlayer.currentPosition + frameMs).coerceAtMost(durationMs.coerceAtLeast(0L)))
                        showToast("Frame +${frameMs}ms")
                    },
                    onOpenSpeed = { showSpeedDialog = true },
                    onCycleRepeat = ::cycleRepeatMode,
                    onToggleShuffle = {
                        shuffleEnabled = !shuffleEnabled
                        showToast(if (shuffleEnabled) "Shuffle On" else "Shuffle Off")
                    },
                    onCycleAbLoop = ::cycleAbLoop,
                    onToggleAutoNext = onAutoPlayNextChange,
                    onOpenSleep = { showSleepDialog = true },
                    onOpenAudioTracks = { showAudioDialog = true },
                    onOpenSync = { showSyncDialog = true },
                    onOpenEqualizer = { showEqDialog = true },
                    onPlayInBackground = {
                        val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                        onSaveProgress(currentVideo, pos, durationMs)
                        onPlayInBackground(currentVideo, pos)
                    },
                    onToggleSubtitles = {
                        subtitlesEnabled = !subtitlesEnabled
                        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                            .buildUpon()
                            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !subtitlesEnabled)
                            .build()
                        showToast(if (subtitlesEnabled) "Subtitles On" else "Subtitles Off")
                    },
                    onOpenSubtitleTracks = { showSubtitleDialog = true },
                    onLoadExternalSubtitle = { subtitleLauncher.launch(arrayOf("application/x-subrip", "text/vtt", "text/plain", "*/*")) },
                    onOpenSubtitleStyle = { showSubStyleDialog = true },
                    onSelectResizeMode = { mode ->
                        resizeMode = mode
                        zoomScale = 1f; panX = 0f; panY = 0f
                        showToast("Aspect: ${mode.label}")
                    },
                    onSelectZoom = { z ->
                        zoomScale = z
                        if (z <= 1.02f) { panX = 0f; panY = 0f }
                        showToast("Zoom ${(z * 100).roundToInt()}%")
                    },
                    onScreenshot = {
                        val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                        MediaCodecSupport.saveVideoScreenshot(context, playerViewRef, currentVideo, pos) { _, msg -> showToast(msg) }
                    },
                    onSelectTheme = { theme ->
                        onCinematicThemeChange(theme)
                        showToast("Theme: ${theme.label}")
                    },
                    onSelectRotation = ::applyRotation,
                    onToggleKeepScreenOn = onKeepScreenOnChange,
                    onEnterPip = { controlsVisible = false; onEnterPip() },
                    onSwitchToClassicUi = {
                        onSaveProgress(currentVideo, exoPlayer.currentPosition.coerceAtLeast(0L), durationMs)
                        onSwitchToClassicUi()
                    },
                    onToggleLeftPanel = onLeftPanelToggle,
                    onToggleRightPanel = onRightPanelToggle,
                    onToggleSeekThumbnail = onSeekThumbnailToggle,
                    onToggleGestures = onGesturesEnabledChange,
                    onGestureSensitivityChange = onGestureSensitivityChange,
                    onSelectDoubleTapSec = onDoubleTapSecondsChange,
                    onPlayQueueIndex = { idx ->
                        if (idx in request.queue.indices) {
                            attemptedSwFallbackForKey = null
                            isAutoFallbackActive = false
                            isEnded = false
                            resumeOnRebuildMs = 0L
                            currentIndex = idx
                        }
                    },
                    onOpenTrackInfo = { showTrackInfoDialog = true },
                    onOpenDecoder = { showDecoderDialog = true },
                    onOpenCodecDiagnostics = { showCodecDialog = true },
                    onShare = { onShare(currentVideo) },
                    onOpenExternal = {
                        if (!MediaCodecSupport.openWithExternalPlayer(context, currentVideo)) {
                            showToast("No external player found")
                        }
                    },
                    onOpenCast = ::openSystemCastSettings,
                )
            }
        }
    }

    // Reused native dialogs (exact same functional behavior as Classic player)
    if (showSpeedDialog) {
        PlaybackSpeedDialog(
            currentSpeed = playbackSpeed,
            onSelectSpeed = { speed ->
                playbackSpeed = speed
                exoPlayer.setPlaybackSpeed(speed)
                showToast("Speed ${String.format("%.2fx", speed)}")
            },
            onDismiss = { showSpeedDialog = false },
        )
    }
    if (showAudioDialog) {
        AudioTracksDialog(
            tracks = audioTracks,
            audioDelayMs = audioDelayMs,
            onSelectTrack = { opt ->
                val group = cachedTracks?.groups?.getOrNull(opt.groupIndex)
                if (group != null) {
                    exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                        .buildUpon()
                        .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
                        .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, opt.trackIndex))
                        .build()
                    showToast("Audio Track: ${opt.label}")
                }
                showAudioDialog = false
            },
            onOpenSync = { showAudioDialog = false; showSyncDialog = true },
            onDismiss = { showAudioDialog = false },
        )
    }
    if (showSubtitleDialog) {
        SubtitleTracksDialog(
            tracks = subtitleTracks,
            subtitlesEnabled = subtitlesEnabled,
            externalSubtitleName = externalSubtitleName,
            subtitleDelayMs = subtitleDelayMs,
            onDisableSubtitles = {
                subtitlesEnabled = false
                exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                    .buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                    .build()
                showToast("Subtitles off")
                showSubtitleDialog = false
            },
            onSelectTrack = { opt ->
                val group = cachedTracks?.groups?.getOrNull(opt.groupIndex)
                if (group != null) {
                    subtitlesEnabled = true
                    exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                        .buildUpon()
                        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                        .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, opt.trackIndex))
                        .build()
                    showToast("Subtitle: ${opt.label}")
                }
                showSubtitleDialog = false
            },
            onLoadExternal = {
                showSubtitleDialog = false
                subtitleLauncher.launch(arrayOf("application/x-subrip", "text/vtt", "text/plain", "*/*"))
            },
            onOpenSync = { showSubtitleDialog = false; showSyncDialog = true },
            onOpenStyle = { showSubtitleDialog = false; showSubStyleDialog = true },
            onDismiss = { showSubtitleDialog = false },
        )
    }
    if (showSubStyleDialog) {
        SubtitleStyleDialog(
            fontSizeSp = userSettings.subFontSizeSp,
            colorArgb = userSettings.subColorArgb,
            bgColorArgb = userSettings.subBgColorArgb,
            edgeType = userSettings.subEdgeType,
            bottomPadding = userSettings.subBottomPadding,
            encoding = userSettings.subEncoding,
            onUpdate = { size, color, bg, edge, pad, enc ->
                onSubtitleStyleChange(size, color, bg, edge, pad, enc)
                if (enc != null && rawSubtitleUri != null) {
                    val reEncoded = MediaCodecSupport.transcodeSubtitleToUtf8(context, rawSubtitleUri!!, enc)
                    subtitleUri = reEncoded
                    val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                    exoPlayer.setMediaItem(buildMediaItem(currentVideo, reEncoded), pos)
                    exoPlayer.prepare()
                    exoPlayer.play()
                    showToast("Encoding: $enc")
                }
            },
            onDismiss = { showSubStyleDialog = false },
        )
    }
    if (showSyncDialog) {
        SyncDelayDialog(
            audioDelayMs = audioDelayMs,
            subtitleDelayMs = subtitleDelayMs,
            onAudioDelayChange = { ms -> audioDelayMs = ms; syncOffsets.audioDelayMs = ms },
            onSubtitleDelayChange = { ms -> subtitleDelayMs = ms; syncOffsets.subtitleDelayMs = ms },
            onDismiss = { showSyncDialog = false },
        )
    }
    if (showEqDialog) {
        EqualizerDialog(
            settings = userSettings.audioFx,
            onChange = onAudioFxChange,
            onDismiss = { showEqDialog = false },
        )
    }
    if (showTrackInfoDialog) {
        TrackInfoDialog(
            video = currentVideo,
            decoderMode = decoderMode,
            videoTrackInfo = videoTrackInfo,
            audioTracks = audioTracks,
            subtitleTracks = subtitleTracks,
            onInspectDeviceCodecs = { showCodecDialog = true },
            onDismiss = { showTrackInfoDialog = false },
        )
    }
    if (showSleepDialog) {
        SleepTimerDialog(
            sleepOption = sleepOption,
            onSelect = { opt ->
                sleepOption = opt
                showSleepDialog = false
                showToast(if (opt == SleepTimerOption.OFF) "Sleep timer off" else "Sleep: ${opt.label}")
            },
            onDismiss = { showSleepDialog = false },
        )
    }
    if (showDecoderDialog) {
        DecoderModeDialog(
            decoderMode = decoderMode,
            onSelectMode = { mode ->
                showDecoderDialog = false
                switchDecoderMode(mode, exoPlayer.currentPosition.coerceAtLeast(0L))
            },
            onInspectCodecs = { showCodecDialog = true },
            onDismiss = { showDecoderDialog = false },
        )
    }
    if (showCodecDialog) {
        CodecDiagnosticsDialog(onDismiss = { showCodecDialog = false })
    }
}
