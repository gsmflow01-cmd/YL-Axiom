# State

**Last updated:** 2026-12-08 (session 10 — Phase 2 fork files + seams S4/S5 wired, compile green)
**Updated by:** build session. Phase 1 (PC serves its workspaces) is complete and committed.

Rewritten each session — this is a snapshot, not history. History: [`log/`](log/).

## Snapshot

| Item | Value |
|---|---|
| Product | Mika — Android AI assistant (open source, Apache-2.0), no server, no root |
| This repo | **A fork**: `origin` = `ylstack1/Private-Mika`, `upstream` = `wangzan101/Mika` (added, fetched) |
| Branch model | `main` = upstream mirror (fast-forward only) · `fork/base` = fork foundation · `fork/<area>` = one concern per branch. Policy: [`docs/fork/README.md`](../docs/fork/README.md) § Branch model |
| Base state | `fork/base` at `f955cc0ee` (Phase 1 committed on top of `185e531fe`) |
| Divergence | 6 commits of our own on `fork/base`; level with `upstream/main` |
| Workspace | `E:\ylstack-space\Developments\ai\Agents\Private-Mika` |
| App version | `versionName = "0.1.56"`, `versionCode = 57`, `BETA = true` (`app/build.gradle.kts`) |
| Android | `applicationId com.wangzan101.mika`, `minSdk 29`, `targetSdk 35`, `compileSdk 36` |
| Toolchain | Kotlin 2.1.20, AGP 8.7.3, Compose BOM 2024.12.01, JVM toolchain 17 |
| Modules | `:core` (pure Kotlin/JVM), `:app` (Android host) — see [`project.md`](project.md) |
| MCP level | upstream already serves `/mcp` at protocol `2026-07-28` plus HTTP `/api/v1` |
| Core size | 665 Kotlin files, ~88k lines, no Android imports |
| App size | 1054 Kotlin files (stored under `app/src/main/java/…`, they are `.kt`) |
| Tests | 568 core unit, 640 app unit, 208 instrumentation |
| CI | `ci.yml`, `test-apk.yml`, `feishu-connector.yml`, `pr-maintainer-edits.yml` |

## Project instructions

`AGENTS.md` at the repo root is the entry point (read order, hard rules, fork rules, build commands).
It points here, so the two must stay consistent.

## Active work

**PC bridge / Workspace-Coding addon** — Phase 1 complete; Phase 2 (phone-side pairing) nearly complete: fork files + seams S4/S5 + Settings reachability wired, compile green, flag off by default. Live phone leg unproven.
- Plan: `docs/design/plans/2026-12-08-pc-bridge-and-fork-layer.md`
- Fork policy: `docs/fork/README.md` · Ledger: `docs/fork/DELTA.md` (still 5 planned seams; none landed)
- `companions/mika-pc/` is a runnable loopback/LAN MCP server: `mcp_http.py` (modern `2026-07-28` and
  legacy handshake, header/`_meta` agreement), `server.py` (loopback or token-gated LAN, refuses `Origin`),
  `filetools.py` + `shell.py` behind `safety.Guard`, `workspace.py` facade, `workspaces.py` registry,
  `tools.py` registry, `phone.py` forwards the phone's own `/mcp` tools unchanged, `__main__.py`,
  README, 95 unittest cases.
  Every module is under 300 lines. Not installed as a package: run `py -3 -m mika_pc` in that dir.
- **Phase 1 exit met:** `--check` lists 9 tools, creates/reads workspaces, runs commands; token-gated
  LAN listen works; `unittest` green (95 tests).
- PC tools are prefixed `pc_*` so they never collide with the plan's future phone-side
  `workspace_*`/`remote_shell_run` names.

## Verified

- **Toolchain present:** JDK 17 at `F:/toolchain/jdk-17`, Android SDK at `F:/toolchain/android-sdk`
  (`ANDROID_HOME` set), Gradle wrapper 8.11.1 downloads and runs with `JAVA_HOME=jdk-17`.
- **`:core:test` ran once (session 8):** 5288 tests, 49 failed — all Windows-host (POSIX modes,
  symlinks, `/bin/sh`). None in fork code or `companions/mika-pc`.
- **`:core:repoTest` green** (63 tests, BUILD SUCCESSFUL).
- **Companion:** `cd companions/mika-pc && py -3 -m unittest discover -s tests` → 95 passed (session 9).
- **Companion smoke:** `--check` with `--no-phone` lists 9 tools; `--host 0.0.0.0 --access-token-file`
  shows LAN URL and `token_required: true`; `--check` on loopback shows `token_required: false`.
- **`:app:compileDebugSources` succeeds** (session 9) — Android half builds on this machine.
- **Phase 2 fork files compile** (session 10): `ForkFeatures.kt`, `fork/computer/PairComputerStore.kt`, `fork/computer/PairComputerScreen.kt`; seams S4 (`Route.PairComputer` + `MainActivity` branch) and S5 (`MikaApp.pairComputers` lazy delegate) wired; `DELTA.md` S4/S5 marked applied. Flag `ForkFeatures.pcBridge` defaults off.
- **No token in the tree:** `git grep -nE 'sk[A-Za-z0-9_-]{30,}'` returns only false positives.

## NOT verified

- `:app:testDebugUnitTest` and `:app:lint` have not been run.
- The phone direction is untested: no `adb forward`, no real token, no `mika_run_task` end to end.
- Phase 2 (pairing from Settings) and Phase 3 (Coding tab) are not started.

## Environment notes

- Windows host, **Git Bash**: POSIX syntax, `/` paths, `netstat -ano` + `taskkill //F //PID`.
- Build entry point: `./gradlew` (wrapper committed). Do not reinitialize the workspace.
- `JAVA_HOME` points at `F:/toolchain/jdk-21`; the project needs 17. Prefix builds with
  `JAVA_HOME="F:/toolchain/jdk-17"`.
- Python: `py -3.12` and `python` (3.12) work; `py -3` is 3.15. Companion tests run under stdlib
  `unittest`.
