package com.example.liquidsurf.hostile

import com.example.liquidsurf.ui.Languages
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

/** Next-10: "System language" follows the phone's own language even right after a per-app language was set. */
class SystemLanguageTest {
    @After fun reset() { Languages.systemLanguage = null }

    @Test fun system_choice_uses_the_phones_language() {
        Languages.systemLanguage = { "de" }
        assertEquals("de", Languages.effective(0))
        Languages.systemLanguage = { "fr" }            // not one of ours: English
        assertEquals("en", Languages.effective(0))
    }

    @Test fun a_chosen_language_wins_and_a_broken_provider_falls_back() {
        Languages.systemLanguage = { "de" }
        assertEquals("tr", Languages.effective(2)); assertEquals("en", Languages.effective(1))
        Languages.systemLanguage = { throw IllegalStateException() }
        assertEquals(true, Languages.effective(0) in listOf("en", "tr", "de", "es"))
        Languages.systemLanguage = { "" }
        assertEquals(true, Languages.effective(0) in listOf("en", "tr", "de", "es"))
        Languages.systemLanguage = { "es" }
        assertEquals("es", Languages.effective(99))      // an unknown setting counts as "System"
    }
}
