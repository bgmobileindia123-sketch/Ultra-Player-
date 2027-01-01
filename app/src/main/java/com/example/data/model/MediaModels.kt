package com.example.data.model

import android.net.Uri
import androidx.compose.runtime.Immutable

enum class MediaType {
    VIDEO,
    AUDIO,
}

enum class UltraAppTab(val label: String) {
    HOME("Home"),
    VIDEOS("Videos"),
    MUSIC("Music"),
    PLAYLISTS("Playlists"),
    FOLDERS("Folders"),
    SETTINGS("Settings"),
}

enum class SortField(val label: String) {
    NAME("Name"),
    DATE("Date"),
    SIZE("Size"),
    DURATION("Duration"),
}

enum class ViewMode(val label: String) {
    LIST("List"),
    GRID("Grid"),
}

enum class VideoResizeMode(val label: String, val targetAspectRatio: Float? = null) {
    FIT("Fit", null),
    FILL("Fill", null),
    CROP("Crop", null),
    STRETCH("Stretch", null),
    ORIGINAL("Original", null),
    RATIO_16_9("16:9", 16f / 9f),
    RATIO_4_3("4:3", 4f / 3f),
    RATIO_18_9("18:9", 18f / 9f),
    RATIO_21_9("21:9", 21f / 9f),
}

enum class NotchMode(val label: String) {
    SHORT_EDGES("Full Cutout"),
    DEFAULT("Default"),
    NEVER("Avoid Notch"),
}

enum class VideoFilter(val label: String) {
    ALL("All"),
    RECENTLY_ADDED("Recent"),
    RECENTLY_PLAYED("Played"),
    CONTINUE_WATCHING("Continue"),
    LARGE_FILES("Large (>50MB)"),
    SHORT_VIDEOS("Short (<1m)"),
    FAVORITES("Favorites"),
}

enum class RotationMode(val label: String) {
    AUTO("Auto"),
    LANDSCAPE("Landscape"),
    PORTRAIT("Portrait"),
}

enum class PlayerInterfaceStyle(val label: String, val description: String) {
    CLASSIC("Classic Player Interface", "Familiar full-screen controls with bottom quick-action chips."),
    CINEMATIC("Premium Cinematic Interface", "Glassmorphism HUD with side quick panels, seek thumbnails & smart menu."),
}

enum class CinematicThemePreset(val label: String) {
    AMOLED_BLACK("AMOLED Black"),
    DARK_GLASS("Dark Glass"),
    TRANSPARENT_BLACK("Transparent Black"),
    PREMIUM_BLUE("Premium Blue"),
    PURPLE_NEON("Purple Neon"),
    CUSTOM("Custom Accent"),
}

enum class SleepTimerOption(val label: String, val minutes: Int) {
    OFF("Off", 0),
    MIN_5("5 min", 5),
    MIN_15("15 min", 15),
    MIN_30("30 min", 30),
    MIN_45("45 min", 45),
    MIN_60("60 min", 60),
    END_OF_MEDIA("End of track", -1),
}

enum class PermissionStatus {
    GRANTED,
    PARTIAL,
    DENIED,
}

@Immutable
data class MediaItemModel(
    val id: Long,
    val title: String,
    val displayName: String,
    val uri: Uri,
    val type: MediaType,
    val mimeType: String,
    val sizeBytes: Long,
    val durationMs: Long,
    val dateAddedSec: Long,
    val dateModifiedSec: Long,
    val folderName: String,
    val relativePath: String,
    val volumeName: String = "external_primary",
    val width: Int = 0,
    val height: Int = 0,
    val artist: String = "Unknown Artist",
    val album: String = "Unknown Album",
    val albumId: Long = 0L,
    val genre: String = "Unknown Genre",
    val bitrate: Int = 0,
) {
    val key: String get() = "${type.name}:$id"
    val albumArtUri: Uri?
        get() = if (type == MediaType.AUDIO && albumId > 0L) {
            Uri.parse("content://media/external/audio/albumart/$albumId")
        } else {
            null
        }
    val extension: String
        get() = displayName.substringAfterLast('.', "").uppercase()
    val resolutionLabel: String
        get() = when {
            width >= 3840 || height >= 2160 -> "4K"
            width >= 2560 || height >= 1440 -> "2K"
            width >= 1920 || height >= 1080 -> "1080p"
            width >= 1280 || height >= 720 -> "720p"
            width > 0 && height > 0 -> "${height}p"
            else -> ""
        }
}

@Immutable
data class MediaFolder(
    val pathKey: String,
    val name: String,
    val relativePath: String,
    val type: MediaType,
    val items: List<MediaItemModel>,
) {
    val totalSizeBytes: Long = items.sumOf { it.sizeBytes }
    val count: Int = items.size
    val coverItem: MediaItemModel? = items.firstOrNull()
}

@Immutable
data class ArtistGroup(
    val name: String,
    val items: List<MediaItemModel>,
) {
    val count: Int = items.size
    val totalDurationMs: Long = items.sumOf { it.durationMs }
}

@Immutable
data class AlbumGroup(
    val name: String,
    val artist: String,
    val items: List<MediaItemModel>,
) {
    val count: Int = items.size
    val coverItem: MediaItemModel? = items.firstOrNull()
}

@Immutable
data class GenreGroup(
    val name: String,
    val items: List<MediaItemModel>,
) {
    val count: Int = items.size
}

@Immutable
data class StorageStats(
    val totalBytes: Long = 0L,
    val freeBytes: Long = 0L,
    val usedBytes: Long = 0L,
    val videoBytes: Long = 0L,
    val audioBytes: Long = 0L,
    val videoCount: Int = 0,
    val audioCount: Int = 0,
    val videoFolderCount: Int = 0,
    val audioFolderCount: Int = 0,
)

@Immutable
data class PlaybackHistoryItem(
    val mediaKey: String,
    val mediaId: Long,
    val type: MediaType,
    val title: String,
    val uriString: String,
    val positionMs: Long,
    val durationMs: Long,
    val lastPlayedAt: Long,
) {
    val progress: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
}

@Immutable
data class PlaylistWithItems(
    val id: Long,
    val name: String,
    val createdAt: Long,
    val mediaKeys: List<String>,
)

@Immutable
data class AudioTrackOption(
    val groupIndex: Int,
    val trackIndex: Int,
    val label: String,
    val language: String,
    val codecLabel: String = "",
    val mimeType: String = "",
    val channelsLabel: String = "",
    val sampleRateHz: Int = 0,
    val isSupported: Boolean = true,
    val selected: Boolean = false,
)

@Immutable
data class SubtitleTrackOption(
    val groupIndex: Int,
    val trackIndex: Int,
    val label: String,
    val language: String,
    val codecLabel: String = "",
    val mimeType: String = "",
    val isSupported: Boolean = true,
    val isExternal: Boolean = false,
    val selected: Boolean = false,
)

@Immutable
data class VideoTrackInfo(
    val codecLabel: String,
    val mimeType: String,
    val width: Int,
    val height: Int,
    val frameRate: Float,
    val isSupported: Boolean,
)

@Immutable
data class ActiveVideoRequest(
    val media: MediaItemModel,
    val queue: List<MediaItemModel>,
    val startPositionMs: Long = 0L,
)
