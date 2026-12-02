package com.buchmory.app

import com.buchmory.app.data.UpdateParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateParserTest {
    @Test
    fun comparesVersionsNumerically() {
        assertTrue(UpdateParser.isNewer("1.3", "1.2"))
        assertTrue(UpdateParser.isNewer("1.10", "1.9"))
        assertTrue(UpdateParser.isNewer("2.0", "1.9.9"))
        assertFalse(UpdateParser.isNewer("1.2", "1.2"))
        assertFalse(UpdateParser.isNewer("1.2", "1.3"))
        assertFalse(UpdateParser.isNewer("1.2", "1.2.0"))
        assertTrue(UpdateParser.isNewer("1.0", "1.0-dev"))
        assertTrue(UpdateParser.isNewer("1.1", "1.0-dev"))
        assertFalse(UpdateParser.isNewer("garbage", "1.0"))
    }

    @Test
    fun parsesReleaseWithApk() {
        val json = """
            {"tag_name":"v1.3","body":"- Faster","html_url":"https://example.com/r",
             "assets":[{"name":"notes.txt","browser_download_url":"x","size":1},
                       {"name":"Buchmory-1.3.apk","browser_download_url":"https://example.com/a.apk","size":2000000}]}
        """
        val r = UpdateParser.parseRelease(json)!!
        assertEquals("1.3", r.version)
        assertEquals("https://example.com/a.apk", r.apkUrl)
        assertEquals(2000000L, r.apkSize)
        assertEquals("- Faster", r.notes)
    }

    @Test
    fun releaseWithoutApkIsIgnored() {
        assertNull(UpdateParser.parseRelease("""{"tag_name":"v1.3","assets":[]}"""))
    }
}
