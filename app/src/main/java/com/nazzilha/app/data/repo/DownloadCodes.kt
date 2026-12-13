package com.nazzilha.app.data.repo

/**
 * أكواد ثابتة بتتخزن في السجل بدل الرسايل، عشان الرسالة تظهر بلغة التطبيق وقت العرض
 * حتى لو المستخدم غيّر اللغة بعد التحميل.
 */
object DownloadCodes {
    object Note {
        const val WAITING = "WAITING"
        const val NETWORK = "NETWORK"
        const val SYSTEM_STOPPED = "SYSTEM_STOPPED"
    }

    /** بالإضافة لأسماء EngineException.Kind */
    object Error {
        const val FILE_NOT_FOUND = "FILE_NOT_FOUND"
        const val UNKNOWN_OPTION = "UNKNOWN_OPTION"
        const val NO_SOURCE_URL = "NO_SOURCE_URL"
        const val INTERRUPTED = "INTERRUPTED"
        const val RECORD_MISSING = "RECORD_MISSING"
    }
}
