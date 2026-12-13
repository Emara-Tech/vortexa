package com.nazzilha.app.data.work

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * بيحدد عدد التحميلات اللي شغالة في نفس الوقت. الحد ممكن يتغيّر وهو شغال (من الإعدادات)،
 * والتحميلات اللي شغالة فعلاً مابتتوقفش لو الحد قلّ، بس الجديدة بتستنى.
 */
class ConcurrencyLimiter(initialLimit: Int) {

    private val limit = MutableStateFlow(initialLimit.coerceIn(MIN, MAX))
    private val _active = MutableStateFlow(0)
    val active: StateFlow<Int> = _active.asStateFlow()
    private val lock = Mutex()

    fun setLimit(value: Int) {
        limit.value = value.coerceIn(MIN, MAX)
    }

    suspend fun acquire() {
        while (true) {
            val got = lock.withLock {
                if (_active.value < limit.value) {
                    _active.value += 1
                    true
                } else {
                    false
                }
            }
            if (got) return
            // نستنى لحد ما مكان يفضى أو الحد يزيد
            combine(_active, limit) { a, l -> a < l }.first { it }
        }
    }

    suspend fun release() {
        lock.withLock { if (_active.value > 0) _active.value -= 1 }
    }

    suspend fun <T> withPermit(block: suspend () -> T): T {
        acquire()
        try {
            return block()
        } finally {
            release()
        }
    }

    companion object {
        const val MIN = 1
        const val MAX = 3
        const val DEFAULT = 2
    }
}
