package com.wangzan101.mika.fork.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wangzan101.mika.ui.MarkdownText
import com.wangzan101.mika.ui.theme.MikaIcons
import com.wangzan101.mika.ui.theme.MikaShapes
import com.wangzan101.mika.ui.theme.MikaTheme
import com.wangzan101.mika.ui.theme.MikaType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.DecimalFormat

/**
 * FORK(coding): the workspace Explorer — a real file tree, a sorted list, an ignore filter with an
 * eye, a search over the whole tree, a code viewer with colours, and a Markdown preview for README
 * files.
 *
 * It reads the workspace folder on this phone with plain `java.io.File`, so it works even when the
 * sandbox cannot start. Every read happens off the main thread.
 */

/** The file tree row the list draws; [rel] is the path from the workspace root. */
private data class ExplorerEntry(
    val rel: String,
    val name: String,
    val isDir: Boolean,
    val size: Long,
    val depth: Int,
    val dimmed: Boolean,
)

private enum class ExplorerSort(val label: String) {
    NameAsc("Name A→Z"),
    NameDesc("Name Z→A"),
    SizeDesc("Big first"),
}

/**
 * Which names are not interesting in a code project. These are hidden while "Ignore" is on, and
 * any line of the workspace `.gitignore` adds to them.
 */
private object ExplorerIgnore {
    private val builtIn = setOf(
        ".git", "node_modules", "build", "dist", ".gradle", ".idea", ".vscode", "__pycache__",
        "target", "vendor", "coverage", ".next", ".nuxt", ".venv", "venv", "Pods", ".dart_tool",
        ".cache", "out", ".kotlin", ".cxx", ".externalNativeBuild", ".terragrunt-cache",
    )

    /** Reads the simple rules of a `.gitignore`: names, and names with a wildcard. */
    fun rulesOf(root: File): List<String> = runCatching {
        val file = File(root, ".gitignore")
        if (!file.isFile) return emptyList()
        file.readLines().take(400).map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") && !it.startsWith("!") }
            .map { it.removePrefix("/").trimEnd('/') }
            .filter { it.isNotEmpty() && !it.contains('/') }
    }.getOrDefault(emptyList())

    fun shouldHide(name: String, rules: List<String>): Boolean {
        if (name in builtIn) return true
        return rules.any { rule ->
            when {
                rule.contains('*') -> wildcard(rule).matches(name)
                rule.endsWith(".log") || rule.startsWith(".") -> name == rule
                else -> name == rule
            }
        }
    }

    private fun wildcard(rule: String): Regex =
        Regex("^" + Regex.escape(rule).replace("\\*", ".*").replace("\\?", ".") + "$")
}

private fun sizeText(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024) return DecimalFormat("0.#").format(kb) + " KB"
    return DecimalFormat("0.#").format(kb / 1024.0) + " MB"
}

/**
 * Walks the tree into one flat list of visible rows. Folders come before files, in the chosen
 * order, and a folder is only read when it is open.
 */
private fun flattenTree(
    root: File,
    expanded: Set<String>,
    showIgnored: Boolean,
    sort: ExplorerSort,
    rules: List<String>,
): List<ExplorerEntry> {
    val out = ArrayList<ExplorerEntry>()
    val seen = HashSet<String>()

    fun order(list: Array<File>): List<File> {
        val dirs = list.filter { it.isDirectory }
        val files = list.filterNot { it.isDirectory }
        val byName: (File, File) -> Int = { a, b -> a.name.lowercase().compareTo(b.name.lowercase()) }
        val sortedDirs = when (sort) {
            ExplorerSort.NameDesc -> dirs.sortedWith(compareByDescending { it.name.lowercase() })
            else -> dirs.sortedWith(Comparator(byName))
        }
        val sortedFiles = when (sort) {
            ExplorerSort.NameDesc -> files.sortedWith(compareByDescending { it.name.lowercase() })
            ExplorerSort.SizeDesc -> files.sortedWith(compareByDescending { it.length() })
            ExplorerSort.NameAsc -> files.sortedWith(Comparator(byName))
        }
        return sortedDirs + sortedFiles
    }

    fun walk(dir: File, rel: String, depth: Int, dimmed: Boolean) {
        if (depth > 14) return
        val key = if (rel.isEmpty()) "/" else rel
        if (!seen.add(key)) return
        val children = runCatching { dir.listFiles()?.toList().orEmpty() }.getOrDefault(emptyList())
        for (child in order(children.toTypedArray())) {
            val childRel = if (rel.isEmpty()) child.name else "$rel/${child.name}"
            val ignored = ExplorerIgnore.shouldHide(child.name, rules)
            if (ignored && !showIgnored) continue
            out += ExplorerEntry(
                rel = childRel,
                name = child.name,
                isDir = child.isDirectory,
                size = if (child.isDirectory) 0L else child.length(),
                depth = depth,
                dimmed = dimmed || ignored,
            )
            if (child.isDirectory && childRel in expanded) walk(child, childRel, depth + 1, dimmed || ignored)
        }
    }

    walk(root, "", 0, false)
    return out
}

/** A flat, filtered list of every file whose name or path matches [query]. */
private fun searchTree(
    root: File,
    query: String,
    showIgnored: Boolean,
    rules: List<String>,
    limit: Int = 300,
): List<ExplorerEntry> {
    val out = ArrayList<ExplorerEntry>()
    val q = query.lowercase()
    var visited = 0

    fun walk(dir: File, rel: String, depth: Int) {
        if (out.size >= limit || depth > 14 || visited > 6000) return
        val children = runCatching { dir.listFiles()?.toList().orEmpty() }.getOrDefault(emptyList())
        for (child in children.sortedBy { it.name.lowercase() }) {
            if (out.size >= limit) return
            visited++
            val childRel = if (rel.isEmpty()) child.name else "$rel/${child.name}"
            val ignored = ExplorerIgnore.shouldHide(child.name, rules)
            if (ignored && !showIgnored) continue
            if (childRel.lowercase().contains(q)) {
                out += ExplorerEntry(
                    rel = childRel,
                    name = if (child.isDirectory) child.name else childRel,
                    isDir = child.isDirectory,
                    size = if (child.isDirectory) 0L else child.length(),
                    depth = 0,
                    dimmed = ignored,
                )
            }
            if (child.isDirectory) walk(child, childRel, depth + 1)
        }
    }

    walk(root, "", 0)
    return out
}

/** A small round action button in the Explorer toolbar. */
@Composable
private fun ExplorerAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tag: String,
    active: Boolean = false,
    onClick: () -> Unit,
) {
    val c = MikaTheme.colors
    Box(
        Modifier.size(34.dp).clip(CircleShape)
            .background(if (active) c.accentSoft else c.fill)
            .clickable(onClickLabel = label, onClick = onClick)
            .testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, label, Modifier.size(16.dp), tint = if (active) c.accent else c.ink2)
    }
}

/** One row of the tree: indent, fold arrow, icon, name, detail. */
@Composable
private fun ExplorerRow(
    entry: ExplorerEntry,
    open: Boolean,
    onClick: () -> Unit,
) {
    val c = MikaTheme.colors
    val indent = (entry.depth * 14).dp
    Row(
        Modifier
            .fillMaxWidth()
            .clip(MikaShapes.Tile)
            .clickable(onClickLabel = entry.name, onClick = onClick)
            .padding(start = 4.dp + indent, end = 8.dp, top = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (entry.isDir) {
            Icon(
                MikaIcons.Chevron, null,
                modifier = Modifier.size(12.dp).graphicsLayer { rotationZ = if (open) 90f else 0f },
                tint = if (entry.dimmed) c.ink3 else c.ink2,
            )
        } else {
            Spacer(Modifier.width(12.dp))
        }
        Icon(
            if (entry.isDir) MikaIcons.Folder else MikaIcons.Doc,
            null, Modifier.size(16.dp),
            tint = if (entry.dimmed) c.ink3 else if (entry.isDir) c.accent else c.ink3,
        )
        Text(
            entry.name, style = MikaType.Value,
            color = if (entry.dimmed) c.ink3 else c.ink,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (!entry.isDir && entry.size > 0) {
            Text(sizeText(entry.size), style = MikaType.Micro, color = c.ink3)
        }
    }
}

/** The syntax-coloured code viewer: line numbers on the left, both ways scrolling. */
@Composable
private fun CodeView(text: String, path: String, wrap: Boolean) {
    val c = MikaTheme.colors
    val lines = remember(text) { text.lineSequence().toList() }
    val lang = remember(path) { CodeHighlight.languageOf(path) }
    val body = remember(text, path) { CodeHighlight.highlight(text, path, c) }
    val h = rememberScrollState()
    val v = rememberScrollState()
    Column(
        Modifier.fillMaxSize().clip(MikaShapes.Card).background(c.surface)
            .testTag("explorer-code"),
    ) {
        Row(
            Modifier.fillMaxWidth().background(c.fill).padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                lang.ifBlank { "Text" }, style = MikaType.Micro.copy(fontFamily = FontFamily.Monospace),
                color = c.ink2, modifier = Modifier.weight(1f),
            )
            Text("${lines.size} lines", style = MikaType.Micro, color = c.ink3)
        }
        Box(Modifier.fillMaxWidth().height(0.5.dp).background(c.hair))
        Row(
            Modifier.fillMaxSize()
                .then(if (!wrap) Modifier.horizontalScroll(h) else Modifier)
                .verticalScroll(v)
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Text(
                lines.indices.joinToString("\n") { (it + 1).toString() },
                style = MikaType.Micro.copy(
                    fontFamily = FontFamily.Monospace, fontSize = 11.5.sp, lineHeight = 17.sp,
                    textAlign = TextAlign.End,
                ),
                color = c.ink3,
                modifier = Modifier.widthIn(min = 26.dp).padding(end = 10.dp),
            )
            Text(
                if (text.isBlank()) AnnotatedString(" ") else body,
                style = MikaType.Micro.copy(fontFamily = FontFamily.Monospace, fontSize = 11.5.sp, lineHeight = 17.sp),
                color = c.ink,
                softWrap = wrap,
                modifier = Modifier.testTag("explorer-code-text"),
            )
        }
    }
}

/** A Markdown preview for README files, in the same look as the chat. */
@Composable
private fun MarkdownPreview(markdown: String) {
    val c = MikaTheme.colors
    Box(
        Modifier.fillMaxSize().clip(MikaShapes.Card).background(c.surface).padding(14.dp)
            .verticalScroll(rememberScrollState()).testTag("explorer-markdown"),
    ) {
        MarkdownText(markdown, MikaType.Body.copy(color = c.ink))
    }
}

/**
 * FORK(coding): the workspace file explorer with a code viewer. It reads the workspace folder on
 * this phone directly, so it works even when the sandbox cannot start.
 */
@Composable
fun CodingExplorerScreen(folder: String, workspaceName: String, onDismiss: () -> Unit) {
    val c = MikaTheme.colors
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val root = remember(folder) { File(folder) }
    val rules = remember(folder) { ExplorerIgnore.rulesOf(root) }

    var expanded by remember { mutableStateOf(setOf<String>()) }
    var showIgnored by remember { mutableStateOf(false) }
    var sort by remember { mutableStateOf(ExplorerSort.NameAsc) }
    var query by remember { mutableStateOf("") }
    var reload by remember { mutableIntStateOf(0) }
    var openPath by remember { mutableStateOf<String?>(null) }
    var preview by remember { mutableStateOf("") }
    var previewNote by remember { mutableStateOf("") }
    var reading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var wrap by remember { mutableStateOf(false) }
    var markdown by remember { mutableStateOf(false) }

    // The visible rows, built off the main thread: a big tree must not block the chat.
    val rows by produceState<List<ExplorerEntry>?>(null, expanded, showIgnored, sort, query, reload) {
        value = null
        value = withContext(Dispatchers.IO) {
            runCatching {
                if (query.isBlank()) {
                    flattenTree(root, expanded, showIgnored, sort, rules)
                } else {
                    searchTree(root, query.trim(), showIgnored, rules)
                }
            }.getOrDefault(emptyList())
        }
    }

    fun open(path: String) {
        if (reading) return
        val file = File(root, path)
        reading = true
        openPath = path
        preview = ""
        previewNote = ""
        markdown = path.substringAfterLast('.', "").lowercase() in setOf("md", "markdown")
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    when {
                        !file.isFile -> error("Not a file.")
                        file.length() > MAX_PREVIEW ->
                            error("This file is ${sizeText(file.length())}. Too big to show here.")
                        else -> {
                            val bytes = file.readBytes()
                            if (bytes.contains(0.toByte())) error("Binary file. The viewer shows text only.")
                            else String(bytes, Charsets.UTF_8)
                        }
                    }
                }
            }
            val text = result.getOrNull()
            if (text == null) {
                preview = ""
                previewNote = result.exceptionOrNull()?.message ?: "Cannot read the file."
            } else {
                preview = text
                previewNote = ""
            }
            message = ""
            reading = false
        }
    }

    fun toggleFolder(rel: String) {
        expanded = if (rel in expanded) expanded - rel else expanded + rel
    }

    CodingFullScreen(
        title = "Explorer",
        subtitle = workspaceName,
        onDismiss = onDismiss,
        trailing = {
            ExplorerAction(MikaIcons.Refresh, "Reload", "explorer-reload") { reload++ }
        },
    ) {
        Column(Modifier.fillMaxSize().padding(horizontal = 10.dp).navigationBarsPadding()) {
            val shown = openPath
            if (shown != null) {
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        Modifier.clip(MikaShapes.Chip).background(c.fill).clickable {
                            openPath = null; preview = ""; previewNote = ""
                        }.padding(horizontal = 10.dp, vertical = 5.dp).testTag("explorer-back"),
                    ) { Text("Files", style = MikaType.Hint, color = c.ink2) }
                    Text(
                        shown, style = MikaType.Hint, color = c.ink3,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                    )
                    ExplorerAction(MikaIcons.Copy, "Copy", "explorer-copy") {
                        clipboard.setText(AnnotatedString(preview))
                        message = "Copied."
                    }
                }
                Row(
                    Modifier.fillMaxWidth().padding(bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (shown.substringAfterLast('.', "").lowercase() in setOf("md", "markdown")) {
                        ExplorerAction(
                            MikaIcons.Doc, "Markdown preview", "explorer-md-toggle", markdown,
                        ) { markdown = !markdown }
                    }
                    ExplorerAction(MikaIcons.ListChecks, "Wrap lines", "explorer-wrap", wrap) { wrap = !wrap }
                    if (message.isNotBlank()) {
                        Text(message, style = MikaType.Micro, color = c.ink3)
                    }
                }
                when {
                    reading -> Text("Opening $shown…", style = MikaType.Hint, color = c.ink3)
                    previewNote.isNotBlank() -> Box(
                        Modifier.fillMaxWidth().clip(MikaShapes.Card).background(c.surface).padding(14.dp),
                    ) { Text(previewNote, style = MikaType.Caption, color = c.ink2) }
                    markdown -> Box(Modifier.fillMaxWidth().weight(1f)) { MarkdownPreview(preview) }
                    else -> Box(Modifier.fillMaxWidth().weight(1f)) { CodeView(preview, shown, wrap) }
                }
                return@Column
            }

            // Toolbar: search over the whole tree, sort, ignore filter.
            Row(
                Modifier.fillMaxWidth().clip(MikaShapes.Chip).background(c.fill)
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(MikaIcons.Search, null, Modifier.size(14.dp), tint = c.ink3)
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text("Find a file", style = MikaType.Hint, color = c.ink3)
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        textStyle = MikaType.Hint.copy(color = c.ink),
                        cursorBrush = SolidColor(c.accent),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("explorer-find"),
                    )
                }
                if (query.isNotEmpty()) {
                    Box(Modifier.size(20.dp).clickable { query = "" }.testTag("explorer-find-clear")) {
                        Icon(MikaIcons.Close, null, Modifier.size(12.dp), tint = c.ink3)
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    Modifier.clip(MikaShapes.Chip).background(c.fill)
                        .clickable { sort = ExplorerSort.values()[(sort.ordinal + 1) % ExplorerSort.values().size] }
                        .padding(horizontal = 9.dp, vertical = 5.dp).testTag("explorer-sort"),
                ) {
                    Text(
                        sort.label, style = MikaType.Micro, color = c.ink2,
                    )
                }
                Box(
                    Modifier.clip(MikaShapes.Chip)
                        .background(if (showIgnored) c.accentSoft else c.fill)
                        .clickable { showIgnored = !showIgnored }
                        .padding(horizontal = 9.dp, vertical = 5.dp).testTag("explorer-ignored"),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(
                            if (showIgnored) MikaIcons.Eye else MikaIcons.EyeOff, null,
                            Modifier.size(12.dp), tint = if (showIgnored) c.accent else c.ink3,
                        )
                        Text(
                            if (showIgnored) "Ignored shown" else "Ignored hidden",
                            style = MikaType.Micro, color = if (showIgnored) c.accent else c.ink2,
                        )
                    }
                }
                Text(
                    when {
                        query.isNotBlank() -> "Matches"
                        else -> "${(rows ?: emptyList()).count { it.isDir }} folders"
                    },
                    style = MikaType.Micro, color = c.ink3, modifier = Modifier.weight(1f),
                    textAlign = TextAlign.End, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }

            when {
                !root.isDirectory -> Box(
                    Modifier.fillMaxWidth().clip(MikaShapes.Card).background(c.surface).padding(14.dp),
                ) {
                    Text(
                        "This workspace has no folder on the phone yet, so there are no files to show.",
                        style = MikaType.Caption, color = c.ink2,
                    )
                }
                rows == null -> Text("Reading the folder…", style = MikaType.Hint, color = c.ink3)
                else -> {
                    val list = rows.orEmpty()
                    if (list.isEmpty()) {
                        Box(
                            Modifier.fillMaxWidth().clip(MikaShapes.Card).background(c.surface).padding(14.dp),
                        ) {
                            Text(
                                if (query.isBlank()) "No files here." else "No file matches \"$query\".",
                                style = MikaType.Caption, color = c.ink2,
                            )
                        }
                    } else {
                        Column(
                            Modifier.fillMaxWidth().weight(1f).clip(MikaShapes.Card).background(c.surface)
                                .verticalScroll(rememberScrollState())
                                .padding(vertical = 4.dp).testTag("explorer-list"),
                        ) {
                            list.forEach { entry ->
                                if (entry.isDir) {
                                    ExplorerRow(entry, entry.rel in expanded) { toggleFolder(entry.rel) }
                                } else {
                                    ExplorerRow(entry, false) { open(entry.rel) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private const val MAX_PREVIEW = 400_000L
