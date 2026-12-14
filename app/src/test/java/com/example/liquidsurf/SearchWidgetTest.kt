package com.example.liquidsurf

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The widget lists the Start Page's favourites in the same order, and skips anything it can't open. */
class SearchWidgetTest {
    @Test fun ordersByStartPageCell() {
        val raw = """[{"n":"C","u":"https://c.com","s":5},{"n":"A","u":"https://a.com","s":0},{"n":"B","u":"https://b.com","s":2}]"""
        assertEquals(listOf("A", "B", "C"), SearchWidget.parseFavorites(raw).map { it.first })
    }

    @Test fun unplacedFavouritesGoLast() {
        val raw = """[{"n":"Loose","u":"https://x.com","s":-1},{"n":"Placed","u":"https://y.com","s":3},{"n":"Old","u":"https://z.com"}]"""
        assertEquals("Placed", SearchWidget.parseFavorites(raw).first().first)
    }

    @Test fun skipsWhatIsNotAWebAddress() {
        val raw = """[{"n":"Bad","u":"javascript:alert(1)","s":0},{"n":"Good","u":"https://ok.com","s":1}]"""
        assertEquals(listOf("Good"), SearchWidget.parseFavorites(raw).map { it.first })
    }

    @Test fun brokenOrMissingDataGivesNothing() {
        assertTrue(SearchWidget.parseFavorites(null).isEmpty())
        assertTrue(SearchWidget.parseFavorites("not json").isEmpty())
        assertTrue(SearchWidget.parseFavorites("[]").isEmpty())
    }

    @Test fun keepsTheNameTheUserGave() {
        assertEquals("My mail", SearchWidget.label("  My mail ", "https://mail.example.com"))
    }
}
