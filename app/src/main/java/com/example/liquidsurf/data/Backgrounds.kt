package com.example.liquidsurf.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** One painted layer of a background: an ellipse gradient or a straight one. */
class WashLayer(val radial: Boolean, val x: Float, val y: Float, val w: Float, val h: Float, val angle: Float, val stops: List<Triple<Float, String, Float>>)

class Wash(val id: String, val name: String, val group: String, val rank: Int, val tint: Color?, val layers: List<WashLayer>)

/**
 * The account backgrounds. The list lives on the server, so new ones appear without an app update; a copy
 * ships with the app and the last download is kept for offline use. Your choice is stored as a position in
 * the list, which the server only ever adds to.
 */
object Backgrounds {
    var list by mutableStateOf<List<Wash>>(emptyList())
        private set

    private fun cache(context: Context) = File(context.filesDir, "backgrounds.json")

    /** Reads what is on the phone, then asks the server for the current list. */
    fun load(context: Context) {
        val app = context.applicationContext
        val bundled = runCatching { parse(app.assets.open("backgrounds.json").bufferedReader().use { it.readText() }) }.getOrDefault(emptyList())
        val saved = runCatching { parse(cache(app).readText()) }.getOrDefault(emptyList())
        list = if (saved.size >= bundled.size) saved else bundled
        Thread {
            runCatching {
                val c = java.net.URL(YilanApi.BASE + "/backgrounds").openConnection() as java.net.HttpURLConnection
                c.connectTimeout = 8000
                c.readTimeout = 8000
                val text = c.inputStream.bufferedReader().use { it.readText() }
                val fresh = parse(text)
                if (fresh.isNotEmpty()) {
                    cache(app).writeText(text)
                    list = fresh
                }
            }
        }.apply { isDaemon = true }.start()
    }

    /** Anything that can't be read is left out rather than breaking the page. */
    private fun parse(text: String): List<Wash> {
        val a = JSONArray(text)
        return (0 until a.length()).map { i ->
            val o = a.optJSONObject(i) ?: JSONObject()
            // A choice is stored as a position, so a background that can't be read keeps its place, as a plain one.
            runCatching {
                val layers = o.getJSONArray("layers")
                Wash(
                    o.getString("id"), o.getString("name"), o.optString("group", "More"), o.optInt("rank", 9),
                    if (o.isNull("tint")) null else color(o.getString("tint")),
                    (0 until layers.length()).mapNotNull { layers.optJSONObject(it)?.let(::layer) },
                )
            }.getOrElse { Wash(o.optString("id", "unreadable-$i"), "", o.optString("group", "More"), o.optInt("rank", 9), null, emptyList()) }
        }
    }

    private fun layer(o: JSONObject): WashLayer? = runCatching {
        val s = o.getJSONArray("stops")
        val stops = (0 until s.length()).map { i -> s.getJSONArray(i).let { Triple(it.getDouble(0).toFloat(), it.getString(1), it.getDouble(2).toFloat()) } }
        require(stops.size >= 2)
        WashLayer(
            o.getString("t") == "r",
            o.optDouble("x", 0.5).toFloat(), o.optDouble("y", 0.5).toFloat(),
            o.optDouble("w", 1.0).toFloat(), o.optDouble("h", 0.5).toFloat(),
            o.optDouble("angle", 180.0).toFloat(), stops,
        )
    }.getOrNull()

    private fun color(hex: String) = Color(android.graphics.Color.parseColor(hex))

    /** The page under the layers: the theme's background, tinted. */
    fun base(wash: Wash, background: Color, dark: Boolean): Color =
        wash.tint?.let { lerp(background, it, if (dark) 0.55f else 0.14f) } ?: background

    /** Faint noise: without it the slow dark gradients show as stripes. */
    private val grain by lazy {
        val random = java.util.Random(7)
        val pixels = IntArray(128 * 128) { if (random.nextBoolean()) 0x04FFFFFF else 0x05000000 }
        android.graphics.Paint().apply {
            shader = android.graphics.BitmapShader(
                android.graphics.Bitmap.createBitmap(pixels, 128, 128, android.graphics.Bitmap.Config.ARGB_8888),
                android.graphics.Shader.TileMode.REPEAT, android.graphics.Shader.TileMode.REPEAT,
            )
        }
    }

    /** Paints the layers over [base]; light pages get about two thirds of their strength. */
    fun DrawScope.paint(wash: Wash, accent: Color, dark: Boolean) {
        val strength = if (dark) 1f else 0.65f
        for (layer in wash.layers) {
            val stops = layer.stops.map { (at, hex, alpha) ->
                at to (if (hex == "accent") accent else runCatching { color(hex) }.getOrDefault(accent)).copy(alpha = (alpha * strength).coerceIn(0f, 1f))
            }.toTypedArray()
            if (layer.radial) {
                val center = Offset(size.width * layer.x, size.height * layer.y)
                val rx = (size.width * layer.w).coerceAtLeast(1f)
                val ry = (size.height * layer.h).coerceAtLeast(1f)
                // An ellipse is a circle squeezed about its own centre.
                scale(1f, ry / rx, pivot = center) {
                    drawCircle(Brush.radialGradient(*stops, center = center, radius = rx), radius = rx, center = center)
                }
            } else {
                // The same direction and length CSS uses for an angle.
                val radians = layer.angle * PI.toFloat() / 180f
                val direction = Offset(sin(radians), -cos(radians))
                val half = (abs(size.width * sin(radians)) + abs(size.height * cos(radians))) / 2f
                val middle = Offset(size.width / 2f, size.height / 2f)
                drawRect(Brush.linearGradient(*stops, start = middle - direction * half, end = middle + direction * half))
            }
        }
        drawContext.canvas.nativeCanvas.drawRect(0f, 0f, size.width, size.height, grain)
    }
}

/** The Start Page's containers tinted by its wallpaper (cards and pills; the bars stay as they are). */
data class StartTint(val fill: Color, val group: Color, val edge: Color)

object StartTints {
    /** One colour for a wash: its own tint, else the average of its layers' colours weighted by their opacity. */
    fun colorOf(wash: Wash?): Color? {
        if (wash == null) return null
        wash.tint?.let { return it }
        var r = 0f; var g = 0f; var b = 0f; var w = 0f
        for (layer in wash.layers) for ((_, hex, alpha) in layer.stops) {
            val c = runCatching { android.graphics.Color.parseColor(hex) }.getOrNull() ?: continue
            val a = alpha.coerceIn(0f, 1f) * (android.graphics.Color.alpha(c) / 255f)
            if (a <= 0f) continue
            r += android.graphics.Color.red(c) * a; g += android.graphics.Color.green(c) * a; b += android.graphics.Color.blue(c) * a; w += a
        }
        if (w <= 0f) return null
        return Color((r / w) / 255f, (g / w) / 255f, (b / w) / 255f)
    }

    /**
     * Card colours from [base] (null: no wallpaper, the plain grey cards): its hue, gently saturated, made dark for the
     * dark theme and light for the light one, so text keeps its contrast; a soft lighter (or darker) edge.
     */
    fun of(base: Color?, dark: Boolean): StartTint? {
        if (base == null) return null
        val hsl = FloatArray(3)
        androidx.core.graphics.ColorUtils.colorToHSL(android.graphics.Color.rgb((base.red * 255).toInt(), (base.green * 255).toInt(), (base.blue * 255).toInt()), hsl)
        val h = hsl[0]; val s = hsl[1]
        fun c(sat: Float, light: Float, alpha: Float): Color {
            val argb = androidx.core.graphics.ColorUtils.HSLToColor(floatArrayOf(h, sat, light))
            return Color(argb).copy(alpha = alpha)
        }
        return if (dark) StartTint(
            fill = c(minOf(s, 0.35f), 0.17f, 0.78f), group = c(minOf(s, 0.30f), 0.12f, 0.94f), edge = c(minOf(s, 0.35f), 0.62f, 0.18f),
        ) else StartTint(
            fill = c(minOf(s, 0.30f), 0.95f, 0.84f), group = c(minOf(s, 0.25f), 0.975f, 1f), edge = c(minOf(s, 0.30f), 0.35f, 0.09f),
        )
    }
}
