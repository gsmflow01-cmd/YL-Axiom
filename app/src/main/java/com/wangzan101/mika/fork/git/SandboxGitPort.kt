package com.wangzan101.mika.fork.git

import com.wangzan101.mika.cap.sandbox.SandboxDirs
import com.wangzan101.mika.core.cap.sandbox.SandboxPort
import com.wangzan101.mika.core.cap.sandbox.SandboxStatus
import com.wangzan101.mika.core.fork.git.GitOut
import com.wangzan101.mika.core.fork.git.GitPort
import kotlinx.coroutines.CancellationException
import java.io.File

/**
 * 在沙箱里跑 git 的端口实现:工具说"给我 status",这里换成真正的 `git status` 在 `/workspace` 里跑。
 *
 * 推送、取回要凭据:令牌由 [token] 现取(来自 Git 登录,密文存在 App 里),只在这一次调用里写进沙箱
 * 家目录的一个小脚本(`/root/.mika-git-askpass.sh`),调用结束就删。它不在 `/workspace` 里,不进 argv,
 * 也不进环境变量,所以不会被提交、被 `cat` 或出现在命令里。
 */
class SandboxGitPort(
    private val sandbox: SandboxPort,
    private val wire: String,
    private val dirs: SandboxDirs,
    /** 命令一边跑一边回来的输出行(clone 的进度就靠它);默认丢掉。 */
    private val onProgress: (String) -> Unit = {},
    private val token: suspend () -> String?,
) : GitPort {

    override suspend fun exec(args: List<String>, timeoutMs: Long): GitOut = run(args, timeoutMs)

    override suspend fun withLogin(args: List<String>, timeoutMs: Long): GitOut {
        val secret = token()?.takeIf { it.isNotBlank() }
            ?: return GitOut(-1, "", note = "Sign in to GitHub from the Git panel first, then try again.")
        require('\'' !in secret && '\n' !in secret) { "unexpected character in the token" }
        dirs.ensureHome()
        val script = File(dirs.home, ASKPASS)
        return try {
            script.writeText(
                "#!/bin/sh\n" +
                    "case \"\$1\" in\n" +
                    "  *sername*) echo x-access-token ;;\n" +
                    "  *) echo '$secret' ;;\n" +
                    "esac\n",
            )
            script.setExecutable(true, true)
            run(listOf("-c", "credential.helper=!/root/$ASKPASS") + args, timeoutMs)
        } finally {
            script.delete()
        }
    }

    private suspend fun run(args: List<String>, timeoutMs: Long): GitOut {
        return when (val status = sandbox.awaitReady(READY_WAIT_MS)) {
            is SandboxStatus.Ready -> try {
                val result = sandbox.run(wire, listOf("git") + args, null, timeoutMs, onProgress)
                GitOut(result.exitCode, result.output, result.timedOut)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                GitOut(-1, "", note = e.message ?: "The sandbox could not run git.")
            }
            is SandboxStatus.Unsupported -> GitOut(-1, "", note = status.reason)
            else -> GitOut(-1, "", note = "The Linux sandbox is not ready yet.")
        }
    }

    private companion object {
        const val ASKPASS = ".mika-git-askpass.sh"
        const val READY_WAIT_MS = 120_000L
    }
}
