package com.wangzan101.mika.fork.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wangzan101.mika.ui.components.CapabilityTag
import com.wangzan101.mika.ui.components.MikaCard
import com.wangzan101.mika.ui.components.StatusPill
import com.wangzan101.mika.ui.components.PillTone
import com.wangzan101.mika.ui.theme.MikaIcons
import com.wangzan101.mika.ui.theme.MikaShapes
import com.wangzan101.mika.ui.theme.MikaTheme
import com.wangzan101.mika.ui.theme.MikaType

/**
 * FORK(coding): the small pieces of the Git panel. They only draw what [GitSheet] hands them:
 * no git call and no login state live here, so the panel file stays about the flow.
 */

/** One small heading above a block. */
@Composable
fun GitSectionLabel(text: String, trailing: String = "") {
    val c = MikaTheme.colors
    Row(
        Modifier.fillMaxWidth().padding(start = 2.dp, top = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(text, style = MikaType.Label.copy(fontWeight = FontWeight.SemiBold), color = c.ink3, modifier = Modifier.weight(1f))
        if (trailing.isNotBlank()) Text(trailing, style = MikaType.Hint, color = c.ink3)
    }
}

/** Who is signed in: round glyph, name and login, what the token may do, the scopes it has. */
@Composable
fun GitAccountCard(
    name: String,
    user: String,
    canPush: Boolean,
    scopes: String,
    method: String,
) {
    val c = MikaTheme.colors
    MikaCard {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(Modifier.size(36.dp).background(c.accentSoft, CircleShape), contentAlignment = Alignment.Center) {
                Icon(MikaIcons.Key, null, Modifier.size(18.dp), tint = c.accent)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    name.ifBlank { user },
                    style = MikaType.BodyStrong, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "@$user · $method", style = MikaType.Hint, color = c.ink3, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            StatusPill(
                if (canPush) "can push" else "read only",
                if (canPush) PillTone.Ok else PillTone.Warn,
            )
        }
        if (scopes.isNotBlank()) {
            Row(
                Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                scopes.split(",", " ").map { it.trim() }.filter { it.isNotEmpty() }.take(4).forEach {
                    CapabilityTag(it, if (it == "repo" || it == "write") com.wangzan101.mika.ui.components.TagTone.Accent else com.wangzan101.mika.ui.components.TagTone.Neutral)
                }
            }
        }
    }
}

/** A scope the login asks for: tick, name, and what it lets the app do. */
@Composable
fun GitScopeRow(title: String, detail: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val c = MikaTheme.colors
    Row(
        Modifier.fillMaxWidth().clip(MikaShapes.Tile).clickable { onChange(!checked) }.padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Checkbox(checked, { onChange(it) })
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(title, style = MikaType.Value.copy(fontWeight = FontWeight.Medium), color = c.ink)
            Text(detail, style = MikaType.Hint, color = c.ink3)
        }
    }
}

/** The device code, big enough to read on a phone and tap-copyable. */
@Composable
fun GitDeviceCode(code: String, onCopy: () -> Unit) {
    val c = MikaTheme.colors
    Column(
        Modifier.fillMaxWidth().clip(MikaShapes.Card).background(c.accentSoft).clickable(onClick = onCopy)
            .padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            code,
            style = MikaType.Display.copy(letterSpacing = 6.sp, fontFamily = FontFamily.Monospace),
            color = c.accent,
        )
        Text("Tap the code to copy it", style = MikaType.Hint, color = c.ink3)
    }
}

/** A branch name and its counts, as one line. */
@Composable
fun GitBranchLine(branch: String, ahead: Int, behind: Int, changes: Int, detached: Boolean) {
    val c = MikaTheme.colors
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(MikaIcons.Code, null, Modifier.size(16.dp), tint = c.ink3)
        Text(
            if (detached) "detached head" else branch.ifBlank { "…" },
            style = MikaType.BodyStrong, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (ahead > 0) StatusPill("↑$ahead", PillTone.Accent)
        if (behind > 0) StatusPill("↓$behind", PillTone.Warn)
        if (changes > 0) StatusPill("$changes changed", PillTone.Neutral)
    }
}

/** One changed file: kind pill, path, and a compact diff-status chip. */
@Composable
fun GitChangeRow(kind: String, path: String, selected: Boolean, onClick: () -> Unit, diffStatus: String = "") {
    val c = MikaTheme.colors
    val tone = when (kind) {
        "Conflict" -> PillTone.Warn
        "New" -> PillTone.Accent
        "Staged" -> PillTone.Ok
        else -> PillTone.Neutral
    }
    Row(
        Modifier.fillMaxWidth()
            .clip(MikaShapes.Tile)
            .then(if (selected) Modifier.background(c.accentSoft) else Modifier)
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        StatusPill(kind, tone)
        Box(Modifier.weight(1f).padding(horizontal = 4.dp)) {
            Column {
                Text(path, style = MikaType.Value, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (diffStatus.isNotBlank()) {
                    Text(diffStatus, style = MikaType.Micro, color = c.ink3)
                }
            }
        }
        if (diffStatus.isNotBlank()) {
            Icon(MikaIcons.Chevron, null, Modifier.size(12.dp), tint = c.ink3)
        }
    }
}

/** Diff, commit list or log: monospace text in a quiet box that scrolls on its own. */
@Composable
fun GitCodeBlock(text: String, tag: String = "", maxHeight: Int = 220) {
    val c = MikaTheme.colors
    Box(
        Modifier.fillMaxWidth().clip(MikaShapes.Tile)
            .background(c.fill)
            .heightIn(max = maxHeight.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .then(if (tag.isNotBlank()) Modifier.testTag(tag) else Modifier),
    ) {
        Text(
            text,
            style = MonoText, color = c.ink2,
        )
    }
}

private val MonoText: TextStyle = MikaType.Hint.copy(
    fontFamily = FontFamily.Monospace,
    fontSize = 11.5.sp,
    lineHeight = 16.sp,
)

/** An empty-state line in a card. */
@Composable
fun GitEmpty(text: String) {
    val c = MikaTheme.colors
    Row(
        Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(MikaIcons.Check, null, Modifier.size(14.dp), tint = c.ok)
        Text(text, style = MikaType.Hint, color = c.ink3)
    }
}

/** A short inline hint with an optional warning tone. */
@Composable
fun GitHint(text: String, bad: Boolean = false, tag: String = "") {
    val c = MikaTheme.colors
    Text(
        text, style = MikaType.Hint, color = if (bad) c.bad else c.ink3,
        modifier = if (tag.isNotBlank()) Modifier.testTag(tag) else Modifier,
    )
}

/** The icon circle used in the dialog title. */
@Composable
fun GitTitleIcon(icon: ImageVector) {
    val c = MikaTheme.colors
    Box(
        Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(c.accentSoft),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, Modifier.size(19.dp), tint = c.accent) }
}
