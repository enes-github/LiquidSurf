package com.example.liquidsurf.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.width
import androidx.activity.compose.BackHandler
import com.example.liquidsurf.ui.theme.AppTheme
import kotlinx.coroutines.launch
import kotlin.math.abs

private class WelcomePage(val demo: Int?, val icon: androidx.compose.ui.graphics.vector.ImageVector, val title: String, val text: String)

private val WelcomePages = listOf(
    WelcomePage(null, Icons.Rounded.Public, "Welcome to LiquidSurf", "A fast, private browser with a Liquid Glass look. Here's a quick tour of what it can do — and the gestures that are easy to miss."),
    WelcomePage(6, Icons.Rounded.AutoAwesome, "Your Start Page", "Favorites you can place anywhere, the sites you visit most, and your reading list — all in one calm page you can rearrange."),
    WelcomePage(1, Icons.Rounded.AutoAwesome, "News, one pull away", "Pull the news feed up from the bottom. A slow pull resists, a fast flick gives way. Pick your language, provider and topics in Settings."),
    WelcomePage(0, Icons.Rounded.AutoAwesome, "Swipe between tabs", "Slide the address bar left or right to flip through your tabs. Hold the Tabs button for a new one."),
    WelcomePage(12, Icons.Rounded.AutoAwesome, "Hide the navbar", "Drag the address bar down to tuck the whole navbar away. Swipe up on the little handle to bring it back."),
    WelcomePage(5, Icons.Rounded.AutoAwesome, "Tabs and groups", "Hold a tab and drag it onto another to make a group. Swipe a tab away to close it, and filter to private tabs or groups at the top."),
    WelcomePage(null, Icons.Rounded.Security, "Private by design", "Ads and trackers are blocked, every site has its own settings, and private tabs can ask for your fingerprint before opening."),
    WelcomePage(null, Icons.Rounded.AutoAwesome, "You're all set", "Every gesture is in Settings → Help & Feedback → Gesture Guide, any time you want a reminder."),
)

/**
 * First-launch walkthrough: what the app does, with short looping demos of the gestures people miss.
 * Skippable; also reachable from Settings → Help & Feedback.
 */
@Composable
fun WelcomeTour(onDone: () -> Unit) {
    val c = AppTheme.colors
    val pager = rememberPagerState { WelcomePages.size }
    val scope = rememberCoroutineScope()
    val last = pager.currentPage == WelcomePages.lastIndex
    BackHandler(enabled = true) { onDone() }

    Box(
        Modifier.fillMaxSize().background(c.background).drawBehind {
            drawRect(Brush.radialGradient(listOf(c.accent.copy(alpha = if (c.isDark) 0.30f else 0.18f), Color.Transparent), center = Offset(size.width * 0.15f, size.height * 0.05f), radius = size.width))
            drawRect(Brush.radialGradient(listOf(Color(0xFFBF5AF2).copy(alpha = if (c.isDark) 0.18f else 0.10f), Color.Transparent), center = Offset(size.width * 0.95f, size.height * 0.4f), radius = size.width * 0.8f))
        },
    ) {
        HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
            val p = WelcomePages[page]
            // Pages ease in/out as they slide: they shrink and fade a little at the edges.
            val offset = abs((pager.currentPage - page) + pager.currentPageOffsetFraction).coerceIn(0f, 1f)
            Column(
                Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 32.dp)
                    .graphicsLayer { alpha = 1f - 0.6f * offset; val s = 1f - 0.06f * offset; scaleX = s; scaleY = s },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                if (page == 0) {
                    Box(Modifier.size(104.dp).clip(RoundedCornerShape(30.dp))) {
                        listOf(com.example.liquidsurf.R.drawable.ic_launcher_background, com.example.liquidsurf.R.drawable.ic_launcher_foreground).forEach { layer ->
                            androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(layer), null, Modifier.fillMaxSize().graphicsLayer { scaleX = 1.5f; scaleY = 1.5f })
                        }
                    }
                } else if (p.demo != null) {
                    GestureDemo(p.demo, Modifier.fillMaxWidth().height(300.dp))
                } else {
                    Box(
                        Modifier.size(104.dp).clip(RoundedCornerShape(30.dp)).background(Brush.linearGradient(listOf(c.accent, c.accent.copy(alpha = 0.6f)))),
                        contentAlignment = Alignment.Center,
                    ) { Icon(p.icon, null, tint = Color.White, modifier = Modifier.size(54.dp)) }
                }
                Spacer(Modifier.height(30.dp))
                Text(p.title, style = AppTheme.type.title1.copy(fontWeight = FontWeight.Bold), color = c.label, textAlign = TextAlign.Center)
                Spacer(Modifier.height(12.dp))
                Text(p.text, style = AppTheme.type.callout, color = c.secondaryLabel, textAlign = TextAlign.Center)
                Spacer(Modifier.height(120.dp))
            }
        }

        // Skip
        Box(Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(12.dp)) {
            if (!last) {
                Text(
                    "Skip", style = AppTheme.type.headline, color = c.accent,
                    modifier = Modifier.clip(CircleShape).bounceClick(pressedScale = 0.92f, onClick = onDone).padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }

        // Dots + the main button
        Column(
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 26.dp, start = 32.dp, end = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                repeat(WelcomePages.size) { i ->
                    val sel = i == pager.currentPage
                    Box(
                        Modifier.height(7.dp).width(if (sel) 22.dp else 7.dp).clip(CircleShape)
                            .background(if (sel) c.accent else c.tertiaryLabel.copy(alpha = 0.5f)),
                    )
                }
            }
            Spacer(Modifier.height(20.dp))
            Box(
                Modifier.fillMaxWidth().height(52.dp).clip(CircleShape).background(c.accent)
                    .bounceClick(pressedScale = 0.97f) {
                        if (last) onDone() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
                    },
                contentAlignment = Alignment.Center,
            ) { Text(if (last) "Get Started" else "Continue", style = AppTheme.type.headline, color = Color.White) }
        }
    }
}
