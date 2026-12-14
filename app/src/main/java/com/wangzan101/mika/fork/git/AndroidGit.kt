package com.wangzan101.mika.fork.git

import android.content.Context
import com.wangzan101.mika.cap.sandbox.AndroidSandbox
import com.wangzan101.mika.cap.sandbox.SandboxDirs
import com.wangzan101.mika.cap.sandbox.SandboxState
import com.wangzan101.mika.cap.sandbox.WorkspaceKey
import com.wangzan101.mika.core.fork.git.GIT_LOGIN_TIMEOUT_MS
import com.wangzan101.mika.core.fork.git.GitFacts
import com.wangzan101.mika.core.fork.git.GitOut
import com.wangzan101.mika.core.fork.git.GitPlan
import com.wangzan101.mika.core.fork.git.GitPort
import com.wangzan101.mika.core.fork.git.GitStatus
import com.wangzan101.mika.core.fork.git.GitStatusParser
import com.wangzan101.mika.core.fork.git.GitStep
import com.wangzan101.mika.fork.coding.DeviceFolders
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 一次 git 命令的结果,给界面用;失败也是事实,照样显示。 */
data class GitRun(val ok: Boolean, val exit: Int, val output: String, val note: String = "") {
    val lines: List<String> get() = output.lineSequence().filter { it.isNotBlank() }.toList()
}

/**
 * 面板那一侧要的 git:同样的 [GitPort](和 agent 的工具用同一份实现),再加两件界面才要的事 ——
 * 把 `status` 解析成 [GitStatus],以及按 [GitPlan] 跑"先保住改动再开任务分支"。
 *
 * 这里不实现任何沙箱或凭据细节:推送走 [GitPort.withLogin],令牌由 App 现取、用完就删
 * (见 [SandboxGitPort])。
 */
class AndroidGit(private val context: Context) {

    private val sandbox by lazy { AndroidSandbox(context.applicationContext, SandboxState.get(context)) }
    private val dirs by lazy { SandboxDirs(context.applicationContext) }

    /** 项目工作区的传输标识(`p:<id>`)。 */
    fun wireOf(projectId: String): String = WorkspaceKey.Project(projectId).wire

    private fun port(wire: String, onProgress: (String) -> Unit = {}, token: suspend () -> String? = { null }): GitPort =
        SandboxGitPort(sandbox, wire, dirs, onProgress = onProgress, token = token)

    private fun GitOut.run(noteFallback: String = ""): GitRun =
        GitRun(ok = ok, exit = exit, output = stdout.trim(), note = note.ifBlank { if (ok) "" else noteFallback })

    /**
     * 仓库检查的原始结果。失败原因在 [GitRun.note] 里(运行环境没准备好一类),界面要照实说,
     * 不能把"跑不了 git"显示成"这不是仓库"。
     */
    suspend fun repoProbe(wire: String): GitRun =
        port(wire) { null }.exec(listOf("rev-parse", "--is-inside-work-tree")).run()

    suspend fun isRepo(wire: String): Boolean = repoProbe(wire).let { it.ok && it.output.trim() == "true" }

    suspend fun status(wire: String): Pair<GitStatus, GitRun> {
        val out = port(wire) { null }.exec(listOf("status", "--porcelain=v2", "--branch", "-z"))
        return GitStatusParser.parse(out.stdout) to out.run()
    }

    suspend fun diff(wire: String, path: String? = null): GitRun =
        port(wire) { null }.exec(listOf("diff") + listOfNotNull(path?.takeIf { it.isNotBlank() })).run()

    suspend fun log(wire: String, limit: Int = 15): GitRun =
        port(wire) { null }.exec(
            listOf("log", "--pretty=%h %ad %s", "--date=short", "-n", limit.coerceIn(1, 100).toString()),
        ).run()

    suspend fun branches(wire: String): List<String> =
        port(wire) { null }.exec(listOf("branch", "--format=%(refname:short)")).stdout
            .lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()

    suspend fun remoteUrl(wire: String): String =
        port(wire) { null }.exec(listOf("remote", "get-url", "origin")).stdout.trim()

    suspend fun init(wire: String): GitRun = port(wire) { null }.exec(listOf("init", "-b", "main")).run()

    /** 单个文件的改动(未跟踪的文件没有 diff,交给界面说明)。 */
    suspend fun diffFile(wire: String, path: String): GitRun =
        port(wire) { null }.exec(listOf("diff", "--", path)).run()

    /**
     * 把 GitHub 仓库克隆到工作区,一边跑一边把 git 的输出行交给 [onLog]。
     *
     * 只接受 GitHub:面板、状态和推送都是按 GitHub 写的。私有仓库要 [token];没有令牌时
     * git 会把它当公开仓库试一次,失败的原因照实交回。
     */
    suspend fun clone(wire: String, url: String, token: String?, onLog: (String) -> Unit = {}): GitRun {
        val remote = GitHubApi.cloneUrl(url)
            ?: return GitRun(false, -1, "", "Only GitHub repositories can be cloned here. Use github.com/owner/repo.")
        if (isRepo(wire)) return GitRun(false, -1, "", "This folder already has a Git repository.")
        onLog("Cloning $remote")
        val p = port(wire, onLog) { token }
        val args = listOf("clone", "--progress", remote, ".")
        // FORK(coding): a phone workspace folder carries the marker file, and git refuses a target
        // that is not empty. Hide the marker for the clone and put it back afterwards.
        val projectId = wire.removePrefix("p:")
        val marker = DeviceFolders.hideMarker(projectId)
        val out = try {
            if (token.isNullOrBlank()) p.exec(args, CLONE_TIMEOUT_MS) else p.withLogin(args, CLONE_TIMEOUT_MS)
        } finally {
            DeviceFolders.restoreMarker(projectId, marker)
        }
        val run = out.run("git clone failed.")
        // FORK(coding): the marker is back in a fresh repository; keep it out of `git status`.
        if (run.ok) DeviceFolders.excludeMarkerFromGit(projectId)
        if (!run.ok && run.output.contains("not an empty directory")) {
            return GitRun(false, run.exit, run.output, "The folder is not empty. Clone into a new workspace.")
        }
        onLog(if (run.ok) "Cloned." else (run.note.ifBlank { "Clone failed." }))
        return run
    }

    suspend fun pull(wire: String, token: String?): GitRun {
        val p = port(wire) { token }
        // FORK(git): --autostash keeps local edits safe through the rebase, so an optional pull
        // never loses work that is not committed yet.
        val args = listOf("pull", "--rebase", "--autostash")
        return (if (token.isNullOrBlank()) p.exec(args, GIT_LOGIN_TIMEOUT_MS)
        else p.withLogin(args, GIT_LOGIN_TIMEOUT_MS)).run()
    }

    suspend fun fetch(wire: String, token: String?): GitRun {
        val p = port(wire) { token }
        return (if (token.isNullOrBlank()) p.exec(listOf("fetch", "--prune"), GIT_LOGIN_TIMEOUT_MS)
        else p.withLogin(listOf("fetch", "--prune"), GIT_LOGIN_TIMEOUT_MS)).run()
    }

    suspend fun switchBranch(wire: String, branch: String): GitRun {
        if (branch.isBlank()) return GitRun(false, -1, "", "Pick a branch first.")
        return port(wire) { null }.exec(listOf("switch", branch)).run()
    }

    /** 提交名字:用户自己写的优先,其次 GitHub 资料里的名字,最后是登录名或编号。 */
    suspend fun setCommitName(wire: String, name: String): GitRun {
        val clean = name.trim().replace("\n", " ").take(80)
        if (clean.isEmpty()) return GitRun(false, -1, "", "Write a name first.")
        return port(wire) { null }.exec(listOf("config", "user.name", clean)).run()
    }

    suspend fun commitAll(wire: String, message: String, author: String? = null): GitRun {
        if (message.isBlank()) return GitRun(false, -1, "", "Write a commit message first.")
        val who = author?.trim()?.replace("\n", " ")?.take(80)
        val ident = if (who.isNullOrBlank()) emptyList()
        else listOf("-c", "user.name=$who", "-c", "user.email=mika@localhost")
        val p = port(wire) { null }
        p.exec(listOf("add", "-A"))
        return p.exec(ident + listOf("commit", "-m", message)).run()
    }

    suspend fun push(wire: String, branch: String, token: String): GitRun {
        if (token.isBlank()) return GitRun(false, -1, "", "Sign in to GitHub first.")
        if (branch.isBlank()) return GitRun(false, -1, "", "No branch to push.")
        return port(wire) { token }.withLogin(listOf("push", "-u", "origin", branch)).run()
    }

    /**
     * 任务开始前的保护:按 [GitPlan] 先留住现在的样子,再给这次任务一条自己的分支。
     * 推送失败不撤销分支(本地已经安全);检查点提交失败就停下,后面的步骤都不做。
     */
    suspend fun startTaskBranch(
        wire: String,
        title: String,
        token: String,
        checkpoint: Boolean = true,
        onStep: (String) -> Unit = {},
    ): TaskBranchResult {
        val port = port(wire) { token }
        if (!isRepo(wire)) return TaskBranchResult(false, "This folder is not a Git repository yet.", emptyList())
        val (status, _) = status(wire)
        val remote = remoteUrl(wire)
        val facts = GitFacts(
            isRepo = true,
            detached = status.detached,
            branch = status.branch,
            unborn = status.unborn,
            dirty = status.dirty,
            hasRemote = remote.isNotEmpty(),
            remoteAhead = status.behind > 0,
        )
        GitPlan.blockedBy(facts)?.let { return TaskBranchResult(false, it, emptyList()) }
        val plan = GitPlan.steps(facts, checkpoint = checkpoint)
        val runs = mutableListOf<GitRun>()
        var branch = status.branch.ifBlank { "main" }
        for (step in plan) {
            when (step) {
                GitStep.PullRebase -> {
                    onStep("Updating $branch from the remote")
                    runs += port.withLogin(listOf("pull", "--rebase")).run()
                }
                GitStep.CheckpointCommit -> {
                    onStep("Saving a checkpoint on $branch")
                    val run = commitAll(wire, GitPlan.checkpointMessage(title))
                    runs += run
                    if (!run.ok) {
                        return TaskBranchResult(false, "The checkpoint commit failed, so nothing was changed.", runs, branch)
                    }
                }
                GitStep.PushCurrent -> {
                    onStep("Pushing $branch")
                    runs += port.withLogin(listOf("push", "-u", "origin", branch)).run()
                }
                GitStep.CreateBranch -> {
                    val name = uniqueName(title, branches(wire).toSet())
                    onStep("Creating $name")
                    val run = port.exec(listOf("switch", "-c", name)).run()
                    runs += run
                    if (run.ok) branch = name
                }
            }
        }
        val ok = runs.lastOrNull()?.ok == true
        return TaskBranchResult(
            ok = ok,
            message = if (ok) "Task branch $branch is ready." else "The task branch could not be created. See the output.",
            runs = runs,
            branch = branch,
        )
    }

    private fun uniqueName(title: String, taken: Set<String>): String {
        val date = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
        val base = GitPlan.branchName(title, date)
        if (base !in taken) return base
        var n = 2
        while ("$base-$n" in taken) n++
        return "$base-$n"
    }

    data class TaskBranchResult(val ok: Boolean, val message: String, val runs: List<GitRun>, val branch: String = "")

    private companion object {
        const val CLONE_TIMEOUT_MS = 900_000L
    }
}
