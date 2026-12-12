package com.wangzan101.mika.fork.coding

import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.DocumentsContract
import java.io.File

/**
 * FORK(coding): the root folder of the device workspaces.
 *
 * The user picks it once from the phone file browser. Every device workspace then gets its own
 * child folder, so one tree holds all projects (`root/app-a`, `root/app-b`). When no root is set
 * the workspaces fall back to `/sdcard/Mika/workspaces`.
 *
 * The picker returns a `content://` tree URI. Its id is `<volume>:<relative path>`, so a folder on
 * shared storage becomes a real path that the sandbox can bind as `/workspace`.
 */
object DeviceRoot {
    private const val PREFS = "mika_fork_coding"
    private const val KEY = "device_root"

    /** The root folder, or null when it is not set or no longer exists. */
    fun folder(context: Context): File? = path(context)?.let { File(it) }?.takeIf { it.isDirectory }

    fun path(context: Context): String? =
        prefs(context).getString(KEY, null)?.trim()?.takeIf { it.isNotEmpty() }

    fun set(context: Context, path: String) {
        prefs(context).edit().putString(KEY, path.trim()).apply()
    }

    fun clear(context: Context) {
        prefs(context).edit().remove(KEY).apply()
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** A picked tree URI as a real folder path, or null when it is not on shared storage. */
    fun fromTreeUri(context: Context, uri: Uri): File? {
        val id = runCatching { DocumentsContract.getTreeDocumentId(uri) }.getOrNull() ?: return null
        val delimiter = id.indexOf(':')
        val volume = if (delimiter < 0) "primary" else id.substring(0, delimiter)
        val relative = if (delimiter < 0) "" else id.substring(delimiter + 1)
        val volumeRoot = when (volume) {
            "primary", "home" -> Environment.getExternalStorageDirectory()
            else -> File("/storage/$volume")
        }
        val folder = if (relative.isBlank()) volumeRoot else File(volumeRoot, relative)
        return folder.takeIf { it.isDirectory }
    }
}
