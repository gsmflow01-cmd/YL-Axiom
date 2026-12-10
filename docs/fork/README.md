# Fork discipline

This repository is a fork of upstream `wangzan101/Mika` that carries its own additions.
These rules exist so an upstream update never costs a day of archaeology: everything we add must be
re-appliable, greppable, and deletable in one commit.

Plan that these rules serve: [`docs/design/plans/2026-12-08-pc-bridge-and-fork-layer.md`](../design/plans/2026-12-08-pc-bridge-and-fork-layer.md).
Ledger of actual changes: [`DELTA.md`](DELTA.md).

## Branch model

One long-lived branch per role, so an upstream rebase touches one place and a feature branch never
carries upstream churn in its diff.

| Branch | Role | How it moves |
|---|---|---|
| `main` | mirror of upstream, no fork commits | only `git merge --ff-only upstream/main` |
| `fork/base` | the fork foundation: `AGENTS.md`, `.memory/`, `docs/fork/`, our plans | rebased onto `upstream/main`; the only branch that meets upstream |
| `fork/<area>` | one concern per branch (`fork/pc-bridge`, `fork/workspace-tools`, …) | branched from `fork/base`, rebased onto `fork/base`, then dropped into `fork/base` when done |
| `sync/upstream-YYYYMMDD` | scratch branch for an upstream rebase | never merged; deleted after `fork/base` is updated |

Rules that make the merges cheap:

1. Never commit on `main`; it is only ever fast-forwarded to `upstream/main`.
2. Start every work branch from `fork/base`, never from `main` — `main` may be ahead of the
   foundation and the difference would show up as noise in the branch diff.
3. Rebase a work branch onto `fork/base` (`git rebase fork/base`), then fast-forward the base
   (`git merge --ff-only fork/<area>`). No merge commits — rule 6 below.
4. A work branch must be deletable without touching `fork/base`: that is the same
   "new file over an edit, dark by default" rule, applied to history.

## Remotes

```bash
git remote add upstream https://github.com/wangzan101/Mika.git   # once
git fetch upstream
git log --oneline upstream/main..HEAD      # what is ours
```

## Syncing

```bash
git switch -c sync/upstream-$(date +%Y%m%d) fork/base
git rebase upstream/main
./gradlew :core:test --tests "*ForkDeltaTest*"
# then: fast-forward fork/base to the rebased branch and delete the scratch branch
git switch fork/base && git merge --ff-only sync/upstream-$(date +%Y%m%d)
git branch -d sync/upstream-$(date +%Y%m%d)
git switch main && git merge --ff-only upstream/main
```

Rebase, never merge. Our work stays a short ordered series so `git rebase --onto` can replay it.
Rebase on a schedule even when there is nothing to integrate — a small delta rebases in minutes, a
stale one takes a day.

## Rules

1. **New file beats an edit.** A new file cannot conflict.
2. **One concern per file**, roughly ≤ 300 lines. Deletable in one commit.
3. **Mark every added line in an upstream file.** `// FORK(<area>): <why>` in Kotlin,
   `# FORK(<area>): <why>` in Python, `<!-- FORK(<area>): <why> -->` in Markdown.
   Conflict resolution is then "keep both sides, the markers tell you which side is ours".
4. **Register, do not restructure.** Add a row to an existing table; do not reshape the table.
5. **Dark by default.** Fork behavior sits behind `ForkFeatures`, default `false`.
6. **Ledger or it did not happen.** Every touched upstream file gets an entry in `DELTA.md`.
7. **Never modify upstream test fixtures or goldens** (`loop-snapshots`, `prompt-surface`). Add our
   own tests instead; regenerate goldens only if the change is genuinely upstream's business.

## Marker convention

```
FORK(pc-bridge)     PC bridge / workspace remote tooling
FORK(security)      hardening that upstream has not taken
FORK(ui)            fork-only screen or route
```

`grep -rn "FORK(" --exclude-dir=build --exclude-dir=.git` must return exactly the lines listed in
`DELTA.md`. `ForkDeltaTest` enforces both directions: no unlisted marker, no stale entry.

## Deleting our delta when upstream catches up

1. Upstream ships an equivalent → remove our seam file(s) and the marker lines.
2. Remove the `DELTA.md` entry and the flag branch.
3. Keep the test that proves the behavior still works, re-pointed at the upstream implementation.
4. Record the removal in `.memory/log/` with the upstream commit range.

## What lives where

| Kind | Location |
|---|---|
| PC-side companion | `companions/mika-pc/` (new top-level component, no upstream edits) |
| Android adapters | `app/src/main/java/com/wangzan101/mika/fork/` |
| Coding UI | `app/.../fork/ui/CodingSidebar.kt` (Code tab), `CodingProjectDialog.kt`; store and prompts in `app/.../fork/coding/` |
| Pure logic + tests | `core/src/main/kotlin/com/wangzan101/mika/core/fork/` |
| Test automation | `companions/mika-pc/tests/` (PC half), `tools/coding-e2e/` (phone run + result checker) |
| Usage guides | `docs/fork/usage-coding.md` |
| Plans | `docs/design/plans/` |
| Archived superseded specs | `docs/fork/input/` (kept for reference; the plan is the authority) |
| Change proposals | `openspec/changes/<name>/` |
