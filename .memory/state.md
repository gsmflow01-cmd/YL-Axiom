# State

**Last updated:** 2026-12-18 (session 21 — full visible UI brand pass to YL Axiom and new brand icon/logo)
**Updated by:** build session on `fork/yl-axiom-ui` (new local commit on top of pushed `e6bd4cf03`, not merged).

Rewritten each session — this is a snapshot, not history. History: [`log/`](log/).

## Snapshot

| Item | Value |
|---|---|
| Product | Android AI assistant in Kotlin; visible fork brand **YL Axiom**, internal names stay **Mika** |
| This repo | `origin` = `https://github.com/gsmflow01-cmd/YL-Axiom.git`; no `upstream` remote configured in this workspace |
| Branch model | `main` = upstream mirror · `fork/base` = fork foundation · `fork/<area>` = one concern per branch. Policy: [`docs/fork/README.md`](../docs/fork/README.md) |
| Base state | `fork/base` at `4107b2152` (2026-12-15). Includes the 15 upstream picks merged 2026-12-14 at `e71f65a63`, then `c1ade4190`, `e97c37414`, `57ecee0b2`, `4107b2152` |
| Current branch | `fork/yl-axiom-ui` from `fork/base`; pushed `88b6c7e4d` (brand + workflow), `17d597402` (app id + debug signing), `d6a75d21f` (memory), `e6bd4cf03` (workflow concurrency fix); full visible brand pass + icon/logo committed 2026-12-18 (not merged) |
| App version | `versionName = "0.1.56"`, `versionCode = 57`, `BETA = true` (`app/build.gradle.kts`) |
| Install identity | `applicationId` = `forkAppId` = `com.ylaxiom.app`; namespace stays `com.wangzan101.mika`; `minSdk 29`, `targetSdk 35`, `compileSdk 36` |
| Signing | Debug/perf builds use the committed debug key `app/signing/yl-axiom-debug.p12` (PKCS12, alias `androiddebugkey`, password `android`). Release signing unchanged |
| Brand assets | `brand/yl-axiom-icon.svg/.png`, `brand/yl-axiom-mark.svg/.png`, `brand/yl-axiom-logo.svg/.png`; app icon art `app/src/main/res/drawable-nodpi/mika_launcher_art.png` (1254x1254, rendered from icon SVG); notification vector `app/src/main/res/drawable/ic_notification.xml` |
| Toolchain | Kotlin 2.1.20, AGP 8.7.3, Compose BOM 2024.12.01, JVM toolchain 17 |
| Modules | `:core` (pure Kotlin/JVM), `:app` (Android host) — see [`project.md`](project.md) |
| Fork flags | `ForkFeatures.pcBridge = true`, `ForkFeatures.git = false` |
| CI | `ci.yml`, `test-apk.yml`, `feishu-connector.yml`, `pr-maintainer-edits.yml`, `fork-debug-apk.yml` |
| Size (memory snapshot) | 665 core + 1054 app Kotlin files; core ~88k lines; 568 core unit / 640 app unit / 208 instrumentation tests (earlier counts) |

## Project instructions

`AGENTS.md` at the repo root is the entry point (read order, hard rules, fork rules, build commands).
It points here, so the two must stay consistent. The fork layer is implemented; the old "nothing
from the plan is implemented yet" line was stale and was fixed.

## Active work — `fork/yl-axiom-ui`

- **Visible brand -> YL Axiom.** New `app/src/main/java/com/wangzan101/mika/fork/ui/ForkBrand.kt`
  holds `NAME = "YL Axiom"`.
- **Full visible UI string pass (2026-12-18):** 5,693 string/plural/array elements in 835
  `app/src/main/res/values*/strings*.xml` files now say `YL Axiom` instead of `Mika`/`میکا`
  (settings, setup, permissions, descriptions, buttons, errors, notifications, tools, chat copy,
  all 13 locales). Technical text kept on purpose: URLs (`github.com/wangzan101/Mika/...`),
  `mika` command and `mika-<version>-gpl-sources.tar.gz`, `mika@…`, `my_mika_bot`,
  `MIKA_TRANSLATE_KEY`, storage folders (`Music/Mika`, `Pictures/Mika`, `Movies/Mika`,
  `/sdcard/Mika`), `@color/mika_bg`, resource keys/filenames.
- **Hard-coded UI brand (2026-12-18):** Code/Git fork UI (`CodingProjectDialog`, `CodingSidebar`,
  `GitSheet`), `CapsuleContent.describe` fallback, clipboard labels, update download title,
  diagnostics header, own license entry, backup upgrade message, MCP client name + OAuth page +
  sample config key, Slack fallback bot name, default call greeting (old defaults still migrate),
  call support summary, self-check report/header/details and pages, task failure text, exported
  report filenames, video error text, mini-app JS fallback strings. Core `SelfCheckReport.HEADER`
  is now `YL Axiom self-check`.
- **Kept as Mika on purpose:** namespace/package/class names (`com.wangzan101.mika`, `MikaApp`,
  `MikaTheme`, `MikaIcons`, ...), storage folders and markers, preference keys, resource keys,
  tool names, MCP bridge names, HTTP User-Agent/client ids, wake-lock tags, log tags, model prompts
  (including `PhoneDesk` cues, `CallSummaryGenerator` prompt, `CodingAgentPrompt`,
  `VoiceBriefingConversation`), legacy `CallMsg.zh` strings used to recognize old call records,
  upstream links/license text/notices. Details: [`brand-rename.md`](brand-rename.md).
- **Brand icon/logo (2026-12-18):** geometric "A" with amber diamond mark. SVG sources and PNG
  previews in `brand/`. `mika_launcher_art.png` replaced (rendered from `yl-axiom-icon.svg`
  full-bleed) and `ic_notification.xml` redrawn with the new mark. Old PNG was ~1 MB; new is ~130 KB.
- **Own app id:** `forkAppId=com.ylaxiom.app` in `gradle.properties`, replacing
  `com.wangzan101.mika.forkdev`.
- **Updateable debug builds:** `app/build.gradle.kts` debug signing config uses
  `app/signing/yl-axiom-debug.p12` (PKCS12, alias `androiddebugkey`, password `android`,
  `FORK(ui)`). Debug-only key, not a secret; do not use it for release signing.
- **Debug APK workflow** `.github/workflows/fork-debug-apk.yml`: runs on pushes/PRs to `fork/**`
  and `workflow_dispatch`; JDK 17 (temurin), Android SDK (`platform-tools`, `platforms;android-36`,
  `build-tools;35.0.0`), `gradle/actions/setup-gradle@v6` with `cache-provider: basic`, builds
  `:app:assembleDebug`, uploads `YL-Axiom-debug-<sha>` artifact with SHA256. Fixed 2026-12-18:
  concurrency group is per PR number or `github.run_id` (new pushes no longer cancel running
  builds), timeout 60 min. The first run (`17d597402`) was canceled by the next push before this
  fix; the run for `e6bd4cf03` and the new brand pass have not been confirmed green.
  On 2026-12-20 the same workflow file was added to `main` (commit `4a8746c04`, only that file)
  so the GitHub Actions "Run workflow" button appears; pick branch `fork/yl-axiom-ui` there.
- **Ledger** `docs/fork/DELTA.md`: rows S28–S52 earlier; S53–S72 added for the full visible
  brand pass, icon/logo and test updates.

## Earlier work already on `fork/base`

- **Code sidebar / coding path:** Sandbox / Device workspaces / Remote groups, saved fold state,
  Explorer, real paths, clone-from-git fixes, Git/Explorer full screens, conflict hand-off,
  `MikaDialog` container.
- **PC bridge / Workspace-Coding addon:** Phase 1/2/3 implemented behind `pcBridge = true`;
  pairing screen and device-root flow partly device-tested.
- **Git tools:** backend + panel + tools exist but `ForkFeatures.git = false`; no device run yet.

## Verified in this workspace (2026-12-18)

- XML parse check of all `values*/strings*.xml` after replacement: 0 errors.
- `python3 -m unittest discover -s tools/i18n -v` -> 13 tests OK after the string pass.
- `python3 tools/i18n/translations.py check` -> still 67 pre-existing missing `timeline_*` keys
  on `fork/base`; no new keys added.
- Brand SVG/PNG rendered and viewed locally (resvg): icon, mark, logo look correct; launcher art
  regenerated at 1254x1254 from the same SVG.
- **No Gradle/Kotlin build or app test ran here:** this Linux VM has no JDK and no Android SDK.
  Kotlin/test edits are unbuilt.

## NOT verified

- `:app:assembleDebug`, `:app:testDebugUnitTest`, `:app:lint`, `:core:test` for the brand pass.
- That the Action workflow now finishes green with the fixed keystore and new workflow settings.
- That the new icon looks right in the launcher/About screen on a device; UI was not viewed on a device.
- That a `com.ylaxiom.app` build installs beside official Mika and old `forkdev` builds, and that
  a second Action build updates in place.
- Earlier open items from 2026-12-14 remain as recorded in `todo.md`.

## Environment notes

- Current workspace is Linux with Python 3.12, Node 24, npm, OpenSSL 3.0.13; **no Java, no Android
  SDK**. Rendering tools used npm `@resvg/resvg-js` + `opentype.js` and pip `fonttools` under
  `/tmp`/user site only; nothing added to the repo dependencies.
- `origin` in this workspace is `gsmflow01-cmd/YL-Axiom`.
