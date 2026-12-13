package com.nazzilha.app.res

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** بيتأكد إن كل نص موجود بالعربي والإنجليزي، وبنفس المتغيرات (%1$s ...)، ومفيش عربي في الإنجليزي */
class StringResourcesTest {

    private fun load(dir: String): Map<String, String> {
        val candidates = listOf(File("src/main/res/$dir/strings.xml"), File("app/src/main/res/$dir/strings.xml"))
        val f = candidates.first { it.exists() }
        val re = Regex("""<string name="([a-z0-9_]+)">(.*?)</string>""", RegexOption.DOT_MATCHES_ALL)
        return re.findAll(f.readText()).associate { it.groupValues[1] to it.groupValues[2] }
    }

    private fun placeholders(s: String): List<String> =
        Regex("""%\d+\$[sd]""").findAll(s).map { it.value }.sorted().toList()

    @Test fun sameKeysInBothLanguages() {
        val en = load("values"); val ar = load("values-ar")
        assertEquals(en.keys.sorted(), ar.keys.sorted())
    }

    @Test fun samePlaceholders() {
        val en = load("values"); val ar = load("values-ar")
        for ((k, v) in en) assertEquals("placeholders of $k", placeholders(v), placeholders(ar.getValue(k)))
    }

    @Test fun englishHasNoArabicExceptLanguageName() {
        val en = load("values")
        val arabic = Regex("[؀-ۿ]")
        val offenders = en.filter { (k, v) -> k != "lang_ar" && arabic.containsMatchIn(v) }.keys
        assertTrue("Arabic text in default (English) strings: $offenders", offenders.isEmpty())
    }

    @Test fun apostrophesEscaped() {
        val bad = (load("values") + load("values-ar")).filter { (_, v) -> Regex("""(?<!\\)'""").containsMatchIn(v) }.keys
        assertTrue("unescaped apostrophe in $bad", bad.isEmpty())
    }
}
