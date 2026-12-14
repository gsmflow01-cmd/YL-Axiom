package com.wangzan101.mika.core.fork.git

/**
 * 只读的仓库状态:分支、ahead/behind 与改动分类。
 *
 * 全部来自 `git status --porcelain=v2 --branch -z`,不在界面或工具里另写解析。porcelain v2 是稳定格式:
 * 行首的记录类型(1/2/u/?/!)和 `#` 开头的分支头都不会随 git 版本变。
 */
data class GitStatus(
    /** 当前分支;detached 时为空。 */
    val branch: String = "",
    /** `(initial)` 时为 true:仓库还没有第一个提交。 */
    val unborn: Boolean = false,
    val detached: Boolean = false,
    val upstream: String = "",
    val ahead: Int = 0,
    val behind: Int = 0,
    /** 已暂存的改动(路径)。 */
    val staged: List<String> = emptyList(),
    /** 未暂存的改动(路径)。 */
    val unstaged: List<String> = emptyList(),
    val untracked: List<String> = emptyList(),
    val unmerged: List<String> = emptyList(),
) {
    val dirty: Boolean get() = staged.isNotEmpty() || unstaged.isNotEmpty() || untracked.isNotEmpty() || unmerged.isNotEmpty()
    val changes: Int get() = staged.size + unstaged.size + untracked.size + unmerged.size

    /** 能不能推到远端:要有分支,也要有上游或一个可写的远端(由调用方判断远端存在)。 */
    val canPushBranch: Boolean get() = branch.isNotEmpty() && !detached
}

/** `git status --porcelain=v2 --branch -z` 的解析;看不懂的行跳过,不抛异常。 */
object GitStatusParser {
    fun parse(output: String): GitStatus {
        var branch = ""
        var unborn = false
        var detached = false
        var upstream = ""
        var ahead = 0
        var behind = 0
        val staged = mutableListOf<String>()
        val unstaged = mutableListOf<String>()
        val untracked = mutableListOf<String>()
        val unmerged = mutableListOf<String>()

        // -z 用 NUL 分隔记录;改名记录的第二段(原路径)紧跟其后,要一起跳过
        val parts = output.split('\u0000')
        var i = 0
        while (i < parts.size) {
            val line = parts[i]
            i++
            when {
                line.startsWith("# branch.head ") -> {
                    val head = line.removePrefix("# branch.head ").trim()
                    if (head == "(detached)") detached = true else branch = head
                }
                line.startsWith("# branch.oid ") -> {
                    if (line.removePrefix("# branch.oid ").trim() == "(initial)") unborn = true
                }
                line.startsWith("# branch.upstream ") -> upstream = line.removePrefix("# branch.upstream ").trim()
                line.startsWith("# branch.ab ") -> {
                    val ab = line.removePrefix("# branch.ab ").trim().split(' ')
                    ahead = ab.getOrNull(0)?.removePrefix("+")?.toIntOrNull() ?: 0
                    behind = ab.getOrNull(1)?.removePrefix("-")?.toIntOrNull() ?: 0
                }
                line.startsWith("1 ") || line.startsWith("2 ") -> {
                    // 1 <XY> <sub> <mH> <mI> <mW> <hH> <hI> <path>
                    // 2 同 1,但路径后面还有一段原路径(-z 时它是一条独立记录)
                    if (line.startsWith("2 ")) i++
                    val xy = line.split(' ').getOrNull(1).orEmpty()
                    val path = pathOf(line)
                    if (path.isNotEmpty()) {
                        if (xy.getOrNull(0) != null && xy[0] != '.') staged += path
                        if (xy.getOrNull(1) != null && xy[1] != '.') unstaged += path
                    }
                }
                line.startsWith("u ") -> pathOf(line).takeIf { it.isNotEmpty() }?.let { unmerged += it }
                line.startsWith("? ") -> line.removePrefix("? ").takeIf { it.isNotEmpty() }?.let { untracked += it }
            }
        }
        return GitStatus(
            branch = branch, unborn = unborn, detached = detached, upstream = upstream,
            ahead = ahead, behind = behind,
            staged = staged.distinct(), unstaged = unstaged.distinct(),
            untracked = untracked, unmerged = unmerged,
        )
    }

    /**
     * 记录里的路径是最后一个字段,从固定的第几个字段开始;路径本身可以带空格。
     * `1`/`2` 是 `<类型> <XY> <sub> <mH> <mI> <mW> <hH> <hI> <路径>`(路径在第 8 个);
     * `u` 多两个模式,路径在第 10 个。
     */
    private fun pathOf(line: String): String {
        val fields = line.split(' ')
        val at = if (line.startsWith("u ")) 10 else 8
        if (fields.size <= at) return ""
        return fields.drop(at).joinToString(" ")
    }
}
