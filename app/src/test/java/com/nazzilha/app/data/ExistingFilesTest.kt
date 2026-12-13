package com.nazzilha.app.data

import com.nazzilha.app.data.repo.ExistingFiles
import com.nazzilha.app.data.repo.OptionKeys
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExistingFilesTest {

    @Test
    fun parsesOurNamingTemplate() {
        val p = ExistingFiles.parse("أغنية جميلة [dQw4w9WgXcQ].mp3")!!
        assertEquals("أغنية جميلة", p.title)
        assertEquals("dQw4w9WgXcQ", p.mediaId)
        assertEquals("mp3", p.ext)
    }

    @Test
    fun titleWithBracketsKeepsLastId() {
        val p = ExistingFiles.parse("Live [Official] [abc_123-x].MP4")!!
        assertEquals("Live [Official]", p.title)
        assertEquals("abc_123-x", p.mediaId)
        assertEquals("mp4", p.ext)
    }

    @Test
    fun rejectsTempsForeignAndNonMedia() {
        assertNull(ExistingFiles.parse("v [abc].mp4.part"))
        assertNull(ExistingFiles.parse("v [abc].f137.mp4"))
        assertNull(ExistingFiles.parse("random photo.jpg"))
        assertNull(ExistingFiles.parse("notes [abc].txt"))
    }

    @Test
    fun optionKeyFromExtension() {
        assertEquals(OptionKeys.AUDIO_MP3, ExistingFiles.optionKeyFor("mp3"))
        assertEquals(OptionKeys.UNKNOWN, ExistingFiles.optionKeyFor("mp4"))
    }
}
