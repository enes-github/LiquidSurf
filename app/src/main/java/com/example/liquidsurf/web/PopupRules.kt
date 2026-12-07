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

    fun isSignIn(host: String): Boolean {
        val h = host.lowercase()
        return h in SIGN_IN || h.startsWith("accounts.") || h.startsWith("login.") || h.startsWith("auth.") || h.startsWith("id.") || h.startsWith("sso.")
    }
}
