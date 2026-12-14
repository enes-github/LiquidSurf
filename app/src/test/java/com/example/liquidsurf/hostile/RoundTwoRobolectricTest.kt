package com.example.liquidsurf.hostile

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import com.example.liquidsurf.data.Favorite
import com.example.liquidsurf.data.FavoritesStore
import com.example.liquidsurf.data.PasswordStore
import com.example.liquidsurf.data.SavedLogin
import com.example.liquidsurf.ui.latestNonNull
import com.example.liquidsurf.web.WebPrefs
import com.example.liquidsurf.web.normalizeToUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.File
import java.util.UUID
import kotlin.random.Random

/** Grid, CSV and address rules over many random inputs, on Robolectric. */
@RunWith(RobolectricTestRunner::class)
class RoundTwoRobolectricTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()
    private fun prefs() = context.getSharedPreferences("p-" + UUID.randomUUID(), 0)

    @Test fun favouritesNeverShareACellWhateverIsDone() {
        val r = Random(3)
        repeat(40) {
            val f = FavoritesStore(prefs())
            repeat(120) {
                when (r.nextInt(7)) {
                    0 -> f.add("T${r.nextInt(15)}", "s${r.nextInt(15)}.com", if (r.nextBoolean()) -1 else r.nextInt(20))
                    1 -> f.remove(r.nextInt(-1, f.items.size + 1))
                    2 -> f.moveTo(r.nextInt(-1, f.items.size + 1), r.nextInt(-2, 25))
                    3 -> f.move(r.nextInt(-1, f.items.size + 1), r.nextInt(-5, 6))
                    4 -> if (f.items.isNotEmpty()) f.arrange(f.items.shuffled(r).take(r.nextInt(1, f.items.size + 1)).map { it.copy(slot = r.nextInt(0, 20)) })
                    5 -> f.update(r.nextInt(-1, f.items.size + 1), "U${r.nextInt(5)}", "u${r.nextInt(5)}.com")
                    else -> f.arrange(listOf(Favorite("New${r.nextInt(5)}", "n${r.nextInt(5)}.com", r.nextInt(0, 20))))
                }
                val cells = f.items.map { it.slot }
                assertEquals("stacked: ${f.items}", cells.size, cells.toSet().size)
                assertTrue(cells.all { it >= 0 })
                assertTrue(f.items.all { it.url.startsWith("https://") || it.url.startsWith("http://", true) })
            }
        }
    }

    @Test fun csvExportImportRoundTripsRandomLogins() {
        FakeAndroidKeyStore.install()
        val r = Random(5)
        val chars = "abcXYZ019 ,\"'=+-@\t\n\r;üş🔑"
        fun text(n: Int) = buildString { repeat(n) { append(chars[r.nextInt(chars.length)]) } }
        repeat(30) { round ->
            PasswordStore.logins.clear(); Peek.setField(PasswordStore, "loaded", true)
            val made = (0 until 12).map { i ->
                SavedLogin("id$i", "site$i.example", "https://site$i.example/", text(r.nextInt(8)).trim().ifEmpty { "n" },
                    "user$i" + text(r.nextInt(5)).filter { it.isLetterOrDigit() }, "p$i" + text(r.nextInt(10)), text(r.nextInt(10)).trim(), 1, 0)
            }
            PasswordStore.logins.addAll(made)
            val csv = PasswordStore.exportCsv()
            val rows = PasswordStore.parseCsv(csv)
            assertEquals("round $round", made.size + 1, rows.size)
            rows.drop(1).forEach { row -> row.forEachIndexed { col, cell -> if (col != 3) assertTrue(cell, cell.isEmpty() || cell[0] !in "=+-@\t\r") } }
            PasswordStore.logins.clear()
            File(context.filesDir, "passwords.sealed").delete()
            PasswordStore.importCsv(context, csv)
            made.forEach { m ->
                val back = PasswordStore.logins.first { it.host == m.host }
                assertEquals(m.password, back.password)
                assertEquals(m.username, back.username)
            }
        }
        PasswordStore.logins.clear(); Peek.setField(PasswordStore, "loaded", false)
    }

    @Test fun normalizeToUrlNeverGivesAScript() {
        WebPrefs.searchEngineIndex = 0
        val r = Random(9)
        val parts = listOf("javascript:", "JAVASCRIPT:", "data:", "file:", "vbscript:", "intent:", "about:", "http:", "https://", "a.com", " ", "%0a", "\\", "//", ".", "alert(1)", "ü")
        repeat(20_000) {
            val s = (1..r.nextInt(1, 6)).joinToString("") { parts[r.nextInt(parts.size)] }
            val out = normalizeToUrl(s)
            val scheme = out.substringBefore(':').lowercase()
            assertTrue("$s -> $out", out.isEmpty() || scheme in setOf("http", "https", "about", "mailto", "tel", "sms", "geo"))
        }
    }
}

/** The "show the last value while fading out" helper. */
@RunWith(RobolectricTestRunner::class)
class LatestNonNullTest {
    @get:Rule val rule = createComposeRule()

    @Test fun keepsTheLastValue() {
        var value by mutableStateOf<String?>("a")
        var seen: String? = null
        rule.setContent { seen = latestNonNull(value) }
        rule.waitForIdle(); assertEquals("a", seen)
        value = null; rule.waitForIdle(); assertEquals("a", seen)
        value = "b"; rule.waitForIdle(); assertEquals("b", seen)
    }

    @Test fun nullAtFirst() {
        var seen: String? = "x"
        rule.setContent { seen = latestNonNull<String>(null) }
        rule.waitForIdle()
        assertNull(seen)
    }
}
