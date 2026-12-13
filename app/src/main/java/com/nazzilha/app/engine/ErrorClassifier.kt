package com.nazzilha.app.engine

/** بيحوّل رسايل أخطاء yt-dlp لأنواع معروفة. منطق بحت قابل للاختبار. */
object ErrorClassifier {

    fun classify(t: Throwable): EngineException {
        if (t is EngineException) return t
        val raw = t.message.orEmpty()
        return EngineException(kindOf(raw), shortMessage(raw, t), t)
    }

    fun kindOf(message: String): EngineException.Kind {
        val m = message.lowercase()
        return when {
            "unsupported url" in m -> EngineException.Kind.UNSUPPORTED_URL
            "not a bot" in m || "confirm you" in m -> EngineException.Kind.BOT_CHECK
            "private video" in m || "login required" in m || "sign in" in m ||
                "requires authentication" in m || "log in" in m -> EngineException.Kind.PRIVATE_OR_LOGIN
            "requested format is not available" in m -> EngineException.Kind.FORMAT_UNAVAILABLE
            "http error 403" in m || "403: forbidden" in m -> EngineException.Kind.FORBIDDEN
            NETWORK_HINTS.any { it in m } -> EngineException.Kind.NETWORK
            else -> EngineException.Kind.UNKNOWN
        }
    }

    private val NETWORK_HINTS = listOf(
        "unable to resolve host", "getaddrinfo", "timed out", "network is unreachable",
        "connection reset", "temporary failure in name resolution", "failed to resolve",
        "no address associated", "connection refused", "remote end closed connection",
    )

    /** أول سطر فيه ERROR، أو آخر سطر، بحد أقصى 160 حرف */
    fun shortMessage(raw: String, t: Throwable? = null): String {
        val lines = raw.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        val line = lines.firstOrNull { it.startsWith("ERROR") } ?: lines.lastOrNull()
        return (line ?: t?.javaClass?.simpleName ?: "unknown error").take(160)
    }
}
