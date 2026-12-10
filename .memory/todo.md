# Todo

Open work items only. Done items are deleted; the record lives in [`log/`](log/).
Tag the area so a new session knows where to look.
Plan these serve: `docs/design/plans/2026-12-08-pc-bridge-and-fork-layer.md`.

## Now

- [~] `[security]` Phase 0: token redacted in the archived specs (`docs/fork/input/`) and the
      originals are out of the repo root. Remaining: rotate the token if it is still valid (needs
      `mika connect` against the phone), then close this.
- [ ] `[build]` `:core:test` now runs: 5288 tests, 49 failed — all Windows-host (POSIX modes,
      symlinks, `/bin/sh`). `:core:repoTest` is green. Open question: accept the Windows gaps as
      machine-only, or is the fork expected to stay green on Windows? Decide before the next seam.
- [ ] `[build]` `:app` has never been built here: `:app:assembleDebug` → `:app:testDebugUnitTest` →
      `:app:lint`. Do it before the first upstream-file seam (S1–S5) lands, not after.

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
- [ ] `[coding]` Clone-from-Git is a hint the agent runs (`git clone --depth 1 <url> .`), not a
      create-time action. Decide whether to run it directly and show progress in the dialog.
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

## Backlog / ideas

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

- `:core` has 568 tests; a full run is slow. Use `--tests "..."` and `:core:repoTest` deliberately.
- `./gradlew updateReadme` rewrites README generated sections; `ReadmeSectionsTest` enforces sync.
- `app/lint-baseline.xml` freezes existing lint debt — new warnings still fail CI.
- Never edit upstream goldens (`loop-snapshots`, `prompt-surface`) for fork work.
