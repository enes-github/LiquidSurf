package com.example.liquidsurf

import android.webkit.CookieManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.webkit.CookieManagerCompat
import com.example.liquidsurf.data.SiteCookies
import com.example.liquidsurf.web.PrivateProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Clearing cookies by site, against the real web engine. */
@RunWith(AndroidJUnit4::class)
class CookieClearTest {
    private fun onMain(block: () -> Unit) {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(block)
    }

    @Test fun clearsOnlyTheNamedSite() {
        var report = ""
        onMain {
            val jar = CookieManager.getInstance()
            jar.removeAllCookies(null)
            jar.setCookie("https://one.example.com/", "foo=bar; Path=/")
            jar.setCookie("https://one.example.com/", "wide=1; Domain=example.com; Path=/; Secure")
            jar.setCookie("https://two.example.net/", "keep=me; Path=/")
            jar.flush()
            val before = CookieManagerCompat.getCookieInfo(jar, "https://one.example.com/")
            report += "info=$before\nexpiries=${SiteCookies.expiries(before)}\n"
            assertTrue("siteCookies", PrivateProfile.siteCookies)
            PrivateProfile.clearSites(listOf("one.example.com"))
            report += "one after=${jar.getCookie("https://one.example.com/")}\n"
            report += "two after=${jar.getCookie("https://two.example.net/")}\n"
            assertEquals(report, null, jar.getCookie("https://one.example.com/"))
            assertEquals("keep=me", jar.getCookie("https://two.example.net/"))
        }
        println(report)
    }
}
