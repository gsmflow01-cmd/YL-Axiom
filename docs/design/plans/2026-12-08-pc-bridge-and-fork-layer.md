# Plan — PC Bridge & Workspace/Coding addon as a thin fork delta

**Date:** 2026-12-08
**Status:** proposal (not approved, nothing implemented)
**Inputs (archived, superseded):** [`docs/fork/input/`](../../fork/input/) — `PRD.md`, `PRD-PC-BRIDGE.md`, `IMPLEMENTATION_PROMPT.md`
**Constraint that shapes everything:** this repository is a **fork** (`ylstack1/Private-Mika`) of
upstream `wangzan101/Mika`. Every change must survive `git rebase upstream/main`, and must be
deletable in one piece when upstream ships an equivalent.

Companion documents: [`docs/fork/README.md`](../../fork/README.md) (sync policy) and
[`docs/fork/DELTA.md`](../../fork/DELTA.md) (the ledger of every upstream file we touch).

---

## 1. Verdict on the idea

The idea is sound in intent — let a computer drive both the PC and the phone through one surface —
but **most of the specified system already exists upstream**, and two parts of the specification
would move us backwards. Building `mika-cli-server/` as written would create a second server and a
second CLI to maintain, which is the opposite of "compatible with upstream".

### 1.1 Already upstream — do not rebuild

| PRD item | Upstream reality |
|---|---|
| "Mika CLI" on the PC | `companions/mika` — Python 3.10+ CLI (`mika_cli.py`) with `devices`, `connect`, `doctor`, `screen`, `ui`, `task run/wait/status/answer/steer/cancel/list/download/export` |
| MCP server endpoint | `core/mcp/McpRpc.kt`, `McpServer.kt` at `PATH = "/mcp"`, protocol constant `MODERN = "2026-07-28"` |
| HTTP task API | `core/remote/RemoteTaskApi.kt`, `ROOT = "/api/v1"` |
| `mika_run_task`, `mika_task_status`, `mika_wait_task`, `mika_answer`, `mika_cancel_task`, `mika_list_tasks` | `core/mcp/McpTaskTools.kt` (exact names, tests in `McpTaskToolsTest`) |
| `mika_device_state`, `mika_wake_device`, `mika_unlock_device` | `core/mcp/McpDeviceTools.kt` |
| File transfer, run export | `mika_upload_file`, `mika_download_file`, `mika_export_task` |
| ADB forward to `127.0.0.1:8765`, `mcp-usb.json` token | documented in `docs/computer.en.md`, `docs/mcp.en.md`; USB + Wi-Fi each have their own switch and token |
| "Desktop Commander as backend" | **Mika is already an MCP client**: `core/cap/mcp/`, `McpServerStore`, `McpCatalogAssets`, stdio launcher through the Android sandbox. Adding Desktop Commander is *configuration*, not code |
| "Workspace" concept | `WorkspaceKey` (`Conversation` / `Project`), sandbox dirs `c-<id>` / `p-<id>`, project env store, per-workspace `TerminalHub` shells |
| Coding/shell execution | `cap/sandbox` tools (Python / Node / shell), one workspace per conversation or project |

Consequence: **Phase 1 of `PRD.md` (PC proxy combining Mika + Desktop Commander) is largely a
configuration and packaging task, not a new program.** The delta is small.

### 1.2 Genuinely new — this is our work

| Item | Why it is new |
|---|---|
| **A1. Workspace-scoped FS/shell over the remote API** (`remote_fs_*`, `remote_shell_run`, `workspace_*`) | Today the remote API is *task-oriented*: a computer can hand Mika a goal, not browse a workspace. This is AND-12 / BR-03 / BR-04 |
| **A2. Phone-side Workspace / Coding tab** with a separate coding system prompt | AND-01…AND-11. Must reuse `Project` + sandbox + `TerminalHub`, not invent a parallel store |
| **A3. PC-local FS/shell reachable from the phone** (optional direction) | The phone today cannot read the PC. Either attach Desktop Commander as an MCP server (config), or expose PC ops through our own companion (code) |

### 1.3 Corrections the specification needs

1. **A bearer token for the phone is written in plaintext** — the same `sk…` value appears twice in
   `IMPLEMENTATION_PROMPT.md` and twice in `PRD-PC-BRIDGE.md` (both currently untracked, but one
   `git add` from being committed), and in the proposed `config.json`. Upstream stores tokens encrypted on-device (`KeystoreKeyCipher`). **Rotate it if it
   is still valid** — it grants task access to that phone — and take the token from
   `config`/env/`--token-file` at runtime; never write it to a tracked file. See Phase 0.
2. **The documents are stale for this machine.** `IMPLEMENTATION_PROMPT.md` points at
   `E:/ylstack-space/Developments/opensource/AI/agents/Mika/…`, `.pi/mcp.json`, and
   `mika-mobile-fs/` — none exist in this workspace. Paths must be relative to this repo.
3. **The two PRDs contradict each other on transport.** `PRD.md` PC-01 requires a *stdio* MCP proxy;
   `PRD-PC-BRIDGE.md` requires an *own HTTP+WS server with no MCP*. Pick one. For a fork, prefer
   upstream's existing combination: `/mcp` (Streamable HTTP) + `/api/v1`, and stdio only where a
   client cannot do HTTP.
4. **A WebSocket-first design is behind upstream's protocol level.** The current MCP revision is
   **2026-07-28**; that revision removed the GET stream endpoint and *protocol-level sessions* from
   Streamable HTTP. Upstream already declares `2026-07-28`. A hand-rolled WS protocol would be a
   parallel, less compatible surface. WebSocket stays only for the local task desk UI, where
   upstream already uses loopback HTTP.
5. **"3 layers max" is not a security property.** Desktop Commander's own documentation states
   `allowedDirectories` constrains *file tools only* — terminal commands can still reach other paths.
   Our seam must enforce allow-listing and a command blocklist itself; do not present the layer count
   as safety.
6. **Port ownership.** `8765` is the phone's listening port reached through `adb forward`. A fixed
   `8766` is acceptable but must be configurable and must fail loudly if taken; `mika ui` deliberately
   uses a random loopback port.

---

## 2. Corrected target architecture

```
Desktop agent (Claude Code / Codex / Cursor …)
  │  MCP (Streamable HTTP, or stdio shim)
  ▼
Mika PC companion  ── companions/mika-pc/   (NEW, standalone, zero upstream edits)
  ├─ attaches Desktop Commander as an MCP server       ← config, not code
  ├─ forwards phone ops to http://127.0.0.1:8765/mcp   ← existing upstream contract
  └─ serves our workspace tools locally                ← thin, optional
  │
  ▼  adb forward tcp:8765 tcp:8765
Mika on Android  ── /mcp + /api/v1 (upstream)
  └─ our delta: workspace-scoped fs/shell tool group + Workspace/Coding tab
```

Direction that needs **no new component at all**: attach Desktop Commander directly to Mika's MCP
client list on the phone, so Mika's agent can use PC files/shell through an existing feature.

---

## 3. Fork discipline — how our changes survive an upstream update

Rules, in priority order. Full text in [`docs/fork/README.md`](../../fork/README.md).

1. **Prefer a new file over an edit.** A new file never conflicts. `companions/mika-pc/`,
   `app/.../fork/…`, `docs/design/…` are all conflict-free by construction.
2. **One concern per file, ≤ ~300 lines.** A file that does one thing can be deleted in one commit
   when upstream ships the same thing.
3. **Every line added to an upstream file carries a marker**: `// FORK(pc-bridge): <why>` (Kotlin)
   or `# FORK(pc-bridge): <why>` (Python). Markers are the whole conflict-resolution strategy:
   `grep -rn "FORK(pc-bridge)"` must list exactly the lines we own.
4. **Registration, not modification.** Where upstream has a table or a registry, add a *row*; do not
   restructure the table. Target: at most ~6 one-line edits in upstream files in total.
5. **Dark by default.** Everything is behind `ForkFeatures.pcBridge` (default `false`). If an upstream
   sync breaks our delta, we ship with the flag off instead of blocking the update.
6. **Rebase, never merge.** `git fetch upstream && git rebase upstream/main` on a `fork/*` branch. Our
   history stays a short ordered patch series so `git rebase --onto` can replay it.
7. **Ledger.** Every upstream file touched is listed in `docs/fork/DELTA.md` with the marker, the
   reason, and the upstream equivalent that would let us delete it.
8. **A test enforces 3 and 7** — `ForkDeltaTest` (new file, no upstream edit): every
   `FORK(pc-bridge)` marker in the tree must appear in `DELTA.md`, and every entry in `DELTA.md` must
   still exist. A stale ledger fails the build; that is what makes "later refactor when upstream
   ships it" mechanical instead of archaeological.

---

## 4. Registration base — small files, one per concern

All new, all under a fork-owned package/directory. Nothing here is imported by upstream code except
the two registration points noted at the end.

```
companions/mika-pc/                      # A: PC side, Python, zero upstream edits
  pyproject.toml
  README.md
  mika_pc/__main__.py                    # entry: arg parsing only
  mika_pc/config.py                      # token from env/file, never tracked
  mika_pc/mcp_http.py                    # Streamable HTTP client/server shim
  mika_pc/desktop_commander.py           # stdio child-process attach (config-driven)
  mika_pc/phone.py                       # forwards /mcp to 127.0.0.1:8765
  mika_pc/workspace.py                   # workspace registry (PC-local only)
  mika_pc/safety.py                      # allow-list + blocklist, single enforcement point
  tests/

app/src/main/java/com/wangzan101/mika/fork/   # B: Android side, one concern per file
  ForkFeatures.kt                        # one flag object, default off
  ForkRegistrations.kt                   # the ONLY file that calls all registrations
  workspace/WorkspaceTools.kt            # remote_fs_* / remote_shell_run tool group
  workspace/WorkspaceBridge.kt           # maps our calls onto WorkspaceKey + WorkspaceFileGate
  coding/CodingPrompt.kt                 # separate coding system prompt (resource-backed)
  coding/CodingDesk.kt                   # coding conversation surface, reuses DeskRegistry
  ui/WorkspaceRoute.kt                   # the tab's screen

core/src/main/kotlin/com/wangzan101/mika/core/fork/   # C: pure-JVM pieces, testable off-device
  WorkspaceToolGroup.kt                  # tool definitions + arg validation (no Android)
  WorkspaceScope.kt                      # path containment rules, allow-list semantics
```

Why split this way: `WorkspaceScope` is the only part with real logic worth unit-testing, and it stays
in `:core` so it tests on the desktop with fake ports. The Android files are adapters, ~100 lines
each, and each is deletable alone.

### Upstream seams we will touch (the complete list)

| # | File | Change | Marker |
|---|---|---|---|
| S1 | `core/.../remote/RemoteEndpoints.kt` | compose our tool group into `McpTaskTools(...)` (one argument) | `FORK(pc-bridge)` |
| S2 | `core/.../mcp/PhoneTools.kt` *(or a sibling group)* | accept the optional group, pass through | `FORK(pc-bridge)` |
| S3 | `app/.../task/OriginCapabilities.kt` | one row: which origins get workspace tools | `FORK(pc-bridge)` |
| S4 | `app/.../ui/Navigation.kt` | one `Route` entry + one branch | `FORK(pc-bridge)` |
| S5 | `app/.../MikaApp.kt` | one lazy delegate + one pass-through | `FORK(pc-bridge)` |
| S6 | `core/build.gradle.kts` | nothing, if we keep tests in `:core` (preferred) | — |

If S1/S2 prove invasive on rebase, fall back to a separate `/fork-api/v1` endpoint registered beside
`/api/v1` in the same handler — one line, no change to argument shapes.

---

## 5. Phases

Each phase has an exit criterion that is observable, and each is independently abandonable.

### Phase 0 — security (blocking, do first)

- Rotate the token in the three documents if it is still valid; update the phone's computer-access
  setup (`mika connect`) so a fresh token is issued.
- Delete the token from `IMPLEMENTATION_PROMPT.md` and `PRD-PC-BRIDGE.md` (the two files that
  contain it; `PRD.md` is clean); replace with `<from mika connect / --token-file>`.
- Verify no tracked file contains `sk` + 40+ chars: add that check to `ForkDeltaTest`.
- **Exit:** `git grep -nE 'sk[A-Za-z0-9_-]{30,}'` returns nothing, and a fresh `mika connect` works.

### Phase 1 — prove the idea with zero code

- Attach Desktop Commander (`@wonderwhy-er/desktop-commander`, MIT, stdio) to Mika's existing MCP
  client list on the phone via *Add MCP server* (catalog/manual), with an explicit `allowedDirectories`
  and `blockedCommands`.
- From a phone task, ask Mika to read a PC file and run a PC command.
- Document what this cannot do (no workspace scoping, no allow-list beyond DC's, no PC→phone FS).
- **Exit:** written result in `docs/experience/` recording latency, failure modes, and the exact
  config. If this is enough for the user's real use case, **stop here** — phases 2–4 are unnecessary.

### Phase 2 — `companions/mika-pc` (still zero upstream edits)

- Streamable HTTP MCP server on loopback, default `127.0.0.1:8766`, port from config, fail-fast if busy.
- Token from env / `--token-file`; never a tracked file.
- `safety.py` is the single allow-list/blocklist enforcement point; everything else must call it.
- Phone passthrough to `http://127.0.0.1:8765/mcp` reusing upstream tool names unchanged.
- **Exit:** a desktop agent lists tools and completes: one PC file read, one PC shell command, one
  phone task, in one session. `pytest` green. No upstream file modified.

### Phase 3 — workspace FS/shell over the remote API (first real seam)

- `WorkspaceToolGroup` + `WorkspaceScope` in `:core`, adapters in `app/.../fork/workspace/`.
- Reuse `WorkspaceKey` / `WorkspaceFileGate`; do **not** add a second path type or a second root.
- Tools: `workspace_list`, `workspace_read`, `workspace_write`, `workspace_list_files`,
  `workspace_create_folder`, `workspace_delete`, `remote_shell_run` — names from PRD AND-12.
- Read-only by default; writes require an explicit capability row in S3.
- **Exit:** `RemoteParityTest`-style parity (our tools behave the same over `/mcp` and `/api/v1`),
  path-escape tests in `:core` pass, `ForkDeltaTest` green.

### Phase 4 — phone Workspace / Coding tab

- `CodingPrompt.kt` as a new resource-backed prompt; `CodingDesk.kt` reuses `DeskRegistry` and the
  existing conversation storage. No new store, no new conversation format.
- Sandbox-backed (not arbitrary `/sdcard` paths) so it composes with `p-<id>` project workspaces.
- **Exit:** create a workspace, edit a file, run a shell command, and see the same files from the PC
  companion; existing chat tests untouched and passing.

---

## 6. Decisions this plan takes (and the ones it refuses to take)

Taken:
- Reuse upstream `/mcp` + `/api/v1`; no second protocol.
- Desktop Commander is configuration first; code only if Phase 1 fails the real use case.
- Workspace = existing `WorkspaceKey.Project`; no new registry.
- All delta behind one flag, all markers greppable, ledger enforced by a test.

Refused (deliberately unresolved, needs the user):
- Whether the phone should reach PC files at all (privacy surface), or only the reverse.
- Whether the coding tab is a separate `Route` or a mode of the existing chat.
- Whether `companions/mika-pc` ships or only stays local.
- Fixed port `8766` vs. random loopback with a printed URL (upstream's choice for `mika ui`).

---

## 7. Risks

| Risk | Mitigation |
|---|---|
| Upstream refactors `RemoteEndpoints`/`PhoneTools` and S1/S2 conflict | Fall back to a sibling `/fork-api` route (one line); delta stays deletable |
| Phase 4 tempts a parallel workspace store | Explicit rule: reuse `WorkspaceKey`, `ProjectStore`, `TerminalHub`; a review checklist item |
| Desktop Commander's shell escapes `allowedDirectories` | Our `safety.py` enforces its own allow-list and blocklist; document the residual risk |
| Token re-exposed in examples | Phase 0 check in `ForkDeltaTest` runs in CI |
| Fork drifts until rebase is painful | Rebase weekly even with nothing to do; ledger test catches orphaned markers |

---

## 8. Not verified

- No build, test, or app run was performed while writing this plan.
- Tool names and endpoints were read from source and tests (`McpTaskToolsTest`, `RemoteParityTest`),
  not exercised against a phone.
- Upstream CI status and the fork's divergence count are unknown; `git log --oneline` shows upstream
  commits (#1202), so the fork is currently close to upstream.
