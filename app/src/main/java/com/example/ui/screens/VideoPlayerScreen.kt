package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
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
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(UnstableApi::class)
@Composable
fun VideoPlayerScreen(
    request: ActiveVideoRequest,
    userSettings: UserSettings,
    favoriteKeys: Set<String>,
    isInPipMode: Boolean = false,
    onDecoderModeChange: (DecoderMode) -> Unit = {},
    onAudioFxChange: (AudioFxSettings) -> Unit = {},
    onSubtitleStyleChange: (Float?, Long?, Long?, Int?, Float?, String?) -> Unit = { _, _, _, _, _, _ -> },
    onAspectRatioChange: (Float) -> Unit = {},
    onPlayingStateChange: (Boolean) -> Unit = {},
    onPlayInBackground: (MediaItemModel, Long) -> Unit = { _, _ -> },
    onToggleFavorite: (MediaItemModel) -> Unit,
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

    var currentIndex by remember(request) {
        mutableIntStateOf(
            request.queue.indexOfFirst { it.key == request.media.key }.coerceAtLeast(0),
        )
    }
    val currentVideo = request.queue.getOrNull(currentIndex) ?: request.media

    var isPlaying by remember { mutableStateOf(true) }
    var isBuffering by remember { mutableStateOf(false) }
    var positionMs by remember { mutableLongStateOf(request.startPositionMs) }
    var durationMs by remember { mutableLongStateOf(currentVideo.durationMs) }
    var showRemainingTime by remember { mutableStateOf(false) }
    var controlsVisible by remember { mutableStateOf(true) }
    var isLocked by remember { mutableStateOf(false) }
    var playbackSpeed by remember { mutableFloatStateOf(userSettings.defaultPlaybackSpeed) }
    var tempSpeedActive by remember { mutableStateOf(false) }
    var savedSpeedBeforeHold by remember { mutableFloatStateOf(userSettings.defaultPlaybackSpeed) }
    var repeatMode by remember { mutableIntStateOf(Player.REPEAT_MODE_OFF) }
    var shuffleEnabled by remember { mutableStateOf(false) }

    // A-B Loop state
    var loopStartMs by remember(currentVideo.key) { mutableStateOf<Long?>(null) }
    var loopEndMs by remember(currentVideo.key) { mutableStateOf<Long?>(null) }

    // Screen / Zoom / Pan / Rotation
    var resizeMode by remember { mutableStateOf(VideoResizeMode.FIT) }
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var panX by remember { mutableFloatStateOf(0f) }
    var panY by remember { mutableFloatStateOf(0f) }
    var rotationMode by remember { mutableStateOf(RotationMode.AUTO) }
    var decoderMode by remember { mutableStateOf(userSettings.decoderMode) }
    var isAutoFallbackActive by remember { mutableStateOf(false) }
    var attemptedSwFallbackForKey by remember { mutableStateOf<String?>(null) }
    var errorInfo by remember { mutableStateOf<PlaybackErrorInfo?>(null) }
    var resumeOnRebuildMs by remember { mutableLongStateOf(request.startPositionMs) }
    var playerViewRef by remember { mutableStateOf<PlayerView?>(null) }

    // Live A/V and Subtitle sync delay state
    val syncOffsets = remember { SyncOffsets() }
    var audioDelayMs by remember { mutableLongStateOf(0L) }
    var subtitleDelayMs by remember { mutableLongStateOf(0L) }

    // Dialog states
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
    var rawSubtitleUri by remember(currentVideo.key) { mutableStateOf<Uri?>(null) }
    var subtitleUri by remember(currentVideo.key) { mutableStateOf<Uri?>(null) }
    var externalSubtitleName by remember(currentVideo.key) { mutableStateOf<String?>(null) }
    var subtitlesEnabled by remember { mutableStateOf(true) }
    var audioTracks by remember { mutableStateOf<List<AudioTrackOption>>(emptyList()) }
    var subtitleTracks by remember { mutableStateOf<List<SubtitleTrackOption>>(emptyList()) }
    var videoTrackInfo by remember { mutableStateOf<VideoTrackInfo?>(null) }
    var cachedTracks by remember { mutableStateOf<Tracks?>(null) }

    // HUD indicators for gestures
    var hudText by remember { mutableStateOf<String?>(null) }
    var hudTimestamp by remember { mutableLongStateOf(0L) }
    var seekPreviewMs by remember { mutableStateOf<Long?>(null) }
    var brightness by remember {
        mutableFloatStateOf(
            when {
                userSettings.defaultBrightness in 0.05f..1f -> userSettings.defaultBrightness
                activity?.window?.attributes?.screenBrightness?.let { it in 0f..1f } == true ->
                    activity.window.attributes.screenBrightness
                else -> 0.6f
            },
        )
    }
    var volumeLevel by remember {
        mutableFloatStateOf(
            if (userSettings.defaultVolume in 0f..1f) userSettings.defaultVolume
            else audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVolume,
        )
    }

    val exoPlayer = remember(decoderMode) {
        MediaCodecSupport.buildVideoExoPlayer(context, decoderMode, syncOffsets).apply {
            playWhenReady = true
            setPlaybackSpeed(playbackSpeed)
        }
    }

    // Attach real Equalizer/BassBoost/Virtualizer/LoudnessEnhancer to video ExoPlayer session
    DisposableEffect(exoPlayer) {
        val fx = AudioFxManager(exoPlayer.audioSessionId)
        onDispose { fx.release() }
    }

    fun showHud(text: String) {
        hudText = text
        hudTimestamp = System.currentTimeMillis()
    }

    // Apply default volume & brightness on player entry
    LaunchedEffect(Unit) {
        if (userSettings.defaultBrightness in 0.05f..1f) {
            activity?.window?.attributes = activity?.window?.attributes?.apply {
                screenBrightness = userSettings.defaultBrightness
            }
        }
        if (userSettings.defaultVolume in 0f..1f) {
            audioManager.setStreamVolume(
                AudioManager.STREAM_MUSIC,
                (userSettings.defaultVolume * maxVolume).roundToInt(),
                0,
            )
        }
    }

    // Real immersive sticky fullscreen + notch cutout mode + always-on screen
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
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            controller?.show(WindowInsetsCompat.Type.systemBars())
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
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
        showHud(announce ?: "Decoder: ${newMode.shortLabel}")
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
            showHud("Subtitle loaded${displayName?.let { ": $it" } ?: ""}")
        }
    }

    fun goNextVideo() {
        if (request.queue.size <= 1) return
        attemptedSwFallbackForKey = null
        isAutoFallbackActive = false
        resumeOnRebuildMs = 0L
        currentIndex = if (shuffleEnabled) {
            val choices = request.queue.indices.filter { it != currentIndex }
            choices.randomOrNull() ?: currentIndex
        } else {
            (currentIndex + 1) % request.queue.size
        }
    }

    fun goPrevVideo() {
        if (currentIndex > 0) {
            attemptedSwFallbackForKey = null
            isAutoFallbackActive = false
            resumeOnRebuildMs = 0L
            currentIndex--
        } else {
            exoPlayer.seekTo(0L)
            showHud("Restarted")
        }
    }

    // Load video whenever currentVideo or decoder engine changes
    LaunchedEffect(currentVideo.key, exoPlayer) {
        errorInfo = null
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
            showHud("Resumed at ${FormatUtils.formatDuration(startAt)}")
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
                } else if (state == Player.STATE_ENDED) {
                    onSaveProgress(currentVideo, durationMs, durationMs)
                    if (sleepOption == SleepTimerOption.END_OF_MEDIA) {
                        sleepOption = SleepTimerOption.OFF
                    } else if (repeatMode == Player.REPEAT_MODE_ALL) {
                        goNextVideo()
                    } else if (userSettings.autoPlayNextVideo && currentIndex + 1 < request.queue.size) {
                        goNextVideo()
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

    // Periodic progress & A-B loop enforcement
    LaunchedEffect(isPlaying, currentVideo.key, exoPlayer, loopStartMs, loopEndMs) {
        if (!isPlaying && (loopStartMs == null || loopEndMs == null)) {
            positionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            durationMs = exoPlayer.duration.takeIf { it > 0 } ?: durationMs
            return@LaunchedEffect
        }
        while (true) {
            val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
            positionMs = pos
            durationMs = exoPlayer.duration.takeIf { it > 0 } ?: durationMs
            val a = loopStartMs
            val b = loopEndMs
            if (a != null && b != null && b > a + 300L && pos >= b) {
                exoPlayer.seekTo(a)
            }
            delay(if (a != null && b != null) 120L else 450L)
        }
    }

    // Capture a real thumbnail frame if MediaStore / MediaMetadataRetriever couldn't decode it (e.g., MKV/HEVC)
    LaunchedEffect(currentVideo.key, isPlaying, playerViewRef) {
        if (isPlaying && playerViewRef != null) {
            delay(1200L)
            MediaCodecSupport.captureThumbnailIfMissing(context, playerViewRef, currentVideo)
        }
    }

    // Auto-hide controls after 4 seconds
    LaunchedEffect(controlsVisible, isPlaying) {
        if (controlsVisible && isPlaying) {
            delay(4000L)
            controlsVisible = false
        }
    }

    // Auto-hide HUD pill
    LaunchedEffect(hudTimestamp) {
        if (hudText != null && !tempSpeedActive) {
            delay(1300L)
            hudText = null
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
        showHud("Sleep timer paused playback")
    }

    BackHandler {
        if (isLocked) {
            showHud("Player is locked — tap unlock")
        } else {
            onSaveProgress(currentVideo, exoPlayer.currentPosition.coerceAtLeast(0L), durationMs)
            onClose()
        }
    }

    val seekStepSec = userSettings.doubleTapSeekSeconds

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
        contentAlignment = Alignment.Center,
    ) {
        // Video Surface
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
                    VideoResizeMode.STRETCH,
                    VideoResizeMode.RATIO_16_9,
                    VideoResizeMode.RATIO_4_3,
                    VideoResizeMode.RATIO_18_9,
                    VideoResizeMode.RATIO_21_9,
                    -> AspectRatioFrameLayout.RESIZE_MODE_FILL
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
            // Gesture capture layer (brightness, volume, seek, double-tap L/C/R, pinch zoom, pan, long-press 2x, swipe down exit)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(isLocked, userSettings.gesturesEnabled, seekStepSec, zoomScale, exoPlayer) {
                        detectTapGestures(
                            onTap = { controlsVisible = !controlsVisible },
                            onDoubleTap = { offset ->
                                if (isLocked || !userSettings.gesturesEnabled) return@detectTapGestures
                                val w = size.width.toFloat()
                                val stepMs = seekStepSec * 1000L
                                when {
                                    offset.x < w * 0.35f -> {
                                        exoPlayer.seekTo((exoPlayer.currentPosition - stepMs).coerceAtLeast(0L))
                                        showHud("⏪ -${seekStepSec}s")
                                    }
                                    offset.x > w * 0.65f -> {
                                        exoPlayer.seekTo((exoPlayer.currentPosition + stepMs).coerceAtMost(durationMs.coerceAtLeast(0L)))
                                        showHud("⏩ +${seekStepSec}s")
                                    }
                                    else -> {
                                        if (exoPlayer.isPlaying) {
                                            exoPlayer.pause()
                                            showHud("Paused")
                                        } else {
                                            exoPlayer.play()
                                            showHud("Playing")
                                        }
                                    }
                                }
                            },
                            onLongPress = {
                                if (isLocked || !userSettings.gesturesEnabled) return@detectTapGestures
                                savedSpeedBeforeHold = playbackSpeed
                                tempSpeedActive = true
                                exoPlayer.setPlaybackSpeed(2f)
                                showHud("⏩ 2.0x Speed")
                            },
                            onPress = {
                                tryAwaitRelease()
                                if (tempSpeedActive) {
                                    tempSpeedActive = false
                                    exoPlayer.setPlaybackSpeed(savedSpeedBeforeHold)
                                    hudText = null
                                }
                            },
                        )
                    }
                    .pointerInput(isLocked, userSettings.gesturesEnabled) {
                        if (isLocked || !userSettings.gesturesEnabled) return@pointerInput
                        awaitEachGesture {
                            do {
                                val event = awaitPointerEvent()
                                val pressedCount = event.changes.count { it.pressed }
                                if (pressedCount >= 2) {
                                    val zoomChange = event.calculateZoom()
                                    val panChange = event.calculatePan()
                                    if (zoomChange != 1f) {
                                        zoomScale = (zoomScale * zoomChange).coerceIn(1f, 3.5f)
                                        if (zoomScale <= 1.02f) {
                                            panX = 0f
                                            panY = 0f
                                        }
                                        showHud("Zoom ${(zoomScale * 100).roundToInt()}%")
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
                        var dragMode = 0 // 0=none, 1=bright, 2=vol, 3=seek, 4=swipe-down exit
                        var startSeek = 0L
                        var swipeDownDist = 0f
                        val sens = userSettings.gestureSensitivity
                        detectDragGestures(
                            onDragStart = { startOffset ->
                                dragMode = 0
                                swipeDownDist = 0f
                                startSeek = exoPlayer.currentPosition
                                if (startOffset.y < size.height * 0.14f) {
                                    dragMode = 4
                                }
                            },
                            onDragEnd = {
                                if (dragMode == 3 && seekPreviewMs != null) {
                                    exoPlayer.seekTo(seekPreviewMs!!)
                                } else if (dragMode == 4 && swipeDownDist > size.height * 0.18f) {
                                    onSaveProgress(currentVideo, exoPlayer.currentPosition.coerceAtLeast(0L), durationMs)
                                    onClose()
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
                                    1 -> {
                                        brightness = (brightness - (dragAmount.y / size.height) * sens).coerceIn(0.05f, 1f)
                                        activity?.window?.attributes = activity?.window?.attributes?.apply {
                                            screenBrightness = brightness
                                        }
                                        showHud("Brightness ${(brightness * 100).roundToInt()}%")
                                    }
                                    2 -> {
                                        volumeLevel = (volumeLevel - (dragAmount.y / size.height) * sens).coerceIn(0f, 1f)
                                        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, (volumeLevel * maxVolume).roundToInt(), 0)
                                        showHud("Volume ${(volumeLevel * 100).roundToInt()}%")
                                    }
                                    3 -> {
                                        if (durationMs > 0L) {
                                            val deltaMs = ((dragAmount.x / size.width) * 90_000f * sens).toLong()
                                            val next = ((seekPreviewMs ?: startSeek) + deltaMs).coerceIn(0L, durationMs)
                                            seekPreviewMs = next
                                            showHud(FormatUtils.formatDuration(next))
                                        }
                                    }
                                    4 -> swipeDownDist += dragAmount.y
                                }
                            },
                        )
                    },
            )

            // Buffering indicator
            if (isBuffering && errorInfo == null) {
                CircularProgressIndicator(color = Color(0xFF00E5FF), modifier = Modifier.align(Alignment.Center))
            }

            // Error card if codec unsupported
            val currentError = errorInfo
            if (currentError != null) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color(0xF0141824),
                    modifier = Modifier.align(Alignment.Center).padding(24.dp),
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
                            color = Color.White.copy(alpha = 0.65f),
                        )
                        if (currentError.failingMime?.startsWith("video/") == true && !MediaCodecSupport.isFfmpegVideoDecoderAvailable()) {
                            Text(
                                text = "Bundled FFmpeg video decoder is unavailable on this device/ABI.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.72f),
                            )
                        }
                        if (decoderMode != DecoderMode.SW_FFMPEG) {
                            Button(
                                onClick = {
                                    attemptedSwFallbackForKey = currentVideo.key
                                    switchDecoderMode(
                                        newMode = DecoderMode.SW_FFMPEG,
                                        fromPositionMs = positionMs,
                                        announce = "Switched to FFmpeg Video + Audio",
                                        persistGlobally = false,
                                    )
                                    isAutoFallbackActive = true
                                },
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("video_retry_sw_btn"),
                            ) { Text("Retry with FFmpeg (SW)") }
                        } else {
                            Button(
                                onClick = {
                                    attemptedSwFallbackForKey = currentVideo.key
                                    switchDecoderMode(
                                        newMode = DecoderMode.HW_PLUS,
                                        fromPositionMs = positionMs,
                                        announce = "Retrying with HW+ Auto",
                                        persistGlobally = false,
                                    )
                                    isAutoFallbackActive = false
                                },
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("video_retry_hw_btn"),
                            ) { Text("Retry with HW+ Auto") }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { showCodecDialog = true }, modifier = Modifier.weight(1f).height(48.dp)) {
                                Text("Codecs", color = Color.White, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = {
                                    if (!MediaCodecSupport.openWithExternalPlayer(context, currentVideo)) {
                                        showHud("No external player found")
                                    }
                                },
                                modifier = Modifier.weight(1f).height(48.dp),
                            ) { Text("External", color = Color.White, maxLines = 1) }
                        }
                        TextButton(onClick = onClose) { Text("Close Player", color = Color(0xFF00E5FF)) }
                    }
                }
            }

            // Floating HUD pill
            AnimatedVisibility(
                visible = hudText != null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.Center),
            ) {
                Surface(shape = RoundedCornerShape(16.dp), color = Color.Black.copy(alpha = 0.72f)) {
                    Row(modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        val text = hudText.orEmpty()
                        if (text.startsWith("Brightness")) {
                            Icon(Icons.Rounded.BrightnessHigh, contentDescription = null, tint = Color(0xFFFFB020), modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                        } else if (text.startsWith("Volume")) {
                            Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null, tint = Color(0xFF00E5FF), modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text(text, style = MaterialTheme.typography.titleMedium, color = Color.White)
                    }
                }
            }

            // Lock-only floating unlock button
            if (isLocked && controlsVisible) {
                Surface(
                    onClick = { isLocked = false },
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.7f),
                    modifier = Modifier.align(Alignment.CenterStart).padding(start = 20.dp).testTag("video_unlock_btn"),
                ) {
                    Row(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.LockOpen, contentDescription = "Unlock player", tint = Color(0xFF00E5FF))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Unlock", color = Color.White, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            // Full Controls Overlay
            AnimatedVisibility(
                visible = controlsVisible && !isLocked,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize(),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Black.copy(alpha = 0.72f),
                                    Color.Transparent,
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.85f),
                                ),
                            ),
                        ),
                ) {
                    // Top Bar
                    Row(
                        modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 6.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = {
                                onSaveProgress(currentVideo, exoPlayer.currentPosition.coerceAtLeast(0L), durationMs)
                                onClose()
                            },
                            modifier = Modifier.testTag("video_player_back"),
                        ) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White) }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = currentVideo.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val meta = listOfNotNull(
                                currentVideo.extension.takeIf { it.isNotBlank() },
                                videoTrackInfo?.codecLabel?.takeIf { it.isNotBlank() },
                                if (isAutoFallbackActive) "SW Fallback" else null,
                                FormatUtils.formatBytes(currentVideo.sizeBytes).takeIf { currentVideo.sizeBytes > 0L },
                            ).joinToString(" • ")
                            Text(
                                text = meta.ifBlank { currentVideo.folderName },
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.72f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(onClick = { showTrackInfoDialog = true }, modifier = Modifier.testTag("video_track_info_btn")) {
                            Icon(Icons.Rounded.Info, contentDescription = "Media info", tint = Color.White)
                        }
                        IconButton(onClick = { onToggleFavorite(currentVideo) }) {
                            Icon(
                                if (favoriteKeys.contains(currentVideo.key)) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = "Favorite",
                                tint = if (favoriteKeys.contains(currentVideo.key)) Color(0xFFFF5C75) else Color.White,
                            )
                        }
                        IconButton(onClick = { onShare(currentVideo) }) {
                            Icon(Icons.Rounded.Share, contentDescription = "Share", tint = Color.White)
                        }
                        IconButton(onClick = { isLocked = true }, modifier = Modifier.testTag("video_lock_btn")) {
                            Icon(Icons.Rounded.Lock, contentDescription = "Lock controls", tint = Color.White)
                        }
                    }

                    // Center Transport Controls
                    Row(
                        modifier = Modifier.align(Alignment.Center),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        IconButton(onClick = ::goPrevVideo, modifier = Modifier.testTag("video_prev_btn")) {
                            Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous video", tint = Color.White, modifier = Modifier.size(34.dp))
                        }
                        IconButton(
                            onClick = {
                                exoPlayer.seekTo((exoPlayer.currentPosition - seekStepSec * 1000L).coerceAtLeast(0L))
                                showHud("⏪ -${seekStepSec}s")
                            },
                            modifier = Modifier.testTag("video_rew10_btn"),
                        ) { Icon(Icons.Rounded.Replay10, contentDescription = "Rewind", tint = Color.White, modifier = Modifier.size(34.dp)) }
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF00E5FF))
                                .clickable { if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play() }
                                .testTag("video_play_pause_btn"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = Color(0xFF041016),
                                modifier = Modifier.size(38.dp),
                            )
                        }
                        IconButton(
                            onClick = {
                                exoPlayer.seekTo((exoPlayer.currentPosition + seekStepSec * 1000L).coerceAtMost(durationMs.coerceAtLeast(0L)))
                                showHud("⏩ +${seekStepSec}s")
                            },
                            modifier = Modifier.testTag("video_ff10_btn"),
                        ) { Icon(Icons.Rounded.Forward10, contentDescription = "Forward", tint = Color.White, modifier = Modifier.size(34.dp)) }
                        IconButton(onClick = ::goNextVideo, enabled = request.queue.size > 1, modifier = Modifier.testTag("video_next_btn")) {
                            Icon(Icons.Rounded.SkipNext, contentDescription = "Next video", tint = Color.White, modifier = Modifier.size(34.dp))
                        }
                    }

                    // Bottom Controls & Pro Action Chips
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                    ) {
                        val shownPos = seekPreviewMs ?: positionMs
                        val rightTimeText = if (showRemainingTime && durationMs > 0L) {
                            "-${FormatUtils.formatDuration((durationMs - shownPos).coerceAtLeast(0L))}"
                        } else {
                            FormatUtils.formatDuration(durationMs)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(FormatUtils.formatDuration(shownPos), style = MaterialTheme.typography.labelMedium, color = Color.White)
                            Slider(
                                value = if (durationMs > 0L) (shownPos.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f,
                                onValueChange = { frac -> seekPreviewMs = (frac * durationMs).toLong() },
                                onValueChangeFinished = {
                                    seekPreviewMs?.let { exoPlayer.seekTo(it) }
                                    seekPreviewMs = null
                                },
                                colors = SliderDefaults.colors(
                                    thumbColor = Color(0xFF00E5FF),
                                    activeTrackColor = Color(0xFF00E5FF),
                                    inactiveTrackColor = Color.White.copy(alpha = 0.28f),
                                ),
                                modifier = Modifier.weight(1f).padding(horizontal = 8.dp).testTag("video_seek_slider"),
                            )
                            Text(
                                text = rightTimeText,
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { showRemainingTime = !showRemainingTime }
                                    .padding(horizontal = 4.dp, vertical = 6.dp),
                            )
                        }

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            item { PlayerChip(Icons.Rounded.Memory, decoderMode.shortLabel) { showDecoderDialog = true } }
                            item {
                                PlayerChip(Icons.Rounded.Audiotrack, if (audioTracks.size > 1) "Audio (${audioTracks.size})" else "Audio") {
                                    showAudioDialog = true
                                }
                            }
                            item {
                                PlayerChip(Icons.Rounded.ClosedCaption, if (!subtitlesEnabled) "Subs Off" else if (subtitleTracks.any { it.selected }) "Subs On" else "Subtitles") {
                                    showSubtitleDialog = true
                                }
                            }
                            item {
                                PlayerChip(Icons.Rounded.GraphicEq, if (userSettings.audioFx.enabled) "EQ •" else "EQ") {
                                    showEqDialog = true
                                }
                            }
                            item {
                                PlayerChip(Icons.Rounded.Sync, if (audioDelayMs != 0L || subtitleDelayMs != 0L) "Sync •" else "Sync") {
                                    showSyncDialog = true
                                }
                            }
                            item {
                                PlayerChip(Icons.Rounded.Speed, "${if (playbackSpeed % 1f == 0f) playbackSpeed.toInt() else playbackSpeed}x") {
                                    showSpeedDialog = true
                                }
                            }
                            item {
                                val abLabel = when {
                                    loopStartMs != null && loopEndMs != null -> "A-B ✓"
                                    loopStartMs != null -> "Set B"
                                    else -> "A-B"
                                }
                                PlayerChip(Icons.Rounded.Repeat, abLabel) {
                                    when {
                                        loopStartMs == null -> {
                                            loopStartMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                                            showHud("Loop A: ${FormatUtils.formatDuration(loopStartMs!!)}")
                                        }
                                        loopEndMs == null -> {
                                            val cur = exoPlayer.currentPosition.coerceAtLeast(0L)
                                            if (cur > loopStartMs!! + 300L) {
                                                loopEndMs = cur
                                                showHud("A-B Loop Active")
                                            } else {
                                                showHud("Point B must be after A")
                                            }
                                        }
                                        else -> {
                                            loopStartMs = null
                                            loopEndMs = null
                                            showHud("A-B Loop Cleared")
                                        }
                                    }
                                }
                            }
                            item {
                                val stepLabel = "+1 Frame"
                                PlayerChip(Icons.Rounded.PlayArrow, stepLabel) {
                                    exoPlayer.pause()
                                    val fps = videoTrackInfo?.frameRate?.takeIf { it > 1f } ?: 25f
                                    val frameMs = (1000f / fps).roundToInt().coerceIn(16, 100).toLong()
                                    exoPlayer.seekTo((exoPlayer.currentPosition + frameMs).coerceAtMost(durationMs.coerceAtLeast(0L)))
                                    showHud("Frame +${frameMs}ms")
                                }
                            }
                            item {
                                PlayerChip(Icons.Rounded.Replay, "Restart") {
                                    exoPlayer.seekTo(0L)
                                    exoPlayer.play()
                                    showHud("Restarted")
                                }
                            }
                            item {
                                val repIcon = if (repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat
                                val repLabel = when (repeatMode) {
                                    Player.REPEAT_MODE_ONE -> "Repeat 1"
                                    Player.REPEAT_MODE_ALL -> "Repeat All"
                                    else -> "Repeat Off"
                                }
                                PlayerChip(repIcon, repLabel) {
                                    repeatMode = when (repeatMode) {
                                        Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ONE
                                        Player.REPEAT_MODE_ONE -> Player.REPEAT_MODE_ALL
                                        else -> Player.REPEAT_MODE_OFF
                                    }
                                    exoPlayer.repeatMode = if (repeatMode == Player.REPEAT_MODE_ONE) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
                                    showHud(repLabel)
                                }
                            }
                            item {
                                PlayerChip(Icons.Rounded.Shuffle, if (shuffleEnabled) "Shuffle On" else "Shuffle") {
                                    shuffleEnabled = !shuffleEnabled
                                    showHud(if (shuffleEnabled) "Shuffle On" else "Shuffle Off")
                                }
                            }
                            item {
                                PlayerChip(Icons.Rounded.CameraAlt, "Snapshot") {
                                    val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                                    MediaCodecSupport.saveVideoScreenshot(context, playerViewRef, currentVideo, pos) { _, msg ->
                                        showHud(msg)
                                    }
                                }
                            }
                            item {
                                PlayerChip(Icons.Rounded.AspectRatio, resizeMode.label) {
                                    resizeMode = VideoResizeMode.entries[(resizeMode.ordinal + 1) % VideoResizeMode.entries.size]
                                    zoomScale = 1f; panX = 0f; panY = 0f
                                    showHud("Aspect: ${resizeMode.label}")
                                }
                            }
                            item {
                                PlayerChip(Icons.Rounded.ScreenRotation, rotationMode.label) {
                                    rotationMode = RotationMode.entries[(rotationMode.ordinal + 1) % RotationMode.entries.size]
                                    activity?.requestedOrientation = when (rotationMode) {
                                        RotationMode.AUTO -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                                        RotationMode.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                        RotationMode.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                                    }
                                    showHud("Rotation: ${rotationMode.label}")
                                }
                            }
                            item {
                                PlayerChip(Icons.Rounded.Headphones, "BG Audio") {
                                    val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                                    onSaveProgress(currentVideo, pos, durationMs)
                                    onPlayInBackground(currentVideo, pos)
                                }
                            }
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                item {
                                    PlayerChip(Icons.Rounded.PictureInPictureAlt, "PiP") {
                                        controlsVisible = false
                                        onEnterPip()
                                    }
                                }
                            }
                            item {
                                val label = when {
                                    sleepOption == SleepTimerOption.END_OF_MEDIA -> "Sleep: End"
                                    sleepRemainingSec > 0 -> "Sleep ${sleepRemainingSec / 60}m"
                                    else -> "Sleep"
                                }
                                PlayerChip(Icons.Rounded.Bedtime, label) { showSleepDialog = true }
                            }
                        }
                    }
                }
            }
        }
    }

    // Dialogs
    if (showSpeedDialog) {
        PlaybackSpeedDialog(
            currentSpeed = playbackSpeed,
            onSelectSpeed = { speed ->
                playbackSpeed = speed
                exoPlayer.setPlaybackSpeed(speed)
                showHud("Speed ${String.format("%.2fx", speed)}")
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
                    showHud("Audio: ${opt.label}")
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
                showHud("Subtitles off")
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
                    showHud("Subtitle: ${opt.label}")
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
                    showHud("Encoding: $enc")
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
                showHud(if (opt == SleepTimerOption.OFF) "Sleep timer off" else "Sleep: ${opt.label}")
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

@Composable
private fun PlayerChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = Color.White.copy(alpha = 0.14f),
        modifier = Modifier.heightIn(min = 48.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = Color.White)
        }
    }
}
