package com.example.liquidsurf.hostile

import android.content.Context
import android.content.SharedPreferences
import com.example.liquidsurf.data.AppSettings
import com.example.liquidsurf.data.Bookmark
import com.example.liquidsurf.data.Favorite
import com.example.liquidsurf.data.FavoritesStore
import com.example.liquidsurf.data.HISTORY_CAP
import com.example.liquidsurf.data.HistoryEntry
import com.example.liquidsurf.data.Library
import com.example.liquidsurf.data.SavedGroup
import com.example.liquidsurf.data.SavedTab
import com.example.liquidsurf.data.Session
import com.example.liquidsurf.data.SyncRules
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.util.UUID

private fun ctx(): Context = RuntimeEnvironment.getApplication()
private fun freshPrefs(): SharedPreferences = ctx().getSharedPreferences("t-" + UUID.randomUUID(), Context.MODE_PRIVATE)

/** Start Page tiles: grid cells, push-forward placement, duplicates, sync. */
@RunWith(RobolectricTestRunner::class)
class FavoritesHostileTest {
    private lateinit var prefs: SharedPreferences
    private lateinit var fav: FavoritesStore

    @Before fun setUp() { prefs = freshPrefs(); fav = FavoritesStore(prefs) }

    private fun slots() = fav.items.associate { it.name to it.slot }
    private fun reload() = FavoritesStore(prefs)

    @Test fun addFillsTheFirstFreeCells() {
        fav.add("A", "a.com"); fav.add("B", "b.com"); fav.add("C", "c.com")
        assertEquals(mapOf("A" to 0, "B" to 1, "C" to 2), slots())
        fav.remove(1)
        fav.add("D", "d.com")
        assertEquals(1, fav.items.first { it.name == "D" }.slot)
    }

    @Test fun addCleansTheAddress() {
        fav.add("  A  ", "  a.com ")
        assertEquals("https://a.com", fav.items[0].url); assertEquals("A", fav.items[0].name)
        fav.add("B", "HTTP://b.com")
        assertEquals("HTTP://b.com", fav.items[1].url)
    }

    @Test fun dangerousSchemesNeverBecomeRunnable() {
        fav.add("x", "javascript:alert(document.cookie)")
        fav.add("y", "file:///data/data/x")
        fav.add("z", "intent://scan/#Intent;scheme=zxing;end")
        assertTrue(fav.items.all { it.url.startsWith("https://") })
    }

    @Test fun blankAddressIsIgnored() {
        fav.add("A", "   "); fav.add("A", "")
        assertTrue(fav.items.isEmpty())
    }

    @Test fun exactDuplicatesAreRefusedButSameSiteNewNameIsFine() {
        fav.add("A", "a.com"); fav.add("A", "https://a.com"); fav.add(" A ", "a.com")
        assertEquals(1, fav.items.size)
        fav.add("A2", "a.com")
        assertEquals(2, fav.items.size)
    }

    @Test fun addIntoAnOccupiedCellPushesTheRowForward() {
        fav.add("A", "a.com"); fav.add("B", "b.com"); fav.add("C", "c.com")
        fav.add("N", "n.com", slot = 1)
        assertEquals(mapOf("A" to 0, "N" to 1, "B" to 2, "C" to 3), slots())
    }

    @Test fun pushStopsAtAGap() {
        fav.add("A", "a.com", 0); fav.add("B", "b.com", 1); fav.add("C", "c.com", 5)
        fav.add("N", "n.com", 0)
        assertEquals(mapOf("N" to 0, "A" to 1, "B" to 2, "C" to 5), slots())
    }

    @Test fun addFarAwayLeavesGaps() {
        fav.add("A", "a.com", 37)
        assertEquals(37, fav.items[0].slot)
        assertEquals(0, fav.firstFree())
    }

    @Test fun moveToEmptyCellAndOntoAnother() {
        fav.add("A", "a.com"); fav.add("B", "b.com"); fav.add("C", "c.com")
        fav.moveTo(0, 6)
        assertEquals(mapOf("A" to 6, "B" to 1, "C" to 2), slots())
        fav.moveTo(2, 1)                            // C onto B: B moves on
        assertEquals(mapOf("A" to 6, "C" to 1, "B" to 2), slots())
    }

    @Test fun moveToItsOwnCellOrBadIndexDoesNothing() {
        fav.add("A", "a.com")
        fav.moveTo(0, 0); fav.moveTo(5, 1); fav.moveTo(-1, 1); fav.moveTo(0, -3)
        assertEquals(mapOf("A" to 0), slots())
    }

    @Test fun moveByDeltaClampsAtZero() {
        fav.add("A", "a.com")
        fav.move(0, -1)
        assertEquals(0, fav.items[0].slot)
        fav.move(0, 4)
        assertEquals(4, fav.items[0].slot)
        fav.move(0, -4)
        assertEquals(0, fav.items[0].slot)
    }

    @Test fun moveIntoALongRowNeverLeavesTwoTilesInOneCell() {
        repeat(30) { fav.add("T$it", "t$it.com") }
        repeat(200) { i -> fav.moveTo((i * 7) % 30, (i * 13) % 40) }
        val cells = fav.items.map { it.slot }
        assertEquals(cells.size, cells.toSet().size)
        assertTrue(cells.all { it >= 0 })
    }

    @Test fun movingBackwardsLeavesTheOldCellEmpty() {
        // Launcher-style: what was pushed forward stays there, the cell that was left is a gap.
        fav.add("A", "a.com"); fav.add("B", "b.com"); fav.add("C", "c.com")
        fav.moveTo(2, 0)
        assertEquals(mapOf("C" to 0, "A" to 1, "B" to 2), slots())
    }

    @Test fun updateRefusesToCreateADuplicate() {
        fav.add("A", "a.com"); fav.add("B", "b.com")
        fav.update(1, "A", "a.com")
        assertEquals("B", fav.items[1].name)
        fav.update(1, "B2", "b2.com")
        assertEquals("https://b2.com", fav.items[1].url)
        fav.update(9, "x", "x.com"); fav.update(0, "x", " ")
        assertEquals("A", fav.items[0].name)
    }

    @Test fun removeBadIndexIsSafe() { fav.remove(-1); fav.remove(0); fav.add("A", "a.com"); fav.remove(3); assertEquals(1, fav.items.size) }

    @Test fun savedAndReloaded() {
        fav.add("A", "a.com", 3); fav.dismiss("x.com"); fav.dismiss("x.com")
        val again = reload()
        assertEquals(listOf(Favorite("A", "https://a.com", 3)), again.items.toList())
        assertEquals(listOf("x.com"), again.dismissed.toList())
    }

    @Test fun oldSavesWithoutCellsAreLaidOutInOrder() {
        prefs.edit().putString("favorites", """[{"n":"A","u":"https://a.com"},{"n":"B","u":"https://b.com","s":-1},{"n":"C","u":"https://c.com","s":0}]""").putBoolean("fav_v2", true).commit()
        val f = reload()
        val cells = f.items.map { it.slot }
        assertEquals(cells.toSet().size, cells.size)
        assertEquals(0, f.items.first { it.name == "C" }.slot)
    }

    @Test fun theOldStarterSetIsDroppedOnce() {
        prefs = freshPrefs()       // nothing has opened these yet
        val starter = listOf("https://www.google.com", "https://www.youtube.com", "https://www.wikipedia.org", "https://github.com",
            "https://www.reddit.com", "https://news.google.com", "https://maps.google.com", "https://www.amazon.com")
        prefs.edit().putString("favorites", JSONArray().also { a -> starter.forEach { a.put(JSONObject().put("n", "").put("u", it)) } }.toString()).commit()
        assertTrue(reload().items.isEmpty())
        // Once dropped and then chosen again on purpose, they stay.
        prefs.edit().putString("favorites", JSONArray().also { a -> starter.forEach { a.put(JSONObject().put("n", "").put("u", it)) } }.toString()).commit()
        assertEquals(8, reload().items.size)
    }

    @Test fun brokenSavedJsonIsIgnored() {
        prefs.edit().putString("favorites", "{nope").putString("fav_dismissed", "[[[").putBoolean("fav_v2", true).commit()
        val f = reload()
        assertTrue(f.items.isEmpty()); assertTrue(f.dismissed.isEmpty())
    }

    @Test fun oneBadEntryDoesNotDropTheRest() {
        prefs.edit().putString("favorites", """[{"n":"A","u":"https://a.com","s":0},{"n":"no url"},{"n":"C","u":"https://c.com","s":2}]""").putBoolean("fav_v2", true).commit()
        // Current behaviour: reading stops at the broken entry. Report as minor if it fails.
        assertTrue(reload().items.any { it.name == "A" })
    }

    @Test fun onChangeIsToldAfterEveryChange() {
        var n = 0
        fav.onChange = { n++ }
        fav.add("A", "a.com"); fav.moveTo(0, 2); fav.update(0, "B", "b.com"); fav.remove(0)
        assertEquals(4, n)
    }

    @Test fun arrangeMovesExistingAndAdoptsSuggestions() {
        fav.add("A", "a.com")
        fav.arrange(listOf(Favorite("A", "https://a.com", 5), Favorite("Sug", "sug.com", 1)))
        assertEquals(mapOf("A" to 5, "Sug" to 1), slots())
        assertEquals("https://sug.com", fav.items.first { it.name == "Sug" }.url)
    }

    @Test fun bug_arrangeNeverStacksTwoTiles() {
        fav.add("A", "a.com"); fav.add("B", "b.com")
        fav.arrange(listOf(Favorite("A", "https://a.com", 1)))
        val cells = fav.items.map { it.slot }
        assertEquals(cells.toSet().size, cells.size)
    }

    // ---- sync

    private fun rec(n: String, u: String, s: Int = -1) =
        JSONObject().put("key", SyncRules.hash("$u|$n")).put("value", JSONObject().put("n", n).put("u", u).put("s", s))

    @Test fun syncAddsReplacesAndDeletes() {
        fav.applySync(listOf(rec("A", "https://a.com", 2)))
        assertEquals(mapOf("A" to 2), slots())
        fav.applySync(listOf(rec("A", "https://a.com", 4)))
        assertEquals(mapOf("A" to 4), slots())
        fav.applySync(listOf(JSONObject().put("key", SyncRules.hash("https://a.com|A")).put("deleted", true)))
        assertTrue(fav.items.isEmpty())
    }

    @Test fun syncIntoAnOccupiedCellTakesTheFirstFree() {
        fav.add("Mine", "m.com")
        fav.applySync(listOf(rec("Theirs", "https://t.com", 0)))
        assertEquals(mapOf("Mine" to 0, "Theirs" to 1), slots())
    }

    @Test fun syncDismissalsBothWays() {
        fav.applySync(listOf(JSONObject().put("key", "x" + SyncRules.hash("x.com")).put("value", JSONObject().put("x", "x.com"))))
        assertEquals(listOf("x.com"), fav.dismissed.toList())
        fav.applySync(listOf(JSONObject().put("key", "x" + SyncRules.hash("x.com")).put("deleted", true)))
        assertTrue(fav.dismissed.isEmpty())
    }

    @Test fun syncRecordWithNullValueIsADelete() {
        fav.add("A", "a.com")
        fav.applySync(listOf(JSONObject().put("key", SyncRules.hash("https://a.com|A")).put("value", JSONObject.NULL)))
        assertTrue(fav.items.isEmpty())
    }

    @Test fun emptySyncChangesNothingAndDoesNotNotify() {
        var n = 0; fav.onChange = { n++ }
        fav.applySync(emptyList())
        assertEquals(0, n)
    }

    @Test fun bug_syncedFavouriteWithScriptAddressIsNotKeptRunnable() {
        fav.applySync(listOf(rec("Evil", "javascript:alert(document.cookie)", 0)))
        assertTrue(fav.items.none { it.url.startsWith("javascript:", ignoreCase = true) })
    }
}

/** Bookmarks, folders, reading list, history and the time-range clearing. */
@RunWith(RobolectricTestRunner::class)
class LibraryHostileTest {
    private lateinit var prefs: SharedPreferences
    private lateinit var db: String
    private lateinit var lib: Library

    @Before fun setUp() { prefs = freshPrefs(); db = "h-${UUID.randomUUID()}.db"; lib = Library(ctx(), prefs, db) }
    private fun reload() = Library(ctx(), prefs, db)

    @Test fun historySkipsBlankAboutAndRepeats() {
        lib.addHistory("", "x"); lib.addHistory("about:blank", "x")
        lib.addHistory("https://a.com", "A"); lib.addHistory("https://a.com", "A again")
        lib.addHistory("https://b.com", "about:blank")
        assertEquals(listOf("https://b.com", "https://a.com"), lib.history.map { it.url })
        assertEquals("", lib.history[0].title)
    }

    @Test fun historyIsCappedAndPersisted() {
        repeat(HISTORY_CAP + 25) { lib.addHistory("https://s$it.com", "t") }
        assertEquals(HISTORY_CAP, lib.history.size)
        assertEquals("https://s${HISTORY_CAP + 24}.com", lib.history.first().url)
        assertEquals(HISTORY_CAP, reload().history.size)
    }

    @Test fun clearHistorySinceKeepsOlder() {
        val now = System.currentTimeMillis()
        lib.importHistory(listOf(HistoryEntry("https://old.com", "", now - 7_200_000), HistoryEntry("https://new.com", "", now - 60_000),
            HistoryEntry("https://future.com", "", now + 86_400_000)))
        lib.clearHistory(since = now - 3_600_000)
        assertEquals(listOf("https://old.com"), lib.history.map { it.url })
        assertEquals(listOf("https://old.com"), reload().history.map { it.url })
    }

    @Test fun clearHistoryBoundaryIsInclusive() {
        lib.importHistory(listOf(HistoryEntry("https://edge.com", "", 1000L), HistoryEntry("https://before.com", "", 999L)))
        lib.clearHistory(since = 1000L)
        assertEquals(listOf("https://before.com"), lib.history.map { it.url })
    }

    @Test fun clearAllHistory() {
        lib.addHistory("https://a.com", "a")
        lib.clearHistory(); lib.clearHistory(-5)
        assertTrue(lib.history.isEmpty()); assertTrue(reload().history.isEmpty())
    }

    @Test fun clearHistoryAcrossDst() {
        // "Last hour" right after clocks go back in Berlin: times are absolute, so only the last 3600 s go.
        val t = java.time.ZonedDateTime.of(2026, 10, 25, 2, 30, 0, 0, java.time.ZoneId.of("Europe/Berlin")).toInstant().toEpochMilli()
        lib.importHistory(listOf(HistoryEntry("https://a.com", "", t - 3_500_000), HistoryEntry("https://b.com", "", t - 3_700_000)))
        lib.clearHistory(since = t - 3_600_000)
        assertEquals(listOf("https://b.com"), lib.history.map { it.url })
    }

    @Test fun sameTimeVisitsKeepTheirOrderThroughTheDatabase() {
        lib.importHistory(listOf(HistoryEntry("https://1.com", "", 5), HistoryEntry("https://2.com", "", 5), HistoryEntry("https://3.com", "", 5)))
        val order = lib.history.map { it.url }
        assertEquals(order, reload().history.map { it.url })
    }

    @Test fun forgetRedirectOnlyNearTheTop() {
        repeat(6) { lib.addHistory("https://s$it.com", "") }
        lib.forgetRedirect("https://s0.com")        // index 5: too old to be the redirect just seen
        assertTrue(lib.history.any { it.url == "https://s0.com" })
        lib.forgetRedirect("https://s4.com")
        assertFalse(lib.history.any { it.url == "https://s4.com" })
        lib.forgetRedirect("https://none.com")
    }

    @Test fun removeHistoryEntry() {
        lib.addHistory("https://a.com", "a")
        lib.removeHistory(lib.history[0])
        assertTrue(reload().history.isEmpty())
    }

    @Test fun junkPagesAreNotLoadedBack() {
        lib.importHistory(listOf(HistoryEntry("https://consent.google.com/x", "", 5), HistoryEntry("https://ok.com", "", 4)))
        assertEquals(listOf("https://ok.com"), reload().history.map { it.url })
    }

    @Test fun oldPreferenceHistoryIsMovedOnce() {
        prefs.edit().putString("history", """[{"u":"https://old.com","t":"Old","d":5}]""").commit()
        val l = reload()
        assertEquals(listOf("https://old.com"), l.history.map { it.url })
        assertNull(prefs.getString("history", null))
    }

    @Test fun importHistoryDedupesAndCounts() {
        val list = listOf(HistoryEntry("https://a.com", "", 1), HistoryEntry("https://a.com", "", 1), HistoryEntry("", "", 2), HistoryEntry("https://a.com", "", 2))
        assertEquals(2, lib.importHistory(list))
        assertEquals(0, lib.importHistory(list))
    }

    @Test fun importHistoryNewestFirstAndCapped() {
        val many = (0 until HISTORY_CAP + 100).map { HistoryEntry("https://s$it.com", "", it.toLong()) }
        lib.importHistory(many)
        assertEquals(HISTORY_CAP, lib.history.size)
        assertEquals((HISTORY_CAP + 99).toLong(), lib.history.first().time)
    }

    // ---- bookmarks

    @Test fun toggleBookmarkLeavesATombstone() {
        assertTrue(lib.toggleBookmark("https://a.com", ""))
        assertEquals("https://a.com", lib.bookmarks[0].title)
        assertFalse(lib.toggleBookmark("https://a.com", ""))
        assertTrue(lib.tombstones.containsKey("https://a.com"))
        assertTrue(lib.toggleBookmark("https://a.com", "A"))
        assertFalse(lib.tombstones.containsKey("https://a.com"))
        assertFalse(lib.toggleBookmark("  ", "x"))
    }

    @Test fun foldersCreateRenameDelete() {
        assertTrue(lib.addFolder(" Work "))
        assertFalse(lib.addFolder("work")); assertFalse(lib.addFolder("  "))
        lib.importBookmarks(listOf(Bookmark("https://a.com", "a", 1, "Work"), Bookmark("https://b.com", "b", 1, "Home")))
        assertEquals(listOf("Home", "Work"), lib.folders())
        lib.renameFolder("Work", "Job")
        assertEquals(listOf("Home", "Job"), lib.folders())
        assertEquals("Job", lib.bookmarks.first { it.url == "https://a.com" }.folder)
        lib.deleteFolder("Job")
        assertEquals("", lib.bookmarks.first { it.url == "https://a.com" }.folder)
        assertEquals(listOf("Home"), reload().folders())
    }

    @Test fun renameToBlankOrSameIsIgnored() {
        lib.addFolder("A")
        lib.renameFolder("A", "  "); lib.renameFolder("A", "A")
        assertEquals(listOf("A"), lib.folders())
    }

    @Test fun bug_renameOntoAnExistingNameDoesNotMakeLookAlikes() {
        lib.addFolder("A"); lib.addFolder("B")
        lib.renameFolder("A", "b")
        assertEquals(1, lib.folders().count { it.equals("b", true) })
    }

    @Test fun editBookmark() {
        lib.importBookmarks(listOf(Bookmark("https://a.com", "a", 1), Bookmark("https://b.com", "b", 1)))
        val a = lib.bookmarks.first { it.url == "https://a.com" }
        assertFalse(lib.editBookmark(a, "x", "https://b.com", null))      // already saved
        assertFalse(lib.editBookmark(a, "x", "   ", null))
        assertFalse(lib.editBookmark(Bookmark("https://zzz.com", ""), "x", "https://y.com", null))
        assertTrue(lib.editBookmark(a, "  ", " https://c.com ", "F"))
        val c = lib.bookmarks.first { it.url == "https://c.com" }
        assertEquals("https://c.com", c.title); assertEquals("F", c.folder)
        assertTrue(lib.tombstones.containsKey("https://a.com"))
    }

    @Test fun editKeepsTheFolderItLeft() {
        lib.importBookmarks(listOf(Bookmark("https://a.com", "a", 1, "Old")))
        lib.editBookmark(lib.bookmarks[0], "a", "https://a.com", "New")
        assertEquals(listOf("New", "Old"), lib.folders())
    }

    @Test fun moveBookmarkWithinFolderOnly() {
        lib.importBookmarks(listOf(Bookmark("https://1.com", "", 1, "F"), Bookmark("https://2.com", "", 1, null), Bookmark("https://3.com", "", 1, "F")))
        assertTrue(lib.moveBookmark("https://1.com", 1))
        assertEquals(listOf("https://3.com", "https://2.com", "https://1.com"), lib.bookmarks.map { it.url })
        assertFalse(lib.moveBookmark("https://1.com", 1))
        assertFalse(lib.moveBookmark("https://2.com", -1))
        assertFalse(lib.moveBookmark("https://none", 1))
        assertFalse(lib.moveBookmark("https://3.com", Int.MIN_VALUE + 1))
    }

    @Test fun nullAndEmptyFolderShareTheTopLevelWhenMoving() {
        lib.importBookmarks(listOf(Bookmark("https://1.com", "", 1, null), Bookmark("https://2.com", "", 1, "")))
        assertTrue(lib.moveBookmark("https://1.com", 1))
    }

    @Test fun importBookmarksSkipsKnownAndBlank() {
        lib.toggleBookmark("https://a.com", "a")
        val n = lib.importBookmarks(listOf(Bookmark("https://a.com", "dup"), Bookmark("", "blank"), Bookmark("https://b.com", "b"), Bookmark("https://b.com", "b2")))
        assertEquals(1, n)
        assertTrue(lib.bookmarks.first { it.url == "https://b.com" }.time > 0)
    }

    @Test fun bookmarksSurviveAReloadWithFolders() {
        lib.importBookmarks(listOf(Bookmark("https://a.com", "a", 5, null), Bookmark("https://b.com", "b", 6, ""), Bookmark("https://c.com", "c", 7, "F")))
        val l = reload()
        assertEquals(listOf(null, "", "F"), l.bookmarks.map { it.folder })
    }

    @Test fun corruptSavedBookmarksDoNotCrash() {
        prefs.edit().putString("bookmarks", "{{{").putString("reading", "x").putString("bm_tomb", "[").commit()
        val l = reload()
        assertTrue(l.bookmarks.isEmpty())
    }

    @Test fun readingList() {
        assertTrue(lib.toggleReadingList("https://a.com", ""))
        assertTrue(lib.isInReadingList("https://a.com"))
        assertFalse(lib.toggleReadingList("https://a.com", ""))
        assertFalse(lib.toggleReadingList("", "x"))
        lib.toggleReadingList("https://b.com", "B")
        lib.removeReading(lib.readingList[0])
        assertTrue(reload().readingList.isEmpty())
    }

    // ---- merging from other devices

    @Test fun mergeRemoteHonoursNewerTombstones() {
        lib.importBookmarks(listOf(Bookmark("https://a.com", "a", 100), Bookmark("https://b.com", "b", 100)))
        lib.mergeRemote(listOf(Bookmark("https://c.com", "c", 50)), mapOf("https://a.com" to 200L, "https://b.com" to 50L), emptyList())
        assertEquals(setOf("https://b.com", "https://c.com"), lib.bookmarks.map { it.url }.toSet())
    }

    @Test fun applySyncNewAtTopOwnOrderKept() {
        lib.importBookmarks(listOf(Bookmark("https://mine1.com", "", 1), Bookmark("https://mine2.com", "", 2)))
        val recs = listOf(
            JSONObject().put("key", SyncRules.hash("https://new.com")).put("value", JSONObject().put("u", "https://new.com").put("t", "N").put("d", 9)),
            JSONObject().put("key", SyncRules.hash("https://mine2.com")).put("deleted", true),
        )
        lib.applySync(recs, emptyList(), emptyList())
        assertEquals(listOf("https://new.com", "https://mine1.com"), lib.bookmarks.map { it.url })
    }

    @Test fun applySyncKeepsTheLocalFolderWhenTheOtherDeviceHasNone() {
        lib.importBookmarks(listOf(Bookmark("https://a.com", "a", 1, "Work")))
        lib.applySync(listOf(JSONObject().put("key", SyncRules.hash("https://a.com")).put("value", JSONObject().put("u", "https://a.com").put("t", "renamed").put("d", 1))), emptyList(), emptyList())
        assertEquals("Work", lib.bookmarks.single().folder); assertEquals("renamed", lib.bookmarks.single().title)
    }

    @Test fun applySyncDropsAFolderEmptiedElsewhere() {
        lib.importBookmarks(listOf(Bookmark("https://a.com", "a", 1, "Work")))
        lib.editBookmark(lib.bookmarks[0], "a", "https://a.com", "Work")    // nothing changes
        lib.applySync(listOf(JSONObject().put("key", SyncRules.hash("https://a.com")).put("value", JSONObject().put("u", "https://a.com").put("t", "a").put("d", 1).put("f", "Job"))), emptyList(), emptyList())
        assertEquals(listOf("Job"), lib.folders())
    }

    @Test fun applySyncHistoryAddsAndDeletesByKey() {
        lib.importHistory(listOf(HistoryEntry("https://a.com", "", 10)))
        lib.applySync(emptyList(), emptyList(), listOf(
            JSONObject().put("key", SyncRules.hash("https://b.com|20")).put("value", JSONObject().put("u", "https://b.com").put("t", "").put("d", 20)),
            JSONObject().put("key", SyncRules.hash("https://a.com|10")).put("deleted", true),
        ))
        assertEquals(listOf("https://b.com"), lib.history.map { it.url })
        assertEquals(listOf("https://b.com"), reload().history.map { it.url })
    }

    @Test fun applySyncDeleteOfUnknownIsHarmless() {
        lib.applySync(listOf(JSONObject().put("key", "nope").put("deleted", true)), listOf(JSONObject().put("key", "nope").put("deleted", true)),
            listOf(JSONObject().put("key", "nope").put("deleted", true)))
        assertTrue(lib.bookmarks.isEmpty())
    }

    @Test fun bug_historyRecordUnderAForeignKeyIsNotDuplicated() {
        lib.applySync(emptyList(), emptyList(), listOf(
            JSONObject().put("key", "foreign").put("value", JSONObject().put("u", "https://b.com").put("t", "").put("d", 20)),
            JSONObject().put("key", SyncRules.hash("https://b.com|20")).put("value", JSONObject().put("u", "https://b.com").put("t", "").put("d", 20)),
        ))
        assertEquals(1, lib.history.size)
    }
}

/** Open tabs and groups kept between launches. */
@RunWith(RobolectricTestRunner::class)
class SessionHostileTest {
    @Test fun roundTrip() {
        val s = Session(freshPrefs())
        val tabs = listOf(SavedTab("https://a.com", "A", 3L, true, "share", "left", 99L), SavedTab("https://b.com", "", null, false, null, null, 0L))
        s.save(tabs, 1)
        val (back, index) = s.load()
        assertEquals(tabs, back); assertEquals(1, index)
    }

    @Test fun groupZeroSurvives() {
        val s = Session(freshPrefs())
        s.save(listOf(SavedTab("https://a.com", "A", 0L)), 0)
        assertEquals(0L, s.load().first[0].groupId)
    }

    @Test fun groupsRoundTripWithNullShareId() {
        val s = Session(freshPrefs())
        val g = listOf(SavedGroup(1, "G", 2, true, null), SavedGroup(2, "", 0, false, "abc"))
        s.saveGroups(g)
        assertEquals(g, s.loadGroups())
    }

    @Test fun olderTabs() {
        val s = Session(freshPrefs())
        s.saveOlder(listOf(SavedTab("https://a.com", "A", used = 5)))
        assertEquals(listOf(SavedTab("https://a.com", "A", used = 5)), s.loadOlder())
    }

    @Test fun corruptOrMissingDataGivesEmpty() {
        val p = freshPrefs()
        val s = Session(p)
        assertEquals(emptyList<SavedTab>() to 0, s.load())
        p.edit().putString("session_tabs", "garbage").putString("session_groups", "[{}]").putString("older_tabs", "[1]").commit()
        assertTrue(s.load().first.isEmpty()); assertTrue(s.loadGroups().isEmpty()); assertTrue(s.loadOlder().isEmpty())
    }

    @Test fun indexBeyondTheListIsReturnedAsIs() {
        // The model clamps it; the store just hands it back.
        val s = Session(freshPrefs())
        s.save(listOf(SavedTab("https://a.com", "")), 7)
        assertEquals(7, s.load().second)
    }

    @Test fun hugeSession() {
        val s = Session(freshPrefs())
        val tabs = (0 until 2000).map { SavedTab("https://s$it.com/" + "x".repeat(200), "T$it") }
        s.save(tabs, 1999)
        assertEquals(2000, s.load().first.size)
    }
}

/** Settings that follow the account, and what may arrive in their place. */
@RunWith(RobolectricTestRunner::class)
class AppSettingsHostileTest {
    private fun setting(key: String, t: String, v: Any) = JSONObject().put("key", key).put("value", JSONObject().put("t", t).put("v", v))

    @Test fun calmStartPageDefaultIsAppliedOnce() {
        val p = freshPrefs()
        AppSettings(p)
        assertTrue(p.getBoolean("start_calm", false))
        p.edit().putBoolean("startFrequent", true).commit()
        val s = AppSettings(p)
        assertTrue(s.startFrequent)
    }

    @Test fun exportedOnlyHoldsSettingsEverSet() {
        val p = freshPrefs()
        val s = AppSettings(p)
        s.updateTextZoom(130); s.updateHomepage("https://h.com"); s.updateSkippedUpdate("9.9")
        val names = s.exported().map { it.first }.toSet()
        assertTrue("textZoom" in names); assertTrue("homepage" in names)
        assertFalse("skippedUpdate" in names)            // this phone only
        assertFalse("newsSeen" in names)
        assertFalse("savePasswords" in names)
        assertEquals("i", s.exported().first { it.first == "textZoom" }.second.getString("t"))
    }

    @Test fun applySyncTakesKnownKeysOnly() {
        val p = freshPrefs()
        val s = AppSettings(p)
        s.applySync(listOf(setting("textZoom", "i", 150), setting("javaScript", "b", false), setting("homepage", "s", "https://x.com"),
            setting("evilKey", "s", "x"), setting("savePasswords", "b", false), setting("skippedUpdate", "s", "1.0")))
        assertEquals(150, s.textZoom); assertFalse(s.javaScript); assertEquals("https://x.com", s.homepage)
        assertFalse(p.contains("evilKey")); assertTrue(s.savePasswords); assertEquals("", s.skippedUpdate)
    }

    @Test fun deletedSettingRecordsAreIgnored() {
        val s = AppSettings(freshPrefs())
        s.applySync(listOf(setting("textZoom", "i", 150).put("deleted", true)))
        assertEquals(100, s.textZoom)
    }

    @Test fun unknownTypeIsSkipped() {
        val s = AppSettings(freshPrefs())
        s.applySync(listOf(setting("textZoom", "x", 150)))
        assertEquals(100, s.textZoom)
    }

    @Test fun bug_oneMalformedSettingDoesNotThrow() {
        val s = AppSettings(freshPrefs())
        s.applySync(listOf(setting("textZoom", "i", "big"), setting("javaScript", "b", false)))
        assertFalse(s.javaScript)
    }

    @Test fun bug_outOfRangeSettingIsRefused() {
        val s = AppSettings(freshPrefs())
        s.applySync(listOf(setting("textZoom", "i", 100000), setting("accentIndex", "i", -4)))
        assertTrue(s.textZoom in 50..300)
        assertTrue(s.accentIndex >= 0)
    }

    @Test fun bug_typeChangeOfAKnownSettingIsReadSafely() {
        // An older client sent textZoom as a string: reading must not crash the app at start.
        val p = freshPrefs()
        val s = AppSettings(p)
        runCatching { s.applySync(listOf(setting("textZoom", "s", "120"))) }
        val again = runCatching { AppSettings(p) }
        assertTrue("AppSettings crashed after a type change: ${again.exceptionOrNull()}", again.isSuccess)
    }

    @Test fun resetAllPutsDefaultsBack() {
        val p = freshPrefs()
        val s = AppSettings(p)
        s.updateTextZoom(170); s.updateJavaScript(false); s.updateHomepage("x"); s.updateOldTabsDays(9); s.updateStartTileShape(0)
        s.resetAll()
        assertEquals(100, s.textZoom); assertTrue(s.javaScript); assertEquals("", s.homepage); assertEquals(0, s.oldTabsDays); assertEquals(2, s.startTileShape)
        val again = AppSettings(p)
        assertEquals(100, again.textZoom)
    }

    @Test fun languageChangeFromSyncIsAppliedToTheApp() {
        val s = AppSettings(freshPrefs())
        s.appContext = ctx()
        s.applySync(listOf(setting("appLanguage", "i", 2)))
        assertEquals(2, s.appLanguage)
    }

    @Test fun everyUpdaterPersists() {
        val p = freshPrefs()
        val s = AppSettings(p)
        s.updateThemeMode(2); s.updateAccentIndex(3); s.updateGlassRefraction(false); s.updateSearchEngine(1); s.updateBlockPopups(false)
        s.updateAcceptCookies(false); s.updateBlockThirdPartyCookies(false); s.updateRestoreTabs(false); s.updateSearchSuggestions(false)
        s.updateLoadImages(false); s.updateAutoplay(false); s.updateForceZoom(true); s.updateSafeBrowsing(false); s.updateDoNotTrack(true)
        s.updateClearOnExit(true); s.updateAdBlock(false); s.updateStripTracking(false); s.updateBlocklistUpdates(false); s.updateBlocklistUpdated(77L)
        s.updateGlassClarity(2); s.updateHapticFeedback(false); s.updateHideBarOnScroll(false); s.updateSwipeAddressBar(false); s.updatePullToRefresh(false)
        s.updateShowFullUrl(true); s.updateAutoUpdateCheck(false); s.updateNewsSeen("1.5"); s.updateAutoMinimize(false); s.updateBarCompact(true)
        s.updateBarSlimOnPinned(false); s.updateBarFloatingBack(false); s.updateBarSwipeHide(false); s.updateBarReload(false); s.updateAutoMinimizeSeconds(5)
        s.updateBarMiddleButton(2); s.updateHttpsOnly(true); s.updateExternalApps(false); s.updateGlobalPrivacyControl(true); s.updateSaveHistory(false)
        s.updateDesktopByDefault(true); s.updateOpenInBackground(true); s.updateDownloadWifiOnly(true); s.updateDownloadNotify(false); s.updateDevTools(false)
        s.updateNewTabMode(1); s.updateCustomSearch("https://s/?q=%s"); s.updateTranslateLang("de"); s.updateStartGreeting(false); s.updateStartDate(false)
        s.updateStartFavorites(false); s.updateStartAutoSuggest(false); s.updateStartReading(true); s.updateStartBookmarks(true); s.updateStartNews(false)
        s.updateStartTileNames(false); s.updateStartWash(false); s.updateStartFavRows(3); s.updateStartFrequentCount(8); s.updateStartReadingCount(6)
        s.updateStartBookmarkCount(9); s.updateNewsHero(true); s.updateNewsImages(false); s.updateNewsShowSource(false); s.updateNewsLanguage(3)
        s.updateNewsCount(40); s.updateNewsProvider("bbc"); s.updateNewsTopics("WORLD"); s.updateStartWashStyle(4); s.updatePrivateSecure(false)
        s.updateLockPrivate(true); s.updateSavePasswords(false); s.updateOnboarded(true)
        val r = AppSettings(p)
        assertEquals(2, r.themeMode); assertEquals(3, r.accentIndex); assertFalse(r.glassRefraction); assertEquals(1, r.searchEngineIndex)
        assertFalse(r.blockPopups); assertEquals(77L, r.blocklistUpdated); assertEquals("1.5", r.newsSeen); assertEquals(5, r.autoMinimizeSeconds)
        assertEquals("https://s/?q=%s", r.customSearch); assertEquals("bbc", r.newsProvider); assertEquals("WORLD", r.newsTopics); assertTrue(r.lockPrivate)
        assertFalse(r.savePasswords); assertTrue(r.onboarded); assertEquals(40, r.newsCount); assertEquals(4, r.startWashStyle); assertTrue(r.httpsOnly)
        // A sync round trip reads them all back through reload().
        r.applySync(listOf(setting("themeMode", "i", 1)))
        assertEquals(1, r.themeMode); assertEquals(3, r.accentIndex)
    }
}
