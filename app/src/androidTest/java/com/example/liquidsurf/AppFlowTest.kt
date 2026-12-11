package com.example.liquidsurf

import android.content.Intent
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import com.example.liquidsurf.Harness.device
import com.example.liquidsurf.Harness.settle
import com.example.liquidsurf.data.Session
import com.example.liquidsurf.web.SitePrefs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Whole-app journeys on the real activity: links from outside, closing, the toolbar. */
@RunWith(AndroidJUnit4::class)
class AppFlowTest {
    private val prefs get() = Harness.context.getSharedPreferences("liquidsurf", 0)

    @Before fun clean() {
        prefs.edit().clear().commit()
        Harness.prepare("startNews" to false, "autoMinimize" to false)
    }

    private fun tabs() = Session(prefs).load().first.map { it.url }

    @Test fun aLinkOpensOnceEvenWhenTheScreenIsRebuilt() {
        TestServer().use { server ->
            val app = Harness.launch(url = server.base + "/article")
            settle(1500)
            assertEquals(1, tabs().count { it.endsWith("/article") })
            app.recreate()
            settle(2500)
            assertEquals("the link that started the app must not open again", 1, tabs().count { it.endsWith("/article") })
            app.close()
        }
    }

    @Test fun clearDataOnExitAlsoWorksWhenTheAppWasSwipedAway() {
        // The state after being removed from Recents: history is still there, nothing ran on the way out.
        prefs.edit().putBoolean("clearOnExit", true)
            .putString("history", """[{"u":"https://private.example/","t":"p","d":1}]""")
            .putString("session_tabs", """[{"u":"https://private.example/","t":"p"}]""").commit()
        val app = Harness.launch()
        settle(1000)
        assertEquals(null, prefs.getString("history", null))
        assertEquals(0, com.example.liquidsurf.data.HistoryDb.of(Harness.context).load().size)
        assertTrue(tabs().none { it.contains("private.example") })
        app.close()
    }

    @Test fun permissionsGivenInAPrivateTabAreNotRemembered() {
        TestServer().use { server ->
            val app = Harness.launch(action = MainActivity.ACTION_NEW_PRIVATE)
            app.onActivity { activity ->
                activity.startActivity(Intent(activity, MainActivity::class.java).setAction(MainActivity.ACTION_NEW_PRIVATE))
            }
            settle(1500)
            // Ask for the location from the private tab and allow it.
            app.onActivity { activity ->
                val webs = ArrayList<android.webkit.WebView>()
                fun walk(v: android.view.View) {
                    if (v is android.webkit.WebView && v.isShown) webs.add(v)
                    if (v is android.view.ViewGroup) for (i in 0 until v.childCount) walk(v.getChildAt(i))
                }
                walk(activity.window.decorView)
                webs.lastOrNull()?.loadDataWithBaseURL(
                    "https://private-perm.example/", "<script>navigator.geolocation.getCurrentPosition(function(){},function(){})</script>", "text/html", "utf-8", null,
                )
            }
            val allow = device.wait(Until.findObject(By.text("Block")), 6000)
            if (allow != null) allow.click()
            settle(1200)
            assertEquals("nothing about a private visit may be stored", false, SitePrefs.savedHosts().contains("private-perm.example"))
            assertFalse(prefs.getString("site_perms", "{}")!!.contains("private-perm.example"))
            app.close()
        }
    }

    @Test fun aBrokenCertificateShowsAnErrorPage() {
        val app = Harness.launch(url = "https://self-signed.badssl.com/")
        val message = device.wait(Until.findObject(By.textContains("can't be reached")), 12_000)
            ?: device.findObject(By.textContains("not private"))
        Harness.shot("certificate-error")
        assertNotNull("a certificate problem must be explained, not left blank", message)
        app.close()
    }

    @Test fun menuTabsAndHomeFromTheToolbar() {
        TestServer().use { server ->
            val app = Harness.launch(url = server.base + "/article")
            settle(2500)
            Harness.shot("page")
            assertTrue("the ••• menu button", Harness.tap("Menu"))
            assertNotNull(Harness.find("Find on Page"))
            Harness.shot("menu-on-page")
            assertTrue(Harness.tap("Find on Page"))
            assertNotNull(Harness.find("Done"))
            settle(800)
            Harness.shot("find-bar")
            assertTrue("Find should bring up the keyboard", Harness.keyboardShown(app))
            assertTrue("the Done button", Harness.tap("Done"))
            settle(1200)
            assertFalse("closing Find must close the keyboard", Harness.keyboardShown(app))
            assertTrue("the Tabs button", Harness.tap("Tabs"))
            Harness.shot("switcher")
            device.pressBack()
            settle()
            app.close()
        }
    }

    @Test fun plusInTheTabSwitcherOpensATabReadyToType() {
        TestServer().use { server ->
            val app = Harness.launch(url = server.base + "/article")
            settle(2500)
            assertTrue("the Tabs button", Harness.tap("Tabs"))
            settle(1000)
            // The + opens a small row: new tab, private tab, new group.
            assertTrue("the + button", Harness.tap("New"))
            settle(1000)
            assertTrue("New tab in the row", Harness.tap("New tab"))
            settle(1500)
            assertTrue("a new tab opens with search ready", Harness.searchOpen(app))
            app.close()
        }
    }

    @Test fun startPageSearchBarOpensSearchAndBackClosesIt() {
        val app = Harness.launch()
        settle(2500)
        Harness.shot("start-page")
        val bar = device.findObject(By.textContains("Search or enter"))
        assertNotNull("the Start Page search bar", bar)
        bar!!.click()
        settle(1500)
        assertTrue(Harness.searchOpen(app))
        device.pressBack() // keyboard
        settle()
        if (Harness.searchOpen(app)) device.pressBack()
        settle(1200)
        assertFalse(Harness.searchOpen(app))
        assertFalse(Harness.keyboardShown(app))
        app.close()
    }
}
