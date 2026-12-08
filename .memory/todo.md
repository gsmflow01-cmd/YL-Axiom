# Todo

Open work items only. Done items are deleted; the record lives in [`log/`](log/).
Tag the area so a new session knows where to look.
Plan these serve: `docs/design/plans/2026-12-08-pc-bridge-and-fork-layer.md`.

## Now

- [~] `[security]` Phase 0: token redacted in the archived specs (`docs/fork/input/`) and the
      originals are out of the repo root. Remaining: rotate the token if it is still valid (needs
      `mika connect` against the phone), then close this.
- [ ] `[build]` Confirm the toolchain: JDK 17 + Android SDK present; `./gradlew :core:test` passes.
      Record the outcome in `state.md`.

## Next — PC bridge plan

- [ ] `[plan]` Decide the four open questions in §6 of the plan (phone→PC reach; Route vs chat mode;
      ship `companions/mika-pc` or keep local; fixed 8766 vs random loopback).
- [ ] `[spike]` Phase 1: attach Desktop Commander to Mika's existing MCP client list, run one PC file
      read + one PC command from a phone task, record latency/failures in `docs/experience/`.
      **If this suffices, phases 3–4 are unnecessary.**
- [ ] `[fork]` `git remote add upstream https://github.com/wangzan101/Mika.git` + first fetch, so an
      actual rebase can be tested before code exists.

## Backlog / ideas

- [ ] `[test]` Implement `ForkDeltaTest` (markers ↔ `docs/fork/DELTA.md` both directions) when the
      first seam lands — it is meaningless while everything is `planned`.
- [ ] `[docs]` Read `docs/dev/roadmap.md` fully and align this list with the maintainers' roadmap.

## Known limitations to keep in mind (not tasks)

- `:core` has 568 tests; a full run is slow. Use `--tests "..."` and `:core:repoTest` deliberately.
- `./gradlew updateReadme` rewrites README generated sections; `ReadmeSectionsTest` enforces sync.
- `app/lint-baseline.xml` freezes existing lint debt — new warnings still fail CI.
- Never edit upstream goldens (`loop-snapshots`, `prompt-surface`) for fork work.
