package com.example.liquidsurf.hostile

import com.example.liquidsurf.data.SavedTab
import com.example.liquidsurf.data.Session
import com.example.liquidsurf.web.BrowserModel
import com.example.liquidsurf.web.BrowserTab
import com.example.liquidsurf.web.TabTrail
import com.example.liquidsurf.web.TabTrails
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** 2.0.3: the pages behind a tab survive closing the app. */
@RunWith(RobolectricTestRunner::class)
class TabTrailsTest {
    private val app get() = RuntimeEnvironment.getApplication()
    private fun trail(n: Int = 3) = TabTrail(mapOf("ENGINE" to ByteArray(n) { it.toByte() }), listOf("https://bounce.test/ş"))
    @Before fun before() = TabTrails.clear(app)
    @After fun after() = TabTrails.clear(app)

    @Test fun writtenAndReadBack() {
        TabTrails.save(app, "", "a1", trail())
        assertNotNull(TabTrails.load(app, "", "a1"))                        // also before it is on disk
        TabTrails.settle()
        val t = TabTrails.load(app, "", "a1")!!
        assertArrayEquals(byteArrayOf(0, 1, 2), t.state["ENGINE"]); assertEquals(listOf("https://bounce.test/ş"), t.bouncers)
        assertArrayEquals(byteArrayOf(0, 1, 2), t.bundle().getByteArray("ENGINE"))
        assertNull(TabTrails.load(app, "work", "a1")); assertNull(TabTrails.load(app, "", "other"))
    }

    @Test fun damagedFilesAreIgnored() {
        val good = trail(50).bytes()
        for (n in good.indices) assertNull("cut at $n", TabTrail.from(good.copyOf(n)))
        val r = java.util.Random(7)
        repeat(3000) { TabTrail.from(good.clone().also { b -> repeat(4) { b[r.nextInt(b.size)] = r.nextInt().toByte() } }) }   // never throws, never huge
        TabTrails.save(app, "", "../../evil", trail()); TabTrails.settle()
        assertNull(TabTrails.load(app, "", "../../evil"))
    }

    @Test fun onlyPagesLeftForLongAreRefreshed() {
        val t = TabTrail(mapOf("x" to ByteArray(1)), emptyList(), at = 1_000_000_000L)
        assertEquals(t.at, TabTrail.from(t.bytes())!!.at)
        assertTrue(!t.isOld(t.at + 60_000)); assertTrue(t.isOld(t.at + 31 * 60_000L))
        assertTrue(t.isOld(t.at - 3_600_000))                                // the clock was set back
    }

    @Test fun tooMuchOrNothingIsNotKept() {
        assertNull(TabTrail.of(android.os.Bundle(), emptyList()))
        assertNull(TabTrail.of(android.os.Bundle().apply { putByteArray("x", ByteArray(TabTrails.MAX_BYTES + 1)) }, emptyList()))
        assertNotNull(TabTrail.of(android.os.Bundle().apply { putByteArray("x", ByteArray(9)); putInt("y", 1) }, emptyList()))
    }

    @Test fun clearingWinsOverAWaitingWrite() {
        repeat(40) { TabTrails.save(app, "", "t$it", trail(20_000)) }
        TabTrails.clear(app); TabTrails.settle()
        repeat(40) { assertNull(TabTrails.load(app, "", "t$it")) }
    }

    @Test fun closedTabsGoAndOtherProfilesStay() {
        TabTrails.save(app, "", "open", trail()); TabTrails.save(app, "", "closed", trail()); TabTrails.save(app, "work", "closed", trail())
        TabTrails.keepOnly(app, "", setOf("open")); TabTrails.settle()
        assertNotNull(TabTrails.load(app, "", "open")); assertNull(TabTrails.load(app, "", "closed")); assertNotNull(TabTrails.load(app, "work", "closed"))
        TabTrails.clear(app, "work"); assertNull(TabTrails.load(app, "work", "closed")); assertNotNull(TabTrails.load(app, "", "open"))
    }

    @Test fun theSessionRemembersWhereBackGoes() {
        val prefs = app.getSharedPreferences("trail-session", 0)
        val tabs = listOf(SavedTab("https://a.test/", "A", trail = "ida", fromHome = true), SavedTab("https://b.test/", "B", trail = "idb", opener = "ida"))
        Session(prefs).save(tabs, 1)
        assertEquals(tabs, Session(prefs).load().first)
        // Saved by an earlier version: no names yet.
        prefs.edit().putString("session_tabs", """[{"u":"https://old.test/","t":"Old"}]""").commit()
        assertNull(Session(prefs).load().first.single().trail)

        var saved = emptyList<SavedTab>()
        val m = BrowserModel(app, restored = tabs, restoredIndex = 1, onPersist = { t, _ -> saved = t })
        assertEquals(listOf("ida", "idb"), m.tabs.map { it.trailId }); assertTrue(m.tabs[0].cameFromHome)
        assertEquals(m.tabs[0].id, m.tabs[1].openerId)
        m.saveOrder()
        assertEquals(tabs.map { Triple(it.trail, it.fromHome, it.opener) }, saved.map { Triple(it.trail, it.fromHome, it.opener) })
        m.newTab("https://secret.test/", incognito = true).also { it.keepTrail(); assertNull(it.readTrail()) }
        TabTrails.settle(); assertNull(TabTrails.load(app, "", m.tabs.last().trailId))
        m.clearTrails(); m.tabs.toList().forEach { it.destroy() }
    }

    @Test fun aRestoredTabWithADamagedHistoryStillLoadsItsPage() {
        TabTrails.save(app, "", "bad", trail()); TabTrails.settle()         // nothing the engine understands
        val m = BrowserModel(app, restored = listOf(SavedTab("https://a.test/x", "A", trail = "bad")))
        assertEquals("https://a.test/x", org.robolectric.Shadows.shadowOf(m.tabs[0].webView).lastLoadedUrl)
        m.tabs.toList().forEach(BrowserTab::destroy)
    }
}
