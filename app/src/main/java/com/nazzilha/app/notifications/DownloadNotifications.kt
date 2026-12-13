package com.nazzilha.app.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.content.res.Configuration
import android.os.LocaleList
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.app.NotificationCompat
import com.nazzilha.app.ui.UiText
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.nazzilha.app.MainActivity
import com.nazzilha.app.R
import com.nazzilha.app.data.db.DownloadEntity

/** إشعارات التحميل: تقدم (صامت) + انتهاء أو فشل */
class DownloadNotifications(context: Context) {

    private val app = context.applicationContext
    private val manager = NotificationManagerCompat.from(app)

    /**
     * سياق بلغة التطبيق المختارة. على Android 12 وأقل، اللغة اللي اختارها المستخدم
     * مابتوصلش لسياق التطبيق لوحدها، فبنطبّقها هنا عشان الإشعارات تطلع بنفس اللغة.
     */
    private fun localized(): Context {
        val tags = AppCompatDelegate.getApplicationLocales().toLanguageTags()
        if (tags.isEmpty() || Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) return app
        val cfg = Configuration(app.resources.configuration)
        cfg.setLocales(LocaleList.forLanguageTags(tags))
        return app.createConfigurationContext(cfg)
    }

    fun text(@StringRes id: Int, vararg args: Any): String = localized().getString(id, *args)

    fun createChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = app.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_PROGRESS, text(R.string.channel_progress), NotificationManager.IMPORTANCE_LOW)
                .apply { setShowBadge(false) }
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_RESULT, text(R.string.channel_result), NotificationManager.IMPORTANCE_DEFAULT)
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_UPDATES, text(R.string.channel_updates), NotificationManager.IMPORTANCE_DEFAULT)
        )
    }

    /** إصدار جديد من Vortexa متاح. الضغط عليه بيفتح التطبيق وكارت التحديث هناك */
    fun showUpdateAvailable(version: String) {
        notifySafe(
            UPDATE_NOTIFICATION_ID,
            NotificationCompat.Builder(app, CHANNEL_UPDATES)
                .setSmallIcon(R.drawable.ic_stat_download)
                .setContentTitle(text(R.string.update_notif_title, version))
                .setContentText(text(R.string.update_notif_body))
                .setContentIntent(openAppIntent())
                .setAutoCancel(true)
                .build(),
        )
    }

    fun progressNotificationId(recordId: Long): Int = (recordId % 1_000_000).toInt() + 10_000
    private fun resultNotificationId(recordId: Long): Int = (recordId % 1_000_000).toInt() + 2_000_000

    /** إشعار التقدم، وفيه زرارين: إيقاف مؤقت وإلغاء */
    fun buildProgress(record: DownloadEntity, percent: Int, etaText: String?): android.app.Notification =
        NotificationCompat.Builder(app, CHANNEL_PROGRESS)
            .setSmallIcon(R.drawable.ic_stat_download)
            .setContentTitle(record.title)
            .setContentText(
                if (percent <= 0) text(R.string.notif_starting)
                else listOfNotNull("$percent%", etaText).joinToString("  •  ")
            )
            .setProgress(100, percent.coerceIn(0, 100), percent <= 0)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setContentIntent(openAppIntent())
            .addAction(0, text(R.string.pause), actionIntent(record.id, NotificationActionReceiver.ACTION_PAUSE))
            .addAction(0, text(R.string.cancel), actionIntent(record.id, NotificationActionReceiver.ACTION_CANCEL))
            .build()

    fun showProgress(record: DownloadEntity, percent: Int, etaText: String?) {
        notifySafe(progressNotificationId(record.id), buildProgress(record, percent, etaText))
    }

    fun showCompleted(record: DownloadEntity, fileName: String) {
        manager.cancel(progressNotificationId(record.id))
        notifySafe(
            resultNotificationId(record.id),
            NotificationCompat.Builder(app, CHANNEL_RESULT)
                .setSmallIcon(R.drawable.ic_stat_download)
                .setContentTitle(text(R.string.notif_done))
                .setContentText(fileName)
                .setAutoCancel(true)
                .setContentIntent(openAppIntent())
                .build(),
        )
    }

    fun showFailed(record: DownloadEntity, reason: UiText) {
        val message = reason.resolve(localized())
        manager.cancel(progressNotificationId(record.id))
        notifySafe(
            resultNotificationId(record.id),
            NotificationCompat.Builder(app, CHANNEL_RESULT)
                .setSmallIcon(R.drawable.ic_stat_download)
                .setContentTitle(text(R.string.notif_failed, record.title))
                .setContentText(message)
                .setStyle(NotificationCompat.BigTextStyle().bigText(message))
                .setAutoCancel(true)
                .setContentIntent(openAppIntent())
                .build(),
        )
    }

    fun clear(recordId: Long) {
        manager.cancel(progressNotificationId(recordId))
    }

    /** من Android 13 الإشعار محتاج إذن. لو مش موجود التحميل بيكمّل عادي من غير إشعار */
    private fun notifySafe(id: Int, n: android.app.Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(app, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        try {
            manager.notify(id, n)
        } catch (_: SecurityException) {
        }
    }

    private fun openAppIntent(): PendingIntent = PendingIntent.getActivity(
        app, 0,
        Intent(app, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun actionIntent(recordId: Long, action: String): PendingIntent = PendingIntent.getBroadcast(
        app,
        (recordId * 10 + if (action == NotificationActionReceiver.ACTION_PAUSE) 1 else 2).toInt(),
        Intent(app, NotificationActionReceiver::class.java)
            .setAction(action)
            .putExtra(NotificationActionReceiver.EXTRA_RECORD_ID, recordId),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    companion object {
        const val CHANNEL_PROGRESS = "downloads_progress"
        const val CHANNEL_RESULT = "downloads_result"
        const val CHANNEL_UPDATES = "app_updates"
        private const val UPDATE_NOTIFICATION_ID = 900_001
    }
}
