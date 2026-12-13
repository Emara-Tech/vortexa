package com.nazzilha.app.data.work

import com.nazzilha.app.engine.EngineException

/** قرار إعادة المحاولة بعد فشل التحميل. منطق بحت قابل للاختبار. */
object RetryPolicy {

    /** أقصى عدد محاولات (أول محاولة + إعادات) */
    const val MAX_ATTEMPTS = 6

    enum class Decision { RETRY, FAIL }

    /**
     * بنعيد بس لما الفشل سببه النت أو انقطاع مؤقت، والمحاولات لسه ماخلصتش.
     * WorkManager بيستنى لحد ما النت يرجع (شرط CONNECTED) وبعدين yt-dlp بيكمّل من ملف .part لو السيرفر بيسمح.
     */
    fun decide(kind: EngineException.Kind, attempt: Int): Decision = when {
        attempt + 1 >= MAX_ATTEMPTS -> Decision.FAIL
        kind == EngineException.Kind.NETWORK -> Decision.RETRY
        else -> Decision.FAIL
    }
}
