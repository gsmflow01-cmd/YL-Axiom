package com.wangzan101.mika.core.mcp

import com.wangzan101.mika.core.mcp.McpTaskTools
import com.wangzan101.mika.core.workspace.WorkspaceFileGate
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.putJsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import java.io.File

class WorkspaceTools(
    private val workRoot: File,
    private val gate: WorkspaceFileGate,
    private val shell: WorkspaceShell? = null,
) {
    fun interface WorkspaceShell {
        suspend fun run(workspace: File, command: String): JsonObject
    }

    val tools: List<McpTaskTools.Tool> = listOf(
        McpTaskTools.Tool(LIST, "List coding workspaces on the phone.", schema(emptyList()) {}, readOnly = true),
        McpTaskTools.Tool(LIST_FILES, "List files in a workspace directory.", schema(listOf("workspace")) {
            workspaceProp(); pathProp()
        }, readOnly = true),
        McpTaskTools.Tool(READ, "Read a file from a workspace.", schema(listOf("workspace", "path")) {
            workspaceProp(); pathProp()
        }, readOnly = true),
        McpTaskTools.Tool(WRITE, "Write a file in a workspace.", schema(listOf("workspace", "path", "content")) {
            workspaceProp(); pathProp(); contentProp(); appendProp()
        }, readOnly = false),
        McpTaskTools.Tool(CREATE_FOLDER, "Create a folder in a workspace.", schema(listOf("workspace", "path")) {
            workspaceProp(); pathProp()
        }, readOnly = false),
        McpTaskTools.Tool(DELETE, "Delete a file or folder in a workspace.", schema(listOf("workspace", "path")) {
            workspaceProp(); pathProp()
        }, readOnly = false),
    ) + (shell?.let {
        listOf(McpTaskTools.Tool(SHELL, "Run a shell command in a workspace.", schema(listOf("workspace", "command")) {
            workspaceProp(); commandProp(); timeoutProp()
        }, readOnly = false))
    } ?: emptyList())

    suspend fun call(name: String, args: JsonObject): JsonObject {
        return when (name) {
            LIST -> listWorkspaces()
            LIST_FILES -> listFiles(required(args, "workspace"), optional(args, "path"))
            READ -> read(required(args, "workspace"), required(args, "path"))
            WRITE -> write(required(args, "workspace"), required(args, "path"), required(args, "content"), optionalBoolean(args, "append") ?: false)
            CREATE_FOLDER -> createFolder(required(args, "workspace"), required(args, "path"))
            DELETE -> delete(required(args, "workspace"), required(args, "path"))
            SHELL -> {
                val runner = shell ?: throw McpTaskTools.ToolError("shell unavailable")
                val ws = workspaceDir(required(args, "workspace"))
                runner.run(ws, required(args, "command"))
            }
            else -> throw McpTaskTools.ToolError("Unknown tool: $name")
        }
    }

    private fun listWorkspaces(): JsonObject {
        val names = gate.list(workRoot, "").sorted()
        val workspaces = names.mapNotNull { name ->
            val dir = File(workRoot, name)
            if (!dir.isDirectory) null else buildJsonObject { put("name", name) }
        }
        return buildJsonObject {
            put("root", workRoot.path)
            put("workspaces", buildJsonArray { workspaces.forEach { add(it) } })
        }
    }

    private fun listFiles(workspace: String, path: String?): JsonObject {
        val ws = workspaceDir(workspace)
        val rel = path.orEmpty()
        val names = gate.list(ws, rel)
        return buildJsonObject {
            put("entries", buildJsonArray { names.forEach { add(JsonPrimitive(it)) } })
        }
    }

    private fun read(workspace: String, path: String): JsonObject {
        val ws = workspaceDir(workspace)
        val g = gate.openRead(ws, path)
        val limit = g.size.coerceAtMost(MAX_READ).toInt()
        val bytes = g.read(0, limit)
        val text = bytes.toString(Charsets.UTF_8)
        return buildJsonObject {
            put("path", path)
            put("size", g.size)
            put("content", text)
        }
    }

    private fun write(workspace: String, path: String, content: String, append: Boolean): JsonObject {
        val ws = workspaceDir(workspace)
        val bytes = content.toByteArray(Charsets.UTF_8)
        gate.openWrite(ws, path, append).use { it.write(bytes) }
        return buildJsonObject {
            put("path", path)
            put("bytes", bytes.size)
        }
    }

    private fun createFolder(workspace: String, path: String): JsonObject {
        val ws = workspaceDir(workspace)
        gate.mkdirs(ws, path)
        return buildJsonObject {
            put("path", path)
            put("created", true)
        }
    }

    private fun delete(workspace: String, path: String): JsonObject {
        val ws = workspaceDir(workspace)
        gate.deleteTree(ws, path)
        return buildJsonObject {
            put("path", path)
            put("deleted", true)
        }
    }

    private fun workspaceDir(name: String): File {
        if (name.isBlank() || name.contains('/') || name.contains('\\') || name == "." || name == "..") {
            throw McpTaskTools.ToolError("invalid workspace: $name")
        }
        val dir = File(workRoot, name)
        val rootPath = workRoot.canonicalPath
        val dirPath = dir.canonicalPath
        if (!dirPath.startsWith(rootPath)) throw McpTaskTools.ToolError("invalid workspace: $name")
        return dir
    }

    private fun required(args: JsonObject, key: String): String =
        (args[key] as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() }
            ?: throw McpTaskTools.ToolError("missing $key")

    private fun optional(args: JsonObject, key: String): String? =
        (args[key] as? JsonPrimitive)?.content

    private fun optionalBoolean(args: JsonObject, key: String): Boolean? =
        (args[key] as? JsonPrimitive)?.content?.toBooleanStrictOrNull()

    companion object {
        const val LIST = "workspace_list"
        const val LIST_FILES = "workspace_list_files"
        const val READ = "workspace_read"
        const val WRITE = "workspace_write"
        const val CREATE_FOLDER = "workspace_create_folder"
        const val DELETE = "workspace_delete"
        const val SHELL = "remote_shell_run"

        private const val MAX_READ = 1_000_000L

        private fun schema(required: List<String>, props: kotlinx.serialization.json.JsonObjectBuilder.() -> Unit) = buildJsonObject {
            put("type", "object")
            putJsonObject("properties", props)
            putJsonArray("required") { required.forEach { add(JsonPrimitive(it)) } }
            put("additionalProperties", false)
        }

        private fun kotlinx.serialization.json.JsonObjectBuilder.workspaceProp() =
            putJsonObject("workspace") { put("type", "string"); put("description", "Workspace name.") }

        private fun kotlinx.serialization.json.JsonObjectBuilder.pathProp() =
            putJsonObject("path") { put("type", "string"); put("description", "Path inside the workspace.") }

        private fun kotlinx.serialization.json.JsonObjectBuilder.contentProp() =
            putJsonObject("content") { put("type", "string"); put("description", "File content.") }

        private fun kotlinx.serialization.json.JsonObjectBuilder.appendProp() =
            putJsonObject("append") { put("type", "boolean"); put("description", "Append instead of overwrite.") }

        private fun kotlinx.serialization.json.JsonObjectBuilder.commandProp() =
            putJsonObject("command") { put("type", "string"); put("description", "Shell command.") }

        private fun kotlinx.serialization.json.JsonObjectBuilder.timeoutProp() =
            putJsonObject("timeout_s") { put("type", "integer"); put("minimum", 1); put("maximum", 300) }
    }
}