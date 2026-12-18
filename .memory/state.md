# State

**Last updated:** 2026-12-18 (session 20 — YL Axiom gets its own app id and a fixed debug signing key so Action builds update in place)
**Updated by:** build session on `fork/yl-axiom-ui` (new local commit on top of pushed `88b6c7e4d`, not pushed, not merged).

Rewritten each session — this is a snapshot, not history. History: [`log/`](log/).

## Snapshot

| Item | Value |
|---|---|
| Product | Android AI assistant in Kotlin; visible fork brand **YL Axiom** (display name only), internal names stay **Mika** |
| This repo | `origin` = `https://github.com/gsmflow01-cmd/YL-Axiom.git`; no `upstream` remote is configured in this workspace |
| Branch model | `main` = upstream mirror · `fork/base` = fork foundation · `fork/<area>` = one concern per branch. Policy: [`docs/fork/README.md`](../docs/fork/README.md) |
| Base state | `fork/base` at `4107b2152` (2026-12-15: timeline file steps, sidebar/menu, git panel layout). Includes the 15 upstream picks merged 2026-12-14 at `e71f65a63`, then `c1ade4190`, `e97c37414`, `57ecee0b2`, `4107b2152` |
| Current branch | `fork/yl-axiom-ui` from `fork/base`; pushed commits `88b6c7e4d` (brand + workflow + memory) and `17d597402` (app id + debug signing), not merged |
| App version | `versionName = "0.1.56"`, `versionCode = 57`, `BETA = true` (`app/build.gradle.kts`) |
| Install identity | `applicationId` = `forkAppId` = `com.ylaxiom.app`; namespace stays `com.wangzan101.mika`; `minSdk 29`, `targetSdk 35`, `compileSdk 36` |
| Signing | Debug/perf builds use the committed debug key `app/signing/yl-axiom-debug.p12` (PKCS12, alias `androiddebugkey`, password `android`). Release signing still uses the local release key and is unchanged |
| Toolchain | Kotlin 2.1.20, AGP 8.7.3, Compose BOM 2024.12.01, JVM toolchain 17 |
| Modules | `:core` (pure Kotlin/JVM), `:app` (Android host) — see [`project.md`](project.md) |
| Fork flags | `ForkFeatures.pcBridge = true`, `ForkFeatures.git = false` |
| CI | `ci.yml`, `test-apk.yml`, `feishu-connector.yml`, `pr-maintainer-edits.yml`, new `fork-debug-apk.yml` |
| Size (memory snapshot) | 665 core + 1054 app Kotlin files; core ~88k lines; 568 core unit / 640 app unit / 208 instrumentation tests (counts from earlier session) |

## Project instructions

`AGENTS.md` at the repo root is the entry point (read order, hard rules, fork rules, build commands).
It points here, so the two must stay consistent. The fork layer is implemented; the old "nothing
from the plan is implemented yet" line was stale and was fixed.

## Active work — `fork/yl-axiom-ui`

- **Visible brand -> YL Axiom.** New `app/src/main/java/com/wangzan101/mika/fork/ui/ForkBrand.kt`
  holds `NAME = "YL Axiom"`. `app_name` in `values/strings.xml` and `welcome_title` in all 13
  `values*/strings_setup.xml` now show `YL Axiom`. Hard-coded UI wordmarks/titles in `ChatDrawer`,
  `ChatCopy.APP_TITLE` (used by `ChatScreen`), `AboutScreen`, `PersonalAgentScreen`, the four
  capsule files and `TaskNotifications`/`TaskService` use `ForkBrand.NAME`.
- **Own app id (2026-12-18):** `forkAppId=com.ylaxiom.app` in `gradle.properties`, replacing
  `com.wangzan101.mika.forkdev`, so it no longer carries the Mika id and does not clash with the
  official Mika or older fork builds. Namespace and all package/class names stay
  `com.wangzan101.mika`. `tools/coding-e2e/phone_task.py` and the fork manual-test doc use the
  new id.
- **Updateable debug builds (2026-12-18):** `app/build.gradle.kts` points the `debug` signing
  config at `app/signing/yl-axiom-debug.p12` (PKCS12, alias `androiddebugkey`, password
  `android`, `FORK(ui)`). Every runner previously made a random debug key, so Android rejected
  updates with a signature mismatch. Now Action builds share one key and install as updates.
  This is a debug key only, not a secret; do not use it for release signing.
- **Everything technical else stays Mika**: namespace, package/class names, storage folders,
  resource keys, tool names, prompts, goldens and tests. Full inventory and the remaining
  ~6,400 visible "Mika" strings in 824 XML files: [`brand-rename.md`](brand-rename.md).
  A full visible-string pass is a later branch item in `todo.md`.
- **Debug APK workflow** `.github/workflows/fork-debug-apk.yml`: runs on pushes/PRs to `fork/**`
  and `workflow_dispatch`; JDK 17 (temurin), Android SDK (`platform-tools`,
  `platforms;android-36`, `build-tools;35.0.0`), `gradle/actions/setup-gradle@v6` with
  `cache-provider: basic`, builds `:app:assembleDebug`, uploads
  `YL-Axiom-debug-<sha>` artifact with SHA256. The user ran it on GitHub Actions on 2026-12-18
  and reported the build finished. `17d597402` (app id + debug signing) is pushed on 2026-12-18. Its Action run was canceled ("Error: The operation was canceled.") because the next push `d6a75d21f` landed while it ran: the workflow used one concurrency group per ref with cancel-in-progress. Fixed: group is now per PR number or per `github.run_id`, like `ci.yml`, and job timeout is 60 min. Standing user rule (2026-12-18): push after each completed change unless told otherwise.
- **Ledger** `docs/fork/DELTA.md`: rows S28–S51 (brand rename, 24 upstream files) and S52
  (debug signing config), S6/S7 updated for the new id.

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

- `python3 -m unittest discover -s tools/i18n -v` -> 13 tests OK (before the app id/signing
  commit; no resource strings changed since).
- `python3 tools/i18n/translations.py check` -> still reports **67 pre-existing** missing
  `timeline_*` translation keys on `fork/base`; none are from the fork changes.
- New debug keystore created with OpenSSL 3.0.13 and checked with `openssl pkcs12 -info`
  (PBES2 AES-256-CBC, SHA256 MAC, friendlyName `androiddebugkey`). Not loaded by Java/Gradle
  here.
- **No Gradle/Kotlin build or app test ran here:** this Linux VM has no JDK and no Android SDK
  (`java` not found, `ANDROID_HOME` empty). Kotlin/Gradle edits and the APK workflow are
  unbuilt and unseen in this workspace.

## NOT verified

- That the new `app/signing/yl-axiom-debug.p12` loads in AGP/Gradle and `:app:assembleDebug`
  succeeds; that a second Action build installs as an update without uninstall.
- That the `com.ylaxiom.app` build installs beside the official Mika and old `forkdev` builds.
- The new brand strings on a device/screen; no UI was viewed.
- `:app:assembleDebug`, `:app:testDebugUnitTest`, `:app:lint` for `fork/yl-axiom-ui`.
- Earlier open items from 2026-12-14 (pairing screen click-through, Terminal/Chat menu on a
  device, `:core:test` Windows-only failures, `:app:lint` on Windows) remain as recorded in
  `todo.md` and the log; they were not re-run.

## Environment notes

- Current workspace is Linux (Ubuntu-like) with Python 3.12 and OpenSSL 3.0.13; **no Java, no
  Android SDK**. Commands that need Gradle or keytool cannot run here. The older Windows machine
  had `JAVA_HOME=F:/toolchain/jdk-17` and SDK at `F:/toolchain/android-sdk`; `./gradlew` is
  version 8.11.1.
- Git Bash notes in `conventions.md` apply to the Windows machine, not this Linux workspace.
- `origin` in this workspace is `gsmflow01-cmd/YL-Axiom`; the older `ylstack1/Private-Mika` note
  in this file was stale and was replaced.
