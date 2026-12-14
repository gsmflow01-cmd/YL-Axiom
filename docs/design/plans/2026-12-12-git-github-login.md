# 计划 — 仓库 Git 面板、GitHub 私有仓库登录与任务分支

**日期：** 2026-12-12
**状态：** 提案（未实现）。代码是权威，本文只写要建的东西和为什么。
**相关：** [`2026-12-08-pc-bridge-and-fork-layer.md`](2026-12-08-pc-bridge-and-fork-layer.md)（Code 页与工作区）、
[`docs/fork/README.md`](../../fork/README.md)（分叉纪律）、[`docs/fork/DELTA.md`](../../fork/DELTA.md)（账本）

---

## 1. 要解决的问题

现在的 Code 页能建工作区、能在沙箱里跑 `git`，但四件事都缺：

1. **私有仓库没法登录。** clone 和 push 都停在没有凭据上。用户要两种方式：设备码登录，或直接贴密钥（PAT）。两种都要能当场"测试"。
2. **agent 只能用 shell 拼 git 命令。** 没有结构化结果，界面也看不到分支和改动。
3. **界面没有 Git。** 工作区是仓库时，用户看不到分支、状态、改动、diff、历史。
4. **Git 动作不在权限体系里。** 谁能做、谁要问、谁禁止，现在没有定义。
5. **任务开始前没有保护。** 用户要求：先推送当前分支，再为这次任务新建分支，现有改动全部带过去，不能丢。

**不做：** force push；SSH key 登录（后续）；GitLab / Gitea 专用接口（先按 GitHub）；代码评审指派、多人审批流程。

---

## 2. 现状（以代码为准）

| 事实 | 位置 |
|---|---|
| 运行时里已经有 `git`、`curl`、`zip` | `core/.../cap/sandbox/SandboxPackages.kt` |
| 沙箱 `~/.gitconfig` 已有姓名、邮箱、`init.defaultBranch=main`、`pull.rebase=true`、关分页与颜色 | `app/.../fork/coding/CodingGitSetup.kt` |
| 任务网络开关默认开，命令按需拿到 `http_proxy` 等环境 | `app/.../cap/sandbox/SandboxState.kt`（`networkAllowed`）、`ProcRunner.env(...)` |
| 网络关掉时 `AF_INET` 被 seccomp 拦下 | `app/src/main/cpp/mikarun/mikarun.c` |
| 仓库探测只有只读一次（`info/refs`、网页 404/200） | `app/.../fork/coding/GitRepoCheck.kt` |
| clone 只是提示词，不是动作 | `CodingAgentPrompt.device/remote` |
| 令牌加密：Android Keystore + AES/GCM | `app/.../settings/KeyCipher.kt` |
| 审批：`Risk(level, payment, ask)` + `ApprovalPolicy.decide` + `ConfirmationRequest` | `core/.../action/Approval.kt`、`ConfirmDecision.kt` |
| 没有 git 工具、没有 git 面板、没有登录上下文 | — |

结论：**CLI 有了，缺的是凭据、结构化工具、界面和权限。**

---

## 3. 四条核心决定

**D1 令牌只在 App 进程里，永不下到 `/workspace`。**
沙箱是 agent 自己的地方，写进去的令牌就是它能读、能打印、能误提交的令牌
（`prompts/capabilities/sandbox.md` 已经明说不要凭据进命令和文件）。所以不写 askpass 脚本，也不写
`--config` 头；改由 App 起一个**本地认证代理**，只对绑定的仓库加认证头。

**D2 agent 用真 git。**
工具只是"带参数的 git 调用 + 结构化结果"，不重写 git 逻辑。push、clone、rebase、status 全部走
沙箱里的 `git` 可执行文件，结果解析成 JSON 给模型和界面。

**D3 写操作都进权限系统。**
`status/diff/log` 是读，直接做；`commit/switch` 是改，工作区内直接做；`push/pull` 对外，**每次问**；
`--force`、`reset --hard`、`clean -fd`、删分支是收不回的，**默认禁止**。

**D4 一个工作区一条仓库绑定。**
`GitBinding` 记仓库路径、remote、分支、用哪个登录。push 和 pull 只认这条绑定，代理也只对它的主机
和路径加认证头，别处拿不到。

---

## 4. 登录（设备码 或 PAT）

### 4.1 两种方式

| 方式 | 流程 | 适用 |
|---|---|---|
| **设备码**（GitHub OAuth Device Flow） | `POST /login/device/code`（`client_id`、`scope=repo`）→ 显示 8 位 `user_code` 与链接 → 每 `interval` 秒 `POST /login/oauth/access_token`，处理 `authorization_pending` / `slow_down` / `expired_token` | 第一次用，不想手动造密钥 |
| **PAT** | 粘贴 `ghp_…` 或 `github_pat_…`，当场 `GET /user` 验证 | 只用一两个仓库、fine-grained 权限 |

设备码需要 `client_id`：放在 `BuildConfig`，从 `local.properties` 读，**不入库**（与上游处理
`GITHUB_CLIENT_ID` 的方式一致）。没有配 `client_id` 的构建只显示 PAT 一项。

fine-grained token 只给目标仓库的 **Contents: Read and write**；classic token 用 `repo`。
两种都在"测试"里确认到 `permissions.push == true`，否则标成"只读"。

### 4.2 存储

`GitLoginStore` → `files/coding/git-login-v1.json`：

```json
{ "version": 1, "logins": [
  { "id": "lg-…", "host": "github.com", "user": "me", "method": "pat",
    "scopes": "repo", "addedAt": 1765…, "token": "<base64(iv+ciphertext)>" } ] }
```

`token` 是 `KeyCipher` 的输出，base64 后入库。界面只显示登录名和掩码尾巴。删掉 = 本地撤销
（提示用户在 GitHub 上也撤销）。

### 4.3 测试与验证

`GitLoginTest.run(login)`：`GET /user` → 登录名；已绑定仓库时 `GET /repos/{owner}/{repo}` →
`permissions.push`、`private`。结果写在卡片上：**可推 / 只读 / 仓库不存在 / 令牌过期**。
离线时明说"无法验证"，不假装成功。

### 4.4 入口

设置 › 编码 › GitHub（一行：状态 + 管理）。管理页：列表、添加（两个页签）、测试、删除、设为默认。
工作区的仓库绑定可以单独选一个登录。

---

## 5. 令牌怎么进到 git（本地认证代理）

`GitAuthProxy`（`app/.../fork/git/GitAuthProxy.kt`）：

- 监听 `127.0.0.1:<随机端口>`，随 Code 会话开启，会话结束关闭。
- 只对**绑定仓库的 host**（默认 `github.com`）加 `Authorization: Basic base64("x-access-token:" + token)`；
  GitHub 接受任何用户名配 PAT。
- 其它主机原样转发（`CONNECT` 隧道或直连），不改头。
- 沙箱命令环境：`http_proxy` / `https_proxy` 指向它，外面再接用户自己设的代理（`NetProxyStore`）；
  `GIT_TERMINAL_PROMPT=0`、`GIT_ASKPASS=/bin/true`，让"没有登录"立即失败而不是挂住。
- 结果：`echo $http_proxy` 只有 `127.0.0.1:port`；`.git/config` 里没有秘密；误提交也带不走。

**为什么不写常驻 askpass 脚本**：脚本要么自己含令牌（可被 `cat`），要么向沙箱桥请求令牌——而 agent 也能
向同一个桥发请求，等于没保护。

> **2026-12-12 实现时的修正:** HTTPS 走 `CONNECT` 隧道,TLS 在隧道里面,普通本地代理**改不了**请求头。
> 所以第一版(G0/G1)没有用代理,而是:**推送由 App 发起的一条命令**完成 — 令牌写进沙箱家目录
> `/root/.mika-git-askpass.sh`(不在 `/workspace`,不进 argv 和环境变量),用
> `-c credential.helper=!/root/.mika-git-askpass.sh push -u origin <分支>`,命令结束(成功、失败、取消)
> 都在 `finally` 里删掉。见 `app/.../fork/git/AndroidGit.kt`。
>
> 残余风险:如果命令运行的那几秒里 agent 正好也有一条命令在跑,它能读到这个脚本。沙箱命令按工作区
> 串行,所以实际窗口很小,但不是零。要彻底消掉,需要 App 侧实现 git 的 HTTP 传输(或用 MITM 代理
> 自签证书),那是另一件事,列入 §14 的问题。

代理若以后实现,在 `ForkFeatures.git` 关闭时不启动，git 退回无认证（公开仓库照常）。

---

## 6. Git 工具（`:core`，纯 Kotlin）

包 `core/fork/git/`：

| 文件 | 职责 |
|---|---|
| `GitRunner.kt` | 端口：`suspend fun exec(cwd, args): GitResult`。App 侧用 `SandboxPort.run` 实现，测试用假实现 |
| `GitArgs.kt` | 参数白名单与转义，拒绝 `--upload-pack=`、`-c core.pager=` 之类的注入 |
| `GitStatus.kt` | 解析 `git status --porcelain=v2 --branch -z` → 分支、ahead/behind、staged/unstaged/untracked |
| `GitPlan.kt` | 纯函数：仓库判定、分支命名、下一步该做什么（见第 8 节） |
| `GitToolGroup.kt` | 工具定义，注册进现有工具组表 |

工具（名字前缀 `git_`，全部返回 `ok`、`exit`、裁剪后的 `stdout`，以及各自的结构化字段）：

| 工具 | 作用 | 风险 |
|---|---|---|
| `git_status` | 分支、ahead/behind、改动分类 | Read |
| `git_diff` | `--` 路径可选，`--stat` 摘要 | Read |
| `git_log` | 最近 N 条（作者、时间、标题、sha） | Read |
| `git_show` | 单个提交的摘要与 diff | Read |
| `git_branch` | 本地分支列表、当前分支 | Read |
| `git_commit` | 暂存路径并提交（消息必填，非空） | Change |
| `git_switch` | 切分支；`-c` 建新分支 | Change |
| `git_clone` | 克隆到 `/workspace/<name>`，深度可选 | Change（网络） |
| `git_push` | 推分支到绑定 remote | **External + 每次问** |
| `git_pull` | `--rebase`，不产生合并提交 | **External + 每次问** |

远端工作区（`pc_*`）这一版不接；它们的 `pc_shell_run` 已经能跑 `git`，等本地面板稳定再统一。

---

## 7. 权限

沿用 `ApprovalPolicy`，只补事实：

| 动作 | `ActionRisk` | `Risk.ask` | 结果 |
|---|---|---|---|
| status / diff / log / show / branch 读 | `Read` | — | Allow |
| commit / switch / add | `Change` | — | Allow（限工作区内） |
| clone（URL 不在绑定里） | `Change` | 一次确认（显示主机与仓库） | Ask |
| push / pull | `External` | 每次确认：仓库、分支、提交数、文件数 | Ask |
| `--force` / `reset --hard` / `clean -fd` / 删分支 | `Irreversible` | 每次确认，且只在用户明确要求时 | 默认 Deny |
| 无人值守、渠道、定时、MCP 发起 | — | — | push 一律 Deny（`ApprovalPolicy` 现有规则） |
| 子代理 | — | — | 不给 git 工具 |

`ConfirmationRequest` 的文案写清"推到哪个仓库的哪个分支"，不写"执行 git 命令"。

---

## 8. 任务分支流程（用户要求的重点）

目标：**现有工作一点不丢，任务改动落在自己的分支上。**

`GitTaskPlan`（纯函数，输入仓库事实，输出步骤清单，可单测）→ `GitTaskFlow`（App 侧按清单执行）。
一个 Code 会话第一次要写文件之前触发，结果写进 `GitBinding`。

| 步 | 做什么 | 失败时 |
|---|---|---|
| 1 | 预检：是不是仓库；HEAD 是否 detached；有没有 remote；绑定是否存在 | 不是仓库 → 建议 `git init -b main`（只在用户要求时）；detached → 要求先给分支名；没有 remote → 请用户绑定，不阻断本地工作 |
| 2 | 远端有更新且本地干净 → `git pull --rebase` | 冲突 → 停下问用户，不 force |
| 3 | 有改动 → **检查点提交**：`git add -A` + `git commit -m "mika: checkpoint before <任务标题>"` | 提交失败 → 停止，不建分支（原状不动） |
| 4 | **推送当前分支**：`git push -u <remote> <当前分支>` | 失败（离线 / 401 / 远端更新）→ **仍然继续第 5 步**，本地先安全；面板给"重试推送" |
| 5 | **新建任务分支**：`mika/<yyyymmdd>-<slug>`，`git switch -c`。上一步已提交，所以切分支不丢东西 | 重名 → 加 `-2`、`-3` |
| 6 | 记 `binding.taskBranch`，面板显示"main 已推送 ✓ / 任务分支 mika/… 已建" | — |

任务结束时：`git_commit`（任务改动）→ `git_push` 任务分支（审批卡）→ 可选开 PR。

`slug` 从任务标题取：小写、非字母数字换成 `-`、折叠重复、截到 24 字符，空则用 `task`。

设置里给一个开关"任务开始时自动提交检查点"，默认开。关上时第 3 步跳过，第 5 步的 `git switch -c`
会把未提交改动原样带过去（git 自己的行为），仍然不丢。

---

## 9. 界面（Git 面板）

- **入口：** Code 会话顶部一个分支图标（只有仓库才显示），点开底部抽屉；抽屉可下拉到全屏。
- **内容：**
  - 顶行：分支名 + ahead/behind + 登录状态（可推 / 只读 / 未登录）+ 推送按钮。
  - 改动：staged / unstaged / untracked 三组，点文件看 diff（复用上游 diff 组件与配色）。
  - 历史：最近 30 条，点开看 `git_show`。
  - 任务分支行：本任务的分支名、检查点已推送、重试推送。
- **非仓库：** 只显示"这不是仓库"和两个动作：初始化仓库、克隆到这里。
- **刷新：** 会话打开、面板打开、每次 `write_file`/`edit_file`/`run_command` 之后（1 秒防抖）。
- **状态来源：** 只读 `git_status`，不在界面里自己解析 porcelain。

---

## 10. 安全

- 令牌不进沙箱、不进日志、不进 `.memory/`、不进文档、不进聊天文本。日志里出现 `ghp_`/`github_pat_` 时按现有脱敏规则打码。
- 代理只对绑定主机加头；改绑定要用户操作。
- 推前卡片显示目标 URL 与分支；从不 force，从不 `--mirror`，不推 tag 除非用户要求。
- 401/403 → 面板标"登录失效"，任务继续但不推。
- 退出登录 = 删密文；同时提示去 GitHub 撤销。

---

## 11. 分阶段

每阶段独立可交付，始终在 `ForkFeatures.git` 后面（默认关）。

| 阶段 | 内容 | 主要新文件 |
|---|---|---|
| G0 | 登录存储 + 设置页 + 设备码/PAT + 测试 | `app/.../fork/git/GitLoginStore.kt`、`GitHubDeviceFlow.kt`、`GitLoginScreen.kt`；`core/fork/git/LoginRules.kt` |
| G1 | 本地认证代理 + 代理环境注入 + 一次真实 `git ls-remote` 验证 | `app/.../fork/git/GitAuthProxy.kt`、`GitAuthEnv.kt` |
| G2 | git 工具组 + status 解析 + 测试 | `core/fork/git/GitRunner.kt`、`GitArgs.kt`、`GitStatus.kt`、`GitToolGroup.kt` |
| G3 | 面板：状态、diff、历史、登录行 | `app/.../fork/ui/GitPanel.kt`、`GitPanelState.kt` |
| G4 | 任务分支流程 + push/pull 审批卡 | `core/fork/git/GitTaskPlan.kt`、`app/.../fork/git/GitTaskFlow.kt` |
| G5 | 开 PR（REST `POST /repos/{o}/{r}/pulls`）+ 任务结束卡片 | `app/.../fork/git/GitPullRequest.kt` |

顺序理由：G0 能单独用（至少知道令牌好不好）；G1 之后 clone 先通；G2 让 agent 用上结构化 git；
G3 给人看；G4 是用户点名要的保护，放在能推之后才有意义。

---

## 12. 测试

- **`:core` 单测：** 分支命名与冲突、`GitTaskPlan` 全分支（干净/脏、detached、无 remote、远端领先、推送失败）、
  porcelain v2 解析（重命名、冲突、无上游）、`GitArgs` 拒绝注入、风险映射（push 必问、force 必拒）。
- **`:app` 单测：** `GitLoginStore` 加解密往返与掩码、代理只对白名单主机加头（本地假服务器）、
  设备码状态机（pending / slow_down / expired / denied）。
- **设备：** 沙箱只在 ARM64 上能跑（WSA 的 x86_64 PRoot 会挂），所以端到端要 ARM64 手机；
  PC 工作区那条路可以先用 `pc_shell_run` 核对 CLI 参数。
- **不进 CI：** 真实 GitHub 推送。手工清单放 `docs/fork/manual-test-git.md`（后续）。
- **不上传真令牌：** 单测用假字符串，形如 `ghp_test_…`，断言日志里被打码。

---

## 13. 分叉账（预定接缝）

新文件为主，`DELTA.md` 里登记为 `planned` 的行：

| # | 文件 | 改动 |
|---|---|---|
| S15 | `app/.../task/OriginCapabilities.kt` | 一行：Code 会话给 git 工具 |
| S16 | 工具组注册点（`core/.../assembly/` 或现有 group 表） | 一行：注册 `git_*` 组 |
| S17 | `app/.../chat/ui/ChatWithDrawer.kt`（或会话 header） | 一行：Git 面板入口 |
| S18 | `app/.../MikaApp.kt` | 一行：`gitLogins`、`gitBindings` 两个 lazy 委托 |

能不加行就不加：代理环境复用 `ProcRunner` 已经有的 `proxy` 参数。

---

## 14. 未定问题（实现前定）

1. 设备码的 `client_id` 由 fork 自带（要注册一个 OAuth app），还是让用户自己填？
2. Git 面板放会话内抽屉，还是 Files 页签的第三页？
3. 检查点提交默认开是否可接受（自动产生提交）？还是只在脏工作区时做？
4. 远端 PC 工作区的 git 是否也走同一套 `GitBinding`（目前只有 `pc_shell_run`）？
5. 一个仓库有多个 remote 时怎么选（先只认 `origin`）？
6. fine-grained token 的仓库范围要不要在绑定时逐一校验（`GET /repos` 的 `permissions.push`）？
