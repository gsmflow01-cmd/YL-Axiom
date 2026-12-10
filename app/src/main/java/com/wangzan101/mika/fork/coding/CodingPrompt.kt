package com.wangzan101.mika.fork.coding

/**
 * Text for a coding conversation. [TEXT] is the coding system prompt (not wired into the agent
 * loop yet); the hint functions prefill the chat input so the agent knows which workspace the user
 * came from and where its files are. Kept as plain constants so the surface stays deletable.
 */
object CodingPrompt {
    const val TEXT: String =
        "You are Mika in coding mode. Work in the selected workspace. " +
            "Use the workspace and shell tools for file changes and commands. " +
            "Explain each change before making it."

    /** The shared default workspace: the conversation's own sandbox folder, no project. */
    fun defaultHint(): String =
        "I am coding in the default device workspace on this phone. " +
            "Its folder is /workspace in the sandbox, and only this conversation uses it. " +
            "The pc_* tools belong to a paired computer and do not point at this workspace, " +
            "so do not use them for this work. " +
            "Read the files in /workspace first, then help me with this: "

    /**
     * A device coding workspace (a chat project, folder `p-<id>`). When the user cloned a
     * repository at creation time, the agent does the clone itself with the installed `git`.
     */
    fun deviceHint(workspaceName: String, description: String = "", gitUrl: String = ""): String {
        val head = "I am coding in the device workspace \"$workspaceName\" on this phone. " +
            "Its folder is /workspace in the sandbox, and only chats in this workspace use it. " +
            "The pc_* tools belong to a paired computer and do not point at this workspace, " +
            "so do not use them for this work. "
        val clone = if (gitUrl.isBlank()) {
            "The folder starts empty, so an empty listing is normal and is not an error. "
        } else {
            "The folder is still empty. Run `git clone --depth 1 $gitUrl .` in /workspace first " +
                "(git is installed in the sandbox), then list the files. "
        }
        val goal = description.trim().takeIf { it.isNotEmpty() }?.let { "The workspace is for: $it. " }.orEmpty()
        return head + clone + goal + "Then help me with this: "
    }

    fun remoteHint(computerName: String, workspaceName: String = "", description: String = "", gitUrl: String = ""): String {
        val named = if (workspaceName.isBlank()) {
            "First call pc_workspace_list and read the \"root\" and \"workspaces\" of the result. " +
                "If no workspace fits, call pc_workspace_create with the name I give you, " +
                "then make it the open workspace with pc_workspace_open. "
        } else {
            "The workspace should be named \"$workspaceName\" on that computer. " +
                "Call pc_workspace_list first: if it is not there, call pc_workspace_create with that name. " +
                "Then make it the open workspace with pc_workspace_open. "
        }
        val clone = if (gitUrl.isBlank()) "" else {
            "If the workspace is empty, run `git clone --depth 1 $gitUrl .` with pc_shell_run first. "
        }
        val goal = description.trim().takeIf { it.isNotEmpty() }?.let { "The workspace is for: $it. " }.orEmpty()
        return "I am coding on the paired computer \"$computerName\". " +
            "Its files are folders on that computer, not in /workspace on this phone. " +
            named + clone +
            "Do all file work there with pc_list_files, pc_read_file, pc_write_file and pc_shell_run. " +
            "Use the tool names exactly as they are listed, with no extra prefix. " +
            "Paths are relative to the open workspace folder, for example hello.txt; " +
            "do not put the workspace root or the workspace name in the path. " +
            "Tell me the workspace name and the full path from the result. " +
            goal + "Here is the task: "
    }
}
