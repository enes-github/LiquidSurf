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

/** The background update alert, against GitHub's real latest release. Needs a build that is older than it. */
@RunWith(AndroidJUnit4::class)
class UpdateAlertsTest {
    @Test fun aNewerReleaseRaisesOneNotificationInTheAppLanguage() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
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
