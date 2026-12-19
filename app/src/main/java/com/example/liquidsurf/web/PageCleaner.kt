package com.example.liquidsurf.web

import android.content.SharedPreferences
import android.webkit.WebView
import androidx.webkit.ScriptHandler
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import org.json.JSONArray
import org.json.JSONObject

/**
 * Things you hid on a site (Site panel → Hide Items), remembered per site as CSS selectors. Kept on this phone only.
 * A selector is checked before it is stored or used: only plain names, ids, classes and positions, never something
 * that could hide a whole page or break out of the style rule it is put in.
 */
object HiddenItems {
    private const val KEY = "hidden_items"
    private const val MAX_PER_SITE = 60
    private var prefs: SharedPreferences? = null
    private val map = java.util.concurrent.ConcurrentHashMap<String, MutableList<String>>()

    fun init(p: SharedPreferences) {
        prefs = p
        map.clear()
        runCatching {
            val o = JSONObject(p.getString(KEY, "{}") ?: "{}")
            o.keys().forEach { h ->
                val a = o.optJSONArray(h) ?: return@forEach
                val list = (0 until a.length()).mapNotNull { cleanSelector(a.optString(it)) }.distinct().take(MAX_PER_SITE)
                if (list.isNotEmpty()) map[key(h)] = list.toMutableList()
            }
        }
    }

    /** One list per site: "www.", "m." and "mobile." versions of it share it. */
    fun key(host: String): String = DesktopMode.hostFamily(host.lowercase().trim().trimEnd('.'))

    fun list(host: String): List<String> = map[key(host)]?.toList() ?: emptyList()
    fun count(host: String): Int = map[key(host)]?.size ?: 0
    fun sites(): Map<String, List<String>> = map.mapValues { it.value.toList() }

    /** Adds [selector] for [host]; false if it isn't a safe selector (or already there). */
    fun add(host: String, selector: String): Boolean {
        val s = cleanSelector(selector) ?: return false
        if (host.isBlank()) return false
        val list = map.getOrPut(key(host)) { mutableListOf() }
        if (s in list || list.size >= MAX_PER_SITE) return false
        list += s
        save()
        return true
    }

    /** Takes back a backup's list, beside the ones here: one write. */
    fun restoreBackup(sites: Map<String, List<String>>) {
        for ((host, found) in sites) {
            val list = map.getOrPut(key(host)) { mutableListOf() }
            found.mapNotNull(::cleanSelector).forEach { if (it !in list && list.size < MAX_PER_SITE) list += it }
            if (list.isEmpty()) map.remove(key(host))
        }
        save()
    }

    fun removeLast(host: String): String? {
        val list = map[key(host)] ?: return null
        val gone = list.removeLastOrNull()
        if (list.isEmpty()) map.remove(key(host))
        save()
        return gone
    }

    fun clear(host: String) { map.remove(key(host)); save() }

    private fun save() {
        val o = JSONObject()
        map.forEach { (h, l) -> o.put(h, JSONArray(l)) }
        prefs?.edit()?.putString(KEY, o.toString())?.apply()
    }

    private val SAFE = Regex("^[A-Za-z0-9_\\-#.:() >]+$")
    private val BARE = setOf("html", "body", "head", "*", "main", "div", "span", "section", "article", "header", "footer", "nav", "a", "p", "img", "iframe")

    /**
     * [s] if it is a selector this app would build (tags, #ids, .classes, :nth-of-type(n), " > "), short, and narrow
     * enough not to hide a whole page; null otherwise.
     */
    fun cleanSelector(s: String?): String? {
        val t = s?.trim()?.replace(Regex("\\s+"), " ") ?: return null
        if (t.isEmpty() || t.length > 300 || !SAFE.matches(t)) return null
        // Parentheses only in :nth-of-type(n).
        val noNth = t.replace(Regex(":nth-of-type\\(\\d{1,3}\\)"), "")
        if (noNth.contains('(') || noNth.contains(')') || noNth.contains("::")) return null
        if (Regex(":(?!nth-of-type)").containsMatchIn(t)) return null
        val parts = t.split(">").map { it.trim() }
        if (parts.any { it.isEmpty() }) return null
        // A bare tag (every <div>, the page itself) would hide far too much.
        if (parts.size == 1 && parts[0].lowercase() in BARE) return null
        if (parts.last().lowercase() in setOf("html", "body", "head")) return null
        if (parts.all { p -> !p.contains('#') && !p.contains('.') && !p.contains(":nth-of-type") }) return null
        return t
    }

    /** The same test the page's picker uses for an id or class name it can rely on (not generated, not random). */
    fun stableToken(t: String?): Boolean {
        if (t.isNullOrEmpty() || t.length >= 40) return false
        if (!Regex("^[A-Za-z_][A-Za-z0-9_-]*$").matches(t)) return false
        if (Regex("\\d{3,}").containsMatchIn(t)) return false
        if (Regex("^[A-Za-z0-9]{8,}$").matches(t) && t.any { it.isDigit() }) return false
        if (Regex("[_-][A-Za-z0-9]{5,}$").containsMatchIn(t) && t.substringAfterLast('-').substringAfterLast('_').any { it.isDigit() }) return false
        return true
    }
}

/**
 * Cookie consent pop-ups ("Block Cookie Banners"): the common consent tools are answered "reject" where they offer it,
 * otherwise their banner is hidden and the page's scrolling, which they lock, is given back. Sites can be allowed
 * their banners from the site panel.
 */
object CookieBanners {
    /** One consent tool: buttons that reject (tried in order), what to hide, classes it puts on the page to lock scrolling. */
    data class Cmp(val name: String, val reject: List<String>, val hide: List<String>, val lock: List<String> = emptyList())

    val tools = listOf(
        Cmp("OneTrust", listOf("#onetrust-reject-all-handler", ".ot-pc-refuse-all-handler", "#onetrust-pc-btn-handler + button[class*=reject]"),
            listOf("#onetrust-banner-sdk", "#onetrust-consent-sdk", ".onetrust-pc-dark-filter"), listOf("ot-overflow-hidden")),
        Cmp("Cookiebot", listOf("#CybotCookiebotDialogBodyButtonDecline", "#CybotCookiebotDialogBodyLevelButtonLevelOptinDeclineAll"),
            listOf("#CybotCookiebotDialog", "#CybotCookiebotDialogBodyUnderlay"), listOf("CybotCookiebotDialogActive")),
        Cmp("Didomi", listOf("#didomi-notice-disagree-button", ".didomi-continue-without-agreeing"),
            listOf("#didomi-host", "#didomi-popup", ".didomi-popup-backdrop"), listOf("didomi-popup-open")),
        Cmp("Quantcast", listOf(".qc-cmp2-summary-buttons button[mode=secondary]", ".qc-cmp2-buttons-desktop button[mode=secondary]"),
            listOf(".qc-cmp2-container", "#qc-cmp2-container", ".qc-cmp-ui-container"), listOf("qc-cmp-ui-showing")),
        Cmp("TrustArc", listOf("#truste-consent-required", ".truste-consent-required"),
            listOf("#truste-consent-track", ".truste_box_overlay", ".truste_overlay", "#consent_blackbar"), emptyList()),
        Cmp("Usercentrics", listOf("[data-testid=uc-deny-all-button]"), listOf("#usercentrics-root", "#usercentrics-cmp-ui"), emptyList()),
        Cmp("Sourcepoint", emptyList(), listOf("div[id^=sp_message_container]", ".sp_veil"), listOf("sp-message-open")),
        Cmp("Funding Choices", listOf(".fc-cta-do-not-consent"), listOf(".fc-consent-root", ".fc-dialog-overlay"), emptyList()),
        Cmp("Complianz", listOf(".cmplz-deny"), listOf("#cmplz-cookiebanner-container", ".cmplz-cookiebanner"), emptyList()),
        Cmp("CookieYes", listOf(".cky-btn-reject"), listOf(".cky-consent-container", ".cky-overlay"), emptyList()),
        Cmp("Iubenda", listOf(".iubenda-cs-reject-btn"), listOf("#iubenda-cs-banner"), listOf("iubenda-cs-visible")),
        Cmp("Osano", listOf(".osano-cm-denyAll", ".osano-cm-deny"), listOf(".osano-cm-window"), emptyList()),
    )

    /** Words on a generic banner's "reject" button (en, tr, de, es and a few more). Matched from the start. */
    val rejectWords = listOf(
        "reject all", "reject", "decline all", "decline", "deny all", "deny", "refuse all", "refuse", "only necessary", "necessary only",
        "use necessary cookies only", "continue without accepting", "tümünü reddet", "reddet", "yalnızca gerekli", "sadece gerekli",
        "alle ablehnen", "ablehnen", "nur notwendige", "nur erforderliche", "rechazar todo", "rechazar todas", "rechazar", "solo necesarias",
        "tout refuser", "refuser", "rifiuta tutto", "rifiuta", "weigeren", "alles weigeren",
    )

    /** Is [text] (a button's label) a generic "reject" answer? Never "accept", even "accept all except…". */
    fun isReject(text: String?): Boolean {
        val t = text?.trim()?.lowercase()?.replace(Regex("\\s+"), " ") ?: return false
        if (t.isEmpty() || t.length > 60) return false
        if (Regex("\\b(accept|agree|allow|kabul|izin ver|akzeptieren|zustimmen|aceptar|accepter|accetta)").containsMatchIn(t)) return false
        return rejectWords.any { t == it || t.startsWith("$it ") || t.startsWith(it) && t.length <= it.length + 2 }
    }

    /** Every selector to hide (known tools), as one CSS selector list. */
    fun hideCss(): String = tools.flatMap { it.hide }.joinToString(",")
}

/**
 * Puts the hidden items and the cookie-banner blocking into every page before its own scripts run (one script for
 * all sites, carrying each site's list), and refreshes it when you change something.
 */
object PageCleaner {
    @Volatile var blockBanners = true
    private val views = java.util.WeakHashMap<WebView, ScriptHandler?>()

    fun prepare(webView: WebView) {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) return
        synchronized(views) { views[webView] = register(webView) }
    }

    /** After a change: every open page gets the new script for its next load, and the page in front gets it now. */
    fun refresh(front: WebView? = null) {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) return
        synchronized(views) {
            for (v in views.keys.toList()) {
                runCatching { views[v]?.remove() }
                views[v] = register(v)
            }
        }
        front?.let { applyNow(it) }
    }

    /** Hidden items of this site on the page as it is now (the script only runs on the next load). */
    fun applyNow(webView: WebView) {
        runCatching { webView.evaluateJavascript("(function(){var o=document.getElementById('ls-clean');if(o)o.remove();window.__lsClean=0;})();" + script(), null) }
    }

    private fun register(webView: WebView): ScriptHandler? = runCatching { WebViewCompat.addDocumentStartJavaScript(webView, script(), setOf("*")) }.getOrNull()

    /** The per-site lists as the script reads them: site -> "sel1,sel2". */
    internal fun hiddenJson(sites: Map<String, List<String>>): String {
        val o = JSONObject()
        sites.forEach { (h, l) -> val ok = l.mapNotNull { HiddenItems.cleanSelector(it) }; if (ok.isNotEmpty()) o.put(h, ok.joinToString(",")) }
        return o.toString()
    }

    /** Sites whose cookie banners are allowed (site panel). */
    internal fun allowedJson(): String {
        val o = JSONObject()
        SitePrefs.savedHosts().forEach { h -> if (SitePrefs.get(h, SitePrefs.BANNERS) == SitePrefs.ON) o.put(DesktopMode.hostFamily(h), 1) }
        return o.toString()
    }

    fun script(): String = build(hiddenJson(HiddenItems.sites()), blockBanners, allowedJson())

    internal fun build(hidden: String, block: Boolean, allowed: String): String {
        val tools = JSONArray()
        CookieBanners.tools.forEach { t -> tools.put(JSONObject().put("r", JSONArray(t.reject)).put("l", JSONArray(t.lock))) }
        return """
(function(){
  if(window.__lsClean)return; window.__lsClean=1;
  // Only web pages: an XML file or a plain document shown as a tree must not get a style element in it.
  if(document.contentType&&!/html/i.test(document.contentType))return;
  var fam=function(h){h=h.toLowerCase().replace(/\.$/,'');if(/^www\./.test(h))return h.slice(4);if(/^m\./.test(h))return h.slice(2);if(/^mobile\./.test(h))return h.slice(7);return h.replace(/^([a-z]{2,3})\.m\./,'$1.');};
  var host=fam(location.hostname||'');
  var H=$hidden, A=$allowed, block=${if (block) "true" else "false"} && !A[host];
  var css='';
  if(H[host]) css+=H[host]+'{display:none!important}';
  if(block) css+=${JSONObject.quote(CookieBanners.hideCss())}+'{display:none!important}';
  var add=function(){ if(!css)return; var s=document.getElementById('ls-clean'); if(!s){s=document.createElement('style');s.id='ls-clean';(document.head||document.documentElement).appendChild(s);} s.textContent=css; };
  add();
  if(!block) return;
  var T=$tools, W=${JSONArray(CookieBanners.rejectWords)};
  var found=false, done=false;
  var isReject=function(t){t=(t||'').trim().toLowerCase().replace(/\s+/g,' ');if(!t||t.length>60)return false;if(/\b(accept|agree|allow|kabul|izin ver|akzeptieren|zustimmen|aceptar|accepter|accetta)/.test(t))return false;for(var i=0;i<W.length;i++){var w=W[i];if(t===w||t.indexOf(w+' ')===0||(t.indexOf(w)===0&&t.length<=w.length+2))return true;}return false;};
  var shown=function(e){if(!e)return false;var r=e.getBoundingClientRect();return r.width>0&&r.height>0;};
  var unlock=function(){
    T.forEach(function(t){t.l.forEach(function(c){document.documentElement.classList.remove(c);if(document.body)document.body.classList.remove(c);});});
    if(!found)return;
    [document.documentElement,document.body].forEach(function(e){ if(e&&getComputedStyle(e).overflow==='hidden'){e.style.setProperty('overflow','auto','important');} if(e&&getComputedStyle(e).position==='fixed'&&e===document.body){e.style.setProperty('position','static','important');} });
  };
  var pass=function(){
    if(done)return;
    for(var i=0;i<T.length;i++){ for(var j=0;j<T[i].r.length;j++){ var b=null; try{b=document.querySelector(T[i].r[j]);}catch(e){} if(b&&shown(b)){ try{b.click();}catch(e){} found=true; done=true; break; } } if(done)break; }
    var uc=document.getElementById('usercentrics-root'); if(!done&&uc&&uc.shadowRoot){ var d=uc.shadowRoot.querySelector('[data-testid=uc-deny-all-button]'); if(d){d.click();found=true;done=true;} }
    if(!done){
      var boxes=document.querySelectorAll('[id*=cookie i],[class*=cookie i],[id*=consent i],[class*=consent i],[id*=gdpr i],[class*=gdpr i],[aria-label*=cookie i]');
      for(var k=0;k<boxes.length&&k<40;k++){
        var bx=boxes[k], cs=getComputedStyle(bx);
        if(!(cs.position==='fixed'||cs.position==='sticky')||!shown(bx))continue;
        var bs=bx.querySelectorAll('button,a[role=button],[role=button],input[type=button],input[type=submit]');
        if(!bs.length)continue;
        found=true;
        var hit=null; for(var m=0;m<bs.length;m++){ if(isReject(bs[m].innerText||bs[m].value)){hit=bs[m];break;} }
        if(hit){ try{hit.click();}catch(e){} done=true; } else { bx.style.setProperty('display','none','important'); }
        break;
      }
    }
    if(T.some(function(t){return t.l.some(function(c){return document.documentElement.classList.contains(c)||(document.body&&document.body.classList.contains(c));});}))found=true;
    unlock();
  };
  var n=0, obs=new MutationObserver(function(){ if(++n>300){obs.disconnect();return;} pass(); });
  var go=function(){ add(); pass(); try{obs.observe(document.documentElement,{childList:true,subtree:true});}catch(e){} setTimeout(function(){obs.disconnect();},15000); };
  if(document.readyState==='loading') document.addEventListener('DOMContentLoaded',go); else go();
})();
""".trimIndent()
    }

    /** Starts "tap things to hide them" on the page: an outline follows your finger, a tap hides what it is on. */
    val PICK_START = """
(function(){
  if(window.__lsPick)return; var P=window.__lsPick={picked:[],els:[],on:true};
  var stable=function(t){ if(!t||t.length>=40)return false; if(!/^[A-Za-z_][A-Za-z0-9_-]*$/.test(t))return false; if(/\d{3,}/.test(t))return false; if(/^[A-Za-z0-9]{8,}$/.test(t)&&/\d/.test(t))return false; var tail=t.split(/[-_]/).pop(); if(/[_-][A-Za-z0-9]{5,}$/.test(t)&&/\d/.test(tail))return false; return true; };
  var sel=function(el){
    var parts=[], cur=el, depth=0;
    while(cur&&cur.nodeType===1&&cur!==document.body&&cur!==document.documentElement&&depth<5){
      if(cur.id&&stable(cur.id)){parts.unshift('#'+cur.id);break;}
      var p=cur.tagName.toLowerCase(); var cls=[].filter.call(cur.classList,stable).slice(0,2);
      if(cls.length)p+='.'+cls.join('.');
      var par=cur.parentElement;
      if(par&&!cls.length){ var same=[].filter.call(par.children,function(c){return c.tagName===cur.tagName;}); if(same.length>1)p+=':nth-of-type('+([].indexOf.call(par.children,cur)>=0?(same.indexOf(cur)+1):1)+')'; }
      parts.unshift(p); cur=par; depth++;
      if(cur===document.body){parts.unshift('body');break;}
    }
    var s=parts.join(' > ');
    try{ var n=document.querySelectorAll(s).length; if(n<1||n>20)return null; }catch(e){return null;}
    return s;
  };
  var box=document.createElement('div');
  box.style.cssText='position:fixed;pointer-events:none;z-index:2147483647;border:2px solid #FF453A;background:rgba(255,69,58,.14);border-radius:8px;transition:all .12s ease;display:none;left:0;top:0;width:0;height:0';
  document.documentElement.appendChild(box);
  var mark=function(x,y){ var el=document.elementFromPoint(x,y); if(!el||el===box||el===document.body||el===document.documentElement){box.style.display='none';return;} var r=el.getBoundingClientRect(); box.style.display='block'; box.style.left=r.left+'px'; box.style.top=r.top+'px'; box.style.width=r.width+'px'; box.style.height=r.height+'px'; };
  var touch=function(e){ var t=e.touches&&e.touches[0]; if(t)mark(t.clientX,t.clientY); };
  var tap=function(e){
    if(!P.on)return; e.preventDefault(); e.stopPropagation();
    var el=document.elementFromPoint(e.clientX,e.clientY); if(!el||el===box||el===document.body||el===document.documentElement)return;
    var s=sel(el); if(!s)return;
    el.style.setProperty('display','none','important'); P.picked.push(s); P.els.push(el); box.style.display='none';
  };
  document.addEventListener('touchstart',touch,{capture:true,passive:true});
  document.addEventListener('click',tap,true);
  P.undo=function(){ var el=P.els.pop(); if(el)el.style.removeProperty('display'); };
  P.stop=function(){ P.on=false; document.removeEventListener('touchstart',touch,true); document.removeEventListener('click',tap,true); box.remove(); delete window.__lsPick; };
})();
""".trimIndent()

    const val PICK_TAKE = "(function(){var P=window.__lsPick;if(!P)return '[]';return JSON.stringify(P.picked.splice(0));})()"
    const val PICK_UNDO = "(function(){var P=window.__lsPick;if(P&&P.undo)P.undo();})()"
    const val PICK_STOP = "(function(){var P=window.__lsPick;if(P&&P.stop)P.stop();})()"

    /** The selectors the picker sent back (a JSON array of strings, as evaluateJavascript returns it). */
    fun parsePicked(raw: String?): List<String> {
        if (raw.isNullOrBlank() || raw == "null") return emptyList()
        // evaluateJavascript returns the string JSON-quoted.
        val inner = runCatching { if (raw.startsWith("\"")) JSONArray("[$raw]").getString(0) else raw }.getOrNull() ?: return emptyList()
        val a = runCatching { JSONArray(inner) }.getOrNull() ?: return emptyList()
        return (0 until a.length()).mapNotNull { a.opt(it) as? String }.mapNotNull { HiddenItems.cleanSelector(it) }
    }
}
