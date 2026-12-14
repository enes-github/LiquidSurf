package com.example.liquidsurf.hostile

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.liquidsurf.data.PasswordStore
import com.example.liquidsurf.data.SavedLogin
import com.example.liquidsurf.ui.MASKED_PASSWORD
import com.example.liquidsurf.ui.PasswordDropdown
import com.example.liquidsurf.ui.fieldInWindow
import com.example.liquidsurf.ui.glass.rememberGlassBackdrop
import com.example.liquidsurf.ui.placeDropdown
import com.example.liquidsurf.web.FieldRect
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private fun login(user: String, saved: Long, used: Long, host: String = "bank.example") =
    SavedLogin("id-$user", host, "https://$host/", host, user, "secret-$user", "", saved, used)

/** Which login comes first, where the list goes, and what the page may report. */
class PasswordDropdownLogicTest {
    @Test fun lastUsedFirstThenNewestSaved() {
        val a = login("a", saved = 10, used = 0); val b = login("b", saved = 30, used = 0)
        val c = login("c", saved = 5, used = 500); val d = login("d", saved = 1, used = 900)
        assertEquals(listOf("d", "c", "b", "a"), PasswordStore.ordered(listOf(a, b, c, d)).map { it.username })
        assertEquals(emptyList<SavedLogin>(), PasswordStore.ordered(emptyList()))
        // Using one moves it to the top.
        val usedNow = a.copy(used = 1000)
        assertEquals("a", PasswordStore.ordered(listOf(usedNow, b, c, d)).first().username)
    }

    @Test fun fieldBoxInWindowPixels() {
        val r = FieldRect(x = 10f, y = 100f, w = 200f, h = 40f, d = 2.75f)
        val box = fieldInWindow(r, webLeft = 0f, webTop = 0f, fallbackDensity = 3f)
        assertEquals(Rect(27.5f, 275f, 577.5f, 385f), box)
        // The WebView sits lower on the screen (e.g. below a status bar inset).
        assertEquals(Rect(27.5f, 375f, 577.5f, 485f), fieldInWindow(r, 0f, 100f, 3f))
        // No usable ratio from the page: the screen density.
        assertEquals(Rect(30f, 300f, 630f, 420f), fieldInWindow(r.copy(d = 0f), 0f, 0f, 3f))
        assertEquals(Rect(30f, 300f, 630f, 420f), fieldInWindow(r.copy(d = Float.NaN), 0f, 0f, 3f))
    }

    @Test fun pinchZoomedBoxIsAlreadyScaledByThePage() {
        // The page multiplies by the visual viewport's scale before sending: a zoomed field is simply bigger.
        val zoomed = FieldRect(x = 20f, y = 40f, w = 400f, h = 80f, d = 2f)
        assertEquals(800f, fieldInWindow(zoomed, 0f, 0f, 2f).width)
    }

    private fun place(field: Rect, menu: Float = 300f) = placeDropdown(field, menu, screenWidth = 1080f, topLimit = 100f,
        bottomLimit = 2000f, minWidth = 600f, margin = 30f, gap = 15f)

    @Test fun opensUnderTheField() {
        val p = place(Rect(100f, 500f, 900f, 600f))!!
        assertFalse(p.above); assertEquals(615f, p.y); assertEquals(100f, p.x); assertEquals(800f, p.width)
    }

    @Test fun opensAboveNearTheKeyboard() {
        val p = place(Rect(100f, 1800f, 900f, 1900f))!!
        assertTrue(p.above); assertEquals(1800f - 15f - 300f, p.y)
    }

    @Test fun neitherFitsTakesTheBiggerSideAndStaysOnScreen() {
        val p = place(Rect(100f, 300f, 900f, 400f), menu = 1900f)!!
        assertTrue(p.y >= 100f); assertTrue(p.y + 1900f <= 2000f || p.y == 100f)
        val q = place(Rect(100f, 1700f, 900f, 1800f), menu = 1900f)!!
        assertTrue(q.y >= 100f)
    }

    @Test fun narrowFieldGetsTheMinimumWidthAndStaysInside() {
        val p = place(Rect(1000f, 500f, 1060f, 560f))!!
        assertEquals(600f, p.width); assertEquals(1080f - 30f - 600f, p.x)
        val wide = place(Rect(-200f, 500f, 2000f, 560f))!!
        assertEquals(1020f, wide.width); assertEquals(30f, wide.x)
    }

    @Test fun offScreenFieldGetsNoList() {
        assertNull(place(Rect(100f, -300f, 900f, 50f)))
        assertNull(place(Rect(100f, 2100f, 900f, 2200f)))
        assertNull(place(Rect(1200f, 500f, 1300f, 600f)))
        assertNull(place(Rect(-300f, 500f, -10f, 600f)))
    }

    @Test fun rowsFollowWhatIsTyped() {
        val all = PasswordStore.ordered(listOf(login("tomsmith", 5, 900), login("secondaccount", 9, 0), login("Tom.Jones", 1, 0)))
        assertEquals(listOf("tomsmith", "secondaccount", "Tom.Jones"), com.example.liquidsurf.ui.dropdownRows(all, "", false)!!.logins.map { it.username })
        val onName = com.example.liquidsurf.ui.dropdownRows(all, "", false)!!
        assertFalse(onName.manage || onName.suggest)
        val signIn = com.example.liquidsurf.ui.dropdownRows(all, "", true, signUp = false)!!
        assertTrue(signIn.manage); assertFalse(signIn.suggest)            // never on a login form
        val signUp = com.example.liquidsurf.ui.dropdownRows(all, "", true, signUp = true)!!
        assertTrue(signUp.manage && signUp.suggest)
        assertFalse(com.example.liquidsurf.ui.dropdownRows(all, "", false, signUp = true)!!.suggest)   // not on the user-name field
        assertEquals(listOf("tomsmith", "Tom.Jones"), com.example.liquidsurf.ui.dropdownRows(all, " TOM ", false)!!.logins.map { it.username })
        // Starting with the text comes before only containing it.
        assertEquals(listOf("secondaccount", "tomsmith"), com.example.liquidsurf.ui.dropdownRows(all, "s", false)!!.logins.map { it.username }.take(2).let { listOf(it[0], it[1]) }.sortedBy { if (it.startsWith("s")) 0 else 1 })
        assertEquals("secondaccount", com.example.liquidsurf.ui.dropdownRows(all, "s", false)!!.logins.first().username)
        assertNull(com.example.liquidsurf.ui.dropdownRows(all, "zzz", false))
        assertEquals(emptyList<SavedLogin>(), com.example.liquidsurf.ui.dropdownRows(all, "zzz", true)!!.logins)
        assertNull(com.example.liquidsurf.ui.dropdownRows(emptyList(), "", true))
    }

    @Test fun pageReportedBoxesAreChecked() {
        assertNotNull(FieldRect.of(JSONObject("""{"x":1,"y":2,"w":3,"h":4,"d":2.5}""")))
        assertNull(FieldRect.of(null))
        assertNull(FieldRect.of(JSONObject("""{"x":1,"y":2,"w":0,"h":4,"d":2}""")))
        assertNull(FieldRect.of(JSONObject("""{"x":1,"y":2,"w":3,"h":-4,"d":2}""")))
        assertNull(FieldRect.of(JSONObject("""{"x":"a","y":2,"w":3,"h":4,"d":2}""")))
        assertNull(FieldRect.of(JSONObject("""{"x":1e12,"y":2,"w":3,"h":4,"d":2}""")))
        assertNull(FieldRect.of(JSONObject("""{"y":2,"w":3,"h":4,"d":2}""")))
    }
}

/** The list itself: order, masking, taps. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PasswordDropdownScreenTest : ScreenTestBase() {
    private val field = FieldRect(x = 20f, y = 200f, w = 300f, h = 40f, d = 2.625f)

    private fun showList(logins: List<SavedLogin>?, f: FieldRect? = field, onPick: (SavedLogin) -> Unit = {}, onSuggest: () -> Unit = {}, onManage: () -> Unit = {},
                         typed: String = "", onPassword: Boolean = true, signUp: Boolean = true) =
        show { PasswordDropdown(logins, f, { Offset.Zero }, rememberGlassBackdrop(), onPick, onSuggest, onManage, typed, onPassword, signUp) }

    @Test fun rowsInOrderWithMaskedPasswords() {
        val list = PasswordStore.ordered(listOf(login("old@x.com", 10, 0), login("recent@x.com", 5, 900), login("new@x.com", 50, 0)))
        showList(list)
        rule.waitForIdle()
        rule.onNodeWithTag("passwordDropdown", useUnmergedTree = true).assertIsDisplayed()
        val names = listOf("recent@x.com", "new@x.com", "old@x.com")
        val tops = names.map { rule.onNodeWithText(it, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.top }
        assertEquals(tops.sorted(), tops)
        assertEquals(3, rule.onAllNodesWithText(MASKED_PASSWORD, useUnmergedTree = true).fetchSemanticsNodes().size)
        list.forEach { assertFalse(exists(it.password)) }
    }

    @Test fun tapFillsTheLogin() {
        var picked: SavedLogin? = null
        showList(listOf(login("bob", 1, 0)), onPick = { picked = it })
        rule.waitForIdle()
        rule.onNodeWithText("bob", useUnmergedTree = true).performClick()
        assertEquals("bob", picked?.username)
    }

    @Test fun manageAndSuggestRows() {
        var managed = false; var suggested = false
        showList(listOf(login("bob", 1, 0)), onSuggest = { suggested = true }, onManage = { managed = true })
        rule.waitForIdle()
        rule.onNodeWithText("Manage Passwords", useUnmergedTree = true).performClick()
        rule.onNodeWithText("Suggest a Strong Password", useUnmergedTree = true).performClick()
        assertTrue(managed); assertTrue(suggested)
    }

    @Test fun nothingWithoutLoginsOrField() {
        var logins by mutableStateOf<List<SavedLogin>?>(null)
        var f by mutableStateOf<FieldRect?>(field)
        show { PasswordDropdown(logins, f, { Offset.Zero }, rememberGlassBackdrop(), {}, {}, {}, "", true) }
        rule.waitForIdle()
        assertTrue(rule.onAllNodesWithText("Manage Passwords", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
        logins = listOf(login("bob", 1, 0)); f = null
        rule.waitForIdle()
        assertTrue(rule.onAllNodesWithText("Manage Passwords", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
        f = field
        rule.waitForIdle()
        assertTrue(exists("Manage Passwords"))
        // Closing: it fades out, then is gone.
        logins = null
        rule.mainClock.advanceTimeBy(1000)
        rule.waitForIdle()
        assertTrue(rule.onAllNodesWithText("bob", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
    }

    @Test fun typingFiltersTheRows() {
        var typed by mutableStateOf("")
        var onPassword by mutableStateOf(false)
        val list = listOf(login("tomsmith", 5, 900), login("secondaccount", 9, 0))
        show { PasswordDropdown(list, field, { Offset.Zero }, rememberGlassBackdrop(), {}, {}, {}, typed, onPassword) }
        rule.waitForIdle()
        assertTrue(exists("tomsmith") && exists("secondaccount"))
        assertFalse(exists("Manage Passwords"))            // the user-name field: logins only
        typed = "SECOND"
        rule.mainClock.advanceTimeBy(600); rule.waitForIdle()
        assertTrue(exists("secondaccount")); assertFalse(exists("tomsmith"))
        typed = "nobody"
        rule.mainClock.advanceTimeBy(600); rule.waitForIdle()
        assertFalse(exists("secondaccount")); assertFalse(exists("Manage Passwords"))   // nothing fits: no list
        onPassword = true
        rule.mainClock.advanceTimeBy(600); rule.waitForIdle()
        assertTrue(exists("Manage Passwords")); assertFalse(exists("tomsmith"))         // the password field: the tools stay
    }

    @Test fun aTapOnThePageClosesTheListAndReachesThePage() {
        PasswordStore.save(context, "bank.example", "https://bank.example/", "bob", "pw")
        val tab = model.newTab(url = "https://bank.example/login")
        tab.passwords.onMessage("""{"t":"focus","r":{"x":10,"y":100,"w":300,"h":40,"d":2.625},"v":"","p":false}""", android.net.Uri.parse("https://bank.example"), true) {}
        assertNotNull(tab.passwordFill)
        val down = android.view.MotionEvent.obtain(0, 0, android.view.MotionEvent.ACTION_DOWN, 50f, 400f, 0)
        tab.webView.dispatchTouchEvent(down)
        assertNull(tab.passwordFill); assertNull(tab.passwordField)
        // The page then says the password field got the focus: its list comes back, with the tools.
        tab.passwords.onMessage("""{"t":"focus","r":{"x":10,"y":160,"w":300,"h":40,"d":2.625},"v":"bob","p":true}""", android.net.Uri.parse("https://bank.example"), true) {}
        assertNotNull(tab.passwordFill); assertTrue(tab.passwordFocusIsPassword); assertEquals("bob", tab.passwordTyped)
        tab.closePasswordList()
        assertNull(tab.passwordFill)
    }

    @Test fun noSuggestionOnALoginForm() {
        showList(listOf(login("bob", 1, 0)), signUp = false)
        rule.waitForIdle()
        assertTrue(exists("Manage Passwords")); assertFalse(exists("Suggest a Strong Password"))
    }

    @Test fun compactRows() {
        showList(listOf(login("bob", 1, 0), login("amy", 2, 0)))
        rule.waitForIdle()
        val h = rule.onNodeWithTag("passwordDropdown", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.height
        val density = context.resources.displayMetrics.density
        // Two logins, Suggest and Manage: 2 × 46 + 2 × 36 + 8 dp of padding.
        assertEquals((2 * 46 + 2 * 36 + 8) * density, h, 3f)
    }

    @Test fun pageTellsWhetherTheFormMakesAnAccount() {
        PasswordStore.save(context, "bank.example", "https://bank.example/", "bob", "pw")
        val tab = model.newTab(url = "https://bank.example/join")
        tab.passwords.onMessage("""{"t":"focus","r":{"x":1,"y":1,"w":100,"h":20,"d":2},"v":"","p":true,"s":true}""", android.net.Uri.parse("https://bank.example"), true) {}
        assertTrue(tab.passwordFormIsSignUp)
        tab.passwords.onMessage("""{"t":"focus","r":{"x":1,"y":1,"w":100,"h":20,"d":2},"v":"","p":true}""", android.net.Uri.parse("https://bank.example"), true) {}
        assertFalse(tab.passwordFormIsSignUp)
    }

    @Test fun turkishLabels() {
        show(lang = "tr") { PasswordDropdown(listOf(login("bob", 1, 0)), field, { Offset.Zero }, rememberGlassBackdrop(), {}, {}, {}, "", true) }
        rule.waitForIdle()
        assertTrue(exists("Parolaları Yönet"))
    }

    @Test fun pageFocusMessageOpensTheListThroughTheTab() {
        PasswordStore.save(context, "bank.example", "https://bank.example/", "bob", "pw")
        val tab = model.newTab(url = "https://bank.example/login")
        tab.passwords.onMessage("""{"t":"focus","r":{"x":10,"y":100,"w":300,"h":40,"d":2.625}}""", android.net.Uri.parse("https://bank.example"), true) {}
        assertEquals(1, tab.passwordFill!!.size); assertNotNull(tab.passwordField)
        tab.passwords.onMessage("""{"t":"move","r":{"x":10,"y":60,"w":300,"h":40,"d":2.625}}""", android.net.Uri.parse("https://bank.example"), true) {}
        assertEquals(60f, tab.passwordField!!.y)
        // A frame or another origin can't move or open it.
        tab.passwords.onMessage("""{"t":"move","r":{"x":0,"y":0,"w":1,"h":1,"d":1}}""", android.net.Uri.parse("https://ads.example"), true) {}
        tab.passwords.onMessage("""{"t":"move","r":{"x":0,"y":0,"w":1,"h":1,"d":1}}""", android.net.Uri.parse("https://bank.example"), false) {}
        assertEquals(60f, tab.passwordField!!.y)
        tab.passwords.onMessage("""{"t":"blur"}""", android.net.Uri.parse("https://bank.example"), true) {}
        assertNull(tab.passwordFill); assertNull(tab.passwordField)
    }

    @Test fun browserScreenShowsTheListForAFocusedField() {
        PasswordStore.save(context, "bank.example", "https://bank.example/", "bob", "pw")
        val tab = model.newTab(url = "https://bank.example/login")
        store.settings.updateOnboarded(true)          // the first-run tour would cover everything
        show { com.example.liquidsurf.ui.BrowserScreen(model) }
        rule.waitForIdle()
        rule.runOnIdle {
            tab.passwords.onMessage("""{"t":"focus","r":{"x":10,"y":100,"w":300,"h":40,"d":2.625}}""", android.net.Uri.parse("https://bank.example"), true) {}
        }
        rule.waitForIdle()
        assertTrue(exists("bob"))
        rule.onNodeWithText("bob", useUnmergedTree = true).performClick()
        rule.waitForIdle()
        assertNull(tab.passwordFill)
    }
}
