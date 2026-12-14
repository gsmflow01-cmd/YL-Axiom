package com.wangzan101.mika.core.fork.git

/**
 * 任务开始前要做的 git 步骤:先保住现在的样子,再给这次任务一条自己的分支。
 *
 * 顺序是硬的,靠它保证"不丢":
 * 1. 远端领先先 `pull --rebase`(不用合并提交,也不 force);
 * 2. 有改动就做检查点提交 —— 这一步之后工作区是干净的,后面切分支不会丢东西;
 * 3. 推送当前分支(失败不阻断,本地已经安全);
 * 4. 建任务分支。
 *
 * 纯函数:输入仓库事实,输出步骤清单和名字,App 侧照着执行。
 */
enum class GitStep { PullRebase, CheckpointCommit, PushCurrent, CreateBranch }

/** 执行前看到的仓库事实。 */
data class GitFacts(
    val isRepo: Boolean = false,
    val detached: Boolean = false,
    val branch: String = "",
    /** 仓库还没有第一个提交。 */
    val unborn: Boolean = false,
    val dirty: Boolean = false,
    val hasRemote: Boolean = false,
    /** 远端有本地没有的提交。 */
    val remoteAhead: Boolean = false,
)

object GitPlan {
    const val BRANCH_PREFIX = "mika/"
    private const val SLUG_MAX = 24

    /** 为什么现在不能开任务分支;null 表示可以。 */
    fun blockedBy(facts: GitFacts): String? = when {
        !facts.isRepo -> "This folder is not a Git repository yet. Initialize one first."
        facts.detached -> "HEAD is detached. Pick a branch before the task starts."
        else -> null
    }

    /**
     * 要执行的步骤。[checkpoint] 关掉时不做检查点提交:改动会跟着 `switch -c` 一起到新分支上,
     * 仍然不丢,但历史里少一个可以回退的点。
     */
    fun steps(facts: GitFacts, checkpoint: Boolean = true): List<GitStep> {
        if (blockedBy(facts) != null) return emptyList()
        val out = mutableListOf<GitStep>()
        if (facts.remoteAhead && !facts.dirty) out += GitStep.PullRebase
        if (facts.dirty && checkpoint) out += GitStep.CheckpointCommit
        if (facts.hasRemote) out += GitStep.PushCurrent
        out += GitStep.CreateBranch
        return out
    }

    /**
     * 任务分支名:`mika/<yyyymmdd>-<slug>`。[date] 由调用方给(本地日期),这里不读时钟。
     * slug 只留小写字母、数字和 `-`,空的时候用 `task`。
     */
    fun branchName(title: String, date: String, taken: Set<String> = emptySet()): String {
        val slug = slugOf(title)
        val base = "${BRANCH_PREFIX}${date.filter { it.isDigit() }}-$slug"
        if (base !in taken) return base
        var n = 2
        while ("$base-$n" in taken) n++
        return "$base-$n"
    }

    fun slugOf(title: String): String {
        val cleaned = buildString {
            for (ch in title.trim().lowercase()) {
                when {
                    ch.isLetterOrDigit() && ch.code < 128 -> append(ch)
                    ch == '-' || ch == '_' || ch == ' ' || ch == '/' || ch == '.' -> append('-')
                }
            }
        }
        val folded = cleaned.split('-').filter { it.isNotEmpty() }.joinToString("-")
        val cut = folded.take(SLUG_MAX).trim('-')
        return cut.ifEmpty { "task" }
    }

    /** 检查点提交的消息:一眼看出是 Mika 在任务开始前留的。 */
    fun checkpointMessage(title: String): String =
        "mika: checkpoint before ${title.trim().take(72).ifEmpty { "the task" }}"
}
