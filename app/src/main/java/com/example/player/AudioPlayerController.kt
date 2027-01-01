package com.example.player

import android.content.ComponentName
import android.content.Context
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.data.model.MediaItemModel
import com.example.data.model.SleepTimerOption
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AudioProgress(
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
)

data class AudioPlaybackState(
    val currentTrack: MediaItemModel? = null,
    val queue: List<MediaItemModel> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val sleepTimer: SleepTimerOption = SleepTimerOption.OFF,
    val sleepRemainingSec: Int = 0,
    val errorMessage: String? = null,
)

class AudioPlayerController(
    private val context: Context,
    private val onTrackPlayed: (MediaItemModel, Long, Long) -> Unit,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private var tickerJob: Job? = null
    private var sleepJob: Job? = null
    private var pendingQueue: Pair<List<MediaItemModel>, Int>? = null
    private var pendingStartPositionMs: Long = 0L

    private val _state = MutableStateFlow(AudioPlaybackState())
    val state: StateFlow<AudioPlaybackState> = _state.asStateFlow()

    private val _progress = MutableStateFlow(AudioProgress())
    val progress: StateFlow<AudioProgress> = _progress.asStateFlow()

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _state.update { it.copy(isPlaying = isPlaying) }
            if (isPlaying) startTicker() else stopTicker()
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val ctrl = controller ?: return
            val index = ctrl.currentMediaItemIndex
            val queue = _state.value.queue
            val nextTrack = queue.getOrNull(index)
            val pos = ctrl.currentPosition.coerceAtLeast(0L)
            val dur = ctrl.duration.takeIf { d -> d > 0 } ?: nextTrack?.durationMs ?: 0L
            _progress.value = AudioProgress(positionMs = pos, durationMs = dur)
            _state.update {
                it.copy(
                    currentTrack = nextTrack,
                    currentIndex = index,
                    positionMs = pos,
                    durationMs = dur,
                    errorMessage = null,
                )
            }
            if (nextTrack != null) {
                onTrackPlayed(nextTrack, 0L, nextTrack.durationMs)
            }
            if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO &&
                _state.value.sleepTimer == SleepTimerOption.END_OF_MEDIA
            ) {
                ctrl.pause()
                setSleepTimer(SleepTimerOption.OFF)
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val ctrl = controller ?: return
            if (playbackState == Player.STATE_READY) {
                val dur = ctrl.duration.takeIf { d -> d > 0 } ?: _state.value.currentTrack?.durationMs ?: 0L
                _progress.update { it.copy(durationMs = dur) }
                _state.update {
                    it.copy(
                        durationMs = dur,
                        errorMessage = null,
                    )
                }
            } else if (playbackState == Player.STATE_ENDED &&
                _state.value.sleepTimer == SleepTimerOption.END_OF_MEDIA
            ) {
                setSleepTimer(SleepTimerOption.OFF)
            }
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            _state.update { it.copy(shuffleEnabled = shuffleModeEnabled) }
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            _state.update { it.copy(repeatMode = repeatMode) }
        }

        override fun onPlayerError(error: PlaybackException) {
            _state.update {
                it.copy(
                    isPlaying = false,
                    errorMessage = MediaCodecSupport.diagnoseAudioError(error, it.currentTrack),
                )
            }
        }
    }

    fun connect() {
        if (controllerFuture != null) return
        val token = SessionToken(context, ComponentName(context, UltraAudioService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                try {
                    val ctrl = future.get()
                    controller = ctrl
                    ctrl.addListener(playerListener)
                    _state.update {
                        it.copy(
                            isPlaying = ctrl.isPlaying,
                            shuffleEnabled = ctrl.shuffleModeEnabled,
                            repeatMode = ctrl.repeatMode,
                        )
                    }
                    pendingQueue?.let { (list, startIndex) ->
                        val startPos = pendingStartPositionMs
                        pendingQueue = null
                        pendingStartPositionMs = 0L
                        applyQueue(ctrl, list, startIndex, startPos)
                    }
                    if (ctrl.isPlaying) startTicker()
                } catch (_: Exception) {
                    // Connection failed gracefully
                }
            },
            ContextCompat.getMainExecutor(context),
        )
    }

    fun playQueue(tracks: List<MediaItemModel>, startIndex: Int = 0, startPositionMs: Long = 0L) {
        if (tracks.isEmpty()) return
        val safeIdx = startIndex.coerceIn(tracks.indices)
        val safeStartMs = startPositionMs.coerceAtLeast(0L)
        val ctrl = controller
        if (ctrl == null) {
            pendingQueue = tracks to safeIdx
            pendingStartPositionMs = safeStartMs
            connect()
            _state.update {
                it.copy(
                    queue = tracks,
                    currentTrack = tracks[safeIdx],
                    currentIndex = safeIdx,
                    positionMs = safeStartMs,
                    durationMs = tracks[safeIdx].durationMs,
                    errorMessage = null,
                )
            }
            return
        }
        applyQueue(ctrl, tracks, safeIdx, safeStartMs)
    }

    private fun applyQueue(
        ctrl: MediaController,
        tracks: List<MediaItemModel>,
        startIndex: Int,
        startPositionMs: Long = 0L,
    ) {
        val mediaItems = tracks.map { it.toMedia3Item() }
        ctrl.setMediaItems(mediaItems, startIndex, startPositionMs)
        ctrl.prepare()
        ctrl.play()
        val active = tracks[startIndex]
        _state.update {
            it.copy(
                queue = tracks,
                currentTrack = active,
                currentIndex = startIndex,
                positionMs = startPositionMs,
                durationMs = active.durationMs,
                isPlaying = true,
                errorMessage = null,
            )
        }
        onTrackPlayed(active, startPositionMs, active.durationMs)
    }

    fun togglePlayPause() {
        val ctrl = controller ?: return
        if (ctrl.isPlaying) {
            ctrl.pause()
            _state.value.currentTrack?.let {
                onTrackPlayed(it, ctrl.currentPosition.coerceAtLeast(0L), _state.value.durationMs)
            }
        } else {
            if (ctrl.playbackState == Player.STATE_ENDED) {
                ctrl.seekTo(0L)
            }
            ctrl.play()
        }
    }

    fun pause() {
        controller?.pause()
    }

    fun stopAndClear() {
        val ctrl = controller
        _state.value.currentTrack?.let { track ->
            val pos = ctrl?.currentPosition?.coerceAtLeast(0L) ?: _state.value.positionMs
            onTrackPlayed(track, pos, _state.value.durationMs)
        }
        sleepJob?.cancel()
        sleepJob = null
        stopTicker()
        ctrl?.stop()
        ctrl?.clearMediaItems()
        _progress.value = AudioProgress()
        _state.value = AudioPlaybackState()
    }

    fun next() {
        controller?.let { if (it.hasNextMediaItem()) it.seekToNextMediaItem() else it.seekTo(0, 0L) }
    }

    fun previous() {
        controller?.let {
            if (it.currentPosition > 3500L) it.seekTo(0L)
            else if (it.hasPreviousMediaItem()) it.seekToPreviousMediaItem()
            else it.seekTo(0L)
        }
    }

    fun seekTo(positionMs: Long) {
        val safePos = positionMs.coerceAtLeast(0L)
        controller?.seekTo(safePos)
        _progress.update { it.copy(positionMs = safePos) }
        _state.update { it.copy(positionMs = safePos) }
    }

    fun toggleShuffle() {
        val ctrl = controller ?: return
        ctrl.shuffleModeEnabled = !ctrl.shuffleModeEnabled
    }

    fun cycleRepeatMode() {
        val ctrl = controller ?: return
        ctrl.repeatMode = when (ctrl.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    fun playIndex(index: Int) {
        val ctrl = controller ?: return
        if (index in _state.value.queue.indices) {
            ctrl.seekTo(index, 0L)
            ctrl.play()
        }
    }

    fun removeFromQueue(index: Int) {
        val ctrl = controller ?: return
        val currentQueue = _state.value.queue.toMutableList()
        if (index !in currentQueue.indices) return
        currentQueue.removeAt(index)
        ctrl.removeMediaItem(index)
        val newIdx = ctrl.currentMediaItemIndex
        _state.update {
            it.copy(
                queue = currentQueue,
                currentIndex = newIdx,
                currentTrack = currentQueue.getOrNull(newIdx),
            )
        }
    }

    fun moveQueueItem(from: Int, to: Int) {
        val ctrl = controller ?: return
        val currentQueue = _state.value.queue.toMutableList()
        if (from !in currentQueue.indices || to !in currentQueue.indices || from == to) return
        val item = currentQueue.removeAt(from)
        currentQueue.add(to, item)
        ctrl.moveMediaItem(from, to)
        val newIdx = ctrl.currentMediaItemIndex
        _state.update {
            it.copy(
                queue = currentQueue,
                currentIndex = newIdx,
                currentTrack = currentQueue.getOrNull(newIdx),
            )
        }
    }

    fun appendToQueue(track: MediaItemModel) {
        val ctrl = controller
        val updated = _state.value.queue + track
        if (ctrl != null) {
            ctrl.addMediaItem(track.toMedia3Item())
            _state.update { it.copy(queue = updated) }
            if (_state.value.currentTrack == null) {
                playIndex(0)
            }
        } else {
            playQueue(listOf(track), 0)
        }
    }

    fun setSleepTimer(option: SleepTimerOption) {
        sleepJob?.cancel()
        sleepJob = null
        if (option == SleepTimerOption.OFF) {
            _state.update { it.copy(sleepTimer = SleepTimerOption.OFF, sleepRemainingSec = 0) }
            return
        }
        if (option == SleepTimerOption.END_OF_MEDIA) {
            _state.update { it.copy(sleepTimer = option, sleepRemainingSec = 0) }
            return
        }
        val totalSeconds = option.minutes * 60
        _state.update { it.copy(sleepTimer = option, sleepRemainingSec = totalSeconds) }
        sleepJob = scope.launch {
            var remaining = totalSeconds
            while (remaining > 0) {
                delay(1000L)
                remaining--
                _state.update { it.copy(sleepRemainingSec = remaining) }
            }
            controller?.pause()
            _state.update { it.copy(sleepTimer = SleepTimerOption.OFF, sleepRemainingSec = 0) }
        }
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (true) {
                val ctrl = controller
                if (ctrl != null) {
                    val pos = ctrl.currentPosition.coerceAtLeast(0L)
                    val dur = ctrl.duration.takeIf { d -> d > 0 } ?: _progress.value.durationMs
                    val current = _progress.value
                    if (current.positionMs != pos || current.durationMs != dur) {
                        _progress.value = AudioProgress(positionMs = pos, durationMs = dur)
                    }
                }
                delay(500L)
            }
        }
    }

    private fun stopTicker() {
        tickerJob?.cancel()
        tickerJob = null
    }

    fun release() {
        stopTicker()
        sleepJob?.cancel()
        controller?.removeListener(playerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        controller = null
    }

    private fun MediaItemModel.toMedia3Item(): MediaItem {
        val meta = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)
            .setArtworkUri(albumArtUri)
            .build()
        return MediaItem.Builder()
            .setMediaId(key)
            .setUri(uri)
            .setMediaMetadata(meta)
            .build()
    }
}
