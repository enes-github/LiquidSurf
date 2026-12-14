package com.example.liquidsurf.hostile

import com.example.liquidsurf.data.SyncRules
import com.example.liquidsurf.ui.EDGE_RESISTANCE
import com.example.liquidsurf.ui.cardOffset
import com.example.liquidsurf.ui.carriedVelocity
import com.example.liquidsurf.ui.closesCard
import com.example.liquidsurf.ui.groupColor
import com.example.liquidsurf.ui.returnVelocity
import com.example.liquidsurf.ui.swipeDecision
import com.example.liquidsurf.ui.swipeOffset
import com.example.liquidsurf.ui.switchTarget
import com.example.liquidsurf.ui.throwMillis
import com.example.liquidsurf.web.Domains
import com.example.liquidsurf.web.hostOfUrl
import com.example.liquidsurf.web.isWebUrl
import com.example.liquidsurf.web.normalizeHost
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** The swipe and throw decisions pulled out of the gesture code. */
class GestureDecisionTest {
    private val w = 1080f
    private val vel = 1800f

    @Test fun pageFollowsTheFingerOrResistsAtTheEnds() {
        assertEquals(120f, swipeOffset(120f, canPrev = true, canNext = true))
        assertEquals(120f * EDGE_RESISTANCE, swipeOffset(120f, canPrev = false, canNext = true), 0.001f)
        assertEquals(-120f * EDGE_RESISTANCE, swipeOffset(-120f, canPrev = true, canNext = false), 0.001f)
        assertEquals(0f, swipeOffset(0f, false, false))
    }

    @Test fun releaseDecisions() {
        assertEquals(0, swipeDecision(0f, 0f, w, vel, true, true))
        assertEquals(-1, swipeDecision(w * 0.31f, 0f, w, vel, true, true))       // a third across: previous
        assertEquals(1, swipeDecision(-w * 0.31f, 0f, w, vel, true, true))
        assertEquals(0, swipeDecision(w * 0.2f, 0f, w, vel, true, true))
        assertEquals(-1, swipeDecision(10f, vel + 1, w, vel, true, true))         // a flick
        assertEquals(1, swipeDecision(-10f, -vel - 1, w, vel, true, true))
        assertEquals(0, swipeDecision(w, vel * 3, w, vel, canPrev = false, canNext = true))   // nothing that way
        assertEquals(0, swipeDecision(-w, -vel * 3, w, vel, canPrev = true, canNext = false))
        assertEquals(-1, swipeDecision(w * 0.2f, w * 0.1f / 0.16f + 1f, w, vel, true, true))  // heading there counts
    }

    @Test fun decisionPropertiesOverRandomReleases() {
        val r = Random(42)
        repeat(20_000) {
            val dx = r.nextFloat() * 2 * w - w
            val vx = r.nextFloat() * 8000f - 4000f
            val p = r.nextBoolean(); val n = r.nextBoolean()
            val d = swipeDecision(dx, vx, w, vel, p, n)
            if (d == -1) assertTrue(p)
            if (d == 1) assertTrue(n)
            // Never a commit with the finger and the flick both pointing the other way.
            if (dx < 0 && vx < 0) assertTrue(d != -1)
            if (dx > 0 && vx > 0) assertTrue(d != 1)
        }
    }

    @Test fun returnSpeedAndSwitchDirection() {
        assertEquals(500f * EDGE_RESISTANCE, returnVelocity(40f, 500f, canPrev = false, canNext = true), 0.001f)
        assertEquals(500f, returnVelocity(40f, 500f, canPrev = true, canNext = true))
        assertEquals(-500f * EDGE_RESISTANCE, returnVelocity(-40f, -500f, canPrev = true, canNext = false), 0.001f)
        assertEquals(w, switchTarget(-1, w)); assertEquals(-w, switchTarget(1, w))
        assertEquals(900f, carriedVelocity(-1, 900f)); assertEquals(0f, carriedVelocity(-1, -900f))
        assertEquals(-900f, carriedVelocity(1, -900f)); assertEquals(0f, carriedVelocity(1, 900f))
        assertEquals(0f, carriedVelocity(1, 0f))
    }

    @Test fun cardThrows() {
        assertEquals(100f, cardOffset(100f, false)); assertEquals(16f, cardOffset(100f, true), 0.001f)
        assertTrue(closesCard(300f, 0f, 250f, pinned = false))
        assertFalse(closesCard(300f, 0f, 250f, pinned = true))
        assertTrue(closesCard(100f, 2000f, 250f, pinned = false))
        assertFalse(closesCard(100f, -2000f, 250f, pinned = false) && 100f + -2000f * 0.14f > 0)
        assertEquals(220, throwMillis(0f)); assertEquals(110, throwMillis(100_000f)); assertEquals(170, throwMillis(2000f))
        assertTrue((0..50).all { throwMillis(it * 300f) in 110..220 })
    }

    @Test fun groupColorsWrapBothWays() {
        assertEquals(groupColor(3), groupColor(3 + 2520))      // 2520 is a multiple of any palette size up to 10
        assertEquals(groupColor(-1), groupColor(-1 + 2520))
        groupColor(-1); groupColor(Int.MIN_VALUE + 1); groupColor(Int.MAX_VALUE)
    }
}

/** Address rules over many generated inputs. */
class UrlPropertyTest {
    private val r = Random(7)
    private val alphabet = "abcXYZ019-._~:/?#[]@!$&'()*+,;=% \t\nüşİ\u0000\\"

    private fun junk(n: Int) = buildString { repeat(n) { append(alphabet[r.nextInt(alphabet.length)]) } }

    @Test fun isWebUrlOnlyForHttpAndHttps() {
        assertTrue(isWebUrl("https://a.com")); assertTrue(isWebUrl("HTTP://A")); assertTrue(isWebUrl("  https://x  "))
        listOf(null, "", "https://", "http:/a.com", "javascript:alert(1)", "javascript://%0aalert(1)", "file:///x", "data:,x", "ftp://a",
            "intent://x#Intent;end", "httpx://a", "https:a.com", "://a.com", "chrome://settings").forEach { assertFalse(it.toString(), isWebUrl(it)) }
        repeat(20_000) {
            val s = junk(r.nextInt(30))
            if (isWebUrl(s)) assertTrue(s, s.trim().lowercase().let { it.startsWith("http://") || it.startsWith("https://") })
        }
    }

    @Test fun hostOfUrlIsAlwaysCleanOrNull() {
        assertEquals("a.com", hostOfUrl("https://user:pw@A.COM.:8443/x?y#z"))
        assertEquals("bank.com", hostOfUrl("https://bank.com\\@evil.com/"))
        assertEquals("evil.com", hostOfUrl("https://bank.com@evil.com/"))
        assertEquals("xn--bcher-kva.de", hostOfUrl("https://bücher.de"))
        assertEquals("[::1]", hostOfUrl("http://[::1]:8080/"))
        assertEquals("my_site.example", hostOfUrl("https://my_site.example/"))
        assertNull(hostOfUrl("no scheme")); assertNull(hostOfUrl("https://")); assertNull(hostOfUrl("https://bad host/"))
        repeat(20_000) {
            val h = hostOfUrl("https://" + junk(r.nextInt(25)))
            if (h != null) {
                assertEquals(h, h.lowercase())
                assertFalse(h, h.endsWith(".") || h.startsWith(".") || ".." in h || h.contains(' ') || h.contains('@') || h.contains('/'))
                assertEquals(h, normalizeHost(h))          // normalising twice changes nothing
            }
        }
    }

    @Test fun normalizeHostCases() {
        assertEquals("example.com", normalizeHost(" Example.COM. "))
        assertNull(normalizeHost("")); assertNull(normalizeHost(null)); assertNull(normalizeHost("a b")); assertNull(normalizeHost(".a.com"))
        assertNull(normalizeHost("a..com")); assertNull(normalizeHost("[]"))
        assertEquals("xn--pypal-4ve.com", normalizeHost("pаypal.com"))     // Cyrillic a becomes visible as punycode
    }

    @Test fun registrableDomains() {
        mapOf("en.m.wikipedia.org" to "wikipedia.org", "www.bbc.co.uk" to "bbc.co.uk", "ox.ac.uk" to "ox.ac.uk", "a.b.ox.ac.uk" to "ox.ac.uk",
            "alice.github.io" to "alice.github.io", "x.alice.github.io" to "alice.github.io", "github.io" to "github.io",
            "www.hurriyet.com.tr" to "hurriyet.com.tr", "foo.bar.k12.tr" to "bar.k12.tr", "a.example.com.xx" to "example.com.xx",
            "1.2.3.4" to "1.2.3.4", "localhost" to "localhost", "[::1]" to "[::1]", "Example.COM." to "example.com",
        ).forEach { (h, want) -> assertEquals(h, want, Domains.registrable(h)) }
        repeat(5000) {
            val labels = (1..r.nextInt(1, 6)).map { listOf("a", "co", "uk", "com", "github", "io", "tr", "x1")[r.nextInt(8)] }
            val host = labels.joinToString(".")
            val reg = Domains.registrable(host)
            assertTrue("$host -> $reg", host.endsWith(reg))
            assertEquals(reg, Domains.registrable(reg))
        }
    }
}

/** Sync change detection over random histories of edits. */
class SyncRulesPropertyTest {
    @Test fun applyingTheChangesBringsTheShadowInStep() {
        val r = Random(11)
        repeat(300) {
            val kinds = listOf("ls.bookmark", "ls.history", "ls.setting", "ls.favorite")
            val local = HashMap<String, SyncRules.Local>(); val shadow = HashMap<String, SyncRules.Shadow>()
            repeat(r.nextInt(40)) { i -> val id = SyncRules.id(kinds[r.nextInt(4)], "k$i"); local[id] = SyncRules.Local("h${r.nextInt(3)}", r.nextLong(0, 100)) }
            repeat(r.nextInt(40)) { i -> val id = SyncRules.id(kinds[r.nextInt(4)], "k${i + r.nextInt(20)}"); shadow[id] = SyncRules.Shadow("h${r.nextInt(3)}", r.nextLong(0, 100)) }
            val floor = r.nextLong(0, 100)
            val c = SyncRules.changes(local, shadow, floor)
            // Sent, removed and forgotten never overlap, and every one of them is a real difference.
            assertTrue(c.send.intersect(c.remove.toSet()).isEmpty() && c.remove.intersect(c.forget.toSet()).isEmpty())
            c.send.forEach { assertTrue(shadow[it]?.hash != local.getValue(it).hash) }
            c.remove.forEach { assertTrue(it !in local) }
            c.forget.forEach { assertEquals("ls.history", SyncRules.kindOf(it)); assertTrue(shadow.getValue(it).time < floor) }
            // After doing what it says, nothing is left to do (settings are never deleted, they just stay).
            val after = HashMap(shadow)
            c.send.forEach { after[it] = SyncRules.Shadow(local.getValue(it).hash, local.getValue(it).time) }
            (c.remove + c.forget).forEach { after.remove(it) }
            val again = SyncRules.changes(local, after, floor)
            assertTrue(again.send.isEmpty()); assertTrue(again.remove.isEmpty()); assertTrue(again.forget.isEmpty())
        }
    }
}
