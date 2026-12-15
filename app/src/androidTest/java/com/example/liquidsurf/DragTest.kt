package com.example.liquidsurf

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import com.example.liquidsurf.Harness.device
import com.example.liquidsurf.Harness.settle
import com.example.liquidsurf.data.FavoritesStore
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Dragging as a finger does it: one press that is held, carried and let go. */
@RunWith(AndroidJUnit4::class)
class DragTest {
    private val prefs get() = Harness.context.getSharedPreferences("liquidsurf", 0)

    /** A real long press, a slide to [toX], a wait there, then release. */
    /** Holds the finger at [toX],[toY] for up to [holdMs], or until [done] says the row has scrolled far enough
     *  (a slow emulator autoscrolls slower, so a fixed hold made this test flaky on CI). */
    private fun carry(fromX: Int, fromY: Int, toX: Int, toY: Int, holdMs: Long, done: () -> Boolean = { false }) {
        fun send(action: String, x: Int, y: Int) = device.executeShellCommand("input motionevent $action $x $y")
        send("DOWN", fromX, fromY)
        settle(900)
        for (i in 1..12) send("MOVE", fromX + (toX - fromX) * i / 12, fromY + (toY - fromY) * i / 12)
        val until = System.currentTimeMillis() + holdMs
        var wiggle = 0
        var checked = 0L
        while (System.currentTimeMillis() < until) {
            send("MOVE", toX - (wiggle++ % 2) * 2, toY); settle(120)
            if (System.currentTimeMillis() - checked > 1000) { checked = System.currentTimeMillis(); if (done()) break }
        }
        send("UP", toX, toY)
        settle(900)
    }

    @Test fun aCarriedFavoriteScrollsTheRow() {
        prefs.edit().clear().commit()
        Harness.prepare("startFavRows" to 1, "startNews" to false, "startAutoSuggest" to false, "startFrequent" to false)
        instrumented {
            val favorites = FavoritesStore(prefs)
            favorites.items.toList().indices.reversed().forEach { favorites.remove(it) }
            for (i in 1..12) favorites.add("Site$i", "https://site$i.example", slot = i - 1)
        }
        val app = Harness.launch()
        val first = device.wait(Until.findObject(By.text("Site1")), 6000)
        assertNotNull("the first favorite", first)
        val at = first!!.visibleCenter
        val above = at.y - Harness.dp(40)           // the picture above the name
        carry(at.x, above, device.displayWidth - 8, above, 20000) { device.hasObject(By.text("Site12")) }
        Harness.shot("favorite-carried")
        val saved = instrumentedValue { FavoritesStore(prefs).items.first { it.name == "Site1" }.slot }
        assertTrue("Site1 should have travelled far past the first screenful, it is in place $saved", saved >= 7)
        app.close()
    }

    @Test fun aPinnedTabCannotBeSwipedAway() {
        prefs.edit().clear().commit()
        Harness.prepare("startNews" to false)
        TestServer().use { server ->
            instrumented {
                com.example.liquidsurf.data.Session(prefs).save(listOf(
                    com.example.liquidsurf.data.SavedTab(server.base + "/plain", "Plain", pinned = true),
                    com.example.liquidsurf.data.SavedTab(server.base + "/article", "An Article"),
                ), 1)
            }
            val app = Harness.launch()
            assertTrue("the Tabs button", Harness.tap("Tabs"))
            settle(1200)
            fun throwAway(title: String) {
                val card = device.wait(Until.findObject(By.text(title)), 5000)
                assertNotNull("the $title card", card)
                val at = card!!.visibleCenter
                // The picture under the name is what is swiped.
                // Toward the middle of the screen, so a card in either column has room to travel.
                val to = if (at.x > device.displayWidth / 2) 4 else device.displayWidth - 4
                device.swipe(at.x + Harness.dp(20), at.y + Harness.dp(90), to, at.y + Harness.dp(90), 8)
                settle(1500)
            }
            throwAway("Plain")
            Harness.shot("pinned-after-swipe")
            assertNotNull("a pinned tab stays", device.findObject(By.text("Plain")))
            throwAway("An Article")
            assertTrue("an ordinary tab still closes", device.findObject(By.text("An Article")) == null)
            app.close()
        }
    }

    private fun instrumented(block: () -> Unit) = Harness.instrumentation.runOnMainSync(block)
    private fun <T> instrumentedValue(block: () -> T): T {
        var out: T? = null
        Harness.instrumentation.runOnMainSync { out = block() }
        return out!!
    }
}
