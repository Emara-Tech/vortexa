package com.nazzilha.app.engine

/** مكان حفظ وقت آخر تحديث للمحرك. التنفيذ الحقيقي في الإعدادات (DataStore). */
interface EngineUpdateStore {
    suspend fun lastEngineUpdateMillis(): Long
    suspend fun setLastEngineUpdateMillis(value: Long)
}
