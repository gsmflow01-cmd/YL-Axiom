package com.wangzan101.mika.fork.coding

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream

/**
 * Copies files the user picks from the phone straight into a device workspace folder.
 *
 * The chat already attaches files to a message, but a coding workspace also needs files that are
 * simply in the project: an existing source file, a config, a zip with assets. This writes them
 * into the workspace folder, which the sandbox binds at `/workspace`, so the agent reads them with
 * its normal tools and no message is needed.
 *
 * The copy is safe for the workspace:
 *
 * - a name that already exists gets `-2`, `-3`, …, so a file the agent wrote is never replaced;
 * - each file is written to a `.part` file first and renamed at the end, so a cancelled copy leaves
 *   no half file behind;
 * - the marker file of the folder is refused;
 * - a file larger than [MAX_BYTES] is refused instead of filling the phone.
 */
object CodingFilePicker {
    /** What one pick added, and how many files it could not copy. */
    data class Result(val added: List<String>, val failed: Int)

    /** 200 MiB: above this a phone copy takes too long for a chat action. */
    const val MAX_BYTES = 200L * 1024 * 1024

    private const val MAX_NAME = 120

    /**
     * Copy [uris] into [folder]. Blocking, so call it off the main thread. The folder is made when
     * it is missing; only files inside it are written.
     */
    fun copy(resolver: ContentResolver, folder: File, uris: List<Uri>, maxBytes: Long = MAX_BYTES): Result {
        if (!folder.isDirectory && !folder.mkdirs()) return Result(emptyList(), uris.size)
        val added = ArrayList<String>(uris.size)
        var failed = 0
        for (uri in uris) {
            val name = safeFile(displayName(resolver, uri))
            if (name == DeviceFolders.MARKER) {
                failed++
                continue
            }
            val target = File(folder, uniqueName(folder, name))
            val part = File(folder, ".${target.name}.part")
            val ok = runCatching {
                resolver.openInputStream(uri)?.use { input -> write(input, part, maxBytes) }
                    ?: throw IOException("cannot read $uri")
                if (!part.renameTo(target)) throw IOException("cannot finish ${target.name}")
            }.isSuccess
            if (ok) added += target.name else {
                part.delete()
                failed++
            }
        }
        return Result(added, failed)
    }

    private fun write(input: InputStream, file: File, maxBytes: Long) {
        FileOutputStream(file).use { out ->
            val buffer = ByteArray(64 * 1024)
            var total = 0L
            while (true) {
                val n = input.read(buffer)
                if (n <= 0) break
                total += n
                if (maxBytes > 0 && total > maxBytes) throw IOException("file is larger than $maxBytes bytes")
                out.write(buffer, 0, n)
            }
        }
    }

    /** The name the system file picker shows, or the last path part when it does not answer. */
    internal fun displayName(resolver: ContentResolver, uri: Uri): String {
        val queried = runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull()
        return queried?.takeIf { it.isNotBlank() } ?: uri.lastPathSegment?.substringAfterLast('/') ?: "file"
    }

    /** A file name with no folder part and no character a phone file system refuses. */
    internal fun safeFile(raw: String): String {
        val name = raw.substringAfterLast('/').substringAfterLast('\\').trim()
        val cleaned = name.map { ch ->
            if (ch.isLetterOrDigit() || ch == '-' || ch == '_' || ch == '.' || ch == ' ') ch else '-'
        }.joinToString("").trim(' ').trimEnd('.').take(MAX_NAME)
        return cleaned.ifBlank { "file" }
    }

    /** [name], or `name-2.ext`, `name-3.ext`, … when the folder already has that name. */
    internal fun uniqueName(folder: File, name: String): String {
        if (!File(folder, name).exists()) return name
        val dot = name.lastIndexOf('.')
        val base = if (dot > 0) name.substring(0, dot) else name
        val ext = if (dot > 0) name.substring(dot) else ""
        var i = 2
        while (File(folder, "$base-$i$ext").exists()) i++
        return "$base-$i$ext"
    }
}
