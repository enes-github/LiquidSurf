package com.example.liquidsurf.web

/** Which new windows are legitimate. */
object PopupRules {
    private fun base(host: String): String {
        val p = host.lowercase().split('.')
        if (p.size <= 2) return host.lowercase()
        // example.co.uk, example.com.tr
        val n = if (p[p.size - 2] in setOf("co", "com", "net", "org", "gov", "edu") && p.last().length == 2) 3 else 2
        return p.takeLast(n).joinToString(".")
    }

    fun sameSite(a: String, b: String?): Boolean = b != null && base(a) == base(b)

    private val SIGN_IN = setOf(
        "accounts.google.com", "appleid.apple.com", "login.microsoftonline.com", "login.live.com", "www.facebook.com",
        "m.facebook.com", "github.com", "api.twitter.com", "x.com", "discord.com", "www.paypal.com", "steamcommunity.com",
    )

    private val SIGN_IN_PREFIX = listOf("accounts.", "login.", "auth.", "id.", "sso.")
    private val SIGN_IN_ASKS = Regex("""[?&](client_id|redirect_uri|response_type|SAMLRequest|openid\.mode)=|/(oauth2?|authorize|saml2?|openid)(/|\?|$)""", RegexOption.IGNORE_CASE)

    /**
     * Is this a sign-in window? Well-known sign-in sites are; any other "login.…" style address
     * only counts when it is also asking the way a sign-in does, so an ad can't pass by its name.
     */
    fun isSignIn(url: String): Boolean {
        val h = url.substringAfter("://").substringBefore('/').substringBefore('?').substringBefore(':').lowercase()
        if (h in SIGN_IN) return true
        return SIGN_IN_PREFIX.any { h.startsWith(it) } && SIGN_IN_ASKS.containsMatchIn(url)
    }
}
