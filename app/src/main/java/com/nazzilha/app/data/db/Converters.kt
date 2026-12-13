package com.nazzilha.app.data.db

import androidx.room.TypeConverter

class Converters {
    @TypeConverter
    fun statusToText(s: DownloadStatus): String = s.name

    /** قيمة مش معروفة (من إصدار أحدث مثلاً) بتتقري FAILED بدل ما التطبيق يقع */
    @TypeConverter
    fun textToStatus(s: String): DownloadStatus =
        DownloadStatus.entries.firstOrNull { it.name == s } ?: DownloadStatus.FAILED
}
