# Upstream picks — `sync/pick-2026-12-21`

Phase 1 of the compatible port plan (`docs/fork/port-plan-2026-12-21.md`).
Branch: `sync/pick-2026-12-21`, started from `fork/base` at `11416d614`.
Upstream reference: `wangzan101/Mika` at `04a31fa6e` (v0.1.71).

One upstream commit per commit, with `-x`. No rebase or merge.

## Taken (9 commits)

| # | Upstream | Commit on this branch | What it does | Resolution |
|---|---|---|---|---|
| 1 | `18e5180d5` | `bdc6367fe` | Send `prompt_cache_key` (conversation session id) on Chat Completions and Responses requests | Hand-merged: our base has `onKeyRejected` and no `KeyLedger`; kept `onKeyRejected` and budget check, added `promptCacheKey`. |
| 2 | `c6a1aec96` | `cb642c916` | Vision locator accepts cheap tree evidence; fewer vision calls | Clean. |
| 3 | `6541b96cc` | `801728820` | Model-group check, screenshot routing and detail-page switch respect the vision override | Clean. |
| 4 | `e175c9889` | `5e35bfed6` | Backup over 128 MB says it exceeded the limit and keeps the picked file | String conflicts in 13 locales: kept YL Axiom text, added new `backup_import_too_large` in each locale. |
| 5 | `f864dd24a` | `7393f967f` | Import reloads settings so "Close" no longer writes old values back | Clean. |
| 6 | `8cf02090a` | `e47fa3bf4` | Confirm before backup overwrites prefs; recover damaged prefs | Clean auto-merge; new strings carry no Mika brand. |
| 7 | `db66393e1` | `e1a9693dd` | Restore backups whose filename contains consecutive dots | Clean. |
| 8 | `9afcf4a86` | `457fac2ea` | Confirmation card gets "Allow for this task"; same action type is not asked again in this task | Auto-merged clean; brand lines kept. |
| 9 | `6b6fb2ebe` | `16cc52461` | MCP persistent notification loses port, remote note and Close button; only the running line stays | Hand-merged: dropped `values-ug` / `values-b+ug+Latn` files; removed 4 old notice strings and `relay_notif_body`; set `mcp_notif_title` to localized **YL Axiom** text; kept fork strings in `strings_mcp.xml`. |

`96163ebd2` (model catalog `#1281`) was already in `fork/base` as `519500342`; not picked again.

## Checks

- `git diff --check` against `fork/base`: clean.
- XML parse of all `app/src/main/res/values*/strings*.xml`: 0 errors.
- `python3 -m unittest discover -s tools/i18n -v`: 13/13 OK.
- Brand: removed YL Axiom lines are only the deleted obsolete notification strings; added visible
  strings use YL Axiom in all 13 locales.
- Not run: Gradle/Kotlin build, `:core:test`, `:app:testDebugUnitTest`, `:app:lint`, CI, device.

## Not in this branch (next steps)

- Load "Allow for this task" and the MCP notice changes on the phone.
- Phase 2 (scheduled tasks, channels, Android 16) and Phase 3 (liquid glass UI) are still open in
  the port plan. `fork/base` is not changed yet.

---

# Phase 2 — scheduled tasks, channels, Android 16 (applied on same branch)

Upstream reference same `04a31fa6e`. Added after Phase 1. Extra upstream commits were picked as
dependencies where a listed pick needed code that our older base did not have.

## Scheduled tasks (2a)

| Upstream | Commit on branch | Notes |
|---|---|---|
| `744486a9f` | `6eb570e88` | Kept our golden `core/src/test/resources/prompt-surface/sizes.txt` (upstream pick touches it). |
| `d61cab98d` | `549ee0acd` | `storable()` not in base yet: kept `updated.withConditionHistoryFrom(previous)`, no `storable()`. |
| `40f1bef8c` (dependency) | `3f7480e01` | Calendar edit schedule preservation; needed by the picks below. |
| `c05b85b86` | `39387fafe` | Clean. |
| `604fcd6c6` | `6d77847a5` | Clean. |
| `c50818ff7` | `652557c56` | Hand-merged: `strings_plans.xml` in 13 locales reset to HEAD + only the 2 new keys; ug folders dropped; `SystemPermissions` absent, used `NotificationManager` checks; `TriggerRuntime.recoverActive` merged our structure with `sendingReminders` and `Dispatched` check; tests that need later upstream APIs dropped (`directCardShown` test); `PlatformEditorDialogTest` new test kept. |

## Channel fixes (2b)

Clean picks (`-x`): `d1eba7e15`, `72b77f98e`, `8ffad65c9`, `7b4bb10df`, `f102d7007`,
`4f879f7c6`, `411e8ad71`, `ffbec5962`, `5270134d5`. `c44beeb96` hand-merged: added `storable()`
helper and used `updated.storable()`. `874403103`, `6368a3737`, `d2db0a96c`, `814b015b9`,
`c66e9c299`, `33a134637` clean. `e827d3158`: kept `docs/dev/architecture.md` Slack wording, merged
the pagination sentence. `4ba0c7e6d`: took upstream 10-image lines with YL Axiom brand in 13
locales; ug folders dropped.

## Android 16 / accessibility (2c)

- `01f41c16a` -> `5753e4f07`: merged `userOff` with our `allowed`/`paused`/`active` seams.
- `f4c4fafed` -> `5bdc71c9c`: clean.
- `1db9e3a95` -> `05866d651`: clean auto-merge; `SelfCheckDeviceTest` kept our base version because
  upstream test needs `selfcheck_screen_off_no_lock` string not in our base.

## Workflow change

- `.github/workflows/fork-compile.yml` (new): on push to `fork/**` and `sync/**` runs
  `:core:compileKotlin` and `:app:compileDebugKotlin` only.
- `.github/workflows/fork-debug-apk.yml`: now `workflow_dispatch` only (manual APK build).

## Phase 2 checks

- `git diff --check`: clean. XML parse of all strings: 0 errors. i18n tests 13/13 OK.
- Not started: Phase 3 (liquid glass UI) — planned hand-port on `fork/ui-glass`, followed by the
  compile check in CI.
