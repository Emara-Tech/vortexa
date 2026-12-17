package com.nazzilha.app.share

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nazzilha.app.MainViewModel
import com.nazzilha.app.NazzilhaApp
import com.nazzilha.app.R
import com.nazzilha.app.data.settings.ThemeMode
import com.nazzilha.app.engine.MediaInfo
import com.nazzilha.app.engine.QualityOption
import com.nazzilha.app.engine.QualityPlanner
import com.nazzilha.app.ui.Messages
import com.nazzilha.app.ui.UiText
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** حالة القايمة المنبثقة اللي بتظهر لما المستخدم يعمل "مشاركة" للينك */
sealed class ShareState {
    /** preparing = المحرك لسه بيشتغل؛ startedAt عشان نعرض الثواني اللي عدّت */
    data class Loading(val url: String, val preparing: Boolean, val startedAt: Long) : ShareState()
    data class Ready(val url: String, val info: MediaInfo, val options: List<QualityOption>) : ShareState()
    data class Failed(val url: String?, val message: UiText) : ShareState()
    /** التحميل اتضاف للقايمة وهيكمّل في الخلفية */
    data object Enqueued : ShareState()
}

class ShareViewModel(app: Application) : AndroidViewModel(app) {

    private val container = (app as NazzilhaApp).container
    private val repo = container.downloads

    private val _state = MutableStateFlow<ShareState>(ShareState.Failed(null, UiText.Res(R.string.status_invalid_link)))
    val state: StateFlow<ShareState> = _state.asStateFlow()

    val themeMode: StateFlow<ThemeMode> =
        container.settings.themeMode.stateIn(viewModelScope, SharingStarted.Eagerly, ThemeMode.SYSTEM)

    private var started = false
    private var job: Job? = null
    private var enqueueing = false

    /** أول مرة بس: يجهّز المحرك ويجيب بيانات الفيديو */
    fun start(rawText: String?) {
        if (started) return
        started = true
        load(rawText)
    }

    fun retry() {
        val s = _state.value
        val url = when (s) {
            is ShareState.Failed -> s.url
            is ShareState.Loading -> s.url
            is ShareState.Ready -> s.url
            ShareState.Enqueued -> null
        }
        load(url)
    }

    private fun load(rawText: String?) {
        val url = MainViewModel.extractUrl(rawText)
        if (url == null) {
            _state.value = ShareState.Failed(null, UiText.Res(R.string.status_invalid_link))
            return
        }
        job?.cancel()
        val startedAt = System.currentTimeMillis()
        _state.value = ShareState.Loading(url, preparing = true, startedAt = startedAt)
        job = viewModelScope.launch {
            try {
                // المحرك بس، من غير تجهيزات السجل، عشان الجودات تيجي أسرع
                repo.warmUpEngine()
                _state.value = ShareState.Loading(url, preparing = false, startedAt = startedAt)
                val info = repo.fetchInfo(url)
                val options = QualityPlanner.options(info)
                _state.value = if (options.isEmpty()) {
                    ShareState.Failed(url, UiText.Res(R.string.status_no_formats))
                } else {
                    ShareState.Ready(url, info, options)
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = ShareState.Failed(url, Messages.engineError(e))
            }
        }
    }

    /** بيضيف التحميل للقايمة. التحميل نفسه بيشتغل في الخلفية (WorkManager) ويظهر في الإشعارات */
    fun download(option: QualityOption) {
        val ready = _state.value as? ShareState.Ready ?: return
        if (enqueueing) return
        enqueueing = true
        viewModelScope.launch {
            try {
                repo.prepare() // تجهيزات السجل قبل أول إضافة (سريعة بعد ما المحرك اشتغل)
                repo.enqueue(ready.info, option)
                _state.value = ShareState.Enqueued
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = ShareState.Failed(ready.url, Messages.engineError(e))
            } finally {
                enqueueing = false
            }
        }
    }
}
