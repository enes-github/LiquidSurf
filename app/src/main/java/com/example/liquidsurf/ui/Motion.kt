package com.example.liquidsurf.ui

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween

/**
 * Motion tokens, shared with LiquidTube (same numbers in both apps):
 *
 *   quick     150 ms   FastOutSlowIn        small state changes (chevrons, ticks, fades of a control)
 *   standard  250 ms   FastOutSlowIn        cards, rows, content size, the theme crossfade uses 300 ms
 *   page      400 ms   CubicBezier(0.2, 0.9, 0.1, 1)   pushes and big transitions
 *   soft      spring(dampingRatio = 0.8, stiffness = 400)   sliding pills, gentle settles
 *   bouncy    spring(dampingRatio = 0.7, stiffness = 600)   pops and lifts
 *   stagger   40 ms between items, 250 ms each, 12 dp rise (first appearance only)
 *
 * With the system's "Remove animations" on (animator duration scale 0), every token is instant.
 */
object Motion {
    const val QUICK = 150
    const val STANDARD = 250
    const val THEME = 300
    const val PAGE = 400
    const val STAGGER = 40
    val PushEasing = CubicBezierEasing(0.2f, 0.9f, 0.1f, 1f)

    /** False when the system asks for no animations; read once per process start and on [refresh]. */
    @Volatile var enabled: Boolean = true
        private set

    /** Reads the system's animator duration scale (0 = animations removed). */
    fun refresh(context: android.content.Context) {
        enabled = runCatching {
            android.provider.Settings.Global.getFloat(context.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
        }.getOrDefault(true)
    }

    fun <T> quick(): androidx.compose.animation.core.FiniteAnimationSpec<T> = if (enabled) tween(QUICK, easing = FastOutSlowInEasing) else snap()
    fun <T> standard(): androidx.compose.animation.core.FiniteAnimationSpec<T> = if (enabled) tween(STANDARD, easing = FastOutSlowInEasing) else snap()
    fun <T> theme(): androidx.compose.animation.core.FiniteAnimationSpec<T> = if (enabled) tween(THEME, easing = FastOutSlowInEasing) else snap()
    fun <T> page(): androidx.compose.animation.core.FiniteAnimationSpec<T> = if (enabled) tween(PAGE, easing = PushEasing) else snap()
    fun <T> soft(): androidx.compose.animation.core.FiniteAnimationSpec<T> = if (enabled) spring(dampingRatio = 0.8f, stiffness = 400f) else snap()
    fun <T> bouncy(): androidx.compose.animation.core.FiniteAnimationSpec<T> = if (enabled) spring(dampingRatio = 0.7f, stiffness = 600f) else snap()

    /** Delay of the [index]th item of a staggered entrance (0 when animations are off). */
    fun staggerDelay(index: Int): Int = if (enabled) (index.coerceAtLeast(0) * STAGGER).coerceAtMost(STAGGER * 8) else 0
}
