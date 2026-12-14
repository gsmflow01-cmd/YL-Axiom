package com.wangzan101.mika.core.fork.git

import com.wangzan101.mika.core.action.ActionRisk
import com.wangzan101.mika.core.capability.PromptEnv
import com.wangzan101.mika.core.screen.visual.Shots
import com.wangzan101.mika.core.tool.ArgError
import com.wangzan101.mika.core.tool.Args
import com.wangzan101.mika.core.tool.EvidenceLog
import com.wangzan101.mika.core.tool.Risk
import com.wangzan101.mika.core.tool.ToolConfig
import com.wangzan101.mika.core.tool.ToolContext
import com.wangzan101.mika.core.tool.ToolIndex
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** `git_*`:状态解析、参数拒绝、推送/取回必问、没有端口时不提供。 */
class GitToolsTest {

    private class FakePort(private val answer: (List<String>) -> GitOut = { GitOut(0, "") }) : GitPort {
        val calls = mutableListOf<List<String>>()
        var loginCalls = 0

        override suspend fun exec(args: List<String>, timeoutMs: Long): GitOut {
            calls += args
            return answer(args)
        }

        override suspend fun withLogin(args: List<String>, timeoutMs: Long): GitOut {
            loginCalls++
            return exec(args, timeoutMs)
        }
    }

    private fun ctx(port: GitPort): ToolContext {
        val capability = GitCapability(port)
        val ctx = ToolContext(
            ToolConfig(false, null, false, null, false, false, null, null, null, null, null),
            EvidenceLog(), ToolIndex(GitGroup.tools), null, Shots(),
        )
        capability.onTaskStart(ctx)
        return ctx
    }

    private fun args(
        tool: com.wangzan101.mika.core.tool.AgentTool,
        build: kotlinx.serialization.json.JsonObjectBuilder.() -> Unit = {},
    ) = Args(tool.def, buildJsonObject(build))

    // `git status --porcelain=v2 --branch -z` 的原样输出:记录之间是 NUL。
    private val porcelain = listOf(
        "# branch.oid 1a2b3c",
        "# branch.head main",
        "# branch.upstream origin/main",
        "# branch.ab +2 -1",
        "? notes.txt",
        "1 .M N... 100644 100644 100644 aaa bbb src/app.kt",
    ).joinToString("\u0000")

    @Test fun statusIsParsedIntoFields() = runBlocking {
        val port = FakePort { GitOut(0, porcelain) }
        val result = GitStatusTool.execute(args(GitStatusTool), ctx(port)).content
        assertEquals("main", result.getValue("branch").jsonPrimitive.content)
        assertEquals("2", result.getValue("ahead").jsonPrimitive.content)
        assertEquals("1", result.getValue("behind").jsonPrimitive.content)
        assertEquals("false", result.getValue("clean").jsonPrimitive.content)
        assertEquals("notes.txt", result.getValue("untracked").jsonArray.single().jsonPrimitive.content)
        assertEquals("src/app.kt", result.getValue("unstaged").jsonArray.single().jsonPrimitive.content)
        // status 的输出是 NUL 分隔的记录,不原样交给模型
        assertFalse(result.containsKey("output"))
    }

    @Test fun commitNeedsARealMessage() {
        assertThrows(ArgError::class.java) {
            runBlocking { GitCommitTool.execute(args(GitCommitTool) { put("message", "   ") }, ctx(FakePort())) }
        }
        Unit
    }

    @Test fun commitStagesEverythingWhenNoPathIsGiven() = runBlocking {
        val port = FakePort { GitOut(0, "") }
        GitCommitTool.execute(args(GitCommitTool) { put("message", "fix: rename") }, ctx(port))
        assertEquals(listOf(listOf("add", "-A"), listOf("commit", "-m", "fix: rename")), port.calls)
    }

    @Test fun injectionOptionsAreRefusedBeforeGitRuns() = runBlocking {
        val port = FakePort { GitOut(0, "") }
        GitDiffTool.execute(args(GitDiffTool) { put("path", "--upload-pack=touch /tmp/x") }, ctx(port))
        assertTrue("git must not be called", port.calls.isEmpty())
        assertNotNull(GitArgs.problem(listOf("log", "--exec=sh -c id")))
        assertNotNull(GitArgs.problem(listOf("-c", "core.pager=sh")))
        assertEquals(null, GitArgs.problem(listOf("log", "--oneline")))
    }

    @Test fun branchNamesAreChecked() = runBlocking {
        val port = FakePort { GitOut(0, "") }
        val failed = GitSwitchTool.execute(args(GitSwitchTool) { put("branch", "--hard") }, ctx(port)).content
        assertEquals("false", failed.getValue("ok").jsonPrimitive.content)
        assertTrue(port.calls.isEmpty())
        assertEquals(null, GitArgs.branchProblem("mika/20261212-rename"))
        assertNotNull(GitArgs.branchProblem("a..b"))
    }

    @Test fun pushAndPullAskEveryTime() {
        listOf(GitPushTool, GitPullTool).forEach { tool ->
            val risk = tool.approvalRisk(buildJsonObject { })!!
            assertEquals(ActionRisk.External, risk.level)
            assertNotNull("${tool.name} must ask the user", risk.ask)
        }
        val named = GitPushTool.approvalRisk(buildJsonObject { put("branch", "main") })!!
        assertTrue(named.ask!!.content.contains("main"))
    }

    @Test fun pushUsesTheCheckedOutBranchAndTheLogin() = runBlocking {
        val port = FakePort { answer -> if (answer.contains("status")) GitOut(0, porcelain) else GitOut(0, "done") }
        val result = GitPushTool.execute(args(GitPushTool), ctx(port)).content
        assertEquals("true", result.getValue("ok").jsonPrimitive.content)
        assertEquals(1, port.loginCalls)
        assertEquals(listOf("push", "-u", "origin", "main"), port.calls.last())
    }

    @Test fun missingLoginIsReportedNotFaked() = runBlocking {
        val port = FakePort { GitOut(-1, "", note = "Sign in to GitHub from the Git panel first.") }
        val result = GitPushTool.execute(args(GitPushTool) { put("branch", "main") }, ctx(port)).content
        assertEquals("false", result.getValue("ok").jsonPrimitive.content)
        assertEquals("git_unavailable", result.getValue("error").jsonPrimitive.content)
    }

    @Test fun groupIsOfferedOnlyWithTheTools() {
        val capability = GitCapability(FakePort())
        assertEquals(GitGroup.tools.map { it.name }.toSet(), capability.tools().map { it.name }.toSet())
        assertTrue(capability.tools().all { it.risk == Risk.Read || it.risk == Risk.Write })
        assertTrue(capability.tools().all { it.offScreen })
        assertFalse(capability.sections(PromptEnv(offered = setOf("git_status"), inlineScreen = false)).isEmpty())
        assertTrue(capability.sections(PromptEnv(offered = setOf("run_command"), inlineScreen = false)).isEmpty())
    }
}
