# State

**Last updated:** 2026-12-14 (session 18 — clone from Git works again in a phone workspace folder; two faults fixed, a device test guards them, and the user cloned by hand in the app)
**Updated by:** build session. Phase 1 (PC serves its workspaces) is complete and committed.

Rewritten each session — this is a snapshot, not history. History: [`log/`](log/).

## Snapshot

| Item | Value |
|---|---|
| Product | Mika — Android AI assistant (open source, Apache-2.0), no server, no root |
| This repo | **A fork**: `origin` = `ylstack1/Private-Mika`, `upstream` = `wangzan101/Mika` (added, fetched) |
| Branch model | `main` = upstream mirror (fast-forward only) · `fork/base` = fork foundation · `fork/<area>` = one concern per branch. Policy: [`docs/fork/README.md`](../docs/fork/README.md) § Branch model |
| Base state | `fork/base` at `e71f65a63` (clone fix + 15 upstream picks; merged and pushed 2026-12-14) |
| Divergence | 37 commits of our own on `fork/base`; `upstream/main` is 233 commits ahead of the merge-base `d477ada4e` |
| Upstream picks | 15 upstream fixes, one commit each, now **in `fork/base`** (fast-forward from `sync/pick-2026-12-14`, no rebase). Record: [`docs/fork/upstream-picks.md`](../docs/fork/upstream-picks.md) |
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

**Upstream picks — merged into `fork/base` (2026-12-14).** Branch `sync/pick-2026-12-14` was
fast-forwarded into `fork/base` and pushed (`2ecddde3e..e71f65a63`, 16 commits). Built as
`app-debug.apk` and installed on the test phone; the user then walked a manual checklist. No rebase.
15 upstream commits taken with `git cherry-pick -x`, one per commit: model retry and fallback, SSE keep-alive and timeout, MCP image MIME, sub-agent image
conversion, sandbox download retry, front desk must dispatch (or say it did not), short "ok" starts the
task, the run/child-run/delivery ledgers, model catalog refresh, and **context compaction**
(`503ad40a2` summary tail, `46fd75c8b` small-model budget). Skipped: provider catalog and key pages,
phone setup guide, permissions page, sidebar and settings rewrites, channels, calls, voice. Table and
reasons: [`docs/fork/upstream-picks.md`](../docs/fork/upstream-picks.md). The prompt-size golden was
regenerated for our tree; that is the only upstream golden touched.

**Code sidebar (2026-12-14, after the picks).** Three groups now work the same way: **Sandbox**
(workspaces whose folder is Mika's app storage — no permission, no computer), **Device workspaces**
(shared-storage folder under the picked root) and **Remote** (paired computers). Each group has a
`+` that opens the empty / clone-from-git form; a sandbox workspace is a `CodingKind.DEVICE` row with
an empty `folder`, so the sandbox binds the project's own folder. The fold state of every group and
workspace is saved in prefs (`CodingSidebarState`, `mika_fork_coding` / `sidebar_blocks`,
`sidebar_workspaces`), so it survives an app restart. The paperclip "Add files" button is gone from
the rows. A sandbox workspace has the Explorer too: it opens the project's folder in app storage
(`files/sandbox/work/p-<id>`). Output paths are real folders now: `DeviceFolders.displayPath` maps
`/workspace/...` to the phone folder or to the app-storage project folder, and the coding prompt
tells the agent to write that real path in its replies. Built and installed; the screens were not
looked at.

**PC bridge / Workspace-Coding addon** — Phase 1 complete. **Coding is no longer a page**: `Route.Coding` and `CodingRoute.kt` are gone; the sidebar has a **Chat | Code** switch (`ChatDrawer` + `CodingSidebar`). Code tab groups: **Device default** (shared phone workspace, no project), **Device workspaces** (projects with their own phone sandbox folder — work with no computer), **Remote** (one block per paired computer). Each group folds, each workspace folds into its session list, and a `+` opens `CodingProjectDialog` with two tabs: Empty (name + optional description) and Clone from Git (URL, name filled from URL and editable). A clone does not run in the dialog: the chat hint tells the agent to run `git clone --depth 1 <url> .` in `/workspace` (git is in the runtime package list). Workspace metadata (`CodingKind`, computer id, description, git URL) lives in `files/coding/coding-v1.json` (`CodingWorkspaceStore`), not in the upstream project file. Group headers are text only (small caps title + fold chevron, no folder icon or box), so a group never reads as a workspace folder. **Device workspaces have one root folder** (`DeviceRoot`, prefs `mika_fork_coding` / `device_root`): the first `+` opens `CodingRootDialog`, which explains the step and opens the system folder picker (`OpenDocumentTree`). The picked tree URI becomes a real path (`<volume>:<path>` → `/storage/emulated/0/<path>`), and every later workspace is created as a child of that root. Without a root, workspaces fall back to `/sdcard/Mika/workspaces`. Phase 2 code complete (fork files + seams S4/S5 + Settings). `ForkFeatures.pcBridge` is now **true** (2026-12-09, so the pairing screen is reachable on a real device); the APK is installed on the test phone as `com.wangzan101.mika.forkdev`. The phone leg is now proven over Wi-Fi (2026-12-09): the companion listed the phone's tools and ran a real task end to end. The in-app pairing screen is not yet clicked through.
**Clone from Git (2026-12-14, proven on the phone):** two faults stopped the first clone into a phone
workspace folder. (1) `DeviceFolders.create` writes `.mika-workspace.json`, and `git clone … .` refuses
a target with any file — `AndroidGit.clone` now hides the marker for the call (`DeviceFolders.hideMarker`
/ `restoreMarker`) and adds it to `.git/info/exclude` after a good clone, so `git status` stays clean.
(2) PRoot's `--link2symlink` faked `link()` with a symlink on shared storage, where symlinks are
refused: git lost its temp files ("unable to write file .git/objects/…: No such file or directory").
`ProcRunner.argv` now passes the flag only for a workspace inside `files/sandbox` (DELTA S27).
`app/src/androidTest/.../fork/git/CloneProbeDeviceTest.kt` covers both folder kinds (2 tests, OK on the
phone: branch `master`, `dirty=false`). The dialog path is confirmed too: the user made a workspace
with **Clone from Git** by hand in the app on the phone and it worked. Driving that form with
`adb input text` stays unreliable (the Compose URL field duplicated and reordered text).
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

- `:app:lint` has not been run. `:app:testDebugUnitTest` ran only filtered (`fork.computer.*`).
- The in-app pairing screen has never been clicked: no `http://<ip>:8766/mcp` pair, no "Connected:
  N tools" seen, no restart check. The test phone runs a Windows-style desktop shell
  (`com.microsoft.windows.homeapp`) with movable freeform windows: `uiautomator` coordinates did not
  match the visible window (the dump said `Settings` at 897,886 while the app window ended at 793,712),
  so scripted taps missed. The row was not seen on screen.
- The USB leg (loopback listener + `adb forward`) is unproven on this phone.
- **Coding tab (Phase 3):** built and seen on the phone (2026-12-10, `com.wangzan101.mika.forkdev`). Sidebar **Coding** row opens the screen (TopBar, Local / Remote / Shared). Creating `demo-code` wrote `files/projects/projects-v1.json` and opened a chat with the project chip and the `CodingPrompt.localHint` text in the input box.
- **Remote coding works end to end (2026-12-11):** on the phone, **Coding > pc > Code here** prefilled `CodingPrompt.remoteHint`, the user text was sent, and the agent called `pc_workspace_list`, `pc_workspace_create` and `pc_write_file` over MCP. The PC companion created `E:/ylstack-space/mika-workspaces/demo-code` and the run wrote `hello.txt` with the text `hi` (read back on the PC). The separate `demo-code` **chat project** on the phone (`files/projects/projects-v1.json`, id `e9c25be5-…`) is a different thing: its sandbox folder is `files/sandbox/work/p-e9c25be5-…` and it held no code, which is why a search of the PC found nothing.
- **Hint text fixed after that run:** the old hint said "local workspace" and gave no folder, so the agent searched the PC for `demo-code` and asked where it was. `CodingPrompt` now names `/workspace` for local and the PC folders for remote, and says to use tool names exactly as listed and paths relative to the open workspace. In the run the model also invented `mcp_<full-uuid>__pc_read_file` (the plain name of a tool whose real name is over 64 characters and is shortened) and passed `mika-workspaces/demo-code/hello.txt`; both calls failed with `No such tool` / not found. The write had already succeeded.
- **Real repo task proven (2026-12-11, `zclaw`):** **Coding > pc > Code here**, then one task asking the agent to understand the repo and rename `cron_validate_periodic_interval` to `cron_interval_is_valid` in every use. 62 steps, all **Done**, no `No such tool`. Tools used: `pc_workspace_open`, `pc_list_files`, `pc_read_file`, `pc_search_files`, `pc_write_file` (5 files), `pc_shell_run` (`git status --short`, `git diff --stat`, both exit 0). PC side: 5 files, 11 insertions, 11 deletions, old name 0 matches, new name 11. The change is still in `E:/ylstack-space/mika-workspaces/zclaw` (revert with `git checkout -- .`). No `gcc`/`cmake` on this PC, so the host tests did not build: the rename is checked by grep and diff only. Repo: `docs/fork/manual-test-phase3.md`.
- Two costs the `zclaw` run showed: whole-file reads made it re-read in slices (62 steps for a 5-file rename), and `pc_write_file` writes LF into a CRLF repo (git diff stays clean, the working copy changes).
- **Coding path automated (2026-12-11):** `companions/mika-pc/tests/test_coding_flow.py` sends the phone's exact JSON-RPC sequence over `McpEndpoint` against a temporary fixture repo (workspace list/open, list, read with `limit`, search, 4 writes, search again, `pc_shell_run`) and asserts the rename landed and a path outside the workspace is refused. `tools/coding-e2e/phone_task.py` drives the device with adb (Coding ▸ pc ▸ Code here, typed task, send, screenshot); `tools/coding-e2e/check_repo.py` judges a real repo (changed files, old name gone, new name present, exit 1 on failure). Guide: `docs/fork/usage-coding.md`. The adb driver and the checker were run only in `--dry-run`/`--help` form so far.
- Not yet clicked: **Terminal**, and **Chat** on an existing local row.
- **Device root flow seen on the phone (2026-12-12, WSA):** Code tab → Device workspaces shows the text-only group headers; with no root it shows "No root folder yet" and a "Set root folder" row. The group "+" opens the Set root folder dialog, **Choose folder** opens the system folder picker, and picking `Mika` set the root to `/storage/emulated/0/Mika` (toast seen). The create form then previewed `/storage/emulated/0/Mika/<name>`. The old test workspace `clipickertest` was removed from the device to give this fresh state.
- **Not finished:** typing a name and pressing **Create** in that form (the emulator's keyboard input did not reach the field), so the child folder under the root is unproven on a device.

## Environment notes

- Windows host, **Git Bash**: POSIX syntax, `/` paths, `netstat -ano` + `taskkill //F //PID`.
- Build entry point: `./gradlew` (wrapper committed). Do not reinitialize the workspace.
- `JAVA_HOME` points at `F:/toolchain/jdk-21`; the project needs 17. Prefix builds with
  `JAVA_HOME="F:/toolchain/jdk-17"`.
- Python: `py -3.12` and `python` (3.12) work; `py -3` is 3.15. Companion tests run under stdlib
  `unittest`.
