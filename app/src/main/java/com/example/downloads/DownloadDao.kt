package com.example.downloads

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DownloadDao {

    @Query("SELECT * FROM downloads WHERE userId = :userId ORDER BY updatedAt DESC")
    fun observeDownloadsForUser(userId: String): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads WHERE downloadId = :downloadId LIMIT 1")
    suspend fun getById(downloadId: String): DownloadEntity?

    @Query("SELECT * FROM downloads WHERE userId = :userId AND contentId = :contentId AND ((:episodeId IS NULL AND episodeId IS NULL) OR episodeId = :episodeId) LIMIT 1")
    suspend fun findExisting(userId: String, contentId: String, episodeId: String?): DownloadEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: DownloadEntity)

    @Query("UPDATE downloads SET downloadedBytes = :downloadedBytes, totalBytes = :totalBytes, speedBytesPerSec = :speedBytesPerSec, etaSeconds = :etaSeconds, updatedAt = :updatedAt WHERE downloadId = :downloadId")
    suspend fun updateProgress(
        downloadId: String,
        downloadedBytes: Long,
        totalBytes: Long,
        speedBytesPerSec: Long,
        etaSeconds: Long,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query("UPDATE downloads SET status = :status, errorMessage = :errorMessage, speedBytesPerSec = 0, etaSeconds = -1, updatedAt = :updatedAt WHERE downloadId = :downloadId")
    suspend fun updateStatus(
        downloadId: String,
        status: String,
        errorMessage: String? = null,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query("UPDATE downloads SET resumePositionMs = :positionMs, updatedAt = :updatedAt WHERE downloadId = :downloadId")
    suspend fun updateResumePosition(
        downloadId: String,
        positionMs: Long,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query("DELETE FROM downloads WHERE downloadId = :downloadId")
    suspend fun deleteById(downloadId: String)

    @Query("SELECT * FROM downloads WHERE userId = :userId")
    suspend fun getAllForUserSync(userId: String): List<DownloadEntity>

    @Query("DELETE FROM downloads WHERE userId = :userId")
    suspend fun clearForUser(userId: String)

    @Query("UPDATE downloads SET status = :pausedStatus, speedBytesPerSec = 0, etaSeconds = -1, errorMessage = :errorMessage, updatedAt = :updatedAt WHERE status = :downloadingStatus")
    suspend fun pauseOrphanedDownloads(
        downloadingStatus: String = DownloadStatus.DOWNLOADING.name,
        pausedStatus: String = DownloadStatus.PAUSED.name,
        errorMessage: String = "Paused after app restart. Tap Resume.",
        updatedAt: Long = System.currentTimeMillis()
    )
}
