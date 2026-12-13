package com.nazzilha.app.util

/**
 * بيطلّع أول لينك http/https من أي نص (زي النص اللي بييجي من "مشاركة").
 * منطق بحت من غير أي اعتماد على Android، عشان يتختبر بـ unit tests.
 */
object LinkExtractor {
    private val URL_RE = Regex("""https?://\S+""", RegexOption.IGNORE_CASE)
    private val TRAILING = charArrayOf('.', ',', ')', '"', '\'')

    fun extract(text: String?): String? =
        text?.let { URL_RE.find(it)?.value?.trimEnd(*TRAILING) }
}
