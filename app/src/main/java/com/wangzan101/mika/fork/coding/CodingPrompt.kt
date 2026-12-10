package com.wangzan101.mika.fork.coding

/**
 * Text for a coding conversation. [TEXT] is the coding system prompt (not wired into the agent
 * loop yet); [localHint] and [remoteHint] prefill the chat input so the agent knows which workspace
 * the user came from and where its files are. Kept as plain constants so the surface compiles and
 * stays deletable.
 */
object CodingPrompt {
    const val TEXT: String =
        "You are Mika in coding mode. Work in the selected workspace. " +
            "Use the workspace and shell tools for file changes and commands. " +
            "Explain each change before making it."

    fun localHint(workspaceName: String): String =
        "I am coding in the local workspace \"$workspaceName\" on this phone. " +
            "Its folder is /workspace in the sandbox, and only this chat project uses it. " +
            "The folder starts empty, so an empty listing is normal and is not an error. " +
            "The pc_* tools belong to a paired computer and do not point at this workspace, " +
            "so do not use them for this work. " +
            "Read the files in /workspace first, then help me with this: "

    fun remoteHint(computerName: String): String =
        "I am coding on the paired computer \"$computerName\". " +
            "Its files are folders on that computer, not in /workspace on this phone. " +
            "First call pc_workspace_list and read the \"root\" and \"workspaces\" of the result. " +
            "If no workspace fits, call pc_workspace_create with the name I give you, " +
            "then make it the open workspace with pc_workspace_open. " +
            "Do all file work there with pc_list_files, pc_read_file, pc_write_file and pc_shell_run. " +
            "Use the tool names exactly as they are listed, with no extra prefix. " +
            "Paths are relative to the open workspace folder, for example hello.txt; " +
            "do not put the workspace root or the workspace name in the path. " +
            "Tell me the workspace name and the full path from the result. " +
            "Here is the task: "
}
