# State

**Last updated:** 2026-12-08 (second session)
**Updated by:** survey session, then PC-bridge plan review. Read-only: nothing built, nothing changed in code.

Rewritten each session — this is a snapshot, not history. History: [`log/`](log/).

## Snapshot

| Item | Value |
|---|---|
| Product | Mika — Android AI assistant (open source, Apache-2.0), no server, no root |
| This repo | **A fork**: `origin` = `ylstack1/Private-Mika`, upstream = `wangzan101/Mika` (add it as a remote) |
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

**PC bridge / Workspace-Coding addon** — plan written, nothing implemented.
- Plan: `docs/design/plans/2026-12-08-pc-bridge-and-fork-layer.md`
- Fork policy: `docs/fork/README.md` · Ledger: `docs/fork/DELTA.md` (5 planned seams, all `planned`)
- Input specs archived to `docs/fork/input/` with a superseded banner; token redacted. Rotating the
  token is still recommended if it is valid.

## Verified

Read-only inspection this session: build files, `docs/dev/architecture.md`, `core/mcp/*`,
`core/remote/RemoteEndpoints.kt` (`/mcp`, `/api/v1`), `McpTaskTools` tool names via tests,
`companions/mika/SKILL.md` CLI surface, `OriginCapabilities`, `WorkspaceKey`.
Web: current MCP revision is `2026-07-28` (matches upstream's `McpRpc.MODERN`); Desktop Commander
`@wonderwhy-er/desktop-commander` 0.3.5, MIT, stdio, `allowedDirectories` limits file tools only.

## NOT verified

- No build, no test run, no app launch. JDK 17 / Android SDK presence unconfirmed.
- CI status and the fork's divergence from upstream are unknown.
- Nothing was exercised against a real phone.

## Environment notes

- Windows host, **Git Bash**: POSIX syntax, `/` paths, `netstat -ano` + `taskkill //F //PID`.
- Build entry point: `./gradlew` (wrapper committed). Do not reinitialize the workspace.
