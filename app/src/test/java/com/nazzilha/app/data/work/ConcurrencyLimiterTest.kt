package com.nazzilha.app.data.work

import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

class ConcurrencyLimiterTest {

    @Test
    fun neverRunsMoreThanLimit() = runBlocking {
        val limiter = ConcurrencyLimiter(2)
        val running = AtomicInteger(0)
        val maxSeen = AtomicInteger(0)
        val jobs = (1..6).map {
            launch {
                limiter.withPermit {
                    val now = running.incrementAndGet()
                    maxSeen.updateAndGet { m -> maxOf(m, now) }
                    delay(30)
                    running.decrementAndGet()
                }
            }
        }
        withTimeout(5_000) { jobs.forEach { it.join() } }
        assertEquals(2, maxSeen.get())
        assertEquals(0, limiter.active.value)
    }

    @Test
    fun raisingLimitLetsWaitersIn() = runBlocking {
        val limiter = ConcurrencyLimiter(1)
        limiter.acquire()
        val waiter = async { limiter.acquire(); "in" }
        delay(50)
        assertTrue(waiter.isActive) // مستني
        limiter.setLimit(2)
        assertEquals("in", withTimeout(2_000) { waiter.await() })
        assertEquals(2, limiter.active.value)
    }

    @Test
    fun limitIsClamped() = runBlocking {
        val limiter = ConcurrencyLimiter(99)
        repeat(3) { limiter.acquire() }
        val fourth = async { limiter.acquire() }
        delay(50)
        assertTrue(fourth.isActive) // الحد الأقصى 3
        limiter.release()
        withTimeout(2_000) { fourth.await() }
    }

    @Test
    fun releaseOnException() = runBlocking {
        val limiter = ConcurrencyLimiter(1)
        runCatching { limiter.withPermit { error("boom") } }
        assertEquals(0, limiter.active.value)
    }
}
