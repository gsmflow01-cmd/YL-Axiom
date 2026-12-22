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

---

# Phase 3 — liquid-glass UI (step 1: engine, applied on same branch)

Upstream reference same `04a31fa6e`. Branch `sync/pick-2026-12-21`.

## Step 1 — glass engine (`ec6c2d662` -> `9de4eac58`)

| Upstream | Scope | Resolution |
|---|---|---|
| `ec6c2d662` | Unified liquid-glass engine: new `ui/components/Glass.kt`, `RefractionShader.kt`, `Surfaces.kt`, `Theme.kt`; 14 files | Hand-merged on our base (which is before the upstream sidebar/glass work). |

What we took:
- `Glass.kt` (Haze-backed `MikaGlass`, `GlassMaterial`, `LocalGlassHaze`, `LocalGlassBackdrop`),
  `RefractionShader.kt`, `Theme.kt` provides `LocalGlassHaze`, `Surfaces.kt` (`PageBackground`
  haze source, `cardSurface` glass, `GlassBar`/`GlassSurface` on `MikaGlass`),
  `ScrollToBottom.kt`, `VoiceHold.kt`, `CapsuleChatCard.kt`, `UpdateGlassSurface.kt` (shader moved
  to `RefractionShader.kt`).
- `ChatComposer.kt`, `ChatMoreMenu.kt`, `ChatScreen.kt`, `DeskTray.kt`: only `backdrop: GlassBackdrop?`
  became `haze: HazeState?`; our fork args (`ChatMoreMenu` `onNew`/`onGit`/`onExplorer`, `DeskTray`,
  the project pill, the scroll-to-bottom padding) are kept. We do not have `DeskPill`/`DeskTaskParts`.

What we did differently:
- Dropped `DrawerGlass.kt` from the pick: it belongs to the sidebar redesign, which is not ported
  yet. Our base has no `DrawerGlass.kt`.
- Added `haze = "1.2.2"` to `gradle/libs.versions.toml`, `implementation(libs.haze)` to
  `app/build.gradle.kts`, a Haze entry to `licenses/THIRD_PARTY_NOTICES.md`, the Haze entry to
  `LicensesScreen.kt` and `licenses_note_haze` in 13 locales (English text says "surfaces across
  the app", not the sidebar).
- Kept `GlassBackdrop` / `rememberGlassBackdrop` / `glassSource` in `Surfaces.kt`; `MainActivity`
  and `UpdateGlassSurface` still use them for the update capsule.

Local checks (2026-12-22, VM with JDK 17 + Android SDK):
- `:app:compileDebugKotlin` BUILD SUCCESSFUL.
- `:app:testDebugUnitTest --tests DrawerScrollTest/DeskTaskItemsTest/ChatCopyTest/LicensesTest`:
  32 tests, 1 failed first (LicensesTest missing Haze entry) -> fixed, `LicensesTest` 4/4 passes.
- XML parse of all `values*/strings*.xml`: 0 errors.
- Not run: `:app:assembleDebug`, `:core:test`, `:app:testDebugUnitTest` (full), androidTest, device.

Still open in Phase 3: sidebar/drawer (`51172e857` + `a8e44fe35`, `ce863c1f9`, `358d90596`),
sidebar entries (`cc1d84457`), settings home (`d3025b546`), empty chat (`8f6a75fc3`).

## Step 2 — sidebar redesign (`51172e857`, `a8e44fe35`, `ce863c1f9`, `358d90596`)

Applied on the same branch after the engine:

| Upstream | Commit on branch | Notes |
|---|---|---|
| `51172e857` | `e820fa2bc` | Feature list (`DrawerNav.kt`), floating glass bottom bar (`DrawerGlass.kt`), header with settings gear, `DrawerShortcuts.kt` removed, settings index/strings. |
| `a8e44fe35` | `87d6bdf9c` | Masthead: squircle logo, `SquircleShape` in `Logo.kt`, glass settings button. |
| `ce863c1f9` | `dfb69beab` | Search field / new-chat white glass. |
| `358d90596` | `a458514df` | Settings moves to the bottom-right next to search, new chat to the top-right. |

Fork and base resolutions:
- `ChatDrawer.kt`: upstream body kept; Code tab seam re-added (`codeTab`/`onCodeTab`/`codingSlot`, `CodingModeSwitch`, Code tab replaces the chat list only) and the masthead wordmark is `ForkBrand.NAME`.
- `ChatWithDrawer.kt`: keeps `onPersonal`; adds `onMiniApps`/`onFiles`/`onSavedTasks` callbacks. `MainActivity` wires `onMiniApps` and `onFiles`; `onSavedTasks` opens Settings home for now (no direct `Route.Recommendations`).
- `DrawerStyles.kt`: backported the size constants from upstream `91d033a9d` (`DrawerEdge`, `DrawerTextLine`, `DrawerRowOuter`, `DrawerBottomHeight`, ...) that the ported drawer files use.
- Upstream `UpdateButton` (from `3db8acd39`, not picked) is not added; the header shows the new-chat glass button only.
- Settings home keeps our older group layout (`settings_capabilities`); upstream `settings_connections` / `SYSTEM` path / duplicate sidebar entries in `SettingsSearchIndex` were not taken because our settings pages still list plans/files/memory rows. `settings_path_sidebar` string was not kept (unused).
- Fixed the duplicated `haze` catalog alias / build dependency and duplicate `licenses_note_haze` string entries from overlapping picks.

Local checks (2026-12-22):
- `:app:compileDebugKotlin` BUILD SUCCESSFUL.
- `:app:testDebugUnitTest` targeted: `DrawerNavTest`, `DrawerScrollTest`, `LicensesTest`, `SettingsSearchIndexTest` pass (18 tests, one failure in `SettingsSearchIndexTest` from duplicated sidebar entries -> removed duplicates, test passes).
- Not run: `:app:assembleDebug`, androidTest, device.

## Step 3 — sidebar entries, settings home cards, quiet empty chat

Applied on the same branch (`sync/pick-2026-12-21`) as compatible ports (no raw cherry-pick;
upstream parent differs from this base).

| Upstream | Ported as | Notes |
|---|---|---|
| `cc1d84457` | hand port | Sidebar order: channels + browser first, then saved + plans; `RaisedNav` one-time raise in `normalizeNavOrder`; new "Channels" entry opens `SettingsPage.MessagingChannels` through a new optional `openPage` argument on `SettingsScreen` (fork seam). `mcp_title` / `connect_intro_title` rename and the `connect` sidebar entry are NOT ported: this base has no "Use from other AIs" page (`McpScreen` is still "Connect a computer"). `DrawerNavTest` updated (keeps the fork `memory` key). |
| `d3025b546` | hand port | Settings home: no group labels, cards separated by `CardGap()`; new `MikaIcons.Sliders` icon on the home "Advanced" row; `SettingsSearchIndex` paths drop the home group names (`settings_capabilities`, `settings_preferences`, `settings_data` removed from 13 locales); `pathsNeverNameHomeGroups` test added. Models page "advanced" row icon not changed (base uses a different models screen). |
| `8f6a75fc3` | file replace + hand edits | `ChatEmptyState.kt`, `EmptyIdeas.kt`, `IdeaLibrary.kt`, `empty_ideas.json` and `EmptyIdeasTest.kt` taken from upstream; `AppNebula.kt`, `NebulaColorTest.kt`, `ic_site_github.xml`, `ic_site_x.xml` removed; `ChatCopy` drops `EMPTY_VALUE` and `blurb`; `ChatScreenStyles` `EmptyLead` -> `EmptyIdeaText`; `Icons` adds `Cup`, `Car`, `Bag`, `Video`; `ChatScreen` drops the fork-only `inputEmpty` argument; 5 strings removed from 13 locales; `ChatCopyTest` updated. |

Docs (`docs/dev/ui.md`, `docs/features*.md`, prototypes) were not updated for the ported commits.

Local checks (2026-12-22): see `.memory/log/2026-12-22.md`.
