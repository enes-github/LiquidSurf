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
        if (onPage) { Harness.tapAt(540, 2235); settle(900) }
        Harness.tapAt(764, 2228); settle(2800)
    }
    /** Settings and its pages are a sheet: Done closes all of it. */
    private fun closeSheet() { tap("Done", 2500); settle(1500) }
    private fun openSettings(onPage: Boolean) {
        openMenu(onPage)
        device.swipe(700, 1500, 700, 600, 30); settle(1500)
        tap("Settings"); settle(1800)
    }
    /** `-e only account,reader` runs just those. Each section brings the app back to the front first. */
    private val only = androidx.test.platform.app.InstrumentationRegistry.getArguments().getString("only")?.split(',')
    private fun section(name: String, block: () -> Unit) {
        if (only != null && name !in only) return
        val app = Harness.launch(); settle(4000)
        runCatching { block() }.onFailure { android.util.Log.w("GalleryShots", "$name failed: $it") }
        runCatching { app.close() }
    }

    @Test fun takeThem() {
        Harness.prepare()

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
            tapContaining("Syncing your browser"); settle(2000)
            shot("15-account", "Manage Account"); up(); shot("15-account-2")
            closeSheet()
        }
        section("page") {
            freshStart()
            Harness.launch(url = "https://en.wikipedia.org/wiki/Aurora")
            settle(18000)
            Harness.tapAt(1008, 134); settle(1500)      // the site's own "get our app" banner, if it is there
            shot("20-browsing"); device.swipe(540, 1700, 540, 1000, 22); settle(1500); shot("20-browsing-2")
            openMenu(onPage = true); shot("21-menu")
            tap("Favorite"); settle(2000)
            openMenu(onPage = true); shot("22-menu-favorited")
        }
        section("send") {
            freshStart()
            Harness.launch(url = "https://en.wikipedia.org/wiki/Aurora")
            settle(18000)
            if (device.hasObject(By.textContains("has an app"))) { Harness.tapAt(1008, 134); settle(1500) }
            openMenu(onPage = true)
            device.swipe(700, 1500, 700, 600, 30); settle(1500)
            tap("Send to My Devices"); settle(3000)
            shot("32-sync-send", "Send to Device")
        }
        section("reader") {
            Harness.launch(url = "https://en.wikipedia.org/wiki/Aurora")
            settle(18000)
            Harness.tapAt(1008, 134); settle(1000)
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
            device.swipe(700, 1500, 700, 600, 30); settle(1500)
            tap("Bookmarks & History"); settle(2500); shot("25-library")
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
    }
}
