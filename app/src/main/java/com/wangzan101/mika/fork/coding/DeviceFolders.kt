package com.wangzan101.mika.fork.coding

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import com.wangzan101.mika.MikaApp
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * Device workspaces can live in a real phone folder: `/sdcard/Mika/workspaces/<name>`.
 *
 * Android removes app-specific storage (`files/`, `Android/data/<pkg>`) when the app is
 * uninstalled, but shared storage stays. A folder made here therefore keeps the code after the
 * app is removed. The app needs all files access to create and use it.
 *
 * Each folder carries [MARKER], so a fresh install can list the folders again and rebuild the
 * workspace rows (see [restore]).
 *
 * The sandbox still binds this folder as `/workspace`; the rest of the runtime (root filesystem,
 * home, skills) stays in app storage and is rebuilt on install.
 */
object DeviceFolders {
    const val APP_FOLDER = "Mika"
    const val WORKSPACES = "workspaces"

    /** Marker file inside each workspace folder; it also holds the display name. */
    const val MARKER = ".mika-workspace.json"

    const val MAX_NAME = 60

    @Serializable
    private data class Marker(val version: Int = 1, val name: String = "", val createdAt: Long = 0)

    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }
    private val roots = ConcurrentHashMap<String, File>()
    private val attached = ConcurrentHashMap<Context, Boolean>()

    /** `/storage/emulated/0/Mika/workspaces` (the same tree `/sdcard/Mika/workspaces` names). */
    fun base(): File = File(Environment.getExternalStorageDirectory(), "$APP_FOLDER/$WORKSPACES")

    /** The path shown in the form before the folder exists. The root folder wins when it is set. */
    fun previewPath(name: String, root: File? = null): String = if (root != null) {
        File(root, safeName(name)).path
    } else {
        "/sdcard/$APP_FOLDER/$WORKSPACES/${safeName(name)}"
    }

    /** Android 11 and later: the all files switch. Android 10: the read/write permission pair. */
    fun granted(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= 30) Environment.isExternalStorageManager()
        else context.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED

    /** The system page where the user turns all files access on. */
    fun grantIntent(context: Context): Intent = if (Build.VERSION.SDK_INT >= 30) {
        Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:${context.packageName}"))
    } else {
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
    }

    /**
     * Create the folder for a new workspace. A second workspace with the same name gets `-2`,
     * `-3` and so on; it never writes into a folder it did not make.
     */
    fun create(name: String, root: File? = null): File {
        val base = root ?: base()
        base.mkdirs()
        var folder = File(base, safeName(name))
        var suffix = 2
        while (folder.exists()) folder = File(base, "${safeName(name)}-${suffix++}")
        require(folder.mkdirs()) { "Could not create the folder in $base." }
        runCatching {
            File(folder, MARKER).writeText(
                json.encodeToString(Marker(name = name.trim().ifBlank { folder.name }, createdAt = System.currentTimeMillis())),
            )
        }
        return folder
    }

    /** Folders that carry our marker: display name to folder. */
    fun scan(): List<Pair<String, File>> {
        val base = base()
        if (!base.isDirectory) return emptyList()
        return base.listFiles().orEmpty()
            .filter { it.isDirectory }
            .mapNotNull { folder ->
                val marker = runCatching { json.decodeFromString<Marker>(File(folder, MARKER).readText()) }.getOrNull()
                marker?.name?.trim()?.takeIf { it.isNotEmpty() }?.let { it to folder }
            }
            .sortedBy { it.first.lowercase() }
    }

    /** Remember the folder of a workspace, so the sandbox binds it instead of the app folder. */
    fun remember(projectId: String, folder: String) {
        if (folder.isBlank()) return
        runCatching { File(folder).takeIf { it.isDirectory } }.getOrNull()?.let { roots[projectId] = it }
    }

    fun forget(projectId: String) = roots.remove(projectId)

    /** The phone folder of a workspace, or null when it uses the app sandbox folder. */
    fun root(projectId: String): File? = roots[projectId]?.takeIf { it.isDirectory }

    /**
     * FORK(coding): `git clone` refuses a target that is not empty, and every workspace folder
     * carries [MARKER]. Take the marker out for the clone; [restoreMarker] puts it back. Returns the
     * marker text, or null when there is nothing to hide.
     */
    fun hideMarker(projectId: String): String? = runCatching {
        val file = root(projectId)?.let { File(it, MARKER) } ?: return@runCatching null
        if (!file.isFile) return@runCatching null
        val text = file.readText()
        if (file.delete()) text else null
    }.getOrNull()

    /** Write the marker hidden by [hideMarker] back into the folder. */
    fun restoreMarker(projectId: String, text: String?) {
        if (text == null) return
        runCatching { root(projectId)?.let { File(it, MARKER).writeText(text) } }
    }

    /**
     * FORK(coding): keep the marker out of a repository cloned into the folder. It goes into
     * `.git/info/exclude`, so the status stays clean and the repo's own `.gitignore` is left alone.
     */
    fun excludeMarkerFromGit(projectId: String) {
        runCatching {
            val folder = root(projectId) ?: return@runCatching
            val exclude = File(folder, ".git/info/exclude")
            if (!exclude.isFile) return@runCatching
            val text = exclude.readText()
            if (text.lineSequence().any { it.trim() == MARKER }) return@runCatching
            exclude.appendText((if (text.isEmpty() || text.endsWith("\n")) "" else "\n") + MARKER + "\n")
        }
    }

    /**
     * The real path that the user sees for a sandbox path of this workspace. Outside the sandbox
     * workspace (`/workspace/a.txt`) the path comes back unchanged. No path is written here: the
     * folder comes from the workspace rows, so a renamed or moved folder still shows as it is.
     *
     * A workspace with no phone folder is a sandbox workspace: its real folder is the project's
     * folder in Mika's app storage (`files/sandbox/work/p-<id>`), so the output names that folder
     * and not `/workspace/...`.
     */
    fun displayPath(context: Context?, projectId: String?, path: String): String {
        val rel = when {
            path == "/workspace" -> ""
            path.startsWith("/workspace/") -> path.removePrefix("/workspace/")
            else -> return path
        }
        val id = projectId?.takeIf { it.isNotBlank() } ?: return path
        val folder = root(id) ?: context?.let {
            runCatching {
                com.wangzan101.mika.cap.sandbox.SandboxDirs(it)
                    .workspace(com.wangzan101.mika.cap.sandbox.WorkspaceKey.Project(id))
            }.getOrNull()
        } ?: return path
        return if (rel.isEmpty()) folder.path else File(folder, rel).path
    }

    /** Load the rows saved in [CodingWorkspaceStore] once per process. */
    fun attach(context: Context) {
        if (attached.putIfAbsent(context.applicationContext, true) != null) return
        val app = context.applicationContext as? MikaApp ?: return
        app.codingWorkspaces.workspaces.value.forEach { remember(it.projectId, it.folder) }
    }

    /**
     * A fresh install has no projects and no workspace rows. Read the markers on shared storage and
     * add a project plus a workspace row for each folder that the app does not know yet.
     */
    fun restore(context: Context) {
        if (!granted(context)) return
        val app = context.applicationContext as? MikaApp ?: return
        val known = app.codingWorkspaces.workspaces.value.map { it.folder }.filter { it.isNotBlank() }.toSet()
        for ((name, folder) in scan()) {
            if (folder.path in known) {
                app.codingWorkspaces.workspaces.value
                    .firstOrNull { it.folder == folder.path }
                    ?.let { remember(it.projectId, it.folder) }
                continue
            }
            val project = app.projects.create(name).getOrNull() ?: continue
            val row = app.codingWorkspaces.create(project.id, project.name, CodingKind.DEVICE, folder = folder.path)
            remember(row.projectId, row.folder)
        }
    }

    /** A folder name that every file system accepts: no `/`, no control characters, no dots only. */
    fun safeName(raw: String): String {
        val cleaned = raw.trim().map {
            if (it.isLetterOrDigit() || it == '-' || it == '_' || it == '.' || it == ' ') it else '-'
        }.joinToString("").replace(Regex("\\s+"), "-").trim('-', '.').take(MAX_NAME)
        return cleaned.ifBlank { "workspace" }
    }
}
