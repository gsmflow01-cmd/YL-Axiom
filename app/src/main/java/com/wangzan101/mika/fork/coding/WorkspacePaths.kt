package com.wangzan101.mika.fork.coding

import android.content.Context
import com.wangzan101.mika.cap.sandbox.SandboxDirs
import com.wangzan101.mika.chat.WorkspaceResolver
import com.wangzan101.mika.core.run.record.RunEvent
import com.wangzan101.mika.core.run.record.RunSink
import java.io.File

/**
 * FORK(coding): the real folder behind the sandbox path `/workspace`.
 *
 * The sandbox binds one folder at `/workspace` for each conversation. That folder comes from the
 * workspace group: a device workspace uses its phone folder, a sandbox workspace uses the
 * project's folder in Mika's app storage, and a chat with no workspace uses its own conversation
 * folder. Nothing here is hardcoded: [rootOf] asks the sandbox for the folder of the resolved
 * workspace key, so a renamed or moved folder shows as it is.
 */
object WorkspacePaths {
    /** The path the sandbox tools use for the workspace root. */
    const val SANDBOX_ROOT = "/workspace"

    /** The real folder that the sandbox binds at [SANDBOX_ROOT] for [conversationId]. */
    fun rootOf(context: Context?, conversationId: String?): File? {
        if (context == null || conversationId.isNullOrBlank()) return null
        return runCatching {
            SandboxDirs(context).workspace(WorkspaceResolver.resolveFor(context, conversationId))
        }.getOrNull()
    }

    /** [path] with the sandbox root replaced by [root]; a path outside the root comes back unchanged. */
    fun map(root: File?, path: String): String {
        val rel = when {
            path == SANDBOX_ROOT -> ""
            path.startsWith("$SANDBOX_ROOT/") -> path.removePrefix("$SANDBOX_ROOT/")
            else -> return path
        }
        if (root == null) return path
        return if (rel.isEmpty()) root.path else File(root, rel).path
    }

    /** [path] as the user sees it in this conversation. */
    fun real(context: Context?, conversationId: String?, path: String): String =
        map(rootOf(context, conversationId), path)

    /**
     * A sink that writes the real folder into every activity target, so the run report and the
     * live step list show the same path as the Explorer and Git. The folder is looked up once per
     * run: the workspace key does not change while a run is going.
     */
    fun sink(inner: RunSink, context: Context, conversationId: String): RunSink {
        val root by lazy { rootOf(context, conversationId) }
        return object : RunSink {
            override fun event(e: RunEvent) {
                inner.event(
                    if (e is RunEvent.Activity) e.copy(target = e.target?.let { map(root, it) }) else e,
                )
            }

            override fun media(mediaId: Int, png: ByteArray) = inner.media(mediaId, png)
        }
    }
}
