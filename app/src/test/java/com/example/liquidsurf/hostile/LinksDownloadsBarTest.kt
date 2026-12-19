package com.example.liquidsurf.hostile

import com.example.liquidsurf.data.FileNames
import com.example.liquidsurf.ui.scrollFold
import com.example.liquidsurf.web.AppLinks
import com.example.liquidsurf.web.AppLinks.Step
import com.example.liquidsurf.web.AppLinks.Target
import com.example.liquidsurf.web.BrowserTab
import com.example.liquidsurf.web.KeepAliveWebView
import com.example.liquidsurf.web.WebPrefs
import com.example.liquidsurf.web.intentFallback
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowLooper
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** 2.0.3: links offered to their apps, names and types of downloads, pull-to-refresh on drawing pages, the tap-only bar. */
@RunWith(RobolectricTestRunner::class)
class LinksDownloadsBarTest {
    private val app get() = RuntimeEnvironment.getApplication()
    private val yt = Target("com.yt", "YouTube")
    private lateinit var tab: BrowserTab
    private val opened = ArrayList<String>()
    private val view get() = tab.webView
    private val client get() = shadowOf(view).webViewClient

    @Before fun setUp() {
        WebPrefs.externalApps = true; WebPrefs.stripTracking = true; WebPrefs.httpsOnly = false; WebPrefs.pullToRefresh = true; WebPrefs.openInBackground = false
        AppLinks.forgetAll(app); opened.clear()
        AppLinks.finder = { _, u -> yt.takeIf { u.contains("youtube.com") } }
        AppLinks.starter = { _, u, _ -> opened.add(u); true }
        tab = BrowserTab(1, app); tab.offersApps = true
    }
    @After fun tearDown() { tab.destroy(); AppLinks.forgetAll(app) }

    private fun tap(u: String, gesture: Boolean = true, redirect: Boolean = false) =
        client.shouldOverrideUrlLoading(view, FakeRequest(u, gesture = gesture, redirect = redirect)).also { ShadowLooper.idleMainLooper() }
    private fun last() = shadowOf(view).lastLoadedUrl
    private val watch = "https://www.youtube.com/watch?v=1"

    @Test fun aTappedLinkAsksAndOpensTheApp() {
        tab.load("https://news.example/")
        assertTrue(tap(watch)); assertNotNull(tab.appOffer)
        tab.appOffer!!.answer(true); ShadowLooper.idleMainLooper()
        assertEquals(listOf(watch), opened); assertNull(tab.appOffer); assertEquals("https://news.example/", last())
    }

    @Test fun stayingLoadsItHereAndItsRedirectDoesNotAskAgain() {
        tab.load("https://news.example/a")
        tap("$watch&utm_source=x"); tab.appOffer!!.answer(false)
        assertEquals(watch, last()); assertEquals("https://news.example/", shadowOf(view).lastAdditionalHttpHeaders["Referer"])
        assertFalse(tap("https://m.youtube.com/watch?v=1", redirect = true)); assertNull(tab.appOffer)
        assertTrue(opened.isEmpty())
    }

    @Test fun aTappedLinkThatRedirectsToAnAppAsks() {
        tab.load("https://search.example/")
        assertFalse(tap(watch, gesture = false, redirect = true))          // not from a tap
        assertFalse(tap("https://go.example/r")); assertTrue(tap(watch, gesture = false, redirect = true)); assertNotNull(tab.appOffer)
        tab.appOffer!!.answer(null)
        // A sign-in coming back to its own site stays here.
        AppLinks.finder = { _, u -> yt.takeIf { u.contains("open.search.example") } }
        assertFalse(tap("https://accounts.search.example/in")); assertFalse(tap("https://open.search.example/back", gesture = false, redirect = true)); assertNull(tab.appOffer)
    }

    @Test fun closingTheQuestionDoesNothing() {
        tab.load("https://news.example/"); tap(watch)
        val o = tab.appOffer!!; o.answer(null); o.answer(true)
        assertEquals("https://news.example/", last()); assertTrue(opened.isEmpty())
    }

    @Test fun scriptsLocksPreviewsAndTheSwitchNeverAsk() {
        tab.load("https://news.example/")
        assertFalse(tap(watch, gesture = false)); assertNull(tab.appOffer)
        tab.lockedHere = true; assertFalse(tap(watch)); tab.lockedHere = false
        WebPrefs.externalApps = false; assertFalse(tap(watch)); WebPrefs.externalApps = true
        tab.offersApps = false; assertFalse(tap(watch)); assertNull(tab.appOffer)
    }

    @Test fun favouritesAskToo() {
        tab.openTapped("https://youtube.com/"); ShadowLooper.idleMainLooper()
        assertNotNull(tab.appOffer); assertNull(last())
        tab.appOffer!!.answer(false); assertEquals("https://youtube.com/", last())
    }

    @Test fun rememberedAnswers() {
        tab.load("https://news.example/")
        AppLinks.remember(app, "com.yt", true); assertTrue(tap(watch)); assertNull(tab.appOffer); assertEquals(1, opened.size)
        AppLinks.remember(app, "com.yt", false); assertFalse(tap(watch)); assertNull(tab.appOffer); assertEquals(1, opened.size)
        AppLinks.choices.clear(); Peek.setField(AppLinks, "loaded", false); AppLinks.load(app)
        assertEquals(false, AppLinks.choices["com.yt"])
    }

    @Test fun anAppThatWillNotStartLeavesThePageHere() {
        AppLinks.starter = { _, _, _ -> error("gone") }
        tab.load("https://news.example/"); tap(watch); tab.appOffer!!.answer(true)
        assertEquals(watch, last())
    }

    @Test fun decisions() {
        fun d(t: Target? = yt, cur: Target? = null, choice: Boolean? = null, redirect: Boolean = false, same: Boolean = false, private: Boolean = false) =
            AppLinks.decide(t, cur, choice, redirect, same, private)
        assertEquals(Step.ASK, d()); assertEquals(Step.BROWSER, d(t = null)); assertEquals(Step.BROWSER, d(cur = yt, choice = true))
        assertEquals(Step.ASK, d(redirect = true)); assertEquals(Step.BROWSER, d(redirect = true, same = true, choice = true))
        assertEquals(Step.APP, d(choice = true)); assertEquals(Step.ASK, d(choice = true, private = true)); assertEquals(Step.BROWSER, d(choice = false, private = true))
    }

    @Test fun intentLinksKnowTheirWebPage() {
        assertEquals("https://x.example/a", intentFallback("intent://a#Intent;scheme=foo;package=no.app;S.browser_fallback_url=https%3A%2F%2Fx.example%2Fa;end"))
        assertNull(intentFallback("intent://a#Intent;scheme=foo;S.browser_fallback_url=javascript%3Aalert(1);end"))
        assertNull(intentFallback("intent://a#Intent;scheme=foo;end")); assertNull(intentFallback("https://x.example")); assertNull(intentFallback("intent:%%%"))
    }

    @Test fun names() {
        val bytes = "application/octet-stream"
        fun n(u: String, d: String? = null, m: String? = bytes) = FileNames.guess(u, d, m)
        assertEquals("InstaPrime.apk", n("https://h.example/get/123", "attachment; filename=\"InstaPrime.apk\""))
        assertEquals("InstaPrime v1.apk", n("https://h.example/get", "attachment; filename*=UTF-8''InstaPrime%20v1.apk"))
        assertEquals("ğ.apk", n("https://h.example/get", "attachment; filename=\"x.bin\"; filename*=utf-8''%C4%9F.apk"))
        assertEquals("a.apk", n("https://h.example/get", "attachment;filename=a.apk")); assertEquals("a.apk", n("https://h.example/p/a.apk?x=1"))
        assertEquals("b.apk", n("https://h.example/get.php?file=b.apk&t=1"))
        assertEquals("c.apk", n("https://s3.example/0a1b?response-content-disposition=attachment%3B%20filename%3D%22c.apk%22"))
        assertEquals("passwd", FileNames.clean("../../etc/passwd")); assertEquals("a_b.apk", FileNames.clean("a\u202eb.apk"))
        assertTrue(FileNames.clean("x".repeat(500) + ".apk").let { it.length <= 120 && it.endsWith(".apk") })
        assertEquals("évil;a.apk", FileNames.fromDisposition("attachment; filename=\"évil;a.apk\""))
        listOf("", "attachment", "filename=", "filename*=", "filename*=x''%zz", "attachment; filename=\"", ";;;=").forEach { FileNames.fromDisposition(it) }
        listOf("https://", "https://a", "mailto:x", "", "https://h/%zz?%%%").forEach { assertTrue(it, FileNames.guess(it, null, null).isNotEmpty()) }
        assertEquals(FileNames.APK, FileNames.mime("a.apk", bytes)); assertEquals(FileNames.APK, FileNames.mime("a.apk", "application/zip"))
        assertEquals("image/png", FileNames.mime("a.dat", "image/png; x=1")); assertEquals(bytes, FileNames.mime("a.bin", null))
    }

    private fun file(fill: (File) -> Unit) = File.createTempFile("download", ".x").also(fill).let { f -> java.io.FileInputStream(f).channel.use(FileNames::sniff).also { f.delete() } }
    private fun zip(f: File, vararg names: String) = ZipOutputStream(f.outputStream()).use { z -> names.forEach { z.putNextEntry(ZipEntry(it)); z.write(ByteArray(3000)); z.closeEntry() } }

    @Test fun whatAFileReallyIs() {
        assertEquals("apk", file { zip(it, "classes.dex", "res/a.png", "AndroidManifest.xml") })
        assertEquals("zip", file { zip(it, "a.txt", "deep/AndroidManifest.xml") })
        assertEquals("zip", file { it.writeBytes("PK\u0003\u0004rubbish".toByteArray()) })
        assertEquals("pdf", file { it.writeText("%PDF-1.7") })
        assertNull(file { it.writeText("hello") }); assertNull(file { })
        assertEquals("x.apk", FileNames.better("x.bin", "apk")); assertEquals("download.apk", FileNames.better("download.php", "apk")); assertEquals("x.apk", FileNames.better("x", "apk"))
        assertNull(FileNames.better("x.docx", "zip")); assertNull(FileNames.better("x.xapk", "zip")); assertNull(FileNames.better("x.odd", "zip")); assertNull(FileNames.better("x.bin", null))
    }

    @Test fun theBarOpensOnlyByATapWhenAsked() {
        for (slim in listOf(false, true)) for (fold in listOf(false, true)) for (top in listOf(false, true)) for (p in listOf(-9f, 0f))
            assertNull(scrollFold(top, p, slim, fold, tapOnly = true))
        assertEquals(true, scrollFold(false, 5f, false, true, true)); assertNull(scrollFold(false, 5f, false, false, true))
        // As before without it.
        assertEquals(false, scrollFold(true, 0f, false, true, false)); assertEquals(false, scrollFold(false, -5f, false, true, false))
        assertNull(scrollFold(false, -5f, true, true, false)); assertEquals(true, scrollFold(false, 5f, true, false, false))
    }

    @Test fun pullToRefreshWaitsForTheEngine() {
        val w = view as KeepAliveWebView
        fun touch(action: Int) { val e = android.view.MotionEvent.obtain(0, 0, action, 5f, 5f, 0); w.dispatchTouchEvent(e); e.recycle() }
        assertFalse(tab.refreshLayout.canChildScrollUp())
        touch(android.view.MotionEvent.ACTION_DOWN); assertTrue(tab.refreshLayout.canChildScrollUp())
        Peek.setField(w, "pulledPastTop", true); assertFalse(tab.refreshLayout.canChildScrollUp())
        touch(android.view.MotionEvent.ACTION_UP); touch(android.view.MotionEvent.ACTION_DOWN); assertTrue(tab.refreshLayout.canChildScrollUp())
        touch(android.view.MotionEvent.ACTION_UP)
    }
}
