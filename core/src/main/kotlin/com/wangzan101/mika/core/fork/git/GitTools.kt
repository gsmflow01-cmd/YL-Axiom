package com.wangzan101.mika.core.fork.git

import com.wangzan101.mika.core.action.ActionRisk
import com.wangzan101.mika.core.action.Risk as ApprovalRisk
import com.wangzan101.mika.core.safety.gate.ConfirmationRequest
import com.wangzan101.mika.core.safety.gate.IrrevAction
import com.wangzan101.mika.core.screen.observation.ObsKind
import com.wangzan101.mika.core.screen.observation.Observation
import com.wangzan101.mika.core.screen.observation.Place
import com.wangzan101.mika.core.screen.observation.Trust
import com.wangzan101.mika.core.tool.AgentTool
import com.wangzan101.mika.core.tool.Args
import com.wangzan101.mika.core.tool.Concurrency
import com.wangzan101.mika.core.tool.Risk
import com.wangzan101.mika.core.tool.ToolContext
import com.wangzan101.mika.core.tool.ToolDef
import com.wangzan101.mika.core.tool.ToolExecution
import com.wangzan101.mika.core.tool.Verb
import com.wangzan101.mika.core.tool.argStr
import com.wangzan101.mika.core.tool.bool
import com.wangzan101.mika.core.tool.fail
import com.wangzan101.mika.core.tool.int
import com.wangzan101.mika.core.tool.str
import com.wangzan101.mika.core.tool.strArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

/** 一条观察里最多放多少字;再长的交给模型另读一遍。 */
private const val OUT_MAX = 8_000

/**
 * git 工具:把常用动作做成结构化的调用,模型不必拼一条 shell 命令再自己读输出。
 *
 * 所有工具都经 [GitPort] 在工作区的 `/workspace` 里跑真正的 git,这里不自己实现任何 git 逻辑。
 * 只读的四样(status、diff、log、show)直接做;commit、switch 只改工作区;push、pull 会碰别人的
 * 服务器,每次先问用户(见 [GitPushTool])。force、`reset --hard`、`clean -f` 不提供工具,只能由用户
 * 自己在终端里做。
 */
internal abstract class GitToolBase : AgentTool {
    override val capability: String get() = GIT
    override val verb = Verb.RunCommand
    override val offScreen = true
    override fun available(ctx: ToolContext) = ctx.gitPort != null
    override fun logTarget(o: JsonObject, r: ToolExecution, ctx: ToolContext) =
        o.argStr("branch") ?: o.argStr("message")?.take(80) ?: o.argStr("rev") ?: o.argStr("path")

    /** 跑之前先过 [GitArgs];有问题的返回就是这次的结果。 */
    protected fun refuse(args: List<String>): ToolExecution? =
        GitArgs.problem(args)?.let { fail("git_args", it) }

    /**
     * 结果封成一个工具结果:[out] 的退出码与输出照实写,失败也是事实。
     * [passOutput] 为 false 时只给结构化字段(status 的输出是 NUL 分隔的记录,人看不懂)。
     */
    protected fun done(out: GitOut, label: String, extra: JsonObject? = null, passOutput: Boolean = true): ToolExecution {
        if (out.note.isNotEmpty()) return fail("git_unavailable", out.note)
        val text = if (passOutput) clip(out.stdout) else ""
        val content = buildJsonObject {
            put("ok", out.ok)
            put("exitCode", out.exit)
            if (out.timedOut) put("timedOut", true)
            if (passOutput) put("output", text)
            extra?.forEach { (key, value) -> put(key, value) }
        }
        if (text.isEmpty()) return ToolExecution(content)
        return ToolExecution(content, observations = listOf(
            Observation(ObsKind.Output, "退出码 ${out.exit}:\n$text", source = GIT,
                place = Place.command(label), trust = Trust.Untrusted),
        ))
    }

    protected fun clip(text: String): String =
        if (text.length <= OUT_MAX) text else text.take(OUT_MAX) + "\n…(output clipped)"
}

internal object GitStatusTool : GitToolBase() {
    override val risk = Risk.Read
    override val concurrency = Concurrency.ParallelSafe
    override val label = "Git 状态"
    override val def = ToolDef(
        "git_status",
        "The state of the repository in /workspace: current branch, ahead/behind its upstream, and the changed, " +
            "staged, untracked and unmerged paths. Run it before you edit and after you commit.",
        emptyMap(), emptyList(),
    )

    override suspend fun execute(a: Args, ctx: ToolContext): ToolExecution {
        val port = ctx.gitPort ?: return fail("git_unavailable", "The git tools need the Linux sandbox.")
        val out = port.exec(listOf("status", "--porcelain=v2", "--branch", "-z"))
        val s = GitStatusParser.parse(out.stdout)
        return done(out, "git_status", buildJsonObject {
            put("branch", s.branch)
            put("detached", s.detached)
            put("unborn", s.unborn)
            put("upstream", s.upstream)
            put("ahead", s.ahead)
            put("behind", s.behind)
            put("clean", !s.dirty)
            put("changes", s.changes)
            paths(this, "staged", s.staged)
            paths(this, "unstaged", s.unstaged)
            paths(this, "untracked", s.untracked)
            paths(this, "unmerged", s.unmerged)
        }, passOutput = false)
    }

    private fun paths(builder: kotlinx.serialization.json.JsonObjectBuilder, key: String, list: List<String>) {
        builder.putJsonArray(key) { list.forEach { add(JsonPrimitive(it)) } }
    }
}

internal object GitDiffTool : GitToolBase() {
    override val risk = Risk.Read
    override val concurrency = Concurrency.ParallelSafe
    override val label = "Git 差异"
    override val def = ToolDef(
        "git_diff",
        "The diff of the workspace: unstaged changes by default, staged ones with staged true, and a summary only " +
            "with stat true. Pass path to look at one file or folder.",
        mapOf(
            "path" to str("A path relative to /workspace (default: the whole workspace)."),
            "staged" to bool("Show what is staged for the next commit instead of the unstaged changes."),
            "stat" to bool("Show only the summary line per file (default false)."),
        ),
    )

    override suspend fun execute(a: Args, ctx: ToolContext): ToolExecution {
        val port = ctx.gitPort ?: return fail("git_unavailable", "The git tools need the Linux sandbox.")
        val path = a.str("path")
        GitArgs.pathProblem(path.orEmpty())?.let { return fail("git_args", it) }
        val args = mutableListOf("diff")
        if (a.bool("stat", false)) args += "--stat"
        if (a.bool("staged", false)) args += "--cached"
        path?.takeIf { it.isNotBlank() }?.let { args += listOf("--", it) }
        refuse(args)?.let { return it }
        return done(port.exec(args), "git_diff")
    }
}

internal object GitLogTool : GitToolBase() {
    override val risk = Risk.Read
    override val concurrency = Concurrency.ParallelSafe
    override val label = "Git 历史"
    override val def = ToolDef(
        "git_log",
        "The latest commits, one line each: short hash, date and title.",
        mapOf(
            "limit" to int("How many commits, 1-50 (default 15).", 1, 50),
            "path" to str("Only commits that touched this path under /workspace."),
        ),
    )

    override suspend fun execute(a: Args, ctx: ToolContext): ToolExecution {
        val port = ctx.gitPort ?: return fail("git_unavailable", "The git tools need the Linux sandbox.")
        val limit = a.int("limit", 1, 50) ?: 15
        val path = a.str("path")
        GitArgs.pathProblem(path.orEmpty())?.let { return fail("git_args", it) }
        val args = listOf("log", "--pretty=%h %ad %s", "--date=short", "-n", limit.toString())
        refuse(args)?.let { return it }
        val full = if (path.isNullOrBlank()) args else args + listOf("--", path)
        return done(port.exec(full), "git_log")
    }
}

internal object GitShowTool : GitToolBase() {
    override val risk = Risk.Read
    override val concurrency = Concurrency.ParallelSafe
    override val label = "Git 查看提交"
    override val def = ToolDef(
        "git_show",
        "One commit in full: its message and its changes.",
        mapOf("rev" to str("A commit hash, a branch name or a reference such as HEAD~1.")),
        listOf("rev"),
    )

    override suspend fun execute(a: Args, ctx: ToolContext): ToolExecution {
        val port = ctx.gitPort ?: return fail("git_unavailable", "The git tools need the Linux sandbox.")
        val rev = a.str("rev", max = 120)!!.trim()
        GitArgs.revProblem(rev)?.let { return fail("git_args", it) }
        val args = listOf("show", rev)
        refuse(args)?.let { return it }
        return done(port.exec(args), "git_show $rev")
    }
}

internal object GitBranchTool : GitToolBase() {
    override val risk = Risk.Read
    override val concurrency = Concurrency.ParallelSafe
    override val label = "Git 分支"
    override val def = ToolDef(
        "git_branch",
        "The local branches, and which one is checked out.",
        emptyMap(), emptyList(),
    )

    override suspend fun execute(a: Args, ctx: ToolContext): ToolExecution {
        val port = ctx.gitPort ?: return fail("git_unavailable", "The git tools need the Linux sandbox.")
        val branches = port.exec(listOf("branch", "--format=%(refname:short)"))
        val status = port.exec(listOf("status", "--porcelain=v2", "--branch", "-z"))
        val current = GitStatusParser.parse(status.stdout).branch
        if (!branches.ok) return done(branches, "git_branch")
        return done(branches, "git_branch", buildJsonObject {
            put("current", current)
            putJsonArray("branches") { branches.stdout.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.forEach { add(JsonPrimitive(it)) } }
        })
    }
}

internal object GitCommitTool : GitToolBase() {
    override val risk = Risk.Write
    override val logged = true
    override val wideTarget = true
    override val label = "Git 提交"
    override val def = ToolDef(
        "git_commit",
        "Stage the changes in /workspace and commit them. Without paths everything is staged (git add -A); " +
            "with paths only those are. The message must say what changed.",
        mapOf(
            "message" to str("The commit message, 1-2000 characters."),
            "paths" to strArray("Optional paths to stage, at most 50; omit to stage everything.", 50),
        ),
        listOf("message"),
    )

    override suspend fun execute(a: Args, ctx: ToolContext): ToolExecution {
        val port = ctx.gitPort ?: return fail("git_unavailable", "The git tools need the Linux sandbox.")
        val message = (a.str("message", max = 2000) ?: "").trim()
        if (message.isEmpty()) return fail("git_args", "Write a commit message first.")
        val paths = a.strList("paths", 1, 50).orEmpty()
        paths.firstNotNullOfOrNull { GitArgs.pathProblem(it) }?.let { return fail("git_args", it) }
        val add = if (paths.isEmpty()) listOf("add", "-A") else listOf("add", "--") + paths
        val added = port.exec(add)
        if (!added.ok) return done(added, "git_commit (add)")
        return done(port.exec(listOf("commit", "-m", message)), "git_commit")
    }
}

internal object GitSwitchTool : GitToolBase() {
    override val risk = Risk.Write
    override val logged = true
    override val label = "Git 切分支"
    override val def = ToolDef(
        "git_switch",
        "Check out a branch; with create true a new branch is made from the current state (uncommitted changes " +
            "come along, nothing is lost).",
        mapOf(
            "branch" to str("The branch name."),
            "create" to bool("Create the branch instead of checking out an existing one."),
        ),
        listOf("branch"),
    )

    override suspend fun execute(a: Args, ctx: ToolContext): ToolExecution {
        val port = ctx.gitPort ?: return fail("git_unavailable", "The git tools need the Linux sandbox.")
        val branch = (a.str("branch", max = 120) ?: "").trim()
        GitArgs.branchProblem(branch)?.let { return fail("git_args", it) }
        val args = if (a.bool("create", false)) listOf("switch", "-c", branch) else listOf("switch", branch)
        refuse(args)?.let { return it }
        return done(port.exec(args), "git_switch $branch")
    }
}

/**
 * 推送:会把提交发到别人的服务器,所以 `ApprovalRisk` 是 External 并带确认卡;每次调用都问。
 * 分支名不给时用当前分支。force 一类不提供。
 */
internal object GitPushTool : GitToolBase() {
    override val risk = Risk.Write
    override val logged = true
    override val wideTarget = true
    override val label = "Git 推送"
    override val def = ToolDef(
        "git_push",
        "Push the current branch (or the one named) to origin. This leaves the phone, so the user is asked first. " +
            "It fails when nobody is signed in; the user signs in from the Git panel.",
        mapOf("branch" to str("The branch to push (default: the checked-out branch).")),
    )

    override fun approvalRisk(args: JsonObject): ApprovalRisk {
        val branch = (args["branch"] as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() } ?: "the current branch"
        return ApprovalRisk(ActionRisk.External,
            ask = ConfirmationRequest(IrrevAction.other, "Git repository", "Push $branch to the remote origin", null, "mika:git"))
    }

    override suspend fun execute(a: Args, ctx: ToolContext): ToolExecution {
        val port = ctx.gitPort ?: return fail("git_unavailable", "The git tools need the Linux sandbox.")
        val named = a.str("branch")
        named?.let { GitArgs.branchProblem(it)?.let { problem -> return fail("git_args", problem) } }
        val branch = named?.trim()?.takeIf { it.isNotEmpty() }
            ?: GitStatusParser.parse(port.exec(listOf("status", "--porcelain=v2", "--branch", "-z")).stdout).branch
        if (branch.isBlank()) return fail("git_args", "There is no branch to push. Switch to a branch first.")
        val args = listOf("push", "-u", "origin", branch)
        refuse(args)?.let { return it }
        return done(port.withLogin(args), "git_push $branch")
    }
}

/** 取回:同样会碰远端,同样每次问。用 `--rebase`,不产生合并提交。 */
internal object GitPullTool : GitToolBase() {
    override val risk = Risk.Write
    override val logged = true
    override val label = "Git 取回"
    override val def = ToolDef(
        "git_pull",
        "Fetch and rebase the current branch on its upstream. This talks to the remote, so the user is asked first.",
        emptyMap(), emptyList(),
    )

    override val approvalRisk = ApprovalRisk(ActionRisk.External,
        ask = ConfirmationRequest(IrrevAction.other, "Git repository", "Pull and rebase the current branch from origin", null, "mika:git"))

    override suspend fun execute(a: Args, ctx: ToolContext): ToolExecution {
        val port = ctx.gitPort ?: return fail("git_unavailable", "The git tools need the Linux sandbox.")
        val args = listOf("pull", "--rebase")
        refuse(args)?.let { return it }
        return done(port.withLogin(args), "git_pull")
    }
}

internal object GitGroup {
    val tools: List<AgentTool> = listOf(GitStatusTool, GitDiffTool, GitLogTool, GitShowTool, GitBranchTool, GitCommitTool, GitSwitchTool, GitPushTool, GitPullTool)
}
