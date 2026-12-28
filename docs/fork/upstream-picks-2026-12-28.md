# Upstream picks — `sync/pick-2026-12-28`

Low-risk fixes from upstream `wangzan101/Mika` main after our earlier check.
Branch: `sync/pick-2026-12-28`, started from `fork/base` (`f55f071cf`), which equals
`sync/pick-2026-12-21` at the time.
Upstream reference: `wangzan101/Mika` main `f90bff216` (2026-12-28).

One upstream commit per commit, with `-x`. No rebase or merge.

## Taken (15 commits)

| # | Upstream | Commit on this branch | What it does | Resolution |
|---|---|---|---|---|
| 1 | `a373b0d5f` | `51aebc4fc` | Drop queued replies when a project is deleted | Test conflict: took upstream new tests. Added `discardTextReplies` in `DeskChatOps.kt` (our base did not have it from #1487). |
| 2 | `0e391d394` | `027326f71` | Shared wake lock can retry after a failed acquire | Clean. |
| 3 | `3dfb95a17` | `a938d6f05` | Ignore stale wake lock release callbacks after task recovery | Clean. |
| 4 | `1775070d3` | `fba184645` | Telegram/Discord: reply to voice/file/video with "not supported" instead of dropping the attachment | Clean. |
| 5 | `50e218085` | `376a96718` | Clear the field before retyping when read-back text is wrong | Clean. |
| 6 | `b70762316` | `568eb64bf` | Phone text collect no longer doubles a chat when status lines reorder | Clean. |
| 7 | `6fd205c32` | `5cc5061a3` | Failed chat reply shows the reason under the line | Conflict in `ChatUiState.kt` (kept `liveLine` and added `deskFailureReason`) and test file (took upstream tests). |
| 8 | `c6d6f9df0` | `dd781c7c6` | Keep the latest `phone_collect` round whole during compression | Clean. |
| 9 | `8fbfd9837` | `dca19022f` | Full/half-width normalization for Android 13+ input method read-back | Conflict in `TextInput.kt`: our base has no Android 13+ input method channel yet, so dropped the IME-only block and kept `commitReadback` + test. |
| 10 | `a1da6f0c9` | `e5526d3c3` | Same normalization for three more read-back checks | Clean. |
| 11 | `53e92b731` | `4a95909e3` | Discord: treat `@Mika` + sticker as unsupported attachment | Hand-merged: kept our `inbox.verdict` flow, added `stickers` check. |
| 12 | `f906d0bd9` | `00f854516` | Android 14+ keeps screen readable after screen off; sandbox start failure shows the reason | Hand-merged: kept `Log.w` in `prepare()`, took upstream launch-failure checks and tests. |
| 13 | `e275489cd` | `e46512597` | Calendar preview counts the start hour when catching up past schedules | Clean. |
| 14 | `e0039d776` | `e7e0c4b0b` | Telegram: replies go back to the topic where the message was sent | Hand-merged: kept our older `TelegramChannel.send`/`sendImage` and `TelegramStore` state layout, added `topics`, `lastTopic`, `rememberTopic`, `peerKey` and topic args. |
| 15 | `f90bff216` | `4a53db4cb` | PRoot seccomp acceleration: auto-disable when it cannot start commands | Hand-merged: kept `Log.w` in `prepare()`, added `ProotAcceleration.settle(dirs)` and `MikaLog` import. |

## Skipped (need later upstream core changes)

| Upstream | Why skipped |
|---|---|
| `253980447` | Backup spool cleanup at startup: our base has the older in-memory `BackupEngine` with no `withSpool`/`spoolRoot` and no `StartupChores.kt`. |
| `204a96237` | Password-word secret gate: needs `UiWords`/`UiText` word library that our base does not have. |
| `3c8ae8208` | Trigger result line in the owner chat: needs `availableDeskParent`, `hasRun`, `SCHEDULE_FAILED_RUN_PREFIX` that our base does not have. |

## Checks

- `git diff --check` against `fork/base`: clean except whitespace inside the upstream patch file
  `tools/sandbox/patches/proot-0005-keep-result-of-cancelled-syscalls.patch` (upstream file).
- Local `:core:compileKotlin`: BUILD SUCCESSFUL.
- Local `:app:compileDebugKotlin`: could not finish on the 4 GB VM (JVM killed when heap is
  larger, thrashing when smaller). The push compile workflow checks it on GitHub.

## Not in this branch

- Feature picks (read aloud, custom provider headers, model picker, ChatGPT Business login) are not started.
- These picks are not merged into `fork/base` yet.
