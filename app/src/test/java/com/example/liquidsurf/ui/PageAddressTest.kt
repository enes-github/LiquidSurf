package com.example.liquidsurf.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class PageAddressTest {
    @Test fun keepsThePath() {
        assertEquals("github.com/enes-github", pageAddress("https://www.github.com/enes-github/"))
        assertEquals("example.com", pageAddress("https://example.com/#top"))
    }
}
