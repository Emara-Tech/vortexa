package com.nazzilha.app.ui

import android.content.Context
import android.text.format.DateUtils
import android.text.format.Formatter
import com.nazzilha.app.R
import com.nazzilha.app.data.db.DownloadEntity
import com.nazzilha.app.data.db.DownloadStatus
import com.nazzilha.app.data.repo.OptionKeys
import com.nazzilha.app.engine.QualityOption

/** تنسيقات مشتركة بين الشاشات، كلها بلغة التطبيق الحالية */
object Format {

    fun time(sec: Long): String {
        val h = sec / 3600
        val m = (sec % 3600) / 60
        val s = sec % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
    }

    fun size(ctx: Context, bytes: Long): String = Formatter.formatShortFileSize(ctx, bytes)

    /** اسم الجودة القصير للشريحة */
    fun optionLabel(ctx: Context, option: QualityOption): String = when (option) {
        QualityOption.AudioMp3 -> ctx.getString(R.string.q_audio)
        is QualityOption.Video -> when {
            option.height == null -> ctx.getString(R.string.q_best)
            option.isBest -> ctx.getString(R.string.q_best_with, option.height)
            else -> ctx.getString(R.string.q_height, option.height)
        }
    }

    fun optionSize(ctx: Context, option: QualityOption): String? =
        (option as? QualityOption.Video)?.estimatedBytes?.let { "≈ " + size(ctx, it) }

    /** نوع التحميل المتسجل (MP3 / 1080p / أعلى جودة) */
    fun optionKeyLabel(ctx: Context, key: String): String? =
        OptionKeys.decode(key)?.let { optionLabel(ctx, it) }

    /** سطر الحالة تحت اسم التحميل */
    fun statusLine(ctx: Context, e: DownloadEntity): String = when (e.status) {
        DownloadStatus.RUNNING -> buildString {
            append("${e.progress}%")
            e.etaSec?.takeIf { it > 0 }?.let { append("  •  " + ctx.getString(R.string.eta_left, time(it))) }
        }
        DownloadStatus.PAUSED -> ctx.getString(R.string.status_paused) + "  •  ${e.progress}%"
        DownloadStatus.QUEUED -> Messages.note(e.note)?.resolve(ctx) ?: ctx.getString(R.string.status_queued)
        DownloadStatus.COMPLETED -> listOfNotNull(
            ctx.getString(R.string.status_completed),
            e.fileSizeBytes?.let { size(ctx, it) },
            DateUtils.getRelativeTimeSpanString(e.completedAt ?: e.updatedAt).toString(),
        ).joinToString("  •  ")
        DownloadStatus.FAILED -> Messages.errorCode(e.errorCode, e.errorMessage).resolve(ctx)
        DownloadStatus.CANCELED -> ctx.getString(R.string.status_canceled)
    }
}
