package com.nazzilha.app.engine

import com.nazzilha.app.engine.EngineException.Kind
import org.junit.Assert.assertEquals
import org.junit.Test

class ErrorClassifierTest {

    @Test
    fun kinds() {
        assertEquals(Kind.UNSUPPORTED_URL, ErrorClassifier.kindOf("ERROR: Unsupported URL: https://x"))
        assertEquals(Kind.BOT_CHECK, ErrorClassifier.kindOf("ERROR: [youtube] abc: Sign in to confirm you’re not a bot."))
        assertEquals(Kind.PRIVATE_OR_LOGIN, ErrorClassifier.kindOf("ERROR: [youtube] abc: Private video. Sign in if you've been granted access"))
        assertEquals(Kind.FORMAT_UNAVAILABLE, ErrorClassifier.kindOf("ERROR: [youtube] abc: Requested format is not available"))
        assertEquals(Kind.FORBIDDEN, ErrorClassifier.kindOf("ERROR: unable to download video data: HTTP Error 403: Forbidden"))
        assertEquals(Kind.NETWORK, ErrorClassifier.kindOf("<urlopen error [Errno 7] No address associated with hostname>"))
        assertEquals(Kind.UNKNOWN, ErrorClassifier.kindOf("something else"))
    }

    @Test
    fun shortMessagePrefersErrorLine() {
        val raw = "WARNING: a\nERROR: the real problem\nmore"
        assertEquals("ERROR: the real problem", ErrorClassifier.shortMessage(raw))
        assertEquals("last", ErrorClassifier.shortMessage("first\n\nlast\n"))
    }

    @Test
    fun engineExceptionPassesThrough() {
        val e = EngineException(Kind.NETWORK, "x")
        assertEquals(e, ErrorClassifier.classify(e))
    }
}
