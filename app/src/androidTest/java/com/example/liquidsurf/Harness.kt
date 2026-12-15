package com.example.liquidsurf

import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.widget.EditText
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import java.io.File

/** Drives the real app on the emulator. Usage reporting, the tour and the update check are off. */
object Harness {
    val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    val context: Context get() = instrumentation.targetContext
    val device: UiDevice get() = UiDevice.getInstance(instrumentation)
    val density get() = context.resources.displayMetrics.density
    fun dp(v: Int) = (v * density).toInt()

    fun prepare(vararg extra: Pair<String, Any>) {
        com.example.liquidsurf.data.HistoryDb.of(context).replace(emptyList(), wait = true)
        context.getSharedPreferences("liquidsurf", Context.MODE_PRIVATE).edit().apply {
            putBoolean("tour2", true)
            putString("newsSeen", com.example.liquidsurf.ui.NEWS_VERSION)   // What's New already seen: it would cover every screen
            putBoolean("autoUpdateCheck", false)
            putBoolean("usageData", false)
            putInt("appLanguage", 1) // English, so tests read the same everywhere
            for ((key, value) in extra) when (value) {
                is Boolean -> putBoolean(key, value)
                is Int -> putInt(key, value)
                is Long -> putLong(key, value)
                is String -> putString(key, value)
            }
        }.commit()
        runCatching { instrumentation.uiAutomation.grantRuntimePermission(context.packageName, android.Manifest.permission.POST_NOTIFICATIONS) }
        device.wakeUp()
    }

    fun launch(action: String? = null, url: String? = null): ActivityScenario<MainActivity> {
        val intent = Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (action != null) intent.action = action
        if (url != null) {
            intent.action = Intent.ACTION_VIEW
            intent.data = android.net.Uri.parse(url)
        }
        val scenario = ActivityScenario.launch<MainActivity>(intent)
        settle(2500)
        return scenario
    }

    fun settle(ms: Long = 700) = Thread.sleep(ms)

    fun find(text: String, timeout: Long = 4000): UiObject2? =
        device.wait(Until.findObject(By.text(text)), timeout) ?: device.findObject(By.desc(text))

    fun tap(text: String, timeout: Long = 4000): Boolean {
        val o = find(text, timeout) ?: return false
        o.click()
        settle()
        return true
    }

    fun tapAt(x: Int, y: Int) {
        device.click(x, y)
        settle()
    }

    private fun walk(view: View, hit: (View) -> Unit) {
        hit(view)
        if (view is ViewGroup) for (i in 0 until view.childCount) walk(view.getChildAt(i), hit)
    }

    /** The address field, if the search overlay is up. */
    fun <T> onAddressField(scenario: ActivityScenario<MainActivity>, block: (EditText) -> T): T? {
        var result: T? = null
        scenario.onActivity { activity ->
            var field: EditText? = null
            walk(activity.window.decorView) { if (it is EditText && it.isShown) field = it }
            result = field?.let(block)
        }
        return result
    }

    fun searchOpen(scenario: ActivityScenario<MainActivity>) = onAddressField(scenario) { true } == true

    fun fieldBounds(scenario: ActivityScenario<MainActivity>): Rect = onAddressField(scenario) { f ->
        val at = IntArray(2)
        f.getLocationOnScreen(at)
        Rect(at[0], at[1], at[0] + f.width, at[1] + f.height)
    } ?: error("the search field is not open")

    fun keyboardShown(scenario: ActivityScenario<MainActivity>): Boolean {
        var shown = false
        scenario.onActivity { shown = it.window.decorView.rootWindowInsets?.isVisible(WindowInsets.Type.ime()) == true }
        return shown
    }

    /** Gradle pulls this folder off the device after the run, for the report. */
    fun shot(name: String) {
        val output = InstrumentationRegistry.getArguments().getString("additionalTestOutputDir")
        val dir = File(output ?: context.getExternalFilesDir(null)!!.path, "shots").apply { mkdirs() }
        device.takeScreenshot(File(dir, "$name.png"))
    }
}
