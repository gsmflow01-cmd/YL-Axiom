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
- [~] `[pc-bridge]` Phase 2 (pair a computer from Settings): fork files + seams S4/S5 + Settings
      reachability wired, compile green, flag off by default. Remaining: run `:app:testDebugUnitTest`/
      `:app:lint`, self-review, live phone test.
- [ ] `[pc-bridge]` Phase 2 exit against the real phone: `adb forward tcp:8765 tcp:8765`, token file,
      `py -3 -m mika_pc --check`, then from a desktop MCP client one PC file read, one `pc_shell_run`
      and one `mika_run_task`. The code is built and tested; only the live phone leg is unproven.
      **Before plugging the phone in, run the self-review pass in
      [`conventions.md`](conventions.md) § Testing protocol** — walk the code function to function, simulate
      each branch, compare the wire seam against `McpRpc.kt`, pre-fix, then test.

## Backlog / ideas

- [ ] `[test]` Implement `ForkDeltaTest` (markers ↔ `docs/fork/DELTA.md` both directions) when the
      first seam lands — it is meaningless while everything is `planned`.
- [ ] `[docs]` Read `docs/dev/roadmap.md` fully and align this list with the maintainers' roadmap.

## Known limitations to keep in mind (not tasks)

- A `:core:test` run on this Windows host is red by default (49 failures): POSIX file modes
  (`unix:` view), symlink creation without elevation, and `/bin/sh`. Triage by those three buckets.

- `:core` has 568 tests; a full run is slow. Use `--tests "..."` and `:core:repoTest` deliberately.
- `./gradlew updateReadme` rewrites README generated sections; `ReadmeSectionsTest` enforces sync.
- `app/lint-baseline.xml` freezes existing lint debt — new warnings still fail CI.
- Never edit upstream goldens (`loop-snapshots`, `prompt-surface`) for fork work.
