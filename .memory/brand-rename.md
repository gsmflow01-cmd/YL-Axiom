# Brand rename — display name "YL Axiom"

The fork shows the product name **YL Axiom**. Every internal identifier stays **Mika** so old
installs, stored data, resource keys, tools and upstream rebases do not break.

## Changed on branch `fork/yl-axiom-ui`

| Area | Where | Value |
|---|---|---|
| Display name source | `app/src/main/java/com/wangzan101/mika/fork/ui/ForkBrand.kt` | `NAME = "YL Axiom"` |
| App / launcher / notification name | `app/src/main/res/values/strings.xml` key `app_name` | `YL Axiom` |
| Welcome screen title (13 locales) | `app/src/main/res/values*/strings_setup.xml` key `welcome_title` | `YL Axiom` |
| Visible string resources | `app/src/main/res/values*/strings*.xml` (835 files, 5,693 elements) | `Mika`/`میکا` text -> `YL Axiom` |
| Chat top bar / drawer / About / Personal / Capsule / Task notifications | listed in `docs/fork/DELTA.md` S42–S51 | `ForkBrand.NAME` |
| Code/Git fork UI copy | `CodingProjectDialog`, `CodingSidebar`, `GitSheet` | `ForkBrand.NAME` |
| Capsule accessibility fallback | `CapsuleContent.describe` | `ForkBrand.NAME` |
| Clipboard labels | `MessageMenu`, `AndroidSelfPort`, `McpScreen`, `DeviceData`, `ShellService.CLIP_LABEL` | `YL Axiom` |
| Update/download title, Diagnostics header, own license entry | `ApkUpdater`, `Diagnostics`, `LicensesScreen` | `YL Axiom` |
| Backup message, MCP client name + OAuth page + sample config key | `BackupEngine`, `McpServerStore`, `McpRuntime` | `YL Axiom` |
| Slack fallback bot name | `SlackRuntime`, `SlackSettings` | `YL Axiom` |
| Call greeting / summary prefix | `CallPolicy` (both old defaults still migrate), `CallHistory` | `YL Axiom` |
| Self-check report, details and test pages | `SelfCheckReport` (`core`), `AndroidSelfCheck`, `assets/selfcheck/page*.html` | `YL Axiom` |
| Task failure text, exported report names | `RemoteTaskHub`, `TargetTaskReturn`, `RunTimelineScreen`, `TaskReportExportMenu` | `YL Axiom` |
| Video error text | `AndroidVideoGenerationPort` | `YL Axiom` |
| Mini-app JS fallback strings | `assets/miniapp-lib/1/mika-ui.js` | `YL Axiom` |
| Brand icon and logo | `brand/yl-axiom-{icon,mark,logo}.{svg,png}`, `drawable-nodpi/mika_launcher_art.png`, `drawable/ic_notification.xml` | geometric A + amber diamond |

`FORK(ui)` markers were added to touched upstream Kotlin files; rows S53–S72 in
`docs/fork/DELTA.md` record them. Existing `brand/yl-axiom-logo.svg` has outlined wordmark paths
(no font dependency).

## Install identity and updates

- Application id: `com.ylaxiom.app` (`forkAppId` in `gradle.properties`). Namespace stays
  `com.wangzan101.mika`.
- Debug signing key: `app/signing/yl-axiom-debug.p12` (PKCS12, alias `androiddebugkey`,
  password `android`). Committed so GitHub Actions and local debug builds share one signature and
  Android accepts Action builds as in-place updates. Debug-only key, not a secret.
- One fresh install is needed after the app id change; after that Action builds with the same id
  and key update in place.

## Kept as Mika on purpose (do not rename without a migration plan)

- Namespace and package/class names: `com.wangzan101.mika`, `MikaApp`, `MikaTheme`, `MikaType`,
  `MikaIcons`, `MikaLinks`, etc. (application id is different: `com.ylaxiom.app`).
- Storage folders and markers: `/sdcard/Mika/...`, `Music/Mika`, `Pictures/Mika`, `Movies/Mika`,
  `Download/Mika`, `Mika Browser`, workspace marker `.mika-workspace.json`, preferences keys.
- Resource keys and XML file names: `app_name`, `welcome_title`, `strings_*.xml`, `mika_launcher_art`.
- Tool names, MCP bridge names, HTTP User-Agent/client ids, wake-lock tags, log tags, script/JS
  identifiers (`mika-ui.js`, `MikaBridge`, `window.mika`, `class="mika-*"`).
- Model prompts and persona defaults: `PhoneDesk` cues, `CallSummaryGenerator` prompt,
  `VoiceBriefingConversation`, `CodingAgentPrompt`, persona default assistant name "Mika".
- Legacy data text: `CallMsg.zh` values (used to recognize old call records),
  `PERSONAL_INFERRED_MARK`. Both old default call greetings are migrated in `CallPolicy`.
- Technical visible text kept: URLs (`github.com/wangzan101/Mika/...`), `mika` command and sandbox
  script, `mika-<version>-gpl-sources.tar.gz` archive name, `mika@…` paired-device example,
  `my_mika_bot` example username, `MIKA_TRANSLATE_KEY` example env var, upstream license text and
  `THIRD_PARTY_NOTICES.md`.

## Still mentions Mika (not user-facing UI)

- Agent/tool hints and model-facing messages in `cap/phone/a11y/*`, `cap/phonedata/*`,
  `cap/sandbox/*`, `media/AndroidTranscribePort`, and core capability/tool messages (e.g.
  "Mika reached its per-task ... budget") and prompts. These keep prompt/tool behavior and tests
  stable; change only with a prompt/golden plan.
- Code comments, logs, class/tag names, test data strings and upstream URLs.
- `personal/PersonalRuntime.kt` inferred-memory mark (stored format).
- `about/Releases.kt` fallback APK name and update feed URLs point at upstream releases.

## Verification status

- Resource pass parsed cleanly (XML) and `tools/i18n` unit tests pass (13/13).
- App unit tests and androidTest expectations that asserted the old visible strings were updated
  to `YL Axiom`; they have not been run here (no JDK/Android SDK).
- Launcher icon, notification vector and brand assets not yet seen on a device.
