package com.example.data.db

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.model.MediaType
import com.example.data.model.PlaybackHistoryItem
import com.example.data.model.PlaylistWithItems
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

@Entity(tableName = "favorites")
data class MediaFavoriteEntity(
    @PrimaryKey val mediaKey: String,
    val mediaId: Long,
    val type: String,
    val addedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "playback_history")
data class PlaybackHistoryEntity(
    @PrimaryKey val mediaKey: String,
    val mediaId: Long,
    val type: String,
    val title: String,
    val uriString: String,
    val positionMs: Long,
    val durationMs: Long,
    val lastPlayedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "playlist_items", primaryKeys = ["playlistId", "mediaKey"])
data class PlaylistItemEntity(
    val playlistId: Long,
    val mediaKey: String,
    val addedAt: Long = System.currentTimeMillis(),
)

@Dao
interface UltraLibraryDao {
    @Query("SELECT * FROM favorites ORDER BY addedAt DESC")
    fun observeFavorites(): Flow<List<MediaFavoriteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFavorite(entity: MediaFavoriteEntity)

    @Query("DELETE FROM favorites WHERE mediaKey = :mediaKey")
    suspend fun removeFavorite(mediaKey: String)

    @Query("SELECT * FROM playback_history ORDER BY lastPlayedAt DESC LIMIT 50")
    fun observeHistory(): Flow<List<PlaybackHistoryEntity>>

    @Query("SELECT * FROM playback_history WHERE mediaKey = :mediaKey LIMIT 1")
    suspend fun getHistoryItem(mediaKey: String): PlaybackHistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHistory(entity: PlaybackHistoryEntity)

    @Query("DELETE FROM playback_history")
    suspend fun clearHistory()

    @Query("DELETE FROM playback_history WHERE mediaKey = :mediaKey")
    suspend fun deleteHistoryItem(mediaKey: String)

    @Query("SELECT * FROM playlists ORDER BY createdAt DESC")
    fun observePlaylists(): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlist_items ORDER BY addedAt ASC")
    fun observeAllPlaylistItems(): Flow<List<PlaylistItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(entity: PlaylistEntity): Long

    @Query("UPDATE playlists SET name = :newName WHERE id = :id")
    suspend fun renamePlaylist(id: Long, newName: String)

    @Query("DELETE FROM playlists WHERE id = :id")
    suspend fun deletePlaylist(id: Long)

    @Query("DELETE FROM playlist_items WHERE playlistId = :playlistId")
    suspend fun clearPlaylistItems(playlistId: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPlaylistItem(entity: PlaylistItemEntity)

    @Query("DELETE FROM playlist_items WHERE playlistId = :playlistId AND mediaKey = :mediaKey")
    suspend fun removePlaylistItem(playlistId: Long, mediaKey: String)
}

@Database(
    entities = [
        MediaFavoriteEntity::class,
        PlaybackHistoryEntity::class,
        PlaylistEntity::class,
        PlaylistItemEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class UltraDatabase : RoomDatabase() {
    abstract fun libraryDao(): UltraLibraryDao

    companion object {
        @Volatile
        private var INSTANCE: UltraDatabase? = null

        fun getInstance(context: Context): UltraDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    UltraDatabase::class.java,
                    "ultra_player_offline.db",
                ).build().also { INSTANCE = it }
            }
        }
    }
}

class LocalLibraryRepository(private val dao: UltraLibraryDao) {
    val favoriteKeys: Flow<Set<String>> = dao.observeFavorites()
        .map { list -> list.map { it.mediaKey }.toSet() }

    val historyItems: Flow<List<PlaybackHistoryItem>> = dao.observeHistory()
        .map { list ->
            list.map {
                PlaybackHistoryItem(
                    mediaKey = it.mediaKey,
                    mediaId = it.mediaId,
                    type = if (it.type == MediaType.AUDIO.name) MediaType.AUDIO else MediaType.VIDEO,
                    title = it.title,
                    uriString = it.uriString,
                    positionMs = it.positionMs,
                    durationMs = it.durationMs,
                    lastPlayedAt = it.lastPlayedAt,
                )
            }
        }

    val playlists: Flow<List<PlaylistWithItems>> = combine(
        dao.observePlaylists(),
        dao.observeAllPlaylistItems(),
    ) { lists, items ->
        val grouped = items.groupBy { it.playlistId }
        lists.map { p ->
            PlaylistWithItems(
                id = p.id,
                name = p.name,
                createdAt = p.createdAt,
                mediaKeys = grouped[p.id].orEmpty().map { it.mediaKey },
            )
        }
    }

    suspend fun toggleFavorite(mediaKey: String, mediaId: Long, type: MediaType, currentlyFavorite: Boolean) {
        if (currentlyFavorite) {
            dao.removeFavorite(mediaKey)
        } else {
            dao.insertFavorite(MediaFavoriteEntity(mediaKey = mediaKey, mediaId = mediaId, type = type.name))
        }
    }

    suspend fun saveProgress(
        mediaKey: String,
        mediaId: Long,
        type: MediaType,
        title: String,
        uriString: String,
        positionMs: Long,
        durationMs: Long,
    ) {
        dao.upsertHistory(
            PlaybackHistoryEntity(
                mediaKey = mediaKey,
                mediaId = mediaId,
                type = type.name,
                title = title,
                uriString = uriString,
                positionMs = positionMs.coerceAtLeast(0L),
                durationMs = durationMs.coerceAtLeast(0L),
                lastPlayedAt = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun getSavedPosition(mediaKey: String): Long {
        val item = dao.getHistoryItem(mediaKey) ?: return 0L
        return if (item.durationMs > 0 && item.positionMs < item.durationMs - 4000L) item.positionMs else 0L
    }

    suspend fun clearHistory() = dao.clearHistory()

    suspend fun removeHistoryItem(mediaKey: String) = dao.deleteHistoryItem(mediaKey)

    suspend fun createPlaylist(name: String): Long {
        return dao.insertPlaylist(PlaylistEntity(name = name.trim()))
    }

    suspend fun renamePlaylist(id: Long, newName: String) {
        dao.renamePlaylist(id, newName.trim())
    }

    suspend fun deletePlaylist(id: Long) {
        dao.clearPlaylistItems(id)
        dao.deletePlaylist(id)
    }

    suspend fun addToPlaylist(playlistId: Long, mediaKeys: List<String>) {
        mediaKeys.forEach { key ->
            dao.insertPlaylistItem(PlaylistItemEntity(playlistId = playlistId, mediaKey = key))
        }
    }

    suspend fun removeFromPlaylist(playlistId: Long, mediaKey: String) {
        dao.removePlaylistItem(playlistId, mediaKey)
    }
}
