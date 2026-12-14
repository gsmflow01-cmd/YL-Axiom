package com.wangzan101.mika.core.fork.git

/**
 * 交给 git 之前的一道检查:参数里的东西能不能原样交过去。
 *
 * 模型写的是参数,不是命令行,所以这里只做三件事:
 * 1. 拒掉能让 git 跑别的程序的选项(`--upload-pack`、`--receive-pack`、`--exec` 一类)和改配置的选项
 *    (`-c`、`--config`)—— 它们能把一条"只读"命令变成执行任意代码;
 * 2. 拒掉带换行、NUL 的参数,免得一次调用变成两条命令;
 * 3. 检查分支名、提交号和工作区路径的形状,让报错在模型这一侧就能看懂。
 *
 * 这里不判断"该不该做"(权限那一层管),只管"能不能照字面跑"。
 */
object GitArgs {
    /** 第一个就是子命令,`git` 自己由端口补上。 */
    private val REFUSED = listOf(
        "--upload-pack", "--receive-pack", "--exec", "--config", "--git-dir", "--work-tree",
        "--namespace", "--super-prefix", "-c", "-C",
    )

    private val BRANCH = Regex("^[A-Za-z0-9][A-Za-z0-9._/-]{0,119}$")
    private val REV = Regex("^[A-Za-z0-9][A-Za-z0-9._/~^@{}-]{0,119}$")

    /** 整条参数的问题;null 表示可以跑。 */
    fun problem(args: List<String>): String? {
        if (args.isEmpty()) return "No git action was given."
        val sub = args.first()
        if (sub.startsWith("-")) return "The first value must be a git action such as status, log or commit."
        for (arg in args) {
            if (arg.length > 2000) return "One argument is longer than 2000 characters."
            if (arg.any { it == '\u0000' || it == '\n' || it == '\r' }) return "An argument contains a line break or a NUL character."
            if (REFUSED.any { arg == it || arg.startsWith("$it=") }) return "The git option $arg is not allowed here."
        }
        return null
    }

    /** 分支名:交给 `switch`/`push` 之前先看形状。 */
    fun branchProblem(name: String): String? {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return "A branch name is required."
        if (!BRANCH.matches(trimmed)) return "A branch name uses letters, digits, '.', '_' or '/', and starts with a letter or digit."
        if (".." in trimmed || "//" in trimmed || trimmed.endsWith("/") || trimmed.endsWith(".lock")) return "$trimmed is not a valid branch name."
        return null
    }

    /** 提交号或引用:`HEAD`, `main`, `abc123`, `HEAD~2`。 */
    fun revProblem(name: String): String? {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return "A commit or reference is required."
        if (!REV.matches(trimmed)) return "$trimmed does not look like a commit or a reference."
        return null
    }

    /** 工作区里的相对路径;不许绝对路径,也不许用 `..` 走出去。 */
    fun pathProblem(path: String): String? {
        val trimmed = path.trim()
        if (trimmed.isEmpty()) return null
        if (trimmed.startsWith("/") || trimmed.startsWith("-")) return "Use a path relative to /workspace, without a leading '-' or '/'."
        if (trimmed.split('/').any { it == ".." }) return "The path must stay inside /workspace."
        return null
    }
}
