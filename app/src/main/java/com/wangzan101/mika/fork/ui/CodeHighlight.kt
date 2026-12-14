package com.wangzan101.mika.fork.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import com.wangzan101.mika.ui.theme.MikaColors

/**
 * FORK(coding): a small, dependency-free syntax highlighter for the code viewer and the diff.
 *
 * It is line based and does not try to be a real parser: comments, strings, numbers, keywords and
 * known names get a colour, everything else stays the body colour. That is enough to read code on
 * a phone and it costs nothing on a big file. Everything past [MAX_LINES] or above [MAX_CHARS]
 * stays plain, so a huge file cannot stall the screen.
 */
object CodeHighlight {

    private const val MAX_CHARS = 200_000
    private const val MAX_LINES = 3_000

    /** A short language name for the header, or "" when the file has no known code language. */
    fun languageOf(path: String): String = when (path.substringAfterLast('.', "").lowercase()) {
        "kt", "kts" -> "Kotlin"
        "java" -> "Java"
        "js", "mjs", "cjs", "jsx" -> "JavaScript"
        "ts", "tsx" -> "TypeScript"
        "py" -> "Python"
        "go" -> "Go"
        "rs" -> "Rust"
        "c", "h" -> "C"
        "cpp", "cc", "hpp" -> "C++"
        "cs" -> "C#"
        "rb" -> "Ruby"
        "php" -> "PHP"
        "swift" -> "Swift"
        "sh", "bash", "zsh" -> "Shell"
        "json" -> "JSON"
        "yml", "yaml" -> "YAML"
        "xml", "html", "htm" -> "XML"
        "css", "scss" -> "CSS"
        "sql" -> "SQL"
        "toml", "ini", "cfg", "properties" -> "Config"
        "gradle" -> "Gradle"
        "md", "markdown" -> "Markdown"
        else -> ""
    }

    private val KEYWORDS = setOf(
        "fun", "val", "var", "class", "object", "interface", "enum", "data", "sealed", "override",
        "private", "public", "protected", "internal", "return", "if", "else", "when", "for", "while",
        "do", "break", "continue", "try", "catch", "finally", "throw", "import", "package", "as", "is",
        "in", "out", "by", "lateinit", "const", "suspend", "inline", "open", "abstract", "companion",
        "this", "super", "null", "true", "false", "void", "static", "final", "new", "extends",
        "implements", "public", "protected", "def", "lambda", "yield", "pass", "raise", "with", "from",
        "func", "struct", "impl", "mut", "pub", "use", "let", "match", "const", "async", "await",
        "export", "default", "typeof", "instanceof", "undefined", "function", "type", "namespace",
        "interface", "readonly", "declare", "then", "end", "module", "require", "self",
    )

    private val NUMBER = Regex("""\b\d[\d_]*(\.\d+)?([eE][-+]?\d+)?\b""")
    private val ANNOTATION = Regex("""@[A-Za-z_][\w.]*""")
    private val WORD = Regex("""[A-Za-z_][\w]*""")
    private val STRING = Regex(""""(?:[^"\\]|\\.)*"|'(?:[^'\\]|\\.)*'|`(?:[^`\\]|\\.)*`""")

    private fun isMarkdown(lang: String) = lang == "Markdown"
    private fun isConfig(lang: String) = lang == "JSON" || lang == "YAML" || lang == "Config" ||
        lang == "TOML" || lang == "Gradle"
    private fun noStrings(lang: String) = isConfig(lang) || lang == "XML" || lang == "CSS" || lang == "SQL"

    /**
     * The whole file as one coloured text. Line breaks stay as they are, so the caller keeps its
     * own line numbering.
     */
    fun highlight(text: String, path: String, c: MikaColors): AnnotatedString {
        val lang = languageOf(path)
        if (lang.isEmpty() || text.length > MAX_CHARS) return plain(text)
        val lines = text.lineSequence().toList()
        if (lines.size > MAX_LINES) {
            val b = AnnotatedString.Builder()
            b.append(highlightPart(lines.take(MAX_LINES).joinToString("\n"), lang, c))
            b.append("\n\n… the rest of this file is shown without colours.\n")
            b.append(text.lineSequence().drop(MAX_LINES).joinToString("\n"))
            return b.toAnnotatedString()
        }
        return highlightPart(text, lang, c)
    }

    /** One line, for the diff: the same rules without the block-comment state. */
    fun highlightLine(line: String, path: String, c: MikaColors): AnnotatedString {
        val lang = languageOf(path)
        if (lang.isEmpty()) return plain(line)
        return lineOnly(line, lang, c)
    }

    private fun plain(text: String) = AnnotatedString(text)

    private fun highlightPart(text: String, lang: String, c: MikaColors): AnnotatedString {
        val out = AnnotatedString.Builder()
        var inBlock = false
        text.lineSequence().forEachIndexed { index, line ->
            if (index > 0) out.append('\n')
            val trimmed = line.trimStart()
            val blockStart = trimmed.startsWith("/*")
            val blockEnd = trimmed.contains("*/")
            if (inBlock || blockStart) {
                out.pushStyle(SpanStyle(color = c.ink3, fontStyle = FontStyle.Italic))
                out.append(line)
                out.pop()
                inBlock = when {
                    blockStart && blockEnd -> false
                    blockStart -> true
                    inBlock && blockEnd -> false
                    else -> false
                }
                return@forEachIndexed
            }
            val comment = commentAt(line, lang) ?: line.length
            val code = line.substring(0, comment)
            val tail = line.substring(comment)
            out.append(lineOnly(code, lang, c))
            if (tail.isNotEmpty()) {
                out.pushStyle(SpanStyle(color = c.ink3))
                out.append(tail)
                out.pop()
            }
        }
        return out.toAnnotatedString()
    }

    /** Where a line comment starts, or null when the line has none. */
    private fun commentAt(line: String, lang: String): Int? {
        val trimmed = line.trimStart()
        val indent = line.length - trimmed.length
        return when {
            isMarkdown(lang) -> null
            isConfig(lang) -> if (trimmed.startsWith("#") || trimmed.startsWith("//")) indent else null
            lang == "Python" || lang == "Ruby" || lang == "Shell" || lang == "YAML" -> {
                val h = hashOutsideString(line)
                if (h != null) h else if (trimmed.startsWith("#")) indent else null
            }
            trimmed.startsWith("//") -> indent
            trimmed.startsWith("*") -> indent
            else -> doubleSlashOutsideString(line)
        }
    }

    private fun hashOutsideString(line: String): Int? {
        var quote = ' '
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                quote != ' ' && ch == quote -> quote = ' '
                quote != ' ' && ch == '\\' -> i++
                quote == ' ' && (ch == '"' || ch == '\'' || ch == '`') -> quote = ch
                quote == ' ' && ch == '#' -> return i
            }
            i++
        }
        return null
    }

    private fun doubleSlashOutsideString(line: String): Int? {
        var quote = ' '
        var i = 0
        while (i < line.length - 1) {
            val ch = line[i]
            when {
                quote != ' ' && ch == quote -> quote = ' '
                quote != ' ' && ch == '\\' -> i++
                quote == ' ' && (ch == '"' || ch == '\'' || ch == '`') -> quote = ch
                quote == ' ' && ch == '/' && line[i + 1] == '/' -> return i
            }
            i++
        }
        return null
    }

    /** Colours one line of code with no comment handling. */
    private fun lineOnly(line: String, lang: String, c: MikaColors): AnnotatedString {
        if (line.isEmpty()) return plain("")
        if (isMarkdown(lang)) return markdownLine(line, c)
        val out = AnnotatedString.Builder()
        val keywordColor = c.accent
        val stringColor = c.ok
        val numberColor = c.warn
        val nameColor = c.ink
        val takeStrings = !noStrings(lang)

        // Mark a token once: the first rule that covers a range wins.
        val used = BooleanArray(line.length)
        fun mark(range: IntRange, style: SpanStyle) {
            for (i in range) if (i in line.indices) used[i] = true
            out.addStyle(style, range.first.coerceAtLeast(0), (range.last + 1).coerceAtMost(line.length))
        }

        out.append(line)
        if (takeStrings) {
            for (m in STRING.findAll(line)) {
                if (used[m.range.first]) continue
                mark(m.range, SpanStyle(color = stringColor))
            }
        }
        for (m in NUMBER.findAll(line)) {
            if (used[m.range.first]) continue
            mark(m.range, SpanStyle(color = numberColor))
        }
        for (m in ANNOTATION.findAll(line)) {
            if (used[m.range.first]) continue
            mark(m.range, SpanStyle(color = c.accent.copy(alpha = 0.9f)))
        }
        val hashCommentAt = if (isConfig(lang)) 0 else Int.MAX_VALUE
        for (m in WORD.findAll(line)) {
            val word = m.value
            if (used[m.range.first]) continue
            if (m.range.first < hashCommentAt) {
                if (word in KEYWORDS) mark(m.range, SpanStyle(color = keywordColor))
                else if (word.length > 1 && word[0].isUpperCase() && lang != "Shell" && !isConfig(lang)) {
                    mark(m.range, SpanStyle(color = nameColor, fontWeight = FontWeight.Medium))
                }
            }
        }
        return out.toAnnotatedString()
    }

    /** Markdown: headings, quotes, bold, code spans and list bullets. */
    private fun markdownLine(line: String, c: MikaColors): AnnotatedString {
        val out = AnnotatedString.Builder()
        out.append(line)
        val trimmed = line.trimStart()
        val indent = line.length - trimmed.length
        when {
            trimmed.startsWith("#") -> {
                val end = trimmed.indexOf(' ').let { if (it < 0) trimmed.length else it }
                out.addStyle(SpanStyle(color = c.accent, fontWeight = FontWeight.Bold), indent, indent + end + 1)
            }
            trimmed.startsWith(">") -> out.addStyle(SpanStyle(color = c.ink3), indent, line.length)
            trimmed.startsWith("- ") || trimmed.startsWith("* ") || trimmed.startsWith("+ ") ->
                out.addStyle(SpanStyle(color = c.accent), indent, indent + 1)
        }
        Regex("""\*\*[^*]+\*\*|__[^_]+__""").findAll(line).forEach {
            out.addStyle(SpanStyle(fontWeight = FontWeight.Bold, color = c.ink), it.range.first, it.range.last + 1)
        }
        Regex("""`[^`]+`""").findAll(line).forEach {
            out.addStyle(SpanStyle(color = c.warn), it.range.first, it.range.last + 1)
        }
        return out.toAnnotatedString()
    }

    /** Diff line kinds, so the viewer can colour a change the way GitHub does. */
    enum class DiffKind { Added, Removed, Hunk, FileHead, Meta, Context }

    data class DiffLine(val kind: DiffKind, val oldNo: Int?, val newNo: Int?, val text: String)

    /**
     * Turns a unified diff into display lines with both line numbers. Binary and empty diffs give
     * one Meta line, so the screen always shows something true.
     */
    fun diffLines(diff: String): List<DiffLine> {
        if (diff.isBlank()) return listOf(DiffLine(DiffKind.Meta, null, null, "No change."))
        var oldNo = 0
        var newNo = 0
        return diff.lineSequence().map { line ->
            when {
                line.startsWith("diff --git") || line.startsWith("+++ ") && line.length > 4 ||
                    line.startsWith("--- ") && line.length > 4 -> DiffLine(DiffKind.FileHead, null, null, line)
                line.startsWith("@@") -> {
                    val nums = Regex("""@@ -(\d+)(?:,\d+)? \+(\d+)(?:,\d+)?""").find(line)
                    oldNo = nums?.groupValues?.getOrNull(1)?.toIntOrNull() ?: oldNo
                    newNo = nums?.groupValues?.getOrNull(2)?.toIntOrNull() ?: newNo
                    DiffLine(DiffKind.Hunk, null, null, line)
                }
                line.startsWith("+") -> DiffLine(DiffKind.Added, null, newNo++, line)
                line.startsWith("-") -> DiffLine(DiffKind.Removed, oldNo++, null, line)
                line.startsWith("@@") -> DiffLine(DiffKind.Hunk, null, null, line)
                line.startsWith("index ") || line.startsWith("new file") || line.startsWith("deleted file") ||
                    line.startsWith("similarity") || line.startsWith("rename") ||
                    line.startsWith("old mode") || line.startsWith("new mode") ||
                    line.startsWith("Binary files") -> DiffLine(DiffKind.Meta, null, null, line)
                line.startsWith("\\") -> DiffLine(DiffKind.Meta, null, null, line)
                else -> DiffLine(DiffKind.Context, oldNo++, newNo++, line)
            }
        }.toList()
    }

    /** `+12 −3` for the header of a diff. */
    fun diffStats(diff: String): Pair<Int, Int> {
        var plus = 0
        var minus = 0
        diff.lineSequence().forEach { line ->
            when {
                line.startsWith("+++") || line.startsWith("---") -> Unit
                line.startsWith("+") -> plus++
                line.startsWith("-") -> minus++
            }
        }
        return plus to minus
    }

    /** Small helper for a tone colour on a dark or light page. */
    fun soft(base: Color, alpha: Float) = base.copy(alpha = alpha)
}
