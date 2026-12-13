package com.nazzilha.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nazzilha.app.data.db.DownloadEntity
import com.nazzilha.app.data.db.DownloadStatus
import com.nazzilha.app.data.repo.DownloadRepository
import com.nazzilha.app.engine.EngineDiagnostics
import com.nazzilha.app.engine.MediaInfo
import com.nazzilha.app.engine.QualityOption
import com.nazzilha.app.engine.QualityPlanner
import com.nazzilha.app.engine.UpdateOutcome
import com.nazzilha.app.ui.Messages
import com.nazzilha.app.update.AppUpdateState
import kotlinx.coroutines.Job
import com.nazzilha.app.ui.UiText
import com.nazzilha.app.util.LinkExtractor
import com.nazzilha.app.data.settings.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class UiState(
    val ready: Boolean = false,
    val busy: Boolean = false,
    val status: UiText = UiText.Res(R.string.status_preparing),
    val isError: Boolean = false,
    val info: MediaInfo? = null,
    /** الجودات الحقيقية المتاحة للفيديو ده بس */
    val options: List<QualityOption> = emptyList(),
    /** أحدث تحميل نشط (شغال أو مستني أو متوقف) من قاعدة البيانات */
    val active: DownloadEntity? = null,
    /** عدد التحميلات النشطة كلها */
    val activeCount: Int = 0,
    /** آخر تحميل المستخدم بدأه من الشاشة دي وخلص */
    val lastDone: DownloadEntity? = null,
)

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val container = (app as NazzilhaApp).container
    private val repo: DownloadRepository = container.downloads

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    /** التحميل اللي بدأ من الشاشة دي، عشان نعرض نتيجته لما يخلص */
    @Volatile private var trackedId: Long? = null

    val saveDir: File get() = container.saveDir

    /** النص اللي في خانة اللينك (بيفضل موجود لو الشاشة لفّت) */
    private val _url = MutableStateFlow("")
    val url: StateFlow<String> = _url.asStateFlow()
    fun setUrl(value: String) { _url.value = value }

    /** سجل التحميلات كله (الأحدث الأول) */
    val history: StateFlow<List<DownloadEntity>> =
        repo.history.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val themeMode: StateFlow<ThemeMode> =
        container.settings.themeMode.stateIn(viewModelScope, SharingStarted.Eagerly, ThemeMode.SYSTEM)

    val maxConcurrentState: StateFlow<Int> =
        container.settings.maxConcurrent.stateIn(viewModelScope, SharingStarted.Eagerly, 2)

    val autoUpdateEngine: StateFlow<Boolean> =
        container.settings.autoUpdateEngine.stateIn(viewModelScope, SharingStarted.Eagerly, true)

    // ---------- تحديث التطبيق نفسه من GitHub Releases ----------

    private val _appUpdate = MutableStateFlow<AppUpdateState>(AppUpdateState.Idle)
    val appUpdate: StateFlow<AppUpdateState> = _appUpdate.asStateFlow()
    private var updateJob: Job? = null

    val currentVersion: String get() = container.updates.currentVersion

    /** manual = المستخدم داس "دوّر على تحديث"، فبنوريله النتيجة حتى لو مفيش جديد أو حصل خطأ */
    fun checkAppUpdate(manual: Boolean) {
        val cur = _appUpdate.value
        if (cur is AppUpdateState.Checking || cur is AppUpdateState.Downloading || cur is AppUpdateState.Ready) return
        updateJob = viewModelScope.launch {
            if (manual) _appUpdate.value = AppUpdateState.Checking
            try {
                val release = container.updates.checkForUpdate()
                _appUpdate.value = when {
                    release != null -> AppUpdateState.Available(release)
                    manual -> AppUpdateState.UpToDate
                    else -> AppUpdateState.Idle
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                _appUpdate.value = if (manual) {
                    AppUpdateState.Failed(null, UiText.Res(R.string.update_check_failed))
                } else AppUpdateState.Idle
            }
        }
    }

    fun downloadAppUpdate() {
        val release = when (val s = _appUpdate.value) {
            is AppUpdateState.Available -> s.release
            is AppUpdateState.Failed -> s.release
            else -> null
        } ?: return
        updateJob?.cancel()
        updateJob = viewModelScope.launch {
            _appUpdate.value = AppUpdateState.Downloading(release, 0)
            try {
                val file = container.updates.download(release) { pct ->
                    _appUpdate.value = AppUpdateState.Downloading(release, pct)
                }
                _appUpdate.value = AppUpdateState.Ready(release, file)
            } catch (e: kotlinx.coroutines.CancellationException) {
                _appUpdate.value = AppUpdateState.Available(release)
                throw e
            } catch (e: Exception) {
                _appUpdate.value = AppUpdateState.Failed(release, UiText.Res(R.string.update_download_failed))
            }
        }
    }

    fun cancelAppUpdate() {
        val s = _appUpdate.value
        updateJob?.cancel()
        if (s is AppUpdateState.Downloading) _appUpdate.value = AppUpdateState.Available(s.release)
    }

    /** المستخدم قفل الكارت: مايظهرش تاني لحد الفتحة الجاية */
    fun dismissAppUpdate() {
        if (_appUpdate.value !is AppUpdateState.Downloading) _appUpdate.value = AppUpdateState.Idle
    }

    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { container.settings.setThemeMode(mode) }
    fun setAutoUpdateEngine(enabled: Boolean) = viewModelScope.launch { container.settings.setAutoUpdateEngine(enabled) }

    /** بيشيل التحميل من السجل بس (الملف نفسه مابيتمسحش). لو لسه شغال بيتلغي الأول */
    fun removeFromHistory(id: Long) = viewModelScope.launch {
        val r = repo.getRecord(id) ?: return@launch
        if (r.status.isActive) repo.cancel(id)
        repo.deleteRecord(id)
    }

    /** يقفل كارت الفيديو الحالي ويرجع لخانة اللينك */
    fun clearInfo() {
        if (_state.value.busy) return
        _state.update { it.copy(info = null, options = emptyList(), status = UiText.Res(R.string.status_ready), isError = false) }
    }

    init {
        // لو فيه إصدار جديد من التطبيق نفسه، بيظهر كارت في الرئيسية
        checkAppUpdate(manual = false)
        viewModelScope.launch {
            try {
                repo.prepare()
                _state.update {
                    it.copy(
                        ready = true,
                        status = if (it.busy) it.status else UiText.Res(R.string.status_ready),
                        isError = if (it.busy) it.isError else false,
                    )
                }
                // التحديث التلقائي في الخلفية: مابيوقفش الشاشة، وبيتخطى لو مفيش نت أو فيه تحميل
                runCatching { repo.autoUpdateEngineIfDue() }
            } catch (e: Exception) {
                _state.update { it.copy(status = UiText.Res(R.string.status_engine_failed, listOf(Messages.engineError(e))), isError = true) }
            }
        }
        // التحميلات بتتعرض من قاعدة البيانات، فبتفضل صح حتى لو الشاشة اتقفلت واتفتحت
        viewModelScope.launch {
            repo.history.collect { all -> onHistory(all) }
        }
    }

    private fun onHistory(all: List<DownloadEntity>) {
        val actives = all.filter { it.status.isActive }
        val tracked = trackedId?.let { id -> all.firstOrNull { it.id == id } }
        _state.update { st ->
            var next = st.copy(active = actives.firstOrNull(), activeCount = actives.size)
            if (tracked != null && !tracked.status.isActive) {
                trackedId = null
                next = when (tracked.status) {
                    DownloadStatus.COMPLETED -> next.copy(lastDone = tracked, status = UiText.Res(R.string.status_downloaded), isError = false)
                    DownloadStatus.FAILED -> next.copy(status = Messages.errorCode(tracked.errorCode, tracked.errorMessage), isError = true)
                    DownloadStatus.CANCELED -> next.copy(status = UiText.Res(R.string.status_canceled_msg), isError = false)
                    else -> next
                }
            }
            next
        }
    }

    fun fetchInfo(raw: String = _url.value) {
        val url = extractUrl(raw)
        if (url == null) {
            _state.update { it.copy(status = UiText.Res(R.string.status_invalid_link), isError = true) }
            return
        }
        if (_state.value.busy) return
        _url.value = url

        viewModelScope.launch {
            _state.update {
                it.copy(busy = true, info = null, options = emptyList(), status = UiText.Res(R.string.status_fetching), isError = false)
            }
            try {
                val info = repo.fetchInfo(url)
                val options = QualityPlanner.options(info)
                if (options.isEmpty()) {
                    _state.update {
                        it.copy(busy = false, status = UiText.Res(R.string.status_no_formats), isError = true)
                    }
                    return@launch
                }
                _state.update {
                    it.copy(busy = false, info = info, options = options, status = UiText.Res(R.string.status_choose_quality), isError = false)
                }
            } catch (e: Exception) {
                _state.update { it.copy(busy = false, status = Messages.engineError(e), isError = true) }
            }
        }
    }

    /** بيضيف التحميل للقايمة. التحميل نفسه بيشتغل في الخلفية (WorkManager) */
    fun download(option: QualityOption) {
        val info = _state.value.info ?: return
        viewModelScope.launch {
            try {
                trackedId = repo.enqueue(info, option)
                _state.update {
                    it.copy(
                        lastDone = null,
                        status = UiText.Res(R.string.added_to_queue),
                        isError = false,
                    )
                }
            } catch (e: Exception) {
                _state.update { it.copy(status = Messages.engineError(e), isError = true) }
            }
        }
    }

    fun pauseOrResumeActive() {
        val a = _state.value.active ?: return
        if (a.status == DownloadStatus.PAUSED) resume(a.id) else pause(a.id)
    }

    fun cancelActive() {
        val a = _state.value.active ?: return
        cancel(a.id)
    }

    fun pause(id: Long) = viewModelScope.launch { repo.pause(id) }
    fun resume(id: Long) = viewModelScope.launch { repo.resume(id) }
    fun cancel(id: Long) = viewModelScope.launch { repo.cancel(id) }
    fun retry(id: Long) = viewModelScope.launch {
        trackedId = id
        repo.retry(id)
    }

    fun updateEngine() {
        val s = _state.value
        if (s.busy) return
        viewModelScope.launch {
            _state.update { it.copy(busy = true, status = UiText.Res(R.string.status_updating), isError = false) }
            try {
                val msg = when (repo.updateEngineNow()) {
                    UpdateOutcome.ALREADY_UP_TO_DATE -> UiText.Res(R.string.status_engine_up_to_date)
                    UpdateOutcome.SKIPPED_BUSY -> UiText.Res(R.string.status_update_busy)
                    else -> UiText.Res(R.string.status_engine_updated)
                }
                _state.update { it.copy(busy = false, ready = true, status = msg, isError = false) }
            } catch (e: Exception) {
                _state.update { it.copy(busy = false, status = UiText.Res(R.string.status_update_failed, listOf(Messages.engineError(e))), isError = true) }
            }
        }
    }

    suspend fun maxConcurrent(): Int = container.settings.maxConcurrent.first()

    fun setMaxConcurrent(value: Int) = viewModelScope.launch { repo.setMaxConcurrent(value) }

    suspend fun diagnostics(): EngineDiagnostics = repo.diagnostics()

    /** سجل التحميلات الحالي من قاعدة البيانات (الأحدث الأول) */
    suspend fun historySnapshot(): List<DownloadEntity> = repo.history.first()

    companion object {
        fun extractUrl(text: String?): String? = LinkExtractor.extract(text)
    }
}
