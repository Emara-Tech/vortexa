package com.nazzilha.app.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class MediaInfoParserTest {

    private val youtubeLike = """
        {"id":"abc123","title":"فيديو تجربة","webpage_url":"https://www.youtube.com/watch?v=abc123",
         "thumbnail":"https://i.ytimg.com/vi/abc123/hq.jpg","duration":212.0,"uploader":"قناة",
         "extractor_key":"Youtube",
         "formats":[
           {"format_id":"sb0","ext":"mhtml","protocol":"mhtml","vcodec":"none","acodec":"none","format_note":"storyboard"},
           {"format_id":"140","ext":"m4a","vcodec":"none","acodec":"mp4a.40.2","filesize":3400000,"tbr":129.5},
           {"format_id":"251","ext":"webm","vcodec":"none","acodec":"opus","filesize_approx":3100000,"tbr":120.0},
           {"format_id":"136","ext":"mp4","height":720,"vcodec":"avc1","acodec":"none","filesize":20000000,"tbr":1100.0},
           {"format_id":"137","ext":"mp4","height":1080,"vcodec":"avc1","acodec":"none","filesize":40000000,"tbr":2500.0},
           {"format_id":"18","ext":"mp4","height":360,"vcodec":"avc1","acodec":"mp4a","filesize":9000000,"tbr":500.0}
         ]}
    """.trimIndent()

    @Test
    fun parsesBasicFields() {
        val info = MediaInfoParser.parse(youtubeLike, "https://youtu.be/abc123")
        assertEquals("abc123", info.id)
        assertEquals("فيديو تجربة", info.title)
        assertEquals("https://www.youtube.com/watch?v=abc123", info.url)
        assertEquals(212, info.durationSec)
        assertEquals("قناة", info.uploader)
        assertEquals("Youtube", info.extractor)
    }

    @Test
    fun skipsStoryboardsAndDetectsStreams() {
        val info = MediaInfoParser.parse(youtubeLike, "x")
        assertEquals(5, info.formats.size)
        val m4a = info.formats.first { it.formatId == "140" }
        assertFalse(m4a.hasVideo); assertTrue(m4a.hasAudio); assertNull(m4a.height)
        val v1080 = info.formats.first { it.formatId == "137" }
        assertTrue(v1080.hasVideo); assertFalse(v1080.hasAudio); assertEquals(1080, v1080.height)
        assertEquals(3100000L, info.formats.first { it.formatId == "251" }.sizeBytes)
    }

    @Test
    fun singleFileSiteWithoutFormatsList() {
        val json = """{"id":"v1","title":"t","url":"https://cdn/x.mp4","ext":"mp4","height":720}"""
        val info = MediaInfoParser.parse(json, "https://site/v1")
        assertEquals(1, info.formats.size)
        assertTrue(info.formats[0].hasVideo)
        assertTrue(info.formats[0].hasAudio)
        assertEquals("https://site/v1", info.url)
        assertEquals(0, info.durationSec)
    }

    @Test
    fun playlistIsRejected() {
        try {
            MediaInfoParser.parse("""{"_type":"playlist","id":"PL1","entries":[]}""", "x")
            fail("expected exception")
        } catch (e: EngineException) {
            assertEquals(EngineException.Kind.PLAYLIST_NOT_SUPPORTED, e.kind)
        }
    }

    @Test
    fun invalidJsonIsBadResponse() {
        try {
            MediaInfoParser.parse("WARNING: something\nnot json", "x")
            fail("expected exception")
        } catch (e: EngineException) {
            assertEquals(EngineException.Kind.BAD_RESPONSE, e.kind)
        }
    }

    @Test
    fun nullFieldsAreTolerated() {
        val json = """{"id":"n1","title":null,"duration":null,"uploader":null,"channel":"Ch",
            "formats":[{"format_id":"a","vcodec":"none","acodec":"aac","filesize":null}]}"""
        val info = MediaInfoParser.parse(json, "x")
        assertEquals("n1", info.title)
        assertEquals(0, info.durationSec)
        assertEquals("Ch", info.uploader)
        assertNull(info.formats[0].sizeBytes)
    }
}
