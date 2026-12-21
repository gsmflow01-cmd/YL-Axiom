# State

**Last updated:** 2026-12-21 (session 22 — merged `fork/yl-axiom-ui` into `fork/base`; added upstream port plan)
**Updated by:** build session on `fork/base`.

Rewritten each session — this is a snapshot, not history. History: [`log/`](log/).

## Snapshot

| Item | Value |
|---|---|
| Product | Android AI assistant in Kotlin; visible fork brand **YL Axiom**, internal names stay **Mika** |
| This repo | `origin` = `https://github.com/gsmflow01-cmd/YL-Axiom.git`; no `upstream` remote configured in this workspace; analysis ref `up/main` = official `wangzan101/Mika` `04a31fa6e` (v0.1.71) |
| Branch model | `main` = upstream mirror + workflow copy · `fork/base` = fork foundation · `fork/<area>` = one concern per branch. Policy: [`docs/fork/README.md`](../docs/fork/README.md) |
| Base state | `fork/base` fast-forwarded to `d9f41eb21` on 2026-12-21 (merged `fork/yl-axiom-ui`); previous base `4107b2152` |
| Current branch | `fork/base`; new commit adds `docs/fork/port-plan-2026-12-21.md` + memory |
| App version | `versionName = "0.1.56"`, `versionCode = 57`, `BETA = true` (`app/build.gradle.kts`) |
| Install identity | `applicationId` = `forkAppId` = `com.ylaxiom.app`; namespace stays `com.wangzan101.mika`; `minSdk 29`, `targetSdk 35`, `compileSdk 36` |
| Signing | Debug/perf builds use the committed debug key `app/signing/yl-axiom-debug.p12` (PKCS12, alias `androiddebugkey`, password `android`). Release signing unchanged |
| Brand assets | `brand/yl-axiom-icon.svg/.png`, `brand/yl-axiom-mark.svg/.png`, `brand/yl-axiom-logo.svg/.png`; app icon art `app/src/main/res/drawable-nodpi/mika_launcher_art.png` (1254x1254); notification vector `app/src/main/res/drawable/ic_notification.xml` |
| Toolchain | Kotlin 2.1.20, AGP 8.7.3, Compose BOM 2024.12.01, JVM toolchain 17 |
| Modules | `:core` (pure Kotlin/JVM), `:app` (Android host) — see [`project.md`](project.md) |
| Fork flags | `ForkFeatures.pcBridge = true`, `ForkFeatures.git = false` |
| CI | `ci.yml`, `test-apk.yml`, `feishu-connector.yml`, `pr-maintainer-edits.yml`, `fork-debug-apk.yml` |
| Size (memory snapshot) | 665 core + 1054 app Kotlin files; core ~88k lines; 568 core unit / 640 app unit / 208 instrumentation tests (earlier counts) |

## Project instructions

`AGENTS.md` at the repo root is the entry point (read order, hard rules, fork rules, build commands).
It points here, so the two must stay consistent. The fork layer is implemented; the old "nothing
from the plan is implemented yet" line was stale and was fixed.

## Active work — upstream port plan (no full rebase)

- **Plan:** [`docs/fork/port-plan-2026-12-21.md`](../docs/fork/port-plan-2026-12-21.md), committed
  on `fork/base`. Upstream reference `04a31fa6e` (v0.1.71); our base `d477ada4e` (v0.1.56).
- **Phase 1 (small picks, not started):** `18e5180d5` prompt cache key, `c6a1aec96` fewer vision
  calls, `6541b96cc` vision override respected, backup fixes (`e175c9889`, `f864dd24a`,
  `8cf02090a`, `db66393e1`), `9afcf4a86` allow-for-this-task (hand-port), `6b6fb2ebe` quieter MCP
  notification (hand-port, drop `values-ug*` hunks). Model catalog `96163ebd2` / `#1281` is already
  in base (`519500342`) and matches upstream.
- Earliest report wrote `8f02090a`; real hash is `8cf02090a`.
- **Phase 2 (lower priority):** scheduled-task fixes, channel fixes, Android 16 / accessibility
  fixes (optional).
- **Phase 3 (planned project):** liquid glass engine (`ec6c2d662`) + sidebar
  (`51172e857` etc.), settings home regroup, empty-chat start page (`8f6a75fc3`). Hand-port on
  `fork/ui-glass`, keep Code tab / PC-bridge seams and YL Axiom brand.
- **Excluded:** full rebase/merge, MCP rewrite `5c80915d2`, Skydive, Tailscale, Uyghur, call
  persona/templates, upstream removal commits, version bumps, quote/image/video features.
- **Not applied yet:** no cherry-picks done; working tree clean after plan commit.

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
- **Ledger** `docs/fork/DELTA.md` S28–S72 for brand pass + icon + tests; earlier S1–S27 on fork/base.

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
- **No Gradle/Kotlin build or app test ran here:** this Linux VM has no JDK and no Android SDK.
  Kotlin/test edits remain unbuilt.

## NOT verified

- `:app:assembleDebug`, `:app:testDebugUnitTest`, `:app:lint`, `:core:test` for the brand pass and
  merged base.
- That the Action workflow finishes green; that a `com.ylaxiom.app` build installs beside official
  Mika, and a second build updates in place.
- That the new icon looks right in the launcher/About screen on a device.
- Manual run of Fork Debug APK on the merged branch.
- Any Phase 1–3 pick; not started.

## Environment notes

- Current workspace is Linux with Python 3.12, Node 24, npm, OpenSSL 3.0.13; **no Java, no Android
  SDK**.
- `origin` in this workspace is `gsmflow01-cmd/YL-Axiom`.
