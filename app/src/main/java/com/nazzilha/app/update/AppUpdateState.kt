package com.nazzilha.app.update

import com.nazzilha.app.ui.UiText
import java.io.File

/** حالة تحديث التطبيق نفسه (مش محرك التحميل) */
sealed class AppUpdateState {
    data object Idle : AppUpdateState()
    data object Checking : AppUpdateState()
    data object UpToDate : AppUpdateState()
    data class Available(val release: ReleaseInfo) : AppUpdateState()
    data class Downloading(val release: ReleaseInfo, val percent: Int) : AppUpdateState()
    data class Ready(val release: ReleaseInfo, val file: File) : AppUpdateState()
    data class Failed(val release: ReleaseInfo?, val message: UiText) : AppUpdateState()
}
