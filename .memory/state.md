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
| Android | `applicationId` = `forkAppId` (`com.wangzan101.mika.forkdev`), upstream default if the property is absent; `minSdk 29`, `targetSdk 35`, `compileSdk 36` |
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

**PC bridge / Workspace-Coding addon** — Phase 1 complete; Phase 2 code complete (fork files + seams S4/S5 + Settings). `ForkFeatures.pcBridge` is now **true** (2026-12-09, so the pairing screen is reachable on a real device); the APK is installed on the test phone as `com.wangzan101.mika.forkdev`. The phone leg is now proven over Wi-Fi (2026-12-09): the companion listed the phone's tools and ran a real task end to end. The in-app pairing screen is not yet clicked through.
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

### Live phone test (2026-12-09, fork build `com.wangzan101.mika.forkdev` on the LAN)

- `POST http://<phone-ip>:8765/mcp` with no token → 401; with the Wi-Fi token → 200 on `ping`.
  Five bad attempts give 429 for 60 s (`RemoteAccess`: 5 failures / 60 s window / 60 s lock).
- The phone (built from this fork) answered with **25** tools and `mika_device_state` returned the
  device JSON (model `Mika` version `0.1.56`).
- `mika_pc` served **35** tools beside the phone: **10** `pc_*` + **25** phone `mika_*`.
- PC tools ran: `pc_workspace_create` → `pc_workspace_open` → `pc_write_file` → `pc_read_file`,
  `pc_shell_run` with and without `workspace` (exit 0, correct cwd).
- One real phone task through the companion: `mika_run_task` → `running` → `done` with answer
  `pong` in about 12 s (`mika_task_status` polled).
- `adb forward tcp:8765 tcp:8765` did **not** work on this phone (empty reply; only the Wi-Fi
  listener answered). The USB/token path stays unproven.
- Token was passed through `--token-file` in the temp folder only; the file is deleted.

## NOT verified

- `:app:testDebugUnitTest` and `:app:lint` have not been run.
- The in-app pairing screen has never been clicked: no `http://<ip>:8766/mcp` pair, no "Connected:
  N tools" seen, no restart check. The test phone runs a Windows-style desktop shell
  (`com.microsoft.windows.homeapp`) with movable freeform windows: `uiautomator` coordinates did not
  match the visible window (the dump said `Settings` at 897,886 while the app window ended at 793,712),
  so scripted taps missed. The row was not seen on screen.
- The USB leg (loopback listener + `adb forward`) is unproven on this phone.
- Phase 3 (Coding tab) is not started.

## Environment notes

- Windows host, **Git Bash**: POSIX syntax, `/` paths, `netstat -ano` + `taskkill //F //PID`.
- Build entry point: `./gradlew` (wrapper committed). Do not reinitialize the workspace.
- `JAVA_HOME` points at `F:/toolchain/jdk-21`; the project needs 17. Prefix builds with
  `JAVA_HOME="F:/toolchain/jdk-17"`.
- Python: `py -3.12` and `python` (3.12) work; `py -3` is 3.15. Companion tests run under stdlib
  `unittest`.
