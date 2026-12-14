package com.wangzan101.mika.fork.coding

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CodingAgentPromptTest {
    @Test
    fun deviceSectionNamesThePhoneFolderAndForbidsTheWorkspacesRoot() {
        val text = CodingAgentPrompt.section(
            workspaceName = "phone-demo",
            folder = "/sdcard/Mika/workspaces/phone-demo",
        )
        assertTrue(text.contains("/sdcard/Mika/workspaces/phone-demo"))
        assertTrue(text.contains("Never write at the workspaces root"))
        assertTrue(text.contains("No computer is attached"))
        assertTrue(text.contains("/workspace"))
    }

    @Test
    fun deviceSectionWithoutFolderStaysInTheSandbox() {
        val text = CodingAgentPrompt.section(workspaceName = "phone-demo")
        assertTrue(text.contains("sandbox workspace"))
        assertTrue(text.contains("/workspace"))
        assertFalse(text.contains("/sdcard/Mika/workspaces"))
        assertTrue(text.contains("No computer is attached"))
    }

    @Test
    fun sandboxSectionNamesTheRealAppStorageFolder() {
        val text = CodingAgentPrompt.section(
            workspaceName = "demo",
            realFolder = "/data/user/0/com.wangzan101.mika.forkdev/files/sandbox/work/p-1",
        )
        assertTrue(text.contains("/data/user/0/com.wangzan101.mika.forkdev/files/sandbox/work/p-1"))
        assertTrue(text.contains("write the real path"))
        assertFalse(text.contains("/sdcard/Mika/workspaces"))
    }

    @Test
    fun remoteSectionNamesTheComputerAndThePcTools() {
        val text = CodingAgentPrompt.section(
            workspaceName = "zclaw",
            computerName = "desk",
        )
        assertTrue(text.contains("paired computer \"desk\""))
        assertTrue(text.contains("pc_workspace_list"))
        assertTrue(text.contains("/workspace on this phone is not this project"))
        assertFalse(text.contains("Never write at the workspaces root"))
    }

    @Test
    fun deviceSectionExplainsTheShellFilesAndGit() {
        val text = CodingAgentPrompt.section(workspaceName = "w", folder = "/sdcard/Mika/workspaces/w")
        assertTrue(text.contains("keeps no state"))
        assertTrue(text.contains("git init -b main"))
        assertTrue(text.contains("git status --short"))
        assertTrue(text.contains("network is off"))
        assertFalse(text.contains("pc_shell_run"))
    }

    @Test
    fun cloneStepsAppearOnlyWithAGitUrl() {
        val plain = CodingAgentPrompt.section(workspaceName = "w", folder = "/sdcard/Mika/workspaces/w")
        val withGit = CodingAgentPrompt.section(
            workspaceName = "w", folder = "/sdcard/Mika/workspaces/w",
            gitUrl = "https://github.com/me/w.git",
        )
        // A device workspace is cloned when it is made, so the section says so and forbids a second
        // clone; the `git clone --depth 1` line belongs to the remote section only.
        assertFalse(plain.contains("was cloned into /workspace"))
        assertTrue(withGit.contains("The repository https://github.com/me/w.git was cloned into /workspace"))
        assertFalse(withGit.contains("git clone --depth 1"))
    }
}
