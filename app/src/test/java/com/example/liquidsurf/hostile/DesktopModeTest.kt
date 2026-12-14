package com.example.liquidsurf.hostile

import com.example.liquidsurf.web.BrowserModel
import com.example.liquidsurf.web.DesktopMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** "Request Desktop Site": agent, client hints, desktop layout, mobile hosts undone, and back to a clean mobile agent. */
@RunWith(RobolectricTestRunner::class)
class DesktopModeTest {

    @Test fun theDesktopAgentIsCurrentWindowsChromeAndMatchesTheHints() {
        assertTrue(DesktopMode.DESKTOP_UA.contains("Windows NT 10.0; Win64; x64"))
        assertTrue(DesktopMode.DESKTOP_UA.contains("Chrome/${DesktopMode.CHROME_MAJOR}."))
        assertFalse(DesktopMode.DESKTOP_UA.contains("Mobile")); assertFalse(DesktopMode.DESKTOP_UA.contains("Android"))
        val m = DesktopMode.desktopMetadata()
        assertFalse(m.isMobile)
        assertEquals("Windows", m.platform)
        assertEquals("", m.model)
        assertEquals(DesktopMode.CHROME_FULL, m.fullVersion)
        assertTrue(m.brandVersionList.any { it.brand == "Google Chrome" && it.majorVersion == DesktopMode.CHROME_MAJOR })
        assertEquals(64, m.bitness)
    }

    @Test fun theMobileAgentHasNoWebViewMarks() {
        val ua = "Mozilla/5.0 (Linux; Android 16; sdk; wv) AppleWebKit/537.36 (KHTML, like Gecko) Version/4.0 Chrome/131.0 Mobile Safari/537.36"
        val clean = DesktopMode.cleanUa(ua)
        assertFalse(clean.contains("; wv")); assertFalse(clean.contains("Version/4.0"))
        assertTrue(clean.contains("Mobile Safari"))
    }

    @Test fun mobileHostsAreUndone() {
        assertEquals("https://www.youtube.com/watch?v=x", DesktopMode.desktopUrl("https://m.youtube.com/watch?v=x"))
        assertEquals("https://en.wikipedia.org/wiki/Istanbul", DesktopMode.desktopUrl("https://en.m.wikipedia.org/wiki/Istanbul"))
        assertEquals("https://www.example.com/a", DesktopMode.desktopUrl("https://mobile.example.com/a"))
        assertEquals("https://news.example.co.uk/", DesktopMode.desktopUrl("https://m.news.example.co.uk/"))
        assertNull(DesktopMode.desktopUrl("https://github.com/"))
        assertNull(DesktopMode.desktopUrl("https://mail.example.com/"))          // "m" only as its own label
        assertNull(DesktopMode.desktopUrl("not a url"))
    }

    @Test fun theLayoutScriptForcesADesktopWidth() {
        val js = DesktopMode.VIEWPORT_JS
        assertTrue(js.contains("width='+W") && js.contains("${DesktopMode.LAYOUT_WIDTH}"))
        assertTrue(js.contains("MutationObserver"))                               // kept if the page changes it later
        assertTrue(js.contains("maxTouchPoints") && js.contains("Win32"))
    }

    @Test fun togglingSwitchesTheAgentBothWays() {
        val m = BrowserModel(RuntimeEnvironment.getApplication())
        val t = m.newTab(url = "https://example.com/")
        val mobile = t.webView.settings.userAgentString
        assertFalse(mobile.contains("; wv"))
        t.toggleDesktopSite()
        assertTrue(t.desktopSite)
        assertEquals(DesktopMode.DESKTOP_UA, t.webView.settings.userAgentString)
        assertTrue(t.webView.settings.useWideViewPort); assertTrue(t.webView.settings.loadWithOverviewMode)
        t.toggleDesktopSite()
        assertFalse(t.desktopSite)
        assertEquals(mobile, t.webView.settings.userAgentString)                  // the clean mobile agent again
        m.tabs.toList().forEach { it.destroy() }
    }

    @Test fun aSitesHostsAreOneFamily() {
        assertEquals("youtube.com", DesktopMode.hostFamily("m.youtube.com"))
        assertEquals("youtube.com", DesktopMode.hostFamily("www.youtube.com"))
        assertEquals("en.wikipedia.org", DesktopMode.hostFamily("en.m.wikipedia.org"))
        assertEquals("github.com", DesktopMode.hostFamily("github.com"))
        val yt = DesktopMode.familyHosts("www.youtube.com")
        assertTrue("m.youtube.com" in yt && "youtube.com" in yt && "www.youtube.com" in yt)
        assertTrue("en.m.wikipedia.org" in DesktopMode.familyHosts("en.wikipedia.org"))
    }

    @Test fun aSiteRuleForTheMobileHostCoversTheDesktopHost() {
        // Desktop turned on for m.youtube.com (Site Settings) moves the tab to www.youtube.com: still desktop there.
        com.example.liquidsurf.web.SitePrefs.init(RuntimeEnvironment.getApplication().getSharedPreferences("sitetest", 0))
        com.example.liquidsurf.web.SitePrefs.set("m.youtube.com", com.example.liquidsurf.web.SitePrefs.DESKTOP, com.example.liquidsurf.web.SitePrefs.ON)
        try {
            assertTrue(DesktopMode.familyHosts("www.youtube.com").any {
                com.example.liquidsurf.web.SitePrefs.get(it, com.example.liquidsurf.web.SitePrefs.DESKTOP) == com.example.liquidsurf.web.SitePrefs.ON
            })
        } finally { com.example.liquidsurf.web.SitePrefs.set("m.youtube.com", com.example.liquidsurf.web.SitePrefs.DESKTOP, com.example.liquidsurf.web.SitePrefs.ASK) }
    }
}
