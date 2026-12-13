package com.nazzilha.app.engine

import java.io.File

/** بيانات الفيديو زي ما رجعت من yt-dlp (-J). مفيش أي قيمة متخترعة. */
data class MediaInfo(
    val id: String,
    val url: String,
    val title: String,
    val thumbnail: String?,
    val durationSec: Int,
    val uploader: String?,
    val extractor: String?,
    val formats: List<MediaFormat>,
)

data class MediaFormat(
    val formatId: String,
    val ext: String?,
    /** ارتفاع الصورة بالبكسل، null لو الصيغة صوت بس أو المصدر مابيقولش */
    val height: Int?,
    val hasVideo: Boolean,
    val hasAudio: Boolean,
    /** الحجم بالبايت (filesize أو filesize_approx)، null لو مش معروف */
    val sizeBytes: Long?,
    /** متوسط معدل البيانات kbps */
    val tbr: Double?,
)

/** اختيار تحميل حقيقي متاح للفيديو ده بالذات */
sealed class QualityOption {
    /** height = null معناها "أعلى جودة متاحة" من غير تحديد */
    data class Video(
        val height: Int?,
        val isBest: Boolean,
        val estimatedBytes: Long?,
    ) : QualityOption()

    /** الصوت بيتحوّل لـ MP3 */
    data object AudioMp3 : QualityOption()
}

data class DownloadResult(
    val file: File?,
    /** الملف كان متحمّل قبل كده بنفس الاسم */
    val alreadyExisted: Boolean,
)

data class EngineDiagnostics(
    val ytDlpVersion: String?,
    val jsRuntimeBundled: Boolean,
    val lastUpdateMillis: Long,
)

enum class UpdateOutcome { UPDATED, ALREADY_UP_TO_DATE, SKIPPED_NOT_DUE, SKIPPED_OFFLINE, SKIPPED_BUSY }

class EngineException(
    val kind: Kind,
    val detail: String,
    cause: Throwable? = null,
) : Exception(detail, cause) {
    enum class Kind {
        UNSUPPORTED_URL,
        PRIVATE_OR_LOGIN,
        BOT_CHECK,
        FORBIDDEN,
        NETWORK,
        FORMAT_UNAVAILABLE,
        PLAYLIST_NOT_SUPPORTED,
        BAD_RESPONSE,
        /** العملية اتوقفت عن قصد (إيقاف مؤقت أو إلغاء) */
        STOPPED,
        UNKNOWN,
    }
}
