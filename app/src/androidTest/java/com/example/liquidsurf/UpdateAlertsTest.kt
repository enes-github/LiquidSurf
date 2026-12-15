package com.example.liquidsurf

import android.app.NotificationManager
import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.liquidsurf.data.UpdateAlerts
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** The background update alert, against GitHub's real latest release (the app pretends to be older than any release). */
@RunWith(AndroidJUnit4::class)
class UpdateAlertsTest {
    @org.junit.After fun realVersion() { com.example.liquidsurf.data.UpdateManager.versionForTests = null }

    @Test fun theNewestVersionStaysQuiet() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        context.getSharedPreferences("liquidsurf", Context.MODE_PRIVATE).edit().putBoolean("autoUpdateCheck", true)
            .putString("update_notified", "").putString("skippedUpdate", "").commit()
        com.example.liquidsurf.data.UpdateManager.versionForTests = "999.0.0"
        assertTrue("nothing newer than the app: no alert", !runBlocking { UpdateAlerts.check(context) })
    }

    @Test fun aNewerReleaseRaisesOneNotificationInTheAppLanguage() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        com.example.liquidsurf.data.UpdateManager.versionForTests = "1.0.0"   // older than every release on GitHub
        val prefs = context.getSharedPreferences("liquidsurf", Context.MODE_PRIVATE)
        prefs.edit().putBoolean("autoUpdateCheck", true).putString("update_notified", "").putString("skippedUpdate", "").putInt("appLanguage", 2).commit() // Türkçe
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.cancelAll()
        assertTrue("first look raises it", runBlocking { UpdateAlerts.check(context) })
        val shown = nm.activeNotifications
        assertEquals(1, shown.size)
        val text = shown[0].notification.extras.getCharSequence("android.text").toString()
        assertTrue(text, text.startsWith("LiquidSurf") && text.endsWith("yüklemeye hazır"))
        assertEquals("Güncelleme var", shown[0].notification.extras.getCharSequence("android.title").toString())
        assertTrue("the second look stays quiet", !runBlocking { UpdateAlerts.check(context) })
    }
}
