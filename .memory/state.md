# State

**Last updated:** 2026-12-18 (session 19 — memory refreshed to match `fork/base`; branch `fork/yl-axiom-ui` started for the visible brand rename and the debug APK workflow)
**Updated by:** build session on `fork/yl-axiom-ui` (local only, not pushed, not merged).

Rewritten each session — this is a snapshot, not history. History: [`log/`](log/).

## Snapshot

| Item | Value |
|---|---|
| Product | Android AI assistant in Kotlin; visible fork brand **YL Axiom** (display name only), internal names stay **Mika** |
| This repo | `origin` = `https://github.com/gsmflow01-cmd/YL-Axiom.git`; no `upstream` remote is configured in this workspace |
| Branch model | `main` = upstream mirror · `fork/base` = fork foundation · `fork/<area>` = one concern per branch. Policy: [`docs/fork/README.md`](../docs/fork/README.md) |
| Base state | `fork/base` at `4107b2152` (2026-12-15: timeline file steps, sidebar/menu, git panel layout). Includes the 15 upstream picks merged 2026-12-14 at `e71f65a63`, then `c1ade4190`, `e97c37414`, `57ecee0b2`, `4107b2152` |
| Current branch | `fork/yl-axiom-ui` from `fork/base`, one local commit (brand + workflow + memory); **not pushed, not merged** |
| App version | `versionName = "0.1.56"`, `versionCode = 57`, `BETA = true` (`app/build.gradle.kts`) |
| Android | `applicationId` = `forkAppId` (`com.wangzan101.mika.forkdev`), namespace `com.wangzan101.mika`; `minSdk 29`, `targetSdk 35`, `compileSdk 36` |
| Toolchain | Kotlin 2.1.20, AGP 8.7.3, Compose BOM 2024.12.01, JVM toolchain 17 |
| Modules | `:core` (pure Kotlin/JVM), `:app` (Android host) — see [`project.md`](project.md) |
| Fork flags | `ForkFeatures.pcBridge = true`, `ForkFeatures.git = false` |
| CI | `ci.yml`, `test-apk.yml`, `feishu-connector.yml`, `pr-maintainer-edits.yml`, new `fork-debug-apk.yml` |
| Size (memory snapshot) | 665 core + 1054 app Kotlin files; core ~88k lines; 568 core unit / 640 app unit / 208 instrumentation tests (counts from earlier session) |

## Project instructions

`AGENTS.md` at the repo root is the entry point (read order, hard rules, fork rules, build commands).
It points here, so the two must stay consistent. The fork layer is implemented; the old "nothing
from the plan is implemented yet" line was stale and was fixed.

## Active work — `fork/yl-axiom-ui` (local commit, not pushed)

- **Visible brand -> YL Axiom.** New `app/src/main/java/com/wangzan101/mika/fork/ui/ForkBrand.kt`
  holds `NAME = "YL Axiom"`. `app_name` in `values/strings.xml` and `welcome_title` in all 13
  `values*/strings_setup.xml` now show `YL Axiom`. Hard-coded UI wordmarks/titles in `ChatDrawer`,
  `ChatCopy.APP_TITLE` (used by `ChatScreen`), `AboutScreen`, `PersonalAgentScreen`, the four
  capsule files and `TaskNotifications`/`TaskService` use `ForkBrand.NAME`.
- **Everything technical stays Mika**: application id, package/class names, storage folders,
  resource keys, tool names, prompts, goldens and tests. Full inventory and the remaining
  ~6,400 visible "Mika" strings in 824 XML files: [`brand-rename.md`](brand-rename.md).
  A full visible-string pass is a later branch item in `todo.md`.
- **Debug APK workflow** `.github/workflows/fork-debug-apk.yml`: runs on pushes/PRs to `fork/**`
  and `workflow_dispatch`; JDK 17 (temurin), Android SDK (`platform-tools`,
  `platforms;android-36`, `build-tools;35.0.0`), `gradle/actions/setup-gradle@v6` with
  `cache-provider: basic`, builds `:app:assembleDebug`, uploads
  `YL-Axiom-debug-<sha>` artifact with SHA256. Not run in Actions yet.
- **Ledger** `docs/fork/DELTA.md`: rows S28–S51 for the 24 upstream files touched by the brand
  rename, each with `FORK(ui)` markers.

## Earlier work already on `fork/base`

- **Code sidebar / coding path:** Sandbox / Device workspaces / Remote groups, saved fold state,
  Explorer for device and sandbox workspaces, real paths in output, clone-from-git fixes,
  Git/Explorer full screens, conflict hand-off, `MikaDialog` container (see log 2026-12-14 and
  `docs/fork/DELTA.md`).
- **PC bridge / Workspace-Coding addon:** Phase 1/2/3 implemented behind `pcBridge = true`;
  pairing screen and device-root flow partly device-tested; `:app:assembleDebug` builds on the
  Windows machine; see `.memory/log/` 2026-12-08..14.
- **Git tools:** backend + panel + tools exist but `ForkFeatures.git = false`; no device run yet.

## Verified in this workspace (2026-12-18)

- `python3 -m unittest discover -s tools/i18n -v` -> 13 tests OK.
- `python3 tools/i18n/translations.py check` -> still reports **67 pre-existing** missing
  `timeline_*` translation keys on `fork/base`; none are from the brand change.
- **No Gradle/Kotlin build or app test ran here:** this Linux VM has no JDK and no Android SDK
  (`java` not found, `ANDROID_HOME` empty). Kotlin edits and the APK workflow are unbuilt and
  unseen. Build/verify on the Windows toolchain (JDK 17 + Android SDK) or via GitHub Actions.

## NOT verified

- The new brand strings on a device/screen; no UI was viewed.
- `:app:assembleDebug`, `:app:testDebugUnitTest`, `:app:lint` for `fork/yl-axiom-ui`.
- `.github/workflows/fork-debug-apk.yml` in GitHub Actions (no push requested; workflow file
  syntax follows the existing `ci.yml` job setup).
- Earlier open items from 2026-12-14 (pairing screen click-through, Terminal/Chat menu on a
  device, `:core:test` Windows-only failures, `:app:lint` on Windows) remain as recorded in
  `todo.md` and the log; they were not re-run.

## Environment notes

- Current workspace is Linux (Ubuntu-like) with Python 3.12; **no Java, no Android SDK**. Commands
  that need Gradle cannot run here. The older Windows machine had `JAVA_HOME=F:/toolchain/jdk-17`
  and SDK at `F:/toolchain/android-sdk`; `./gradlew` is version 8.11.1.
- Git Bash notes in `conventions.md` apply to the Windows machine, not this Linux workspace.
- `origin` in this workspace is `gsmflow01-cmd/YL-Axiom`; the older `ylstack1/Private-Mika` note
  in this file was stale and was replaced.
