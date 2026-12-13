package com.nazzilha.app.engine

import java.io.File

/**
 * واجهة محرك التحميل. باقي التطبيق بيتعامل معاها بس، مش مع yt-dlp مباشرة،
 * عشان لو اتغيّر المحرك بعدين (مثلاً لأسباب الترخيص) الواجهة وقاعدة البيانات ماتتأثرش.
 */
interface DownloadEngine {

    /** تجهيز المحرك. آمنة لو اتنادت أكتر من مرة. */
    suspend fun init()

    /** تحديث yt-dlp. auto = true معناها "لو فات 24 ساعة والنت شغال ومفيش تحميل شغال". */
    suspend fun update(auto: Boolean): UpdateOutcome

    suspend fun fetchInfo(url: String): MediaInfo

    suspend fun download(
        info: MediaInfo,
        option: QualityOption,
        targetDir: File,
        processId: String,
        onProgress: (percent: Float, etaSec: Long) -> Unit,
    ): DownloadResult

    /** بيوقف العملية ويسيب ملفات .part عشان التحميل يكمّل بعدين (إيقاف مؤقت). */
    suspend fun stop(processId: String)

    /** بيوقف عملية التحميل وبيمسح ملفاتها المؤقتة بس. */
    suspend fun cancel(processId: String, info: MediaInfo, targetDir: File)

    suspend fun diagnostics(): EngineDiagnostics
}
