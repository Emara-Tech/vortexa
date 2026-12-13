package com.nazzilha.app.update

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.nazzilha.app.NazzilhaApp
import java.util.concurrent.TimeUnit

/** بيدوّر على تحديث مرة في اليوم في الخلفية، ولو لقى إصدار جديد بيطلع إشعار (مرة واحدة لكل إصدار) */
class UpdateWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {

    override suspend fun doWork(): Result {
        val container = (applicationContext as NazzilhaApp).container
        val release = runCatching { container.updates.checkForUpdate() }.getOrElse { return Result.retry() }
            ?: return Result.success()
        if (container.settings.lastNotifiedUpdate() != release.version) {
            container.notifications.showUpdateAvailable(release.version)
            container.settings.setLastNotifiedUpdate(release.version)
        }
        return Result.success()
    }

    companion object {
        private const val NAME = "update-check"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<UpdateWorker>(1, TimeUnit.DAYS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setInitialDelay(2, TimeUnit.HOURS)
                .build()
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}
