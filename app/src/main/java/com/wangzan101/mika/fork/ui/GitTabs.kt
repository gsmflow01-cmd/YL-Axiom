package com.wangzan101.mika.fork.ui

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wangzan101.mika.fork.git.GitHubApi
import com.wangzan101.mika.ui.components.PillTone
import com.wangzan101.mika.ui.components.StatusPill
import com.wangzan101.mika.ui.components.pressScale
import com.wangzan101.mika.ui.theme.MikaIcons
import com.wangzan101.mika.ui.theme.MikaShapes
import com.wangzan101.mika.ui.theme.MikaTheme
import com.wangzan101.mika.ui.theme.MikaType

/**
 * FORK(coding): the parts of the GitHub screen that are about looking, not about running git —
 * the tab strip, the diff, the commit list and the pull request and issue rows.
 *
 * The diff colours follow github.com: a green row for an added line, a red row for a removed one,
 * a soft blue row for a hunk header, and the code inside keeps its syntax colours.
 */

/** The tab strip: one row of pills, scrolls sideways when the phone is narrow. */
@Composable
fun GitTabBar(
    tabs: List<String>,
    selected: Int,
    badges: Map<Int, String> = emptyMap(),
    onSelect: (Int) -> Unit,
) {
    val c = MikaTheme.colors
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).testTag("git-tabs"),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        tabs.forEachIndexed { index, label ->
            val on = index == selected
            val interaction = remember { MutableInteractionSource() }
            // Selected tab uses the black/white control colors from the new buttons.
            Row(
                Modifier.clip(RoundedCornerShape(50))
                    .pressScale(interactionSource = interaction, targetScale = 0.98f)
                    .background(if (on) c.ink else c.fill)
                    .clickable(
                        interactionSource = interaction, indication = LocalIndication.current,
                        onClickLabel = label,
                    ) { onSelect(index) }
                    .padding(horizontal = 12.dp, vertical = 7.dp)
                    .testTag("git-tab-$index"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Text(
                    label, style = MikaType.Label.copy(fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium),
                    color = if (on) c.surface else c.ink2,
                )
                val badge = badges[index]
                if (!badge.isNullOrBlank()) {
                    Box(
                        Modifier.clip(CircleShape).background(if (on) c.surface else c.greySoft)
                            .padding(horizontal = 5.dp, vertical = 1.dp),
                    ) {
                        Text(
                            badge, style = MikaType.Micro.copy(fontSize = 10.sp),
                            color = if (on) c.ink else c.ink2,
                        )
                    }
                }
            }
        }
    }
}

/** `+N −M` in the two colours GitHub uses. */
@Composable
fun GitDiffStats(added: Int, removed: Int) {
    val c = MikaTheme.colors
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("+$added", style = MikaType.Micro.copy(fontWeight = FontWeight.SemiBold), color = c.ok)
        Text("−$removed", style = MikaType.Micro.copy(fontWeight = FontWeight.SemiBold), color = c.bad)
    }
}

/**
 * One unified diff, drawn like a GitHub review: line numbers on both sides, a sign, and the coloured
 * background for the added and removed rows. [path] gives the file type for the syntax colours.
 */
@Composable
fun GitDiffView(diff: String, path: String, maxHeight: Int = 420) {
    val c = MikaTheme.colors
    val lines = remember(diff) { CodeHighlight.diffLines(diff).take(MAX_DIFF_LINES) }
    val (added, removed) = remember(diff) { CodeHighlight.diffStats(diff) }
    val body = remember(diff, path) {
        lines.map { line ->
            val text = when (line.kind) {
                CodeHighlight.DiffKind.Added,
                CodeHighlight.DiffKind.Removed,
                CodeHighlight.DiffKind.Context,
                -> CodeHighlight.highlightLine(line.text.drop(1), path, c)
                else -> AnnotatedString(line.text)
            }
            line to text
        }
    }
    Column(Modifier.fillMaxWidth().clip(MikaShapes.Card).background(c.surface)) {
        Row(
            Modifier.fillMaxWidth().background(c.fill).padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            GitDiffStats(added, removed)
            Spacer(Modifier.weight(1f))
            Text("${lines.size} lines", style = MikaType.Micro, color = c.ink3)
        }
        Box(Modifier.fillMaxWidth().height(0.5.dp).background(c.hair))
        Column(
            Modifier.fillMaxWidth().heightIn(max = maxHeight.dp)
                .verticalScroll(rememberScrollState()).testTag("git-diff"),
        ) {
            body.forEach { (line, text) ->
                val bg = when (line.kind) {
                    CodeHighlight.DiffKind.Added -> c.ok.copy(alpha = if (c.isDark) 0.16f else 0.10f)
                    CodeHighlight.DiffKind.Removed -> c.bad.copy(alpha = if (c.isDark) 0.16f else 0.10f)
                    CodeHighlight.DiffKind.Hunk -> c.accentSoft
                    CodeHighlight.DiffKind.FileHead -> c.fill
                    else -> androidx.compose.ui.graphics.Color.Transparent
                }
                val ink = when (line.kind) {
                    CodeHighlight.DiffKind.Hunk -> c.accent
                    CodeHighlight.DiffKind.FileHead -> c.ink
                    CodeHighlight.DiffKind.Meta -> c.ink3
                    else -> c.ink
                }
                Row(
                    Modifier.fillMaxWidth().background(bg).padding(horizontal = 6.dp, vertical = 1.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Text(
                        (line.oldNo?.toString() ?: "").padStart(4),
                        style = MonoSmall.copy(textAlign = TextAlign.End), color = c.ink3,
                        modifier = Modifier.widthIn(min = 30.dp),
                    )
                    Text(
                        (line.newNo?.toString() ?: "").padStart(4),
                        style = MonoSmall.copy(textAlign = TextAlign.End), color = c.ink3,
                        modifier = Modifier.widthIn(min = 30.dp).padding(start = 4.dp),
                    )
                    val sign = when (line.kind) {
                        CodeHighlight.DiffKind.Added -> "+"
                        CodeHighlight.DiffKind.Removed -> "−"
                        else -> ""
                    }
                    Text(
                        sign, style = MonoSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (line.kind == CodeHighlight.DiffKind.Added) c.ok else c.bad,
                        modifier = Modifier.widthIn(min = 12.dp).padding(horizontal = 3.dp),
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text, style = MonoSmall.copy(color = ink),
                        softWrap = false,
                    )
                }
            }
            if (lines.size >= MAX_DIFF_LINES) {
                Text(
                    "… the diff is longer. Open the file to see the rest.",
                    style = MikaType.Micro, color = c.ink3, modifier = Modifier.padding(10.dp),
                )
            }
        }
    }
}

/** Latest commits: short hash, subject, and the day. */
@Composable
fun GitCommitList(text: String, tag: String = "git-commits") {
    val c = MikaTheme.colors
    val rows = remember(text) {
        text.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.map { line ->
            val parts = line.split(" ", limit = 3)
            Triple(parts.getOrNull(0).orEmpty(), parts.getOrNull(1).orEmpty(), parts.getOrNull(2).orEmpty())
        }.toList()
    }
    if (rows.isEmpty()) {
        Text("No commit yet.", style = MikaType.Hint, color = c.ink3)
        return
    }
    Column(Modifier.fillMaxWidth().testTag(tag), verticalArrangement = Arrangement.spacedBy(1.dp)) {
        rows.forEach { (hash, date, subject) ->
            Row(
                Modifier.fillMaxWidth().clip(MikaShapes.Tile)
                    .padding(horizontal = 8.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(Modifier.clip(RoundedCornerShape(6.dp)).background(c.fill).padding(horizontal = 5.dp, vertical = 2.dp)) {
                    Text(
                        hash.take(8), style = MonoSmall, color = c.accent,
                        maxLines = 1,
                    )
                }
                Text(
                    subject.ifBlank { "—" }, style = MikaType.Hint, color = c.ink,
                    maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                )
                if (date.isNotBlank()) Text(date, style = MikaType.Micro, color = c.ink3)
            }
        }
    }
}

/** One open pull request. A tap opens it on github.com. */
@Composable
fun GitPullRow(pull: GitHubApi.PullRow) {
    val c = MikaTheme.colors
    val uri = LocalUriHandler.current
    Row(
        Modifier.fillMaxWidth().clip(MikaShapes.Tile)
            .clickable { if (pull.url.isNotBlank()) runCatching { uri.openUri(pull.url) } }
            .padding(horizontal = 8.dp, vertical = 9.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            Modifier.width(34.dp).clip(CircleShape)
                .background(if (pull.draft) c.greySoft else c.okSoft).padding(vertical = 3.dp),
        ) {
            Text(
                "#${pull.number}", style = MikaType.Micro.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
                color = if (pull.draft) c.ink2 else c.ok, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                pull.title.ifBlank { "No title" }, style = MikaType.Value, color = c.ink,
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            Text(
                buildString {
                    if (pull.user.isNotBlank()) append("@").append(pull.user).append(" · ")
                    append(pull.head.ifBlank { "?" }).append(" → ").append(pull.base.ifBlank { "?" })
                },
                style = MikaType.Micro, color = c.ink3, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        if (pull.draft) StatusPill("draft", PillTone.Neutral)
        Icon(MikaIcons.Arrow, null, Modifier.width(12.dp).padding(top = 3.dp), tint = c.ink3)
    }
}

/** One open issue with its labels. A tap opens it on github.com. */
@Composable
fun GitIssueRow(issue: GitHubApi.IssueRow) {
    val c = MikaTheme.colors
    val uri = LocalUriHandler.current
    Row(
        Modifier.fillMaxWidth().clip(MikaShapes.Tile)
            .clickable { if (issue.url.isNotBlank()) runCatching { uri.openUri(issue.url) } }
            .padding(horizontal = 8.dp, vertical = 9.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            Modifier.width(34.dp).clip(CircleShape)
                .background(c.warnSoft).padding(vertical = 3.dp),
        ) {
            Text(
                "#${issue.number}", style = MikaType.Micro.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
                color = c.warn, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
            )
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                issue.title.ifBlank { "No title" }, style = MikaType.Value, color = c.ink,
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            Text(
                buildString {
                    if (issue.user.isNotBlank()) append("@").append(issue.user)
                    if (issue.labels.isNotEmpty()) {
                        if (isNotEmpty()) append(" · ")
                        append(issue.labels.take(3).joinToString(" · "))
                    }
                },
                style = MikaType.Micro, color = c.ink3, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(MikaIcons.Arrow, null, Modifier.width(12.dp).padding(top = 3.dp), tint = c.ink3)
    }
}

private val MonoSmall = MikaType.Micro.copy(
    fontFamily = FontFamily.Monospace,
    fontSize = 11.sp,
    lineHeight = 16.sp,
)

private const val MAX_DIFF_LINES = 800
