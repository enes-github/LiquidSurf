package com.example.liquidsurf

import com.example.liquidsurf.data.UpdateManager
import com.example.liquidsurf.ui.settingsParent
import com.example.liquidsurf.web.LinkCleaner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LogicTest {
    @Test fun trackingParametersAreRemoved() {
        assertEquals("https://a.com/x?id=1#top", LinkCleaner.clean("https://a.com/x?utm_source=n&id=1&fbclid=abc#top"))
        assertEquals("https://a.com/x", LinkCleaner.clean("https://a.com/x?gclid=1"))
    }

    @Test fun cleanLinksAreLeftAlone() {
        listOf("https://a.com/", "https://a.com/s?q=a%20b&page=2", "mailto:x@y.com?utm_source=1").forEach {
            assertEquals(it, LinkCleaner.clean(it))
        }
    }

    @Test fun versionComparison() {
        assertTrue(UpdateManager.isNewer("v1.0.10", "1.0.9"))
        assertTrue(UpdateManager.isNewer("1.1", "1.0.9"))
        assertFalse(UpdateManager.isNewer("v1.0.6", "1.0.6"))
        assertFalse(UpdateManager.isNewer("1.0.5", "1.0.6"))
    }

    @Test fun settingsBackGoesUpOnePage() {
        assertEquals("startpage", settingsParent("newsfeed"))
        assertEquals("help", settingsParent("guide"))
        assertEquals(null, settingsParent("privacy"))
    }
}

class SiteNamesTest {
    @org.junit.Test fun readableNames() {
        org.junit.Assert.assertEquals("Wikipedia", com.example.liquidsurf.web.SiteNames.name("en.wikipedia.org"))
        org.junit.Assert.assertEquals("10.0.2.2", com.example.liquidsurf.web.SiteNames.name("10.0.2.2"))
        org.junit.Assert.assertEquals("Hurriyet", com.example.liquidsurf.web.SiteNames.name("www.hurriyet.com.tr"))
        org.junit.Assert.assertTrue(com.example.liquidsurf.web.SiteNames.isJunk("https://consent.google.com/ml?x=1"))
    }
}
