package com.example.liquidsurf.data

/**
 * Pinned tabs and tab groups are one set shared by all of the account's devices; every other tab
 * belongs to the device it is open on. This is how that set becomes sync records and how records
 * from another device change the tabs here. No Android in it.
 *
 * Records: "ls.pin" (a pinned tab outside any group) and "ls.group" (a group with its tabs).
 */
object SharedTabs {
    const val PIN = "ls.pin"
    const val GROUP = "ls.group"

    interface Tab {
        /** The tab's name across devices, given when it is first shared. */
        var shareId: String?
        /** The shared group it was last part of: tells "taken out of the group" from "closed". */
        var leftGroup: String?
        val url: String
        val title: String
        val pinned: Boolean
        /** The shared id of the group it is in, or null. */
        val group: String?
        val private: Boolean
        /** The page on screen: another device never reloads or closes it. */
        val onScreen: Boolean
        /** [other] stands for the same open tab (a board may make a new stand-in each time it is asked). */
        fun same(other: Tab): Boolean = this === other
    }

    data class Group(val id: String, val name: String, val color: Int, val pinned: Boolean)

    /** The open tabs, as much of them as sharing needs to touch. */
    interface Board {
        val tabs: List<Tab>
        val groups: List<Group>
        fun newId(): String
        /** A new tab that doesn't load until it is shown. */
        fun add(url: String, title: String): Tab
        /** Point a tab that isn't on screen somewhere else. Returns the tab that is there now. */
        fun move(tab: Tab, url: String, title: String): Tab
        fun close(tab: Tab)
        fun pin(tab: Tab, pinned: Boolean)
        fun put(tab: Tab, group: String?)
        fun putGroup(group: Group)
        fun removeGroup(id: String)
    }

    data class Item(val url: String, val title: String, val id: String, val pinned: Boolean = false)

    sealed interface Value
    data class Pin(val url: String, val title: String) : Value
    data class GroupValue(val name: String, val color: Int, val pinned: Boolean, val tabs: List<Item>, val out: List<String> = emptyList()) : Value
    /** No longer shared, but still open where this was decided: keep the tabs, as ordinary ones. */
    data class Loose(val out: List<String> = emptyList()) : Value

    /** A record from the server; [value] is null when it was deleted. */
    data class Incoming(val kind: String, val key: String, val value: Value?)

    /** A record as it is here. [mark] changes when something worth sending does: titles don't count. */
    data class Record(val kind: String, val key: String, val value: Value, val mark: String)

    private fun shareable(t: Tab) = !t.private && t.url.isNotBlank()

    fun records(board: Board): List<Record> {
        val tabs = board.tabs.filter(::shareable)
        tabs.filter { (it.pinned || it.group != null) && it.shareId == null }.forEach { it.shareId = board.newId() }
        val out = ArrayList<Record>()
        for (t in tabs) if (t.group == null && t.pinned) {
            out += Record(PIN, t.shareId!!, Pin(t.url, t.title), t.url)
        }
        val grouped = tabs.groupBy { it.group }
        for (g in board.groups) {
            val members = grouped[g.id] ?: continue
            members.forEach { it.leftGroup = g.id }
            val items = members.map { Item(it.url, it.title, it.shareId!!, it.pinned) }
            val mark = "${g.name}\n${g.color}\n${g.pinned}\n" + items.joinToString("\n") { "${it.id} ${it.pinned} ${it.url}" }
            out += Record(GROUP, g.id, GroupValue(g.name, g.color, g.pinned, items, taken(tabs, g.id)), mark)
        }
        return out
    }

    private fun taken(tabs: List<Tab>, group: String) =
        tabs.filter { it.leftGroup == group && it.group != group }.mapNotNull { it.shareId }

    /** What to say about a record that is gone from here: null means its tabs were closed. */
    fun loose(board: Board, kind: String, key: String): Loose? {
        val tabs = board.tabs.filter(::shareable)
        return if (kind == PIN) Loose().takeIf { tabs.any { it.shareId == key && !it.pinned && it.group == null } }
        else taken(tabs, key).takeIf { it.isNotEmpty() }?.let { Loose(it) }
    }

    /**
     * Takes in other devices' changes. [synced] are the keys this device already shares with the
     * server: anything else here that looks the same as an incoming record is that record.
     */
    fun apply(board: Board, incoming: List<Incoming>, synced: Set<String>) {
        val claimed = HashSet<String>()          // tab ids some record wants kept where it put them
        val dropped = LinkedHashSet<String>()    // tab ids that left a group: closed unless claimed
        // Looked up by id and by group instead of going through every tab for every one (a hundred tabs arrive at once).
        val here = board.tabs.filter { !it.private }
        val ids = HashMap<String, Tab>()
        fun index() { ids.clear(); board.tabs.forEach { t -> if (!t.private) t.shareId?.let { ids.putIfAbsent(it, t) } } }
        here.forEach { t -> t.shareId?.let { ids.putIfAbsent(it, t) } }
        val grouped = here.groupBy { it.group }
        fun byId(id: String) = ids[id]

        fun place(id: String, url: String, title: String): Tab {
            claimed += id
            val tab = byId(id) ?: return board.add(url, title).also { it.shareId = id; ids[id] = it }
            return if (tab.url != url && !tab.onScreen) board.move(tab, url, title).also { ids[id] = it } else tab
        }

        // Groups first: a tab that moved from a pin into a group is then already where it belongs.
        for (r in incoming.filter { it.kind == GROUP }) {
            val value = r.value
            // As they are now: one that an earlier record moved away, or pointed elsewhere, isn't a member any more.
            val members = grouped[r.key].orEmpty().filter { it.group == r.key && (it.shareId == null || ids[it.shareId!!]?.same(it) == true) }
            if (value is GroupValue) {
                if (board.groups.none { it.id == r.key } && adoptGroup(board, r.key, value, synced)) index()
                board.putGroup(Group(r.key, value.name, value.color, value.pinned))
                for (item in value.tabs) {
                    val tab = place(item.id, item.url, item.title)
                    board.put(tab, r.key)
                    tab.leftGroup = r.key
                    board.pin(tab, item.pinned)
                }
                val listed = value.tabs.mapTo(HashSet()) { it.id }
                for (tab in members) {
                    val id = tab.shareId ?: continue        // added here and not sent yet
                    if (id in listed || tab.url.isBlank()) continue
                    board.put(tab, null)
                    tab.leftGroup = null
                    if (id !in value.out) dropped += id
                }
            } else {
                val keep = (value as? Loose)?.out?.toHashSet()
                for (tab in members) {
                    board.put(tab, null)
                    tab.leftGroup = null
                    val id = tab.shareId ?: continue
                    if (keep != null && id in keep) claimed += id else dropped += id
                }
                board.removeGroup(r.key)
            }
        }

        for (r in incoming.filter { it.kind == PIN }) {
            val value = r.value
            if (value is Pin) {
                if (byId(r.key) == null) {
                    board.tabs.firstOrNull { it.pinned && it.group == null && !it.private && it.url == value.url && it.shareId?.let { id -> id in synced } != true }
                        ?.let { it.shareId = r.key; index() }
                }
                val tab = place(r.key, value.url, value.title)
                board.put(tab, null)
                board.pin(tab, true)
            } else {
                val tab = byId(r.key)?.takeIf { it.group == null && it.pinned } ?: continue
                board.pin(tab, false)
                if (value == null) dropped += r.key
            }
        }

        for (id in dropped) {
            if (id in claimed) continue
            val tab = byId(id) ?: continue
            // The page being looked at stays, as an ordinary tab of this device.
            if (tab.onScreen) board.pin(tab, false) else board.close(tab)
        }
    }

    /** A group made here before sharing, with the same name and pages: use the other device's id. */
    private fun adoptGroup(board: Board, id: String, value: GroupValue, synced: Set<String>): Boolean {
        val urls = value.tabs.map { it.url }.sorted()
        val twin = board.groups.firstOrNull { g ->
            g.id !in synced && g.name == value.name && board.tabs.filter { it.group == g.id }.map { it.url }.sorted() == urls
        } ?: return false
        val members = board.tabs.filter { it.group == twin.id }
        board.putGroup(Group(id, value.name, value.color, value.pinned))
        val free = value.tabs.toMutableList()
        for (tab in members) {
            free.firstOrNull { it.url == tab.url }?.let { tab.shareId = it.id; free.remove(it) }
            board.put(tab, id)
        }
        board.removeGroup(twin.id)
        return true
    }
}
