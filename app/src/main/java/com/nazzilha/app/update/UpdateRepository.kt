package com.nazzilha.app.update

import android.content.Context
import android.os.Build
import com.nazzilha.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.coroutineContext

/**
 * التحديثات من GitHub Releases بتاع الريبو العام (BuildConfig.UPDATE_REPO).
 * مفيش أي بيانات بتتبعت؛ بنقرا صفحة الإصدار الأخير بس.
 */
class UpdateRepository(private val context: Context) {

    val currentVersion: String = BuildConfig.VERSION_NAME

    /** أحدث إصدار لو أحدث من النسخة المتثبتة، وإلا null */
    suspend fun checkForUpdate(): ReleaseInfo? = withContext(Dispatchers.IO) {
        val conn = (URL("https://api.github.com/repos/${BuildConfig.UPDATE_REPO}/releases/latest")
            .openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 15_000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "Vortexa/${BuildConfig.VERSION_NAME}")
        }
        try {
            when (conn.responseCode) {
                HttpURLConnection.HTTP_OK -> Unit
                HttpURLConnection.HTTP_NOT_FOUND -> return@withContext null // لسه مفيش إصدارات
                else -> throw IOException("GitHub HTTP ${conn.responseCode}")
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val release = ReleaseLogic.parseRelease(body, Build.SUPPORTED_ABIS.toList()) ?: return@withContext null
            release.takeIf { ReleaseLogic.isNewer(it.version, currentVersion) }
        } finally {
            conn.disconnect()
        }
    }

    /** بينزّل ملف التحديث في الكاش بتاع التطبيق ويرجّعه. onProgress من 0 لـ 100 */
    suspend fun download(release: ReleaseInfo, onProgress: (Int) -> Unit): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() } // ملفات تحديث قديمة
        val target = File(dir, "Vortexa-${release.version}.apk")
        val part = File(dir, target.name + ".part")
        val conn = (URL(release.apkUrl).openConnection() as HttpURLConnection).apply {
            connectTimeout = 20_000
            readTimeout = 30_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "Vortexa/${BuildConfig.VERSION_NAME}")
        }
        try {
            if (conn.responseCode != HttpURLConnection.HTTP_OK) throw IOException("HTTP ${conn.responseCode}")
            val total = conn.contentLengthLong.takeIf { it > 0 } ?: release.apkSize
            var done = 0L
            var lastPct = -1
            conn.inputStream.use { input ->
                part.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        coroutineContext.ensureActive()
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        done += n
                        if (total > 0) {
                            val pct = (done * 100 / total).toInt().coerceIn(0, 100)
                            if (pct != lastPct) { lastPct = pct; onProgress(pct) }
                        }
                    }
                }
            }
            if (release.apkSize > 0 && done != release.apkSize) throw IOException("incomplete download")
            if (!part.renameTo(target)) throw IOException("rename failed")
            target
        } catch (e: Throwable) {
            part.delete()
            throw e
        } finally {
            conn.disconnect()
        }
    }
}
