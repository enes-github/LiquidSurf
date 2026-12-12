package com.example.liquidsurf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.liquidsurf.Harness.device
import com.example.liquidsurf.Harness.settle
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** The slim bar over pages that keep controls at the bottom. */
@RunWith(AndroidJUnit4::class)
class BarTest {
    private val prefs get() = Harness.context.getSharedPreferences("liquidsurf", Context.MODE_PRIVATE)

    private fun shot(): Bitmap = Harness.instrumentation.uiAutomation.takeScreenshot()

    private fun near(pixel: Int, wanted: Int) =
        Math.abs(Color.red(pixel) - Color.red(wanted)) + Math.abs(Color.green(pixel) - Color.green(wanted)) + Math.abs(Color.blue(pixel) - Color.blue(wanted)) < 30

    @Test fun theSlimBarStaysThroughATabSwitchInTheSitesColour() {
        prefs.edit().clear().commit()
        Harness.prepare("startNews" to false, "autoMinimize" to true, "autoMinimizeSeconds" to 1)
        TestServer().use { server ->
            Harness.instrumentation.runOnMainSync {
                com.example.liquidsurf.data.Session(prefs).save(listOf(
                    com.example.liquidsurf.data.SavedTab(server.base + "/dock1", "dock1"),
                    com.example.liquidsurf.data.SavedTab(server.base + "/dock2", "dock2"),
                ), 0)
            }
            val app = Harness.launch()
            settle(5000)
            val first = Color.parseColor("#5a1030")
            val second = Color.parseColor("#0b3d2e")
            // The margin beside the folded bar, just above the system's gesture line.
            fun margin(b: Bitmap) = b.getPixel(Harness.dp(6), b.height - Harness.dp(40))
            val before = shot()
            Harness.shot("bar-first")
            assertTrue("the margin takes the first site's colour, not " + Integer.toHexString(margin(before)), near(margin(before), first))

            // Swipe along the folded bar to the other tab, and back again: the second visit is remembered.
            val y = device.displayHeight - Harness.dp(48)
            val mid = device.displayWidth / 2
            device.swipe(mid + Harness.dp(90), y, mid - Harness.dp(90), y, 12)
            settle(2500)
            Harness.shot("bar-second")
            assertTrue("the second site's colour, not " + Integer.toHexString(margin(shot())), near(margin(shot()), second))
            device.swipe(mid - Harness.dp(90), y, mid + Harness.dp(90), y, 12)
            // Watch the margin from the moment of the switch: it may only be one site's colour or the
            // fade between the two, never the app's own background (the old full-bar flash).
            val seen = ArrayList<Int>()
            repeat(14) { seen.add(margin(shot())); settle(90) }
            Harness.shot("bar-back")
            fun between(p: Int) = Color.red(p) in 5..96 && Color.blue(p) in 40..55
            assertTrue("no flash of another colour: " + seen.joinToString { Integer.toHexString(it) }, seen.all { between(it) })
            assertTrue("settled on the first site's colour: " + Integer.toHexString(seen.last()), near(seen.last(), first))
            app.close()
        }
    }
}
