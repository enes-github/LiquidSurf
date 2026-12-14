package com.example.liquidsurf.ui.glass

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.liquidsurf.ui.theme.LocalGlassRefraction
import kotlin.math.min

/*
 * Liquid Glass, Compose edition (ported from the LiquidTube music player's design system).
 *
 * 1. The page content is recorded once per frame into a GraphicsLayer (the backdrop).
 * 2. Each glass element re-draws the slice of that backdrop behind itself into its own
 *    layer, with a RenderEffect chain applied: blur -> AGSL lens shader.
 * 3. The lens bends the image near the shape's rim (strongest at the edge, zero in the
 *    middle) with a hint of chromatic dispersion; that's the "liquid" refraction.
 * 4. A tint, a top sheen and a specular rim stroke finish the material.
 *
 * Runtime shaders need API 33; on 31-32 the glass falls back to blur only.
 */

private const val LENS_SHADER = """
uniform shader content;
uniform float2 origin;
uniform float2 size;
uniform float radius;
uniform float band;
uniform float amount;
uniform float chroma;

float sdRoundRect(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + r;
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
}

half4 main(float2 coord) {
    float2 hs = size * 0.5;
    float2 p = coord - origin - hs;
    float d = sdRoundRect(p, hs, radius);
    if (d > 0.0) {
        return content.eval(coord);
    }
    // Outward surface normal from the SDF gradient.
    float2 n = normalize(float2(
        sdRoundRect(p + float2(1.0, 0.0), hs, radius) - sdRoundRect(p - float2(1.0, 0.0), hs, radius),
        sdRoundRect(p + float2(0.0, 1.0), hs, radius) - sdRoundRect(p - float2(0.0, 1.0), hs, radius)
    ));
    // Rim factor: 0 well inside, 1 right at the lip, eased over `band`.
    float e = clamp(1.0 + d / band, 0.0, 1.0);
    float rim = e * e;                           // wide, strong bend: the page visibly curves around the edge

    // Convex-lens bulge: like a water bead, the whole surface gathers light toward the centre,
    // strongest in the middle and handing off to rim refraction near the edge.
    float2 uv = p / hs;                          // -1..1 across the shape
    float bulge = max(1.0 - dot(uv, uv), 0.0) * (1.0 - rim);

    // Inward rim refraction + gentle centre magnification.
    float2 disp = n * (amount * rim) + uv * (amount * 0.5 * bulge);

    // Chromatic dispersion fans out toward the rim, like light splitting at a droplet's edge.
    float ca = chroma * (0.35 + rim);
    half4 g = content.eval(coord - disp);
    half r = content.eval(coord - disp * (1.0 + ca)).r;
    half b = content.eval(coord - disp * (1.0 - ca)).b;
    half4 col = half4(r, g.g, b, g.a);

    // Specular lip: a crisp highlight where the top-left of the bead catches the light.
    float lip = pow(clamp(dot(n, normalize(float2(-0.55, -0.83))), 0.0, 1.0), 8.0) * rim;
    col.rgb = col.rgb + lip * 0.6;

    return col;
}
"""

/** Holds the recorded page content that glass elements refract. */
@Stable
class GlassBackdrop internal constructor(internal val layer: GraphicsLayer) {
    internal var origin by mutableStateOf(Offset.Zero)
    internal var background by mutableStateOf(Color.Black)
    /**
     * A throttled snapshot of a *live* source (the WebView) to refract instead of [layer].
     * Recording a hardware WebView into [layer] every frame makes pages flicker, so for the
     * WebView we display it natively (see [glassSourceLive]) and sample this bitmap instead.
     * Null for ordinary Compose backdrops, which keep using the per-frame [layer].
     */
    var snapshot by mutableStateOf<ImageBitmap?>(null)
    /** Full-screen size of the live source, so [snapshot] can be scaled up to it. */
    var contentSize by mutableStateOf(Size.Zero)
    /**
     * Height (px, in content coordinates) the [snapshot] covers from the top. 0 = it covers the whole
     * content. When smaller (a live window copy that stops above the floating chrome so the glass
     * never samples itself), the rows below are filled by mirroring the strip above.
     */
    var snapshotHeight by mutableStateOf(0f)
    /** The snapshot we're fading away from (on a tab switch) and how far the new one has faded in (0..1). */
    var prevSnapshot by mutableStateOf<ImageBitmap?>(null)
    var prevHeight by mutableStateOf(0f)
    var blend by mutableStateOf(1f)
}

@Composable
fun rememberGlassBackdrop(): GlassBackdrop {
    val layer = rememberGraphicsLayer()
    return remember(layer) { GlassBackdrop(layer) }
}

/** A backdrop that is just one colour: glass over it frosts that colour instead of sampling the page. */
@Composable
fun rememberSolidBackdrop(color: Color): GlassBackdrop {
    val backdrop = rememberGlassBackdrop()
    backdrop.background = color
    return backdrop
}

/**
 * Marks ordinary **Compose** content glass elements should see through. Records it into the
 * backdrop layer every frame, which is cheap and stable for Compose content.
 * Do NOT use this to wrap a WebView — use [glassSourceLive], which never records it.
 */
fun Modifier.glassSource(backdrop: GlassBackdrop, background: Color): Modifier = this
    .onGloballyPositioned { backdrop.origin = it.positionInRoot() }
    .drawWithContent {
        backdrop.background = background
        backdrop.layer.record { this@drawWithContent.drawContent() }
        drawLayer(backdrop.layer)
    }

/**
 * Backdrop for a **live** source such as a WebView: it is painted natively (no per-frame
 * record, no graphics layer), so the WebView never flickers. Glass elements over it refract
 * [GlassBackdrop.snapshot] — a throttled bitmap the caller updates — instead of the layer.
 */
fun Modifier.glassSourceLive(backdrop: GlassBackdrop, background: Color): Modifier = this
    .onGloballyPositioned { backdrop.origin = it.positionInRoot() }
    .drawWithContent {
        backdrop.background = background
        backdrop.contentSize = size
        // Paint natively — never record the WebView into a layer (that makes it flash).
        drawContent()
    }

@Stable
data class GlassStyle(
    val tint: Color,
    val blur: Dp = 14.dp,
    val refraction: Dp = 22.dp,     // max displacement at the rim
    val band: Dp = 26.dp,           // how far in from the edge the lens reaches
    val chroma: Float = 0.12f,
    val sheen: Float = 0.10f,
    val rim: Float = 0.55f,
    /** Hairline outer edge that separates the glass from busy content. */
    val edge: Color = Color.Transparent,
)

/**
 * Real Liquid Glass material for floating chrome (tab bar, address bar, buttons).
 * [corner] is clamped to a capsule automatically.
 */
fun Modifier.liquidGlass(
    backdrop: GlassBackdrop,
    style: GlassStyle,
    corner: Dp = 1000.dp,
    /**
     * A flat colour laid over what the glass sees (under its tint, sheen and rim), read at draw time. Opaque, it
     * looks exactly like glass over a plain backdrop of that colour; its alpha blends between the two continuously.
     */
    flat: (() -> Color)? = null,
): Modifier = composed {
    val layer = rememberGraphicsLayer()
    var position by remember { mutableStateOf(Offset.Zero) }
    val refract = LocalGlassRefraction.current
    val shader = remember(style.refraction, refract) {
        if (refract && Build.VERSION.SDK_INT >= 33 && style.refraction > 0.dp) RuntimeShader(LENS_SHADER) else null
    }

    this
        .onGloballyPositioned { position = it.positionInRoot() }
        .drawBehind {
            val pad = maxOf((style.blur * 3).toPx(), style.refraction.toPx() * 1.5f)
            val r = min(corner.toPx(), size.minDimension / 2f)
            val rec = IntSize((size.width + pad * 2).toInt().coerceAtLeast(1), (size.height + pad * 2).toInt().coerceAtLeast(1))
            val dx = position.x - backdrop.origin.x
            val dy = position.y - backdrop.origin.y

            layer.record(size = rec) {
                drawRect(backdrop.background)
                translate(-dx + pad, -dy + pad) { drawBackdrop(backdrop) }
            }

            val blurPx = style.blur.toPx().coerceAtLeast(0.1f)
            val blur = RenderEffect.createBlurEffect(blurPx, blurPx, Shader.TileMode.CLAMP)
            layer.renderEffect = if (shader != null) {
                shader.setFloatUniform("origin", pad, pad)
                shader.setFloatUniform("size", size.width, size.height)
                shader.setFloatUniform("radius", r)
                shader.setFloatUniform("band", min(style.band.toPx(), size.minDimension / 2f))
                shader.setFloatUniform("amount", style.refraction.toPx())
                shader.setFloatUniform("chroma", style.chroma)
                RenderEffect.createChainEffect(
                    RenderEffect.createRuntimeShaderEffect(shader, "content"),
                    blur,
                ).asComposeRenderEffect()
            } else {
                blur.asComposeRenderEffect()
            }

            val shape = Path().apply {
                addRoundRect(RoundRect(0f, 0f, size.width, size.height, CornerRadius(r)))
            }
            clipPath(shape) {
                translate(-pad, -pad) { drawLayer(layer) }
                flat?.invoke()?.takeIf { it.alpha > 0f }?.let { drawRect(it) }
                drawRect(style.tint)
                drawRect(
                    Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = style.sheen), Color.Transparent),
                        endY = size.height * 0.6f,
                    )
                )
            }
            drawSpecularRim(r, style.rim)
            if (style.edge.alpha > 0f) {
                val e = 0.75.dp.toPx()
                drawRoundRect(
                    color = style.edge,
                    topLeft = Offset(e / 2, e / 2),
                    size = Size(size.width - e, size.height - e),
                    cornerRadius = CornerRadius(r - e / 2),
                    style = Stroke(e),
                )
            }
        }
}

/**
 * iOS scroll-edge effect: the content scrolled under a bar is blurred and tinted,
 * and the effect melts away over [fade] at the bottom instead of ending in a hard line.
 * The bar must be a *sibling* of the [glassSource] it samples, never inside it.
 */
fun Modifier.scrollEdge(
    backdrop: GlassBackdrop,
    tint: Color,
    blur: Dp = 22.dp,
    fade: Dp = 22.dp,
): Modifier = composed {
    val layer = rememberGraphicsLayer()
    var position by remember { mutableStateOf(Offset.Zero) }
    this
        .onGloballyPositioned { position = it.positionInRoot() }
        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
            val pad = (blur * 3).toPx()
            val rec = IntSize((size.width + pad * 2).toInt().coerceAtLeast(1), (size.height + pad * 2).toInt().coerceAtLeast(1))
            val dx = position.x - backdrop.origin.x
            val dy = position.y - backdrop.origin.y
            layer.record(size = rec) {
                drawRect(backdrop.background)
                translate(-dx + pad, -dy + pad) { drawLayer(backdrop.layer) }
            }
            val b = blur.toPx().coerceAtLeast(0.1f)
            layer.renderEffect = RenderEffect.createBlurEffect(b, b, Shader.TileMode.CLAMP).asComposeRenderEffect()
            translate(-pad, -pad) { drawLayer(layer) }
            drawRect(tint)
            val f = fade.toPx().coerceAtMost(size.height)
            drawRect(
                Brush.verticalGradient(
                    0f to Color.Black,
                    ((size.height - f) / size.height).coerceIn(0f, 1f) to Color.Black,
                    1f to Color.Transparent,
                ),
                blendMode = BlendMode.DstIn,
            )
            drawContent()
        }
}

/** A full-size blurred copy of [backdrop], for dimming the screen behind menus and sheets. */
fun Modifier.blurredBackdrop(backdrop: GlassBackdrop, blur: Dp): Modifier = composed {
    val layer = rememberGraphicsLayer()
    var position by remember { mutableStateOf(Offset.Zero) }
    // What the blurred layer holds. It is recorded in the backdrop's own coordinates, so when this element
    // moves (a sheet sliding in) the same blurred picture is only shifted: nothing is recorded or blurred again.
    val recorded = remember { arrayOfNulls<Any>(1) }
    val extent = remember { floatArrayOf(0f, 0f) }
    this
        .onGloballyPositioned { position = it.positionInRoot() }
        .drawBehind {
            val pad = (blur * 2).toPx()
            val at = position - backdrop.origin                          // this element, in backdrop coordinates
            val needW = maxOf(backdrop.contentSize.width, at.x + size.width, extent[0])
            val needH = maxOf(backdrop.contentSize.height, at.y + size.height, extent[1])
            val b = blur.toPx().coerceAtLeast(0.1f)
            val key = listOf(backdrop.snapshot, backdrop.prevSnapshot, backdrop.blend, backdrop.snapshotHeight, backdrop.prevHeight,
                backdrop.contentSize, backdrop.background, needW, needH, b)
            if (recorded[0] != key) {
                recorded[0] = key
                extent[0] = needW; extent[1] = needH
                layer.record(size = IntSize((needW + pad * 2).toInt().coerceAtLeast(1), (needH + pad * 2).toInt().coerceAtLeast(1))) {
                    drawRect(backdrop.background)
                    translate(pad, pad) { drawBackdrop(backdrop) }
                }
                layer.renderEffect = RenderEffect.createBlurEffect(b, b, Shader.TileMode.CLAMP).asComposeRenderEffect()
            }
            // The same area as before: this element and the blur's margin around it.
            clipRect(-pad, -pad, size.width + pad, size.height + pad) { translate(-at.x - pad, -at.y - pad) { drawLayer(layer) } }
        }
}

/**
 * Paints the backdrop's content in its own coordinates: the live window-copy snapshot when there is
 * one (scaled up; rows under the floating chrome are mirrored from the strip above), otherwise the
 * recorded Compose layer.
 */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawBackdrop(backdrop: GlassBackdrop) {
    val snap = backdrop.snapshot
    val cs = backdrop.contentSize
    if (snap != null && cs.width > 0f && cs.height > 0f) {
        val prev = backdrop.prevSnapshot
        val blend = backdrop.blend
        if (prev != null && blend < 1f) {
            drawSnap(prev, backdrop.prevHeight, cs, 1f)
            drawSnap(snap, backdrop.snapshotHeight, cs, blend.coerceIn(0f, 1f))
        } else {
            drawSnap(snap, backdrop.snapshotHeight, cs, 1f)
        }
    } else {
        drawLayer(backdrop.layer)
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawSnap(snap: ImageBitmap, height: Float, cs: Size, alpha: Float) {
    val regionH = if (height > 0f) height else cs.height
    val dst = IntSize(cs.width.toInt(), regionH.toInt().coerceAtLeast(1))
    drawImage(
        image = snap, srcOffset = IntOffset.Zero, srcSize = IntSize(snap.width, snap.height),
        dstOffset = IntOffset.Zero, dstSize = dst, alpha = alpha, filterQuality = FilterQuality.Medium,
    )
    if (height > 0f) {
        withTransform({ scale(1f, -1f, Offset(0f, regionH)) }) {
            drawImage(
                image = snap, srcOffset = IntOffset.Zero, srcSize = IntSize(snap.width, snap.height),
                dstOffset = IntOffset.Zero, dstSize = dst, alpha = alpha, filterQuality = FilterQuality.Medium,
            )
        }
    }
}

/** The bright, angle-dependent edge highlight of glass. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawSpecularRim(radius: Float, strength: Float) {
    val w = 1.dp.toPx()
    drawRoundRect(
        brush = Brush.linearGradient(
            0f to Color.White.copy(alpha = strength),
            0.35f to Color.White.copy(alpha = strength * 0.12f),
            0.65f to Color.White.copy(alpha = strength * 0.08f),
            1f to Color.White.copy(alpha = strength * 0.6f),
            start = Offset.Zero,
            end = Offset(size.width, size.height),
        ),
        topLeft = Offset(w / 2, w / 2),
        size = Size(size.width - w, size.height - w),
        cornerRadius = CornerRadius(radius - w / 2),
        style = Stroke(w),
    )
}

/**
 * Lightweight glass for small controls drawn *inside* content (buttons over
 * page content): translucent fill + specular rim, no backdrop needed.
 */
fun Modifier.glassChip(tint: Color = Color.White.copy(alpha = 0.16f), corner: Dp = 1000.dp, rim: Float = 0.5f): Modifier =
    this
        .clip(RoundedCornerShape(corner))
        .background(tint)
        .drawBehind {
            val r = min(corner.toPx(), size.minDimension / 2f)
            drawRect(
                Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.10f), Color.Transparent), endY = size.height * 0.6f)
            )
            drawSpecularRim(r, rim)
        }
