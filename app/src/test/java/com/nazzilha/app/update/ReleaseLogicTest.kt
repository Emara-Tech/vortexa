package com.nazzilha.app.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseLogicTest {

    @Test fun newerVersions() {
        assertTrue(ReleaseLogic.isNewer("v1.7.0", "1.6.0"))
        assertTrue(ReleaseLogic.isNewer("1.10.0", "1.9.9"))
        assertTrue(ReleaseLogic.isNewer("2.0", "1.99.99"))
        assertTrue(ReleaseLogic.isNewer("1.6.1", "1.6"))
    }

    @Test fun sameOrOlderIsNotNewer() {
        assertFalse(ReleaseLogic.isNewer("1.6.0", "1.6.0"))
        assertFalse(ReleaseLogic.isNewer("v1.6", "1.6.0"))
        assertFalse(ReleaseLogic.isNewer("1.5.9", "1.6.0"))
        assertFalse(ReleaseLogic.isNewer("garbage", "1.6.0"))
    }

    @Test fun picksAssetForPhoneAbi() {
        val assets = listOf<Pair<String, Any>>(
            "Vortexa-1.7.0-armeabi-v7a.apk" to 1, "Vortexa-1.7.0-arm64-v8a.apk" to 2, "notes.txt" to 3,
        )
        assertEquals("Vortexa-1.7.0-arm64-v8a.apk", ReleaseLogic.pickAsset(assets, listOf("arm64-v8a", "armeabi-v7a"))?.first)
        assertEquals("Vortexa-1.7.0-armeabi-v7a.apk", ReleaseLogic.pickAsset(assets, listOf("armeabi-v7a"))?.first)
        assertNull(ReleaseLogic.pickAsset(assets, listOf("x86_64")))
    }

    @Test fun parsesGithubRelease() {
        val json = """
            {"tag_name":"v1.7.0","draft":false,"prerelease":false,"body":"- share sheet\n- updates",
             "html_url":"https://github.com/Emara-Tech/vortexa/releases/tag/v1.7.0",
             "assets":[
               {"name":"Vortexa-1.7.0-armeabi-v7a.apk","size":10,"browser_download_url":"https://github.com/a/v7.apk"},
               {"name":"Vortexa-1.7.0-arm64-v8a.apk","size":20,"browser_download_url":"https://github.com/a/v8.apk"}]}
        """.trimIndent()
        val r = ReleaseLogic.parseRelease(json, listOf("arm64-v8a"))!!
        assertEquals("1.7.0", r.version)
        assertEquals("https://github.com/a/v8.apk", r.apkUrl)
        assertEquals(20L, r.apkSize)
        assertTrue(r.notes.contains("share sheet"))
    }

    @Test fun ignoresPrereleaseAndInsecureLinks() {
        val pre = """{"tag_name":"v2.0.0","prerelease":true,"assets":[{"name":"a.apk","size":1,"browser_download_url":"https://x/a.apk"}]}"""
        assertNull(ReleaseLogic.parseRelease(pre, listOf("arm64-v8a")))
        val http = """{"tag_name":"v2.0.0","assets":[{"name":"a.apk","size":1,"browser_download_url":"http://x/a.apk"}]}"""
        assertNull(ReleaseLogic.parseRelease(http, listOf("arm64-v8a")))
    }
}
