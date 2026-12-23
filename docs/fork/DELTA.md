# Delta ledger — everything we change in upstream files

**Rule:** every line added to an upstream file carries a `FORK(<area>)` marker and an entry here.
`ForkDeltaTest` fails if the two disagree.

Status values: `planned` (not yet written) · `applied` (in the tree) · `removed` (upstream caught up).

## Upstream files we plan to touch

| # | File | Change | Marker | Status |
|---|---|---|---|---|
| S1 | `core/src/main/kotlin/com/wangzan101/mika/core/remote/RemoteEndpoints.kt` | compose the fork workspace tool group into the MCP/HTTP handler (one argument) | `FORK(pc-bridge)` | applied |
| S2 | `core/src/main/kotlin/com/wangzan101/mika/core/mcp/PhoneTools.kt` | accept and pass through the optional group | `FORK(pc-bridge)` | applied |
| S3 | `app/src/main/java/com/wangzan101/mika/task/OriginCapabilities.kt` | one row: which `RunOrigin` gets workspace tools (default: none) | `FORK(pc-bridge)` | planned |
| S4 | `app/src/main/java/com/wangzan101/mika/ui/Navigation.kt` | `Route` entry `PairComputer` + branch in `MainActivity` (no coding page: coding is a sidebar tab) | `FORK(ui)` | applied |
| S5 | `app/src/main/java/com/wangzan101/mika/MikaApp.kt` | lazy delegates `pairComputers` (wraps `McpServerStore`) and `codingWorkspaces` (new store) | `FORK(pc-bridge)` | applied |
| S6 | `app/build.gradle.kts` | `applicationId` reads the optional `forkAppId` property, default unchanged | `FORK(pc-bridge)` | applied |
| S7 | `gradle.properties` | one key `forkAppId=com.ylaxiom.app` (was `com.wangzan101.mika.forkdev` until 2026-12-18) | `FORK(pc-bridge)` | applied |
| S8 | `app/src/main/java/com/wangzan101/mika/chat/ui/ChatDrawer.kt` | Chat / Code switch under the brand and a `codingSlot` that replaces the chat list (no coding page) | `FORK(pc-bridge)` | applied |
| S9 | `app/src/main/java/com/wangzan101/mika/chat/ui/ChatWithDrawer.kt` | holds the tab state and builds `codingSlot` from the view model, the workspace store and the paired computers; a device workspace folder is a child of the picked device root (`DeviceRoot`), and a sandbox workspace (flag from the sidebar) keeps the project's own app-storage folder | `FORK(pc-bridge)` | applied |
| S10 | `app/src/main/java/com/wangzan101/mika/ui/MainActivity.kt` | `PairComputer` branch only; the coding route and its two call sites are gone | `FORK(pc-bridge)` | applied |
| S11 | `app/src/main/java/com/wangzan101/mika/cap/sandbox/SandboxDirs.kt` | optional context, and `workspace(key)` asks `DeviceFolders` first so a device workspace can bind a phone folder | `FORK(coding)` | applied |
| S12 | `app/src/main/java/com/wangzan101/mika/MikaApp.kt` | startup step: `DeviceFolders.restore` re-lists workspace folders on shared storage; `CodingGitSetup.ensure` writes the sandbox git defaults (name, email, `main`) | `FORK(coding)` | applied |
| S13 | `app/src/main/java/com/wangzan101/mika/task/TaskRun.kt` | `liveEvents` shows a workspace path as its real folder (`WorkspacePaths.real`): the folder that the sandbox binds at `/workspace` for the resolved workspace key (phone folder, project folder or conversation folder in app storage) | `FORK(coding)` | applied |
| S14 | `app/src/main/java/com/wangzan101/mika/task/RunPrepStages.kt` | `assemblePrompt` appends the coding system prompt for a Code-tab chat (no prefilled message) and ensures the sandbox git defaults; `assembleRecord` wraps the run sink with `WorkspacePaths.sink`, so the stored run report shows the real folder too | `FORK(coding)` | applied |
| S15 | `app/src/main/java/com/wangzan101/mika/task/OriginCapabilities.kt` | one row: a Code-tab run gets the `git_*` tool group | `FORK(git)` | planned |
| S16 | `core/src/main/kotlin/com/wangzan101/mika/core/assembly/TaskTools.kt` | one parameter `git: GitPort?` and one provider row: register the fork `git_*` group (null keeps it out) | `FORK(git)` | applied |
| S17 | `app/src/main/java/com/wangzan101/mika/chat/ui/ChatWithDrawer.kt` | one line: the Git panel entry for a Code conversation | `FORK(git)` | removed — the entry is a chip in `fork/ui/CodingSidebar.kt`, a fork file; upstream keeps no edit |
| S18 | `app/src/main/java/com/wangzan101/mika/MikaApp.kt` | lazy delegates `gitLogins` and `gitBindings` (fork stores) | `FORK(git)` | removed — the panel builds `GitLoginStore` from `context.filesDir` itself; a device workspace needs no extra store |
| S19 | `core/src/main/kotlin/com/wangzan101/mika/core/cap/sandbox/SandboxGroup.kt` | `RunCommand.approvalRisk(args)`: a `git push`/`pull` asks, a force push or `reset --hard` is irreversible (`GitShellPolicy`) | `FORK(git)` | applied |
| S20 | `app/src/main/java/com/wangzan101/mika/task/RunToolStage.kt` | one argument: `git = CodingGitTools.port(...)`, so only a Code-tab chat gets the group | `FORK(git)` | applied |
| S21 | `app/src/main/java/com/wangzan101/mika/ui/components/Dialog.kt` | container only: app surface, radius and insets in place of the Material dialog box; same parameters, so every form changes at once | `FORK(ui)` | applied |
| S22 | `app/src/main/java/com/wangzan101/mika/chat/ui/ChatMoreMenu.kt` | two optional rows, GitHub and Explorer, plus a plain-string `MenuRow`; both are null unless a code workspace is open | `FORK(coding)` | applied |
| S23 | `app/src/main/java/com/wangzan101/mika/chat/ui/ChatScreen.kt` | reads the workspace behind the chat and hosts the two full screens over it (three small spots); the Explorer gets the phone folder, or the app-storage project folder for a sandbox workspace | `FORK(coding)` | applied |
| S24 | `app/src/main/java/com/wangzan101/mika/fork/git/GitHubApi.kt` | two read-only list calls, `listPullRequests` and `listIssues`, plus the raw body on `Reply`; no existing call changes shape | `FORK(coding)` | applied |
| S25 | `app/src/main/java/com/wangzan101/mika/fork/ui/GitSheet.kt` | the repo half is now tabbed (Changes, Branches, History, Pull requests, Issues) and draws the diff with `GitDiffView`; git calls and login state are unchanged | `FORK(coding)` | applied |
| S26 | `app/src/main/java/com/wangzan101/mika/fork/ui/CodingScreens.kt` | keeps only the full-screen shell and the round close button; the Explorer moved to `CodingExplorer.kt` | `FORK(coding)` | applied |
| S27 | `app/src/main/java/com/wangzan101/mika/cap/sandbox/ProcRunner.kt` | `--link2symlink` only for a workspace inside the app sandbox: a phone folder (shared storage) has no symlinks, and the emulated `link()` lost git's object files ("unable to write file .git/objects/…: No such file or directory") | `FORK(coding)` | applied |

Note: S15 is not needed. The gate is "this conversation is a Code-tab chat" (`CodingGitTools`), not
the run origin, so `OriginCapabilities` keeps its table. The capability is also dropped by the
assembler for child, condition-check and guest runs, which only allow `web`, `sandbox` and `miniapp`.

Total: **9 upstream files**, each with a small seam. If a seam grows into a screen, the design is
wrong — move the logic into a new file under `app/.../fork/` and reduce the seam instead.

## Test registrations (applied)

Upstream's repo rules are mechanical and know only upstream's tree. Our fork adds two things they must
be told about; each is a registration row, not a rule change, and each line carries its marker.

| # | File | Change | Marker | Status |
|---|---|---|---|---|
| T1 | `core/src/test/kotlin/com/wangzan101/mika/core/RepoRulesTest.kt` | `repoRootHoldsOnlyKnownEntries`: add `.memory` and `AGENTS.md` to the allowed root entries | `FORK(memory)` | applied |
| T2 | `core/src/test/kotlin/com/wangzan101/mika/core/DocsConsistencyTest.kt` | `docsMentionOnlyThingsThatExist`: skip `docs/fork/` (ledger names `planned` paths; `docs/fork/input/` is superseded) | `FORK(fork-layer)` | applied |

T1 is a fork-wide fact, not a pc-bridge one: it lands on `fork/base`, not on `fork/pc-bridge`.

## Fallbacks (use when a rebase makes S1/S2 expensive)

- Register a sibling route beside `/api/v1` in the same handler instead of changing argument shapes.
- Drop S5 entirely by constructing the fork registrations inside `McpRuntime`'s existing wiring.
- Drop S4 by making the Workspace surface a mode of the existing chat screen.

## Upstream picks

This ledger is about seams we add. Upstream fixes we take into the fork stay in ordinary commits on a
pick branch, not in this file. List, reasons and skipped items: [`upstream-picks.md`](upstream-picks.md).

## YL Axiom visible brand (branch `fork/yl-axiom-ui`, all `FORK(ui)`, applied)

Display name only; every internal identifier, storage folder, resource key, tool name and prompt
stays "Mika". Inventory and remaining full-transform list: `.memory/brand-rename.md`.

| # | File | Change | Marker | Status |
|---|---|---|---|---|
| S28 | `app/src/main/res/values/strings.xml` | `app_name` value -> `YL Axiom` | `FORK(ui)` | applied |
| S29 | `app/src/main/res/values/strings_setup.xml` | `welcome_title` value -> `YL Axiom` | `FORK(ui)` | applied |
| S30 | `app/src/main/res/values-ar/strings_setup.xml` | `welcome_title` value -> `YL Axiom` | `FORK(ui)` | applied |
| S31 | `app/src/main/res/values-b+zh+Hant/strings_setup.xml` | `welcome_title` value -> `YL Axiom` | `FORK(ui)` | applied |
| S32 | `app/src/main/res/values-es/strings_setup.xml` | `welcome_title` value -> `YL Axiom` | `FORK(ui)` | applied |
| S33 | `app/src/main/res/values-fa/strings_setup.xml` | `welcome_title` value -> `YL Axiom` | `FORK(ui)` | applied |
| S34 | `app/src/main/res/values-in/strings_setup.xml` | `welcome_title` value -> `YL Axiom` | `FORK(ui)` | applied |
| S35 | `app/src/main/res/values-ja/strings_setup.xml` | `welcome_title` value -> `YL Axiom` | `FORK(ui)` | applied |
| S36 | `app/src/main/res/values-ko/strings_setup.xml` | `welcome_title` value -> `YL Axiom` | `FORK(ui)` | applied |
| S37 | `app/src/main/res/values-pt/strings_setup.xml` | `welcome_title` value -> `YL Axiom` | `FORK(ui)` | applied |
| S38 | `app/src/main/res/values-ru/strings_setup.xml` | `welcome_title` value -> `YL Axiom` | `FORK(ui)` | applied |
| S39 | `app/src/main/res/values-tr/strings_setup.xml` | `welcome_title` value -> `YL Axiom` | `FORK(ui)` | applied |
| S40 | `app/src/main/res/values-vi/strings_setup.xml` | `welcome_title` value -> `YL Axiom` | `FORK(ui)` | applied |
| S41 | `app/src/main/res/values-zh/strings_setup.xml` | `welcome_title` value -> `YL Axiom` | `FORK(ui)` | applied |
| S42 | `app/src/main/java/com/wangzan101/mika/chat/ui/ChatDrawer.kt` | drawer wordmark uses `ForkBrand.NAME` (in addition to S8) | `FORK(ui)` | applied |
| S43 | `app/src/main/java/com/wangzan101/mika/chat/ui/ChatCopy.kt` | `APP_TITLE` uses `ForkBrand.NAME` | `FORK(ui)` | applied |
| S44 | `app/src/main/java/com/wangzan101/mika/about/ui/AboutScreen.kt` | about title uses `ForkBrand.NAME` | `FORK(ui)` | applied |
| S45 | `app/src/main/java/com/wangzan101/mika/personal/ui/PersonalAgentScreen.kt` | three wordmarks use `ForkBrand.NAME` | `FORK(ui)` | applied |
| S46 | `app/src/main/java/com/wangzan101/mika/capsule/CapsuleCardModel.kt` | idle capsule title uses `ForkBrand.NAME` | `FORK(ui)` | applied |
| S47 | `app/src/main/java/com/wangzan101/mika/capsule/CapsuleContent.kt` | `IDLE` title uses `ForkBrand.NAME` | `FORK(ui)` | applied |
| S48 | `app/src/main/java/com/wangzan101/mika/capsule/CapsuleChatCard.kt` | blank chat title fallback uses `ForkBrand.NAME` | `FORK(ui)` | applied |
| S49 | `app/src/main/java/com/wangzan101/mika/capsule/CapsuleCardFrames.kt` | blank task title fallback uses `ForkBrand.NAME` | `FORK(ui)` | applied |
| S50 | `app/src/main/java/com/wangzan101/mika/task/TaskNotifications.kt` | preparing notification title uses `ForkBrand.NAME` | `FORK(ui)` | applied |
| S51 | `app/src/main/java/com/wangzan101/mika/task/TaskService.kt` | notice title and idle describe title use `ForkBrand.NAME` | `FORK(ui)` | applied |
| S52 | `app/build.gradle.kts` | debug signing config uses the committed `app/signing/yl-axiom-debug.p12` (PKCS12), so CI and local debug builds share one key and install as updates | `FORK(ui)` | applied |
| S53 | `app/src/main/res/values*/strings*.xml` (835 files, 13 locales) | visible `Mika`/`میکا` text in string/plural/array items -> `YL Axiom` (5,693 elements). Technical text kept: URLs, `mika` command, `mika@…`, `my_mika_bot`, `MIKA_TRANSLATE_KEY`, `mika-<version>-gpl-sources.tar.gz`, `Music/Mika`, `Pictures/Mika`, `Movies/Mika`, `/sdcard/Mika` | `FORK(ui)` | applied |
| S54 | `brand/yl-axiom-*.svg`, `brand/yl-axiom-*.png`, `app/src/main/res/drawable-nodpi/mika_launcher_art.png`, `app/src/main/res/drawable/ic_notification.xml` | new YL Axiom brand assets: geometric A + amber diamond mark, icon, horizontal logo; launcher art and notification icon replaced | `FORK(ui)` | applied |
| S55 | `app/src/main/java/com/wangzan101/mika/fork/ui/CodingProjectDialog.kt`, `CodingSidebar.kt`, `GitSheet.kt` | hard-coded Code/Git UI copy uses `ForkBrand.NAME` | no marker needed (fork files) | applied |
| S56 | `app/src/main/java/com/wangzan101/mika/capsule/CapsuleContent.kt` | `describe()` fallback uses `ForkBrand.NAME` | `FORK(ui)` | applied |
| S57 | `app/src/main/java/com/wangzan101/mika/chat/ui/MessageMenu.kt`, `self/AndroidSelfPort.kt`, `mcp/ui/McpScreen.kt`, `cap/phonedata/DeviceData.kt`, `cap/phone/shell/ShellService.kt` | clipboard label -> `YL Axiom` | `FORK(ui)` | applied |
| S58 | `app/src/main/java/com/wangzan101/mika/about/ApkUpdater.kt` | update download notification title -> `YL Axiom <version>` | `FORK(ui)` | applied |
| S59 | `app/src/main/java/com/wangzan101/mika/about/Diagnostics.kt` | diagnostics header -> `YL Axiom 诊断信息 / YL Axiom diagnostics` | `FORK(ui)` | applied |
| S60 | `app/src/main/java/com/wangzan101/mika/about/ui/LicensesScreen.kt` | own license entry name -> `YL Axiom` | `FORK(ui)` | applied |
| S61 | `app/src/main/java/com/wangzan101/mika/backup/BackupEngine.kt` | newer-backup message -> `YL Axiom` | `FORK(ui)` | applied |
| S62 | `app/src/main/java/com/wangzan101/mika/settings/McpServerStore.kt` | MCP client name and OAuth result page heading -> `YL Axiom` | `FORK(ui)` | applied |
| S63 | `app/src/main/java/com/wangzan101/mika/mcp/McpRuntime.kt` | MCP client config example key `yl-axiom` | `FORK(ui)` | applied |
| S64 | `app/src/main/java/com/wangzan101/mika/slack/SlackRuntime.kt`, `slack/ui/SlackSettings.kt` | Slack bot fallback name -> `YL Axiom` | `FORK(ui)` | applied |
| S65 | `app/src/main/java/com/wangzan101/mika/calls/CallPolicy.kt` | default call greeting -> `YL Axiom`; both old defaults still migrate | `FORK(ui)` | applied |
| S66 | `app/src/main/java/com/wangzan101/mika/calls/CallHistory.kt` | support summary prefix -> `YL Axiom audio:` | `FORK(ui)` | applied |
| S67 | `app/src/main/java/com/wangzan101/mika/selfcheck/AndroidSelfCheck.kt` | self-check report details -> `YL Axiom` | `FORK(ui)` | applied |
| S68 | `core/src/main/kotlin/com/wangzan101/mika/core/selfcheck/SelfCheckReport.kt` | report header -> `YL Axiom self-check`; core test updated | `FORK(ui)` | applied |
| S69 | `app/src/main/java/com/wangzan101/mika/task/RemoteTaskHub.kt`, `TargetTaskReturn.kt`, `task/ui/RunTimelineScreen.kt`, `task/ui/TaskReportExportMenu.kt` | task failure text and exported report file names -> `YL Axiom` | `FORK(ui)` | applied |
| S70 | `app/src/main/java/com/wangzan101/mika/media/AndroidVideoGenerationPort.kt` | invalid first-frame error text -> `YL Axiom` | `FORK(ui)` | applied |
| S71 | `app/src/main/assets/miniapp-lib/1/mika-ui.js`, `app/src/main/assets/selfcheck/page.html`, `page-ar.html` | mini-app fallback strings and self-check page text -> `YL Axiom` | n/a (assets) | applied |
| S72 | app unit tests + `app/src/androidTest` UI tests expecting the renamed strings | expected text updated to `YL Axiom` | n/a (tests) | applied |
| S73 | `app/src/main/java/com/wangzan101/mika/chat/ui/DrawerNav.kt`, `ChatDrawer.kt`, `ChatWithDrawer.kt` | upstream sidebar order port (`cc1d84457`): `channels`/`browser` first, `RaisedNav` one-time raise, new Channels entry and callback | `FORK(ui)` | applied |
| S74 | `app/src/main/java/com/wangzan101/mika/settings/ui/SettingsScreen.kt`, `SettingsNavigation.kt` | optional `openPage` argument so the sidebar can open a settings page directly; `SettingsPage` made public; home cards without group labels (`d3025b546`) | `FORK(ui)` | applied |
| S75 | `app/src/main/java/com/wangzan101/mika/ui/MainActivity.kt` | `openSettingsPage` state; `onChannels` opens Messaging channels | `FORK(ui)` | applied |
| S76 | `app/src/main/java/com/wangzan101/mika/ui/theme/Icons.kt` | added `Sliders` (`d3025b546`) and `Cup`, `Car`, `Bag`, `Video` (`8f6a75fc3`) | `FORK(ui)` | applied |
| S77 | `app/src/main/java/com/wangzan101/mika/chat/ui/ChatEmptyState.kt`, `EmptyIdeas.kt`, `IdeaLibrary.kt`, `ChatCopy.kt`, `ChatScreen.kt`, `ChatScreenStyles.kt`, `empty_ideas.json` | quiet empty chat port (`8f6a75fc3`): nebula removed, three idea chips, no `EMPTY_VALUE`/`blurb`, `EmptyIdeaText` | upstream port | applied |
| S78 | `app/src/test/java/com/wangzan101/mika/chat/ui/DrawerNavTest.kt`, `EmptyIdeasTest.kt`, `IdeaLibraryTest.kt`, `ChatCopyTest.kt`, `app/src/test/java/com/wangzan101/mika/settings/ui/SettingsSearchIndexTest.kt` | upstream tests for the ported UI (`cc1d84457`, `d3025b546`, `8f6a75fc3`), adapted to keep the fork `memory` key | n/a (tests) | applied |
| S79 | `app/src/main/java/com/wangzan101/mika/ui/components/Controls.kt` | buttons use black/white instead of the accent color (`d1a6f064a`); switch off track is darker and the thumb gets a soft shadow (`8add78f99`) | upstream port | applied |
| S80 | `app/src/main/java/com/wangzan101/mika/ui/theme/Tokens.kt`, `app/src/main/java/com/wangzan101/mika/chat/ui/ChatScreenStyles.kt`, `ChatTurn.kt`, `docs/dev/ui.md` | four-corner chat bubbles and steer pill, no 6dp tail (`0fc4942c2`); `AnswerBubbleJoined` removed, grouped replies use `AnswerBubble` | upstream port | applied |
| S81 | `app/src/main/java/com/wangzan101/mika/ui/components/Controls.kt`, `settings/ui/UsageScreen.kt`, `capsule/CapsuleInputRow.kt`, `personal/ui/PersonalAgentScreen.kt` | selected tab/segment controls use the black/white button colors (`c.ink` fill, `c.surface` text) instead of accent or white pill; segment shadow removed | `FORK(ui)` | applied |
| S82 | `app/src/main/java/com/wangzan101/mika/chat/ui/ChatComposer.kt` | overlay `ComposerGlowBorder` (fork file `fork/ui/ComposerGlow.kt`) while `busy || working`: animated orbiting accent glow on the composer edge, steady ring when reduce motion is on | `FORK(ui)` | applied |
| S83 | `fork/ui/ComposerGlow.kt` | glow kept on the existing composer border line only (inside the edge, no outside halo/orbit), theme accent; steady ring when reduce motion is on | fork file | applied |
| S84 | `fork/ui/SidebarModeSwitch.kt` | sidebar Chat/Code active segment uses theme accent (`c.accent` fill, `c.onAccent` content) instead of black/white | fork file | applied |

## Removed

_(none yet)_

## Upstream equivalents to watch for

When upstream ships any of these, our corresponding seam should be deleted rather than maintained:

| Upstream feature to watch | Would let us delete |
|---|---|
| A workspace-scoped file/shell tool group on `/mcp` | S1, S2, `core/fork/WorkspaceToolGroup.kt` |
| A coding/workspace surface in the app | S4, `app/fork/ui/WorkspaceRoute.kt`, `coding/` |
| First-class external-MCP presets including a PC shell server | most of `companions/mika-pc/` |
| Built-in PC/host bridge in `docs/computer*` | `companions/mika-pc/` entirely |
