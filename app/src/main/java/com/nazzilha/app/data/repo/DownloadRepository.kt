package com.nazzilha.app.data.repo

import com.nazzilha.app.data.db.DownloadDao
import com.nazzilha.app.data.db.DownloadEntity
import com.nazzilha.app.data.db.DownloadStatus
import com.nazzilha.app.data.settings.SettingsRepository
import com.nazzilha.app.data.work.ConcurrencyLimiter
import com.nazzilha.app.data.work.DownloadScheduler
import com.nazzilha.app.data.work.RetryPolicy
import com.nazzilha.app.engine.DownloadEngine
import com.nazzilha.app.engine.EngineDiagnostics
import com.nazzilha.app.engine.EngineException
import com.nazzilha.app.engine.ErrorClassifier
import com.nazzilha.app.engine.MediaInfo
import com.nazzilha.app.engine.QualityOption
import com.nazzilha.app.engine.UpdateOutcome
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

/**
 * المصدر الوحيد للتحميلات: بيسجّل كل تحميل في قاعدة البيانات، وبيجدوله في الخلفية،
 * وبيشغّله بالمحرك لما WorkManager يطلبه. الشاشات بتكلم الـ Repository ده بس.
 */
class DownloadRepository(
    private val engine: DownloadEngine,
    private val dao: DownloadDao,
    private val settings: SettingsRepository,
    private val scheduler: DownloadScheduler,
    private val limiter: ConcurrencyLimiter,
    private val saveDir: () -> File,
    private val now: () -> Long = System::currentTimeMillis,
) {

    /** نتيجة تشغيل تحميل واحد في الـ Worker */
    sealed class RunOutcome {
        data class Completed(val record: DownloadEntity, val file: File) : RunOutcome()
        data class Failed(val record: DownloadEntity?, val code: String, val detail: String?) : RunOutcome()
        /** هيتعاد تلقائيًا لما الشرط يتحقق (زي رجوع النت) */
        data object Retry : RunOutcome()
        /** اتوقف بإيد المستخدم (إيقاف مؤقت أو إلغاء) أو التسجيل مابقاش محتاج تشغيل */
        data object Stopped : RunOutcome()
    }

    val history: Flow<List<DownloadEntity>> = dao.observeAll()
    val active: Flow<List<DownloadEntity>> = dao.observeActive()

    private val prepareLock = Mutex()
    @Volatile private var prepared = false

    /** مرة واحدة لكل تشغيل للتطبيق: تجهيز المحرك، ومطابقة السجل مع WorkManager، وتسجيل الملفات القديمة */
    suspend fun prepare(): Unit = prepareLock.withLock {
        if (prepared) return@withLock
        engine.init()
        reconcileWithScheduler()
        if (!settings.existingFilesImported() && importExistingFiles()) {
            settings.markExistingFilesImported()
        }
        prepared = true
    }

    /** تشغيل المحرك بس، من غير تجهيزات السجل (للقايمة السريعة بتاعة المشاركة) */
    suspend fun warmUpEngine() = engine.init()

    /** null لو المستخدم قافل التحديث التلقائي */
    suspend fun autoUpdateEngineIfDue(): UpdateOutcome? =
        if (settings.isAutoUpdateEngine()) engine.update(auto = true) else null

    suspend fun updateEngineNow(): UpdateOutcome = engine.update(auto = false)

    suspend fun fetchInfo(url: String): MediaInfo = engine.fetchInfo(url)

    suspend fun diagnostics(): EngineDiagnostics = engine.diagnostics()

    suspend fun getRecord(id: Long): DownloadEntity? = dao.getById(id)

    // ---------- أوامر المستخدم ----------

    /** بيضيف التحميل للقايمة ويجدوله في الخلفية. بيرجع رقم السجل. */
    suspend fun enqueue(info: MediaInfo, option: QualityOption): Long {
        val t = now()
        val id = dao.insert(
            DownloadEntity(
                mediaId = info.id, sourceUrl = info.url, title = info.title, thumbnail = info.thumbnail,
                uploader = info.uploader, extractor = info.extractor, durationSec = info.durationSec,
                optionKey = OptionKeys.encode(option), status = DownloadStatus.QUEUED, progress = 0,
                etaSec = null, note = DownloadCodes.Note.WAITING, filePath = null, fileName = null, fileSizeBytes = null,
                errorCode = null, errorMessage = null, createdAt = t, updatedAt = t, completedAt = null,
            )
        )
        scheduler.enqueue(id)
        return id
    }

    /** إيقاف مؤقت: ملفات .part بتفضل، والاستكمال بيكمّل منها لو السيرفر بيسمح */
    suspend fun pause(id: Long) {
        val r = dao.getById(id) ?: return
        if (r.status != DownloadStatus.QUEUED && r.status != DownloadStatus.RUNNING) return
        dao.setStatus(id, DownloadStatus.PAUSED, null, now())
        scheduler.cancel(id)
        engine.stop(processIdOf(id))
    }

    suspend fun resume(id: Long) {
        val r = dao.getById(id) ?: return
        if (r.status != DownloadStatus.PAUSED) return
        dao.setStatus(id, DownloadStatus.QUEUED, DownloadCodes.Note.WAITING, now())
        scheduler.enqueue(id)
    }

    /** إعادة تحميل فشل: بيكمّل من ملف .part لو لسه موجود */
    suspend fun retry(id: Long) {
        val r = dao.getById(id) ?: return
        if (r.status != DownloadStatus.FAILED || r.sourceUrl.isBlank()) return
        dao.setStatus(id, DownloadStatus.QUEUED, DownloadCodes.Note.WAITING, now())
        scheduler.enqueue(id)
    }

    /** إلغاء: بيوقف العملية وبيمسح الملفات المؤقتة الخاصة بالفيديو ده بس */
    suspend fun cancel(id: Long) {
        val r = dao.getById(id) ?: return
        if (!r.status.isActive) return
        dao.setStatus(id, DownloadStatus.CANCELED, null, now())
        scheduler.cancel(id)
        engine.cancel(processIdOf(id), r.toMediaInfo(), saveDir())
    }

    suspend fun deleteRecord(id: Long) = dao.delete(id)

    suspend fun setMaxConcurrent(value: Int) {
        settings.setMaxConcurrent(value)
        limiter.setLimit(value)
    }

    // ---------- التشغيل (من الـ Worker) ----------

    /**
     * بيشغّل تحميل مسجّل. بيستنى دوره حسب عدد التحميلات المسموح، وبيكتب التقدم في القاعدة
     * مرة كل ثانية بالكتير. لو الـ Worker اتلغى (من المستخدم أو النظام) بيوقف عملية yt-dlp.
     */
    suspend fun runDownload(
        id: Long,
        attempt: Int,
        onProgress: (record: DownloadEntity, percent: Int, etaSec: Long) -> Unit,
    ): RunOutcome {
        val record = dao.getById(id) ?: return RunOutcome.Failed(null, DownloadCodes.Error.RECORD_MISSING, null)
        if (record.status != DownloadStatus.QUEUED && record.status != DownloadStatus.RUNNING) {
            return RunOutcome.Stopped
        }
        val option = OptionKeys.decode(record.optionKey)
            ?: return failWith(record, DownloadCodes.Error.UNKNOWN_OPTION, record.optionKey)
        if (record.sourceUrl.isBlank()) return failWith(record, DownloadCodes.Error.NO_SOURCE_URL, null)

        engine.init()
        limiter.setLimit(currentMaxConcurrent())
        val latest = AtomicInteger(record.progress)
        val latestEta = AtomicLong(-1)

        return try {
            limiter.withPermit {
                // ممكن يكون اتوقف أو اتلغى وهو مستني دوره
                val fresh = dao.getById(id)
                if (fresh == null || (fresh.status != DownloadStatus.QUEUED && fresh.status != DownloadStatus.RUNNING)) {
                    return@withPermit RunOutcome.Stopped
                }
                dao.setStatus(id, DownloadStatus.RUNNING, null, now())
                val running = fresh.copy(status = DownloadStatus.RUNNING)
                val result = coroutineScope {
                    val writer = launch {
                        var written = -1
                        while (isActive) {
                            delay(PROGRESS_WRITE_MS)
                            val p = latest.get()
                            if (p != written) {
                                dao.updateProgress(id, p, latestEta.get().takeIf { it >= 0 }, now())
                                written = p
                            }
                        }
                    }
                    val job = async(Dispatchers.IO) {
                        engine.download(record.toMediaInfo(), option, saveDir(), processIdOf(id)) { p, eta ->
                            val percent = p.toInt().coerceIn(0, 100)
                            latest.set(percent)
                            latestEta.set(eta)
                            onProgress(running, percent, eta)
                        }
                    }
                    try {
                        job.await()
                    } catch (e: CancellationException) {
                        // الـ Worker اتلغى: نوقف yt-dlp فعلاً بدل ما يفضل شغال لوحده
                        withContext(NonCancellable) { engine.stop(processIdOf(id)) }
                        throw e
                    } finally {
                        writer.cancel()
                    }
                }
                val file = result.file
                if (file == null) {
                    failWith(record, DownloadCodes.Error.FILE_NOT_FOUND, null, latest.get())
                } else {
                    finish(id, DownloadStatus.COMPLETED, file, null, null, 100)
                    RunOutcome.Completed(record, file)
                }
            }
        } catch (e: CancellationException) {
            withContext(NonCancellable) {
                // لو المستخدم هو اللي وقّف، الحالة اتكتبت خلاص. غير كده النظام هو اللي وقّف وهيرجع يشغّله
                val cur = dao.getById(id)
                if (cur != null && (cur.status == DownloadStatus.RUNNING || cur.status == DownloadStatus.QUEUED)) {
                    dao.setStatus(id, DownloadStatus.QUEUED, DownloadCodes.Note.SYSTEM_STOPPED, now())
                }
            }
            throw e
        } catch (e: Exception) {
            val ex = ErrorClassifier.classify(e)
            val current = dao.getById(id)
            when {
                ex.kind == EngineException.Kind.STOPPED ||
                    current == null || current.status == DownloadStatus.PAUSED || current.status == DownloadStatus.CANCELED ->
                    RunOutcome.Stopped
                RetryPolicy.decide(ex.kind, attempt) == RetryPolicy.Decision.RETRY -> {
                    dao.setStatus(id, DownloadStatus.QUEUED, DownloadCodes.Note.NETWORK, now())
                    RunOutcome.Retry
                }
                else -> failWith(record, ex.kind.name, ex.detail, latest.get())
            }
        }
    }

    private suspend fun currentMaxConcurrent(): Int = settings.maxConcurrent.first()

    private suspend fun failWith(
        record: DownloadEntity,
        code: String,
        detail: String?,
        progress: Int = record.progress,
    ): RunOutcome {
        finish(record.id, DownloadStatus.FAILED, null, code, detail, progress)
        return RunOutcome.Failed(record, code, detail)
    }

    private suspend fun finish(id: Long, status: DownloadStatus, file: File?, errorCode: String?, error: String?, progress: Int) {
        val t = now()
        dao.finish(
            id = id, status = status, progress = progress,
            filePath = file?.absolutePath, fileName = file?.name, fileSizeBytes = file?.length(),
            errorCode = errorCode, errorMessage = error, now = t,
            completedAt = if (status == DownloadStatus.COMPLETED) t else null,
        )
    }

    /**
     * أي تحميل مسجّل "شغال" أو "في الانتظار" من غير شغل حقيقي في WorkManager اتقطع فعلاً.
     * ولو WorkManager لسه مستنيه، بنسيبه وهو هيكمّل لوحده.
     */
    private suspend fun reconcileWithScheduler() {
        for (id in dao.pendingIds()) {
            when (scheduler.state(id)) {
                DownloadScheduler.State.NONE -> dao.markInterrupted(id, DownloadCodes.Error.INTERRUPTED, now())
                DownloadScheduler.State.WAITING -> {
                    val r = dao.getById(id)
                    if (r?.status == DownloadStatus.RUNNING) dao.setStatus(id, DownloadStatus.QUEUED, DownloadCodes.Note.SYSTEM_STOPPED, now())
                }
                DownloadScheduler.State.RUNNING -> Unit
            }
        }
    }

    /**
     * الملفات اللي التطبيق حمّلها قبل وجود السجل بتتسجل كـ "مكتمل" ببياناتها الحقيقية من اسم الملف.
     * بترجع false لو الفولدر موجود بس مش قادرين نقراه (صلاحية ناقصة)، عشان نحاول تاني بعدين.
     */
    private suspend fun importExistingFiles(): Boolean = withContext(Dispatchers.IO) {
        val dir = saveDir()
        if (!dir.exists()) return@withContext true
        val files = dir.listFiles() ?: return@withContext false
        val known = dao.knownFilePaths().toHashSet()
        val entities = files
            .filter { it.isFile && it.absolutePath !in known }
            .mapNotNull { f ->
                val p = ExistingFiles.parse(f.name) ?: return@mapNotNull null
                val t = f.lastModified()
                DownloadEntity(
                    mediaId = p.mediaId, sourceUrl = "", title = p.title, thumbnail = null,
                    uploader = null, extractor = null, durationSec = 0,
                    optionKey = ExistingFiles.optionKeyFor(p.ext), status = DownloadStatus.COMPLETED,
                    progress = 100, etaSec = null, note = null, filePath = f.absolutePath, fileName = f.name,
                    fileSizeBytes = f.length(), errorCode = null, errorMessage = null, createdAt = t, updatedAt = t, completedAt = t,
                )
            }
        if (entities.isNotEmpty()) dao.insertAll(entities)
        true
    }

    companion object {
        private const val PROGRESS_WRITE_MS = 1_000L

        /** رقم عملية ثابت لكل سجل، عشان الإيقاف والإلغاء يوصلوا للعملية الصح */
        fun processIdOf(recordId: Long) = "download-$recordId"
    }
}

/** المحرك محتاج MediaInfo؛ للتحميل من السجل كفاية اللينك والـ id */
fun DownloadEntity.toMediaInfo(): MediaInfo = MediaInfo(
    id = mediaId,
    url = sourceUrl,
    title = title,
    thumbnail = thumbnail,
    durationSec = durationSec,
    uploader = uploader,
    extractor = extractor,
    formats = emptyList(),
)
