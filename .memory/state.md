# State

**Last updated:** 2026-12-28 (session 28 — low-risk upstream fixes on `sync/pick-2026-12-28`)
**Updated by:** build session on `sync/pick-2026-12-28`.

Rewritten each session — this is a snapshot, not history. History: [`log/`](log/).

## Snapshot

| Item | Value |
|---|---|
| Product | Android AI assistant in Kotlin; visible fork brand **YL Axiom**, internal names stay **Mika** |
| This repo | `origin` = `https://github.com/gsmflow01-cmd/YL-Axiom.git`; no `upstream` remote configured in this workspace; analysis ref `up/main` = official `wangzan101/Mika` `04a31fa6e` (v0.1.71) |
| Branch model | `main` = upstream mirror + workflow copy · `fork/base` = fork foundation · `fork/<area>` = one concern per branch. Policy: [`docs/fork/README.md`](../docs/fork/README.md) |
| Base state | `fork/base` fast-forwarded to `f55f071cf` on 2026-12-28 (merged `sync/pick-2026-12-21`, which includes `fork/yl-axiom-ui` `d9f41eb21` and Phase 3) |
| Current branch | `sync/pick-2026-12-28` from `fork/base` (`f55f071cf`, which equals `sync/pick-2026-12-21`); 15 low-risk upstream fixes picked, not merged to `fork/base` |
| App version | `versionName = "0.1.56"`, `versionCode = 57`, `BETA = true` (`app/build.gradle.kts`) |
| Install identity | `applicationId` = `forkAppId` = `com.ylaxiom.app`; namespace stays `com.wangzan101.mika`; `minSdk 29`, `targetSdk 35`, `compileSdk 36` |
| Signing | Debug/perf builds use the committed debug key `app/signing/yl-axiom-debug.p12` (PKCS12, alias `androiddebugkey`, password `android`). Release signing unchanged |
| Brand assets | `brand/yl-axiom-icon.svg/.png`, `brand/yl-axiom-mark.svg/.png`, `brand/yl-axiom-logo.svg/.png`; app icon art `app/src/main/res/drawable-nodpi/mika_launcher_art.png` (1254x1254); notification vector `app/src/main/res/drawable/ic_notification.xml` |
| Toolchain | Kotlin 2.1.20, AGP 8.7.3, Compose BOM 2024.12.01, JVM toolchain 17, Haze 1.2.2 (glass engine) |
| Modules | `:core` (pure Kotlin/JVM), `:app` (Android host) — see [`project.md`](project.md) |
| Fork flags | `ForkFeatures.pcBridge = true`, `ForkFeatures.git = false` |
| CI | `ci.yml`, `test-apk.yml`, `feishu-connector.yml`, `pr-maintainer-edits.yml`, `fork-debug-apk.yml` (manual only), `fork-compile.yml` (push compile; Kotlin daemon `-Xmx4g`) |
| Size (memory snapshot) | 665 core + 1054 app Kotlin files; core ~88k lines; 568 core unit / 640 app unit / 208 instrumentation tests (earlier counts) |

## Project instructions

`AGENTS.md` at the repo root is the entry point (read order, hard rules, fork rules, build commands).
It points here, so the two must stay consistent. The fork layer is implemented; the old "nothing
from the plan is implemented yet" line was stale and was fixed.

## Upstream check (2026-12-28, analysis only)

- Latest upstream: **v0.1.72** (12-22) and **v0.1.73** (12-24); main `f90bff216` has 33 unreleased
  fix commits after v0.1.73. Our base is v0.1.56 + hand picks (analysis ref up/main 0.1.71).
- 69 commits 0.1.71→0.1.73; key adds: read-aloud, Gemini Live, custom provider headers,
  model picker, phone/Skydive fixes, cleanup refactor `d76a440ac`.
- No conflict with fork UI files or `app/.../fork/`; only `UsageScreen.kt` (unused
  `settingsValue` removed) and `Icons.kt` (5 unused icons removed) overlap from our touched
  upstream UI files. No code picked yet.

## Active work — upstream port plan (no full rebase)

- **Plan:** [`docs/fork/port-plan-2026-12-21.md`](../docs/fork/port-plan-2026-12-21.md), committed
  on `fork/base`. Upstream reference `04a31fa6e` (v0.1.71); our base `d477ada4e` (v0.1.56).
- **Phase 1 (applied on `sync/pick-2026-12-21`, not merged to `fork/base`):** 9 upstream commits
  `bdc6367fe` `cb642c916` `801728820` `5e35bfed6` `7393f967f` `e47fa3bf4` `e1a9693dd` `457fac2ea`
  `16cc52461`; details in `docs/fork/upstream-picks-2026-12-21.md`. Model catalog `96163ebd2` /
  `#1281` is already in base (`519500342`) and matches upstream.
  - `18e5180d5` hand-merged (our base has `onKeyRejected`, no `KeyLedger`; kept `onKeyRejected`).
  - Backup strings: kept YL Axiom, added new keys in 13 locales.
  - `6b6fb2ebe`: dropped ug files; `mcp_notif_title` is localized "YL Axiom is running".
- Earliest report wrote `8f02090a`; real hash is `8cf02090a`.
- **Phase 2 (lower priority):** scheduled-task fixes, channel fixes, Android 16 / accessibility
  fixes (optional).
- **Phase 3 (applied on `sync/pick-2026-12-21`, compile-tested locally):** step 1 glass engine
  (`ec6c2d662`), step 2 sidebar redesign (`51172e857`, `a8e44fe35`, `ce863c1f9`, `358d90596`),
  step 3 sidebar entries (`cc1d84457`, channels/browser top; `connect` entry and `mcp_title`
  rename skipped because this base has no "Use from other AIs" page), settings home cards
  (`d3025b546`), quiet empty chat (`8f6a75fc3`), step 4 shared control polish: black/white
  `MikaButton` colors (`d1a6f064a`), four-corner chat bubbles and steer pill with no 6dp tail
  (`0fc4942c2`), switch darker off track and thumb shadow (`8add78f99`), plus upstream
  `docs/dev/ui.md` bubble line. Keep the Code tab / PC-bridge seams and YL Axiom brand.
  **Step 5 (fork tab/segment restyle, not upstream):** selected tab/segment controls use the same
  black/white colors as the new primary button (`c.ink` fill, `c.surface` text): shared
  `SegmentedControl` (`Controls.kt`, no white pill shadow), fork sidebar Chat/Code switch
  (`SidebarModeSwitch.kt`), fork Git tab strip (`GitTabs.kt`), usage provider tabs (`UsageScreen.kt`),
  capsule follow-up mode (`CapsuleInputRow.kt`), personal profile tabs (`PersonalAgentScreen.kt`).
  Ledger row S81, marker `FORK(ui)`.
  **Composer glow (fork):** `fork/ui/ComposerGlow.kt` `ComposerGlowBorder` runs a light along
  the existing composer border line while `busy || working`; strokes stay inside the edge, no
  outside halo. `ChatComposer.kt` S82, DELTA S83. Sidebar Chat/Code active segment uses theme
  accent (`c.accent`/`c.onAccent`), DELTA S84.
  Other upstream UI polish commits are not picked yet: update button glass `ac4cda7a9`, input box
  one-line `922dc8e75`, "More" section `42f8696e1`, task cards `55de6b288`, remaining settings
  detail cleanup from `8add78f99`.
- **Excluded:** full rebase/merge, MCP rewrite `5c80915d2`, Skydive, Tailscale, Uyghur, call
  persona/templates, upstream removal commits, version bumps, quote/image/video features.
- **Phase 1–2 checks:** `git diff --check` clean; XML parse 0 errors; i18n unit tests 13/13.
- **Local toolchain (2026-12-22):** JDK 17 at `~/tools/jdk`, Android SDK at `~/tools/sdk`
  (platform 36, build-tools 35.0.0, platform-tools; reinstall with sdkmanager after a checkpoint
  restore). `:core:compileKotlin` and `:app:compileDebugKotlin` BUILD SUCCESSFUL locally.
- **Phase 3 step 1 checks:** `:app:compileDebugKotlin` BUILD SUCCESSFUL; unit tests
  DrawerScrollTest, DeskTaskItemsTest, ChatCopyTest, LicensesTest pass (32 tests, LicensesTest
  needed the Haze entry); XML parse 0 errors.
- **Phase 3 step 2 checks:** `:app:compileDebugKotlin` BUILD SUCCESSFUL; targeted unit tests
  DrawerNavTest, DrawerScrollTest, LicensesTest, SettingsSearchIndexTest pass.
- **Phase 3 step 3 checks:** `:app:compileDebugKotlin` BUILD SUCCESSFUL; targeted unit tests
  DrawerNavTest, EmptyIdeasTest, IdeaLibraryTest, ChatCopyTest, SettingsSearchIndexTest,
  SettingsSearchTest pass (49 tests). Not run: assembleDebug, full app unit suite, androidTest,
  device. Not merged into `fork/base` yet.
- **Phase 3 step 4 checks (2026-12-23):** `git diff --check` clean; `:app:compileDebugKotlin` OK;
  `:app:testDebugUnitTest` for `ReplyJoinTest` (2), `ChatCopyTest` (22), `DeskTaskItemsTest` (2):
  26 tests, 0 failures. Cold build on the 8 GB VM hit Kotlin daemon OOM with the old flags; the
  passing command used `-Pkotlin.compiler.execution.strategy=in-process`
  `-Dorg.gradle.jvmargs="-Xmx6g -XX:MaxMetaspaceSize=1g"` (7m38s). Not run: assembleDebug, full
  app unit suite, androidTest, device.
- **Phase 3 step 5 checks (2026-12-23):** `git diff --check` clean; `:app:compileDebugKotlin` BUILD
  SUCCESSFUL; `:app:testDebugUnitTest` for `DrawerNavTest` (5) and `DrawerScrollTest` (4): 9 tests,
  0 failures. Not run: assembleDebug, full unit suite, androidTest, device (UI not viewed).
- **Composer glow check (2026-12-23):** `git diff --check` clean; `:app:compileDebugKotlin`
  BUILD SUCCESSFUL (3m44s). Not run: tests, assembleDebug, device (UI not viewed).
- **CI compile fix (2026-12-22):** `fork-compile.yml` used the wrong flag
  `-Dkotlin.daemon.jvm.options`; now `-Pkotlin.daemon.jvmargs="-Xmx4g"`, and
  `gradle.properties` `kotlin.daemon.jvmargs=-Xmx4g`. Local compile with that flag passed
  (1m29s, Kotlin daemon confirmed `-Xmx4g`). CI run 51183972029 on `689aea797` passed (success).

## Completed work now in `fork/base` (was on `fork/yl-axiom-ui`)

- **Visible brand -> YL Axiom.** `ForkBrand.NAME = "YL Axiom"` in
  `app/src/main/java/com/wangzan101/mika/fork/ui/ForkBrand.kt`; 5,693 string/plural/array elements in
  835 `values*/strings*.xml` files (13 locales) say `YL Axiom`; hard-coded UI text and tests updated.
  Technical text kept as Mika (URLs, `mika` command, storage folders, keys, prompts, package names).
  Details: [`brand-rename.md`](brand-rename.md).
- **Brand icon/logo:** geometric "A" with amber diamond mark; assets in `brand/`, launcher art and
  notification icon replaced.
- **Own app id:** `forkAppId=com.ylaxiom.app` in `gradle.properties`.
- **Updateable debug builds:** debug signing uses `app/signing/yl-axiom-debug.p12` (debug-only key).
- **Debug APK workflow** `.github/workflows/fork-debug-apk.yml`: runs on push/PR on `fork/**` and
  `workflow_dispatch`; JDK 17, Android SDK, `:app:assembleDebug`, artifact
  `YL-Axiom-debug-<sha>`; concurrency group per PR/run id. Same file also added to `main`
  (`4a8746c04`) so the Run workflow button appears; select branch `fork/yl-axiom-ui` (or
  `fork/base` after merge).
- **Ledger** `docs/fork/DELTA.md` S28–S80 for brand pass + icon + tests + Phase 3 ports; earlier
  S1–S27 on fork/base.

## Earlier work already on `fork/base`

- **Code sidebar / coding path:** Sandbox / Device workspaces / Remote groups, saved fold state,
  Explorer, real paths, clone-from-git fixes, Git/Explorer full screens, conflict hand-off,
  `MikaDialog` container.
- **PC bridge / Workspace-Coding addon:** Phase 1/2/3 implemented behind `pcBridge = true`.
- **Git tools:** backend + panel + tools exist but `ForkFeatures.git = false`; no device run yet.

## Verified in this workspace (2026-12-21)

- `git merge --ff-only fork/yl-axiom-ui` on `fork/base` succeeded (`4107b2152..d9f41eb21`).
- Plan file written; no code changes in this session.
- Earlier 2026-12-18 checks still valid: XML parse of all strings 0 errors; i18n unit tests 13/13;
  `translations.py check` has 67 pre-existing missing `timeline_*` keys.
- Earlier 2026-12-21 note "no JDK/SDK" is stale: after the 2026-12-23 restore the VM has JDK 17
  and Android SDK packages under `~/tools` again (see verified section).

## NOT verified

- `:app:assembleDebug`, `:app:testDebugUnitTest` (full), `:app:lint`, `:core:test` for the brand
  pass, merged base and Phase 3 steps 1–4.
- That the Action workflow finishes green; that a `com.ylaxiom.app` build installs beside official
  Mika, and a second build updates in place.
- That the new icon looks right in the launcher/About screen on a device.
- Visual result of any Phase 3 UI on a device (glass, buttons, bubble shapes, switch shadow).
- Manual run of Fork Debug APK on the merged branch.
- `sync/pick-2026-12-21` merged into `fork/base` on 2026-12-28 (fast-forward to `cb73f76c0`, pushed).

## Environment notes

- Current workspace is Linux with Python 3.12, Node 24, npm, OpenSSL 3.0.13; JDK 17 and Android
  SDK installed under `~/tools` on 2026-12-22, and the SDK packages (`platforms;android-36`,
  `build-tools;35.0.0`, `platform-tools`) plus Gradle caches were reinstalled on 2026-12-23 after
  a checkpoint restore. Builds need `-Dorg.gradle.jvmargs="-Xmx3g -XX:MaxMetaspaceSize=1g"`;
  for a cold build on the 8 GB VM use
  `-Pkotlin.compiler.execution.strategy=in-process -Dorg.gradle.jvmargs="-Xmx6g -XX:MaxMetaspaceSize=1g"`
  because the 4g Kotlin daemon can be killed and the 3g fallback then runs out of heap. Stop
  stale Gradle/Kotlin daemons before local builds; `:app:compileDebugKotlin` takes ~5–9 min cold.
- `origin` in this workspace is `gsmflow01-cmd/YL-Axiom`.


## Upstream picks 2026-12-28 (`sync/pick-2026-12-28`)

- Low-risk fixes from upstream main `f90bff216`: 15 commits picked; see
  `docs/fork/upstream-picks-2026-12-28.md`.
- Skipped (`253980447` backup spool cleanup, `204a96237` password word gate, `3c8ae8208`
  trigger result line in owner chat) because our base lacks their prerequisites.
- Adaptations: added `discardTextReplies` to `DeskChatOps.kt` (`a373b0d5f`); dropped the
  Android 13+ input method block from `TextInput.kt` but kept `commitReadback` + test
  (`8fbfd9837`); hand-merged Discord stickers, Telegram topics, Android 14 screen/sandbox fix
  and PRoot seccomp fallback.
- Checks: `:core:compileKotlin` BUILD SUCCESSFUL. `:app:compileDebugKotlin` could not finish on
  the 4 GB VM (OOM/killed with 2.4–2.9 GB heap, GC thrash at 2.1 GB); CI compile on push is the
  check. Not run: unit tests, assembleDebug, device.
