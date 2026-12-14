package com.wangzan101.mika.core.fork.git

import com.wangzan101.mika.core.action.ActionRisk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GitStatusParserTest {
    private val sample = buildString {
        append("# branch.oid 1111111111111111111111111111111111111111\u0000")
        append("# branch.head main\u0000")
        append("# branch.upstream origin/main\u0000")
        append("# branch.ab +2 -1\u0000")
        append("1 M. N... 100644 100644 100644 aaa bbb src/App.kt\u0000")
        append("1 .M N... 100644 100644 100644 aaa bbb README.md\u0000")
        append("? notes.txt\u0000")
        append("u UU N... 100644 100644 100644 100644 aaa bbb ccc conflict.txt\u0000")
    }

    @Test fun readsBranchAndCounters() {
        val s = GitStatusParser.parse(sample)
        assertEquals("main", s.branch)
        assertEquals("origin/main", s.upstream)
        assertEquals(2, s.ahead)
        assertEquals(1, s.behind)
    }

    @Test fun splitsStagedAndUnstaged() {
        val s = GitStatusParser.parse(sample)
        assertEquals(listOf("src/App.kt"), s.staged)
        assertEquals(listOf("README.md"), s.unstaged)
        assertEquals(listOf("notes.txt"), s.untracked)
        assertEquals(listOf("conflict.txt"), s.unmerged)
        assertTrue(s.dirty)
        assertEquals(4, s.changes)
    }

    @Test fun renamedPathDoesNotLeakIntoTheNextRecord() {
        val out = "# branch.head main\u00002 R. N... 100644 100644 100644 aaa bbb new/name.kt\u0000old/name.kt\u0000? other.txt\u0000"
        val s = GitStatusParser.parse(out)
        assertEquals(listOf("new/name.kt"), s.staged)
        assertEquals(listOf("other.txt"), s.untracked)
    }

    @Test fun detachedAndUnborn() {
        val detached = GitStatusParser.parse("# branch.head (detached)\u0000")
        assertTrue(detached.detached)
        assertEquals("", detached.branch)
        val unborn = GitStatusParser.parse("# branch.oid (initial)\u0000# branch.head main\u0000")
        assertTrue(unborn.unborn)
        assertEquals("main", unborn.branch)
    }

    @Test fun emptyOutputIsClean() {
        val s = GitStatusParser.parse("")
        assertEquals("", s.branch)
        assertTrue(!s.dirty)
    }
}

class GitShellPolicyTest {
    @Test fun ordinaryCommandsAreNotGated() {
        assertNull(GitShellPolicy.riskOf("ls -la"))
        assertNull(GitShellPolicy.riskOf("git status --short"))
        assertNull(GitShellPolicy.riskOf("git log --grep=push"))
        assertNull(GitShellPolicy.riskOf("echo 'git push'"))
        assertNull(GitShellPolicy.riskOf("git -C /workspace diff --stat"))
    }

    @Test fun pushIsOutward() {
        val r = GitShellPolicy.riskOf("git push -u origin main")!!
        assertEquals(ActionRisk.External, r.level)
        assertTrue(r.ask != null)
    }

    @Test fun pushAfterAnotherCommandIsStillCaught() {
        val r = GitShellPolicy.riskOf("git add -A && git push origin HEAD")!!
        assertEquals(ActionRisk.External, r.level)
    }

    @Test fun forcePushIsIrreversible() {
        assertEquals(ActionRisk.Irreversible, GitShellPolicy.riskOf("git push --force")!!.level)
        assertEquals(ActionRisk.Irreversible, GitShellPolicy.riskOf("git push -f origin main")!!.level)
        assertEquals(ActionRisk.Irreversible, GitShellPolicy.riskOf("git push --force-with-lease=main")!!.level)
    }

    @Test fun destructiveLocalCommandsAreIrreversible() {
        assertEquals(ActionRisk.Irreversible, GitShellPolicy.riskOf("git reset --hard HEAD~1")!!.level)
        assertEquals(ActionRisk.Irreversible, GitShellPolicy.riskOf("git clean -fd")!!.level)
        assertEquals(ActionRisk.Irreversible, GitShellPolicy.riskOf("git branch -D feature")!!.level)
        assertNull(GitShellPolicy.riskOf("git reset --soft HEAD~1"))
        assertNull(GitShellPolicy.riskOf("git clean -n"))
    }

    @Test fun pullAndFetchAsk() {
        assertEquals(ActionRisk.External, GitShellPolicy.riskOf("git pull --rebase")!!.level)
        assertEquals(ActionRisk.External, GitShellPolicy.riskOf("git fetch origin")!!.level)
    }

    @Test fun globalOptionsAreSkipped() {
        assertEquals("push", GitShellPolicy.subcommand(listOf("-c", "core.pager=cat", "push", "origin")))
        assertEquals("push", GitShellPolicy.subcommand(listOf("-C", "/workspace", "push")))
        assertEquals("push", GitShellPolicy.subcommand(listOf("--git-dir=/w/.git", "push")))
    }
}

class GitPlanTest {
    @Test fun cleanRepoOnARemotePushesThenBranches() {
        val facts = GitFacts(isRepo = true, branch = "main", hasRemote = true)
        assertEquals(listOf(GitStep.PushCurrent, GitStep.CreateBranch), GitPlan.steps(facts))
    }

    @Test fun dirtyRepoCommitsBeforeBranching() {
        val facts = GitFacts(isRepo = true, branch = "main", dirty = true, hasRemote = true)
        assertEquals(listOf(GitStep.CheckpointCommit, GitStep.PushCurrent, GitStep.CreateBranch), GitPlan.steps(facts))
    }

    @Test fun withoutRemoteTheBranchIsStillCreated() {
        val facts = GitFacts(isRepo = true, branch = "main", dirty = true)
        assertEquals(listOf(GitStep.CheckpointCommit, GitStep.CreateBranch), GitPlan.steps(facts))
    }

    @Test fun remoteAheadPullsFirstButNotOverLocalChanges() {
        val clean = GitFacts(isRepo = true, branch = "main", hasRemote = true, remoteAhead = true)
        assertEquals(GitStep.PullRebase, GitPlan.steps(clean).first())
        val dirty = GitFacts(isRepo = true, branch = "main", dirty = true, hasRemote = true, remoteAhead = true)
        assertTrue(GitStep.PullRebase !in GitPlan.steps(dirty))
    }

    @Test fun checkpointCanBeTurnedOff() {
        val facts = GitFacts(isRepo = true, branch = "main", dirty = true, hasRemote = true)
        assertEquals(listOf(GitStep.PushCurrent, GitStep.CreateBranch), GitPlan.steps(facts, checkpoint = false))
    }

    @Test fun notARepoAndDetachedAreBlocked() {
        assertEquals("This folder is not a Git repository yet. Initialize one first.", GitPlan.blockedBy(GitFacts()))
        assertTrue(GitPlan.steps(GitFacts()).isEmpty())
        assertTrue(GitPlan.blockedBy(GitFacts(isRepo = true, detached = true))!!.contains("detached"))
    }

    @Test fun branchNameIsDatedAndSafe() {
        assertEquals("mika/20261212-fix-login-bug", GitPlan.branchName("Fix login bug!", "2026-12-12"))
        assertEquals("mika/20261212-task", GitPlan.branchName("!!!", "2026-12-12"))
        assertEquals("mika/20261212-add-user-api-and-write-d", GitPlan.branchName("Add user API and write docs and tests", "2026-12-12"))
    }

    @Test fun branchNameAvoidsCollisions() {
        val taken = setOf("mika/20261212-fix", "mika/20261212-fix-2")
        assertEquals("mika/20261212-fix-3", GitPlan.branchName("fix", "2026-12-12", taken))
    }

    @Test fun checkpointMessageNamesTheTask() {
        assertEquals("mika: checkpoint before fix the parser", GitPlan.checkpointMessage("fix the parser"))
        assertEquals("mika: checkpoint before the task", GitPlan.checkpointMessage("  "))
    }
}
