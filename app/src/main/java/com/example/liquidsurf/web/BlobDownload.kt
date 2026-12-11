package com.example.liquidsurf.web

import android.os.Handler
import android.os.Looper
import android.util.Base64
import android.webkit.WebView
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.example.liquidsurf.data.Downloader
import org.json.JSONObject

/**
 * Files a page builds in its own memory (blob: links). Only the page can read them, so it is asked to,
 * in pieces. Nothing is exposed to the page: the app only reads variables back.
 */
object BlobDownload {
    private const val PIECE = 512 * 1024
    private const val LARGEST = 200L * 1024 * 1024

    /**
     * Pages often throw the blob away right after clicking their own download link, and the link may
     * never be in the page. Run before the page's scripts: keep blobs a little longer, remember names.
     */
    private const val KEEP = """
(function(){
  if(window.__lsNames) return; var names = window.__lsNames = {};
  var revoke = URL.revokeObjectURL.bind(URL);
  URL.revokeObjectURL = function(u){ setTimeout(function(){ revoke(u); }, 60000); };
  var note = function(a){ if(a && a.download && String(a.href).indexOf('blob:')===0) names[a.href] = a.download; };
  var click = HTMLAnchorElement.prototype.click;
  HTMLAnchorElement.prototype.click = function(){ note(this); return click.apply(this, arguments); };
  document.addEventListener('click', function(e){ if(e.target && e.target.closest) note(e.target.closest('a[download]')); }, true);
})();
"""

    fun prepare(webView: WebView) {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) return
        runCatching { WebViewCompat.addDocumentStartJavaScript(webView, KEEP, setOf("*")) }
    }

    private var next = 0

    fun start(webView: WebView, url: String, mimeType: String?) {
        val context = webView.context.applicationContext
        val key = "__lsBlob${next++}"
        val main = Handler(Looper.getMainLooper())
        val address = JSONObject.quote(url)
        fun fail() = Downloader.failed(context)
        webView.evaluateJavascript(
            "(function(){var s=window.$key={state:0};" +
                "var n=(window.__lsNames||{})[$address];if(!n){var a=document.querySelector('a[href='+JSON.stringify($address)+']');n=a?a.download:'';}s.name=n||'';" +
                "fetch($address).then(function(r){return r.blob()}).then(function(b){return b.arrayBuffer().then(function(d){s.type=b.type;s.data=new Uint8Array(d);s.state=1;})})" +
                ".catch(function(){s.state=2});})()",
            null,
        )

        var tries = 0
        fun wait() {
            webView.evaluateJavascript("(function(){var s=window.$key;if(!s)return null;return [s.state,s.data?s.data.length:0,s.name,s.type||''];})()") { raw ->
                val info = runCatching { org.json.JSONArray(raw) }.getOrNull()
                val state = info?.optInt(0) ?: 2
                when {
                    state == 0 && ++tries < 600 -> main.postDelayed({ wait() }, 100)
                    state != 1 || info == null || info.optLong(1) > LARGEST -> fail()
                    else -> read(webView, key, info.optLong(1), info.optString(2), mimeType?.takeIf { it.isNotBlank() } ?: info.optString(3))
                }
            }
        }
        wait()
    }

    private fun read(webView: WebView, key: String, size: Long, name: String, mime: String) {
        val context = webView.context.applicationContext
        val file = Downloader.create(context, name, mime) ?: return
        fun piece(from: Long) {
            if (from >= size) {
                file.finish()
                webView.evaluateJavascript("delete window.$key", null)
                return
            }
            webView.evaluateJavascript(
                "(function(){var d=window.$key.data.subarray($from,${from + PIECE}),s='';" +
                    "for(var i=0;i<d.length;i+=32768)s+=String.fromCharCode.apply(null,d.subarray(i,i+32768));return btoa(s);})()",
            ) { raw ->
                val text = raw?.trim('"').orEmpty()
                val bytes = runCatching { Base64.decode(text, Base64.DEFAULT) }.getOrNull()
                if (bytes == null || bytes.isEmpty() || !file.write(bytes)) file.cancel() else piece(from + bytes.size)
            }
        }
        piece(0)
    }
}
