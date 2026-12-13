package com.nazzilha.app.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class OutputFilesTest {

    @get:Rule val tmp = TemporaryFolder()

    @Test
    fun tempNames() {
        assertTrue(OutputFiles.isTemp("t [id].mp4.part"))
        assertTrue(OutputFiles.isTemp("t [id].f137.mp4"))
        assertTrue(OutputFiles.isTemp("t [id].temp.mp4"))
        assertTrue(OutputFiles.isTemp("t [id].mp4.ytdl"))
        assertFalse(OutputFiles.isTemp("t [id].mp4"))
        assertFalse(OutputFiles.isTemp("My.final.cut [id].mp4"))
    }

    @Test
    fun pathFromLogTakesLastFinalPath() {
        val log = """
            [download] Destination: /d/t [abc].f137.mp4
            [download] 100% of 40.00MiB
            [download] Destination: /d/t [abc].f140.m4a
            [Merger] Merging formats into "/d/t [abc].mp4"
            Deleting original file /d/t [abc].f137.mp4
        """.trimIndent()
        assertEquals("/d/t [abc].mp4", OutputFiles.pathFromLog(log))
        assertEquals("/d/s [x].mp3", OutputFiles.pathFromLog("[ExtractAudio] Destination: /d/s [x].mp3"))
        assertEquals("/d/a [x].mp4", OutputFiles.pathFromLog("[download] /d/a [x].mp4 has already been downloaded"))
        assertNull(OutputFiles.pathFromLog("nothing here"))
    }

    @Test
    fun resolveFinalUsesLogThenIdAndExtension() {
        val dir = tmp.root
        val mp3 = File(dir, "song [abc].mp3").apply { writeText("a"); setLastModified(2_000_000) }
        val mp4 = File(dir, "song [abc].mp4").apply { writeText("v"); setLastModified(1_000_000) }
        File(dir, "song [abc].mp4.part").writeText("p")
        File(dir, "other [zzz].mp4").writeText("o")

        assertEquals(mp4, OutputFiles.resolveFinal(mp4.absolutePath, dir, "abc", "mp4"))
        // من غير سجل: الامتداد المتوقع يكسب حتى لو أقدم
        assertEquals(mp4, OutputFiles.resolveFinal(null, dir, "abc", "mp4"))
        assertEquals(mp3, OutputFiles.resolveFinal(null, dir, "abc", "mp3"))
        // مسار في السجل مش موجود → نرجع للبحث بالـ id
        assertEquals(mp3, OutputFiles.resolveFinal("/nope [abc].mp3", dir, "abc", "mp3"))
        assertNull(OutputFiles.resolveFinal(null, dir, "missing", "mp4"))
    }

    @Test
    fun deleteTempsOnlyForThisMedia() {
        val dir = tmp.root
        File(dir, "a [abc].mp4.part").writeText("1")
        File(dir, "a [abc].f137.mp4").writeText("1")
        val keepFinal = File(dir, "a [abc].mp4").apply { writeText("1") }
        val keepOther = File(dir, "b [zzz].mp4.part").apply { writeText("1") }
        assertEquals(2, OutputFiles.deleteTemps(dir, "abc"))
        assertTrue(keepFinal.exists()); assertTrue(keepOther.exists())
    }
}
