package com.nazzilha.app.data

import com.nazzilha.app.data.repo.OptionKeys
import com.nazzilha.app.engine.QualityOption
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OptionKeysTest {
    @Test
    fun encodesEveryOption() {
        assertEquals("audio:mp3", OptionKeys.encode(QualityOption.AudioMp3))
        assertEquals("video:best", OptionKeys.encode(QualityOption.Video(null, true, null)))
        assertEquals("video:best:1080", OptionKeys.encode(QualityOption.Video(1080, true, 1)))
        assertEquals("video:720", OptionKeys.encode(QualityOption.Video(720, false, null)))
    }

    @Test
    fun decodeIsInverseOfEncode() {
        val options = listOf(
            QualityOption.AudioMp3,
            QualityOption.Video(null, true, null),
            QualityOption.Video(1080, true, null),
            QualityOption.Video(480, false, null),
        )
        for (o in options) assertEquals(o, OptionKeys.decode(OptionKeys.encode(o)))
    }

    @Test
    fun decodeRejectsUnknown() {
        assertNull(OptionKeys.decode(OptionKeys.UNKNOWN))
        assertNull(OptionKeys.decode("video:abc"))
        assertNull(OptionKeys.decode(""))
    }
}
