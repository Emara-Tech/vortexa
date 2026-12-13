package com.nazzilha.app.engine

import java.io.File

/** التعامل مع ملفات الناتج بالاسم (اللي فيه [id]) بدل وقت التعديل. منطق بحت قابل للاختبار. */
object OutputFiles {

    /** قالب الاسم: العنوان (80 حرف بالكتير) + [id] + الامتداد */
    const val TEMPLATE = "%(title).80s [%(id)s].%(ext)s"

    /** صيغ yt-dlp الوسيطة قبل الدمج، زي "title [id].f137.mp4" */
    private val FORMAT_PART = Regex("""\.f[\w-]+\.\w+$""")

    fun isTemp(name: String): Boolean =
        name.endsWith(".part") || name.endsWith(".ytdl") ||
            name.contains(".temp.") || name.contains(".part-Frag") ||
            name.endsWith(".temp") || FORMAT_PART.containsMatchIn(name)

    fun belongsTo(name: String, mediaId: String): Boolean =
        mediaId.isNotBlank() && name.contains("[$mediaId]")

    fun expectedExt(option: QualityOption): String = when (option) {
        QualityOption.AudioMp3 -> "mp3"
        is QualityOption.Video -> "mp4"
    }

    private val LOG_PATTERNS = listOf(
        Regex("""^\[Merger] Merging formats into "(.+)"$"""),
        Regex("""^\[ExtractAudio] Destination: (.+)$"""),
        Regex("""^\[VideoConvertor] Converting video from \S+ to \S+; Destination: (.+)$"""),
        Regex("""^\[download] (.+) has already been downloaded$"""),
        Regex("""^\[download] Destination: (.+)$"""),
    )

    /**
     * آخر مسار ملف ذكره yt-dlp في السجل (الدمج أو تحويل الصوت بييجوا بعد التحميل، فالآخر هو النهائي).
     * الملفات المؤقتة (زي .f137.mp4) بتتفلتر بعدين في resolveFinal لو اتمسحت.
     */
    fun pathFromLog(log: String?): String? {
        if (log.isNullOrBlank()) return null
        var last: String? = null
        for (raw in log.lineSequence()) {
            val line = raw.trim()
            for (re in LOG_PATTERNS) {
                val m = re.find(line) ?: continue
                last = m.groupValues[1].trim()
                break
            }
        }
        return last
    }

    /**
     * الملف النهائي: المسار من السجل لو موجود فعلاً ومش مؤقت،
     * وإلا أحدث ملف فيه [id] بالامتداد المتوقع، وإلا أحدث ملف فيه [id].
     */
    fun resolveFinal(logPath: String?, dir: File, mediaId: String, preferredExt: String?): File? {
        logPath?.takeIf { it.isNotBlank() }?.let { p ->
            val f = File(p).let { if (it.isAbsolute) it else File(dir, p) }
            if (f.isFile && !isTemp(f.name) && belongsTo(f.name, mediaId)) return f
        }
        val candidates = dir.listFiles()
            ?.filter { it.isFile && belongsTo(it.name, mediaId) && !isTemp(it.name) }
            .orEmpty()
        val preferred = preferredExt?.let { ext -> candidates.filter { it.extension.equals(ext, true) } }
        return (preferred?.takeIf { it.isNotEmpty() } ?: candidates).maxByOrNull { it.lastModified() }
    }

    /** بيمسح الملفات المؤقتة الخاصة بالفيديو ده بس */
    fun deleteTemps(dir: File, mediaId: String): Int {
        var n = 0
        dir.listFiles()
            ?.filter { it.isFile && belongsTo(it.name, mediaId) && isTemp(it.name) }
            ?.forEach { if (it.delete()) n++ }
        return n
    }
}
