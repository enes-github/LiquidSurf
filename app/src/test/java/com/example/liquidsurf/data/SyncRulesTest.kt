package com.example.liquidsurf.data

import com.example.liquidsurf.data.SyncRules.Local
import com.example.liquidsurf.data.SyncRules.Shadow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncRulesTest {
    private val bookmark = SyncRules.id("ls.bookmark", "a")
    private val setting = SyncRules.id("ls.setting", "themeMode")

    @Test fun serverWinsOnFirstContact() = assertTrue(SyncRules.accepts(Local("mine"), null))

    @Test fun anUnsentChangeIsNotOverwritten() {
        assertFalse(SyncRules.accepts(Local("edited"), Shadow("old")))
        assertTrue(SyncRules.accepts(Local("old"), Shadow("old")))
    }

    @Test fun anUnsentDeletionIsNotUndone() = assertFalse(SyncRules.accepts(null, Shadow("old")))

    @Test fun onlyChangesAreSent() {
        val c = SyncRules.changes(mapOf(bookmark to Local("1"), setting to Local("new")), mapOf(bookmark to Shadow("1"), setting to Shadow("old")), 0)
        assertEquals(listOf(setting), c.send)
        assertTrue(c.remove.isEmpty())
    }

    @Test fun aMissingBookmarkIsADeletionButAMissingSettingIsNot() {
        val c = SyncRules.changes(emptyMap(), mapOf(bookmark to Shadow("1"), setting to Shadow("2")), 0)
        assertEquals(listOf(bookmark), c.remove)
    }

    @Test fun historyThatFellOffTheEndIsKeptOnTheServer() {
        val old = SyncRules.id("ls.history", "old")
        val recent = SyncRules.id("ls.history", "recent")
        val c = SyncRules.changes(emptyMap(), mapOf(old to Shadow("1", 100), recent to Shadow("2", 900)), 500)
        assertEquals(listOf(recent), c.remove)
        assertEquals(listOf(old), c.forget)
    }
}
