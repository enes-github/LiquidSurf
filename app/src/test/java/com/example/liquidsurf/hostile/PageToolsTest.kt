package com.example.liquidsurf.hostile

import com.example.liquidsurf.data.BrowserStore
import com.example.liquidsurf.ui.autoCloseDays
import com.example.liquidsurf.ui.sitesOf
import com.example.liquidsurf.web.BrowserModel
import com.example.liquidsurf.web.CookieBanners
import com.example.liquidsurf.web.HiddenItems
import com.example.liquidsurf.web.PageCleaner
import com.example.liquidsurf.web.SitePrefs
import com.example.liquidsurf.web.StaleInfo
import com.example.liquidsurf.web.staleOf
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** Batch 2 items 4-6: hidden items, cookie banners, lock to this tab, group by site, closing tabs automatically. */
@RunWith(RobolectricTestRunner::class)
class PageToolsTest {
    private val app get() = RuntimeEnvironment.getApplication()

    // ---- Hide Items: selectors ----

    @Test fun safe_selectors_are_kept() {
        for (s in listOf("#promo", "div.banner", "body > div:nth-of-type(2)", "#main > aside.sidebar", "div.chat-bubble.open", "section:nth-of-type(12) > div.x"))
            assertEquals(s, HiddenItems.cleanSelector(s))
        assertEquals("#a > div.b", HiddenItems.cleanSelector("  #a   >   div.b "))
    }

    @Test fun dangerous_or_too_wide_selectors_are_refused() {
        val bad = listOf(
            null, "", "   ", "div", "body", "html", "*", "BODY", "iframe", "a", ">", "div >", "> div", "#a >> b",
            "a{}", "a}body{display:none", "x;y", "div:hover", "div::before", "a[href]", "<script>", "#a,#b", "@import url(x)",
            "div:nth-of-type(x)", "div:nth-of-type(1)(2)", "#a > body", "div > span", "div:not(.a)", "#a\\b", "\"#a\"",
            "#" + "a".repeat(300),
        )
        for (s in bad) assertNull("should refuse: $s", HiddenItems.cleanSelector(s))
    }

    @Test fun stable_names_only() {
        for (t in listOf("header", "site-nav", "promo_box", "cookieBanner", "ad-slot-top", "h1")) assertTrue(t, HiddenItems.stableToken(t))
        for (t in listOf(null, "", "css-1x2y3z", "a1b2c3d4e5", "jsx-123456", "Xy9kLm2Pq", "9abc", "x".repeat(40), "has space", "a.b", "sc-bdVaJa7"))
            assertFalse("$t", HiddenItems.stableToken(t))
    }

    @Test fun hidden_items_per_site_family_and_kept() {
        BrowserStore(app)
        HiddenItems.clear("example.com"); HiddenItems.clear("other.org")
        assertTrue(HiddenItems.add("www.example.com", "#promo"))
        assertFalse(HiddenItems.add("example.com", "#promo"))          // once
        assertFalse(HiddenItems.add("example.com", "div"))              // unsafe never stored
        assertFalse(HiddenItems.add("", "#x"))
        assertTrue(HiddenItems.add("m.example.com", "div.chat"))
        assertEquals(2, HiddenItems.count("example.com"))
        assertEquals(0, HiddenItems.count("other.org"))
        assertEquals(0, HiddenItems.count("notexample.com"))
        // Read back from storage.
        BrowserStore(app)   // a fresh start reads the lists back from storage
        assertEquals("div.chat", HiddenItems.removeLast("example.com"))
        assertEquals(listOf("#promo"), HiddenItems.list("www.example.com"))
        HiddenItems.clear("example.com")
        assertEquals(0, HiddenItems.count("example.com"))
        assertNull(HiddenItems.removeLast("example.com"))
    }

    @Test fun a_site_holds_at_most_sixty() {
        HiddenItems.clear("many.test")
        var added = 0
        for (i in 1..80) if (HiddenItems.add("many.test", "#item$i")) added++
        assertEquals(60, added)
        HiddenItems.clear("many.test")
    }

    @Test fun picked_list_parsing() {
        assertEquals(listOf("#a", "div.b"), PageCleaner.parsePicked("\"[\\\"#a\\\",\\\"div.b\\\"]\""))
        assertEquals(listOf("#a"), PageCleaner.parsePicked("[\"#a\",\"div\",\"a{}\"]"))
        assertEquals(emptyList<String>(), PageCleaner.parsePicked(null))
        assertEquals(emptyList<String>(), PageCleaner.parsePicked("null"))
        assertEquals(emptyList<String>(), PageCleaner.parsePicked("not json"))
        assertEquals(emptyList<String>(), PageCleaner.parsePicked("[1,2,{}]"))
    }

    // ---- cookie banners ----

    @Test fun reject_words() {
        for (t in listOf("Reject all", "REJECT", "Reddet", "Tümünü reddet", "Alle ablehnen", "Rechazar todo", "Decline", "Only necessary", "  reject  all "))
            assertTrue(t, CookieBanners.isReject(t))
        for (t in listOf(null, "", "Accept all", "Reject and accept", "Kabul et", "OK", "Settings", "Ablehnen und akzeptieren", "Learn more", "x".repeat(70)))
            assertFalse("$t", CookieBanners.isReject(t))
    }

    @Test fun cleaner_script_carries_only_safe_lists() {
        val hidden = PageCleaner.hiddenJson(mapOf("example.com" to listOf("#promo", "a}body{display:none", "div"), "bad.test" to listOf("div")))
        val o = JSONObject(hidden)
        assertEquals("#promo", o.getString("example.com"))
        assertFalse(o.has("bad.test"))
        val script = PageCleaner.build(hidden, block = true, allowed = "{\"news.test\":1}")
        assertTrue(script.contains("#onetrust-banner-sdk"))
        assertTrue(script.contains("news.test"))
        assertFalse(script.contains("body{display:none"))
        val off = PageCleaner.build("{}", block = false, allowed = "{}")
        assertTrue(off.contains("block=false"))
        // Every known tool's banner is hidden by the CSS list.
        val css = CookieBanners.hideCss()
        CookieBanners.tools.forEach { t -> t.hide.forEach { assertTrue(it, css.contains(it)) } }
    }

    @Test fun per_site_banner_choice_uses_its_own_slot() {
        BrowserStore(app)
        SitePrefs.set("www.news.test", SitePrefs.BANNERS, SitePrefs.ON)
        assertEquals(SitePrefs.ON, SitePrefs.get("news.test", SitePrefs.BANNERS))
        assertEquals(SitePrefs.ASK, SitePrefs.get("news.test", SitePrefs.ADS))
        assertTrue(PageCleaner.allowedJson().contains("news.test"))
        SitePrefs.set("news.test", SitePrefs.BANNERS, SitePrefs.ASK)
        assertFalse(PageCleaner.allowedJson().contains("news.test"))
    }

    @Test fun banner_setting_is_on_by_default_and_synced() {
        val s = BrowserStore(app).settings
        assertTrue(s.blockCookieBanners)
        s.updateBlockCookieBanners(false)
        assertTrue(s.exported().toMap().containsKey("blockCookieBanners"))
        s.updateBlockCookieBanners(true)
    }

    // ---- lock to this tab ----

    @Test fun locked_tab_blocks_every_exit() {
        val m = BrowserModel(app)
        val a = m.newTab(url = "https://a.example/")
        val b = m.newTab(url = "https://b.example/")
        m.lockTo(a)
        assertTrue(m.locked)
        assertEquals(a, m.current)                       // locking brings it to the front
        assertTrue(a.lockedHere); assertFalse(b.lockedHere)
        assertTrue(a.shareId != null)                    // kept across a restart by its lasting id
        val before = m.tabs.size
        m.closeTab(a)                                    // the locked tab can't be closed
        assertEquals(before, m.tabs.size)
        // Non-web links never leave for another app while locked.
        a.load("mailto:someone@example.com")
        a.load("intent://scan/#Intent;scheme=zxing;end")
        assertEquals(before, m.tabs.size)
        var told: String? = "unset"
        m.onLockChange = { told = it }
        m.unlockTab()
        assertFalse(m.locked); assertFalse(a.lockedHere)
        assertNull(told)
        m.lockTo(b); assertEquals(b.shareId, told)
        m.unlockTab()
        m.tabs.toList().forEach { it.destroy() }
    }

    @Test fun private_tab_lock_is_not_kept_across_restarts() {
        val m = BrowserModel(app)
        val p = m.newTab(url = "https://p.example/", incognito = true)
        var told: String? = "unset"
        m.onLockChange = { told = it }
        m.lockTo(p)
        assertTrue(m.locked)
        assertNull(told)
        m.unlockTab()
        m.tabs.toList().forEach { it.destroy() }
    }

    @Test fun locking_a_tab_not_in_the_model_does_nothing() {
        val m = BrowserModel(app)
        val other = BrowserModel(app).newTab(url = "https://x.example/")
        m.lockTo(other)
        assertFalse(m.locked)
        other.destroy()
    }

    // ---- group by site and auto-close ----

    @Test fun sites_sections() {
        val urls = listOf("a.com", "b.com", "a.com", "", "c.com", "a.com", "b.com", "")
        val s = sitesOf(urls.indices.toList()) { urls[it] }
        assertEquals(listOf("a.com", "b.com", "", "c.com"), s.map { it.first })
        assertEquals(listOf(0, 2, 5), s[0].second)        // order kept inside a section
        assertTrue(sitesOf(emptyList<Int>()) { "" }.isEmpty())
    }

    @Test fun auto_close_choices() {
        assertNull(autoCloseDays(0)); assertEquals(1, autoCloseDays(1)); assertEquals(7, autoCloseDays(2)); assertEquals(30, autoCloseDays(3))
        assertNull(autoCloseDays(-1)); assertNull(autoCloseDays(9))
    }

    @Test fun auto_close_boundaries() {
        val day = 86_400_000L
        val now = 100 * day
        fun info(used: Long, front: Boolean = false, pinned: Boolean = false, private: Boolean = false) = StaleInfo(used, front, pinned, private)
        val tabs = listOf(
            "exactly a day" to info(now - day),
            "just under" to info(now - day + 1),
            "old" to info(now - 3 * day),
            "front" to info(now - 9 * day, front = true),
            "pinned" to info(now - 9 * day, pinned = true),
            "private" to info(now - 9 * day, private = true),
            "never used" to info(0L),
            "future" to info(now + day),
        )
        val stale = staleOf(tabs, now, 1) { it.second }.map { it.first }
        assertTrue("old" in stale)
        assertFalse("just under" in stale)
        for (k in listOf("front", "pinned", "private", "never used", "future")) assertFalse(k, k in stale)
    }

    @Test fun auto_close_setting_range() {
        val s = BrowserStore(app).settings
        s.updateAutoCloseTabs(9); assertEquals(3, s.autoCloseTabs)
        s.updateAutoCloseTabs(-2); assertEquals(0, s.autoCloseTabs)
        fun rec(v: Any) = JSONObject().put("key", "autoCloseTabs").put("value", JSONObject().put("t", "i").put("v", v))
        s.applySync(listOf(rec(4))); assertEquals(0, s.autoCloseTabs)
        s.applySync(listOf(rec(2))); assertEquals(2, s.autoCloseTabs)
        s.updateAutoCloseTabs(0)
    }
}
