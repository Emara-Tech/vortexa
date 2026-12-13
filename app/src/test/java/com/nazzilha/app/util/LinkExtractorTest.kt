package com.nazzilha.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LinkExtractorTest {

    @Test
    fun plainLink() {
        assertEquals(
            "https://www.youtube.com/watch?v=abc123",
            LinkExtractor.extract("https://www.youtube.com/watch?v=abc123")
        )
    }

    @Test
    fun linkInsideSharedText() {
        assertEquals(
            "https://youtu.be/abc123?si=xyz",
            LinkExtractor.extract("شوف الفيديو ده https://youtu.be/abc123?si=xyz من يوتيوب")
        )
    }

    @Test
    fun trailingPunctuationIsRemoved() {
        assertEquals(
            "https://vm.tiktok.com/ZM123/",
            LinkExtractor.extract("(https://vm.tiktok.com/ZM123/).")
        )
    }

    @Test
    fun firstLinkWins() {
        assertEquals(
            "https://a.com/1",
            LinkExtractor.extract("https://a.com/1 https://b.com/2")
        )
    }

    @Test
    fun uppercaseScheme() {
        assertEquals("HTTPS://example.com/v", LinkExtractor.extract("HTTPS://example.com/v"))
    }

    @Test
    fun noLink() {
        assertNull(LinkExtractor.extract("مفيش لينك هنا"))
        assertNull(LinkExtractor.extract(""))
        assertNull(LinkExtractor.extract(null))
        assertNull(LinkExtractor.extract("ftp://example.com/file"))
    }
}
