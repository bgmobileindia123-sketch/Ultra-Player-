package com.example.data.scanner

import android.Manifest
import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.media.ThumbnailUtils
import android.net.Uri
import android.os.Build
import android.os.CancellationSignal
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.os.Process
import android.os.StatFs
import android.provider.MediaStore
import android.util.LruCache
import android.util.Size
import androidx.core.content.ContextCompat
import com.example.data.model.MediaItemModel
import com.example.data.model.MediaType
import com.example.data.model.PermissionStatus
import com.example.data.model.StorageStats
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

object MediaPermissionHelper {
    fun requiredMediaPermissions(): Array<String> {
        return when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> arrayOf(
                Manifest.permission.READ_MEDIA_VIDEO,
                Manifest.permission.READ_MEDIA_AUDIO,
                Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
            )
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> arrayOf(
                Manifest.permission.READ_MEDIA_VIDEO,
                Manifest.permission.READ_MEDIA_AUDIO,
            )
            else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

    fun checkStatus(context: Context): PermissionStatus {
        return when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
                val videoGranted = ContextCompat.checkSelfPermission(
                    context, Manifest.permission.READ_MEDIA_VIDEO
                ) == PackageManager.PERMISSION_GRANTED
                val audioGranted = ContextCompat.checkSelfPermission(
                    context, Manifest.permission.READ_MEDIA_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
                val partialVideo = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
                    ContextCompat.checkSelfPermission(
                        context, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
                    ) == PackageManager.PERMISSION_GRANTED

                when {
                    videoGranted && audioGranted -> PermissionStatus.GRANTED
                    videoGranted || audioGranted || partialVideo -> PermissionStatus.PARTIAL
                    else -> PermissionStatus.DENIED
                }
            }
            else -> {
                val granted = ContextCompat.checkSelfPermission(
                    context, Manifest.permission.READ_EXTERNAL_STORAGE
                ) == PackageManager.PERMISSION_GRANTED
                if (granted) PermissionStatus.GRANTED else PermissionStatus.DENIED
            }
        }
    }

    fun hasVideoAccess(context: Context): Boolean {
        return when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
                val full = ContextCompat.checkSelfPermission(
                    context, Manifest.permission.READ_MEDIA_VIDEO
                ) == PackageManager.PERMISSION_GRANTED
                val partial = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
                    ContextCompat.checkSelfPermission(
                        context, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
                    ) == PackageManager.PERMISSION_GRANTED
                full || partial
            }
            else -> ContextCompat.checkSelfPermission(
                context, Manifest.permission.READ_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    fun hasAudioAccess(context: Context): Boolean {
        return when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
                ContextCompat.checkSelfPermission(
                    context, Manifest.permission.READ_MEDIA_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
            }
            else -> ContextCompat.checkSelfPermission(
                context, Manifest.permission.READ_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
        }
    }
}

data class MediaScanResult(
    val videos: List<MediaItemModel>,
    val audio: List<MediaItemModel>,
    val storageStats: StorageStats,
)

class MediaScannerRepository(private val context: Context) {

    fun observeMediaStoreChanges(): Flow<Unit> = callbackFlow {
        val handler = Handler(Looper.getMainLooper())
        var pendingRefresh: Runnable? = null
        val observer = object : ContentObserver(handler) {
            override fun onChange(selfChange: Boolean) {
                pendingRefresh?.let { handler.removeCallbacks(it) }
                pendingRefresh = Runnable { trySend(Unit) }
                handler.postDelayed(pendingRefresh!!, 450L)
            }
        }
        val resolver = context.contentResolver
        resolver.registerContentObserver(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, true, observer)
        resolver.registerContentObserver(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, true, observer)
        runCatching {
            resolver.registerContentObserver(MediaStore.Files.getContentUri("external"), true, observer)
        }

        awaitClose {
            pendingRefresh?.let { handler.removeCallbacks(it) }
            resolver.unregisterContentObserver(observer)
        }
    }

    suspend fun scanAllMedia(): MediaScanResult = withContext(Dispatchers.IO) {
        val hasVideo = MediaPermissionHelper.hasVideoAccess(context)
        val hasAudio = MediaPermissionHelper.hasAudioAccess(context)
        val videos = if (hasVideo) scanVideos().toMutableList() else mutableListOf()
        val audio = if (hasAudio) scanAudio().toMutableList() else mutableListOf()

        if (hasVideo || hasAudio) {
            val existingVideoKeys = videos.mapTo(HashSet()) { "${it.volumeName}:${it.id}" }
            val existingAudioKeys = audio.mapTo(HashSet()) { "${it.volumeName}:${it.id}" }
            val existingVideoNames = videos.mapTo(HashSet()) { "${it.relativePath}/${it.displayName}:${it.sizeBytes}" }
            val existingAudioNames = audio.mapTo(HashSet()) { "${it.relativePath}/${it.displayName}:${it.sizeBytes}" }
            val extra = scanSupplementaryFiles(
                includeVideo = hasVideo,
                includeAudio = hasAudio,
                existingVideoKeys = existingVideoKeys,
                existingAudioKeys = existingAudioKeys,
                existingVideoNames = existingVideoNames,
                existingAudioNames = existingAudioNames,
            )
            videos.addAll(extra.first)
            audio.addAll(extra.second)
        }

        val videoFolders = videos.map { it.relativePath.ifBlank { it.folderName } }.distinct().size
        val audioFolders = audio.map { it.relativePath.ifBlank { it.folderName } }.distinct().size
        val stats = readDeviceStorageStats(
            videoBytes = videos.sumOf { it.sizeBytes },
            audioBytes = audio.sumOf { it.sizeBytes },
            videoCount = videos.size,
            audioCount = audio.size,
            videoFolderCount = videoFolders,
            audioFolderCount = audioFolders,
        )
        MediaScanResult(videos = videos, audio = audio, storageStats = stats)
    }

    private fun guessMimeFromExtension(ext: String, isAudio: Boolean): String = when (ext) {
        "mkv" -> "video/x-matroska"
        "mp4", "m4v" -> "video/mp4"
        "avi", "divx", "xvid" -> "video/x-msvideo"
        "mov" -> "video/quicktime"
        "flv" -> "video/x-flv"
        "webm" -> "video/webm"
        "ts", "m2ts", "mts" -> "video/mp2t"
        "3gp", "3g2" -> "video/3gpp"
        "mpg", "mpeg" -> "video/mpeg"
        "mp3" -> "audio/mpeg"
        "m4a" -> "audio/mp4"
        "aac" -> "audio/aac"
        "ac3" -> "audio/ac3"
        "eac3", "ec3" -> "audio/eac3"
        "dts" -> "audio/vnd.dts"
        "flac" -> "audio/flac"
        "wav" -> "audio/wav"
        "ogg", "oga" -> "audio/ogg"
        "opus" -> "audio/opus"
        "alac" -> "audio/alac"
        "mka" -> "audio/x-matroska"
        else -> if (isAudio) "audio/*" else "video/*"
    }

    private fun scanSupplementaryFiles(
        includeVideo: Boolean,
        includeAudio: Boolean,
        existingVideoKeys: MutableSet<String>,
        existingAudioKeys: MutableSet<String>,
        existingVideoNames: MutableSet<String>,
        existingAudioNames: MutableSet<String>,
    ): Pair<List<MediaItemModel>, List<MediaItemModel>> {
        val videoExtras = mutableListOf<MediaItemModel>()
        val audioExtras = mutableListOf<MediaItemModel>()
        val videoExts = setOf("mkv", "mp4", "avi", "mov", "flv", "webm", "ts", "m2ts", "m4v", "3gp", "divx", "xvid", "mpg", "mpeg")
        val audioExts = setOf("mp3", "m4a", "aac", "ac3", "eac3", "ec3", "dts", "flac", "wav", "ogg", "oga", "opus", "alac", "mka")
        val resolver = context.contentResolver
        val volumes = getAccessibleVolumes()

        val projectionList = mutableListOf(
            MediaStore.Files.FileColumns._ID,
            MediaStore.Files.FileColumns.DISPLAY_NAME,
            MediaStore.Files.FileColumns.MIME_TYPE,
            MediaStore.Files.FileColumns.SIZE,
            MediaStore.Files.FileColumns.DATE_ADDED,
            MediaStore.Files.FileColumns.DATE_MODIFIED,
            MediaStore.Files.FileColumns.PARENT,
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            projectionList.add(MediaStore.Files.FileColumns.RELATIVE_PATH)
            projectionList.add(MediaStore.Files.FileColumns.BUCKET_DISPLAY_NAME)
            projectionList.add(MediaStore.MediaColumns.DURATION)
        } else {
            @Suppress("DEPRECATION")
            projectionList.add(MediaStore.Files.FileColumns.DATA)
        }
        val projection = projectionList.toTypedArray()

        for (volume in volumes) {
            val collectionUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Files.getContentUri(volume)
            } else {
                MediaStore.Files.getContentUri("external")
            }
            try {
                resolver.query(
                    collectionUri,
                    projection,
                    "${MediaStore.Files.FileColumns.SIZE} > 0 AND ${MediaStore.Files.FileColumns.MEDIA_TYPE} != ${MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE}",
                    null,
                    "${MediaStore.Files.FileColumns.DATE_MODIFIED} DESC",
                )?.use { cursor ->
                    val idCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
                    val nameCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.DISPLAY_NAME)
                    val mimeCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.MIME_TYPE)
                    val sizeCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.SIZE)
                    val addedCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.DATE_ADDED)
                    val modCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.DATE_MODIFIED)
                    val relCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        cursor.getColumnIndex(MediaStore.Files.FileColumns.RELATIVE_PATH)
                    } else -1
                    val bucketCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        cursor.getColumnIndex(MediaStore.Files.FileColumns.BUCKET_DISPLAY_NAME)
                    } else -1
                    val durCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        cursor.getColumnIndex(MediaStore.MediaColumns.DURATION)
                    } else -1
                    @Suppress("DEPRECATION")
                    val dataCol = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                        cursor.getColumnIndex(MediaStore.Files.FileColumns.DATA)
                    } else -1

                    while (cursor.moveToNext()) {
                        val displayName = if (nameCol >= 0) cursor.getString(nameCol) else null
                        if (displayName.isNullOrBlank()) continue
                        val ext = displayName.substringAfterLast('.', "").lowercase()
                        val isVideo = includeVideo && ext in videoExts
                        val isAudio = !isVideo && includeAudio && ext in audioExts
                        if (!isVideo && !isAudio) continue

                        val id = cursor.getLong(idCol)
                        val key = "$volume:$id"
                        val size = if (sizeCol >= 0) cursor.getLong(sizeCol).coerceAtLeast(0L) else 0L
                        val bucket = if (bucketCol >= 0) cursor.getString(bucketCol) else null
                        val relativePath = when {
                            relCol >= 0 -> cursor.getString(relCol).orEmpty().trimEnd('/')
                            dataCol >= 0 -> File(cursor.getString(dataCol).orEmpty()).parentFile?.path.orEmpty()
                            else -> bucket.orEmpty()
                        }.ifBlank { if (isAudio) "Music" else "Internal Storage" }
                        val sig = "$relativePath/$displayName:$size"

                        if (isVideo) {
                            if (!existingVideoKeys.add(key) || !existingVideoNames.add(sig)) continue
                        } else {
                            if (!existingAudioKeys.add(key) || !existingAudioNames.add(sig)) continue
                        }

                        val rawMime = if (mimeCol >= 0) cursor.getString(mimeCol) else null
                        val mime = rawMime?.takeIf { it.isNotBlank() && it != "application/octet-stream" }
                            ?: guessMimeFromExtension(ext, isAudio)
                        val added = if (addedCol >= 0) cursor.getLong(addedCol).coerceAtLeast(0L) else 0L
                        val modified = if (modCol >= 0) cursor.getLong(modCol).coerceAtLeast(0L) else 0L
                        val duration = if (durCol >= 0) cursor.getLong(durCol).coerceAtLeast(0L) else 0L
                        val folderName = bucket?.takeIf { it.isNotBlank() }
                            ?: relativePath.substringAfterLast('/').ifBlank { if (isAudio) "Music" else "Internal Storage" }
                        val itemUri = ContentUris.withAppendedId(collectionUri, id)

                        val model = MediaItemModel(
                            id = id,
                            title = displayName.substringBeforeLast('.'),
                            displayName = displayName,
                            uri = itemUri,
                            type = if (isVideo) MediaType.VIDEO else MediaType.AUDIO,
                            mimeType = mime,
                            sizeBytes = size,
                            durationMs = duration,
                            dateAddedSec = added,
                            dateModifiedSec = modified,
                            folderName = folderName,
                            relativePath = relativePath,
                            volumeName = volume,
                        )
                        if (isVideo) videoExtras.add(model) else audioExtras.add(model)
                    }
                }
            } catch (_: SecurityException) {
                // Skip restricted volume
            } catch (_: Exception) {
                // Skip unreadable volume
            }
        }
        return videoExtras to audioExtras
    }

    private fun getAccessibleVolumes(): Set<String> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                MediaStore.getExternalVolumeNames(context).ifEmpty { setOf(MediaStore.VOLUME_EXTERNAL_PRIMARY) }
            } catch (_: Exception) {
                setOf(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            }
        } else {
            setOf("external")
        }
    }

    private fun scanVideos(): List<MediaItemModel> {
        val result = mutableListOf<MediaItemModel>()
        val seenIds = HashSet<String>()
        val resolver = context.contentResolver
        val volumes = getAccessibleVolumes()

        val projectionList = mutableListOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.TITLE,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.MIME_TYPE,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.DATE_ADDED,
            MediaStore.Video.Media.DATE_MODIFIED,
            MediaStore.Video.Media.WIDTH,
            MediaStore.Video.Media.HEIGHT,
            MediaStore.Video.Media.BUCKET_DISPLAY_NAME,
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            projectionList.add(MediaStore.Video.Media.RELATIVE_PATH)
        } else {
            @Suppress("DEPRECATION")
            projectionList.add(MediaStore.Video.Media.DATA)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            projectionList.add(MediaStore.MediaColumns.BITRATE)
        }
        val projection = projectionList.toTypedArray()

        for (volume in volumes) {
            val collectionUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Video.Media.getContentUri(volume)
            } else {
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            }
            try {
                resolver.query(
                    collectionUri,
                    projection,
                    null,
                    null,
                    "${MediaStore.Video.Media.DATE_MODIFIED} DESC",
                )?.use { cursor ->
                    val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                    val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.TITLE)
                    val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                    val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.MIME_TYPE)
                    val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
                    val durCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
                    val addedCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)
                    val modCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_MODIFIED)
                    val widthCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.WIDTH)
                    val heightCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.HEIGHT)
                    val bucketCol = cursor.getColumnIndex(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
                    val bitrateCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        cursor.getColumnIndex(MediaStore.MediaColumns.BITRATE)
                    } else -1
                    val relCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        cursor.getColumnIndex(MediaStore.Video.Media.RELATIVE_PATH)
                    } else {
                        -1
                    }
                    @Suppress("DEPRECATION")
                    val dataCol = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                        cursor.getColumnIndex(MediaStore.Video.Media.DATA)
                    } else {
                        -1
                    }

                    while (cursor.moveToNext()) {
                        val id = cursor.getLong(idCol)
                        val dedupeKey = "$volume:$id"
                        if (!seenIds.add(dedupeKey)) continue

                        val displayName = cursor.getString(nameCol) ?: "Video_$id"
                        val rawTitle = cursor.getString(titleCol)
                        val title = if (!rawTitle.isNullOrBlank()) rawTitle else displayName.substringBeforeLast('.')
                        val mime = cursor.getString(mimeCol) ?: "video/mp4"
                        val size = cursor.getLong(sizeCol).coerceAtLeast(0L)
                        if (size <= 0L) continue
                        val duration = cursor.getLong(durCol).coerceAtLeast(0L)
                        val added = cursor.getLong(addedCol).coerceAtLeast(0L)
                        val modified = cursor.getLong(modCol).coerceAtLeast(0L)
                        val width = cursor.getInt(widthCol).coerceAtLeast(0)
                        val height = cursor.getInt(heightCol).coerceAtLeast(0)
                        val bucket = if (bucketCol >= 0) cursor.getString(bucketCol) else null

                        val relativePath = when {
                            relCol >= 0 -> cursor.getString(relCol).orEmpty().trimEnd('/')
                            dataCol >= 0 -> {
                                val path = cursor.getString(dataCol).orEmpty()
                                File(path).parentFile?.path.orEmpty()
                            }
                            else -> bucket.orEmpty()
                        }.ifBlank { "Internal Storage" }

                        val folderName = bucket?.takeIf { it.isNotBlank() }
                            ?: relativePath.substringAfterLast('/').ifBlank { "Internal Storage" }

                        val bitrate = if (bitrateCol >= 0) cursor.getInt(bitrateCol).coerceAtLeast(0) else 0
                        val itemUri = ContentUris.withAppendedId(collectionUri, id)
                        result.add(
                            MediaItemModel(
                                id = id,
                                title = title,
                                displayName = displayName,
                                uri = itemUri,
                                type = MediaType.VIDEO,
                                mimeType = mime,
                                sizeBytes = size,
                                durationMs = duration,
                                dateAddedSec = added,
                                dateModifiedSec = modified,
                                folderName = folderName,
                                relativePath = relativePath,
                                volumeName = volume,
                                width = width,
                                height = height,
                                bitrate = bitrate,
                            ),
                        )
                    }
                }
            } catch (_: SecurityException) {
                // Gracefully skip restricted volume
            } catch (_: Exception) {
                // Gracefully skip unreadable volume
            }
        }
        return result
    }

    private fun scanAudio(): List<MediaItemModel> {
        val result = mutableListOf<MediaItemModel>()
        val seenIds = HashSet<String>()
        val resolver = context.contentResolver
        val volumes = getAccessibleVolumes()

        val projectionList = mutableListOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.MIME_TYPE,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.DATE_MODIFIED,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.IS_MUSIC,
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            projectionList.add(MediaStore.Audio.Media.RELATIVE_PATH)
            projectionList.add(MediaStore.Audio.Media.BUCKET_DISPLAY_NAME)
        } else {
            @Suppress("DEPRECATION")
            projectionList.add(MediaStore.Audio.Media.DATA)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            projectionList.add(MediaStore.Audio.Media.GENRE)
            projectionList.add(MediaStore.MediaColumns.BITRATE)
        }
        val projection = projectionList.toTypedArray()

        for (volume in volumes) {
            val collectionUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Audio.Media.getContentUri(volume)
            } else {
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
            }
            try {
                resolver.query(
                    collectionUri,
                    projection,
                    null,
                    null,
                    "${MediaStore.Audio.Media.DATE_MODIFIED} DESC",
                )?.use { cursor ->
                    val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                    val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                    val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
                    val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
                    val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
                    val durCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                    val addedCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
                    val modCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_MODIFIED)
                    val artistCol = cursor.getColumnIndex(MediaStore.Audio.Media.ARTIST)
                    val albumCol = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM)
                    val albumIdCol = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM_ID)
                    val genreCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        cursor.getColumnIndex(MediaStore.Audio.Media.GENRE)
                    } else -1
                    val bitrateCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        cursor.getColumnIndex(MediaStore.MediaColumns.BITRATE)
                    } else -1
                    val relCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
                    } else {
                        -1
                    }
                    val bucketCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        cursor.getColumnIndex(MediaStore.Audio.Media.BUCKET_DISPLAY_NAME)
                    } else {
                        -1
                    }
                    @Suppress("DEPRECATION")
                    val dataCol = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                        cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
                    } else {
                        -1
                    }

                    while (cursor.moveToNext()) {
                        val id = cursor.getLong(idCol)
                        val dedupeKey = "$volume:$id"
                        if (!seenIds.add(dedupeKey)) continue

                        val displayName = cursor.getString(nameCol) ?: "Audio_$id"
                        val rawTitle = cursor.getString(titleCol)
                        val title = if (!rawTitle.isNullOrBlank()) rawTitle else displayName.substringBeforeLast('.')
                        val mime = cursor.getString(mimeCol) ?: "audio/mpeg"
                        val size = cursor.getLong(sizeCol).coerceAtLeast(0L)
                        val duration = cursor.getLong(durCol).coerceAtLeast(0L)
                        if (size <= 0L) continue

                        val added = cursor.getLong(addedCol).coerceAtLeast(0L)
                        val modified = cursor.getLong(modCol).coerceAtLeast(0L)
                        val artistRaw = if (artistCol >= 0) cursor.getString(artistCol) else null
                        val artist = if (artistRaw.isNullOrBlank() || artistRaw == "<unknown>") "Unknown Artist" else artistRaw
                        val albumRaw = if (albumCol >= 0) cursor.getString(albumCol) else null
                        val album = if (albumRaw.isNullOrBlank() || albumRaw == "<unknown>") "Unknown Album" else albumRaw
                        val albumId = if (albumIdCol >= 0) cursor.getLong(albumIdCol) else 0L

                        val bucket = if (bucketCol >= 0) cursor.getString(bucketCol) else null
                        val relativePath = when {
                            relCol >= 0 -> cursor.getString(relCol).orEmpty().trimEnd('/')
                            dataCol >= 0 -> File(cursor.getString(dataCol).orEmpty()).parentFile?.path.orEmpty()
                            else -> bucket.orEmpty()
                        }.ifBlank { "Music" }

                        val folderName = bucket?.takeIf { it.isNotBlank() }
                            ?: relativePath.substringAfterLast('/').ifBlank { "Music" }

                        val genreRaw = if (genreCol >= 0) cursor.getString(genreCol) else null
                        val genre = if (genreRaw.isNullOrBlank()) "Unknown Genre" else genreRaw
                        val bitrate = if (bitrateCol >= 0) cursor.getInt(bitrateCol).coerceAtLeast(0) else 0
                        val itemUri = ContentUris.withAppendedId(collectionUri, id)
                        result.add(
                            MediaItemModel(
                                id = id,
                                title = title,
                                displayName = displayName,
                                uri = itemUri,
                                type = MediaType.AUDIO,
                                mimeType = mime,
                                sizeBytes = size,
                                durationMs = duration,
                                dateAddedSec = added,
                                dateModifiedSec = modified,
                                folderName = folderName,
                                relativePath = relativePath,
                                volumeName = volume,
                                artist = artist,
                                album = album,
                                albumId = albumId,
                                genre = genre,
                                bitrate = bitrate,
                            ),
                        )
                    }
                }
            } catch (_: SecurityException) {
                // Skip restricted volume
            } catch (_: Exception) {
                // Skip unreadable volume
            }
        }
        return result
    }

    private fun readDeviceStorageStats(
        videoBytes: Long,
        audioBytes: Long,
        videoCount: Int,
        audioCount: Int,
        videoFolderCount: Int,
        audioFolderCount: Int,
    ): StorageStats {
        return try {
            val stat = StatFs(Environment.getExternalStorageDirectory().path)
            val total = stat.totalBytes.coerceAtLeast(0L)
            val free = stat.availableBytes.coerceAtLeast(0L)
            val used = (total - free).coerceAtLeast(0L)
            StorageStats(
                totalBytes = total,
                freeBytes = free,
                usedBytes = used,
                videoBytes = videoBytes,
                audioBytes = audioBytes,
                videoCount = videoCount,
                audioCount = audioCount,
                videoFolderCount = videoFolderCount,
                audioFolderCount = audioFolderCount,
            )
        } catch (_: Exception) {
            StorageStats(
                videoBytes = videoBytes,
                audioBytes = audioBytes,
                videoCount = videoCount,
                audioCount = audioCount,
                videoFolderCount = videoFolderCount,
                audioFolderCount = audioFolderCount,
            )
        }
    }
}

object MediaThumbnailLoader {
    private const val MAX_CACHE_BYTES = 24 * 1024 * 1024 // 24 MB in-memory bitmap cache
    private const val MAX_DISK_CACHE_BYTES = 28L * 1024L * 1024L // 28 MB persistent disk cache
    private const val THUMB_W = 360
    private const val THUMB_H = 220
    private const val ALBUM_ART_MAX_PX = 256
    private const val FAILURE_COOLDOWN_MS = 12_000L
    private const val ART_FAILURE_COOLDOWN_MS = 45_000L

    // Dedicated low-priority background pool so thumbnail extraction NEVER starves UI or Room/DataStore IO.
    private val thumbnailExecutor = Executors.newFixedThreadPool(2) { runnable ->
        Thread({
            runCatching { Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND) }
            runnable.run()
        }, "UltraThumbWorker").apply { isDaemon = true }
    }
    private val thumbnailDispatcher = thumbnailExecutor.asCoroutineDispatcher()
    private val loaderScope = CoroutineScope(SupervisorJob() + thumbnailDispatcher)

    private val cache = object : LruCache<String, Bitmap>(MAX_CACHE_BYTES) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    private val loadSemaphore = Semaphore(2)
    private val prewarmSemaphore = Semaphore(1)
    private val recentFailures = ConcurrentHashMap<String, Long>()
    private val missingArtFailures = ConcurrentHashMap<String, Long>()
    private val inFlightLoads = ConcurrentHashMap<String, Deferred<Bitmap?>>()
    private val diskPruneDone = java.util.concurrent.atomic.AtomicBoolean(false)
    private val _thumbnailUpdated = MutableSharedFlow<String>(
        extraBufferCapacity = 64,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    val thumbnailUpdated: SharedFlow<String> = _thumbnailUpdated.asSharedFlow()

    fun getCached(key: String): Bitmap? = cache.get(key)?.takeIf { !it.isRecycled }

    fun clearFailureCooldowns() {
        recentFailures.clear()
        missingArtFailures.clear()
    }

    fun hasThumbnail(context: Context, item: MediaItemModel): Boolean {
        if (getCached(item.key) != null) return true
        return diskCacheFile(context, cacheSignature(item)).let { it.exists() && it.length() > 0L }
    }

    suspend fun prewarmThumbnails(context: Context, items: List<MediaItemModel>) =
        withContext(thumbnailDispatcher) {
            delay(800L)
            val appCtx = context.applicationContext
            // Warm newest 30 videos gently on low-priority worker so lists show thumbnails automatically.
            val targets = items.sortedByDescending { it.dateModifiedSec }.take(30)
            for (item in targets) {
                if (getCached(item.key) != null) continue
                val sig = cacheSignature(item)
                val diskFile = diskCacheFile(appCtx, sig)
                if (diskFile.exists() && diskFile.length() > 0L) continue
                val lastFailAt = recentFailures[item.key]
                if (lastFailAt != null && System.currentTimeMillis() - lastFailAt < FAILURE_COOLDOWN_MS) continue
                prewarmSemaphore.withPermit {
                    if (getCached(item.key) != null) return@withPermit
                    if (diskFile.exists() && diskFile.length() > 0L) return@withPermit
                    loadVideoThumbnail(appCtx, item)
                }
                delay(90L)
            }
        }

    suspend fun cacheThumbnailFromBitmap(
        context: Context,
        item: MediaItemModel,
        source: Bitmap,
    ): Bitmap? = withContext(thumbnailDispatcher) {
        cacheThumbnailFromBitmapSync(context, item, source)
    }

    fun cacheThumbnailFromBitmapSync(
        context: Context,
        item: MediaItemModel,
        source: Bitmap,
    ): Bitmap? {
        if (source.isRecycled || source.width <= 0 || source.height <= 0) return null
        val prepared = prepareThumbnailBitmap(source, THUMB_W, THUMB_H) ?: return null
        cache.put(item.key, prepared)
        recentFailures.remove(item.key)
        writeDiskCache(context, cacheSignature(item), prepared)
        _thumbnailUpdated.tryEmit(item.key)
        return prepared
    }

    suspend fun loadVideoThumbnail(context: Context, item: MediaItemModel): Bitmap? {
        getCached(item.key)?.let { return it }

        val appCtx = context.applicationContext
        val signature = cacheSignature(item)

        // Reuse any already-running app-scoped load so scrolling never cancels or duplicates work.
        inFlightLoads[item.key]?.let { existing ->
            return runCatching { existing.await() }.getOrNull()
        }

        val lastFailAt = recentFailures[item.key]
        if (lastFailAt != null && System.currentTimeMillis() - lastFailAt < FAILURE_COOLDOWN_MS) {
            return null
        }

        val deferred = loaderScope.async {
            try {
                getCached(item.key)?.let { return@async it }
                readDiskCache(appCtx, signature)?.let { diskBmp ->
                    cache.put(item.key, diskBmp)
                    recentFailures.remove(item.key)
                    _thumbnailUpdated.tryEmit(item.key)
                    return@async diskBmp
                }

                val bitmap = loadSemaphore.withPermit {
                    getCached(item.key)?.let { return@withPermit it }
                    readDiskCache(appCtx, signature)?.let { diskBmp ->
                        cache.put(item.key, diskBmp)
                        return@withPermit diskBmp
                    }
                    extractVideoThumbnail(
                        context = appCtx,
                        uri = item.uri,
                        mediaStoreId = item.id,
                        durationMs = item.durationMs,
                    )
                }

                if (bitmap != null) {
                    val finalBmp = prepareThumbnailBitmap(bitmap, THUMB_W, THUMB_H) ?: bitmap
                    cache.put(item.key, finalBmp)
                    recentFailures.remove(item.key)
                    writeDiskCache(appCtx, signature, finalBmp)
                    _thumbnailUpdated.tryEmit(item.key)
                    finalBmp
                } else {
                    recentFailures[item.key] = System.currentTimeMillis()
                    null
                }
            } finally {
                inFlightLoads.remove(item.key)
            }
        }

        val prev = inFlightLoads.putIfAbsent(item.key, deferred)
        val active = if (prev != null) {
            deferred.cancel()
            prev
        } else {
            deferred
        }
        return runCatching { active.await() }.getOrNull()
    }

    suspend fun loadVideoThumbnail(context: Context, uri: Uri, key: String): Bitmap? =
        withContext(thumbnailDispatcher) {
            getCached(key)?.let { return@withContext it }
            val bitmap = loadSemaphore.withPermit {
                extractVideoThumbnail(
                    context = context.applicationContext,
                    uri = uri,
                    mediaStoreId = -1L,
                    durationMs = 0L,
                )
            }
            if (bitmap != null) {
                val finalBmp = prepareThumbnailBitmap(bitmap, THUMB_W, THUMB_H) ?: bitmap
                cache.put(key, finalBmp)
                finalBmp
            } else {
                null
            }
        }

    private fun extractVideoThumbnail(
        context: Context,
        uri: Uri,
        mediaStoreId: Long,
        durationMs: Long,
    ): Bitmap? {
        val resolver = context.contentResolver
        val isVideoContentUri = uri.path?.contains("/video/") == true
        val isFileContentUri = uri.path?.contains("/file/") == true
        val externalUri = if (mediaStoreId > 0L) {
            ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, mediaStoreId)
        } else {
            null
        }
        // Prefer the item's own /video/ URI first (supports SD-card volumes), then standard EXTERNAL_CONTENT_URI.
        val candidateUris = buildList {
            if (isVideoContentUri) add(uri)
            if (externalUri != null && externalUri != uri && !isFileContentUri) add(externalUri)
            if (!contains(uri)) add(uri)
        }

        // 1. System thumbnail loader (API 29+) — fastest path and uses OS thumbnail cache.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            for (candidate in candidateUris) {
                val signal = CancellationSignal()
                val loaded = try {
                    resolver.loadThumbnail(candidate, Size(THUMB_W, THUMB_H), signal)
                } catch (_: Throwable) {
                    null
                }
                if (loaded != null && !loaded.isRecycled && loaded.width > 0 && loaded.height > 0) {
                    return ensureSoftwareBitmap(loaded)
                }
            }
        }

        // 2. Legacy MediaStore thumbnail lookup — works on many OEM ROMs when loadThumbnail returns null.
        if (mediaStoreId > 0L && !isFileContentUri) {
            @Suppress("DEPRECATION")
            val storeThumb = try {
                val opts = BitmapFactory.Options().apply {
                    inPreferredConfig = Bitmap.Config.RGB_565
                }
                MediaStore.Video.Thumbnails.getThumbnail(
                    resolver,
                    mediaStoreId,
                    MediaStore.Video.Thumbnails.MINI_KIND,
                    opts,
                ) ?: MediaStore.Video.Thumbnails.getThumbnail(
                    resolver,
                    mediaStoreId,
                    MediaStore.Video.Thumbnails.MICRO_KIND,
                    opts,
                )
            } catch (_: Throwable) {
                null
            }
            if (storeThumb != null && !storeThumb.isRecycled && storeThumb.width > 0 && storeThumb.height > 0) {
                return ensureSoftwareBitmap(storeThumb)
            }
        }

        // 3. Direct MediaMetadataRetriever extraction (fast sync keyframes + ParcelFileDescriptor kept OPEN).
        val timestampsUs = buildList {
            if (durationMs > 2_000L) {
                add(minOf(durationMs / 10L, 10_000L) * 1_000L)
            } else {
                add(1_000_000L)
            }
            add(0L)
        }.distinct()

        for (candidate in candidateUris) {
            extractWithRetriever(context, candidate, timestampsUs, useFd = false)?.let { return it }
        }
        for (candidate in candidateUris) {
            extractWithRetriever(context, candidate, timestampsUs, useFd = true)?.let { return it }
        }

        return null
    }

    private fun extractWithRetriever(
        context: Context,
        uri: Uri,
        timestampsUs: List<Long>,
        useFd: Boolean,
    ): Bitmap? {
        val retriever = MediaMetadataRetriever()
        var pfd: ParcelFileDescriptor? = null
        return try {
            if (useFd) {
                pfd = context.contentResolver.openFileDescriptor(uri, "r") ?: return null
                val statSize = pfd.statSize
                if (statSize > 0L) {
                    runCatching { retriever.setDataSource(pfd.fileDescriptor, 0L, statSize) }
                        .onFailure { retriever.setDataSource(pfd.fileDescriptor) }
                } else {
                    retriever.setDataSource(pfd.fileDescriptor)
                }
            } else {
                retriever.setDataSource(context, uri)
            }

            // Fast keyframe probe first — never blocks on full GOP software decode.
            for (timeUs in timestampsUs) {
                val frame = fetchRetrieverFrame(
                    retriever = retriever,
                    timeUs = timeUs,
                    option = MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                )
                if (frame != null && !frame.isRecycled && frame.width > 0 && frame.height > 0) {
                    return ensureSoftwareBitmap(frame)
                }
            }

            retriever.frameAtTime?.takeIf { !it.isRecycled && it.width > 0 && it.height > 0 }?.let {
                ensureSoftwareBitmap(it)
            }
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
            runCatching { pfd?.close() }
        }
    }

    private fun fetchRetrieverFrame(
        retriever: MediaMetadataRetriever,
        timeUs: Long,
        option: Int,
    ): Bitmap? {
        return try {
            val raw = retriever.getFrameAtTime(timeUs, option)
            if (raw != null && !raw.isRecycled && raw.width > 0 && raw.height > 0) {
                raw
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                retriever.getScaledFrameAtTime(timeUs, option, THUMB_W, THUMB_H)
            } else {
                null
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun ensureSoftwareBitmap(source: Bitmap): Bitmap {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && source.config == Bitmap.Config.HARDWARE) {
            val copied = try {
                source.copy(Bitmap.Config.ARGB_8888, false)
            } catch (_: Throwable) {
                null
            }
            if (copied != null) {
                runCatching { source.recycle() }
                copied
            } else {
                source
            }
        } else {
            source
        }
    }

    private fun prepareThumbnailBitmap(source: Bitmap, targetW: Int, targetH: Int): Bitmap? {
        return try {
            val sw = ensureSoftwareBitmap(source)
            val scaled = if (sw.width <= targetW * 1.5f && sw.height <= targetH * 1.5f) {
                sw
            } else {
                ThumbnailUtils.extractThumbnail(sw, targetW, targetH) ?: sw
            }
            if (scaled !== sw && scaled !== source) {
                runCatching { sw.recycle() }
            }
            scaled
        } catch (_: Throwable) {
            source
        }
    }

    private fun cacheSignature(item: MediaItemModel): String =
        "${item.type.ordinal}_${item.id}_${item.sizeBytes}_${item.dateModifiedSec}"

    private fun diskCacheDir(context: Context): File =
        File(context.cacheDir, "video_thumbs").apply { if (!exists()) mkdirs() }

    private fun diskCacheFile(context: Context, signature: String): File =
        File(diskCacheDir(context), "$signature.jpg")

    private fun readDiskCache(context: Context, signature: String): Bitmap? {
        val file = diskCacheFile(context, signature)
        if (!file.exists() || file.length() == 0L) return null
        return try {
            val opts = BitmapFactory.Options().apply {
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            val decoded = BitmapFactory.decodeFile(file.absolutePath, opts)
            if (decoded == null) {
                // Remove corrupt zero/partial file so it can regenerate cleanly.
                runCatching { file.delete() }
            }
            decoded
        } catch (_: Throwable) {
            runCatching { file.delete() }
            null
        }
    }

    private fun writeDiskCache(context: Context, signature: String, bitmap: Bitmap) {
        try {
            val sw = ensureSoftwareBitmap(bitmap)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && sw.config == Bitmap.Config.HARDWARE) return
            val dir = diskCacheDir(context)
            if (diskPruneDone.compareAndSet(false, true)) {
                pruneDiskCache(dir)
            }
            val target = diskCacheFile(context, signature)
            val tmp = File(dir, "$signature.tmp")
            FileOutputStream(tmp).use { out ->
                sw.compress(Bitmap.CompressFormat.JPEG, 80, out)
            }
            if (tmp.exists() && tmp.length() > 0L) {
                if (!tmp.renameTo(target)) {
                    runCatching { tmp.copyTo(target, overwrite = true) }
                    runCatching { tmp.delete() }
                }
            } else {
                runCatching { tmp.delete() }
            }
        } catch (_: Throwable) {
            // Disk cache is best-effort only
        }
    }

    private fun pruneDiskCache(dir: File) {
        try {
            val files = dir.listFiles()?.toList().orEmpty()
            var totalBytes = files.sumOf { it.length() }
            if (totalBytes <= MAX_DISK_CACHE_BYTES) return
            for (file in files.sortedBy { it.lastModified() }) {
                if (totalBytes <= MAX_DISK_CACHE_BYTES * 3 / 4) break
                val size = file.length()
                if (file.delete()) totalBytes -= size
            }
        } catch (_: Throwable) {
            // Ignore cleanup failure
        }
    }

    suspend fun loadAlbumArt(context: Context, item: MediaItemModel): Bitmap? =
        withContext(thumbnailDispatcher) {
            val key = "art:${item.key}"
            getCached(key)?.let { return@withContext it }

            val lastFailAt = missingArtFailures[key]
            if (lastFailAt != null && System.currentTimeMillis() - lastFailAt < ART_FAILURE_COOLDOWN_MS) {
                return@withContext null
            }

            val resolver: ContentResolver = context.contentResolver
            val bitmap = loadSemaphore.withPermit {
                getCached(key)?.let { return@withPermit it }
                var loaded: Bitmap? = null
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    loaded = try {
                        resolver.loadThumbnail(item.uri, Size(ALBUM_ART_MAX_PX, ALBUM_ART_MAX_PX), CancellationSignal())
                    } catch (_: Throwable) {
                        null
                    }
                }
                if (loaded == null) {
                    loaded = try {
                        item.albumArtUri?.let { artUri ->
                            decodeSampledStream(resolver, artUri, ALBUM_ART_MAX_PX)
                        }
                    } catch (_: Throwable) {
                        null
                    }
                }
                if (loaded == null) {
                    val retriever = MediaMetadataRetriever()
                    loaded = try {
                        retriever.setDataSource(context, item.uri)
                        val bytes = retriever.embeddedPicture
                        if (bytes != null) decodeSampledBytes(bytes, ALBUM_ART_MAX_PX) else null
                    } catch (_: Throwable) {
                        null
                    } finally {
                        runCatching { retriever.release() }
                    }
                }
                loaded?.let { ensureSoftwareBitmap(it) }
            }
            if (bitmap != null && !bitmap.isRecycled) {
                val finalBmp = prepareThumbnailBitmap(bitmap, ALBUM_ART_MAX_PX, ALBUM_ART_MAX_PX) ?: bitmap
                cache.put(key, finalBmp)
                missingArtFailures.remove(key)
                finalBmp
            } else {
                missingArtFailures[key] = System.currentTimeMillis()
                null
            }
        }

    private fun decodeSampledStream(resolver: ContentResolver, uri: Uri, maxPx: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val opts = BitmapFactory.Options().apply {
            inSampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxPx)
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        return resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
    }

    private fun decodeSampledBytes(bytes: ByteArray, maxPx: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val opts = BitmapFactory.Options().apply {
            inSampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxPx)
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    }

    private fun computeInSampleSize(width: Int, height: Int, maxPx: Int): Int {
        var sample = 1
        while (width / sample > maxPx * 2 || height / sample > maxPx * 2) {
            sample *= 2
        }
        return sample
    }
}
