package com.example.liquidsurf

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Not a test: drives the real app through its screens and saves a picture of each one (README, website, gallery).
 * Run by hand on the emulator, signed in to a demo account with password sync on:
 *   adb shell am instrument -w -e class com.example.liquidsurf.GalleryShots <package>.test/androidx.test.runner.AndroidJUnitRunner
 * The pictures land in the app's external files folder, under `shots`. See docs/SCREENSHOTS.md.
 */
@RunWith(AndroidJUnit4::class)
class GalleryShots {
    private val device get() = Harness.device
    private fun settle(ms: Long = 900) = Harness.settle(ms)
    private fun up() { device.swipe(540, 1800, 540, 700, 22); settle(900) }
    private fun down() { device.swipe(540, 700, 540, 1800, 22); settle(900) }
    private fun back() { device.pressBack(); settle(1100) }
    /** A picture is only kept if the screen it is meant to show really is on screen (its title is visible). A wrong one is worse than none. */
    private fun shot(name: String, title: String? = null) {
        if (title != null && device.wait(Until.hasObject(By.text(title)), 3000) != true) {
            android.util.Log.w("GalleryShots", "NOT SAVED $name: '$title' is not on screen"); return
        }
        Harness.shot(name)
    }
    /** Find the text, wait for the screen to stop moving, and tap where it is: a found element goes stale while a sheet animates. */
    private fun tapContaining(text: String, timeout: Long = 4000): Boolean {
        repeat(3) {
            val first = device.wait(Until.findObject(By.textContains(text)), timeout) ?: return false
            settle(600)
            val o = device.findObject(By.textContains(text)) ?: first
            val c = runCatching { o.visibleCenter }.getOrNull()
            if (c != null) { device.click(c.x, c.y); settle(); return true }
            settle(700)
        }
        return false
    }
    private fun tap(text: String, timeout: Long = 4000): Boolean {
        repeat(3) {
            val first = device.wait(Until.findObject(By.text(text)), timeout) ?: return false
            settle(600)
            val o = device.findObject(By.text(text)) ?: first
            val c = runCatching { o.visibleCenter }.getOrNull()
            if (c != null) { device.click(c.x, c.y); settle(); return true }
            settle(700)
        }
        return false
    }

    /** Whatever tab the app came back to: a new tab is the Start Page, with the full toolbar. */
    private fun freshStart() {
        Harness.tapAt(972, 2240); settle(2500)     // Tabs
        Harness.tapAt(115, 2230); settle(2000)     // the + that opens the bar
        Harness.tapAt(244, 2230); settle(3500)     // New tab
        device.pressBack(); settle(1200); device.pressBack(); settle(3000)   // the search field, then the keyboard
    }
    /** On a page the toolbar is slim: tapping the address opens it. */
    private fun openMenu(onPage: Boolean) {
        // On a page: unfold the bar, then ••• in its button row. On the Start Page: the round ••• button at the left.
        if (onPage) { Harness.tapAt(540, 2235); settle(450); Harness.tapAt(771, 2229) } else Harness.tapAt(108, 2235)
        settle(2800)
    }
    /** Settings and its pages are a sheet: Done closes all of it. */
    private fun closeSheet() { tap("Done", 2500); settle(1500) }
    private fun openSettings(onPage: Boolean) {
        openMenu(onPage)
        device.swipe(540, 1500, 540, 700, 30); settle(1500)
        tap("Settings"); settle(1800)
    }
    /** `-e only account,reader` runs just those. Each section brings the app back to the front first. */
    private val only = androidx.test.platform.app.InstrumentationRegistry.getArguments().getString("only")?.split(',')
    private fun section(name: String, prefs: Map<String, Any> = emptyMap(), url: String? = null, block: () -> Unit) {
        if (only != null && name !in only) return
        setPrefs(prefs)
        val app = Harness.launch(url = url); settle(if (url != null) 16000 else 4000)
        runCatching { block() }.onFailure { android.util.Log.w("GalleryShots", "$name failed: $it") }
        runCatching { app.close() }
        // Back to the usual look for the next section.
        if (prefs.isNotEmpty()) setPrefs(DEFAULTS)
    }
    /** Settings are read when the app starts: written before a section's launch, they show in it. */
    private fun setPrefs(prefs: Map<String, Any>) {
        if (prefs.isEmpty()) return
        Harness.context.getSharedPreferences("liquidsurf", android.content.Context.MODE_PRIVATE).edit().apply {
            for ((k, v) in prefs) when (v) { is Boolean -> putBoolean(k, v); is Int -> putInt(k, v); is String -> putString(k, v) }
        }.commit()
    }
    private val DEFAULTS = mapOf<String, Any>("barLook" to 0, "barTop" to 0, "tabBar" to false, "startWash" to false, "themeMode" to 0,
        "tour2" to true, "newsSeen" to "2.0.0", "appLanguage" to 1)
    /** Wikipedia's "get our app" banner, only if it is there (a blind tap there opens the site's account menu). */
    private fun noBanner() { if (device.hasObject(By.textContains("has an app"))) { Harness.tapAt(1008, 134); settle(1500) } }
    /** On a page: unfold the slim bar (it folds again a second later, unless touched). */
    private fun unfold() { Harness.tapAt(540, 2235); settle(450) }
    /** Hold a point (a long press of [ms]) with input motionevent, which UiAutomator's swipe can't hold still. */
    private fun hold(x: Int, y: Int, ms: Long = 800) {
        device.executeShellCommand("input motionevent DOWN $x $y"); Thread.sleep(ms); device.executeShellCommand("input motionevent UP $x $y"); settle()
    }
    /** Open an address in the tab in front (so Back has somewhere to go). */
    private fun go(address: String) {
        Harness.tapAt(540, 2235); settle(500); Harness.tapAt(540, 2235); settle(1500)
        device.executeShellCommand("input text $address"); settle(800); device.pressEnter(); settle(12000)
    }

    @Test fun takeThem() {
        Harness.prepare("newsSeen" to "2.0.0")

        // `-e only signin -e user <name> -e pass <password>`: signs the app in to a demo account (once, before the other sections).
        section("signin") {
            val args = androidx.test.platform.app.InstrumentationRegistry.getArguments()
            freshStart(); openSettings(onPage = false)
            tapContaining("YılanSoft Account"); settle(1800)
            Harness.shot("zz-signin-form")
            // The two fields: tap inside each (the hint text is not the field), then type.
            Harness.tapAt(300, 554); settle(1200); device.executeShellCommand("input text ${args.getString("user")}"); settle(800)
            Harness.tapAt(300, 684); settle(1200); device.executeShellCommand("input text ${args.getString("pass")}"); settle(800)
            Harness.shot("zz-signin-typed")
            device.findObjects(By.text("Sign In")).lastOrNull()?.let { val c = it.visibleCenter; device.click(c.x, c.y) }
            settle(9000); Harness.shot("zz-signin-after")
        }
        section("start") {
            freshStart()
            shot("01-start"); up(); shot("01-start-2"); down()
            if (tap("Edit", 2000)) { settle(1500); shot("01-start-edit"); back() }
        }
        section("settings") {
            freshStart(); openSettings(onPage = false)
            shot("02-settings", "Settings"); up(); shot("02-settings-2"); down()
            tap("Appearance"); settle(1500); shot("03-appearance", "Appearance"); up(); shot("03-appearance-2", "Background"); back()
            tap("Toolbar & Gestures"); settle(1500); shot("04-toolbar", "Toolbar & Gestures"); up(); shot("04-toolbar-2"); back()
            tap("Privacy & Security"); settle(1500); shot("05-privacy", "Privacy & Security"); up(); shot("05-privacy-2"); back()
            tap("Site Settings"); settle(1500); shot("06-site-settings", "Site Settings"); back()
            tap("Downloads"); settle(1500); shot("07-downloads-settings", "Downloads"); back()
            tap("Safety Check"); settle(1800); shot("08-safety-check", "Safety Check"); back()
            tap("Start Page"); settle(1500); shot("09-start-settings", "Start Page"); up(); shot("09-start-settings-2"); up(); shot("09-start-settings-3"); back()
            closeSheet()
        }
        section("passwords") {
            freshStart(); openSettings(onPage = false)
            tap("Autofill & Passwords"); settle(1500); shot("10-autofill", "Autofill & Passwords")
            tapContaining("Saved Passwords"); settle(1800); shot("11-passwords", "Saved Passwords")
            up()
            if (device.wait(Until.hasObject(By.text("Add Another Device")), 1500) != true) {   // sync is off: switch it on
                device.findObject(By.text("Sync Passwords"))?.let { val y = it.visibleCenter.y; Harness.tapAt(916, y) }   // the switch is at the right of its row
                settle(1800); tap("Turn On", 3000); settle(7000)
            }
            shot("12-passwords-sync", "Sync Passwords")
            tap("Add Another Device"); settle(1200); shot("13-sync-add-device", "Add Another Device")
            tap("Show a Code"); settle(5000); shot("14-sync-show-code", "Show a Code")
            tap("Cancel"); settle(1000)
            closeSheet()
        }
        section("account") {
            freshStart(); openSettings(onPage = false)
            tapContaining("surfdemo"); settle(2000)
            shot("15-account", "Manage Account"); up(); shot("15-account-2")
            closeSheet()
        }
        section("page") {
            freshStart()
            Harness.launch(url = "https://en.wikipedia.org/wiki/Aurora")
            settle(18000)
            noBanner()
            shot("20-browsing"); device.swipe(540, 1700, 540, 1000, 22); settle(1500); shot("20-browsing-2")
            openMenu(onPage = true); shot("21-menu")
            tap("Favorite"); settle(2000)
            openMenu(onPage = true); shot("22-menu-favorited")
        }
        section("send") {
            freshStart()
            Harness.launch(url = "https://en.wikipedia.org/wiki/Aurora")
            settle(18000)
            noBanner()
            openMenu(onPage = true)
            device.swipe(540, 1500, 540, 700, 30); settle(1500)
            tap("Send to My Devices"); settle(3000)
            shot("32-sync-send", "Send to Device")
        }
        section("reader") {
            Harness.launch(url = "https://en.wikipedia.org/wiki/Aurora")
            settle(18000)
            noBanner()
            openMenu(onPage = true)
            tap("Show Reader"); settle(5000); shot("23-reader")
            openMenu(onPage = true); tap("Hide Reader"); settle(1500)
        }
        section("tabs") {
            Harness.tapAt(972, 2240); settle(3000); shot("24-tabs")
            back(); settle(1500)
        }
        section("library") {
            freshStart(); openMenu(onPage = false)
            device.swipe(540, 1500, 540, 700, 30); settle(1500)
            tap("Bookmarks & History"); settle(2500); Harness.tapAt(648, 306); settle(2000); shot("25-library")   // its History tab
            back(); settle(1000)
        }
        section("address") {
            freshStart()
            tap("Search or enter website"); settle(1500)   // the search field on the Start Page
            device.executeShellCommand("input text aurora"); settle(3500)
            shot("26-address-bar")
            back(); back()
        }
        section("light") {
            freshStart(); openSettings(onPage = false)
            tap("Appearance"); settle(1500)
            tap("Light"); settle(2500); shot("30-appearance-light")
            back(); shot("30-settings-light")
            back(); settle(1500); shot("30-start-light")
            openSettings(onPage = false); tap("Appearance"); settle(1500); tap("System"); settle(1500)
        }

        // ---- 2.0.0 screens ------------------------------------------------------------------------------------
        section("start-settings") {
            freshStart(); openSettings(onPage = false); up()
            tap("Start Page"); settle(1800); shot("09-start-settings", "Favorites"); up(); shot("09-start-settings-2"); back()
            closeSheet()
        }
        section("news") {
            freshStart()
            device.swipe(540, 2000, 540, 600, 12); settle(4000); shot("34-news-feed")
        }
        section("more-settings") {
            freshStart(); openSettings(onPage = false)
            tap("Toolbar & Gestures"); settle(1500); up(); tapContaining("Customize Toolbar"); settle(1500)
            shot("36-customize-toolbar", "Customize Toolbar"); up(); shot("36-customize-toolbar-2"); back(); back()
            tap("Extensions"); settle(1500); shot("37-extensions", "Extensions")
            tap("Extension Store"); settle(6000); shot("38-extension-store", "Extension Store"); back(); back()
            up(); up()
            tap("Help & Feedback"); settle(1500); shot("39-help", "Help & Feedback")
            tap("Gesture Guide"); settle(2500); shot("40-gesture-guide", "Gesture Guide"); up(); up(); shot("40-gesture-guide-2"); back(); back()
            tap("News Feed"); settle(1500); shot("35-news-settings", "News Feed"); back()
            closeSheet()
        }
        section("docked", prefs = mapOf("barLook" to 1), url = "https://en.m.wikipedia.org/wiki/Aurora") {
            noBanner()
            shot("42-docked")
        }
        section("bar-top", prefs = mapOf("barTop" to 1), url = "https://en.m.wikipedia.org/wiki/Aurora") {
            noBanner()
            Harness.tapAt(540, 130); settle(450); shot("43-bar-top")
        }
        section("tint-dark", prefs = mapOf("startWash" to true, "startWashStyle" to 2, "themeMode" to 2)) {
            freshStart(); shot("46-start-tint-dark")
        }
        section("tint-light", prefs = mapOf("startWash" to true, "startWashStyle" to 10, "themeMode" to 1)) {
            freshStart(); shot("46-start-tint-light")
        }
        section("tabbar", prefs = mapOf("tabBar" to true)) {
            // The group made beforehand (docs/SCREENSHOTS.md): open one of its tabs from the tab view.
            Harness.tapAt(972, 2240); settle(2500)
            tap("New Group"); settle(2000)
            tapContaining("Glass"); settle(4000)
            unfold(); shot("44-tabbar-group")
            unfold(); tap("New Group", 1500); settle(1200); unfold(); shot("45-tabbar-group-folded")
            unfold(); tapContaining("New Group (", 1500); settle(1200)      // open it again
        }
        section("site", url = "https://en.m.wikipedia.org/wiki/Aurora") {
            noBanner()
            Harness.tapAt(118, 2235); settle(1800); shot("47-site-panel", "Hide Items")
            tapContaining("Clear Data for"); settle(1500); shot("29-confirm"); tap("Cancel", 2000); settle(800)
            tap("Hide Items"); settle(2500); shot("49-hide-items")
            device.pressBack(); settle(1500)
        }
        section("highlights", url = "https://en.m.wikipedia.org/wiki/Aurora") {
            noBanner()
            device.swipe(300, 1242, 300, 1242, 200); settle(1800); shot("50-highlight")   // a long press on a plain word
            tap("Note", 2000); settle(1500); shot("50-note"); device.pressBack(); settle(1000); device.pressBack(); settle(1000)
        }
        section("history", url = "https://en.m.wikipedia.org/wiki/Aurora") {
            noBanner()
            tapContaining("upper atmosphere"); settle(12000)       // a link in the article: now Back has somewhere to go
            unfold(); device.swipe(141, 2229, 141, 2229, 180); settle(1500); shot("51-back-history"); device.pressBack(); settle(1000)
            device.executeShellCommand("input motionevent DOWN 3 1200")
            for (x in listOf(100, 220, 340, 460, 500)) { device.executeShellCommand("input motionevent MOVE $x 1200"); Thread.sleep(40) }
            Thread.sleep(700); Harness.shot("52-back-swipe")
            device.executeShellCommand("input motionevent MOVE 20 1200"); device.executeShellCommand("input motionevent UP 5 1200"); settle(1500)
        }
        section("reader-aa", url = "https://en.m.wikipedia.org/wiki/Aurora") {
            noBanner()
            openMenu(onPage = true); tap("Show Reader"); settle(5000)
            Harness.tapAt(93, 2060); settle(1500); shot("53-reader-aa", "Line Width")
            tap("Listen"); settle(4000); shot("54-listen", "Pause"); tap("Pause", 2000); settle(500)
            device.pressBack(); settle(1000); device.pressBack(); settle(1500)
        }
        section("tour", prefs = mapOf("tour2" to false)) {
            shot("57-tour-welcome", "Welcome to LiquidSurf")
            tap("Next"); settle(1000); tap("Next"); settle(1500); shot("58-tour-toolbar", "Your toolbar")
            repeat(4) { tap("Next"); settle(1000) }; settle(500); shot("59-tour-new-tabs", "New: tabs and sites")
            tap("Next"); settle(1500); shot("60-tour-new-reading", "New: reading and watching")
            repeat(7) { device.pressBack(); settle(600) }
            tap("Skip", 2000); settle(1500)
        }
        section("whatsnew", prefs = mapOf("newsSeen" to "1.6.0")) {
            settle(1500); shot("61-whats-new", "What's New"); up(); up(); shot("61-whats-new-2", "What's New")
            tap("Continue", 2000); settle(1000)
        }
        section("turkish", prefs = mapOf("appLanguage" to 2)) {
            freshStart(); shot("62-turkish-home")
            device.swipe(540, 2000, 540, 600, 12); settle(4000); shot("63-turkish-news")
        }
        section("tabs-group") {
            Harness.tapAt(972, 2240); settle(2500); shot("24-tabs-all", "This device")
            tap("Pixel 9"); settle(2500); shot("32-sync-tabs"); tap("This device"); settle(1500)
            tap("New Group"); settle(2000); shot("56-tabs-group-open", "New Group"); device.pressBack(); settle(1500)
            Harness.tapAt(540, 90); settle(1500); shot("55-private-tabs"); Harness.tapAt(384, 90); settle(1500)   // the Private filter, then All
            Harness.tapAt(910, 2232); settle(1200); tap("Select Tabs"); settle(1500); shot("24-select-tabs"); device.pressBack(); settle(1200)
            back()
        }
        section("address-recent") {
            freshStart()
            tap("Search or enter website"); settle(2500); shot("26-address-bar-recent")
            device.executeShellCommand("input text aurora"); settle(3500); shot("26-address-bar-suggestions")
            back(); back()
        }
        section("start-menu") {
            freshStart(); Harness.tapAt(115, 2230); settle(2000); shot("27-start-menu"); back()
        }
        section("desktop", url = "https://en.m.wikipedia.org/wiki/Aurora") {
            noBanner()
            openMenu(onPage = true); tap("Request Desktop Site"); settle(12000); shot("28-desktop-site")
            openMenu(onPage = true); tapContaining("Mobile Site"); settle(6000)
        }
    }
}
