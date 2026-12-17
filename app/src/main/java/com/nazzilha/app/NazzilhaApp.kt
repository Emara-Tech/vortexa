package com.nazzilha.app

import android.app.Application
import android.os.Environment
import com.nazzilha.app.data.db.AppDatabase
import com.nazzilha.app.data.repo.DownloadRepository
import com.nazzilha.app.data.settings.SettingsRepository
import com.nazzilha.app.data.work.ConcurrencyLimiter
import com.nazzilha.app.data.work.WorkManagerScheduler
import com.nazzilha.app.notifications.DownloadNotifications
import com.nazzilha.app.engine.DownloadEngine
import com.nazzilha.app.engine.YtDlpEngine
import com.nazzilha.app.update.UpdateRepository
import com.nazzilha.app.update.UpdateWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File

class NazzilhaApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.notifications.createChannels()
        UpdateWorker.schedule(this)
        // المحرك يبدأ يتجهّز أول ما التطبيق يفتح (من الأيقونة أو من "مشاركة")،
        // بالتوازي مع ظهور الشاشة، عشان قايمة الجودات تيجي أسرع
        container.appScope.launch { runCatching { container.engine.init() } }
    }
}

/** ربط المكوّنات يدويًا (من غير Hilt): كل حاجة بتتعمل مرة واحدة على مستوى التطبيق */
class AppContainer(app: Application) {
    val saveDir: File
        get() = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            "Nazzilha",
        )

    val settings = SettingsRepository(app)
    private val database = AppDatabase.build(app)
    val engine: DownloadEngine = YtDlpEngine(app, settings)
    val notifications = DownloadNotifications(app)
    /** شغل خلفية على مستوى التطبيق كله (مش مربوط بشاشة) */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val updates = UpdateRepository(app)

    val downloads = DownloadRepository(
        engine = engine,
        dao = database.downloadDao(),
        settings = settings,
        scheduler = WorkManagerScheduler(app),
        limiter = ConcurrencyLimiter(ConcurrencyLimiter.DEFAULT),
        saveDir = { saveDir },
    )
}
