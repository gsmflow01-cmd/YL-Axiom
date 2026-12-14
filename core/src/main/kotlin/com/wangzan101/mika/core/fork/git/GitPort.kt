package com.wangzan101.mika.core.fork.git

/** 普通 git 动作最多跑多久。 */
const val GIT_DEFAULT_TIMEOUT_MS = 60_000L

/** 需要联网的 git 动作(push / pull)最多跑多久。 */
const val GIT_LOGIN_TIMEOUT_MS = 180_000L

/**
 * 一次 git 的结果。失败也是事实,照样交给模型。
 *
 * [note] 是"没跑成"的原因(沙箱没准备好、没有登录、端口抛了异常);它不为空时 [ok] 一定是 false,
 * 模型据此知道该换做法,而不是以为仓库里没有东西。
 */
data class GitOut(
    val exit: Int,
    val stdout: String,
    val timedOut: Boolean = false,
    val note: String = "",
) {
    val ok: Boolean get() = exit == 0 && !timedOut && note.isEmpty()
}

/**
 * 在一个工作区里跑 git 的端口。
 *
 * `:core` 只认识这个接口:工具里不出现沙箱、进程或令牌。App 侧在沙箱里实现它(沙箱的 `/workspace`
 * 就是工作区),测试里换成假的。
 *
 * [withLogin] 是推送、取回这类要凭据的动作:实现可以在这一次调用里给 git 带上登录(令牌只留在
 * App 进程里,写完 immediately 删掉),没有登录时给出 [GitOut.note]。默认等同 [exec]。
 */
interface GitPort {
    suspend fun exec(args: List<String>, timeoutMs: Long = GIT_DEFAULT_TIMEOUT_MS): GitOut

    suspend fun withLogin(args: List<String>, timeoutMs: Long = GIT_LOGIN_TIMEOUT_MS): GitOut = exec(args, timeoutMs)
}
