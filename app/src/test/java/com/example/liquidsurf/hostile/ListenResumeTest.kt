package com.example.liquidsurf.hostile

import com.example.liquidsurf.web.SpeechQueue
import com.example.liquidsurf.web.SpeechState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Next-10: Listen carries on from where it was after a new speed or a pause, never from the beginning. */
class ListenResumeTest {
    private val chunks = listOf("The first passage has several words in it.", "The second one.", "And a third.")

    @Test fun new_speed_carries_on_from_the_current_word() {
        val q = SpeechQueue(chunks)
        q.start(); q.started(0); q.progress(0, 14)              // inside "passage"
        val plan = q.plan()
        assertEquals(Triple(0, 10, "passage has several words in it."), plan.first())   // back to the word's start
        assertEquals(listOf(1, 2), plan.drop(1).map { it.first })
        assertEquals(0, plan.drop(1).first().second)
    }

    @Test fun later_passages_and_their_offsets() {
        val q = SpeechQueue(chunks)
        q.start(); q.started(1); q.progress(1, 4)               // at "second"
        assertEquals(Triple(1, 4, "second one."), q.plan().first())
        // A restarted part reports offsets from where it started: "passage…" started at 10, the engine says 8 → 18 ("has").
        val r = SpeechQueue(chunks); r.start(); r.started(0, 10); r.progress(0, 10 + 8)
        assertEquals(Triple(0, 18, "has several words in it."), r.plan().first())
    }

    @Test fun pause_and_resume_keep_the_place() {
        val q = SpeechQueue(chunks)
        q.start(); q.started(2); q.progress(2, 6)
        q.pause()
        assertEquals(SpeechState.PAUSED, q.state)
        assertEquals(2, q.resume())
        assertEquals(Triple(2, 6, "third."), q.plan().first())
    }

    @Test fun odd_cases() {
        assertTrue(SpeechQueue(emptyList()).plan().isEmpty())
        val q = SpeechQueue(chunks); q.start(); q.progress(0, 999)
        assertEquals(Triple(0, 39, "it."), q.plan().first())     // at the very end of a passage: its last word again
        val w = SpeechQueue(listOf("Word")); w.start(); w.progress(0, 2)
        assertEquals(Triple(0, 0, "Word"), w.plan().first())     // mid-word at the start: the whole word
        q.stop(); assertEquals(0, q.offset)
    }
}
