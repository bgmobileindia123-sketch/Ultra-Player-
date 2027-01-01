package com.example.player

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.view.PixelCopy
import android.view.SurfaceView
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.MediaClock
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.audio.AudioRendererEventListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.mediacodec.MediaCodecDecoderException
import androidx.media3.exoplayer.mediacodec.MediaCodecRenderer
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.metadata.MetadataOutput
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.text.TextOutput
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.video.VideoRendererEventListener
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.ts.DefaultTsPayloadReaderFactory
import androidx.media3.extractor.ts.TsExtractor
import com.example.data.model.AudioTrackOption
import com.example.data.model.MediaItemModel
import com.example.data.model.SubtitleTrackOption
import com.example.data.model.VideoTrackInfo

import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.NextRenderersFactory

enum class DecoderMode(val label: String, val shortLabel: String, val description: String) {
    HW_PLUS(
        label = "HW+ Auto (Recommended)",
        shortLabel = "HW+",
        description = "Hardware video & audio first, with automatic FFmpeg software video (HEVC, H.264, VP9, AV1) & audio fallback (AC-3, E-AC-3, DTS, FLAC, Opus, ALAC).",
    ),
    HW_ONLY(
        label = "Hardware Only",
        shortLabel = "HW",
        description = "Uses device hardware decoders only for lowest battery use (FFmpeg disabled).",
    ),
    SW_FFMPEG(
        label = "SW (FFmpeg Video + Audio)",
        shortLabel = "SW-FF",
        description = "Prioritizes bundled FFmpeg software video (incl. 10-bit HEVC, H.264, VP9, AV1/dav1d) and FFmpeg audio decoders, bypassing faulty platform SW codecs.",
    ),
}

/**
 * Holds live A/V and subtitle delay offsets (in milliseconds) read by ExoPlayer renderers
 * without requiring a player rebuild.
 *  - positive audioDelayMs: delays audio relative to video (+500ms = audio plays 0.5s later).
 *  - positive subtitleDelayMs: delays subtitles relative to video (+500ms = subs appear 0.5s later).
 */
class SyncOffsets(
    @Volatile var audioDelayMs: Long = 0L,
    @Volatile var subtitleDelayMs: Long = 0L,
)

@OptIn(UnstableApi::class)
private class OffsetMediaClock(
    private val delegate: MediaClock,
    private val delayUsProvider: () -> Long,
) : MediaClock {
    override fun getPositionUs(): Long {
        val shifted = delegate.positionUs + delayUsProvider()
        return shifted.coerceAtLeast(0L)
    }

    override fun hasSkippedSilenceSinceLastCall(): Boolean = delegate.hasSkippedSilenceSinceLastCall()

    override fun setPlaybackParameters(playbackParameters: PlaybackParameters) {
        delegate.playbackParameters = playbackParameters
    }

    override fun getPlaybackParameters(): PlaybackParameters = delegate.playbackParameters
}

@OptIn(UnstableApi::class)
private class OffsetAudioRenderer(
    private val delegate: Renderer,
    private val delayUsProvider: () -> Long,
) : Renderer by delegate {
    private var cachedClock: MediaClock? = null
    private var wrappedClock: OffsetMediaClock? = null

    override fun getMediaClock(): MediaClock? {
        val base = delegate.mediaClock ?: return null
        if (base !== cachedClock || wrappedClock == null) {
            cachedClock = base
            wrappedClock = OffsetMediaClock(base, delayUsProvider)
        }
        return wrappedClock
    }
}

@OptIn(UnstableApi::class)
private class OffsetTextRenderer(
    private val delegate: Renderer,
    private val delayUsProvider: () -> Long,
) : Renderer by delegate {
    override fun render(positionUs: Long, elapsedRealtimeUs: Long) {
        val adjusted = (positionUs - delayUsProvider()).coerceAtLeast(0L)
        delegate.render(adjusted, elapsedRealtimeUs)
    }
}

data class CodecCapability(
    val name: String,
    val mimeType: String,
    val isVideo: Boolean,
    val hasHardware: Boolean,
    val hasSoftware: Boolean,
    val hasFfmpegExtension: Boolean,
    val decoderNames: List<String>,
    val note: String? = null,
) {
    val isSupported: Boolean get() = hasHardware || hasSoftware || hasFfmpegExtension
    val statusLabel: String
        get() = buildList {
            if (hasHardware) add("HW")
            if (hasSoftware) add("SW")
            if (hasFfmpegExtension) add("FFmpeg")
        }.joinToString(" + ").ifEmpty { "Not Available" }
}

data class ExtractorStatus(
    val containerLabel: String,
    val className: String,
    val isAvailable: Boolean,
)

data class PlaybackErrorInfo(
    val title: String,
    val message: String,
    val failingMime: String?,
    val errorCodeName: String,
    val canRetryWithSoftware: Boolean,
)

@OptIn(UnstableApi::class)
object MediaCodecSupport {

    val SUPPORTED_VIDEO_CONTAINERS = listOf(
        "MKV", "MP4", "AVI", "MOV", "FLV", "WebM", "TS", "M4V", "3GP",
    )

    val SUPPORTED_AUDIO_CONTAINERS = listOf(
        "MP3", "M4A", "AAC", "AC3", "E-AC3", "DTS", "FLAC", "WAV", "OGG", "Opus", "ALAC",
    )

    private val ffmpegVideoMimes = setOf(
        MimeTypes.VIDEO_H265,
        MimeTypes.VIDEO_H264,
        MimeTypes.VIDEO_VP8,
        MimeTypes.VIDEO_VP9,
        MimeTypes.VIDEO_AV1,
        MimeTypes.VIDEO_MPEG2,
        MimeTypes.VIDEO_MP4V,
        "video/divx",
        "video/xvid",
    )

    private val ffmpegAudioMimes = setOf(
        MimeTypes.AUDIO_AC3,
        MimeTypes.AUDIO_E_AC3,
        MimeTypes.AUDIO_E_AC3_JOC,
        MimeTypes.AUDIO_DTS,
        MimeTypes.AUDIO_DTS_HD,
        MimeTypes.AUDIO_DTS_EXPRESS,
        MimeTypes.AUDIO_TRUEHD,
        MimeTypes.AUDIO_AAC,
        MimeTypes.AUDIO_MPEG,
        MimeTypes.AUDIO_FLAC,
        MimeTypes.AUDIO_OPUS,
        MimeTypes.AUDIO_VORBIS,
        MimeTypes.AUDIO_ALAC,
        MimeTypes.AUDIO_RAW,
    )

    private data class CodecSpec(
        val label: String,
        val primaryMime: String,
        val fallbackMimes: List<String> = emptyList(),
        val isVideo: Boolean,
        val note: String? = null,
    )

    private val inspectedCodecs = listOf(
        CodecSpec("H.264 / AVC", MimeTypes.VIDEO_H264, isVideo = true),
        CodecSpec("H.265 / HEVC", MimeTypes.VIDEO_H265, isVideo = true),
        CodecSpec("VP8", MimeTypes.VIDEO_VP8, isVideo = true),
        CodecSpec("VP9", MimeTypes.VIDEO_VP9, isVideo = true),
        CodecSpec("AV1", MimeTypes.VIDEO_AV1, isVideo = true),
        CodecSpec("MPEG-4", MimeTypes.VIDEO_MP4V, isVideo = true),
        CodecSpec("MPEG-2", MimeTypes.VIDEO_MPEG2, isVideo = true),
        CodecSpec(
            "DivX / Xvid",
            "video/divx",
            fallbackMimes = listOf("video/xvid", MimeTypes.VIDEO_MP4V),
            isVideo = true,
            note = "MPEG-4 ASP compatible",
        ),
        CodecSpec("MP3", MimeTypes.AUDIO_MPEG, isVideo = false),
        CodecSpec("AAC", MimeTypes.AUDIO_AAC, isVideo = false),
        CodecSpec("AC-3 (Dolby Digital)", MimeTypes.AUDIO_AC3, isVideo = false),
        CodecSpec("E-AC-3 (Dolby Digital+)", MimeTypes.AUDIO_E_AC3, isVideo = false),
        CodecSpec("DTS", MimeTypes.AUDIO_DTS, isVideo = false),
        CodecSpec("DTS-HD", MimeTypes.AUDIO_DTS_HD, isVideo = false),
        CodecSpec("TrueHD", MimeTypes.AUDIO_TRUEHD, isVideo = false),
        CodecSpec("FLAC", MimeTypes.AUDIO_FLAC, isVideo = false),
        CodecSpec("WAV / PCM", MimeTypes.AUDIO_RAW, isVideo = false),
        CodecSpec("OGG / Vorbis", MimeTypes.AUDIO_VORBIS, isVideo = false),
        CodecSpec("Opus", MimeTypes.AUDIO_OPUS, isVideo = false),
        CodecSpec("ALAC", MimeTypes.AUDIO_ALAC, isVideo = false),
    )

    private val ffmpegLibraryClasses = listOf(
        "io.github.anilbeesetti.nextlib.media3ext.ffdecoder.FfmpegLibrary",
        "androidx.media3.decoder.ffmpeg.FfmpegLibrary",
        "org.jellyfin.media3.decoder.ffmpeg.FfmpegLibrary",
    )

    private val ffmpegVideoRendererClasses = listOf(
        "io.github.anilbeesetti.nextlib.media3ext.ffdecoder.FfmpegVideoRenderer",
        "androidx.media3.decoder.ffmpeg.FfmpegVideoRenderer",
    )

    fun isFfmpegExtensionAvailable(): Boolean {
        for (className in ffmpegLibraryClasses) {
            try {
                val clazz = Class.forName(className)
                val method = clazz.getMethod("isAvailable")
                val result = method.invoke(null) as? Boolean
                if (result == true) return true
            } catch (_: Throwable) {
                // Try next class name
            }
        }
        return false
    }

    /**
     * Checks at runtime whether NextLib / Media3 FFmpeg video renderer & native decoder
     * library are bundled and loaded on this device ABI.
     */
    fun isFfmpegVideoDecoderAvailable(): Boolean {
        if (!isFfmpegExtensionAvailable()) return false
        return ffmpegVideoRendererClasses.any { fqcn ->
            try {
                Class.forName(fqcn)
                true
            } catch (_: Throwable) {
                false
            }
        }
    }

    fun getFfmpegVideoDecoderNote(): String {
        return if (isFfmpegVideoDecoderAvailable()) {
            "Active via NextLib FFmpeg (H.265/HEVC incl. 10-bit, H.264, VP8/VP9, MPEG-4, AV1/dav1d)."
        } else if (ffmpegVideoRendererClasses.any { try { Class.forName(it); true } catch (_: Throwable) { false } }) {
            "Bundled in build (native FFmpeg video library could not load on this device/ABI)."
        } else {
            "Unavailable in this build."
        }
    }

    fun getFfmpegVersion(): String? {
        for (className in ffmpegLibraryClasses) {
            try {
                val clazz = Class.forName(className)
                val avail = clazz.getMethod("isAvailable").invoke(null) as? Boolean
                if (avail == true) {
                    return clazz.getMethod("getVersion").invoke(null) as? String
                }
            } catch (_: Throwable) {
                // Try next
            }
        }
        return null
    }

    /**
     * Checks at runtime which Media3 container extractors are actually registered in
     * DefaultExtractorsFactory (including AviExtractor, MatroskaExtractor, FlvExtractor, etc.).
     */
    fun inspectExtractors(): List<ExtractorStatus> {
        val registeredNames = try {
            buildExtractorsFactory().createExtractors().map { it.javaClass.name }.toSet()
        } catch (_: Throwable) {
            emptySet()
        }
        val expected = listOf(
            "MKV / MKA / WebM" to "androidx.media3.extractor.mkv.MatroskaExtractor",
            "MP4 / MOV / M4V / 3GP" to "androidx.media3.extractor.mp4.Mp4Extractor",
            "Fragmented MP4" to "androidx.media3.extractor.mp4.FragmentedMp4Extractor",
            "AVI" to "androidx.media3.extractor.avi.AviExtractor",
            "FLV" to "androidx.media3.extractor.flv.FlvExtractor",
            "MPEG-TS / M2TS" to "androidx.media3.extractor.ts.TsExtractor",
            "MPEG-PS" to "androidx.media3.extractor.ts.PsExtractor",
            "MP3" to "androidx.media3.extractor.mp3.Mp3Extractor",
            "FLAC" to "androidx.media3.extractor.flac.FlacExtractor",
            "OGG / Opus / Vorbis" to "androidx.media3.extractor.ogg.OggExtractor",
            "WAV / PCM" to "androidx.media3.extractor.wav.WavExtractor",
            "AC-3 / E-AC-3" to "androidx.media3.extractor.ts.Ac3Extractor",
            "AAC / ADTS" to "androidx.media3.extractor.ts.AdtsExtractor",
        )
        return expected.map { (label, fqcn) ->
            val present = fqcn in registeredNames || try {
                Class.forName(fqcn)
                true
            } catch (_: Throwable) {
                false
            }
            ExtractorStatus(containerLabel = label, className = fqcn.substringAfterLast('.'), isAvailable = present)
        }
    }

    private val specificContainerMimes = setOf(
        MimeTypes.VIDEO_MATROSKA,
        "video/mkv",
        "video/x-matroska",
        MimeTypes.VIDEO_AVI,
        "video/avi",
        "video/x-msvideo",
        MimeTypes.VIDEO_FLV,
        "video/x-flv",
        MimeTypes.VIDEO_MP4,
        MimeTypes.VIDEO_WEBM,
        MimeTypes.VIDEO_MP2T,
        "video/quicktime",
        MimeTypes.VIDEO_H263,
        "video/3gpp",
        "video/mpeg",
    )

    /**
     * Passes only explicit container MIME types to MediaItem.Builder.
     * Wildcards ("video/" + "*") or generic "application/octet-stream" are omitted
     * so Media3 falls back to accurate header sniffing across DefaultExtractorsFactory.
     */
    fun sanitizeMediaItemMime(mimeType: String?): String? {
        val clean = mimeType?.trim()?.lowercase().orEmpty()
        if (clean.isEmpty() || clean.endsWith("/*") || clean == "application/octet-stream") return null
        return if (clean in specificContainerMimes) clean else null
    }

    private fun isFfmpegMimeSupported(mimeType: String, isVideo: Boolean): Boolean {
        if (!isFfmpegExtensionAvailable()) return false
        if (isVideo && !isFfmpegVideoDecoderAvailable()) return false
        if (isVideo && mimeType !in ffmpegVideoMimes) return false
        if (!isVideo && mimeType !in ffmpegAudioMimes) return false
        for (className in ffmpegLibraryClasses) {
            try {
                val clazz = Class.forName(className)
                val method = clazz.getMethod("supportsFormat", String::class.java)
                val result = method.invoke(null, mimeType) as? Boolean
                if (result != null) return result
            } catch (_: Throwable) {
                // Fallback below
            }
        }
        return false
    }

    private fun isSoftwareDecoder(info: MediaCodecInfo): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            info.isSoftwareOnly || !info.isHardwareAccelerated
        } else {
            val lower = info.name.lowercase()
            lower.startsWith("omx.google.") ||
                lower.startsWith("omx.ffmpeg.") ||
                lower.startsWith("c2.android.") ||
                lower.contains(".sw.") ||
                lower.contains("software")
        }
    }

    fun inspectDeviceCodecs(): List<CodecCapability> {
        val codecInfos = try {
            MediaCodecList(MediaCodecList.ALL_CODECS).codecInfos
                .filter { !it.isEncoder }
        } catch (_: Throwable) {
            emptyList()
        }

        return inspectedCodecs.map { spec ->
            val mimesToCheck = listOf(spec.primaryMime) + spec.fallbackMimes
            val matching = codecInfos.filter { info ->
                info.supportedTypes.any { type ->
                    mimesToCheck.any { candidate -> type.equals(candidate, ignoreCase = true) }
                }
            }
            val directMatch = codecInfos.any { info ->
                info.supportedTypes.any { it.equals(spec.primaryMime, ignoreCase = true) }
            }
            val hasHw = matching.any { !isSoftwareDecoder(it) }
            val hasSw = matching.any { isSoftwareDecoder(it) }
            val hasFfmpeg = isFfmpegMimeSupported(spec.primaryMime, spec.isVideo) ||
                spec.fallbackMimes.any { isFfmpegMimeSupported(it, spec.isVideo) }
            val resolvedNote = when {
                !directMatch && matching.isNotEmpty() && spec.note != null -> "Via ${spec.note}"
                else -> spec.note
            }
            CodecCapability(
                name = spec.label,
                mimeType = spec.primaryMime,
                isVideo = spec.isVideo,
                hasHardware = hasHw,
                hasSoftware = hasSw,
                hasFfmpegExtension = hasFfmpeg,
                decoderNames = matching.map { it.name }.distinct().take(4),
                note = resolvedNote,
            )
        }
    }

    private fun softwareFirstCodecSelector(
        mimeType: String,
        requiresSecure: Boolean,
        requiresTunneling: Boolean,
    ) = MediaCodecSelector.DEFAULT.getDecoderInfos(mimeType, requiresSecure, requiresTunneling)
        .sortedByDescending { info ->
            val lower = info.name.lowercase()
            lower.startsWith("c2.android.") ||
                lower.startsWith("omx.google.") ||
                lower.contains(".sw.")
        }

    fun buildRenderersFactory(
        context: Context,
        decoderMode: DecoderMode,
        syncOffsets: SyncOffsets? = null,
    ): DefaultRenderersFactory {
        val factory = object : NextRenderersFactory(context) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean,
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .setAudioProcessors(arrayOf(BalanceMonoAudioProcessor { LiveAudioFxBridge.current }))
                    .build()
            }

            override fun createRenderers(
                eventHandler: Handler,
                videoRendererEventListener: VideoRendererEventListener,
                audioRendererEventListener: AudioRendererEventListener,
                textRendererOutput: TextOutput,
                metadataRendererOutput: MetadataOutput,
            ): Array<Renderer> {
                val base = super.createRenderers(
                    eventHandler,
                    videoRendererEventListener,
                    audioRendererEventListener,
                    textRendererOutput,
                    metadataRendererOutput,
                )
                if (syncOffsets == null) return base
                return base.map { renderer ->
                    when (renderer.trackType) {
                        C.TRACK_TYPE_TEXT -> OffsetTextRenderer(renderer) {
                            syncOffsets.subtitleDelayMs * 1000L
                        }
                        C.TRACK_TYPE_AUDIO -> OffsetAudioRenderer(renderer) {
                            syncOffsets.audioDelayMs * 1000L
                        }
                        else -> renderer
                    }
                }.toTypedArray()
            }
        }
        val extensionMode = when (decoderMode) {
            DecoderMode.HW_PLUS -> DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON
            DecoderMode.SW_FFMPEG -> DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER
            DecoderMode.HW_ONLY -> DefaultRenderersFactory.EXTENSION_RENDERER_MODE_OFF
        }
        factory.setExtensionRendererMode(extensionMode)
        factory.setEnableDecoderFallback(true)
        factory.setAllowedVideoJoiningTimeMs(5000L)
        return factory
    }

    fun buildExtractorsFactory(): DefaultExtractorsFactory {
        return DefaultExtractorsFactory()
            .setConstantBitrateSeekingEnabled(true)
            .setConstantBitrateSeekingAlwaysEnabled(true)
            .setMatroskaExtractorFlags(0)
            .setTsExtractorMode(TsExtractor.MODE_MULTI_PMT)
            .setTsExtractorFlags(
                DefaultTsPayloadReaderFactory.FLAG_ALLOW_NON_IDR_KEYFRAMES or
                    DefaultTsPayloadReaderFactory.FLAG_ENABLE_HDMV_DTS_AUDIO_STREAMS or
                    DefaultTsPayloadReaderFactory.FLAG_DETECT_ACCESS_UNITS,
            )
    }

    fun buildVideoExoPlayer(
        context: Context,
        decoderMode: DecoderMode,
        syncOffsets: SyncOffsets = SyncOffsets(),
    ): ExoPlayer {
        val renderersFactory = buildRenderersFactory(context, decoderMode, syncOffsets)
        val extractorsFactory = buildExtractorsFactory()
        val mediaSourceFactory = DefaultMediaSourceFactory(context, extractorsFactory)

        val trackSelector = DefaultTrackSelector(context).apply {
            setParameters(
                buildUponParameters()
                    .setAllowVideoMixedMimeTypeAdaptiveness(true)
                    .setAllowAudioMixedMimeTypeAdaptiveness(true)
                    .setAllowAudioMixedSampleRateAdaptiveness(true)
                    .setAllowAudioMixedChannelCountAdaptiveness(true)
                    .setAllowMultipleAdaptiveSelections(true)
                    .setTunnelingEnabled(false),
            )
        }

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()

        return ExoPlayer.Builder(context, renderersFactory)
            .setMediaSourceFactory(mediaSourceFactory)
            .setTrackSelector(trackSelector)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setSeekBackIncrementMs(10_000L)
            .setSeekForwardIncrementMs(10_000L)
            .setVideoScalingMode(C.VIDEO_SCALING_MODE_SCALE_TO_FIT)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()
    }

    fun friendlyCodecName(mimeType: String?, codecs: String? = null): String {
        val m = mimeType?.lowercase().orEmpty()
        return when {
            m == MimeTypes.VIDEO_H264.lowercase() || m.contains("avc") -> "H.264 / AVC"
            m == MimeTypes.VIDEO_H265.lowercase() || m.contains("hevc") -> "H.265 / HEVC"
            m == MimeTypes.VIDEO_AV1.lowercase() || m.contains("av01") -> "AV1"
            m == MimeTypes.VIDEO_VP9.lowercase() -> "VP9"
            m == MimeTypes.VIDEO_VP8.lowercase() -> "VP8"
            m == MimeTypes.VIDEO_MPEG2.lowercase() -> "MPEG-2"
            m.contains("divx") -> "DivX"
            m.contains("xvid") -> "Xvid"
            m == MimeTypes.VIDEO_MP4V.lowercase() -> "MPEG-4"
            m == MimeTypes.AUDIO_E_AC3_JOC.lowercase() -> "E-AC-3 JOC"
            m == MimeTypes.AUDIO_E_AC3.lowercase() || m.contains("eac3") -> "E-AC-3"
            m == MimeTypes.AUDIO_AC3.lowercase() || m.contains("ac3") -> "AC-3"
            m == MimeTypes.AUDIO_DTS_HD.lowercase() -> "DTS-HD"
            m == MimeTypes.AUDIO_DTS_EXPRESS.lowercase() -> "DTS Express"
            m == MimeTypes.AUDIO_DTS.lowercase() -> "DTS"
            m == MimeTypes.AUDIO_TRUEHD.lowercase() -> "TrueHD"
            m == MimeTypes.AUDIO_ALAC.lowercase() -> "ALAC"
            m == MimeTypes.AUDIO_FLAC.lowercase() -> "FLAC"
            m == MimeTypes.AUDIO_OPUS.lowercase() -> "Opus"
            m == MimeTypes.AUDIO_VORBIS.lowercase() -> "Vorbis"
            m == MimeTypes.AUDIO_AAC.lowercase() || m.contains("mp4a") -> "AAC"
            m == MimeTypes.AUDIO_MPEG.lowercase() -> "MP3"
            m == MimeTypes.AUDIO_RAW.lowercase() -> "PCM / WAV"
            m == MimeTypes.APPLICATION_SUBRIP.lowercase() -> "SRT"
            m == MimeTypes.TEXT_VTT.lowercase() -> "WebVTT"
            m == MimeTypes.TEXT_SSA.lowercase() -> "ASS / SSA"
            m == MimeTypes.APPLICATION_TTML.lowercase() -> "TTML"
            m == MimeTypes.APPLICATION_PGS.lowercase() -> "PGS"
            m == MimeTypes.APPLICATION_DVBSUBS.lowercase() -> "DVB Sub"
            m == MimeTypes.APPLICATION_VOBSUB.lowercase() -> "VobSub"
            !codecs.isNullOrBlank() -> codecs.uppercase()
            m.isNotBlank() -> m.substringAfter('/').uppercase()
            else -> "Unknown"
        }
    }

    fun channelLabel(channelCount: Int): String = when (channelCount) {
        1 -> "Mono"
        2 -> "2.0"
        3 -> "2.1"
        6 -> "5.1"
        8 -> "7.1"
        else -> if (channelCount > 0) "${channelCount}ch" else ""
    }

    fun extractVideoTrackInfo(tracks: Tracks?): VideoTrackInfo? {
        val group = tracks?.groups?.firstOrNull { it.type == C.TRACK_TYPE_VIDEO && it.isSelected }
            ?: tracks?.groups?.firstOrNull { it.type == C.TRACK_TYPE_VIDEO }
            ?: return null
        val selectedIndex = (0 until group.length).firstOrNull { group.isTrackSelected(it) } ?: 0
        val fmt = group.getTrackFormat(selectedIndex)
        val mime = fmt.sampleMimeType.orEmpty()
        return VideoTrackInfo(
            codecLabel = friendlyCodecName(mime, fmt.codecs),
            mimeType = mime,
            width = fmt.width.coerceAtLeast(0),
            height = fmt.height.coerceAtLeast(0),
            frameRate = fmt.frameRate.takeIf { it > 0f } ?: 0f,
            isSupported = group.isTrackSupported(selectedIndex),
        )
    }

    fun extractAudioTracks(tracks: Tracks): List<AudioTrackOption> {
        val options = mutableListOf<AudioTrackOption>()
        tracks.groups.forEachIndexed { gIdx, group ->
            if (group.type == C.TRACK_TYPE_AUDIO) {
                for (tIdx in 0 until group.length) {
                    val fmt = group.getTrackFormat(tIdx)
                    val mime = fmt.sampleMimeType.orEmpty()
                    val codec = friendlyCodecName(mime, fmt.codecs)
                    val lang = fmt.language?.takeIf { it != "und" }?.uppercase() ?: "UND"
                    val label = fmt.label?.takeIf { it.isNotBlank() }
                        ?: "$lang • $codec".trim()
                    options.add(
                        AudioTrackOption(
                            groupIndex = gIdx,
                            trackIndex = tIdx,
                            label = label,
                            language = lang,
                            codecLabel = codec,
                            mimeType = mime,
                            channelsLabel = channelLabel(fmt.channelCount),
                            sampleRateHz = fmt.sampleRate.coerceAtLeast(0),
                            isSupported = group.isTrackSupported(tIdx),
                            selected = group.isTrackSelected(tIdx),
                        ),
                    )
                }
            }
        }
        return options
    }

    fun extractSubtitleTracks(tracks: Tracks, externalUri: Uri?): List<SubtitleTrackOption> {
        val options = mutableListOf<SubtitleTrackOption>()
        tracks.groups.forEachIndexed { gIdx, group ->
            if (group.type == C.TRACK_TYPE_TEXT) {
                for (tIdx in 0 until group.length) {
                    val fmt = group.getTrackFormat(tIdx)
                    val mime = fmt.sampleMimeType.orEmpty()
                    val codec = friendlyCodecName(mime, fmt.codecs)
                    val lang = fmt.language?.takeIf { it != "und" }?.uppercase() ?: "UND"
                    val isExt = externalUri != null && (fmt.id?.contains("external", ignoreCase = true) == true ||
                        fmt.label?.contains("External", ignoreCase = true) == true)
                    val label = fmt.label?.takeIf { it.isNotBlank() }
                        ?: if (isExt) "External Subtitle" else "Subtitle ${options.size + 1} ($lang)"
                    options.add(
                        SubtitleTrackOption(
                            groupIndex = gIdx,
                            trackIndex = tIdx,
                            label = label,
                            language = lang,
                            codecLabel = codec,
                            mimeType = mime,
                            isSupported = group.isTrackSupported(tIdx),
                            isExternal = isExt,
                            selected = group.isTrackSelected(tIdx),
                        ),
                    )
                }
            }
        }
        return options
    }

    fun resolveDisplayName(context: Context, uri: Uri): String? {
        return try {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    cursor.getString(0)?.takeIf { it.isNotBlank() }
                } else {
                    null
                }
            }
        } catch (_: Exception) {
            null
        } ?: uri.lastPathSegment?.substringAfterLast('/')
    }

    fun detectSubtitleMime(context: Context, uri: Uri): String {
        val name = resolveDisplayName(context, uri).orEmpty().lowercase()
        val raw = uri.toString().lowercase()
        return when {
            name.endsWith(".vtt") || raw.endsWith(".vtt") -> MimeTypes.TEXT_VTT
            name.endsWith(".ass") || name.endsWith(".ssa") || raw.endsWith(".ass") || raw.endsWith(".ssa") -> MimeTypes.TEXT_SSA
            name.endsWith(".ttml") || name.endsWith(".xml") -> MimeTypes.APPLICATION_TTML
            else -> MimeTypes.APPLICATION_SUBRIP
        }
    }

    fun diagnosePlaybackError(
        error: PlaybackException,
        video: MediaItemModel,
        tracks: Tracks?,
        currentMode: DecoderMode,
    ): PlaybackErrorInfo {
        var failingMime: String? = null
        var decoderName: String? = null
        var cause: Throwable? = error.cause
        while (cause != null) {
            when (cause) {
                is MediaCodecRenderer.DecoderInitializationException -> {
                    failingMime = cause.mimeType
                    decoderName = cause.codecInfo?.name
                }
                is MediaCodecDecoderException -> {
                    decoderName = cause.codecInfo?.name
                }
            }
            cause = cause.cause
        }

        if (failingMime == null && tracks != null) {
            val unsupportedFormat = tracks.groups
                .filter { !it.isSupported && (it.type == C.TRACK_TYPE_VIDEO || it.type == C.TRACK_TYPE_AUDIO) }
                .firstNotNullOfOrNull { it.getTrackFormat(0).sampleMimeType }
            failingMime = unsupportedFormat
        }

        val ext = video.extension.ifBlank { "VIDEO" }
        val isDecoderError = error.errorCode == PlaybackException.ERROR_CODE_DECODING_FAILED ||
            error.errorCode == PlaybackException.ERROR_CODE_DECODER_INIT_FAILED ||
            error.errorCode == PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED ||
            error.errorCode == PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES

        val isContainerError = error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED ||
            error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED

        val friendly = failingMime?.let { friendlyCodecName(it) }
        val detail = buildString {
            when {
                isContainerError -> append("This $ext container could not be parsed (unsupported or damaged header). ")
                else -> {
                    append("Unable to decode this $ext file")
                    if (!friendly.isNullOrBlank()) append(" ($friendly)")
                    else if (!failingMime.isNullOrBlank()) append(" ($failingMime)")
                    if (!decoderName.isNullOrBlank()) append(" using $decoderName")
                    append(". ")
                }
            }
            when {
                currentMode != DecoderMode.SW_FFMPEG && isDecoderError ->
                    append("Device decoder failed — retrying with bundled FFmpeg software video & audio decoder.")
                failingMime?.contains("hevc", ignoreCase = true) == true ||
                    failingMime?.contains("av01", ignoreCase = true) == true ->
                    append(
                        if (isFfmpegVideoDecoderAvailable()) {
                            "Neither MediaCodec nor bundled FFmpeg could decode this $friendly stream. It may use an unsupported profile or be corrupted."
                        } else {
                            "This device lacks a compatible $friendly MediaCodec decoder and FFmpeg video could not load."
                        },
                    )
                failingMime?.contains("mpeg2", ignoreCase = true) == true ||
                    failingMime?.contains("divx", ignoreCase = true) == true ||
                    failingMime?.contains("xvid", ignoreCase = true) == true ||
                    failingMime?.contains("mp4v", ignoreCase = true) == true ->
                    append(
                        if (isFfmpegVideoDecoderAvailable()) {
                            "Legacy video codec ($friendly) could not be decoded by MediaCodec or FFmpeg on this device."
                        } else {
                            "Legacy video codec ($friendly) is not supported by this device's MediaCodec decoders."
                        },
                    )
                failingMime?.contains("ac3", ignoreCase = true) == true ||
                    failingMime?.contains("eac3", ignoreCase = true) == true ||
                    failingMime?.contains("dts", ignoreCase = true) == true ||
                    failingMime?.contains("truehd", ignoreCase = true) == true ||
                    failingMime?.contains("alac", ignoreCase = true) == true ->
                    append(
                        if (isFfmpegExtensionAvailable()) {
                            "Audio codec ($friendly) could not be decoded by MediaCodec or FFmpeg on this device."
                        } else {
                            "Audio codec ($friendly) requires the FFmpeg audio extension or an external player."
                        },
                    )
                failingMime?.startsWith("video/") == true ->
                    append(
                        if (isFfmpegVideoDecoderAvailable()) {
                            "Could not decode $friendly using device MediaCodec or bundled FFmpeg video decoder."
                        } else {
                            "No compatible device MediaCodec video decoder found for $friendly."
                        },
                    )
                else ->
                    append("The file may use an unsupported codec profile or be corrupted (${error.errorCodeName}).")
            }
        }

        val title = when {
            isContainerError -> "Unsupported Container"
            isDecoderError -> "Decoder Not Compatible"
            else -> "Playback Error"
        }
        return PlaybackErrorInfo(
            title = title,
            message = detail,
            failingMime = failingMime,
            errorCodeName = error.errorCodeName,
            canRetryWithSoftware = isDecoderError && currentMode != DecoderMode.SW_FFMPEG,
        )
    }

    fun diagnoseAudioError(error: PlaybackException, track: MediaItemModel?): String {
        var failingMime: String? = null
        var cause: Throwable? = error.cause
        while (cause != null) {
            if (cause is MediaCodecRenderer.DecoderInitializationException) {
                failingMime = cause.mimeType
                break
            }
            cause = cause.cause
        }
        val label = failingMime?.let { friendlyCodecName(it) } ?: track?.extension?.takeIf { it.isNotBlank() }
        val ffmpegStatus = if (isFfmpegExtensionAvailable()) "FFmpeg audio active" else "FFmpeg audio unavailable"
        return buildString {
            append("Unable to play")
            if (!label.isNullOrBlank()) append(" ($label)")
            append(": ${error.errorCodeName}. $ffmpegStatus.")
        }
    }

    fun transcodeSubtitleToUtf8(
        context: Context,
        uri: Uri,
        charsetName: String,
    ): Uri {
        if (charsetName.equals("UTF-8", ignoreCase = true)) return uri
        return try {
            val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return uri
            val decoded = String(rawBytes, java.nio.charset.Charset.forName(charsetName))
            val origName = resolveDisplayName(context, uri) ?: "subtitle.srt"
            val ext = origName.substringAfterLast('.', "srt")
            val outFile = java.io.File(context.cacheDir, "sub_utf8_${uri.hashCode()}.$ext")
            outFile.writeText(decoded, Charsets.UTF_8)
            Uri.fromFile(outFile)
        } catch (_: Exception) {
            uri
        }
    }

    fun saveVideoScreenshot(
        context: Context,
        playerView: androidx.media3.ui.PlayerView?,
        video: MediaItemModel,
        positionMs: Long,
        onResult: (Boolean, String) -> Unit,
    ) {
        fun persistBitmap(bmp: Bitmap) {
            try {
                val filename = "UltraPlayer_${video.title.take(24).replace(Regex("[^A-Za-z0-9_-]"), "_")}_${System.currentTimeMillis()}.png"
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, filename)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/UltraPlayer")
                        put(MediaStore.Images.Media.IS_PENDING, 1)
                    }
                }
                val resolver = context.contentResolver
                val outUri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: throw IllegalStateException("Could not create gallery entry")
                resolver.openOutputStream(outUri)?.use { stream ->
                    bmp.compress(Bitmap.CompressFormat.PNG, 100, stream)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    resolver.update(outUri, values, null, null)
                }
                Handler(Looper.getMainLooper()).post { onResult(true, "Screenshot saved to Pictures/UltraPlayer") }
            } catch (e: Exception) {
                Handler(Looper.getMainLooper()).post { onResult(false, "Screenshot failed: ${e.message ?: "storage error"}") }
            }
        }

        fun fallbackRetriever() {
            Thread {
                val bmp = try {
                    val retriever = MediaMetadataRetriever()
                    try {
                        retriever.setDataSource(context, video.uri)
                        retriever.getFrameAtTime(positionMs.coerceAtLeast(0L) * 1000L, MediaMetadataRetriever.OPTION_CLOSEST)
                            ?: retriever.frameAtTime
                    } finally {
                        retriever.release()
                    }
                } catch (_: Exception) {
                    null
                }
                if (bmp != null) persistBitmap(bmp)
                else Handler(Looper.getMainLooper()).post { onResult(false, "Screenshot unavailable for this stream") }
            }.start()
        }

        val surfaceView = playerView?.videoSurfaceView as? SurfaceView
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && surfaceView != null && surfaceView.width > 0 && surfaceView.height > 0) {
            try {
                val bmp = Bitmap.createBitmap(surfaceView.width, surfaceView.height, Bitmap.Config.ARGB_8888)
                PixelCopy.request(
                    surfaceView,
                    bmp,
                    { code ->
                        if (code == PixelCopy.SUCCESS) {
                            Thread { persistBitmap(bmp) }.start()
                        } else {
                            fallbackRetriever()
                        }
                    },
                    Handler(Looper.getMainLooper()),
                )
                return
            } catch (_: Exception) {
                // Fall through to retriever
            }
        }
        fallbackRetriever()
    }

    fun captureThumbnailIfMissing(
        context: Context,
        playerView: androidx.media3.ui.PlayerView?,
        video: MediaItemModel,
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val surfaceView = playerView?.videoSurfaceView as? SurfaceView ?: return
        if (!surfaceView.isAttachedToWindow || surfaceView.width <= 0 || surfaceView.height <= 0) return
        if (surfaceView.holder?.surface?.isValid != true) return

        val appContext = context.applicationContext
        Thread {
            if (com.example.data.scanner.MediaThumbnailLoader.hasThumbnail(appContext, video)) {
                return@Thread
            }
            Handler(Looper.getMainLooper()).post {
                try {
                    val targetW = 420
                    val aspect = surfaceView.height.toFloat() / surfaceView.width.toFloat().coerceAtLeast(1f)
                    val targetH = (targetW * aspect).toInt().coerceIn(180, 420)
                    val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                    PixelCopy.request(
                        surfaceView,
                        bmp,
                        { code ->
                            if (code == PixelCopy.SUCCESS) {
                                Thread {
                                    com.example.data.scanner.MediaThumbnailLoader.cacheThumbnailFromBitmapSync(
                                        appContext,
                                        video,
                                        bmp,
                                    )
                                }.start()
                            } else {
                                bmp.recycle()
                            }
                        },
                        Handler(Looper.getMainLooper()),
                    )
                } catch (_: Exception) {
                    // Best-effort thumbnail capture only
                }
            }
        }.start()
    }

    fun openWithExternalPlayer(context: Context, video: MediaItemModel): Boolean {
        return try {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(video.uri, video.mimeType.ifBlank { "video/*" })
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Open ${video.title} with…"))
            true
        } catch (_: Exception) {
            false
        }
    }
}
