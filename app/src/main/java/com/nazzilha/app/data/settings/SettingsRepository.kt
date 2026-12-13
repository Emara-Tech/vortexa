package com.nazzilha.app.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.SharedPreferencesMigration
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.nazzilha.app.data.work.ConcurrencyLimiter
import com.nazzilha.app.engine.EngineUpdateStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

/**
 * الإعدادات في DataStore. أول مرة بتنقل القيمة القديمة (وقت آخر تحديث للمحرك)
 * من SharedPreferences "engine" تلقائيًا، فمفيش بيانات بتضيع.
 */
private val Context.settingsStore: DataStore<Preferences> by preferencesDataStore(
    name = "settings",
    produceMigrations = { ctx -> listOf(SharedPreferencesMigration(ctx, LEGACY_ENGINE_PREFS)) },
)

private const val LEGACY_ENGINE_PREFS = "engine"

class SettingsRepository(context: Context) : EngineUpdateStore {

    private val store = context.applicationContext.settingsStore

    private val data: Flow<Preferences> = store.data.catch { e ->
        if (e is IOException) emit(emptyPreferences()) else throw e
    }

    /** التحديث التلقائي للمحرك (افتراضيًا شغال) */
    val autoUpdateEngine: Flow<Boolean> = data.map { it[AUTO_UPDATE] ?: true }

    suspend fun isAutoUpdateEngine(): Boolean = autoUpdateEngine.first()

    suspend fun setAutoUpdateEngine(enabled: Boolean) {
        store.edit { it[AUTO_UPDATE] = enabled }
    }

    /** عدد التحميلات في نفس الوقت (1 لـ 3) */
    val maxConcurrent: Flow<Int> = data.map {
        (it[MAX_CONCURRENT] ?: ConcurrencyLimiter.DEFAULT)
            .coerceIn(ConcurrencyLimiter.MIN, ConcurrencyLimiter.MAX)
    }

    suspend fun setMaxConcurrent(value: Int) {
        store.edit { it[MAX_CONCURRENT] = value.coerceIn(ConcurrencyLimiter.MIN, ConcurrencyLimiter.MAX) }
    }

    /** شكل التطبيق: نفس الموبايل / فاتح / داكن */
    val themeMode: Flow<ThemeMode> = data.map { ThemeMode.fromKey(it[THEME_MODE]) }

    suspend fun setThemeMode(mode: ThemeMode) {
        store.edit { it[THEME_MODE] = mode.key }
    }

    /** آخر إصدار للتطبيق طلّعنا عنه إشعار، عشان مانكررش الإشعار لنفس الإصدار */
    suspend fun lastNotifiedUpdate(): String? = data.first()[LAST_NOTIFIED_UPDATE]

    suspend fun setLastNotifiedUpdate(version: String) {
        store.edit { it[LAST_NOTIFIED_UPDATE] = version }
    }

    override suspend fun lastEngineUpdateMillis(): Long = data.first()[LAST_UPDATE] ?: 0L

    override suspend fun setLastEngineUpdateMillis(value: Long) {
        store.edit { it[LAST_UPDATE] = value }
    }

    /** الملفات اللي كانت في Download/Nazzilha قبل السجل اتسجلت ولا لأ */
    suspend fun existingFilesImported(): Boolean = data.first()[FILES_IMPORTED] ?: false

    suspend fun markExistingFilesImported() {
        store.edit { it[FILES_IMPORTED] = true }
    }

    private companion object {
        /** نفس اسم المفتاح القديم في SharedPreferences عشان الـ migration ينقله زي ما هو */
        val LAST_UPDATE = longPreferencesKey("last_update")
        val AUTO_UPDATE = booleanPreferencesKey("auto_update_engine")
        val FILES_IMPORTED = booleanPreferencesKey("existing_files_imported")
        val MAX_CONCURRENT = intPreferencesKey("max_concurrent_downloads")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LAST_NOTIFIED_UPDATE = stringPreferencesKey("last_notified_update")
    }
}

enum class ThemeMode(val key: String) {
    SYSTEM("system"), LIGHT("light"), DARK("dark");

    companion object {
        fun fromKey(key: String?): ThemeMode = entries.firstOrNull { it.key == key } ?: SYSTEM
    }
}
