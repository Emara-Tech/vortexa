package com.nazzilha.app.engine

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** بيحوّل ناتج `yt-dlp -J` لـ MediaInfo. منطق بحت قابل للاختبار. */
object MediaInfoParser {

    fun parse(json: String, sourceUrl: String): MediaInfo {
        val root = try {
            JSONObject(json.trim())
        } catch (e: JSONException) {
            throw EngineException(EngineException.Kind.BAD_RESPONSE, "engine output is not valid JSON", e)
        }

        val type = root.optStringOrNull("_type")
        if (type == "playlist" || type == "multi_video") {
            throw EngineException(EngineException.Kind.PLAYLIST_NOT_SUPPORTED, "url is a playlist")
        }

        val id = root.optStringOrNull("id")
            ?: throw EngineException(EngineException.Kind.BAD_RESPONSE, "engine output has no id")

        val formats = parseFormats(root.optJSONArray("formats"))
            .ifEmpty { listOfNotNull(singleFormatFrom(root)) }

        return MediaInfo(
            id = id,
            url = root.optStringOrNull("webpage_url") ?: sourceUrl,
            title = root.optStringOrNull("title") ?: id,
            thumbnail = root.optStringOrNull("thumbnail"),
            durationSec = root.optDouble("duration", 0.0).takeIf { !it.isNaN() && it > 0 }?.toInt() ?: 0,
            uploader = root.optStringOrNull("uploader") ?: root.optStringOrNull("channel"),
            extractor = root.optStringOrNull("extractor_key") ?: root.optStringOrNull("extractor"),
            formats = formats,
        )
    }

    private fun parseFormats(arr: JSONArray?): List<MediaFormat> {
        if (arr == null) return emptyList()
        val out = ArrayList<MediaFormat>(arr.length())
        for (i in 0 until arr.length()) {
            val f = arr.optJSONObject(i) ?: continue
            formatFrom(f)?.let(out::add)
        }
        return out
    }

    /** بعض المواقع بترجع فيديو واحد من غير قايمة formats */
    private fun singleFormatFrom(root: JSONObject): MediaFormat? =
        if (root.has("url") || root.has("ext")) formatFrom(root) else null

    private fun formatFrom(f: JSONObject): MediaFormat? {
        val protocol = f.optStringOrNull("protocol")
        // صيغ الصور المصغّرة (storyboards) مش فيديو حقيقي
        if (protocol == "mhtml" || f.optStringOrNull("format_note") == "storyboard") return null

        val vcodec = f.optStringOrNull("vcodec")
        val acodec = f.optStringOrNull("acodec")
        val height = f.optPositiveInt("height")

        // yt-dlp بيكتب "none" لما الصيغة مافيهاش فيديو أو صوت. ولو مش مكتوب نستنتج من الارتفاع.
        val hasVideo = when (vcodec) {
            null -> height != null
            "none" -> false
            else -> true
        }
        // لو المصدر مابيقولش، بنفترض إن فيه صوت (زي ملف فيديو واحد عادي)
        val hasAudio = when (acodec) {
            null -> true
            "none" -> false
            else -> true
        }
        if (!hasVideo && !hasAudio) return null

        val size = f.optPositiveLong("filesize") ?: f.optPositiveLong("filesize_approx")
        return MediaFormat(
            formatId = f.optStringOrNull("format_id") ?: "",
            ext = f.optStringOrNull("ext"),
            height = if (hasVideo) height else null,
            hasVideo = hasVideo,
            hasAudio = hasAudio,
            sizeBytes = size,
            tbr = f.optDouble("tbr", Double.NaN).takeIf { !it.isNaN() && it > 0 },
        )
    }

    private fun JSONObject.optStringOrNull(key: String): String? =
        if (isNull(key)) null else optString(key, "").takeIf { it.isNotBlank() }

    private fun JSONObject.optPositiveInt(key: String): Int? =
        if (isNull(key)) null else optInt(key, 0).takeIf { it > 0 }

    private fun JSONObject.optPositiveLong(key: String): Long? =
        if (isNull(key)) null else optLong(key, 0L).takeIf { it > 0 }
}
