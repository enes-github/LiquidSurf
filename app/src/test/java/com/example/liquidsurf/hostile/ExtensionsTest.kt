package com.example.liquidsurf.hostile

import com.example.liquidsurf.web.ChromeExtensions
import com.example.liquidsurf.web.ExtPatterns
import com.example.liquidsurf.web.RunAt
import com.example.liquidsurf.web.UserScript
import com.example.liquidsurf.web.UserScripts
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Batch 4: user script metadata, where scripts run, @connect, Chrome extension packages and manifests. */
@RunWith(RobolectricTestRunner::class)
class ExtensionsTest {

    private val script = """
        // ==UserScript==
        // @name         YouTube Tweaks
        // @namespace    https://example.org/alice
        // @version      2.0.1
        // @description  Hides Shorts
        // @author       alice
        // @match        https://www.youtube.com/*
        // @match        *://m.youtube.com/watch*
        // @include      /^https://music\.youtube\.com/.*${'$'}/
        // @exclude      https://www.youtube.com/embed/*
        // @exclude-match https://www.youtube.com/live_chat*
        // @run-at       document-start
        // @noframes
        // @grant        GM_getValue
        // @grant        GM_setValue GM_addStyle
        // @grant        GM_registerMenuCommand
        // @connect      api.sponsor.example
        // @require      https://cdn.example/lib.js
        // @require      file:///sdcard/evil.js
        // @updateURL    https://greasyfork.example/scripts/1.meta.js
        // @downloadURL  javascript:alert(1)
        // ==/UserScript==
        console.log('hi');
    """.trimIndent()

    @Test fun metadata_is_read() {
        val m = UserScripts.parse(script)!!
        assertEquals("YouTube Tweaks", m.name); assertEquals("2.0.1", m.version); assertEquals("alice", m.author)
        assertEquals(2, m.matches.size); assertEquals(1, m.includes.size); assertEquals(1, m.excludes.size); assertEquals(1, m.excludeMatches.size)
        assertEquals(RunAt.START, m.runAt); assertTrue(m.noframes)
        assertEquals(listOf("GM_getValue", "GM_setValue", "GM_addStyle", "GM_registerMenuCommand"), m.grants)
        assertEquals(listOf("GM_registerMenuCommand"), m.unsupportedGrants)
        assertEquals(listOf("api.sponsor.example"), m.connects)
        assertEquals(listOf("https://cdn.example/lib.js"), m.requires)            // a file: require is never fetched
        assertEquals("https://greasyfork.example/scripts/1.meta.js", m.updateURL)
        assertEquals("", m.downloadURL)                                         // nor a javascript: download address
    }

    @Test fun bad_metadata_is_refused() {
        assertNull(UserScripts.parse("console.log(1)"))
        assertNull(UserScripts.parse("// ==UserScript==\n// @version 1\n// ==/UserScript=="))       // no name
        assertNull(UserScripts.parse("// ==UserScript==\n// @name x\n"))                            // never closed
        assertNull(UserScripts.parse("// ==UserScript==\n// @name x\n// ==/UserScript==" + "x".repeat(UserScripts.MAX_SCRIPT)))
        assertEquals(RunAt.END, UserScripts.parse("// ==UserScript==\n// @name x\n// @run-at sometime\n// ==/UserScript==")!!.runAt)
        assertEquals(RunAt.IDLE, UserScripts.parse("// ==UserScript==\n// @name x\n// @run-at document-idle\n// ==/UserScript==")!!.runAt)
        assertEquals(120, UserScripts.parse("// ==UserScript==\n// @name ${"n".repeat(500)}\n// ==/UserScript==")!!.name.length)
    }

    @Test fun chrome_match_patterns() {
        fun m(p: String, u: String) = ExtPatterns.test(ExtPatterns.matchRegex(p), u)
        assertTrue(m("https://www.youtube.com/*", "https://www.youtube.com/watch?v=1"))
        assertFalse(m("https://www.youtube.com/*", "http://www.youtube.com/"))
        assertTrue(m("*://*.example.com/*", "http://a.b.example.com/x"))
        assertTrue(m("*://*.example.com/*", "https://example.com/"))
        assertFalse(m("*://*.example.com/*", "https://notexample.com/"))
        assertFalse(m("*://*.example.com/*", "https://example.com.evil.test/"))
        assertTrue(m("<all_urls>", "https://anything.test/a"))
        assertFalse(m("<all_urls>", "file:///sdcard/a.html"))
        assertTrue(m("https://example.com/a*b", "https://example.com/aXYZb"))
        assertFalse(m("https://example.com/a*b", "https://example.com/aXYZb/c"))
        assertTrue(m("https://example.com/a.b", "https://example.com/a.b"))
        assertFalse(m("https://example.com/a.b", "https://example.com/aXb"))                     // a dot is a dot
        assertTrue(m("https://example.com/*", "https://example.com:8080/x"))                     // any port
        for (bad in listOf("", "example.com/*", "https://*foo.com/*", "https://exa*mple.com/*", "chrome://settings/*", "https://"))
            assertFalse(bad, m(bad, "https://example.com/"))
        assertNull(ExtPatterns.matchRegex("chrome-extension://abc/*"))
    }

    @Test fun include_globs_and_regexes() {
        fun i(p: String, u: String) = ExtPatterns.test(ExtPatterns.includeRegex(p), u)
        assertTrue(i("*", "https://x.test/"))
        assertTrue(i("https://*.example.com/*", "https://a.example.com/b"))
        assertTrue(i("http*://example.com/*", "https://example.com/x"))
        assertFalse(i("https://example.com/*", "https://example.com.evil.test/"))
        assertTrue(i("/^https://music\\.youtube\\.com/.*$/", "https://music.youtube.com/watch"))
        assertFalse(i("/^https://music\\.youtube\\.com/.*$/", "https://music.youtube.com.evil/x"))
        assertTrue(i("/EXAMPLE/i", "https://example.com/"))
        assertNull(ExtPatterns.includeRegex("/([unclosed/"))                                    // a broken regex matches nothing
        assertTrue(i("https://www.google.tld/*", "https://www.google.com.tr/search"))
        assertFalse(i("https://example.com/?", "https://example.com/a"))                         // ? is literal
    }

    @Test fun where_a_script_runs() {
        val s = UserScript("id", UserScripts.parse(script)!!, script)
        assertTrue(UserScripts.runsHere(s, "https://www.youtube.com/watch?v=1", private = false))
        assertTrue(UserScripts.runsHere(s, "https://music.youtube.com/watch?v=2", private = false))
        assertFalse(UserScripts.runsHere(s, "https://www.youtube.com/embed/xyz", private = false))     // @exclude
        assertFalse(UserScripts.runsHere(s, "https://www.youtube.com/live_chat?v=1", private = false)) // @exclude-match
        assertFalse(UserScripts.runsHere(s, "https://example.com/", private = false))
        assertFalse(UserScripts.runsHere(s, "https://www.youtube.com/", private = false, topFrame = false))   // @noframes
        assertFalse(UserScripts.runsHere(s, "https://www.youtube.com/", private = true))               // private: off by default
        assertTrue(UserScripts.runsHere(s.copy(allowPrivate = true), "https://www.youtube.com/", private = true))
        assertFalse(UserScripts.runsHere(s.copy(enabled = false), "https://www.youtube.com/", false))
        assertFalse(UserScripts.runsHere(s.copy(offSites = setOf("youtube.com")), "https://www.youtube.com/x", false))
        // Never LiquidSurf's own pages, files or scripts, whatever the script says.
        val all = UserScript("a", UserScripts.parse("// ==UserScript==\n// @name all\n// @include *\n// ==/UserScript==")!!, "")
        for (u in listOf("about:blank", "", "file:///sdcard/a.html", "data:text/html,x", "javascript:alert(1)", "content://x", "chrome://settings"))
            assertFalse(u, UserScripts.runsHere(all, u, false))
        assertTrue(UserScripts.runsHere(all, "https://any.test/", false))
        // No @match and no @include: every web page (as Greasemonkey).
        val none = UserScript("n", UserScripts.parse("// ==UserScript==\n// @name n\n// ==/UserScript==")!!, "")
        assertTrue(UserScripts.runsHere(none, "https://any.test/", false))
    }

    @Test fun connect_is_enforced() {
        val c = listOf("api.sponsor.example", "self", "localhost")
        assertTrue(ExtPatterns.connectAllowed(c, "api.sponsor.example", "youtube.com"))
        assertTrue(ExtPatterns.connectAllowed(c, "v2.api.sponsor.example", "youtube.com"))
        assertFalse(ExtPatterns.connectAllowed(c, "sponsor.example", "youtube.com"))
        assertFalse(ExtPatterns.connectAllowed(c, "api.sponsor.example.evil.test", "youtube.com"))
        assertTrue(ExtPatterns.connectAllowed(c, "youtube.com", "youtube.com"))                 // self
        assertTrue(ExtPatterns.connectAllowed(c, "i.youtube.com", "youtube.com"))
        assertFalse(ExtPatterns.connectAllowed(c, "google.com", "youtube.com"))
        assertTrue(ExtPatterns.connectAllowed(c, "localhost", null))
        assertFalse(ExtPatterns.connectAllowed(listOf("example.com"), "localhost", null))
        assertFalse(ExtPatterns.connectAllowed(emptyList(), "example.com", "example.com"))     // none declared: nothing
        assertTrue(ExtPatterns.connectAllowed(listOf("*"), "anything.test", null))
        assertFalse(ExtPatterns.connectAllowed(listOf("self"), "x.test", null))
        assertFalse(ExtPatterns.connectAllowed(c, "", "youtube.com"))
    }

    @Test fun script_urls_versions_ids() {
        assertTrue(UserScripts.isScriptUrl("https://greasyfork.org/scripts/1-x/code/x.user.js"))
        assertTrue(UserScripts.isScriptUrl("https://raw.githubusercontent.com/a/b/main/s.user.js?raw=1"))
        assertFalse(UserScripts.isScriptUrl("https://example.com/s.js"))
        assertFalse(UserScripts.isScriptUrl("file:///sdcard/s.user.js"))
        assertTrue(UserScripts.newer("1.9", "1.10")); assertTrue(UserScripts.newer("2.0", "2.0.1")); assertTrue(UserScripts.newer("", "0.1"))
        assertFalse(UserScripts.newer("1.10", "1.9")); assertFalse(UserScripts.newer("2.0", "2.0"))
        val m = UserScripts.parse(script)!!
        assertEquals(UserScripts.idOf(m), UserScripts.idOf(m.copy(version = "9")))   // an update replaces itself
        val s = UserScript(UserScripts.idOf(m), m, script, mapOf("https://cdn.example/lib.js" to "x()"), "https://g/x.user.js", true, setOf("a.com"), true, 5, 6)
        assertEquals(s, UserScripts.fromJson(UserScripts.toJson(s)))
        assertNull(UserScripts.fromJson(JSONObject().put("source", "nonsense")))
    }

    // ---- Chrome extensions ----

    private fun zip(files: Map<String, String>): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        java.util.zip.ZipOutputStream(out).use { z -> files.forEach { (k, v) -> z.putNextEntry(java.util.zip.ZipEntry(k)); z.write(v.toByteArray()); z.closeEntry() } }
        return out.toByteArray()
    }

    @Test fun packages_crx_and_zip() {
        val z = zip(mapOf("manifest.json" to "{}", "a/b.js" to "x"))
        assertEquals(z.toList(), ChromeExtensions.zipOf(z)!!.toList())
        fun le(n: Int) = byteArrayOf(n.toByte(), (n shr 8).toByte(), (n shr 16).toByte(), (n shr 24).toByte())
        val crx3 = "Cr24".toByteArray() + le(3) + le(5) + ByteArray(5) + z
        assertEquals(setOf("manifest.json", "a/b.js"), ChromeExtensions.unzip(ChromeExtensions.zipOf(crx3)!!)!!.keys)
        val crx2 = "Cr24".toByteArray() + le(2) + le(4) + le(3) + ByteArray(7) + z
        assertNotNull(ChromeExtensions.unzip(ChromeExtensions.zipOf(crx2)!!))
        assertNull(ChromeExtensions.zipOf("Cr24".toByteArray() + le(9) + le(0) + le(0)))
        assertNull(ChromeExtensions.zipOf("Cr24".toByteArray() + le(3) + le(999999) + ByteArray(4)))
        assertNull(ChromeExtensions.zipOf(byteArrayOf(1, 2)))
        assertNull(ChromeExtensions.unzip(zip(mapOf("../../evil.js" to "x"))))                     // no climbing out
        assertNull(ChromeExtensions.unzip("not a zip".toByteArray())?.takeIf { it.isNotEmpty() })
    }

    @Test fun manifests_accepted_with_limits_or_refused() {
        val ok = JSONObject("""{"manifest_version":3,"name":"G","version":"1","permissions":["storage"],
            "content_scripts":[{"matches":["https://*/*"],"js":["c.js"],"css":["c.css"],"run_at":"document_start","all_frames":true}],
            "web_accessible_resources":[{"resources":["img/*.png"],"matches":["<all_urls>"]}],"action":{"default_popup":"p.html"}}""")
        val a = ChromeExtensions.assess(ok)
        assertFalse(a.refuse)
        assertTrue(a.works.contains("Page scripts and styles on matching sites"))
        assertTrue(a.works.contains("Its saved settings"))
        assertTrue(a.broken.contains("Toolbar popup"))
        val cs = ChromeExtensions.contentScripts(ok, setOf("c.js", "c.css"))
        assertEquals(RunAt.START, cs.single().runAt); assertTrue(cs.single().allFrames)
        assertTrue(cs.single().rules.runsOn("https://x.test/")); assertFalse(cs.single().rules.runsOn("http://x.test/"))
        assertTrue(ChromeExtensions.contentScripts(ok, setOf("c.css")).single().js.isEmpty())    // a missing file is left out
        assertTrue(ChromeExtensions.webAccessible("img/logo.png", ChromeExtensions.webResources(ok)))
        assertFalse(ChromeExtensions.webAccessible("c.js", ChromeExtensions.webResources(ok)))
        assertFalse(ChromeExtensions.webAccessible("img/../c.js", ChromeExtensions.webResources(ok)))

        val worker = JSONObject("""{"manifest_version":3,"name":"T","version":"1","permissions":["tabs","webRequest"],"background":{"service_worker":"sw.js"},"action":{}}""")
        val r = ChromeExtensions.assess(worker)
        assertTrue(r.refuse); assertEquals("This extension needs features LiquidSurf can't offer", r.reason)
        assertTrue(r.broken.containsAll(listOf("A background script", "tabs", "webRequest", "Toolbar popup")))
        assertTrue(ChromeExtensions.assess(JSONObject("""{"manifest_version":1}""")).refuse)
        assertTrue(ChromeExtensions.assess(JSONObject("""{"manifest_version":2,"content_scripts":[{"matches":[],"js":["a.js"]}]}""")).refuse)
        val mv2 = JSONObject("""{"manifest_version":2,"content_scripts":[{"matches":["<all_urls>"],"js":["a.js"]}],"web_accessible_resources":["*.css"],"background":{"scripts":["b.js"]}}""")
        assertFalse(ChromeExtensions.assess(mv2).refuse)
        assertTrue(ChromeExtensions.assess(mv2).broken.contains("A background script"))
        assertEquals(RunAt.IDLE, ChromeExtensions.contentScripts(mv2, setOf("a.js")).single().runAt)   // Chrome's default
        assertEquals(listOf("*.css"), ChromeExtensions.webResources(mv2))
    }

    @Test fun locale_messages() {
        val msgs = ChromeExtensions.messages("""{"appName":{"message":"Grammar Helper"},"x":{}}""")
        assertEquals("Grammar Helper", ChromeExtensions.localized("__MSG_appName__", msgs))
        assertEquals("__MSG_missing__", ChromeExtensions.localized("__MSG_missing__", msgs))
        assertEquals("Plain", ChromeExtensions.localized("Plain", msgs))
        assertTrue(ChromeExtensions.messages("junk").isEmpty())
    }
}

class RequireIntegrityTest {
    @org.junit.Test fun hashes_are_checked() {
        val body = "alert(1)"
        val d = java.security.MessageDigest.getInstance("SHA-384").digest(body.toByteArray())
        val b64 = java.util.Base64.getEncoder().encodeToString(d)
        val hex = d.joinToString("") { "%02x".format(it) }
        org.junit.Assert.assertTrue(UserScripts.integrityOk("https://cdn/x.js", body))
        org.junit.Assert.assertTrue(UserScripts.integrityOk("https://cdn/x.js#sha384=$b64", body))
        org.junit.Assert.assertTrue(UserScripts.integrityOk("https://cdn/x.js#sha384-$b64", body))
        org.junit.Assert.assertTrue(UserScripts.integrityOk("https://cdn/x.js#sha384=$hex", body))
        org.junit.Assert.assertTrue(UserScripts.integrityOk("https://cdn/x.js#md5=abc,sha384=$b64", body))
        org.junit.Assert.assertFalse(UserScripts.integrityOk("https://cdn/x.js#sha384=$b64", "alert(2)"))   // tampered
        org.junit.Assert.assertFalse(UserScripts.integrityOk("https://cdn/x.js#sha256=AAAA", body))
        org.junit.Assert.assertTrue(UserScripts.integrityOk("https://cdn/x.js#top", body))                    // not a hash
    }
}
