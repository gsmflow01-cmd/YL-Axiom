# .memory — resume context for this project

Purpose: anyone (human or agent) opening this repository cold should understand the project and
resume work in a few minutes, instead of re-reading 88k lines of Kotlin.

This folder is **hand-maintained Markdown**. It is not generated, not a cache, and not a place for
secrets or large dumps.

## Read in this order

| # | File | Why |
|---|---|---|
| 1 | [`state.md`](state.md) | What is true right now: versions, what was verified, what is not |
| 2 | [`todo.md`](todo.md) | What is being worked on / what is next |
| 3 | [`blockers.md`](blockers.md) | Hard stops and unknowns that will waste your time if ignored |
| 4 | [`project.md`](project.md) | What Mika is, module split, execution pipeline, where the code lives |
| 5 | [`conventions.md`](conventions.md) | Build/test commands, code and docs conventions, gotchas |
| 6 | [`decisions.md`](decisions.md) | Why the structure is the way it is (append-only) |
| 7 | [`log/`](log/) | Dated session history, newest first |

Read 1–3 always. Read 4–6 before changing code. Read `log/` when you need recent history or
"why did this change".

## Update rules

Keep it cheap or it will rot. Update at the **end** of a working session, not continuously.

- **`state.md`** — rewrite the snapshot: versions, changed areas, checks actually run, checks not run.
  Keep it short; history belongs in `log/`.
- **`log/YYYY-MM-DD.md`** — append-only for that day. One file per day. What was asked, what was
  done, what was verified, what was left. Newest date = most recent work.
- **`todo.md`** — only real, actionable items. When an item is done, delete it and let the log keep
  the record. Mark the owner/area if it is not the main line.
- **`blockers.md`** — only things that stop work or that you would otherwise rediscover the hard way.
  Delete entries once resolved (note the resolution in the log).
- **`decisions.md`** — append-only. Never rewrite an old entry; add a new one that supersedes it.
- Never write API keys, tokens, signing passwords, or the content of `.env` / keystore files here.
- Never paste large file contents or generated output; link the path instead.

## File map

```
.memory/
  README.md        this file: protocol + read order
  state.md         current snapshot (rewritten each session)
  todo.md          open work items
  blockers.md      hard stops and unknowns
  project.md       overview: product, modules, pipeline, layout, scale
  conventions.md   commands, code/docs conventions, gotchas
  decisions.md     append-only decision log
  log/
    YYYY-MM-DD.md  dated session entries
```

## Scope

`.memory/` documents **this repository (Mika)**. It is not a second README: user-facing docs stay in
`docs/`, design notes in `docs/dev/`, and change proposals in `openspec/`. When this folder and the
code disagree, **the code wins** — fix the memory.
