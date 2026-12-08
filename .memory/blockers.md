# Blockers

Only hard stops and unknowns that would otherwise cost a session to rediscover.
Delete an entry when resolved, and record the resolution in [`log/`](log/).

| # | Blocker | Impact | Next step |
|---|---|---|---|
| 1 | Bearer token was exposed in the original spec files (now archived to `docs/fork/input/` and redacted; nothing was ever committed) | Disk copies held task access to that phone | Rotate the token if it is still valid, then delete this row |
| 2 | Toolchain unconfirmed: JDK 17 and Android SDK presence not checked | Cannot compile `:app`; cannot trust `:core` test results | `java -version`; check `ANDROID_HOME` / `local.properties`; then `./gradlew :core:test` |
| 3 | Fork divergence unknown (upstream remote not configured) | Cannot estimate rebase cost or detect duplicate work | `git remote add upstream …`; `git log --oneline upstream/main..HEAD` |
| 4 | `docs/dev/roadmap.md` unread (exceeds a single read budget) | Todo list is partly inferred, not authoritative | Read in windows; align `todo.md` |
| 5 | Design docs and comments are mostly Simplified Chinese | An English-only session can miss constraints stated only there | Read the matching `docs/dev/` file before changing a subsystem |

## Resolved

_(none yet)_
