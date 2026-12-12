package com.wangzan101.mika.fork.coding

import android.content.Context
import com.wangzan101.mika.cap.sandbox.SandboxDirs
import com.wangzan101.mika.diag.MikaLog
import java.io.File

/**
 * Git defaults for the device sandbox (`/root` inside it, shared by every command).
 *
 * Without `~/.gitconfig` a `git commit` stops and asks for a name and an email, and a tool call has
 * no one to answer. The file is written only when it is missing, so a user who sets their own
 * identity in the sandbox keeps it across app starts and sandbox resets of the workspace.
 *
 * The sandbox home lives outside the root file system (`files/sandbox/home`), so the file survives
 * a runtime change as well.
 */
object CodingGitSetup {
    const val FILE = ".gitconfig"

    /** `init.defaultBranch` ends the branch-name question of `git init`; pager and color stay off for tool output. */
    val CONFIG: String = """
        [user]
        	name = Mika
        	email = mika@localhost
        [init]
        	defaultBranch = main
        [pull]
        	rebase = true
        [core]
        	pager = cat
        [color]
        	ui = false
    """.trimIndent()

    /** Write the file when the sandbox is installed and the file is not there yet. */
    fun ensure(context: Context) {
        runCatching {
            val dirs = SandboxDirs(context.applicationContext)
            if (!dirs.rootfs.isDirectory) return
            dirs.ensureHome()
            val file = File(dirs.home, FILE)
            if (file.isFile) return
            file.writeText(CONFIG + "\n")
        }.onFailure { MikaLog.w("MikaCoding", "Could not write the sandbox git config", it) }
    }
}
