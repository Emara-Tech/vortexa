package com.nazzilha.app.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

enum class DownloadStatus { QUEUED, RUNNING, PAUSED, COMPLETED, FAILED, CANCELED;

    val isActive: Boolean get() = this == QUEUED || this == RUNNING || this == PAUSED
}

/** سجل تحميل واحد. كل القيم حقيقية: يا من المحرك، يا من الملف نفسه. */
@Entity(
    tableName = "downloads",
    indices = [Index("mediaId"), Index("createdAt")],
)
data class DownloadEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val mediaId: String,
    /** فاضي للملفات القديمة اللي اتسجلت من الفولدر ومالهاش لينك معروف */
    val sourceUrl: String,
    val title: String,
    val thumbnail: String?,
    val uploader: String?,
    val extractor: String?,
    val durationSec: Int,
    /** الاختيار اللي اتحمّل بيه، زي video:720 أو audio:mp3 (OptionKeys) */
    val optionKey: String,
    val status: DownloadStatus,
    val progress: Int,
    /** الوقت الباقي بالثواني وقت آخر تحديث، null لو مش معروف */
    val etaSec: Long?,
    /** كود ملاحظة الحالة الحالية (DownloadCodes.Note)، بيتترجم وقت العرض */
    val note: String?,
    val filePath: String?,
    val fileName: String?,
    val fileSizeBytes: Long?,
    /** كود سبب الفشل (DownloadCodes.Error أو EngineException.Kind)، بيتترجم وقت العرض */
    val errorCode: String?,
    /** تفاصيل تقنية من المحرك (زي سطر ERROR من yt-dlp) */
    val errorMessage: String?,
    val createdAt: Long,
    val updatedAt: Long,
    val completedAt: Long?,
)
