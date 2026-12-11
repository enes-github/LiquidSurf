package com.example.liquidsurf.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.liquidsurf.ui.glass.GlassBackdrop
import com.example.liquidsurf.ui.glass.liquidGlass
import com.example.liquidsurf.ui.theme.AppTheme
import com.example.liquidsurf.ui.theme.menuGlass

@Composable
fun LinkContextMenu(
    url: String,
    backdrop: GlassBackdrop,
    onOpenNewTab: () -> Unit,
    onOpenIncognito: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onDismiss: () -> Unit,
    /** More actions, shown between opening and copying. */
    more: List<SheetAction> = emptyList(),
) {
    val c = AppTheme.colors
    Box(
        Modifier
            .fillMaxSize()
            // Only a faint dim — the menu card itself is the glass that blurs what's behind it,
            // so the rest of the page stays sharp.
            .background(Color.Black.copy(alpha = if (c.isDark) 0.18f else 0.08f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            ),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            Modifier
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 14.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .liquidGlass(backdrop, menuGlass(c.isDark), corner = 24.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) {}
                .heightIn(max = 560.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            // The link, at the top.
            Text(
                url,
                style = AppTheme.type.footnote,
                color = c.secondaryLabel,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
            )
            HorizontalDivider(thickness = 0.5.dp, color = c.separator.copy(alpha = 0.5f))
            ActionRow("Open in New Tab", Icons.AutoMirrored.Rounded.OpenInNew) { onDismiss(); onOpenNewTab() }
            ActionRow("Open in Incognito", Icons.Rounded.VisibilityOff) { onDismiss(); onOpenIncognito() }
            more.forEach { action -> ActionRow(action.label, action.icon) { onDismiss(); action.run() } }
            ActionRow("Copy Link", Icons.Rounded.ContentCopy) { onDismiss(); onCopy() }
            ActionRow("Share…", Icons.Rounded.IosShare) { onDismiss(); onShare() }
        }
    }
}

@Composable
private fun ActionRow(label: String, icon: ImageVector, onClick: () -> Unit) {
    val c = AppTheme.colors
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = AppTheme.type.callout, color = c.label, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(12.dp))
        Icon(icon, null, tint = c.label, modifier = Modifier.size(20.dp))
    }
}
