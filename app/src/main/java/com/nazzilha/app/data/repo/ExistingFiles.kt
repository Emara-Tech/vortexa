package com.nazzilha.app.data.repo

import com.nazzilha.app.engine.OutputFiles

/** قراءة أسماء الملفات اللي التطبيق حمّلها قبل وجود السجل: "العنوان [id].ext" */
object ExistingFiles {

    data class Parsed(val title: String, val mediaId: String, val ext: String)

    private val NAME = Regex("""^(.*) \[([^\[\]/]+)]\.(\w+)$""")

    private val MEDIA_EXT = setOf("mp4", "mkv", "webm", "mov", "m4a", "mp3", "opus", "ogg", "wav", "flac", "aac")

    /** null لو الاسم مش بالقالب بتاعنا أو الملف مؤقت أو مش ميديا */
    fun parse(fileName: String): Parsed? {
        if (OutputFiles.isTemp(fileName)) return null
        val m = NAME.matchEntire(fileName) ?: return null
        val (title, id, ext) = m.destructured
        if (ext.lowercase() !in MEDIA_EXT) return null
        return Parsed(title.trim().ifEmpty { id }, id, ext.lowercase())
    }

    fun optionKeyFor(ext: String): String =
        if (ext.equals("mp3", ignoreCase = true)) OptionKeys.AUDIO_MP3 else OptionKeys.UNKNOWN
}
