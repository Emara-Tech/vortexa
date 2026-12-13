package com.nazzilha.app.ui

import com.nazzilha.app.R
import com.nazzilha.app.data.repo.DownloadCodes
import com.nazzilha.app.engine.EngineException

/** تحويل الأخطاء والأكواد لرسايل مترجمة */
object Messages {

    fun engineError(e: Throwable): UiText {
        val ex = e as? EngineException
            ?: return UiText.Res(R.string.err_unknown, listOf(shortDetail(e.message ?: e.javaClass.simpleName)))
        return errorCode(ex.kind.name, ex.detail)
    }

    /** كود الخطأ المتخزن في السجل (اسم EngineException.Kind أو DownloadCodes.Error) */
    fun errorCode(code: String?, detail: String?): UiText = when (code) {
        EngineException.Kind.UNSUPPORTED_URL.name -> UiText.Res(R.string.err_unsupported)
        EngineException.Kind.PRIVATE_OR_LOGIN.name -> UiText.Res(R.string.err_private)
        EngineException.Kind.BOT_CHECK.name -> UiText.Res(R.string.err_bot)
        EngineException.Kind.FORBIDDEN.name -> UiText.Res(R.string.err_forbidden)
        EngineException.Kind.NETWORK.name -> UiText.Res(R.string.err_network)
        EngineException.Kind.FORMAT_UNAVAILABLE.name -> UiText.Res(R.string.err_format)
        EngineException.Kind.PLAYLIST_NOT_SUPPORTED.name -> UiText.Res(R.string.err_playlist)
        EngineException.Kind.STOPPED.name -> UiText.Res(R.string.err_stopped)
        DownloadCodes.Error.FILE_NOT_FOUND -> UiText.Res(R.string.err_file_not_found)
        DownloadCodes.Error.UNKNOWN_OPTION -> UiText.Res(R.string.err_unknown_option)
        DownloadCodes.Error.NO_SOURCE_URL -> UiText.Res(R.string.err_no_source_url)
        DownloadCodes.Error.INTERRUPTED -> UiText.Res(R.string.err_interrupted)
        DownloadCodes.Error.RECORD_MISSING -> UiText.Res(R.string.err_record_missing)
        else -> UiText.Res(R.string.err_unknown, listOf(shortDetail(detail ?: code ?: "?")))
    }

    fun note(code: String?): UiText? = when (code) {
        DownloadCodes.Note.WAITING -> UiText.Res(R.string.note_waiting)
        DownloadCodes.Note.NETWORK -> UiText.Res(R.string.note_network)
        DownloadCodes.Note.SYSTEM_STOPPED -> UiText.Res(R.string.note_system_stopped)
        else -> null
    }

    private fun shortDetail(s: String): String =
        s.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() }?.take(160) ?: s.take(160)
}
