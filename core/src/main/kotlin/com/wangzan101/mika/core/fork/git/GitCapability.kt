package com.wangzan101.mika.core.fork.git

import com.wangzan101.mika.core.capability.Capability
import com.wangzan101.mika.core.capability.CapabilityKey
import com.wangzan101.mika.core.capability.CapabilityStatus
import com.wangzan101.mika.core.capability.PromptEnv
import com.wangzan101.mika.core.tool.AgentTool
import com.wangzan101.mika.core.tool.ToolContext

/** 这一组能力的 id;不许和别处重名。 */
const val GIT = "git"

/**
 * 工作区的 git 一组。只在 Code 会话里装上(App 侧按对话判断,见 `CodingGitTools`),沙箱没准备好时
 * 工具调用自己报不可用,不会挂住任务。
 *
 * 不收起(九个工具,开局就全给):这一组只在用户正在写代码时出现,那时每个工具都可能马上用到。
 * 段落是英文的,和别的工具说明同一语言;它只说"用什么、怎么问",不讲 git 本身怎么用。
 */
internal class GitCapability(val port: GitPort) : Capability {
    override val id = GIT

    override fun status(): CapabilityStatus = CapabilityStatus.Available

    override fun tools(): List<AgentTool> = GitGroup.tools

    override fun sections(env: PromptEnv): List<String> =
        if (GitGroup.tools.any { it.name in env.offered }) listOf(SECTION) else emptyList()

    override fun onTaskStart(ctx: ToolContext) {
        ctx[KEY] = this
    }

    companion object {
        val KEY = CapabilityKey<GitCapability>(GIT)

        private val SECTION = """
            ## Git

            This workspace is a repository you work in with the git tools: git_status, git_diff, git_log, git_show,
            git_branch, git_commit, git_switch, git_push and git_pull. They run the real git in /workspace.

            - Before you edit, call git_status. Before you report, call git_status and git_diff --stat, so the
              report says what actually changed.
            - Commit only when the user asks for a commit, or when the task itself is a commit. git_commit stages
              the changes; never amend or rewrite history the user already pushed.
            - git_push and git_pull talk to the remote, so the user is asked every time. If the result says nobody
              is signed in, say so and let the user sign in from the Git panel; do not try to pass a token.
            - A task branch is made with git_switch create true and a name like mika/20261212-short-title. Do the
              first commit on the branch the user was on, then switch, so the old state is kept.
            - There is no tool for a force push, reset --hard or clean -f. Do not do them with run_command either
              unless the user asked for that exact action.
        """.trimIndent()
    }
}

/** 这一组放进工具上下文的端口;没有为 null(此时工具不出现)。 */
internal val ToolContext.gitPort: GitPort? get() = this[GitCapability.KEY]?.port
