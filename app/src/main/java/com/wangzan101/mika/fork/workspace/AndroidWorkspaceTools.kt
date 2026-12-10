package com.wangzan101.mika.fork.workspace

import android.content.Context
import com.wangzan101.mika.cap.sandbox.AndroidSandbox
import com.wangzan101.mika.cap.sandbox.SandboxDirs
import com.wangzan101.mika.cap.sandbox.SandboxState
import com.wangzan101.mika.core.mcp.WorkspaceTools
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

class AndroidWorkspaceTools(context: Context) {
    private val dirs = SandboxDirs(context)
    private val sandbox = AndroidSandbox(context, SandboxState.get(context))

    val tools: WorkspaceTools = WorkspaceTools(
        workRoot = dirs.work,
        gate = dirs.gate,
        shell = WorkspaceTools.WorkspaceShell { workspace, command ->
            val wire = workspaceWire(workspace.name) ?: run {
                return@WorkspaceShell buildJsonObject {
                    put("exitCode", 125)
                    put("output", "shell unavailable for this workspace")
                    put("timedOut", false)
                }
            }
            val result = sandbox.run(wire, listOf("/bin/sh", "-c", command), null, 120_000) {}
            buildJsonObject {
                put("exitCode", result.exitCode)
                put("output", result.output)
                put("timedOut", result.timedOut)
            }
        },
    )

    private fun workspaceWire(dirName: String): String? = when {
        dirName.startsWith("p-") -> "p:" + dirName.removePrefix("p-")
        dirName.startsWith("c-") -> dirName.removePrefix("c-")
        else -> null
    }
}