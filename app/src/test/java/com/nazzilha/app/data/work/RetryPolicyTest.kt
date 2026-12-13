package com.nazzilha.app.data.work

import com.nazzilha.app.engine.EngineException.Kind
import org.junit.Assert.assertEquals
import org.junit.Test

class RetryPolicyTest {
    @Test
    fun networkErrorsRetryUntilLimit() {
        assertEquals(RetryPolicy.Decision.RETRY, RetryPolicy.decide(Kind.NETWORK, 0))
        assertEquals(RetryPolicy.Decision.RETRY, RetryPolicy.decide(Kind.NETWORK, RetryPolicy.MAX_ATTEMPTS - 2))
        assertEquals(RetryPolicy.Decision.FAIL, RetryPolicy.decide(Kind.NETWORK, RetryPolicy.MAX_ATTEMPTS - 1))
    }

    @Test
    fun otherErrorsFailImmediately() {
        for (k in listOf(Kind.UNSUPPORTED_URL, Kind.PRIVATE_OR_LOGIN, Kind.FORBIDDEN, Kind.FORMAT_UNAVAILABLE, Kind.UNKNOWN)) {
            assertEquals(RetryPolicy.Decision.FAIL, RetryPolicy.decide(k, 0))
        }
    }
}
