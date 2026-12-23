package com.wangzan101.mika.fork.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.wangzan101.mika.ui.components.pressScale
import com.wangzan101.mika.ui.theme.MikaIcons
import com.wangzan101.mika.ui.theme.MikaMotion
import com.wangzan101.mika.ui.theme.MikaShapes
import com.wangzan101.mika.ui.theme.MikaTheme
import com.wangzan101.mika.ui.theme.MikaType

/**
 * Chat / Code switch at the top of the sidebar. The active side uses the theme accent colour
 * (`accent` fill with `onAccent` content), so it follows the user's accent choice in light and
 * dark mode. The track uses the app fill colour and the same type size as the chat rows.
 */
@Composable
fun CodingModeSwitch(code: Boolean, onSelect: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().clip(MikaShapes.Chip).background(MikaTheme.colors.fill).padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        ModeSegment("Chat", MikaIcons.Message, selected = !code, tag = "drawer-mode-chat") { onSelect(false) }
        ModeSegment("Code", MikaIcons.Code, selected = code, tag = "drawer-mode-code") { onSelect(true) }
    }
}

@Composable
private fun RowScope.ModeSegment(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    tag: String,
    onClick: () -> Unit,
) {
    val c = MikaTheme.colors
    val reduce = MikaTheme.reduceMotion
    val bg by animateColorAsState(
        if (selected) c.accent else Color.Transparent, MikaMotion.switch(reduce), label = "mode-bg",
    )
    val fg by animateColorAsState(
        if (selected) c.onAccent else c.ink2, MikaMotion.switch(reduce), label = "mode-fg",
    )
    val interaction = remember { MutableInteractionSource() }
    Box(
        Modifier.weight(1f).height(40.dp)
            .pressScale(interactionSource = interaction, targetScale = 0.98f)
            .clip(MikaShapes.Tile).background(bg)
            .selectable(
                selected = selected, interactionSource = interaction,
                indication = LocalIndication.current, role = Role.Tab, onClick = onClick,
            )
            .testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(icon, null, Modifier.size(16.dp), tint = fg)
            Text(label, style = MikaType.BodyStrong, color = fg, maxLines = 1)
        }
    }
}
