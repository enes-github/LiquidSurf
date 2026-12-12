package com.example.liquidsurf

import com.example.liquidsurf.data.HistoryEntry
import com.example.liquidsurf.data.SiteCookies
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SiteCookiesTest {
    private val now = 1_000_000_000L
    private val history = listOf(
        HistoryEntry("https://news.example.com/a", "A", now - 10 * 60_000),
        HistoryEntry("https://shop.example.org/cart", "B", now - 30 * 60_000),
        HistoryEntry("https://old.example.net/", "C", now - 5 * 3_600_000),
        HistoryEntry("https://news.example.com/b", "A2", now - 4 * 3_600_000),
    )

    @Test fun onlySitesVisitedInTheRangeCount() {
        assertEquals(setOf("news.example.com", "shop.example.org"), SiteCookies.hostsSince(history, now - 3_600_000))
    }

    @Test fun allTimeTakesEverySite() {
        assertEquals(setOf("news.example.com", "shop.example.org", "old.example.net"), SiteCookies.hostsSince(history, 0L))
    }

    @Test fun openPagesCountAsVisitedNow() {
        assertEquals(setOf("news.example.com", "mail.example.io"), SiteCookies.hostsSince(history.take(1), now - 3_600_000, listOf("https://mail.example.io/inbox", "about:blank")))
    }

    @Test fun badAddressesAreIgnored() {
        assertNull(SiteCookies.hostOf("not a url"))
        assertNull(SiteCookies.hostOf(""))
    }

    @Test fun eachCookieIsExpiredWithItsOwnDomainAndPath() {
        val lines = SiteCookies.expiries(listOf(
            "sid=abc; Domain=.example.com; Path=/; Secure; HttpOnly; SameSite=Lax",
            "theme=dark; Path=/settings",
            "__Host-token=1; Path=/; Secure",
            "foo=bar; domain=one.example.com; path=/",
        ))
        assertEquals("sid=; Max-Age=0; Expires=Thu, 01 Jan 1970 00:00:00 GMT; Path=/; Domain=.example.com; Secure", lines[0])
        assertEquals("theme=; Max-Age=0; Expires=Thu, 01 Jan 1970 00:00:00 GMT; Path=/settings", lines[1])
        assertEquals("__Host-token=; Max-Age=0; Expires=Thu, 01 Jan 1970 00:00:00 GMT; Path=/; Secure", lines[2])
        // A cookie for this host only has no Domain: with one it would be a different cookie.
        assertEquals("foo=; Max-Age=0; Expires=Thu, 01 Jan 1970 00:00:00 GMT; Path=/", lines[3])
    }
}
