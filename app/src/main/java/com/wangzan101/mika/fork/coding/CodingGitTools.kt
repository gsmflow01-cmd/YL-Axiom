package com.wangzan101.mika.fork.coding

import android.content.Context
import com.wangzan101.mika.cap.sandbox.SandboxDirs
import com.wangzan101.mika.core.cap.sandbox.SandboxPort
import com.wangzan101.mika.core.fork.git.GitPort
import com.wangzan101.mika.fork.ForkFeatures
import com.wangzan101.mika.fork.git.GitLoginStore
import com.wangzan101.mika.fork.git.SandboxGitPort
import java.io.File

/**
 * When a conversation gets the git tools.
 *
 * Only a Code-tab conversation works in a repository on purpose, so only there does the `git_*` group
 * appear: an ordinary chat keeps exactly the upstream tools. The check is the same one that decides
 * whether the coding system prompt is added ([CodingAgentPrompt.isCoding]).
 *
 * The whole feature stays behind [ForkFeatures.git]: off means no port, so the group is never
 * assembled and nothing changes for upstream behaviour.
 */
object CodingGitTools {
    /** The port for [conversationId], or null when this chat does not get git tools. */
    fun port(context: Context, sandbox: SandboxPort, wire: String, conversationId: String): GitPort? {
        if (!ForkFeatures.git) return null
        if (conversationId.isBlank()) return null
        if (!CodingAgentPrompt.isCoding(context, conversationId)) return null
        val store = GitLoginStore(File(context.filesDir, "coding"))
        return SandboxGitPort(sandbox, wire, SandboxDirs(context)) {
            store.default()?.let { login -> store.token(login.id) }
        }
    }
}
