package com.wangzan101.mika.core.fork.git

import com.wangzan101.mika.core.action.ActionRisk
import com.wangzan101.mika.core.action.Risk
import com.wangzan101.mika.core.safety.gate.ConfirmationRequest
import com.wangzan101.mika.core.safety.gate.IrrevAction

/**
 * 一条 shell 命令是不是对外或收不回的 git 动作。
 *
 * 沙箱里的 `run_command` 本来只是"改工作区",但 `git push` 会把东西发到别人的服务器,`git reset --hard`
 * 和 `git clean -fd` 会删掉没提交的东西。这两类必须先问用户,不能因为工具名字叫 run_command 就放过。
 *
 * 只认明确写出的动作:参数里出现 `push`、`pull`、`fetch` 等,跳过 `-C <path>`、`-c key=value`、`--git-dir=`
 * 这类全局选项;`git log --grep=push` 不算。看不准的一律按普通命令处理 —— 宁可少拦,也不要把每条命令
 * 都变成审批卡。
 */
object GitShellPolicy {

    /**
     * 需要审批的 git 动作;null 表示普通命令。一条命令里可以有好几个 git(`git add . && git push`),
     * 每一个都看,取最重的一个。
     */
    fun riskOf(command: String): Risk? {
        val tokens = split(command)
        var worst: Risk? = null
        for (i in tokens.indices) {
            if (tokens[i] != "git" && !tokens[i].endsWith("/git")) continue
            val risk = riskOfArgs(tokens.drop(i + 1)) ?: continue
            if (worst == null || severity(risk) > severity(worst)) worst = risk
        }
        return worst
    }

    private fun severity(risk: Risk): Int = if (risk.level == ActionRisk.Irreversible) 2 else 1

    private fun riskOfArgs(git: List<String>): Risk? {
        val sub = subcommand(git) ?: return null
        return when (sub) {
            "push" -> pushRisk(git)
            "pull", "fetch" -> outward("从远端取回 $sub")
            "reset" -> if (git.any { it == "--hard" || it == "--merge" || it == "--keep" }) destructive("reset 会丢掉没提交的改动") else null
            "clean" -> if (git.any { it.startsWith("-") && it.contains('f') }) destructive("clean -f 会删掉没跟踪的文件") else null
            "checkout", "restore" -> if (git.any { it == "--" } && git.dropWhile { it != "--" }.size > 1) destructive("checkout -- <路径> 会覆盖没提交的改动") else null
            "branch" -> if (git.any { it == "-D" || it == "--delete" }) destructive("删掉一个分支") else null
            else -> null
        }
    }

    private fun outward(what: String) =
        Risk(ActionRisk.External, ask = ask("$what:仓库的远端"))

    private fun destructive(why: String) =
        Risk(ActionRisk.Irreversible, ask = ask(why))

    private fun pushRisk(args: List<String>): Risk {
        val force = args.any { it == "--force" || it == "-f" || it == "--force-with-lease" || it.startsWith("--force-with-lease=") }
        val mirror = args.any { it == "--mirror" || it == "--all" || it == "--delete" || it == "--prune" }
        return if (force || mirror) destructive("force push 会改写远端历史") else outward("把分支推到远端")
    }

    private fun ask(why: String) =
        ConfirmationRequest(IrrevAction.other, "Git 仓库", why, null, "mika:git")

    /** 第一个不是全局选项的子命令;`-C x`、`-c k=v`、`--git-dir=x` 这类跳过。 */
    internal fun subcommand(args: List<String>): String? {
        var i = 0
        while (i < args.size) {
            val a = args[i]
            when {
                a == "-C" || a == "-c" || a == "--git-dir" || a == "--work-tree" || a == "--namespace" -> i += 2
                a.startsWith("-") -> i += 1
                else -> return a
            }
        }
        return null
    }

    /** 最小分词:按空白切开,单/双引号包起来的算一个词,引号本身去掉。 */
    internal fun split(command: String): List<String> {
        val out = mutableListOf<String>()
        val current = StringBuilder()
        var quote: Char? = null
        var any = false
        for (ch in command) {
            when {
                quote != null && ch == quote -> quote = null
                quote != null -> current.append(ch)
                ch == '\'' || ch == '"' -> { quote = ch; any = true }
                ch.isWhitespace() -> {
                    if (any || current.isNotEmpty()) { out += current.toString(); current.clear(); any = false }
                    else current.clear()
                }
                ch == ';' || ch == '|' || ch == '&' -> {
                    if (any || current.isNotEmpty()) { out += current.toString(); current.clear(); any = false }
                }
                else -> { current.append(ch); any = true }
            }
        }
        if (any || current.isNotEmpty()) out += current.toString()
        return out
    }
}
