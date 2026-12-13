package com.nazzilha.app.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QualityPlannerTest {

    private fun f(id: String, h: Int?, v: Boolean, a: Boolean, size: Long?, tbr: Double? = null) =
        MediaFormat(id, "mp4", h, v, a, size, tbr)

    private fun info(vararg formats: MediaFormat) =
        MediaInfo("id", "u", "t", null, 0, null, null, formats.toList())

    @Test
    fun onlyRealHeightsBestFirstThenAudio() {
        val opts = QualityPlanner.options(
            info(
                f("137", 1080, true, false, 40_000_000, 2500.0),
                f("136", 720, true, false, 20_000_000, 1100.0),
                f("18", 360, true, true, 9_000_000, 500.0),
                f("140", null, false, true, 3_400_000, 129.0),
            )
        )
        assertEquals(4, opts.size)
        val best = opts[0] as QualityOption.Video
        assertEquals(1080, best.height); assertTrue(best.isBest)
        assertEquals(43_400_000L, best.estimatedBytes) // فيديو + أحسن صوت
        assertEquals(720, (opts[1] as QualityOption.Video).height)
        val p360 = opts[2] as QualityOption.Video
        assertEquals(9_000_000L, p360.estimatedBytes) // الصيغة فيها صوت أصلاً
        assertEquals(QualityOption.AudioMp3, opts[3])
    }

    @Test
    fun noHigherQualitiesInvented() {
        val opts = QualityPlanner.options(info(f("18", 480, true, true, null)))
        assertEquals(2, opts.size)
        val v = opts[0] as QualityOption.Video
        assertEquals(480, v.height); assertNull(v.estimatedBytes)
    }

    @Test
    fun audioOnlySource() {
        val opts = QualityPlanner.options(info(f("mp3", null, false, true, 5_000_000)))
        assertEquals(listOf<QualityOption>(QualityOption.AudioMp3), opts)
    }

    @Test
    fun videoWithoutKnownHeight() {
        val opts = QualityPlanner.options(info(f("x", null, true, true, null)))
        assertEquals(QualityOption.Video(null, true, null), opts[0])
        assertEquals(QualityOption.AudioMp3, opts[1])
    }

    @Test
    fun unknownAudioSizeMeansUnknownTotal() {
        val opts = QualityPlanner.options(
            info(f("137", 1080, true, false, 40_000_000), f("251", null, false, true, null))
        )
        assertNull((opts[0] as QualityOption.Video).estimatedBytes)
    }

    @Test
    fun tinyHeightsAreIgnored() {
        val opts = QualityPlanner.options(info(f("a", 90, true, true, 1), f("b", 240, true, true, 2)))
        assertEquals(240, (opts[0] as QualityOption.Video).height)
        assertEquals(2, opts.size)
    }
}
