package com.nazzilha.app.data.repo

import com.nazzilha.app.engine.QualityOption

/** تمثيل نصي ثابت للاختيار عشان يتخزن في السجل */
object OptionKeys {
    const val AUDIO_MP3 = "audio:mp3"
    const val VIDEO_BEST = "video:best"
    /** ملف قديم اتسجل من الفولدر ومش معروف اتحمّل بأنهي جودة */
    const val UNKNOWN = "unknown"

    /** عكس encode. null للمفاتيح المش معروفة (زي UNKNOWN) */
    fun decode(key: String): QualityOption? {
        if (key == AUDIO_MP3) return QualityOption.AudioMp3
        if (key == VIDEO_BEST) return QualityOption.Video(height = null, isBest = true, estimatedBytes = null)
        val parts = key.split(":")
        return when {
            parts.size == 3 && parts[0] == "video" && parts[1] == "best" ->
                parts[2].toIntOrNull()?.let { QualityOption.Video(it, isBest = true, estimatedBytes = null) }
            parts.size == 2 && parts[0] == "video" ->
                parts[1].toIntOrNull()?.let { QualityOption.Video(it, isBest = false, estimatedBytes = null) }
            else -> null
        }
    }

    fun encode(option: QualityOption): String = when (option) {
        QualityOption.AudioMp3 -> AUDIO_MP3
        is QualityOption.Video -> when {
            option.height == null -> VIDEO_BEST
            option.isBest -> "video:best:${option.height}"
            else -> "video:${option.height}"
        }
    }
}
