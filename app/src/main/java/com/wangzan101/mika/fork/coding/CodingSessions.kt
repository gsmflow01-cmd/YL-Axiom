package com.wangzan101.mika.fork.coding

import android.content.Context
import java.io.File

/**
 * Which conversations started in the Code tab.
 *
 * A Code-tab chat keeps the normal chat page: the only extra thing is the coding system prompt
 * (see [CodingAgentPrompt]), and it must apply to this chat alone. A workspace chat also has a
 * project, so the store can find it; the default device workspace has no project, so the chat is
 * marked here when it is created or opened from the Code tab.
 *
 * One empty marker file per conversation under `files/coding/sessions/`: no shared file to lock,
 * and a deleted conversation costs one tiny file.
 */
object CodingSessions {
    /** Remember that [conversationId] is a Code-tab chat. */
    fun mark(context: Context, conversationId: String?) {
        val id = conversationId?.takeIf { it.isNotBlank() } ?: return
        runCatching {
            val dir = dir(context)
            dir.mkdirs()
            File(dir, fileName(id)).writeText("1")
        }
    }

    fun isMarked(context: Context, conversationId: String): Boolean =
        conversationId.isNotBlank() && File(dir(context), fileName(conversationId)).isFile

    private fun dir(context: Context): File = File(context.filesDir, "coding/sessions")

    /** Conversation ids are UUIDs or `draft-<n>`; anything else is made path-safe. */
    private fun fileName(id: String): String =
        id.take(120).map { if (it.isLetterOrDigit() || it == '-' || it == '_') it else '_' }.joinToString("")
}
