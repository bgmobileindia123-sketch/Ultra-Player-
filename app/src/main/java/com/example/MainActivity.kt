package com.example

import android.Manifest
import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.PermissionStatus
import com.example.data.model.UltraAppTab
import com.example.data.scanner.FileOperationsHelper
import com.example.data.scanner.MediaPermissionHelper
import com.example.ui.components.CreatePlaylistDialog
import com.example.ui.components.FileDetailsSheet
import com.example.ui.components.MiniAudioPlayer
import com.example.ui.components.PlaylistPickerSheet
import com.example.ui.components.RenameDialog
import com.example.ui.components.SortSheet
import com.example.data.model.PlayerInterfaceStyle
import com.example.ui.screens.AudioPlayerSheet
import com.example.ui.screens.CinematicVideoPlayerScreen
import com.example.ui.screens.MusicScreen
import com.example.ui.screens.PlaylistsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.UltraNavTabs
import com.example.ui.screens.VideoPlayerScreen
import com.example.ui.screens.VideosScreen
import com.example.ui.theme.UltraPlayerTheme
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.UiEvent
import com.example.widget.UltraPlayerWidgetProvider

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()
    private val inPipModeState = mutableStateOf(false)
    private var videoAspectRatio: Float = 16f / 9f
    private var isVideoPlaying: Boolean = false
    private var backgroundAudioEnabled: Boolean = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingIntent(intent)

        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            LaunchedEffect(settings.backgroundAudio) {
                backgroundAudioEnabled = settings.backgroundAudio
            }
            UltraPlayerTheme(
                themeMode = settings.themeMode,
                customAccentHex = settings.customAccentHex,
            ) {
                UltraPlayerApp(
                    viewModel = viewModel,
                    isInPipMode = inPipModeState.value,
                    onVideoAspectRatioChange = { ratio ->
                        videoAspectRatio = ratio.coerceIn(0.42f, 2.38f)
                        updatePipParams()
                    },
                    onVideoPlayingChange = { playing ->
                        isVideoPlaying = playing
                        updatePipParams()
                    },
                    onEnterPip = { enterVideoPip() },
                )
            }
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration,
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        inPipModeState.value = isInPictureInPictureMode
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshPermissionAndScan(fromResume = true)
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            isVideoPlaying &&
            viewModel.uiState.value.activeVideoRequest != null
        ) {
            enterVideoPip()
        }
    }

    override fun onStop() {
        super.onStop()
        val inPip = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && isInPictureInPictureMode
        if (!inPip && !backgroundAudioEnabled && viewModel.audioState.value.isPlaying) {
            viewModel.audioController.pause()
        }
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW) {
            val uri: Uri = intent.data ?: return
            viewModel.openExternalUri(uri, intent.type)
        }
    }

    private fun buildPipParams(): PictureInPictureParams? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return null
        val clamped = videoAspectRatio.coerceIn(0.42f, 2.38f)
        val numerator = (clamped * 1000f).toInt().coerceAtLeast(1)
        val builder = PictureInPictureParams.Builder()
            .setAspectRatio(Rational(numerator, 1000))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setAutoEnterEnabled(isVideoPlaying && viewModel.uiState.value.activeVideoRequest != null)
        }
        return builder.build()
    }

    private fun updatePipParams() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val params = buildPipParams() ?: return
            runCatching { setPictureInPictureParams(params) }
        }
    }

    private fun enterVideoPip() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val params = buildPipParams() ?: return
            runCatching { enterPictureInPictureMode(params) }
        }
    }
}

@Composable
fun UltraPlayerApp(
    viewModel: MainViewModel,
    isInPipMode: Boolean = false,
    onVideoAspectRatioChange: (Float) -> Unit = {},
    onVideoPlayingChange: (Boolean) -> Unit = {},
    onEnterPip: () -> Unit,
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val audioState by viewModel.audioState.collectAsStateWithLifecycle()
    val favoriteKeys by viewModel.favoriteKeys.collectAsStateWithLifecycle()
    val historyItems by viewModel.historyItems.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val allMediaMap by viewModel.allMediaMap.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val appScope = rememberCoroutineScope()
    var pendingIntentActionTag by remember { mutableStateOf("") }
    var pendingCreateFolderName by remember { mutableStateOf<String?>(null) }
    var requestedPermissionsOnStart by remember { mutableStateOf(false) }
    var showSettingsOverlay by remember { mutableStateOf(false) }

    val historyMap = remember(historyItems) { historyItems.associateBy { it.mediaKey } }
    val sortItemsLambda = remember(settings.sortField, settings.sortAscending) {
        { items: List<com.example.data.model.MediaItemModel> ->
            viewModel.sortItems(items, settings)
        }
    }

    // Runtime permission launcher (Android 12/13/14/15+ compatible + notification permission)
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { _ ->
        viewModel.refreshPermissionAndScan()
    }

    fun requestMediaPermissions() {
        val list = MediaPermissionHelper.requiredMediaPermissions().toMutableList()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            list.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        permissionLauncher.launch(list.toTypedArray())
    }

    // First-launch permission prompt
    LaunchedEffect(Unit) {
        if (!requestedPermissionsOnStart && state.permissionStatus == PermissionStatus.DENIED) {
            requestedPermissionsOnStart = true
            requestMediaPermissions()
        }
    }

    // Real MediaStore Delete / Rename consent launcher (API 30+)
    val intentSenderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        viewModel.onIntentSenderResult(
            approved = result.resultCode == Activity.RESULT_OK,
            actionTag = pendingIntentActionTag,
        )
    }

    // Open single video/audio directly via SAF Document Picker
    val openSingleFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            val mime = context.contentResolver.getType(uri)
            viewModel.openExternalUri(uri, mime)
        }
    }

    // Copy selected files into a user-selected directory (SAF)
    val copyTreeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { treeUri ->
        if (treeUri != null) {
            viewModel.copyPendingItemsToTree(treeUri)
        } else {
            viewModel.prepareCopyItems(emptyList())
        }
    }

    // Create subfolder in a user-selected directory (SAF)
    val createFolderTreeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { treeUri ->
        val folderName = pendingCreateFolderName
        pendingCreateFolderName = null
        if (treeUri != null && !folderName.isNullOrBlank()) {
            viewModel.createFolderInTree(treeUri, folderName)
        }
    }

    // Collect ViewModel one-shot events
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.Snackbar -> snackbarHostState.showSnackbar(event.message)
                is UiEvent.LaunchIntentSender -> {
                    pendingIntentActionTag = event.onDoneAction
                    val req = IntentSenderRequest.Builder(event.result.pendingIntent.intentSender).build()
                    intentSenderLauncher.launch(req)
                }
            }
        }
    }

    val openPicker: () -> Unit = {
        openSingleFileLauncher.launch(arrayOf("video/*", "audio/*"))
    }
    val openAppSettings: () -> Unit = {
        FileOperationsHelper.openAppSettings(context)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 700.dp

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    if (!useRail && state.activeVideoRequest == null && !state.showFullAudioPlayer) {
                        Column {
                            MiniAudioPlayer(
                                audioState = audioState,
                                audioProgressFlow = viewModel.audioProgress,
                                onExpand = { viewModel.setFullAudioPlayerVisible(true) },
                                onTogglePlay = { viewModel.audioController.togglePlayPause() },
                                onNext = { viewModel.audioController.next() },
                                onPrevious = { viewModel.audioController.previous() },
                                onSeekTo = { viewModel.audioController.seekTo(it) },
                                onClose = { viewModel.audioController.stopAndClear() },
                            )
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                windowInsets = WindowInsets.navigationBars,
                            ) {
                                UltraNavTabs.forEach { spec ->
                                    val selected = state.selectedTab == spec.tab
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { viewModel.selectTab(spec.tab) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) spec.selectedIcon else spec.unselectedIcon,
                                                contentDescription = spec.tab.label,
                                            )
                                        },
                                        label = { Text(spec.tab.label, maxLines = 1) },
                                        modifier = Modifier.testTag("nav_${spec.tab.name.lowercase()}"),
                                    )
                                }
                            }
                        }
                    }
                },
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    if (useRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        ) {
                            UltraNavTabs.forEach { spec ->
                                val selected = state.selectedTab == spec.tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(spec.tab) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) spec.selectedIcon else spec.unselectedIcon,
                                            contentDescription = spec.tab.label,
                                        )
                                    },
                                    label = { Text(spec.tab.label) },
                                    modifier = Modifier.testTag("rail_${spec.tab.name.lowercase()}"),
                                )
                            }
                        }
                    }

                    Column(modifier = Modifier.weight(1f).fillMaxSize()) {
                        Box(modifier = Modifier.weight(1f)) {
                            Crossfade(
                                targetState = state.selectedTab,
                                animationSpec = tween(durationMillis = 160),
                                label = "tabCrossfade",
                            ) { tab ->
                                when (tab) {
                                    UltraAppTab.VIDEOS, UltraAppTab.HOME, UltraAppTab.FOLDERS, UltraAppTab.SETTINGS -> VideosScreen(
                                        state = state,
                                        settings = settings,
                                        favoriteKeys = favoriteKeys,
                                        historyMap = historyMap,
                                        sortItems = sortItemsLambda,
                                        onRequestPermissions = { requestMediaPermissions() },
                                        onOpenAppSettings = openAppSettings,
                                        onPickSingleFile = openPicker,
                                        onRefreshScan = { viewModel.refreshScan(silent = false) },
                                        onToggleViewMode = viewModel::toggleViewMode,
                                        onOpenSortSheet = { viewModel.setSortSheetVisible(true) },
                                        onPlayVideo = viewModel::openVideo,
                                        onToggleSelect = viewModel::toggleSelection,
                                        onSelectAll = viewModel::selectAll,
                                        onClearSelection = viewModel::clearSelection,
                                        onShareSelected = viewModel::shareItems,
                                        onAddSelectedToPlaylist = { keys -> viewModel.openPlaylistPicker(keys) },
                                        onDeleteSelected = viewModel::requestDelete,
                                        onOpenDetails = viewModel::openDetails,
                                        onClearHistory = viewModel::clearHistory,
                                        onHideFolder = { pathKey -> viewModel.setFolderHidden(pathKey, true) },
                                        hiddenFolders = settings.hiddenFolders,
                                        hiddenVideos = settings.hiddenVideos,
                                        hasPrivatePin = settings.hasPrivatePin,
                                        onHideVideos = { keys -> viewModel.setVideosHidden(keys, true) },
                                        onUnhideVideo = { key -> viewModel.setVideoHidden(key, false) },
                                        onUnhideFolder = { pathKey -> viewModel.setFolderHidden(pathKey, false) },
                                        onSetPin = viewModel::setPrivatePin,
                                        onVerifyPin = viewModel::verifyPrivatePin,
                                        onSelectTheme = viewModel::setThemeMode,
                                        onSelectAccent = viewModel::setCustomAccent,
                                        onAudioFxChange = viewModel::setAudioFx,
                                        onRequestWidget = {
                                            val pinned = UltraPlayerWidgetProvider.requestPinWidget(context)
                                            appScope.launch {
                                                snackbarHostState.showSnackbar(
                                                    if (pinned) "Follow the prompt to add Ultra Player widget to your Home screen"
                                                    else "Long-press your Home screen → Widgets → Ultra Player to add the widget",
                                                )
                                            }
                                        },
                                        onOpenSettings = { showSettingsOverlay = true },
                                    )
                                    UltraAppTab.MUSIC -> MusicScreen(
                                        state = state,
                                        favoriteKeys = favoriteKeys,
                                        currentAudioKey = audioState.currentTrack?.key,
                                        sortItems = sortItemsLambda,
                                        onRequestPermissions = { requestMediaPermissions() },
                                        onOpenAppSettings = openAppSettings,
                                        onPickSingleFile = openPicker,
                                        onRefreshScan = { viewModel.refreshScan(silent = false) },
                                        onOpenSortSheet = { viewModel.setSortSheetVisible(true) },
                                        onPlayAudio = { item, queue -> viewModel.playAudio(item, queue, openSheet = true) },
                                        onToggleSelect = viewModel::toggleSelection,
                                        onSelectAll = viewModel::selectAll,
                                        onClearSelection = viewModel::clearSelection,
                                        onShareSelected = viewModel::shareItems,
                                        onAddSelectedToPlaylist = { keys -> viewModel.openPlaylistPicker(keys) },
                                        onDeleteSelected = viewModel::requestDelete,
                                        onOpenDetails = viewModel::openDetails,
                                        onHideFolder = { pathKey -> viewModel.setFolderHidden(pathKey, true) },
                                        hiddenFolders = settings.hiddenFolders,
                                    )
                                    UltraAppTab.PLAYLISTS -> PlaylistsScreen(
                                        playlists = playlists,
                                        favoriteKeys = favoriteKeys,
                                        allMediaMap = allMediaMap,
                                        historyMap = historyMap,
                                        currentAudioKey = audioState.currentTrack?.key,
                                        hiddenVideos = settings.hiddenVideos,
                                        hiddenFolders = settings.hiddenFolders,
                                        onCreatePlaylist = { viewModel.setCreatePlaylistDialogVisible(true) },
                                        onDeletePlaylist = viewModel::deletePlaylist,
                                        onPlayVideo = viewModel::openVideo,
                                        onPlayAudio = { item, queue -> viewModel.playAudio(item, queue, openSheet = true) },
                                        onOpenDetails = viewModel::openDetails,
                                    )
                                }
                            }
                        }
                        if (useRail && state.activeVideoRequest == null && !state.showFullAudioPlayer) {
                            MiniAudioPlayer(
                                audioState = audioState,
                                audioProgressFlow = viewModel.audioProgress,
                                onExpand = { viewModel.setFullAudioPlayerVisible(true) },
                                onTogglePlay = { viewModel.audioController.togglePlayPause() },
                                onNext = { viewModel.audioController.next() },
                                onPrevious = { viewModel.audioController.previous() },
                                onSeekTo = { viewModel.audioController.seekTo(it) },
                                onClose = { viewModel.audioController.stopAndClear() },
                                modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars),
                            )
                        }
                    }
                }
            }
        }

        // Full-Screen Settings Overlay (opened from Videos 3-dot menu)
        AnimatedVisibility(
            visible = showSettingsOverlay,
            enter = slideInVertically { it / 6 } + fadeIn(),
            exit = slideOutVertically { it / 6 } + fadeOut(),
        ) {
            BackHandler(enabled = showSettingsOverlay) {
                showSettingsOverlay = false
            }
            Surface(
                color = MaterialTheme.colorScheme.background,
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                awaitPointerEvent().changes.forEach { it.consume() }
                            }
                        }
                    }
                    .statusBarsPadding(),
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = { showSettingsOverlay = false },
                            modifier = Modifier.testTag("settings_overlay_back_btn"),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                        Text(
                            text = "Settings",
                            style = MaterialTheme.typography.titleLarge,
                        )
                    }
                    SettingsScreen(
                        settings = settings,
                        permissionStatus = state.permissionStatus,
                        storageStats = state.storageStats,
                        onSelectTheme = viewModel::setThemeMode,
                        onSelectAccent = viewModel::setCustomAccent,
                        onToggleAutoResume = viewModel::setAutoResume,
                        onToggleBackgroundAudio = viewModel::setBackgroundAudio,
                        onSelectDoubleTapSeconds = viewModel::setDoubleTapSeekSeconds,
                        onSelectDecoderMode = viewModel::setDecoderMode,
                        onRequestPermissions = { requestMediaPermissions() },
                        onOpenAppSettings = openAppSettings,
                        onRefreshScan = { viewModel.refreshScan(silent = false) },
                        onClearHistory = viewModel::clearHistory,
                        onSelectDefaultSpeed = viewModel::setDefaultPlaybackSpeed,
                        onSelectDefaultBrightness = viewModel::setDefaultBrightness,
                        onSelectDefaultVolume = viewModel::setDefaultVolume,
                        onToggleAutoPlayNext = viewModel::setAutoPlayNext,
                        onToggleKeepScreenOn = viewModel::setKeepScreenOn,
                        onSelectNotchMode = viewModel::setNotchMode,
                        onToggleGesturesEnabled = viewModel::setGesturesEnabled,
                        onSelectGestureSensitivity = viewModel::setGestureSensitivity,
                        onUpdateSubtitleStyle = viewModel::updateSubtitleStyle,
                        onAudioFxChange = viewModel::setAudioFx,
                        onSelectPlayerInterface = viewModel::setPlayerInterfaceStyle,
                        onSelectCinematicTheme = viewModel::setCinematicTheme,
                        onToggleCinematicLeftPanel = viewModel::setCinematicShowLeftPanel,
                        onToggleCinematicRightPanel = viewModel::setCinematicShowRightPanel,
                        onToggleCinematicSeekThumb = viewModel::setCinematicShowSeekThumbnail,
                        onToggleCinematicAutoLandscape = viewModel::setCinematicAutoLandscape,
                        onClearCache = viewModel::clearAppCache,
                        onResetSettings = viewModel::resetAllSettings,
                        modifier = Modifier.weight(1f).windowInsetsPadding(WindowInsets.navigationBars),
                    )
                }
            }
        }

        // Full-Screen Audio Player Overlay
        AnimatedVisibility(
            visible = state.showFullAudioPlayer && audioState.currentTrack != null,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
        ) {
            AudioPlayerSheet(
                audioState = audioState,
                favoriteKeys = favoriteKeys,
                onDismiss = { viewModel.setFullAudioPlayerVisible(false) },
                onTogglePlayPause = { viewModel.audioController.togglePlayPause() },
                onNext = { viewModel.audioController.next() },
                onPrevious = { viewModel.audioController.previous() },
                onSeekTo = { viewModel.audioController.seekTo(it) },
                onToggleShuffle = { viewModel.audioController.toggleShuffle() },
                onCycleRepeat = { viewModel.audioController.cycleRepeatMode() },
                onPlayQueueIndex = { viewModel.audioController.playIndex(it) },
                onRemoveQueueIndex = { viewModel.audioController.removeFromQueue(it) },
                onSetSleepTimer = viewModel::setSleepTimer,
                onToggleFavorite = viewModel::toggleFavorite,
                onAddToPlaylist = { track -> viewModel.openPlaylistPicker(listOf(track.key)) },
                onShare = { track -> viewModel.shareItems(listOf(track)) },
                audioFx = settings.audioFx,
                onAudioFxChange = viewModel::setAudioFx,
                audioProgressFlow = viewModel.audioProgress,
            )
        }

        // Full-Screen Video Player Overlay (switches between Classic and Premium Cinematic UIs)
        val activeVideo = state.activeVideoRequest
        AnimatedVisibility(
            visible = activeVideo != null,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            if (activeVideo != null) {
                if (settings.playerInterfaceStyle == PlayerInterfaceStyle.CINEMATIC) {
                    CinematicVideoPlayerScreen(
                        request = activeVideo,
                        userSettings = settings,
                        isInPipMode = isInPipMode,
                        onDecoderModeChange = viewModel::setDecoderMode,
                        onAudioFxChange = viewModel::setAudioFx,
                        onSubtitleStyleChange = viewModel::updateSubtitleStyle,
                        onAutoPlayNextChange = viewModel::setAutoPlayNext,
                        onKeepScreenOnChange = viewModel::setKeepScreenOn,
                        onGesturesEnabledChange = viewModel::setGesturesEnabled,
                        onGestureSensitivityChange = viewModel::setGestureSensitivity,
                        onDoubleTapSecondsChange = viewModel::setDoubleTapSeekSeconds,
                        onCinematicThemeChange = viewModel::setCinematicTheme,
                        onLeftPanelToggle = viewModel::setCinematicShowLeftPanel,
                        onRightPanelToggle = viewModel::setCinematicShowRightPanel,
                        onSeekThumbnailToggle = viewModel::setCinematicShowSeekThumbnail,
                        onSwitchToClassicUi = { viewModel.setPlayerInterfaceStyle(PlayerInterfaceStyle.CLASSIC) },
                        onAspectRatioChange = onVideoAspectRatioChange,
                        onPlayingStateChange = onVideoPlayingChange,
                        onPlayInBackground = viewModel::handoffVideoToBackgroundAudio,
                        onShare = { viewModel.shareItems(listOf(it)) },
                        onSaveProgress = viewModel::saveVideoProgress,
                        onEnterPip = onEnterPip,
                        onClose = viewModel::closeVideoPlayer,
                    )
                } else {
                    VideoPlayerScreen(
                        request = activeVideo,
                        userSettings = settings,
                        favoriteKeys = favoriteKeys,
                        isInPipMode = isInPipMode,
                        onDecoderModeChange = viewModel::setDecoderMode,
                        onAudioFxChange = viewModel::setAudioFx,
                        onSubtitleStyleChange = viewModel::updateSubtitleStyle,
                        onAspectRatioChange = onVideoAspectRatioChange,
                        onPlayingStateChange = onVideoPlayingChange,
                        onPlayInBackground = viewModel::handoffVideoToBackgroundAudio,
                        onToggleFavorite = viewModel::toggleFavorite,
                        onShare = { viewModel.shareItems(listOf(it)) },
                        onSaveProgress = viewModel::saveVideoProgress,
                        onEnterPip = onEnterPip,
                        onClose = viewModel::closeVideoPlayer,
                    )
                }
            }
        }
    }

    // Bottom Sheets & Dialogs
    state.detailItem?.let { item ->
        FileDetailsSheet(
            item = item,
            isFavorite = favoriteKeys.contains(item.key),
            onDismiss = { viewModel.openDetails(null) },
            onPlay = {
                if (item.type == com.example.data.model.MediaType.VIDEO) {
                    viewModel.openVideo(item, state.videos)
                } else {
                    viewModel.playAudio(item, state.audioTracks, openSheet = true)
                }
            },
            onToggleFavorite = { viewModel.toggleFavorite(item) },
            onAddToPlaylist = { viewModel.openPlaylistPicker(listOf(item.key)) },
            onRename = { viewModel.openRename(item) },
            onRemoveFromHistory = if (historyMap.containsKey(item.key)) {
                { viewModel.removeFromHistory(item.key) }
            } else null,
            isHidden = settings.hiddenVideos.contains(item.key),
            onToggleHide = if (item.type == com.example.data.model.MediaType.VIDEO) {
                {
                    val currentlyHidden = settings.hiddenVideos.contains(item.key)
                    viewModel.setVideoHidden(item.key, !currentlyHidden)
                }
            } else null,
            onShare = { viewModel.shareItems(listOf(item)) },
            onDelete = { viewModel.requestDelete(listOf(item)) },
        )
    }

    state.renameItem?.let { item ->
        RenameDialog(
            item = item,
            onDismiss = { viewModel.openRename(null) },
            onConfirm = { newName -> viewModel.requestRename(item, newName) },
        )
    }

    state.showPlaylistPickerForKeys?.let { keys ->
        PlaylistPickerSheet(
            playlists = playlists,
            onDismiss = { viewModel.openPlaylistPicker(null) },
            onSelectPlaylist = { pid -> viewModel.addKeysToPlaylist(pid, keys) },
            onCreateNew = { name -> viewModel.createPlaylist(name, keys) },
        )
    }

    if (state.showCreatePlaylistDialog) {
        CreatePlaylistDialog(
            onDismiss = { viewModel.setCreatePlaylistDialogVisible(false) },
            onCreate = { name -> viewModel.createPlaylist(name) },
        )
    }

    if (state.showSortSheet) {
        SortSheet(
            currentField = settings.sortField,
            ascending = settings.sortAscending,
            onDismiss = { viewModel.setSortSheetVisible(false) },
            onSelect = viewModel::setSort,
        )
    }
}
