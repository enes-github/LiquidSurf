package com.example.liquidsurf.hostile

import androidx.compose.ui.graphics.Color
import com.example.liquidsurf.data.HistoryEntry
import com.example.liquidsurf.data.Library
import com.example.liquidsurf.ui.I18n
import com.example.liquidsurf.ui.Motion
import com.example.liquidsurf.ui.Stagger
import com.example.liquidsurf.ui.avatarColors
import com.example.liquidsurf.ui.backgroundTileWidth
import com.example.liquidsurf.ui.relativeTime
import com.example.liquidsurf.ui.segmentPillX
import com.example.liquidsurf.ui.theme.themeColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The UI audit fixes that can be checked without a screen. */
@RunWith(RobolectricTestRunner::class)
class UiAuditTest {

    @Test fun headersAreTranslatedThenUpperCasedInTheAppLanguage() {
        assertEquals("GİZLİLİK", I18n.header("Privacy", "tr"))          // dotted capital İ, not "GIZLILIK"
        assertEquals("PRIVACY", I18n.header("Privacy", "en"))
        assertEquals(I18n.tr("Protections", "de").uppercase(java.util.Locale.GERMAN), I18n.header("Protections", "de"))
        assertNotEquals("PROTECTIONS", I18n.header("Protections", "es"))
        assertEquals("UNKNOWN THING", I18n.header("Unknown thing", "tr"))
    }

    @Test fun startPageAndHomepageAreDifferentWordsInEveryLanguage() {
        for (lang in listOf("tr", "de", "es")) {
            assertNotEquals(lang, I18n.tr("Start Page", lang), I18n.tr("Homepage", lang))
            assertNotEquals(lang, I18n.tr("Scan a QR Code", lang), I18n.tr("Scan a QR Code Instead", lang))
        }
    }

    @Test fun templatesFillAfterTranslating() {
        assertEquals("4 of 6 protections on", I18n.fmt("{n} of {m} protections on", "en", "n" to 4, "m" to 6))
        assertEquals("6 korumadan 4 tanesi açık", I18n.fmt("{n} of {m} protections on", "tr", "n" to 4, "m" to 6))
        assertEquals("Actualizado: hace 5 min", I18n.fmt("Updated {time}", "es", "time" to relativeTime(0, 5 * 60_000L, "es")))
        assertEquals("az önce", relativeTime(1000, 1000, "tr"))
        assertEquals("3 h ago", relativeTime(0, 3 * 3_600_000L + 5, "en"))
        assertEquals("2 gün önce", relativeTime(0, 2 * 86_400_000L, "tr"))
        assertEquals("just now", relativeTime(10_000, 0, "en"))                // a clock that went back
        assertEquals("1 Gruppe", I18n.groups(1, "de")); assertEquals("3 grupos", I18n.groups(3, "es")); assertEquals("2 Grup", I18n.groups(2, "tr"))
    }

    @Test fun turkishUsesOneWordForPasswordAndTheFormalYou() {
        for (en in listOf("Show password", "Hide password", "New password", "Repeat password", "The passwords don't match", "Change Password", "I forgot my password.")) {
            val t = I18n.tr(en, "tr").lowercase(java.util.Locale.forLanguageTag("tr"))
            assertTrue(en, "parola" in t); assertFalse(en, "şifre" in t)
        }
        assertTrue(I18n.tr("Choose the language of the app. News follows it unless you pick another.", "tr").contains("seçin"))
        assertEquals("Tanıtım Turu", I18n.tr("Welcome Tour", "tr"))
        assertEquals("Sistem dili", I18n.tr("System language", "tr"))
    }

    @Test fun segmentedPillAndBackgroundTiles() {
        assertEquals(0f, segmentPillX(0f, 100f, 3f))
        assertEquals(206f, segmentPillX(2f, 100f, 3f))
        assertEquals(51.5f, segmentPillX(0.5f, 100f, 3f))                     // in between while sliding
        val w = backgroundTileWidth(379f, 13f, 6f, 4)
        assertEquals(379f, 2 * 13f + 4 * w + 3 * 6f, 0.01f)                    // exactly four across
        assertEquals(40f, backgroundTileWidth(10f, 13f, 6f, 4))                // never collapses
    }

    @Test fun themeCrossfadeEndsExactlyOnEachPalette() {
        val light = themeColors(0f); val dark = themeColors(1f)
        assertFalse(light.isDark); assertTrue(dark.isDark)
        assertEquals(Color(0xFFFFFFFF), light.background); assertEquals(Color(0xFF000000), dark.background)
        val mid = themeColors(0.5f)
        assertTrue(mid.background.red in 0.05f..0.95f)                        // part way, not on either palette
        assertEquals(light, themeColors(-1f)); assertEquals(dark, themeColors(2f))
    }

    @Test fun motionTokensAndStaggeredWaves() {
        assertEquals(0, Motion.staggerDelay(0)); assertEquals(80, Motion.staggerDelay(2)); assertEquals(320, Motion.staggerDelay(50))
        val s = Stagger()
        assertFalse(s.seen("a"))
        assertEquals(0, s.delayFor("a", 1000)); assertEquals(40, s.delayFor("b", 1010)); assertEquals(80, s.delayFor("c", 1020))
        assertTrue(s.seen("a"))
        assertEquals(0, s.delayFor("d", 2000))                                   // a later wave starts again
    }

    @Test fun historyMergesRepeatVisits() {
        val now = 10_000_000L
        val h = listOf(
            HistoryEntry("https://www.huffpost.com/a?x=1", "HuffPost – Breaking News", now - 30_000),
            HistoryEntry("https://site.example/", "Site", now - 20 * 60_000),
            HistoryEntry("https://old.example/", "Old", now - 60 * 60_000),
        )
        assertEquals(1, Library.repeatOf(h, "https://site.example/", "Site", now))                  // same address, 20 min
        assertEquals(0, Library.repeatOf(h, "https://www.huffpost.com/a?x=2", "HuffPost – Breaking News", now))   // same title & site, 30 s
        assertNull(Library.repeatOf(h, "https://old.example/", "Old", now))                         // over 30 minutes ago
        assertNull(Library.repeatOf(h, "https://other.example/", "HuffPost – Breaking News", now))  // same title, other site
        assertTrue("Can’t connect" in Library.ERROR_TITLES)
    }

    @Test fun avatarColoursMatchLiquidTubesPick() {
        assertEquals(avatarColors("enes"), avatarColors("ENES"))
        assertEquals(2, avatarColors("x").size)
    }
}
