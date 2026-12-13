package com.nazzilha.app.data.work

import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import android.text.format.DateUtils
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import com.nazzilha.app.NazzilhaApp
import com.nazzilha.app.data.db.DownloadEntity
import com.nazzilha.app.data.repo.DownloadRepository.RunOutcome
import com.nazzilha.app.ui.Messages

/**
 * بيشغّل تحميل واحد في الخلفية كـ Foreground Service (نوع dataSync) بإشعار تقدم،
 * عشان النظام مايقفلوش لو المستخدم خرج من التطبيق.
 */
class DownloadWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    private val container = (context.applicationContext as NazzilhaApp).container
    private val notifications = container.notifications

    override suspend fun doWork(): Result {
        val id = inputData.getLong(KEY_RECORD_ID, -1L)
        if (id < 0) return Result.failure()
        val record = container.downloads.getRecord(id) ?: return Result.failure()

        // لو النظام رفض الـ Foreground (مثلاً التطبيق في الخلفية على Android 12+) التحميل بيكمّل عادي
        runCatching { setForeground(foregroundInfo(record, 0, null)) }

        var lastNotify = 0L
        val outcome = container.downloads.runDownload(id, runAttemptCount) { rec, percent, eta ->
            val t = System.currentTimeMillis()
            if (t - lastNotify >= NOTIFY_INTERVAL_MS) {
                lastNotify = t
                notifications.showProgress(rec, percent, etaText(eta))
            }
        }

        return when (outcome) {
            is RunOutcome.Completed -> {
                notifications.showCompleted(outcome.record, outcome.file.name)
                Result.success()
            }
            is RunOutcome.Failed -> {
                val msg = Messages.errorCode(outcome.code, outcome.detail)
                outcome.record?.let { notifications.showFailed(it, msg) } ?: notifications.clear(id)
                Result.failure()
            }
            RunOutcome.Retry -> {
                notifications.clear(id)
                Result.retry()
            }
            RunOutcome.Stopped -> {
                notifications.clear(id)
                Result.success()
            }
        }
    }

    override suspend fun getForegroundInfo(): ForegroundInfo {
        val id = inputData.getLong(KEY_RECORD_ID, -1L)
        val record = container.downloads.getRecord(id)
            ?: throw IllegalStateException("record $id not found")
        return foregroundInfo(record, record.progress, null)
    }

    private fun foregroundInfo(record: DownloadEntity, percent: Int, eta: String?): ForegroundInfo {
        val n = notifications.buildProgress(record, percent, eta)
        val nid = notifications.progressNotificationId(record.id)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(nid, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(nid, n)
        }
    }

    private fun etaText(eta: Long): String? =
        if (eta > 0) notifications.text(com.nazzilha.app.R.string.eta_left, DateUtils.formatElapsedTime(eta)) else null

    companion object {
        const val KEY_RECORD_ID = "record_id"
        private const val NOTIFY_INTERVAL_MS = 1_000L
    }
}
