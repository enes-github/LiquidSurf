package com.example.liquidsurf.hostile

import com.example.liquidsurf.data.PageWatch
import com.example.liquidsurf.data.WatchedPage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** Batch 2 item 7: Watch for Changes — text extraction, change decisions, sign-in pages, the list and its limit. */
@RunWith(RobolectricTestRunner::class)
class PageWatchTest {
    private val app get() = RuntimeEnvironment.getApplication()

    @Before fun clean() {
        PageWatch.load(app)
        PageWatch.pages.toList().forEach { PageWatch.remove(app, it.url) }
    }

    @Test fun text_ignores_markup_scripts_and_clocks() {
        val a = PageWatch.pageText("<html><head><title>x</title><script>var t=Date.now()</script></head><body><p>Price: <b>10 €</b></p><!-- 1 --><span>12:30</span> id 9876543</body></html>")
        val b = PageWatch.pageText("<html><head><title>y</title><script>var t=123</script></head><body><p>Price:   <i>10 €</i></p><!-- 2 --><span>18:45:10</span> id 1234567</body></html>")
        assertEquals(a, b)
        assertTrue(a.contains("Price:")); assertFalse(a.contains("script")); assertFalse(a.contains("<"))
        assertNotEquals(PageWatch.pageText("<p>Price: 10</p>"), PageWatch.pageText("<p>Price: 12</p>"))
        assertEquals("", PageWatch.pageText(""))
        assertEquals("a b", PageWatch.pageText("<style>p{}</style>a&nbsp;b<svg><text>x</text></svg>"))
    }

    @Test fun first_look_sets_the_baseline_without_telling() {
        val p = WatchedPage("https://x.example/a", "A")
        val html = "<p>" + "Some long enough text here. ".repeat(3) + "</p>"
        val (after, tell) = PageWatch.next(p, 200, p.url, html, 1000L)
        assertFalse(tell)
        assertTrue(after.fingerprint != null)
        val (same, tell2) = PageWatch.next(after, 200, p.url, html, 2000L)
        assertFalse(tell2); assertEquals(2000L, same.checkedAt); assertEquals(0L, same.changedAt)
        val (changed, tell3) = PageWatch.next(same, 200, p.url, html.replace("long", "short"), 3000L)
        assertTrue(tell3); assertEquals(3000L, changed.changedAt)
    }

    @Test fun errors_and_sign_in_pages_never_tell_or_lose_the_baseline() {
        val base = PageWatch.next(WatchedPage("https://x.example/a", "A"), 200, "https://x.example/a", "<p>" + "text ".repeat(20) + "</p>", 1L).first
        for (code in listOf(401, 403, 407)) {
            val (a, t) = PageWatch.next(base, code, base.url, null, 5L)
            assertFalse(t); assertTrue(a.needsSignIn); assertEquals(base.fingerprint, a.fingerprint)
        }
        val (r, t) = PageWatch.next(base, 200, "https://accounts.example.com/login?next=a", "<p>" + "Sign in ".repeat(10) + "</p>", 6L)
        assertFalse(t); assertTrue(r.needsSignIn); assertEquals(base.fingerprint, r.fingerprint)
        val (e, t2) = PageWatch.next(base, 500, base.url, null, 7L)
        assertFalse(t2); assertFalse(e.needsSignIn); assertEquals(base.fingerprint, e.fingerprint)
        val (n, t3) = PageWatch.next(base, 0, base.url, null, 8L)          // offline
        assertFalse(t3); assertEquals(base.fingerprint, n.fingerprint)
        val (tiny, t4) = PageWatch.next(base, 200, base.url, "<p>ok</p>", 9L) // an empty shell isn't a change
        assertFalse(t4); assertEquals(base.fingerprint, tiny.fingerprint)
    }

    @Test fun sign_in_detection() {
        assertFalse(PageWatch.looksLikeSignIn(200, "https://a.example/x/", "https://a.example/x"))
        assertTrue(PageWatch.looksLikeSignIn(200, "https://a.example/login", "https://a.example/x"))
        assertTrue(PageWatch.looksLikeSignIn(200, "https://sso.corp.example/", "https://a.example/x"))
        assertFalse(PageWatch.looksLikeSignIn(200, "https://a.example/y", "https://a.example/x"))
        assertTrue(PageWatch.looksLikeSignIn(403, "https://a.example/x", "https://a.example/x"))
    }

    @Test fun list_limit_duplicates_and_bad_addresses() {
        for (i in 1..10) assertTrue(PageWatch.add(app, "https://site$i.example/", "S$i"))
        assertFalse(PageWatch.add(app, "https://site11.example/", "S11"))          // the limit
        assertEquals(PageWatch.LIMIT, PageWatch.pages.size)
        PageWatch.remove(app, "https://site1.example")                              // same page without the slash
        assertEquals(9, PageWatch.pages.size)
        assertFalse(PageWatch.add(app, "https://site2.example/#top", "dup"))        // same page with a fragment
        assertFalse(PageWatch.add(app, "javascript:alert(1)", "x"))
        assertFalse(PageWatch.add(app, "file:///sdcard/a.html", "x"))
        assertTrue(PageWatch.add(app, "https://new.example/", ""))
        assertEquals("https://new.example/", PageWatch.pages.last().title)          // a blank title shows the address
    }

    @Test fun stored_list_survives_garbage() {
        assertTrue(PageWatch.decode("not json").isEmpty())
        assertTrue(PageWatch.decode(null).isEmpty())
        val list = PageWatch.decode("""[{"u":"https://a.example/","t":"A","f":"abc","c":5,"d":0,"s":false},{"u":"javascript:x"},{"x":1},null,{"u":"https://a.example"}]""")
        assertEquals(1, list.size)
        assertEquals("abc", list[0].fingerprint)
        val many = (1..15).joinToString(",", "[", "]") { """{"u":"https://p$it.example/"}""" }
        assertEquals(PageWatch.LIMIT, PageWatch.decode(many).size)
        val round = PageWatch.decode(PageWatch.encode(listOf(WatchedPage("https://a.example/", "A", "f", 1, 2, true))))
        assertEquals(WatchedPage("https://a.example/", "A", "f", 1, 2, true), round[0])
    }

    @Test fun interval_choices() {
        PageWatch.setHours(app, 5); assertEquals(6, PageWatch.hours(app))
        PageWatch.setHours(app, 12); assertEquals(12, PageWatch.hours(app))
        PageWatch.setHours(app, 6)
    }
}
