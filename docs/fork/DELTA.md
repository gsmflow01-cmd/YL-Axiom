# Delta ledger — everything we change in upstream files

**Rule:** every line added to an upstream file carries a `FORK(<area>)` marker and an entry here.
`ForkDeltaTest` fails if the two disagree.

Status values: `planned` (not yet written) · `applied` (in the tree) · `removed` (upstream caught up).

## Upstream files we plan to touch

| # | File | Change | Marker | Status |
|---|---|---|---|---|
| S1 | `core/src/main/kotlin/com/wangzan101/mika/core/remote/RemoteEndpoints.kt` | compose the fork workspace tool group into the MCP/HTTP handler (one argument) | `FORK(pc-bridge)` | planned |
| S2 | `core/src/main/kotlin/com/wangzan101/mika/core/mcp/PhoneTools.kt` | accept and pass through the optional group | `FORK(pc-bridge)` | planned |
| S3 | `app/src/main/java/com/wangzan101/mika/task/OriginCapabilities.kt` | one row: which `RunOrigin` gets workspace tools (default: none) | `FORK(pc-bridge)` | planned |
| S4 | `app/src/main/java/com/wangzan101/mika/ui/Navigation.kt` | one `Route` entry + one branch for the Workspace tab | `FORK(ui)` | planned |
| S5 | `app/src/main/java/com/wangzan101/mika/MikaApp.kt` | one lazy delegate for the fork registrations | `FORK(pc-bridge)` | planned |

Total planned: **5 files, 1 line each.** If this grows past ~6 lines, the design is wrong — move the
logic into a new file and reduce the seam instead.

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
