package com.example.liquidsurf.web

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONTokener
import java.util.Locale

/** "Listen to this page": reads the page's text aloud with the device's text-to-speech voice. */
object PageSpeaker {
    var speaking by mutableStateOf(false)
        private set
    private var tts: TextToSpeech? = null
    private var ready = false
    private var pending: (() -> Unit)? = null

    private fun ensure(context: Context, onReady: () -> Unit) {
        if (ready) { onReady(); return }
        pending = onReady
        if (tts != null) return
        tts = TextToSpeech(context.applicationContext) { status ->
            ready = status == TextToSpeech.SUCCESS
            if (ready) {
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(id: String?) {}
                    override fun onDone(id: String?) { if (id == "last") speaking = false }
                    @Deprecated("Deprecated in Java") override fun onError(id: String?) { speaking = false }
                })
                pending?.invoke()
            }
            pending = null
        }
    }

    fun stop() { tts?.stop(); speaking = false }

    fun toggle(tab: BrowserTab, context: Context, lang: String) {
        if (speaking) { stop(); return }
        tab.webView.evaluateJavascript(
            "(function(){var a=document.querySelector('article,main,[role=main]');return ((a&&a.innerText.length>400)?a:document.body).innerText.slice(0,24000)})()",
        ) { raw ->
            val text = runCatching { JSONTokener(raw ?: "").nextValue() as? String }.getOrNull()?.trim().orEmpty()
            if (text.isBlank()) return@evaluateJavascript
            ensure(context) {
                val engine = tts ?: return@ensure
                runCatching { engine.language = Locale(lang) }
                val chunks = text.chunked(3000)
                chunks.forEachIndexed { i, part ->
                    engine.speak(part, if (i == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, null, if (i == chunks.lastIndex) "last" else "p$i")
                }
                speaking = true
            }
        }
    }
}
