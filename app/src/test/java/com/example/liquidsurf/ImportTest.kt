package com.example.liquidsurf

import com.example.liquidsurf.data.readImport
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ImportTest {
    private val bookmarks = "<!DOCTYPE NETSCAPE-Bookmark-file-1>\n<DL><p><DT><A HREF=\"https://a.com/\" ADD_DATE=\"1\">A</A></DL>"
    private val history = "{\"Browser History\":[{\"url\":\"https://b.com/\",\"title\":\"B\",\"time_usec\":1000000}]}"

    private fun zip(vararg files: Pair<String, String>): ByteArrayInputStream {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { z -> files.forEach { (n, t) -> z.putNextEntry(ZipEntry(n)); z.write(t.toByteArray()); z.closeEntry() } }
        return ByteArrayInputStream(out.toByteArray())
    }

    @Test fun takeoutWithTranslatedNames() {
        val r = readImport(zip(
            "Takeout/Chrome/Yer \u0130\u015faretleri.html" to bookmarks,
            "Takeout/Chrome/Ge\u00e7mi\u015f.json" to history,
            "Takeout/Chrome/Extensions.json" to "{\"Extensions\":[{\"url\":\"https://c.com/\"}]}",
            "Takeout/archive_browser.html" to "<html><a href=\"https://d.com/\">x</a></html>",
        ))
        assertEquals(listOf("https://a.com/"), r.bookmarks.map { it.url })
        assertEquals(listOf("https://b.com/"), r.history.map { it.url })
    }

    @Test fun singleFiles() {
        assertEquals(1, readImport(ByteArrayInputStream(bookmarks.toByteArray())).bookmarks.size)
        assertEquals(1, readImport(ByteArrayInputStream(history.toByteArray())).history.size)
    }
}
