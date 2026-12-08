package com.example.liquidsurf.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.webkit.WebView
import org.json.JSONObject
import org.json.JSONTokener
import java.io.File

/**
 * Reader view: the article's headings, paragraphs and pictures on a calm page. The same page is
 * saved for the reading list, so it opens without a connection.
 */
object Reader {
    /** Picks the block with the most paragraph text and keeps only its readable parts. */
    private const val EXTRACT = """
(function(){try{
 var best=null,score=0;
 // Folded sections (mobile Wikipedia) have no innerText, so fall back to the plain text.
 var text=function(e){return (e.innerText||e.textContent||'').trim();};
 var weigh=function(e){var ps=e.querySelectorAll('p'),n=0;for(var j=0;j<ps.length;j++)n+=text(ps[j]).length;return n;};
 // A page's own article or main area first, whole: it holds the introduction too.
 var named=document.querySelectorAll('article,[role=main],main');
 for(var m=0;m<named.length;m++){var w=weigh(named[m]);if(w>score){score=w;best=named[m];}}
 var blocks=score<400?document.querySelectorAll('section,div'):[];
 for(var i=0;i<blocks.length;i++){
  var ps=blocks[i].querySelectorAll(':scope > p, :scope > div > p'),n=0;
  for(var j=0;j<ps.length;j++)n+=text(ps[j]).length;
  if(n>score){score=n;best=blocks[i];}
 }
 if(!best||score<400)return '';
 var esc=function(s){return s.replace(/&/g,'&amp;').replace(/</g,'&lt;').replace(/>/g,'&gt;').replace(/"/g,'&quot;');};
 var out='',parts=best.querySelectorAll('h1,h2,h3,p,li,blockquote,pre,img');
 for(var k=0;k<parts.length;k++){
  var e=parts[k];
  if(e.closest('nav,aside,footer,header form'))continue;
  if(e.tagName==='IMG'){var r=e.currentSrc||e.src;if(r&&r.indexOf('http')===0&&e.naturalWidth>200)out+='<img src="'+esc(r)+'">';continue;}
  var t=text(e);if(!t)continue;
  if(e.tagName==='LI'&&t.length<30)continue;
  var tag=e.tagName.toLowerCase();if(tag==='h1')tag='h2';
  out+='<'+tag+'>'+esc(t)+'</'+tag+'>';
 }
 return JSON.stringify({title:esc(document.title),site:esc(location.hostname),body:out});
}catch(e){return ''}})()
"""

    private fun page(title: String, site: String, body: String) = """<!doctype html><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1"><title>$title</title>
<style>:root{color-scheme:light dark}body{max-width:42rem;margin:0 auto;padding:28px 22px 140px;font:19px/1.65 Georgia,serif}
h1{font:700 30px/1.25 system-ui;margin:0 0 6px}h2,h3{font-family:system-ui;line-height:1.3}.site{font:14px system-ui;opacity:.6;margin-bottom:28px}
img{max-width:100%;height:auto;border-radius:12px;margin:12px 0}pre{white-space:pre-wrap;font-size:15px}blockquote{margin:16px 0;padding-left:16px;border-left:3px solid #1796F6}</style>
<h1>$title</h1><div class="site">$site</div>$body"""

    /** The readable version of what [web] shows, or null when the page has no article. */
    fun extract(web: WebView, done: (String?) -> Unit) {
        web.evaluateJavascript(EXTRACT) { raw ->
            done(
                runCatching {
                    val o = JSONObject(JSONTokener(raw).nextValue() as String)
                    page(o.getString("title"), o.getString("site"), o.getString("body"))
                }.getOrNull(),
            )
        }
    }

    fun show(web: WebView, url: String, html: String) = web.loadDataWithBaseURL(url, html, "text/html", "utf-8", url)

    private fun file(context: Context, url: String) = File(File(context.filesDir, "reader").apply { mkdirs() }, SyncRules.hash(url) + ".html")

    fun keep(context: Context, url: String, html: String) = runCatching { file(context, url).writeText(html) }
    fun forget(context: Context, url: String) { file(context, url).delete() }
    fun saved(context: Context, url: String): String? = file(context, url).takeIf { it.exists() }?.readText()

    fun offline(context: Context): Boolean {
        val manager = context.getSystemService(ConnectivityManager::class.java)
        val network = manager.getNetworkCapabilities(manager.activeNetwork) ?: return true
        return !network.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }
}
