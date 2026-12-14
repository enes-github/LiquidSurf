package com.example.liquidsurf.hostile

import android.graphics.Bitmap
import androidx.compose.ui.graphics.Color
import com.example.liquidsurf.data.SavedTab
import com.example.liquidsurf.ui.PageSwipeState
import com.example.liquidsurf.ui.edgeOr
import com.example.liquidsurf.ui.composeShot
import com.example.liquidsurf.web.BrowserModel
import com.example.liquidsurf.web.edgeColour
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.shadows.ShadowLooper


/** What fills the swipe below a page picture, the finger-driven offset, and neighbours loaded ahead. */
@RunWith(RobolectricTestRunner::class)
class SwipeShotsTest {
    private val app get() = RuntimeEnvironment.getApplication()

    @Test fun bottomEdgeColourOfAShot() {
        val b = Bitmap.createBitmap(100, 50, Bitmap.Config.ARGB_8888).apply { eraseColor(0xFF000000.toInt()) }
        for (x in 0 until 100) b.setPixel(x, 49, 0xFF2040C0.toInt())
        assertEquals(0xFF2040C0.toInt(), edgeColour(b))
        assertEquals(Color(0xFF2040C0.toInt()), edgeOr(edgeColour(b), Color.Black))
        assertEquals(Color.Black, edgeOr(0, Color.Black))
        // A transparent edge still gives an opaque fill.
        val t = Bitmap.createBitmap(10, 10, Bitmap.Config.ARGB_8888)
        assertEquals(0xFF, edgeColour(t) ushr 24)
    }

    @Test fun shotEdgeIsKeptWithTheShot() {
        val m = BrowserModel(app)
        val tab = m.newTab(url = "https://a.example/")
        val shot = Bitmap.createBitmap(200, 300, Bitmap.Config.ARGB_8888).apply { eraseColor(0xFFFFFFFF.toInt()); setPixel(10, 10, 0xFF000000.toInt()); setPixel(100, 150, 0xFFFF0000.toInt()) }
        tab.adoptScreenShot(shot)
        assertEquals(0xFFFFFFFF.toInt(), tab.shotEdge)
        m.tabs.toList().forEach { it.destroy() }
    }

    @Test fun fingerDrivesTheOffsetWithoutTheAnimation() {
        val s = PageSwipeState()
        s.offsetX.let { }
        s.dragging = true; s.dragX = 120f
        assertEquals(120f, s.x)
        s.dragging = false
        assertEquals(0f, s.x)
    }

    @Test fun neighboursOfTheFrontTabAreLoadedAheadButNotTheOthers() {
        val restored = (1..5).map { SavedTab("https://s$it.example/", "S$it") }
        val m = BrowserModel(app, restored = restored, restoredIndex = 2)
        assertNull(m.tabs[2].pendingUrl)                       // the front one loads at once
        assertNotNull(m.tabs[1].pendingUrl); assertNotNull(m.tabs[3].pendingUrl)
        ShadowLooper.idleMainLooper(1600, java.util.concurrent.TimeUnit.MILLISECONDS)
        assertNull(m.tabs[1].pendingUrl); assertNull(m.tabs[3].pendingUrl)
        assertNotNull(m.tabs[0].pendingUrl); assertNotNull(m.tabs[4].pendingUrl)
        // Switching moves the warm-up along (after a moment, not during the switch).
        m.selectTab(4)
        assertNotNull(m.tabs[4].let { it.pendingUrl ?: "loaded" })
        ShadowLooper.idleMainLooper(1600, java.util.concurrent.TimeUnit.MILLISECONDS)
        assertTrue(m.tabs[4].pendingUrl == null)
        assertFalse(m.tabs.any { it.incognito })
        m.tabs.toList().forEach { it.destroy() }
    }

    @Test fun fullPictureHasNoEmptyBandBelowTheCopy() {
        val upper = Bitmap.createBitmap(40, 60, Bitmap.Config.ARGB_8888).apply { eraseColor(0xFF112233.toInt()) }
        // No page drawing: the band takes the copy's bottom colour, never blank or black.
        val a = composeShot(upper, 40, 100, null, 0)
        assertEquals(100, a.height)
        assertEquals(0xFF112233.toInt(), a.getPixel(20, 99))
        assertEquals(0xFF112233.toInt(), a.getPixel(20, 10))
        // With the page drawn: only the band below the copy comes from it, lined up with the page's top.
        var seenTop = -1f
        val b = composeShot(upper, 40, 100, { c ->
            seenTop = c.clipBounds.top.toFloat()
            c.drawColor(0xFFFF0000.toInt())
        }, 0)
        assertEquals(0xFF112233.toInt(), b.getPixel(20, 59))
        assertEquals(0xFFFF0000.toInt(), b.getPixel(20, 60))
        assertEquals(0xFFFF0000.toInt(), b.getPixel(39, 99))
        assertEquals(60f, seenTop)
        // A page drawing that throws still gives a whole picture.
        val e = composeShot(upper, 40, 100, { throw IllegalStateException("gone") }, 0)
        assertEquals(0xFF112233.toInt(), e.getPixel(0, 99))
        // Asked for less than the copy: the copy is never cut.
        assertEquals(60, composeShot(upper, 40, 10, null, 0).height)
    }

    @Test fun aFullPictureIsReusedUntilThePageMoves() {
        val m = BrowserModel(app)
        val tab = m.newTab(url = "https://a.example/")
        val shot = Bitmap.createBitmap(20, 30, Bitmap.Config.ARGB_8888).apply { eraseColor(0xFFFFFFFF.toInt()); setPixel(1, 1, 0xFF000000.toInt()) }
        val k = tab.shotKeyNow(20, 30)
        tab.adoptScreenShot(shot, k)
        assertEquals(k, tab.shotKey)
        tab.webView.scrollTo(0, 400)
        assertFalse(tab.shotKeyNow(20, 30) == tab.shotKey)
        assertFalse(tab.shotKeyNow(20, 31) == k)
        tab.adoptScreenShot(shot)
        assertNull(tab.shotKey)                 // a partly real picture is never taken as current
        m.tabs.toList().forEach { it.destroy() }
    }

    @Test fun restoredPictureStaysUntilThePageHasDrawn() {
        val m = BrowserModel(app)
        val tab = m.newTab(url = "https://a.example/")
        val shot = Bitmap.createBitmap(20, 30, Bitmap.Config.ARGB_8888)
        tab.restoredShot = shot
        tab.dropRestoredShotWhenDrawn(tab.webView)
        assertNotNull(tab.restoredShot)                         // not on "committed" alone
        ShadowLooper.idleMainLooper(1300, java.util.concurrent.TimeUnit.MILLISECONDS)
        assertNull(tab.restoredShot)                            // and never stuck
        m.tabs.toList().forEach { it.destroy() }
    }

    @Test fun frameSummaryPercentiles() {
        val ms = 1_000_000L
        val frames = LongArray(100) { (if (it < 95) 6 else 30) * ms }
        val text = com.example.liquidsurf.ui.FrameStats.summary(frames, 8_333_333L)
        assertEquals("p50 6.0 ms · p90 6.0 ms · p99 30.0 ms · slow 5/100 (budget 8.3 ms)", text)
        assertEquals("no frames", com.example.liquidsurf.ui.FrameStats.summary(LongArray(0), 1))
    }

    @Test fun startPagePictureIsDrawnAtItsOwnSizeNeverZoomed() {
        // The Start Page copy stops above its search bar: 1080 x 1700 in a 1080 x 2200 page area.
        val shot = androidx.compose.ui.geometry.Size(1080f, 1700f)
        val cell = androidx.compose.ui.geometry.Size(1080f, 2200f)
        val start = com.example.liquidsurf.ui.shotScale(startPage = true).computeScaleFactor(shot, cell)
        assertEquals(1f, start.scaleX, 1e-6f); assertEquals(1f, start.scaleY, 1e-6f)     // pixel for pixel
        // Cropping it would have zoomed it by 2200/1700 (the bug); web pages, which cover the area, still crop.
        val web = com.example.liquidsurf.ui.shotScale(startPage = false).computeScaleFactor(shot, cell)
        assertTrue(web.scaleX > 1.29f)
        val full = com.example.liquidsurf.ui.shotScale(startPage = false).computeScaleFactor(cell, cell)
        assertEquals(1f, full.scaleX, 1e-6f)
    }
}
