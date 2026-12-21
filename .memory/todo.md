# Todo

Open work items only. Done items are deleted; the record lives in [`log/`](log/).
Tag the area so a new session knows where to look.
Plan these serve: `docs/design/plans/2026-12-08-pc-bridge-and-fork-layer.md`.

## Now

- [ ] `[fork]` Start upstream port plan Phase 1 on `sync/pick-2026-12-21` from `fork/base`:
      `18e5180d5`, `c6a1aec96`, `6541b96cc`, backup fixes (`e175c9889`, `f864dd24a`, `8cf02090a`,
      `db66393e1`), `9afcf4a86`, `6b6fb2ebe`. Plan: `docs/fork/port-plan-2026-12-21.md`.

- [ ] `[build]` Run `:app:assembleDebug`, `:app:testDebugUnitTest` and `:core:test` on the Windows
      toolchain or CI for the 2026-12-18 full brand pass (resources, Kotlin UI strings, icon/logo,
      updated tests). Not run here: this VM has no JDK or Android SDK.
- [ ] `[brand]` On the phone, check the new YL Axiom icon/mark, notification icon and the About /
      settings / capsule screens. Remaining "Mika" text is internal (prompts, tool hints, storage
      paths, URLs, resource keys); see `.memory/brand-rename.md`.
- [ ] `[build]` After the app id/signing commit is pushed, install the `com.ylaxiom.app` APK once,
      then confirm a second Action build installs as an update over it without uninstall.
      (The first workflow run built the APK; user reported `Action build done` 2026-12-18.)
- [~] `[security]` Phase 0: token redacted in the archived specs (`docs/fork/input/`) and the
      originals are out of the repo root. Remaining: rotate the token if it is still valid (needs
      `mika connect` against the phone), then close this.
- [ ] `[build]` `:core:test` now runs: 5288 tests, 49 failed — all Windows-host (POSIX modes,
      symlinks, `/bin/sh`). `:core:repoTest` is green. Open question: accept the Windows gaps as
      machine-only, or is the fork expected to stay green on Windows? Decide before the next seam.
- [ ] `[build]` The Linux dev VM has no JDK 17 or Android SDK; run `:app:assembleDebug`,
      `:app:testDebugUnitTest` and `:app:lint` on the Windows toolchain (or CI) for new app
      changes. Windows builds were proven on 2026-12-14 (`:app:assembleDebug` BUILD SUCCESSFUL).

## Next — PC bridge plan

- [x] `[pc-bridge]` Phase 1 (PC serves its workspaces) complete and committed (`f955cc0ee`):
      workspace registry, per-workspace file/shell tools, token-gated LAN listen. 95 tests green.
- [ ] `[plan]` Decide the four open questions in §6 of the plan (phone→PC reach; Route vs chat mode;
      ship `companions/mika-pc` or keep local; fixed 8766 vs random loopback).
- [ ] `[branch]` Keep the layout honest: work branches start from `fork/base`, rebase onto it, then
      fast-forward it (`git merge --ff-only`). `main` is upstream-only and never committed on.
- [ ] `[spike]` Phase 1: attach Desktop Commander to Mika's existing MCP client list, run one PC file
      read + one PC command from a phone task, record latency/failures in `docs/experience/`.
      **If this suffices, phases 3–4 are unnecessary.**
- [ ] `[fork]` Test one real rebase before code exists: `sync/upstream-YYYYMMDD` → `rebase
      upstream/main` → `merge --ff-only` into `fork/base`. (Remote + fetch are done.)
- [~] `[pc-bridge]` Phase 2 (pair a computer from Settings): flag now **on**, APK installed. Fixed
      after the first phone attempt: URL without `/mcp` (404), no visible saved entry after Save.
      Remaining: see the screen on the phone (`Connected: N tools`, restart, token masked).
      Checklist: `docs/fork/manual-test-phase2.md`.
- [ ] `[pc-bridge]` `pc_shell_run` with an unknown `workspace` returns a raw `OSError` message
      ("no such file or directory: <root>\<name>") instead of refusing the name. The plan says a
      missing workspace is refused by name. Fix in `workspaces.py`/`workspace.py` + one test.
- [x] `[pc-bridge]` Phone leg over Wi-Fi (2026-12-09): 401/429 auth, 25 phone tools, 35 tools on
      `mika_pc`, PC workspace + file + shell, and one `mika_run_task` that answered `pong`.

## Coding path

- [ ] `[coding]` Calibrate `tools/coding-e2e/phone_task.py` on the phone: the flow is now swipe ▸
      Code ▸ `New chat in <workspace>`; text and label taps come from `uiautomator dump`, the input
      box and send button are still coordinates. Not run on a device yet.
- [ ] `[coding]` A device workspace cannot use an arbitrary phone folder as its root: the sandbox
      binds no `/storage`. Fix needs a sandbox bind of granted folders (SAF), then a folder picker.
- [x] `[coding]` Clone-from-Git at create: `ChatWithDrawer` clones before the chat, rolls the
      folder/project/row back on failure, and `CodingProjectDialog` shows `coding-clone-log`.
      Fixed 2026-12-14: the marker file and `--link2symlink` (DELTA S27) were the two faults; the
      user then cloned a real repo by hand in the app and it worked.
- [x] `[coding]` Git / Explorer as full screens: `CodingFullScreen` + `CodingExplorerScreen`
      (`fork/ui/CodingScreens.kt`), `GitSheet(fullScreen = true)`, and two ⋯ menu rows in a code
      chat (`chat-menu-git`, `chat-menu-explorer`). Built only; not looked at on a device yet.
- [x] `[coding]` Conflict hand-off: `GitSheet` shows `ConflictCard` and "Ask Mika to fix the
      conflict" sends the prompt into the open chat; `pull` now runs with `--rebase --autostash`.
- [x] `[ui]` `MikaDialog` now uses the app surface/radius/insets instead of the Material dialog
      box, so every form (new workspace, Git, rename) shares one look.
- [ ] `[coding]` Delete a coding workspace from the Code tab: the upstream project menu deletes the
      project and folder, but the `CodingWorkspaceStore` row stays. Remove the row on project delete.
- [ ] `[i18n]` The Code tab strings are English literals (`CodingSidebar`, `CodingProjectDialog`).

- [ ] `[pc-bridge]` Fix the two costs the `zclaw` run showed: say in `CodingPrompt.remoteHint` to
      pass `limit` on big files (62 steps for a 5-file rename), and make `pc_write_file` keep the
      file's own line endings (it writes LF into a CRLF repo).
- [ ] `[test]` Run `tools/coding-e2e/phone_task.py` against the real phone once, end to end, and
      record the result in `docs/fork/manual-test-phase3.md`. Only `--dry-run` has run so far.
- [ ] `[test]` Wire `CodingPrompt.TEXT` into the agent system prompt, then the hint is not typed
      text but a real instruction; `test_coding_flow.py` stays valid either way.

## Next — Git / GitHub (plan 2026-12-12)

Plan: `docs/design/plans/2026-12-12-git-github-login.md`. Seams S15–S18 are `planned` in `DELTA.md`.

- [x] `[git]` Written (backend): `core/fork/git/` — `GitStatusParser`, `GitShellPolicy`, `GitPlan` + 21 tests.
- [x] `[git]` Written (app): `GitLoginStore` (KeyCipher), `GitHubApi` (verify, device flow, PR), `AndroidGit`
      (status/diff/log/commit/push via the sandbox, askpass deleted after every push), `GitSheet` panel,
      `Git` row in each device workspace.
- [x] `[git]` Permission seam S19: `run_command` asks for `git push`/`pull`/`fetch`, refuses-by-ask for
      force push, `reset --hard`, `clean -f`, `branch -D`.
- [ ] `[git]` Device-code login has no UI yet: `GitHubApi.startDeviceFlow`/`pollDeviceFlow` exist, the
      panel only offers a PAT, and `client_id` is not in `BuildConfig`.
- [x] `[git]` Wired into the agent: `core/fork/git/GitTools.kt` (`git_status`, `git_diff`, `git_log`,
      `git_show`, `git_branch`, `git_commit`, `git_switch`, `git_push`, `git_pull`) over `GitPort`,
      `GitCapability` + one row in `TaskTools.kt` (S16) and one argument in `RunToolStage.kt` (S20).
      `git_push`/`git_pull` ask every time; the sandbox port adds the login for those two calls only.
      Still behind `ForkFeatures.git`, **currently false**: flip it to `true` to test on the phone.
      Not run on a device yet.
- [ ] `[git]` The `git_*` tools are not in `allTools()`, so `knownTools()` and run-record scoring do
      not know them, and their descriptions are inline English, not `prompts/tools/*.md` (adding a
      file there changes the `prompt-surface/sizes.txt` golden, which fork rules forbid).
- [ ] `[git]` Branch flow is a button in the panel; it is not yet automatic at task start
      (`RunPrepStages` seam).
- [ ] `[git]` Remote PC workspaces have no Git panel (`pc_shell_run` only).
- [ ] `[git]` PR helper exists (`GitHubApi.openPullRequest`) but no UI calls it.
- [ ] `[test]` No device run: the sandbox needs ARM64 (WSA x86_64 cannot run PRoot). `:app:compileDebugKotlin`
      is the only check so far; the panel was never opened and no push was ever attempted.
- [ ] `[plan]` Answer the six open questions in §14 of the plan (client_id, panel placement, default
      checkpoint on/off, remote git, multiple remotes, fine-grained scope check).

## Backlog / ideas

- [ ] `[coding]` Recorded idea only: **fastshell** (Rust in-process shell) as a fallback backend for
      devices where PRoot cannot run (x86_64/WSA, low space, failed install). Review, sizes, limits
      and why it is not a PRoot replacement: `docs/fork/idea-fastshell.md`. Not scheduled.
- [ ] `[test]` Implement `ForkDeltaTest` (markers ↔ `docs/fork/DELTA.md` both directions) when the
      first seam lands — it is meaningless while everything is `planned`.
- [ ] `[docs]` Read `docs/dev/roadmap.md` fully and align this list with the maintainers' roadmap.
- [ ] `[pc-bridge]` USB leg on the real phone: `adb forward tcp:8765 tcp:8765` gave an empty reply;
      find out why before the USB instructions are documented as working.
- [ ] `[pc-bridge]` `PairComputerScreen` strings are English literals, not through `app/.../i18n/`
      (12 languages). Add them before the flag can go on by default.

## Known limitations to keep in mind (not tasks)

- A `:core:test` run on this Windows host is red by default (49 failures): POSIX file modes
  (`unix:` view), symlink creation without elevation, and `/bin/sh`. Triage by those three buckets.
- `:app:testDebugUnitTest` also has Windows-only red: any test that writes a file twice through
  `AtomicFiles.Move.Rename` fails, because Windows `renameTo` refuses an existing target. Seen on
  `RunStoreTest`, `FileChildRunStoreTest`, `RunRecoveryTest` (7 tests). Android is fine.

- `:core` has 568 tests; a full run is slow. Use `--tests "..."` and `:core:repoTest` deliberately.
- `./gradlew updateReadme` rewrites README generated sections; `ReadmeSectionsTest` enforces sync.
- `app/lint-baseline.xml` freezes existing lint debt — new warnings still fail CI.
- Never edit upstream goldens (`loop-snapshots`, `prompt-surface`) for fork work.
