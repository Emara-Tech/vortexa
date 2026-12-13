package com.nazzilha.app.update

import org.json.JSONObject

/** إصدار منشور على GitHub Releases */
data class ReleaseInfo(
    val version: String,
    val notes: String,
    val apkUrl: String,
    val apkName: String,
    val apkSize: Long,
    val pageUrl: String,
)

/** المنطق الصافي للتحديثات (من غير أندرويد) عشان يتختبر */
object ReleaseLogic {

    /** "v1.10.2" → [1, 10, 2] */
    fun parse(version: String): List<Int>? {
        val core = version.trim().removePrefix("v").removePrefix("V").substringBefore('-').substringBefore('+')
        if (core.isEmpty()) return null
        val parts = core.split('.').map { it.toIntOrNull() ?: return null }
        return parts.takeIf { it.isNotEmpty() }
    }

    /** هل remote أحدث من current؟ (1.10.0 أحدث من 1.9.9) */
    fun isNewer(remote: String, current: String): Boolean {
        val r = parse(remote) ?: return false
        val c = parse(current) ?: return false
        for (i in 0 until maxOf(r.size, c.size)) {
            val a = r.getOrElse(i) { 0 }
            val b = c.getOrElse(i) { 0 }
            if (a != b) return a > b
        }
        return false
    }

    /**
     * يختار ملف الـ APK المناسب لمعالج الموبايل. الأسماء بتحتوي على arm64-v8a أو armeabi-v7a،
     * ولو فيه ملف "universal" أو ملف واحد بس بيتاخد لو مفيش تطابق.
     */
    fun pickAsset(assets: List<Pair<String, Any>>, supportedAbis: List<String>): Pair<String, Any>? {
        val apks = assets.filter { it.first.endsWith(".apk", ignoreCase = true) }
        for (abi in supportedAbis) {
            apks.firstOrNull { it.first.contains(abi, ignoreCase = true) }?.let { return it }
        }
        return apks.firstOrNull { it.first.contains("universal", ignoreCase = true) }
            ?: apks.singleOrNull()
    }

    /** رد GitHub API لـ /releases/latest → ReleaseInfo، أو null لو مفيش ملف مناسب */
    fun parseRelease(json: String, supportedAbis: List<String>): ReleaseInfo? {
        val o = JSONObject(json)
        if (o.optBoolean("draft") || o.optBoolean("prerelease")) return null
        val tag = o.optString("tag_name").ifBlank { return null }
        val arr = o.optJSONArray("assets") ?: return null
        val assets = (0 until arr.length()).map { i ->
            val a = arr.getJSONObject(i)
            a.optString("name") to (a as Any)
        }
        val (name, raw) = pickAsset(assets, supportedAbis) ?: return null
        val a = raw as JSONObject
        val url = a.optString("browser_download_url").ifBlank { return null }
        if (!url.startsWith("https://")) return null
        return ReleaseInfo(
            version = tag.removePrefix("v"),
            notes = if (o.isNull("body")) "" else o.optString("body").trim(),
            apkUrl = url,
            apkName = name,
            apkSize = a.optLong("size", -1),
            pageUrl = o.optString("html_url"),
        )
    }
}
