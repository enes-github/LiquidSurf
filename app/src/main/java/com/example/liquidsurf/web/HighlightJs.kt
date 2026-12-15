package com.example.liquidsurf.web

import com.example.liquidsurf.data.Highlight
import com.example.liquidsurf.data.Highlights
import org.json.JSONArray
import org.json.JSONObject

/**
 * The page side of highlights: it tells the app when you select text (the words, a little text around them, where
 * they are) and when you tap a highlight, and it marks the highlights of the page, found the same way as
 * [Highlights.anchor]: white space collapsed, the place whose surroundings match best.
 */
object HighlightJs {
    const val CHANNEL = "LSMark"

    /** Installed before the page's own scripts: selection and taps go to the app through [CHANNEL]. */
    const val INSTALL = """
(function(){
  if(window.__lsMark||!window.LSMark)return; window.__lsMark=1;
  if(document.contentType&&!/html/i.test(document.contentType))return;
  var post=function(o){try{LSMark.postMessage(JSON.stringify(o));}catch(e){}};
  var flat=function(s){return s.replace(/\s+/g,' ');};
  var timer=0;
  document.addEventListener('selectionchange',function(){
    clearTimeout(timer);
    timer=setTimeout(function(){
      var s=window.getSelection();
      if(!s||s.isCollapsed||!s.rangeCount){post({t:'none'});return;}
      var text=flat(s.toString()).trim();
      if(text.length<2||text.length>1000){post({t:'none'});return;}
      var r=s.getRangeAt(0), b=r.getBoundingClientRect();
      var before='',after='';
      try{var a=document.createRange();a.setStart(document.body,0);a.setEnd(r.startContainer,r.startOffset);before=flat(a.toString()).slice(-32);}catch(e){}
      try{var z=document.createRange();z.setStart(r.endContainer,r.endOffset);z.setEnd(document.body,document.body.childNodes.length);after=flat(z.toString()).slice(0,32);}catch(e){}
      post({t:'sel',x:text,p:before,s:after,l:b.left,top:b.top,w:b.width,h:b.height,vw:window.innerWidth});
    },250);
  });
  document.addEventListener('click',function(e){
    var m=e.target&&e.target.closest&&e.target.closest('mark.ls-hl');
    if(m&&window.getSelection().isCollapsed){post({t:'tap',id:m.getAttribute('data-ls')});}
  },true);
})();
"""

    const val CLEAR_SELECTION = "(function(){try{window.getSelection().removeAllRanges();}catch(e){}})()"

    /** Marks [list] on the page (after removing earlier marks), each where its words fit best. */
    fun apply(list: List<Highlight>): String {
        val items = JSONArray()
        list.forEach { h ->
            val c = Highlights.COLORS[h.color.coerceIn(0, 3)]
            val css = String.format("#%06X", c and 0xFFFFFF)
            items.put(JSONObject().put("id", h.id).put("x", h.text).put("p", h.prefix).put("s", h.suffix).put("c", css).put("n", h.note.isNotBlank()))
        }
        return """
(function(L){
  try{
  [].slice.call(document.querySelectorAll('mark.ls-hl')).forEach(function(m){var p=m.parentNode;while(m.firstChild)p.insertBefore(m.firstChild,m);p.removeChild(m);p.normalize();});
  if(!L.length||!document.body)return 0;
  var nodes=[],text='',map=[],sp=true;
  var w=document.createTreeWalker(document.body,NodeFilter.SHOW_TEXT,{acceptNode:function(n){var p=n.parentNode&&n.parentNode.nodeName;return (p==='SCRIPT'||p==='STYLE'||p==='NOSCRIPT'||p==='TEXTAREA')?2:1;}});
  var n; while((n=w.nextNode())){ var v=n.nodeValue; for(var i=0;i<v.length;i++){ var ch=v[i]; if(/\s/.test(ch)){ if(sp)continue; ch=' '; sp=true; } else sp=false; text+=ch; map.push([n,i]); } }
  var flat=function(s){return s.replace(/\s+/g,' ').trim();};
  var cs=function(a,b){var i=0;while(i<a.length&&i<b.length&&a[a.length-1-i]===b[b.length-1-i])i++;return i;};
  var cp=function(a,b){var i=0;while(i<a.length&&i<b.length&&a[i]===b[i])i++;return i;};
  var done=0;
  L.forEach(function(h){
    var x=flat(h.x); if(!x)return;
    var best=-1,score=-1,at=text.indexOf(x);
    while(at>=0){ var sc=cs(text.slice(0,at).replace(/\s+$/,''),flat(h.p))+cp(text.slice(at+x.length).replace(/^\s+/,''),flat(h.s)); if(sc>score){score=sc;best=at;} at=text.indexOf(x,at+1); }
    if(best<0)return;
    var start=map[best], end=map[best+x.length-1]; if(!start||!end)return;
    var parts=[]; var seen=new Set();
    for(var k=best;k<best+x.length;k++){ var e=map[k]; if(!seen.has(e[0])){seen.add(e[0]);parts.push(e[0]);} }
    parts.forEach(function(tn){
      var from=tn===start[0]?start[1]:0, to=tn===end[0]?end[1]+1:tn.nodeValue.length;
      if(to<=from)return;
      var mid=tn.splitText(from); mid.splitText(to-from);
      var m=document.createElement('mark'); m.className='ls-hl'; m.setAttribute('data-ls',h.id);
      m.style.cssText='background:'+h.c+';color:inherit;border-radius:3px;padding:0 1px;'+(h.n?'border-bottom:2px solid #FF9F0A;':'');
      mid.parentNode.insertBefore(m,mid); m.appendChild(mid);
    });
    done++;
  });
  return done;
  }catch(e){return -1;}
})(${items});
"""
    }

    /** A selection the page reported, in page (CSS) pixels. */
    data class Selection(val text: String, val prefix: String, val suffix: String, val left: Float, val top: Float, val width: Float, val height: Float, val viewport: Float)

    /** One message from the page: a selection, "none" (nothing selected) or a tapped highlight's id. */
    sealed interface Message {
        data class Selected(val s: Selection) : Message
        data object Nothing : Message
        data class Tapped(val id: String) : Message
    }

    fun parse(raw: String?): Message? {
        val o = runCatching { JSONObject(raw ?: return null) }.getOrNull() ?: return null
        return when (o.optString("t")) {
            "none" -> Message.Nothing
            "tap" -> o.optString("id").takeIf { it.isNotBlank() && it.length <= 64 }?.let { Message.Tapped(it) }
            "sel" -> {
                val x = o.optString("x").trim()
                if (x.length < 2 || x.length > Highlights.MAX_TEXT) null
                else Message.Selected(Selection(x, o.optString("p").takeLast(Highlights.CONTEXT), o.optString("s").take(Highlights.CONTEXT),
                    o.optDouble("l", 0.0).toFloat(), o.optDouble("top", 0.0).toFloat(), o.optDouble("w", 0.0).toFloat(), o.optDouble("h", 0.0).toFloat(),
                    o.optDouble("vw", 0.0).toFloat().takeIf { it > 0f } ?: 1f))
            }
            else -> null
        }
    }
}
