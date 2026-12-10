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
| S4 | `app/src/main/java/com/wangzan101/mika/ui/Navigation.kt` | `Route` entries (`PairComputer`, `Coding`) + branches in `MainActivity` | `FORK(ui)` | applied |
| S5 | `app/src/main/java/com/wangzan101/mika/MikaApp.kt` | one lazy delegate `pairComputers` (wraps `McpServerStore`) | `FORK(pc-bridge)` | applied |
| S6 | `app/build.gradle.kts` | `applicationId` reads the optional `forkAppId` property, default unchanged | `FORK(pc-bridge)` | applied |
| S7 | `gradle.properties` | one key `forkAppId=com.wangzan101.mika.forkdev` | `FORK(pc-bridge)` | applied |
| S8 | `app/src/main/java/com/wangzan101/mika/chat/ui/ChatDrawer.kt` | optional `onCoding` sidebar entry for the coding tab | `FORK(pc-bridge)` | applied |
| S9 | `app/src/main/java/com/wangzan101/mika/chat/ui/ChatWithDrawer.kt` | pass `onCoding` through to `ChatDrawer` | `FORK(pc-bridge)` | applied |

Total planned: **5 files, 1 line each.** If this grows past ~6 lines, the design is wrong — move the
logic into a new file and reduce the seam instead.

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
