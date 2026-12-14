# Upstream picks — `sync/pick-2026-12-14`

Upstream `wangzan101/Mika` is 233 commits ahead of our base `d477ada4e` (v0.1.56 → v0.1.61).
A rebase would touch every fork seam. Instead this branch takes **only the fixes that help our
Coding work**, one upstream commit per commit, with `-x` so `git log` keeps the origin.

Started from `fork/base` at `2ecddde3e` on branch `sync/pick-2026-12-14`. On 2026-12-14 the user
accepted the picks and `fork/base` was fast-forwarded to `e71f65a63` (16 commits) and pushed, so the
picks are now part of the fork base. Nothing was rebased; `2ecddde3e` is still a plain ancestor.

## Taken (15)

| Upstream | What it fixes | Why we want it |
|---|---|---|
| `8892d7e36` | External MCP image MIME with parameters or upper case never reached the vision path | Our Explorer and phone tools send images to the model |
| `6cce2c5f2` | Non-streaming reply accepted `tool_calls` but returned none | Agent steps lost their tools |
| `aa9121ca4` | Backup model waited for the primary model's rate-limit cooldown | Fewer failed steps |
| `8404ce3c4` | Empty SSE `data:` events failed the reply | Gateways send keep-alives |
| `1dceb2871` | Keep-alive lines gave a stuck stream no read timeout | A hung request could block a run |
| `0364d22dc` | Failed package download was deleted | Retry the runtime install without downloading again |
| `503ad40a2` | Oldest turns were dropped with no trace | **Compaction**: trimmed turns stay as a summary tail |
| `46fd75c8b` | Summary exceeded a small model's token budget | Compaction works on small models too |
| `96163ebd2` | Model catalog stale | New models selectable (data only) |
| `3cee235a0` | `RunStore` in-flight guard was per instance; each task made a new one | Run records survive cleanup |
| `0f7d4693e` | Child-run ledger changed memory before disk | No phantom records after a failed write |
| `970e97043` | Delivery ledger trimming cut receipts a recovery needed | No re-sent old results |
| `c520ab361` | Sub-agent images were sent in their original format (WebP) | Sub-agents can read images |
| `eb6439c33` | Front desk said "I'll do it" and started nothing | One retry, then it must dispatch or say it did not |
| `9cfc12c2c` | "ok" / "start" after a question was read as chat | A short yes starts the task |

## Not taken, and why

| Upstream | Why not |
|---|---|
| `7e2a24a35`, `72ca48545` provider catalog and key pages | New settings screens; touches `SettingsScreen`, `MikaApp`, `MainActivity`. Not needed for Coding. |
| Phone setup guide, permissions page (`c46a9ec7d`, `72ca48545`) | We do not use the phone-click path. |
| Sidebar and settings rewrites (`adb221214`, `51172e857`, `622806ac5`, `3c26ea8de`) | `ChatDrawer` and `ChatWithDrawer` are our biggest seams. |
| Channels, calls, voice, SMS, mini-apps, browser P0 | Not our area. |
| Removal of autonomy mode, token budgets, saved lists | Our tree never used them; removing them is churn. |
| `91d5c8d7e`, `735c32f0c`, `aad84e088` scheduled-task handoff | Scheduled tasks, not Coding runs. Can be picked later. |

## Conflict notes

Only `core/src/test/resources/prompt-surface/sizes.txt` conflicted, every time, and only in the
`feedback` / `roles` byte counts: our fork adds prompt text, so upstream's numbers cannot match ours.
Resolution: keep our side, run
`./gradlew :core:test --tests '*PromptLayoutTest*' -PupdateSnapshots`, amend the commit.
This is the one place where an upstream golden is regenerated for the fork. `roles.txt` was not
touched by these picks.

## Checks

- `:core:test` → 5346 tests, 49 failed, all in the sandbox/permission classes that are red on this
  Windows host by default (see `.memory/todo.md`). None of the picked test classes failed.
- `:app:testDebugUnitTest --tests '*RunStoreTest' --tests '*RunRecoveryTest' --tests '*FileChildRunStoreTest'`
  → 47 tests, 7 failed, all on `renameTo` over an existing file: Windows refuses it, Linux and Android
  replace the file. Not a code fault, and not seen on the phone.
- `:app:assembleDebug` → BUILD SUCCESSFUL.
- Not seen: the app on the phone with these picks.

## Later

A full rebase onto `upstream/main` is still possible: this branch is ordinary commits on top of
`fork/base`, so `git rebase upstream/main` from `fork/base` remains the alternative.
