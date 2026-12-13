package com.nazzilha.app.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.nazzilha.app.NazzilhaApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** أزرار الإشعار: إيقاف مؤقت وإلغاء. مش exported، فمحدش من برّه التطبيق يقدر يبعتلها. */
class NotificationActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getLongExtra(EXTRA_RECORD_ID, -1L)
        if (id < 0) return
        val container = (context.applicationContext as NazzilhaApp).container
        val pending = goAsync()
        scope.launch {
            try {
                when (intent.action) {
                    ACTION_PAUSE -> container.downloads.pause(id)
                    ACTION_CANCEL -> container.downloads.cancel(id)
                }
                container.notifications.clear(id)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_PAUSE = "com.nazzilha.app.action.PAUSE"
        const val ACTION_CANCEL = "com.nazzilha.app.action.CANCEL"
        const val EXTRA_RECORD_ID = "record_id"
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
