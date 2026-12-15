package com.example.liquidsurf.web

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONTokener
import java.util.Locale

/** Where reading aloud is: nothing, reading, or paused part way (Resume carries on from the same passage). */
enum class SpeechState { IDLE, PLAYING, PAUSED }

/**
 * The passages of a text read aloud, and which one is being read: so Pause can stop and Resume (or a new speed)
 * start again from that passage. Pure, so it can be tested.
 */
class SpeechQueue(val chunks: List<String>) {
    var index = 0
        private set
    var state = SpeechState.IDLE
        private set

    /** How far into passage [index] reading has got (characters, from the engine's word callbacks). */
    var offset = 0
        private set

    fun start(): Int { index = 0; offset = 0; state = if (chunks.isEmpty()) SpeechState.IDLE else SpeechState.PLAYING; return index }
    /** A passage began (the engine's callback): reading is at [i], from character [from] of it. */
    fun started(i: Int, from: Int = 0) { if (state == SpeechState.PLAYING && i in chunks.indices) { index = i; offset = from.coerceIn(0, chunks[i].length) } }
    /** The engine is about to say the word at character [at] of passage [i]. */
    fun progress(i: Int, at: Int) { if (state == SpeechState.PLAYING && i == index && i in chunks.indices) offset = at.coerceIn(0, chunks[i].length) }

    /**
     * Where to carry on (after a new speed, a pause): the current passage from the start of the word being read,
     * then the rest. Each item is (passage index, character it starts at, text).
     */
    fun plan(): List<Triple<Int, Int, String>> {
        if (chunks.isEmpty() || index !in chunks.indices) return emptyList()
        val c = chunks[index]
        var at = offset.coerceIn(0, c.length)
        while (at > 0 && !c[at - 1].isWhitespace()) at--
        val first = c.substring(at).trimStart()
        val start = c.length - first.length
        val out = ArrayList<Triple<Int, Int, String>>()
        if (first.isNotEmpty()) out += Triple(index, start, first)
        for (k in index + 1 until chunks.size) out += Triple(k, 0, chunks[k])
        return out
    }
    /** A passage ended; after the last one reading is over. */
    fun finished(i: Int) { if (state == SpeechState.PLAYING && i >= chunks.lastIndex) state = SpeechState.IDLE }
    fun pause() { if (state == SpeechState.PLAYING) state = SpeechState.PAUSED }
    /** Carry on: the passage to read from, or -1 when there is nothing to resume. */
    fun resume(): Int { if (state != SpeechState.PAUSED) return -1; state = SpeechState.PLAYING; return index }
    fun stop() { state = SpeechState.IDLE; index = 0; offset = 0 }

    companion object {
        /** A text cut into passages of at most [max] characters, at sentence ends where it can. */
        fun chunksOf(text: String, max: Int = 400): List<String> {
            val out = ArrayList<String>()
            val sentences = text.replace(Regex("\\s+"), " ").trim().split(Regex("(?<=[.!?。！？])\\s+"))
            val cur = StringBuilder()
            for (s in sentences) {
                if (s.isEmpty()) continue
                if (cur.isNotEmpty() && cur.length + 1 + s.length > max) { out += cur.toString(); cur.clear() }
                if (s.length > max) { s.chunked(max).forEach { out += it }; continue }
                if (cur.isNotEmpty()) cur.append(' ')
                cur.append(s)
            }
            if (cur.isNotEmpty()) out += cur.toString()
            return out
        }
    }
}

/**
 * "Listen to this page": reads the page's text aloud with the device's voice, with Pause / Resume, Stop and a speed.
 * One state for every place that shows it (the Reader's Aa sheet, the menu, the toolbar button).
 */
object PageSpeaker {
    val SPEEDS = listOf(0.75f, 1f, 1.25f, 1.5f, 2f)

    var state by mutableStateOf(SpeechState.IDLE)
        private set
    /** Reading speed (1 = normal). */
    var rate by mutableFloatStateOf(1f)
        private set
    val speaking: Boolean get() = state != SpeechState.IDLE

    private var tts: TextToSpeech? = null
    private var ready = false
    private var pending: (() -> Unit)? = null
    private var queue = SpeechQueue(emptyList())
    private var lang = "en"

    private fun ensure(context: Context, onReady: () -> Unit) {
        if (ready) { onReady(); return }
        pending = onReady
        if (tts != null) return
        tts = TextToSpeech(context.applicationContext) { status ->
            ready = status == TextToSpeech.SUCCESS
            if (ready) {
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    // Utterances are named "g<gen>:<passage>:<start>"; callbacks from speech that was replaced (a new speed,
                    // a pause) carry an older generation and are ignored, so they can't reset the place.
                    override fun onStart(id: String?) { parse(id)?.let { (g, k, from) -> main { if (g == gen) queue.started(k, from) } } }
                    override fun onRangeStart(id: String?, start: Int, end: Int, frame: Int) {
                        parse(id)?.let { (g, k, from) -> main { if (g == gen) queue.progress(k, from + start) } }
                    }
                    override fun onDone(id: String?) { parse(id)?.let { (g, k, _) -> main { if (g == gen) { queue.finished(k); state = queue.state } } } }
                    override fun onStop(id: String?, interrupted: Boolean) {}
                    @Deprecated("Deprecated in Java") override fun onError(id: String?) { parse(id)?.let { (g, _, _) -> main { if (g == gen) { queue.stop(); state = queue.state } } } }
                })
                pending?.invoke()
            }
            pending = null
        }
    }

    private fun main(block: () -> Unit) = android.os.Handler(android.os.Looper.getMainLooper()).post(block)

    /** Which speech the engine's callbacks belong to (raised whenever reading is started again). */
    private var gen = 0

    private fun parse(id: String?): Triple<Int, Int, Int>? {
        val p = id?.removePrefix("g")?.split(':') ?: return null
        if (p.size != 3) return null
        return Triple(p[0].toIntOrNull() ?: return null, p[1].toIntOrNull() ?: return null, p[2].toIntOrNull() ?: return null)
    }

    /** Speaks [items] (passage, start, text) from the first, replacing whatever was being said. */
    private fun speak(items: List<Triple<Int, Int, String>>) {
        val engine = tts ?: return
        runCatching { engine.language = Locale(lang) }
        runCatching { engine.setSpeechRate(rate) }
        val g = ++gen
        engine.stop()
        items.forEachIndexed { n, (k, from, text) ->
            engine.speak(text, if (n == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, null, "g$g:$k:$from")
        }
    }

    private fun speakFrom(i: Int) = speak((i until queue.chunks.size).map { Triple(it, 0, queue.chunks[it]) })

    /** Carry on where reading was: the word it had reached, not the start of the passage. */
    private fun carryOn() = speak(queue.plan())

    /** Reads [tab] from the start. */
    fun start(tab: BrowserTab, context: Context, language: String) {
        lang = language
        tab.webView.evaluateJavascript(
            "(function(){var r=document.getElementById('ls-reader');var a=r||document.querySelector('article,main,[role=main]');return ((a&&a.innerText.length>400)?a:document.body).innerText.slice(0,60000)})()",
        ) { raw ->
            val text = runCatching { JSONTokener(raw ?: "").nextValue() as? String }.getOrNull()?.trim().orEmpty()
            if (text.isBlank()) return@evaluateJavascript
            ensure(context) {
                queue = SpeechQueue(SpeechQueue.chunksOf(text))
                speakFrom(queue.start())
                state = queue.state
            }
        }
    }

    fun pause() { queue.pause(); gen++; runCatching { tts?.stop() }; state = queue.state }

    fun resume() { val i = queue.resume(); if (i >= 0) carryOn(); state = queue.state }

    fun stop() { queue.stop(); gen++; runCatching { tts?.stop() }; state = queue.state }

    /** The menu's and toolbar's one button: start, pause or resume. */
    fun toggle(tab: BrowserTab, context: Context, language: String) = when (state) {
        SpeechState.IDLE -> start(tab, context, language)
        SpeechState.PLAYING -> pause()
        SpeechState.PAUSED -> resume()
    }

    /** A new speed; while reading, it carries on at the new speed from the word it had reached. */
    fun changeRate(r: Float) {
        rate = r.coerceIn(SPEEDS.first(), SPEEDS.last())
        if (state == SpeechState.PLAYING) carryOn()
    }

    fun stepRate(dir: Int): Float {
        val i = SPEEDS.indexOfFirst { it >= rate - 0.001f }.coerceAtLeast(0)
        return SPEEDS[(i + dir).coerceIn(0, SPEEDS.lastIndex)]
    }
}
