package com.example.liquidsurf

import com.example.liquidsurf.Harness.settle
import com.example.liquidsurf.data.PasswordStore
import com.example.liquidsurf.web.BrowserTab
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** The browser's own password manager: its file import, and its save and fill offers on a real page. */
@RunWith(AndroidJUnit4::class)
class PasswordTest {
    private val context get() = Harness.context

    @Before fun clean() { PasswordStore.deleteAll(context); PasswordStore.plainHttpToo = true }
    @After fun cleanAfter() { PasswordStore.deleteAll(context); PasswordStore.plainHttpToo = false; PasswordStore.offerEverywhereAgain(context) }

    private val google = "name,url,username,password,note\r\n" +
        "example.com,https://example.com/login,ann@example.com,\"pa,ss\"\"word\",\"two\nlines\"\r\n" +
        "Shop,https://www.shop.test/,bob,hunter2,\r\n" +
        "My app,android://abc123@com.example.app/,carl,secret,\r\n" +
        "No password,https://empty.test/,dave,,\r\n"

    @Test fun aGoogleFileIsReadWithItsQuotesAndSkipsWhatItCannotUse() {
        val first = PasswordStore.importCsv(context, google)
        assertEquals("added", 2, first.added)
        assertEquals("skipped (an app, and a row without a password)", 2, first.skipped)
        val ann = PasswordStore.forHost(context, "example.com").single()
        assertEquals("pa,ss\"word", ann.password)
        assertEquals("two\nlines", ann.note)
        // www. is not part of the site, but another sub-domain is another site, as on the desktop.
        assertEquals(1, PasswordStore.forHost(context, "www.shop.test").size)
        assertTrue(PasswordStore.forHost(context, "login.example.com").isEmpty())
        assertTrue(PasswordStore.forHost(context, "other.test").isEmpty())
        // The same file again adds nothing; a changed password counts as an update.
        assertEquals(0, PasswordStore.importCsv(context, google).added)
        val changed = PasswordStore.importCsv(context, google.replace("hunter2", "hunter3"))
        assertEquals(1, changed.updated)
        assertEquals("hunter3", PasswordStore.forHost(context, "shop.test").single().password)
        // Out again in the same five columns, and back in as the same thing.
        val out = PasswordStore.exportCsv()
        assertTrue(out.startsWith("name,url,username,password,note\n"))
        PasswordStore.deleteAll(context)
        assertEquals(2, PasswordStore.importCsv(context, out).added)
    }

    @Test fun otherManagersColumnNamesAreUnderstood() {
        val bitwarden = "folder,favorite,type,name,notes,fields,reprompt,login_uri,login_username,login_password,login_totp\n" +
            ",,login,Site,,,0,https://site.test/,zed,zpass,\n"
        assertEquals(1, PasswordStore.importCsv(context, bitwarden).added)
        assertEquals("zpass", PasswordStore.forHost(context, "site.test").single().password)
    }

    @Test fun theFileIsSealedOnDisk() {
        PasswordStore.save(context, "plain.test", "https://plain.test/", "me", "very-secret-word")
        val raw = java.io.File(context.filesDir, "passwords.sealed").readBytes()
        assertTrue("nothing readable in the file", !String(raw, Charsets.ISO_8859_1).contains("very-secret-word"))
    }

    private fun js(tab: BrowserTab, code: String): String {
        val done = CountDownLatch(1)
        var answer = ""
        Harness.instrumentation.runOnMainSync { tab.webView.evaluateJavascript(code) { answer = it ?: ""; done.countDown() } }
        done.await(5, TimeUnit.SECONDS)
        return answer
    }

    private fun open(server: TestServer, path: String): BrowserTab {
        var tab: BrowserTab? = null
        Harness.instrumentation.runOnMainSync {
            tab = BrowserTab(System.nanoTime(), context)
            tab!!.webView.loadUrl(server.base + path)
        }
        settle(2500)
        return tab!!
    }

    @Test fun aSignInIsOfferedForSavingAndFilledNextTime() {
        Harness.prepare()
        com.example.liquidsurf.web.WebPrefs.savePasswords = true
        TestServer().use { server ->
            val first = open(server, "/login")
            // Nothing saved yet, so nothing to fill.
            js(first, "document.getElementById('p').dispatchEvent(new FocusEvent('focusin',{bubbles:true}));1")
            settle(300)
            assertNull(first.passwordFill)
            js(first, "document.getElementById('u').value='ann';document.getElementById('p').value='s3cret';document.getElementById('f').requestSubmit();1")
            settle(800)
            val offer = first.passwordSave
            assertNotNull("a save offer after submitting", offer)
            assertEquals("ann", offer!!.username)
            assertEquals("s3cret", offer.password)
            // Asked in the tab's own address, which is the test server's host.
            assertEquals(PasswordStore.hostOf(server.base), offer.host)
            PasswordStore.save(context, offer.host, offer.url, offer.username, offer.password)

            // The next visit fills the login by itself, with nothing tapped.
            val second = open(server, "/login")
            settle(600)
            assertEquals("\"ann\"", js(second, "document.getElementById('u').value"))
            assertEquals("\"s3cret\"", js(second, "document.getElementById('p').value"))
            // Tapping the field offers the list, which also suggests a new password.
            js(second, "document.getElementById('p').dispatchEvent(new FocusEvent('focusin',{bubbles:true}));1")
            settle(300)
            assertNotNull("the list of logins on tapping the field", second.passwordFill)
            val made = PasswordStore.generate()
            assertTrue("a strong one", made.length >= 18 && made.any { it.isDigit() } && made.any { it.isUpperCase() })
            Harness.instrumentation.runOnMainSync { second.suggestPassword(made) }
            settle(300)
            assertEquals(org.json.JSONObject.quote(made), js(second, "document.getElementById('p').value"))
        }
    }

    @Test fun aSiteNeverToSaveIsNotOffered() {
        Harness.prepare()
        com.example.liquidsurf.web.WebPrefs.savePasswords = true
        TestServer().use { server ->
            PasswordStore.never(context, PasswordStore.hostOf(server.base)!!)
            val tab = open(server, "/login")
            js(tab, "document.getElementById('u').value='ann';document.getElementById('p').value='pw';document.getElementById('f').requestSubmit();1")
            settle(800)
            assertNull(tab.passwordSave)
        }
    }

    @Test fun weakAndReusedPasswordsAreFlagged() {
        PasswordStore.importCsv(context, "url,username,password\nhttps://a.test/,x,Zq7-mK2p-wN9tRe4\nhttps://b.test/,x,Zq7-mK2p-wN9tRe4\nhttps://c.test/,x,abc\n")
        fun flag(host: String) = PasswordStore.warning(PasswordStore.forHost(context, host).single())
        assertEquals("Reused", flag("a.test"))
        assertEquals("Weak", flag("c.test"))
    }

    @Test fun nothingIsOfferedWhenTurnedOff() {
        Harness.prepare()
        com.example.liquidsurf.web.WebPrefs.savePasswords = false
        try {
            TestServer().use { server ->
                val tab = open(server, "/login")
                js(tab, "document.getElementById('u').value='ann';document.getElementById('p').value='pw';document.getElementById('f').requestSubmit();1")
                settle(800)
                assertNull(tab.passwordSave)
            }
        } finally { com.example.liquidsurf.web.WebPrefs.savePasswords = true }
    }
}
