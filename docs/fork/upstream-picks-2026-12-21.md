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
