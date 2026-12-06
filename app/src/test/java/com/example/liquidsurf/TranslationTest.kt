package com.example.liquidsurf

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Catches visible English strings that have no Turkish / German / Spanish entry (they would silently stay English). */
class TranslationTest {
    private val ui = File("src/main/java/com/example/liquidsurf/ui")
    private val literal = "\"([^\"\\\$]*)\""

    @Test fun visibleStringsAreTranslated() {
        val dictionary = File(ui, "I18n.kt").readText()
        val keys = Regex("""\be\(""" + literal).findAll(dictionary).map { it.groupValues[1] }.toSet()
        val calls = Regex("""\b(?:Text|GroupLabel|Note|ToggleRow|ActionRow|ValueRow)\(\s*""" + literal)
        val brandOrData = setOf("LiquidSurf", "SHA-1", "Android", "G", "Updates come from GitHub Releases (", "?", "•", "✕")
        val missing = ui.listFiles().orEmpty().filter { it.extension == "kt" && it.name != "I18n.kt" }
            .flatMap { f -> calls.findAll(f.readText()).map { it.groupValues[1] }.toList() }
            .filter { it.any(Char::isLetter) && it !in brandOrData && it !in keys && !it.endsWith("\\") }
            .distinct()
        assertTrue("Missing translations:\n" + missing.joinToString("\n"), missing.isEmpty())
    }
}
