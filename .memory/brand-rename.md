# Brand rename — display name "YL Axiom"

The fork shows the product name **YL Axiom**. Only the visible display name changed on the branch
`fork/yl-axiom-ui`; every internal identifier stays **Mika** so old installs, stored data,
resource keys, tools and upstream rebases do not break.

## Changed (branch `fork/yl-axiom-ui`)

| Area | Where | Value |
|---|---|---|
| App / launcher / notification name | `app/src/main/res/values/strings.xml` key `app_name` | `YL Axiom` |
| Welcome screen title (13 locales) | `app/src/main/res/values*/strings_setup.xml` key `welcome_title` | `YL Axiom` |
| Chat top bar and drawer wordmark | `ChatCopy.APP_TITLE`, `ChatDrawer` | `ForkBrand.NAME` |
| About screen name | `AboutScreen` | `ForkBrand.NAME` |
| Personal screen wordmarks (3 places) | `PersonalAgentScreen` | `ForkBrand.NAME` |
| Capsule cards / launcher idle title | `CapsuleCardModel`, `CapsuleContent`, `CapsuleChatCard`, `CapsuleCardFrames` | `ForkBrand.NAME` |
| Task notification titles | `TaskNotifications`, `TaskService` | `ForkBrand.NAME` |

Single source for the display name: `app/src/main/java/com/wangzan101/mika/fork/ui/ForkBrand.kt`.

## Install identity and updates

- Application id: `com.ylaxiom.app` (`forkAppId` in `gradle.properties`), changed from
  `com.wangzan101.mika.forkdev` on 2026-12-18. It does not clash with the official
  `com.wangzan101.mika` or older fork installs. Namespace stays `com.wangzan101.mika`.
- Debug signing key: `app/signing/yl-axiom-debug.p12` (PKCS12, alias `androiddebugkey`,
  password `android`). It is committed so every GitHub Actions build and local debug build has
  the same signature; then Android accepts a new APK as an update over the old one. This is a
  debug-only key and not a secret. Do not use it for release signing.
- One fresh install is needed after the app id change. After that, later Action builds with the
  same id and key update in place without uninstall.

## Kept as Mika on purpose (do not rename without a migration plan)

- Namespace and package/class names: `com.wangzan101.mika`, `MikaApp`, `MikaTheme`, `MikaType`,
  `MikaIcons`, `MikaLinks`, etc. (the application id is different: `com.ylaxiom.app`).
- Storage folders and markers: `/sdcard/Mika/...`, workspace marker `.mika-workspace.json`,
  preferences keys, `files/...`, `Download/Mika`.
- Resource keys and XML file names: `app_name`, `welcome_title`, `strings_*.xml`.
- Tool names, MCP client name, user-agent, prompt text and prompt goldens
  (`core/src/test/resources/prompt-surface`, `loop-snapshots` — never edit upstream goldens).
- Assistant/persona defaults, wake words, channel bot defaults, backup format strings.
- Tests that assert internal strings (e.g. `ChatCopyTest` Chinese placeholder, `LicensesTest`).
- Upstream links, repository URLs, update feeds and license text (legal attribution).

## Still shows "Mika" in the UI (for a later full transform)

- About **6,400** occurrences in **824** `app/src/main/res/values*/strings*.xml` files (settings,
  setup steps, channel pages, permissions, errors, tooltips, etc.) across 12 languages.
- Hard-coded UI text in Kotlin resources outside the changed files (e.g. `CapsuleLauncher` tap
  labels, some settings/onboarding copy, self-check labels).
- Proactive/notification copy and system channel names built from resource strings.
- Rendered prompt text and transcripts that mention Mika to the model.

A full pass should be its own branch: update the base English strings first, then translations,
regenerate only fork-owned goldens if needed, and keep all internal identifiers/migrations intact.
