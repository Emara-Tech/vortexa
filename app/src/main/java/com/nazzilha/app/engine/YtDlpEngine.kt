package com.nazzilha.app.engine

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.yausername.ffmpeg.FFmpeg
import android.net.Uri
import android.util.Log
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.atomic.AtomicInteger

/**
 * محرك التحميل المبني على youtubedl-android (yt-dlp + ffmpeg + QuickJS).
 *
 * ملاحظة: المكتبة (0.18.1) بتضيف بنفسها `--js-runtimes quickjs:<libqjs.so>` لكل أمر،
 * وده اللي yt-dlp محتاجه عشان يحل تحديات يوتيوب.
 */
class YtDlpEngine(
    context: Context,
    private val store: EngineUpdateStore,
) : DownloadEngine {

    private val app = context.applicationContext
    private val ytdl get() = YoutubeDL.getInstance()

    private val initLock = Mutex()
    @Volatile private var initialized = false

    /** بيمنع إن التحديث يغيّر ملف yt-dlp وفي عملية شغالة بيه */
    private val updateLock = Mutex()
    private val activeOps = AtomicInteger(0)

    /**
     * تشغيل yt-dlp بس (ده اللي محتاجينه عشان نجيب الجودات بسرعة).
     * FFmpeg بيتجهّز لوحده قبل أول تحميل، لأنه مش لازم لقراية بيانات الفيديو.
     */
    override suspend fun init(): Unit = initLock.withLock {
        if (initialized) return@withLock
        val t0 = System.currentTimeMillis()
        withContext(Dispatchers.IO) { ytdl.init(app) }
        initialized = true
        Log.i(TAG, "yt-dlp ready in ${System.currentTimeMillis() - t0} ms")
    }

    private val ffmpegLock = Mutex()
    @Volatile private var ffmpegReady = false

    private suspend fun ensureFfmpeg() = ffmpegLock.withLock {
        if (ffmpegReady) return@withLock
        val t0 = System.currentTimeMillis()
        withContext(Dispatchers.IO) { FFmpeg.getInstance().init(app) }
        ffmpegReady = true
        Log.i(TAG, "ffmpeg ready in ${System.currentTimeMillis() - t0} ms")
    }

    override suspend fun update(auto: Boolean): UpdateOutcome {
        init()
        if (auto) {
            val last = store.lastEngineUpdateMillis()
            if (System.currentTimeMillis() - last < UPDATE_INTERVAL_MS) return UpdateOutcome.SKIPPED_NOT_DUE
            if (!isOnline()) return UpdateOutcome.SKIPPED_OFFLINE
        }
        return updateLock.withLock {
            if (activeOps.get() > 0) return@withLock UpdateOutcome.SKIPPED_BUSY
            val status = try {
                withContext(Dispatchers.IO) { ytdl.updateYoutubeDL(app, YoutubeDL.UpdateChannel.STABLE) }
            } catch (e: Exception) {
                throw ErrorClassifier.classify(e)
            }
            store.setLastEngineUpdateMillis(System.currentTimeMillis())
            if (status == YoutubeDL.UpdateStatus.ALREADY_UP_TO_DATE) UpdateOutcome.ALREADY_UP_TO_DATE
            else UpdateOutcome.UPDATED
        }
    }

    override suspend fun fetchInfo(url: String): MediaInfo = operation {
        val t0 = System.currentTimeMillis()
        try { fetchInfoImpl(url) } finally {
            Log.i(TAG, "fetchInfo ${Uri.parse(url).host} took ${System.currentTimeMillis() - t0} ms")
        }
    }

    private suspend fun fetchInfoImpl(url: String): MediaInfo = run {
        val request = YoutubeDLRequest(url).apply {
            addOption("-J")
            addOption("--no-playlist")
            addCommonOptions()
        }
        // (request, null, null) عشان مايبقاش فيه لبس بين نسختين execute في المكتبة
        val response = withContext(Dispatchers.IO) { ytdl.execute(request, null, null) }
        withContext(Dispatchers.Default) { MediaInfoParser.parse(response.out, url) }
    }

    override suspend fun download(
        info: MediaInfo,
        option: QualityOption,
        targetDir: File,
        processId: String,
        onProgress: (percent: Float, etaSec: Long) -> Unit,
    ): DownloadResult = operation {
        ensureFfmpeg()
        withContext(Dispatchers.IO) {
            if (!targetDir.exists() && !targetDir.mkdirs()) {
                throw EngineException(EngineException.Kind.UNKNOWN, "cannot create download folder")
            }
            val startedAt = System.currentTimeMillis()
            val request = YoutubeDLRequest(info.url).apply {
                addOption("--no-playlist")
                addOption("--no-mtime")
                addOption("-o", "${targetDir.absolutePath}/${OutputFiles.TEMPLATE}")
                addFormatOptions(option)
                addCommonOptions()
            }
            val response = ytdl.execute(
                request,
                processId,
                callback = { progress, eta, _ -> onProgress(progress, eta) },
            )
            // المسار النهائي من سجل yt-dlp نفسه، ولو مش موجود من اسم الملف اللي فيه [id]
            val file = OutputFiles.resolveFinal(
                logPath = OutputFiles.pathFromLog(response.out),
                dir = targetDir,
                mediaId = info.id,
                preferredExt = OutputFiles.expectedExt(option),
            )
            DownloadResult(
                file = file,
                alreadyExisted = file != null && file.lastModified() < startedAt - 5_000,
            )
        }
    }

    override suspend fun stop(processId: String) {
        withContext(Dispatchers.IO) { runCatching { ytdl.destroyProcessById(processId) } }
    }

    override suspend fun cancel(processId: String, info: MediaInfo, targetDir: File) {
        withContext(Dispatchers.IO) {
            runCatching { ytdl.destroyProcessById(processId) }
            OutputFiles.deleteTemps(targetDir, info.id)
        }
    }

    override suspend fun diagnostics(): EngineDiagnostics {
        init()
        return withContext(Dispatchers.IO) {
            EngineDiagnostics(
                ytDlpVersion = runCatching { ytdl.version(app) }.getOrNull(),
                jsRuntimeBundled = File(app.applicationInfo.nativeLibraryDir, "libqjs.so").exists(),
                lastUpdateMillis = store.lastEngineUpdateMillis(),
            )
        }
    }

    // ---------- helpers ----------

    /** أي عملية على yt-dlp: تستنى لو فيه تحديث شغال، وتمنع التحديث لحد ما تخلص */
    private suspend fun <T> operation(block: suspend () -> T): T {
        init()
        updateLock.withLock { activeOps.incrementAndGet() }
        try {
            return block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: YoutubeDL.CanceledException) {
            throw EngineException(EngineException.Kind.STOPPED, "stopped", e)
        } catch (e: Exception) {
            throw ErrorClassifier.classify(e)
        } finally {
            activeOps.decrementAndGet()
        }
    }

    private fun YoutubeDLRequest.addCommonOptions() {
        // كاش yt-dlp (زي سكريبتات حل تحديات يوتيوب) في مكان ثابت جوه التطبيق
        addOption("--cache-dir", File(app.cacheDir, "yt-dlp").absolutePath)
    }

    private fun YoutubeDLRequest.addFormatOptions(option: QualityOption) {
        when (option) {
            QualityOption.AudioMp3 -> {
                addOption("-f", "ba/b")
                addOption("-x")
                addOption("--audio-format", "mp3")
                addOption("--audio-quality", "0")
            }
            is QualityOption.Video -> {
                val h = option.height
                if (h == null || option.isBest) {
                    addOption("-f", "bv*+ba/b")
                    addOption("-S", "res,ext:mp4:m4a")
                } else {
                    addOption("-f", "bv*[height<=$h]+ba/b[height<=$h]/b")
                    addOption("-S", "res:$h,ext:mp4:m4a")
                }
                // بيفضّل mp4 عشان يشتغل على أي مشغّل
                addOption("--merge-output-format", "mp4")
            }
        }
    }

    private fun isOnline(): Boolean {
        val cm = app.getSystemService(ConnectivityManager::class.java) ?: return false
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    private companion object {
        const val UPDATE_INTERVAL_MS = 24L * 60 * 60 * 1000
        const val TAG = "VortexaEngine"
    }
}
