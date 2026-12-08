# Blockers

Only hard stops and unknowns that would otherwise cost a session to rediscover.
Delete an entry when resolved, and record the resolution in [`log/`](log/).

| # | Blocker | Impact | Next step |
|---|---|---|---|
| 1 | Bearer token was exposed in the original spec files (now archived to `docs/fork/input/` and redacted; nothing was ever committed) | Disk copies held task access to that phone | Rotate the token if it is still valid, then delete this row |
| 4 | `docs/dev/roadmap.md` unread (exceeds a single read budget) | Todo list is partly inferred, not authoritative | Read in windows; align `todo.md` |
| 5 | Design docs and comments are mostly Simplified Chinese | An English-only session can miss constraints stated only there | Read the matching `docs/dev/` file before changing a subsystem |

## Resolved

| # | Was | Resolution |
|---|---|---|
| 2 | Toolchain unconfirmed | JDK 17 at `F:/toolchain/jdk-17`, SDK at `F:/toolchain/android-sdk`, Gradle 8.11.1 runs with `JAVA_HOME=jdk-17`. Running `:core:test` is still open (`todo.md`). |
| 3 | Fork divergence unknown | `upstream` remote added and fetched: the fork had 0 own commits and was 20 behind. `main` fast-forwarded to `upstream/main` (`d477ada4e`). |
