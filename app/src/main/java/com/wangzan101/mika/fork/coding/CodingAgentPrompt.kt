package com.wangzan101.mika.fork.coding

import android.content.Context
import com.wangzan101.mika.MikaApp

/**
 * The system prompt section of a Code-tab conversation.
 *
 * The chat itself does not change: a normal chat keeps exactly the upstream prompt, and only a
 * coding conversation gains this section. It replaces the old prefill message, so a new Code chat
 * opens with an empty input box and the agent still knows its workspace, its real folder and
 * whether a computer is attached.
 *
 * The name, the phone folder and the computer come from the stored workspace row, so nothing here
 * is hardcoded. A remote computer is optional: when none is attached, the section says so instead
 * of telling the agent to connect one.
 */
object CodingAgentPrompt {
    /**
     * True when [conversationId] started in the Code tab: it has a stored workspace, or the default
     * device workspace marked the chat. Also gates the `git_*` tools (see `CodingGitTools`).
     */
    fun isCoding(context: Context, conversationId: String): Boolean {
        if (conversationId.isBlank()) return false
        val app = context.applicationContext as? MikaApp ?: return false
        val projectId = app.workspaceResolver.projectIdOf(conversationId)
        return app.codingWorkspaces.get(projectId) != null || CodingSessions.isMarked(context, conversationId)
    }

    /** The section for [conversationId], or null when this is not a coding conversation. */
    fun forConversation(context: Context, conversationId: String): String? {
        val app = context.applicationContext as? MikaApp ?: return null
        val projectId = app.workspaceResolver.projectIdOf(conversationId)
        val workspace = app.codingWorkspaces.get(projectId)
        if (workspace == null && !CodingSessions.isMarked(context, conversationId)) return null
        val remote = workspace?.kind == CodingKind.REMOTE
        val computer = workspace?.computerId?.takeIf { it.isNotBlank() }
            ?.let { id -> app.pairComputers.store.servers.value.firstOrNull { it.id == id }?.name }
        val folder = if (remote) "" else workspace?.folder.orEmpty()
        // The real folder comes from the workspace group that the sandbox binds at /workspace: the
        // phone folder for a device workspace, the project or conversation folder in app storage
        // otherwise. Nothing here is hardcoded, and the agent must write this path, not /workspace/...
        val realFolder = if (remote) "" else WorkspacePaths.rootOf(context, conversationId)?.path.orEmpty()
        return section(
            workspaceName = workspace?.name ?: "Sandbox",
            description = workspace?.description.orEmpty(),
            gitUrl = workspace?.gitUrl.orEmpty(),
            folder = folder,
            realFolder = realFolder,
            computerName = if (remote) computer?.ifBlank { null } ?: "computer" else null,
        )
    }

    /**
     * [folder] is the workspace's folder on shared storage (empty when it uses the app sandbox
     * folder); [realFolder] is the folder the user can find on the phone either way;
     * [computerName] is set only for a workspace on a paired computer.
     */
    fun section(
        workspaceName: String,
        description: String = "",
        gitUrl: String = "",
        folder: String = "",
        realFolder: String = "",
        computerName: String? = null,
    ): String {
        val head = "## Coding session\nYou are the coding agent of this conversation. " +
            "Do the engineering work in the project; the chat page and its tools are the same as always."
        val where = if (computerName != null) remote(workspaceName, computerName, gitUrl)
        else device(workspaceName, folder.trim(), gitUrl, realFolder.trim())
        val goal = description.trim().takeIf { it.isNotEmpty() }?.let { "\n- The workspace is for: $it." }.orEmpty()
        return listOf(head, where + goal, WORK, FINISH).joinToString("\n\n")
    }

    private fun device(name: String, folder: String, gitUrl: String, realFolder: String): String {
        val shared = folder.isNotEmpty()
        val place = if (!shared) {
            if (realFolder.isEmpty()) {
                "- This is the sandbox workspace \"$name\". Its folder is the project's folder in " +
                    "Mika's app storage, and only this workspace uses it. The sandbox binds it at /workspace."
            } else {
                "- This is the sandbox workspace \"$name\". Its real folder is $realFolder in Mika's " +
                    "app storage, and only this workspace uses it. The sandbox binds it at /workspace."
            }
        } else {
            "- This is the device workspace \"$name\". Its real folder on this phone is $folder. " +
                "The sandbox binds exactly that folder at /workspace, so a tool path never names the phone path."
        }
        val root = if (!shared) "Mika's app storage" else "/sdcard/${DeviceFolders.APP_FOLDER}/${DeviceFolders.WORKSPACES}"
        val naming = if (realFolder.isEmpty()) "" else
            "\n- Tool calls take sandbox paths (/workspace/src/app.ts). In your replies, TODO items and " +
                "summaries write the real path ($realFolder/src/app.ts), so the user can find the file. " +
                "Never write /workspace in a reply: the user sees the real folder."
        // The repository is cloned when the workspace is made (see the Code tab), so the first
        // message finds files and a working tree, not an empty folder.
        val clone = if (gitUrl.isBlank()) {
            "\n- An empty folder at the start is normal."
        } else {
            "\n- The repository $gitUrl was cloned into /workspace when the workspace was made, " +
                "so a working tree and `.git` are already there. Run `git status` and `git log --oneline -5` " +
                "to see where it is before you change anything; do not clone again."
        }
        return "### Workspace\n" + listOf(
            place,
            "- Create, copy, move and clone files only inside /workspace. Never write at the workspaces " +
                "root ($root) or into another workspace folder: those are not yours. If a path would leave " +
                "/workspace, stop and use /workspace instead.",
            "- /opt/mika/skills is read-only." + naming,
            "- Shell: run_command runs one `/bin/sh -lc` command per call. Each call starts in " +
                "/workspace" + (if (realFolder.isEmpty()) "" else " (the real folder $realFolder)") +
                " and keeps no state, so put the `cd` in the same command or use cwd. " +
                "git, python3, node, npm, curl, zip, unzip and jq are installed.",
            "- Files: write_file and edit_file make the folders they need. Use run_command only for " +
                "things those two cannot do (delete, move, run a tool), and prefer edit_file over " +
                "rewriting a whole file.",
            "- Git: run `git status --short` before you edit and `git diff --stat` before you report. " +
                "A new folder is not a repository yet: run `git init -b main` when the task needs " +
                "history. Commit only when the user asks. Never force push, never `git reset --hard`.",
            "- Clone, pip and npm need the sandbox network on. If a command says the network is off, " +
                "tell the user to turn on network for scripts and do the rest that needs none.",
            "- Attach: this phone only. No computer is attached to this workspace, so the pc_* tools " +
                "do not point here; do not use them for this work.",
        ).joinToString("\n") + clone
    }

    private fun remote(name: String, computer: String, gitUrl: String): String {
        val clone = if (gitUrl.isBlank()) "" else
            "\n- The workspace starts empty. Clone the repository once with pc_shell_run " +
                "(`git clone --depth 1 $gitUrl .`), then list the files."
        return "### Workspace\n" + listOf(
            "- This is the remote workspace \"$name\" on the paired computer \"$computer\".",
            "- Attach: the computer \"$computer\" is paired and its pc_* tools are in this task. " +
                "The files are on that computer; /workspace on this phone is not this project.",
            "- Start with pc_workspace_list. If \"$name\" is missing, call pc_workspace_create with that " +
                "name, then pc_workspace_open.",
            "- pc_* paths are relative to the open workspace folder (src/app.py). Do not put the " +
                "workspace name or the root in the path, and never write outside that folder.",
            "- Use the tool names exactly as they are listed, with no extra prefix. Write the full path " +
                "from the tool result in your replies and TODO items.",
        ).joinToString("\n") + clone
    }

    private const val WORK =
        "### How to work\n" +
            "- Read first: list the folder, read the README and the build or package files, then the " +
            "files you will change. Do not guess file contents.\n" +
            "- Write a short TODO checklist before the first change, one line per real step, and keep it " +
            "current: read, change, verify.\n" +
            "- Make the smallest change that does the job. Do not reformat or rewrite files the task does " +
            "not need, and keep the tree buildable between steps.\n" +
            "- Verify what you changed with the project's own build, test or check command, and report the " +
            "exact command and its result. If the project has none, run the closest syntax check.\n" +
            "- Work on your own: go through the steps until the task is done, or until only the user can " +
            "decide something. Do not ask for permission for steps the task already requires, and do not " +
            "stop after a plan.\n" +
            "- Do not run destructive commands (rm -rf, git reset --hard, a force push) unless the user " +
            "asked for that exact action."

    private const val FINISH =
        "### Finish\n" +
            "End with a short report: what changed (file paths), how you checked it, and what you could " +
            "not check."
}
