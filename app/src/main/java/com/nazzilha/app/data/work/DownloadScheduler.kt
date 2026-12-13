package com.nazzilha.app.data.work

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

/** جدولة التحميل في الخلفية. الـ Repository مابيعرفش حاجة عن WorkManager نفسه. */
interface DownloadScheduler {
    enum class State { NONE, WAITING, RUNNING }

    fun enqueue(recordId: Long)
    fun cancel(recordId: Long)
    suspend fun state(recordId: Long): State
}

class WorkManagerScheduler(context: Context) : DownloadScheduler {

    private val wm = WorkManager.getInstance(context.applicationContext)

    override fun enqueue(recordId: Long) {
        val request = OneTimeWorkRequestBuilder<DownloadWorker>()
            .setInputData(workDataOf(DownloadWorker.KEY_RECORD_ID to recordId))
            // بيستنى لحد ما يبقى فيه نت، ولو اتقطع بيعيد المحاولة بفواصل بتزيد
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .addTag(TAG)
            .build()
        wm.enqueueUniqueWork(nameOf(recordId), ExistingWorkPolicy.REPLACE, request)
    }

    override fun cancel(recordId: Long) {
        wm.cancelUniqueWork(nameOf(recordId))
    }

    override suspend fun state(recordId: Long): DownloadScheduler.State {
        val infos = wm.getWorkInfosForUniqueWorkFlow(nameOf(recordId)).first()
        return when {
            infos.any { it.state == WorkInfo.State.RUNNING } -> DownloadScheduler.State.RUNNING
            infos.any { it.state == WorkInfo.State.ENQUEUED || it.state == WorkInfo.State.BLOCKED } ->
                DownloadScheduler.State.WAITING
            else -> DownloadScheduler.State.NONE
        }
    }

    companion object {
        const val TAG = "nazzilha-download"
        fun nameOf(recordId: Long) = "download-$recordId"
    }
}
