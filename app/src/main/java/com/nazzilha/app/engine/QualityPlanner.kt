package com.nazzilha.app.engine

/** بيطلّع اختيارات الجودة الحقيقية المتاحة لفيديو معيّن، من غير أي اختيار مش موجود. */
object QualityPlanner {

    /** أقل ارتفاع بنعرضه (أقل من كده غالبًا صور مصغّرة أو صيغ غريبة) */
    private const val MIN_HEIGHT = 144

    fun options(info: MediaInfo): List<QualityOption> {
        val videoFormats = info.formats.filter { it.hasVideo }
        val audioAvailable = info.formats.any { it.hasAudio }
        val bestAudioBytes = info.formats
            .filter { it.hasAudio && !it.hasVideo }
            .maxByOrNull { it.tbr ?: 0.0 }
            ?.sizeBytes

        val out = mutableListOf<QualityOption>()

        if (videoFormats.isNotEmpty()) {
            val heights = videoFormats.mapNotNull { it.height }
                .filter { it >= MIN_HEIGHT }
                .distinct()
                .sortedDescending()

            if (heights.isEmpty()) {
                // فيه فيديو بس المصدر مابيقولش الدقة: اختيار واحد "أعلى جودة"
                out += QualityOption.Video(height = null, isBest = true, estimatedBytes = null)
            } else {
                heights.forEachIndexed { index, h ->
                    out += QualityOption.Video(
                        height = h,
                        isBest = index == 0,
                        estimatedBytes = estimateVideoBytes(videoFormats, h, bestAudioBytes),
                    )
                }
            }
        }

        if (audioAvailable) out += QualityOption.AudioMp3
        return out
    }

    /**
     * تقدير الحجم: أكبر صيغة فيديو بالارتفاع ده، + أحسن صوت لو الصيغة دي مافيهاش صوت.
     * لو أي جزء حجمه مش معروف، بنرجّع null بدل رقم ناقص.
     */
    private fun estimateVideoBytes(videos: List<MediaFormat>, height: Int, bestAudioBytes: Long?): Long? {
        val candidates = videos.filter { it.height == height && it.sizeBytes != null }
        val best = candidates.maxByOrNull { it.tbr ?: 0.0 } ?: return null
        val video = best.sizeBytes ?: return null
        return if (best.hasAudio) video else bestAudioBytes?.let { video + it }
    }
}
