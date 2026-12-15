package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface VideoProgressDao {
    @Query("SELECT * FROM video_progress ORDER BY lastPlayedAt DESC")
    fun observeAllProgress(): Flow<List<VideoProgressEntity>>

    @Query("SELECT * FROM video_progress ORDER BY lastPlayedAt DESC LIMIT 1")
    fun observeLastPlayed(): Flow<VideoProgressEntity?>

    @Query("SELECT * FROM video_progress WHERE filePath = :path LIMIT 1")
    suspend fun getProgress(path: String): VideoProgressEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProgress(entity: VideoProgressEntity)

    @Query("DELETE FROM video_progress WHERE filePath = :path")
    suspend fun deleteProgress(path: String)

    @Query("DELETE FROM video_progress WHERE filePath LIKE :folderPrefix || '%'")
    suspend fun deleteProgressInFolder(folderPrefix: String)

    @Query("UPDATE video_progress SET filePath = :newPath, title = :newTitle WHERE filePath = :oldPath")
    suspend fun renameProgress(oldPath: String, newPath: String, newTitle: String)

    @Query("DELETE FROM video_progress")
    suspend fun clearAll()
}

@Dao
interface NetworkStreamDao {
    @Query("SELECT * FROM network_streams ORDER BY lastPlayedAt DESC")
    fun observeStreams(): Flow<List<NetworkStreamEntity>>

    @Query("SELECT * FROM network_streams WHERE url = :url LIMIT 1")
    suspend fun findByUrl(url: String): NetworkStreamEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStream(entity: NetworkStreamEntity): Long

    @Query("DELETE FROM network_streams WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM network_streams")
    suspend fun clearAll()
}

@Dao
interface HiddenFolderDao {
    @Query("SELECT * FROM hidden_folders ORDER BY hiddenAt DESC")
    fun observeHiddenFolders(): Flow<List<HiddenFolderEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun hideFolder(entity: HiddenFolderEntity)

    @Query("DELETE FROM hidden_folders WHERE folderPath = :path")
    suspend fun unhideFolder(path: String)

    @Query("DELETE FROM hidden_folders")
    suspend fun clearAll()
}
