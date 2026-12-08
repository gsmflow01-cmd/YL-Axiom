# State

**Last updated:** 2026-12-08 (session 6 — PC companion Phase 2)
**Updated by:** pc-bridge session. `companions/mika-pc` is now runnable; no upstream file changed.

Rewritten each session — this is a snapshot, not history. History: [`log/`](log/).

## Snapshot

| Item | Value |
|---|---|
| Product | Mika — Android AI assistant (open source, Apache-2.0), no server, no root |
| This repo | **A fork**: `origin` = `ylstack1/Private-Mika`, `upstream` = `wangzan101/Mika` (added, fetched) |
| Branch model | `main` = upstream mirror (fast-forward only) · `fork/base` = fork foundation · `fork/<area>` = one concern per branch. Policy: [`docs/fork/README.md`](../docs/fork/README.md) § Branch model |
| Base state | `fork/base` = upstream `d477ada4e` + 2 foundation commits + the PC companion (`f8de271fa`); `fork/pc-bridge` points at the same commit |
| Divergence | 0 commits of our own at baseline (fork was 20 behind upstream, now level) |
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

**PC bridge / Workspace-Coding addon** — plan written, Phase 2 built, no upstream file touched.
- Plan: `docs/design/plans/2026-12-08-pc-bridge-and-fork-layer.md`
- Fork policy: `docs/fork/README.md` · Ledger: `docs/fork/DELTA.md` (still 5 planned seams; none landed)
- `companions/mika-pc/` is a runnable loopback MCP server: `mcp_http.py` (modern `2026-07-28` and
  legacy handshake, header/`_meta` agreement), `server.py` (loopback only, refuses `Origin`),
  `filetools.py` + `shell.py` behind `safety.Guard`, `workspace.py` facade, `tools.py` registry,
  `phone.py` forwards the phone's own `/mcp` tools unchanged, `__main__.py`, README, 61 unittest cases.
  Every module is under 300 lines. Not installed as a package: run `py -3 -m mika_pc` in that dir.
- PC tools are prefixed `pc_*` so they never collide with the plan's future phone-side
  `workspace_*`/`remote_shell_run` names.
- Input specs archived to `docs/fork/input/` with a superseded banner; token redacted. Rotating the
  token is still recommended if it is valid.

## Verified

- **Toolchain present:** JDK 17 at `F:/toolchain/jdk-17`, Android SDK at `F:/toolchain/android-sdk`
  (`ANDROID_HOME` set), Gradle wrapper 8.11.1 downloads and runs with `JAVA_HOME=jdk-17`.
  `local.properties` is absent — Gradle currently finds the SDK through `ANDROID_HOME`.
- **No Gradle test has been run.** `./gradlew :core:test` is still unexecuted.
- **Companion:** `cd companions/mika-pc && py -3 -m unittest discover -s tests` → 61 passed.
- **Companion smoke, no phone:** server on `127.0.0.1:18766` answered `/health` (200), `tools/list`
  returned the 6 `pc_*` tools, `tools/call pc_info` returned the allow-dir, and a request with an
  `Origin` header got 403. Process stopped afterwards; the port is free.
- **No token in the tree:** `git grep -nE 'sk[A-Za-z0-9_-]{30,}'` returns only false positives
  (`…Task…` words).
- Read-only inspection earlier: build files, `docs/dev/architecture.md`, `core/mcp/*`,
  `core/remote/RemoteEndpoints.kt` (`/mcp`, `/api/v1`), `McpTaskTools` tool names via tests,
  `companions/mika/SKILL.md` CLI surface, `OriginCapabilities`, `WorkspaceKey`.
Web: current MCP revision is `2026-07-28` (matches upstream's `McpRpc.MODERN`); Desktop Commander
`@wonderwhy-er/desktop-commander` 0.3.5, MIT, stdio, `allowedDirectories` limits file tools only.

## NOT verified

- No Gradle build, no Kotlin unit test, no app launch. `gradlew --version` only proves the wrapper
  and JDK 17 work, not that `:core` compiles.
- CI status and the fork's divergence from upstream are unknown.
- **The phone direction is untested:** no `adb forward`, no real token, no `mika_run_task` end to end.
  `phone.py` is covered only against a stub that mimics `McpRpc`; `--check` and a real task still
  need a connected phone.

## Environment notes

- Windows host, **Git Bash**: POSIX syntax, `/` paths, `netstat -ano` + `taskkill //F //PID`.
- Build entry point: `./gradlew` (wrapper committed). Do not reinitialize the workspace.
- `JAVA_HOME` points at `F:/toolchain/jdk-21`; the project needs 17. Prefix builds with
  `JAVA_HOME="F:/toolchain/jdk-17"` rather than changing the machine-wide setting.
- Python: `py -3.12` and `python` (3.12) work; `py -3` is 3.15. `pytest` is **not installed** —
  companion tests should run under stdlib `unittest` (pytest collects `unittest.TestCase` too).
