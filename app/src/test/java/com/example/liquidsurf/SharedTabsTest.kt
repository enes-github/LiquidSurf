package com.example.liquidsurf

import com.example.liquidsurf.data.SharedTabs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Two pretend devices passing records to each other, the way the server would. */
class SharedTabsTest {

    private class T(
        override var url: String,
        override var pinned: Boolean = false,
        override var group: String? = null,
        override var private: Boolean = false,
        override var onScreen: Boolean = false,
    ) : SharedTabs.Tab {
        override var shareId: String? = null
        override var leftGroup: String? = null
        override val title get() = url
    }

    private class Device(private val name: String) : SharedTabs.Board {
        override val tabs = ArrayList<T>()
        override val groups = ArrayList<SharedTabs.Group>()
        private var ids = 0
        /** Key to mark, as of the last sync. */
        val shadow = HashMap<String, Pair<String, String>>()

        override fun newId() = "$name${++ids}"
        override fun add(url: String, title: String) = T(url).also { tabs.add(it) }
        override fun move(tab: SharedTabs.Tab, url: String, title: String) = (tab as T).also { it.url = url }
        override fun close(tab: SharedTabs.Tab) { tabs.remove(tab as T) }
        override fun pin(tab: SharedTabs.Tab, pinned: Boolean) { (tab as T).pinned = pinned }
        override fun put(tab: SharedTabs.Tab, group: String?) { (tab as T).group = group }
        override fun putGroup(group: SharedTabs.Group) { val i = groups.indexOfFirst { it.id == group.id }; if (i < 0) groups.add(group) else groups[i] = group }
        override fun removeGroup(id: String) { groups.removeAll { it.id == id } }

        fun open(url: String, pinned: Boolean = false, group: String? = null) = T(url, pinned, group).also { tabs.add(it) }
        fun group(name: String, vararg urls: String): String {
            val id = newId()
            groups.add(SharedTabs.Group(id, name, 1, false))
            urls.forEach { open(it, group = id) }
            return id
        }

        fun changes(): List<SharedTabs.Incoming> {
            val now = SharedTabs.records(this).associateBy { it.key }
            val out = ArrayList<SharedTabs.Incoming>()
            now.values.filter { shadow[it.key]?.second != it.mark }.forEach { out += SharedTabs.Incoming(it.kind, it.key, it.value) }
            shadow.filterKeys { it !in now }.forEach { (key, was) -> out += SharedTabs.Incoming(was.first, key, SharedTabs.loose(this, was.first, key)) }
            shadow.clear()
            now.values.forEach { shadow[it.key] = it.kind to it.mark }
            return out
        }

        fun take(incoming: List<SharedTabs.Incoming>) {
            SharedTabs.records(this)
            SharedTabs.apply(this, incoming, shadow.keys.toSet())
            val now = SharedTabs.records(this).associateBy { it.key }
            incoming.forEach { r -> val here = now[r.key]; if (here == null) shadow.remove(r.key) else shadow[r.key] = here.kind to here.mark }
        }

        fun picture(): List<String> = tabs.map { t ->
            val g = groups.firstOrNull { it.id == t.group }?.name
            "${t.url}${if (t.pinned) " pinned" else ""}${if (g != null) " in $g" else ""}"
        }.sorted()
    }

    private val phone = Device("p")
    private val desk = Device("d")
    private fun sync(from: Device, to: Device) = to.take(from.changes())
    /** Neither side has anything left to say. */
    private fun settled() { assertTrue(phone.changes().isEmpty()); assertTrue(desk.changes().isEmpty()) }

    @Test fun pinsAndGroupsAppearOnTheOtherDeviceButOrdinaryTabsDoNot() {
        phone.open("mail", pinned = true); phone.group("Work", "a", "b"); phone.open("news")
        sync(phone, desk)
        assertEquals(listOf("a in Work", "b in Work", "mail pinned"), desk.picture())
        settled()
    }

    @Test fun bothSidesKeepTheirOwnOnFirstSync() {
        phone.open("mail", pinned = true); desk.open("code", pinned = true); desk.group("Home", "x", "y")
        sync(phone, desk); sync(desk, phone)
        assertEquals(desk.picture(), phone.picture())
        assertEquals(4, phone.tabs.size)
        settled()
    }

    @Test fun theSamePinAndGroupOnBothAreNotDoubled() {
        phone.open("mail", pinned = true); phone.group("Work", "a", "b")
        desk.open("mail", pinned = true); desk.group("Work", "b", "a")
        sync(phone, desk); sync(desk, phone)
        assertEquals(3, desk.tabs.size); assertEquals(1, desk.groups.size)
        assertEquals(3, phone.tabs.size); assertEquals(1, phone.groups.size)
        settled()
    }

    @Test fun closingAPinClosesItThereToo() {
        phone.open("mail", pinned = true)
        sync(phone, desk)
        phone.tabs.clear()
        sync(phone, desk)
        assertTrue(desk.tabs.isEmpty())
        settled()
    }

    @Test fun unpinningLeavesTheTabAsAnOrdinaryOne() {
        val mail = phone.open("mail", pinned = true)
        sync(phone, desk)
        mail.pinned = false
        sync(phone, desk)
        assertEquals(listOf("mail"), desk.picture())
        settled()
    }

    @Test fun closingAGroupClosesItButUngroupingKeepsTheTabs() {
        phone.group("Work", "a", "b"); val home = phone.group("Home", "x", "y")
        sync(phone, desk)
        phone.tabs.removeAll { it.url == "a" || it.url == "b" }; phone.groups.removeAll { it.name == "Work" }
        phone.tabs.filter { it.group == home }.forEach { it.group = null }; phone.removeGroup(home)
        sync(phone, desk)
        assertEquals(listOf("x", "y"), desk.picture())
        assertTrue(desk.groups.isEmpty())
        settled()
    }

    @Test fun renamingAddingAndRemovingInAGroupFollows() {
        val work = phone.group("Work", "a", "b", "c")
        sync(phone, desk)
        phone.putGroup(SharedTabs.Group(work, "Job", 3, true))
        phone.open("d", group = work)
        phone.tabs.removeAll { it.url == "a" }          // closed
        phone.tabs.first { it.url == "b" }.group = null  // taken out, still open
        sync(phone, desk)
        assertEquals(listOf("b", "c in Job", "d in Job"), desk.picture())
        assertEquals(3, desk.groups.single().color)
        settled()
    }

    @Test fun movingAPinIntoAGroupAndBetweenGroupsDoesNotDoubleOrLoseIt() {
        val mail = phone.open("mail", pinned = true); val a = phone.group("A", "x", "y"); val b = phone.group("B", "z", "w")
        sync(phone, desk)
        mail.pinned = false; mail.group = a
        phone.tabs.first { it.url == "x" }.group = b
        sync(phone, desk)
        assertEquals(listOf("mail in A", "w in B", "x in B", "y in A", "z in B"), desk.picture())
        settled()
    }

    @Test fun thePageOnScreenIsNeverClosedOrReloaded() {
        phone.open("mail", pinned = true); val chat = phone.open("chat", pinned = true)
        sync(phone, desk)
        desk.tabs.forEach { it.onScreen = true }
        phone.tabs.removeAll { it.url == "mail" }
        chat.url = "chat/2"
        sync(phone, desk)
        assertEquals(listOf("chat pinned", "mail"), desk.picture())
        settled()
    }

    @Test fun browsingInAPinnedTabUpdatesTheOtherOne() {
        val mail = phone.open("mail", pinned = true)
        sync(phone, desk)
        mail.url = "mail/inbox"
        sync(phone, desk)
        assertEquals(listOf("mail/inbox pinned"), desk.picture())
        settled()
    }

    @Test fun privateTabsAreNeverShared() {
        phone.open("secret", pinned = true).private = true
        assertTrue(phone.changes().isEmpty())
    }
}
