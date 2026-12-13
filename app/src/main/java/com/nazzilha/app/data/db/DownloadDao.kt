package com.nazzilha.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DownloadDao {

    @Insert
    suspend fun insert(entity: DownloadEntity): Long

    @Insert
    suspend fun insertAll(entities: List<DownloadEntity>)

    @Query("SELECT * FROM downloads ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads WHERE id = :id")
    suspend fun getById(id: Long): DownloadEntity?

    @Query("SELECT * FROM downloads WHERE status IN ('QUEUED', 'RUNNING', 'PAUSED') ORDER BY createdAt DESC")
    fun observeActive(): Flow<List<DownloadEntity>>

    @Query("SELECT id FROM downloads WHERE status IN ('QUEUED', 'RUNNING')")
    suspend fun pendingIds(): List<Long>

    @Query("UPDATE downloads SET progress = :progress, etaSec = :etaSec, updatedAt = :now WHERE id = :id AND status = 'RUNNING'")
    suspend fun updateProgress(id: Long, progress: Int, etaSec: Long?, now: Long)

    @Query("UPDATE downloads SET status = :status, note = :note, etaSec = NULL, updatedAt = :now WHERE id = :id")
    suspend fun setStatus(id: Long, status: DownloadStatus, note: String?, now: Long)

    @Query(
        """UPDATE downloads SET status = :status, progress = :progress, filePath = :filePath,
           fileName = :fileName, fileSizeBytes = :fileSizeBytes, errorCode = :errorCode, errorMessage = :errorMessage,
           note = NULL, etaSec = NULL, updatedAt = :now, completedAt = :completedAt WHERE id = :id"""
    )
    suspend fun finish(
        id: Long,
        status: DownloadStatus,
        progress: Int,
        filePath: String?,
        fileName: String?,
        fileSizeBytes: Long?,
        errorCode: String?,
        errorMessage: String?,
        now: Long,
        completedAt: Long?,
    )

    /** تحميل مسجّل إنه شغال بس مالوش شغل في WorkManager (اتقطع فعلاً) */
    @Query("UPDATE downloads SET status = 'FAILED', errorCode = :code, errorMessage = NULL, note = NULL, etaSec = NULL, updatedAt = :now WHERE id = :id")
    suspend fun markInterrupted(id: Long, code: String, now: Long)

    @Query("SELECT filePath FROM downloads WHERE filePath IS NOT NULL")
    suspend fun knownFilePaths(): List<String>

    @Query("DELETE FROM downloads WHERE id = :id")
    suspend fun delete(id: Long)
}
