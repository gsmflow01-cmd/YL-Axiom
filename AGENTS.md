# AGENTS.md

Instructions for AI coding agents working in this repository. Read this first, then
[`.memory/README.md`](.memory/README.md).

## What this repository is

**Mika** — an Android AI assistant written in Kotlin. Two Gradle modules:

- `:core` — pure Kotlin/JVM, **no Android imports**: agent loop, tools, capability interfaces,
  safety, memory, knowledge, run records.
- `:app` — Android host: Compose UI, foreground service, virtual display, accessibility, sandbox,
  and every Android implementation of a `:core` port.

This working copy is a **fork** of upstream `wangzan101/Mika`. Every change must survive
`git rebase upstream/main`.

Path shorthand used below and in `docs/dev/`: `core/…` = `core/src/main/kotlin/com/wangzan101/mika/core/`,
`app/…` = `app/src/main/java/com/wangzan101/mika/`.

## Start every session here

1. `.memory/state.md` — current snapshot: versions, what is verified, what is not
2. `.memory/blockers.md` — hard stops and costly unknowns
3. `.memory/todo.md` — open work
4. `.memory/project.md` — architecture and code map (then `docs/dev/architecture.md` for depth)
5. `.memory/conventions.md` — build commands, conventions, gotchas
6. `.memory/decisions.md` — append-only record of why the structure is what it is

At the end of a session: rewrite `.memory/state.md` and append `.memory/log/YYYY-MM-DD.md`.
Memory is hand-maintained Markdown. Never put secrets, tokens or keystore contents in it.
**When a memory file and the code disagree, the code wins — fix the memory.**

## Current work

The PC bridge / Workspace-Coding addon. The plan is the authority:

- Plan: `docs/design/plans/2026-12-08-pc-bridge-and-fork-layer.md`
- Fork sync policy: `docs/fork/README.md`
- Ledger of upstream files we touch: `docs/fork/DELTA.md`
- `docs/fork/input/` — superseded specs (`PRD.md`, `PRD-PC-BRIDGE.md`, `IMPLEMENTATION_PROMPT.md`).
  **Do not implement from them.** Each carries a banner naming what is still useful and what is wrong.

The fork layer is implemented (PC bridge Phase 1/2, coding sidebar, Git tools, and on branch
`fork/yl-axiom-ui` the visible brand "YL Axiom"). The plan's late phases may still be open; the
current truth is in `.memory/state.md` and `docs/fork/DELTA.md`.

## Hard rules (enforced by tests — do not work around them)

- `:core` must not import Android.
- Capabilities (`core/cap/*`) must not reference each other; only `core/assembly/` knows several.
- The tool engine (`core/tool/`) must not import UI state (`core/screen/uistate/`); it reaches the
  UI layer only through `SurfaceLayer`.
- Side effects go through `ActionExecutor` — the single execution entry point.
- Per-run capability selection is data (`RunSpec.capabilities` + `app/task/OriginCapabilities.kt`),
  not branches scattered across code.
- Do not edit upstream goldens for fork work: `core/src/test/resources/loop-snapshots`,
  `core/src/test/resources/prompt-surface`. Add your own tests instead.

## Fork rules

- **New file over an edit.** One concern per file, roughly ≤ 300 lines, deletable in one commit.
- **Mark every line added to an upstream file**: `// FORK(<area>): <why>` in Kotlin,
  `# FORK(...)` in Python, `<!-- FORK(...) -->` in Markdown — plus an entry in `docs/fork/DELTA.md`.
- **Register, do not restructure.** Add a row to an upstream table; do not reshape it.
- **Dark by default.** Fork behavior sits behind `ForkFeatures`, default off.
- **Rebase, never merge**: `git fetch upstream && git rebase upstream/main`.

## Build and check

Needs JDK 17; `:app` also needs an Android SDK. Shell is Git Bash on Windows (POSIX syntax,
`/` paths, `netstat -ano` + `taskkill //F //PID`).

```bash
./gradlew :core:test                                  # all pure-JVM core tests (runs :core:repoTest too)
./gradlew :core:test --tests "com.wangzan101.mika.core.agent.*"
./gradlew :app:testDebugUnitTest                      # app unit tests (debug variant only, by design)
./gradlew :app:assembleDebug
./gradlew :app:lint                                   # fails on NEW issues only; baseline freezes old ones
./gradlew :core:repoTest                              # docs / README / app-consistency checks
./gradlew updateReadme                                # regenerate README generated sections
```

Run the narrowest check that covers your change, and say which ones you ran and which you did not.

## Conventions

- Code comments, design docs and most of `docs/dev/` are **Simplified Chinese**. User-facing strings
  go through `app/.../i18n/` (12 languages). `README.md` is English.
- App Kotlin sources live under `app/src/main/java/…` — intentional, it is not a Java project.
- `README.md` contains generated blocks; edit the source of truth and run `./gradlew updateReadme`.
- Docs: plans in `docs/design/plans/YYYY-MM-DD-*.md`, proposals in `openspec/changes/<name>/`,
  post-mortems in `docs/experience/`.
- **Secrets never go in tracked files.** Tokens come from `mika connect`, `--token-file`, or the
  environment. Never echo a token into a document, command, or reply.
