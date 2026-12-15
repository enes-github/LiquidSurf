package com.example.liquidsurf.hostile

import androidx.test.core.app.ApplicationProvider
import com.example.liquidsurf.web.Extensions
import com.example.liquidsurf.web.UserScript
import com.example.liquidsurf.web.UserScripts
import com.example.liquidsurf.web.WebStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

/** Batch 4: what goes into pages, private tabs, store links, installing with pinned @require files. */
@RunWith(RobolectricTestRunner::class)
class ExtensionsLoaderTest {

    private fun script(name: String, extra: String = "", body: String = "console.log(1)") =
        "// ==UserScript==\n// @name $name\n// @match https://example.com/*\n$extra// ==/UserScript==\n$body"

    private fun us(src: String, private: Boolean = false, on: Boolean = true) =
        UserScripts.parse(src)!!.let { UserScript(UserScripts.idOf(it), it, src, enabled = on, allowPrivate = private) }

    @Test fun private_tabs_get_nothing_unless_allowed() {
        val a = us(script("A")); val b = us(script("B"), private = true)
        assertEquals(2, Extensions.programsFor(listOf(a, b), private = false).size)
        val priv = Extensions.programsFor(listOf(a, b), private = true)
        assertEquals(1, priv.size); assertTrue(priv[0].contains("\"name\":\"B\""))
        assertTrue(Extensions.programsFor(listOf(us(script("C"), on = false)), false).isEmpty())
        assertTrue(Extensions.programsFor(emptyList(), false).isEmpty())
    }

    @Test fun programs_guard_themselves() {
        val p = Extensions.programsFor(listOf(us(script("A", body = "window.x=1;"))), false).single()
        // Only web pages (never LiquidSurf's own, files or data), only HTML documents.
        assertTrue(p.contains("if(!/^https?:/.test(href))return;"))
        assertTrue(p.contains("document.contentType"))
        // LiquidSurf's channels are hidden from the script's view (passwords, highlights, its own channel).
        assertTrue(p.contains("LSGM,LSPass,LSMark){"))
        assertTrue(p.contains("undefined,undefined,undefined"))
        // The channel and JSON are taken before the page runs, so it can't intercept what scripts send.
        assertTrue(p.contains("send=ch&&ch.postMessage?Function.prototype.call.bind(ch.postMessage,ch)"))
        // The code is a function in the program, not evaluated from text.
        assertTrue(p.contains("window.x=1;")); assertFalse(p.contains("new Function")); assertFalse(p.contains("eval("))
    }

    @Test fun every_program_has_its_own_secret() {
        val list = listOf(us(script("A")), us(script("B")))
        val one = Extensions.programsFor(list, false); val two = Extensions.programsFor(list, false)
        fun k(p: String) = Regex("\"k\":\"([0-9a-f]{32})\"").find(p)!!.groupValues[1]
        assertNotEquals(k(one[0]), k(one[1])); assertNotEquals(k(one[0]), k(two[0]))
    }

    @Test fun a_script_cannot_break_out_of_its_program() {
        // A closing brace and a comment in the script stay inside its function; the item's JSON stays JSON.
        val evil = us(script("E\"},{\"id\":\"x", body = "}); alert(1); (function(){"))
        val p = Extensions.programsFor(listOf(evil), false).single()
        assertTrue(p.contains("\"name\":\"E\\\"},{\\\"id\\\":\\\"x\""))
    }

    @Test fun store_links() {
        val id = "aapbdbdomjkkjkaonfhkkikfgjllcleb"
        assertEquals(id, WebStore.idOf("https://chromewebstore.google.com/detail/google-translate/$id"))
        assertEquals(id, WebStore.idOf("https://chrome.google.com/webstore/detail/x/$id?hl=en"))
        assertNull(WebStore.idOf("http://chromewebstore.google.com/detail/x/$id"))            // https only
        assertNull(WebStore.idOf("https://chromewebstore.google.com.evil.test/detail/x/$id"))
        assertNull(WebStore.idOf("https://chrome.google.com/other/$id"))
        assertNull(WebStore.idOf("https://chromewebstore.google.com/detail/x/ZZZ"))
        assertNull(WebStore.idOf("not a url"))
        assertTrue(WebStore.packageUrl(id).startsWith("https://clients2.google.com/"))
    }

    @Test fun install_pins_requires_and_keeps_switches() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        Extensions.init(ctx)
        val src = script("Pinned", "// @require https://cdn.test/lib.js\n// @version 1\n")
        val fetched = mutableListOf<String>()
        val r = Extensions.installScript(src, "https://g.test/p.user.js") { u -> fetched += u; "LIB()" }
        shadowOf(android.os.Looper.getMainLooper()).idle()
        assertTrue(r.isSuccess)
        assertEquals(listOf("https://cdn.test/lib.js"), fetched)
        val s = Extensions.scripts.single { it.meta.name == "Pinned" }
        assertEquals(mapOf("https://cdn.test/lib.js" to "LIB()"), s.requires)
        // Turned off and allowed in private tabs, then updated: the choices stay.
        Extensions.setEnabled(s.id, false); Extensions.setAllowPrivate(s.id, true); Extensions.setOffOn(s.id, "a.com", true)
        shadowOf(android.os.Looper.getMainLooper()).idle()
        Extensions.installScript(src.replace("@version 1", "@version 2"), "https://g.test/p.user.js") { "LIB2()" }
        shadowOf(android.os.Looper.getMainLooper()).idle()
        val u = Extensions.scripts.single { it.meta.name == "Pinned" }
        assertEquals("2", u.meta.version); assertFalse(u.enabled); assertTrue(u.allowPrivate); assertEquals(setOf("a.com"), u.offSites)
        // A require that can't be fetched, or is too big: nothing installed.
        assertTrue(Extensions.installScript(script("NoLib", "// @require https://cdn.test/x.js\n"), "") { null }.isFailure)
        assertTrue(Extensions.installScript(script("Big", "// @require https://cdn.test/y.js\n"), "") { "x".repeat(UserScripts.MAX_REQUIRE + 1) }.isFailure)
        assertTrue(Extensions.scripts.none { it.meta.name == "NoLib" || it.meta.name == "Big" })
        Extensions.remove(u.id); shadowOf(android.os.Looper.getMainLooper()).idle()
        assertTrue(Extensions.scripts.none { it.meta.name == "Pinned" })
    }

    @Test fun matching_and_items() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        Extensions.init(ctx)
        Extensions.installScript(script("Here"), "") { null }
        shadowOf(android.os.Looper.getMainLooper()).idle()
        assertEquals(listOf("Here"), Extensions.matching("https://example.com/a").map { it.name })
        assertTrue(Extensions.matching("https://other.test/").isEmpty())
        assertTrue(Extensions.matching("about:blank").isEmpty())
        assertEquals("example.com", Extensions.siteOf("https://www.Example.com/x"))
        assertEquals("", Extensions.siteOf("::"))
        Extensions.scripts.toList().forEach { Extensions.remove(it.id) }
        shadowOf(android.os.Looper.getMainLooper()).idle()
    }
}
