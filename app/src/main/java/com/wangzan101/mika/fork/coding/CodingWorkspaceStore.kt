package com.wangzan101.mika.fork.coding

import com.wangzan101.mika.core.workspace.AtomicFiles
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

/** Where a coding workspace works: on this phone, or on a paired computer. */
@Serializable
enum class CodingKind { DEVICE, REMOTE }

/**
 * A coding workspace on top of a chat project. The project id is the link: the chat, its sandbox
 * tools and the terminal all resolve the project folder `p-<id>`, so a device workspace needs no
 * computer at all. [computerId] is empty for device workspaces.
 *
 * The workspace keeps its own metadata (kind, description, clone URL) in this store instead of the
 * upstream project file, so an upstream sync cannot break the project format.
 */
@Serializable
data class CodingWorkspace(
    val projectId: String,
    val name: String,
    val kind: CodingKind = CodingKind.DEVICE,
    val computerId: String = "",
    val description: String = "",
    val gitUrl: String = "",
    /** FORK(coding): phone folder on shared storage, empty when the app sandbox folder is used. */
    val folder: String = "",
    val createdAt: Long = 0,
)

@Serializable
private data class CodingFile(val version: Int = 1, val workspaces: List<CodingWorkspace> = emptyList())

/**
 * Coding workspace list: `files/coding/coding-v1.json`. It mirrors [com.wangzan101.mika.chat.ProjectStore]:
 * atomic write, a version field, and a broken file is quarantined instead of overwritten.
 */
class CodingWorkspaceStore(
    private val dir: File,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val file = File(dir, "coding-v1.json")
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true; encodeDefaults = true }
    private val _workspaces = MutableStateFlow(load())
    val workspaces: StateFlow<List<CodingWorkspace>> = _workspaces.asStateFlow()

    fun get(projectId: String?): CodingWorkspace? =
        projectId?.let { key -> _workspaces.value.firstOrNull { it.projectId == key } }

    /** Record a workspace for a project that already exists. Same project id updates the row. */
    @Synchronized
    fun create(
        projectId: String,
        name: String,
        kind: CodingKind,
        computerId: String = "",
        description: String = "",
        gitUrl: String = "",
        folder: String = "",
    ): CodingWorkspace {
        require(projectId.isNotBlank()) { "project id is required" }
        val row = CodingWorkspace(
            projectId = projectId,
            name = name.trim().ifBlank { projectId },
            kind = kind,
            computerId = computerId,
            description = description.trim().take(MAX_DESCRIPTION),
            gitUrl = gitUrl.trim().take(MAX_URL),
            folder = folder.trim().take(MAX_URL),
            createdAt = clock(),
        )
        save(_workspaces.value.filterNot { it.projectId == projectId } + row)
        return row
    }

    @Synchronized
    fun delete(projectId: String) {
        if (_workspaces.value.none { it.projectId == projectId }) return
        save(_workspaces.value.filterNot { it.projectId == projectId })
    }

    @Synchronized
    private fun save(list: List<CodingWorkspace>) {
        dir.mkdirs()
        AtomicFiles.write(
            file, json.encodeToString(CodingFile(workspaces = list)),
            durable = false, move = AtomicFiles.Move.AtomicThenRename, fallback = AtomicFiles.Fallback.WriteDirect,
        )
        _workspaces.value = list
    }

    private fun load(): List<CodingWorkspace> {
        if (!file.isFile) return emptyList()
        return runCatching {
            json.decodeFromString<CodingFile>(file.readText())
                .workspaces
                .filter { it.projectId.isNotBlank() && it.name.isNotBlank() }
                .distinctBy { it.projectId }
                .sortedBy { it.createdAt }
        }.getOrElse {
            runCatching { AtomicFiles.quarantine(file, AtomicFiles.Quarantine.RenameBad, now = clock(), dedupe = false) }
            emptyList()
        }
    }

    companion object {
        private const val MAX_DESCRIPTION = 500
        private const val MAX_URL = 500

        /**
         * Project name from a clone URL: `https://github.com/me/zclaw.git` and
         * `git@github.com:me/zclaw.git` both give `zclaw`. The user can still edit it.
         */
        fun nameFromGitUrl(raw: String): String {
            val trimmed = raw.trim().trimEnd('/').removeSuffix(".git")
            val tail = trimmed.substringAfterLast('/').substringAfterLast(':')
            val safe = tail.map { if (it.isLetterOrDigit() || it == '-' || it == '_' || it == '.') it else '-' }.joinToString("")
            return safe.trim('-', '.').take(80)
        }

        /** A clone URL that `git clone` accepts: a scheme URL, or the `user@host:path` form. */
        fun isValidGitUrl(raw: String): Boolean {
            val trimmed = raw.trim()
            if (trimmed.any { it.isWhitespace() || it == '"' || it == '\'' || it == '`' || it == '$' }) return false
            if (trimmed.startsWith("git@") && ':' in trimmed) return trimmed.length > 6
            if ("://" !in trimmed) return false
            val host = trimmed.substringAfter("://").substringBefore('/')
            return host.isNotBlank() && !host.startsWith(":")
        }
    }
}
