# Project overview — Mika

Durable knowledge about **what this codebase is**. If something here goes stale, fix it from the code.
The authoritative long-form version is `docs/dev/architecture.md` (Chinese, very detailed, written
against the current code).

## Product

Mika is an Android AI assistant. One APK, no root, no server. You say one sentence and it works in
the background on a **separate virtual display**, so the phone stays usable: it operates other apps
(a11y + shell helper, no per-app integration), browses the web in an embedded browser, runs Python /
Node / shell in a Linux sandbox, generates images / video / audio, answers and places calls, and
reads/writes phone data (SMS, calls, contacts, calendar, health, settings). It also answers from
WeChat / Telegram / Discord / Slack, and accepts tasks from an AI agent on a computer (MCP / CLI).

Model providers are user-supplied (BYO key or account sign-in). There is no Mika backend; requests go
only to the chosen provider.

## Module split — the core idea

| Module | Role |
|---|---|
| **`:core`** | Pure Kotlin/JVM, **no Android imports**. Agent loop, tool engine, capability interfaces and platform-agnostic logic, context, safety, memory, knowledge, triggers, run records, prompts (as resources). Run and test on a desktop with fake models. |
| **`:app`** | Android host. Compose UI, foreground service, virtual display, accessibility, built-in shell helper, WebView, sandbox, storage, and every Android implementation of a `:core` port. |

`:app` is a container: `MikaApp` lazily builds one process-wide instance of each subsystem and hands
it to Android entry points. The helper process (`HelperMain`, `ShellService`) does **not** use it.

### Enforced dependency rules

- `:core` never references a capability (`core/cap/*`). Capabilities never reference each other.
  Only `core/assembly/` knows about several at once.
- The tool engine (`core/tool/`) must not import UI state (`core/screen/uistate/`); it reaches the
  UI-backed layer only through `SurfaceLayer`.
- These are enforced by tests (`PackageDependencyTest`, `SingleEntryTest`), so violations fail the build.

## Execution pipeline

```
chat UI (app/chat/ui/DeskChatOps)   voice call   channels   triggers   computer (CLI/MCP)   workflows
                         \              |            |          |              |            /
                                  FrontDesk (core/frontdesk, one per conversation)
                                              |
                              TaskService (Android foreground service)
                              TaskCenter (one Run per conversation, queue, capacity)
                                  RunStore · Outbox · FollowUpQueue
                                              |
                                    TaskRun (assembles capabilities, builds loop)
                                              |
                        AgentLoop (scheduling only) <- RunInbox (steer/answer/confirm/cancel)
                          ModelCaller · ContextBuilder / ContextCompressor · TurnPolicy / StopRules
                          ToolDispatcher -> ActionExecutor (the ONLY execution entry point)
                                              |
                            CapabilityProvider -> phone | web | sandbox | calls | mcp | ...
```

Key contracts:

- `RunSpec` (`core/run/RunContracts.kt`): id, goal, threadId, priorTurns, provenance, capability
  subset, `readOnly`, parent, stepBudget. `RunProvenance` = origin (Ui/Channel/Trigger/Mcp/Child) +
  attendance (Present/Reachable/Unattended). Which origin gets which tools lives in exactly one
  table: `app/task/OriginCapabilities.kt`.
- One run per conversation; different conversations run in parallel (capacity ≈ 4, 2 on low-RAM).
  Only phone operation is truly serialized (by "phone seats").
- Everything entering a running task goes through `RunInbox` (`core/run/RunInbox.kt`): Steer,
  Redirect, Answer, Confirm, HandBack, Cancel. Steering appends to history; it never rewrites what
  was already sent. Interrupted partial replies are kept and shown to the user.
- Delivery goes through `Outbox` (at-least-once attempt, exact-once by delivery id, `Uncertain` on
  unknown outcome, persisted to `outbox-v3.json`).
- Stop produces a written "what I did" summary (`StopSummary`) before ending.

## Capabilities (`core/cap/` + `app/cap/`)

`phone` (virtual display + shell helper over wireless ADB, app muting, app disposition at task end),
`web` (tab pool, CDP, page keeper), `sandbox` (arm64 rootfs, one workspace per conversation/project),
`phonedata`, `devicefiles`, `audio`, `image`, `video`, `transcribe`, `root`, `mcp`, and chat-protocol
clients `wechat` / `telegram` / `discord` / `slack`.

The phone capability is the hardest part: hand-written ADB protocol and TLS identity
(`core/device/adb/`), shell helper lifecycle and pairing (`core/device/shell/`, `app/cap/phone/setup/`),
display orientation and letterbox handling, per-app audio mute ledgers, accessibility self-repair,
and OEM behavior via `DeviceProfile` (`core/device/`).

## Beyond a task runner

- **FrontDesk** — conversational layer per conversation: chat, dispatch, relay answers, cancel. Also
  the in-call counterparty (`core/calls/`), which can only ask the owner, never dispatch work.
- **Channels** — WeChat, Telegram, Discord, Slack share `app/channel/` (keep-alive service, routing,
  inbox rules, backoff, network watch, image policy, `ChannelText` markup/splitting).
- **Learning** — `core/learn/`: memory, built-in knowledge (49 apps, 29 sites), skills, teaching by
  demonstration, replay routes.
- **Proactive** — notification triage and daily/weekly summarization (`core/proactive/`).
- **Mini apps** — small tools Mika builds in chat with their own SQLite data and UI.
- **Safety** — confirmation gate for spending/irreversible actions, operation guards, verifier.
  Ask mode vs Autonomous mode is process-wide (`ApprovalStore`).
- **Remote** — Mika as MCP server for computers; external MCP clients; self-hosted Go relay.

## Repository layout

| Path | Contents |
|---|---|
| `core/`, `app/` | the two Gradle modules |
| `companions/mika` | Python CLI + agent skill to drive the phone from a computer |
| `companions/mika-feishu` | Feishu/Lark connector |
| `companions/relay` | optional Go gateway for public remote CLI/MCP |
| `plugins/` | official plugins (`mika.translate`, `com.mika.purge-lite`) + author examples |
| `tools/` | dev scripts: i18n, MCP catalog, sandbox runtime, log pull, voice packs, release |
| `eval/` | real-device eval task sets (packed into `androidTest` assets) |
| `openspec/` | change proposals, one directory per feature/fix |
| `docs/` | user docs (CN/EN), `docs/dev/` design docs, `docs/design/`, `docs/experience/` |
| `.memory/` | this folder |

## Where to read code

1. `docs/dev/architecture.md` — sections 1 (modules), 2 (tasks/runs), 6 (capabilities, split into
   `docs/dev/capabilities.md`), 15 UI, 16 voice, 18 frontdesk, 19 calls, 21 proactive.
2. `core/.../agent/AgentLoop.kt` (~961 lines) — the loop.
3. `core/.../assembly/RunAssembler.kt` + `app/task/TaskRegistry.kt` — how a run is built and scheduled.
4. `core/.../tool/ToolDispatcher.kt` -> `core/.../action/ActionExecutor.kt` — the only execution path.
5. `app/.../MikaApp.kt` — process wiring; effectively an index of every subsystem.

## Scale (orientation, not a target)

665 core + 1054 app Kotlin files, ~88k core lines; 1416 test files across unit and instrumentation.
This is a large, mature codebase: prefer reading the relevant `docs/dev/` section plus the one file
you are changing over broad exploration.
