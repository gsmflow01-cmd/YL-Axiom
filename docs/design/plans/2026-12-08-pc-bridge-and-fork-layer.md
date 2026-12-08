# Plan — PC Bridge & Workspace/Coding addon as a thin fork delta

**Date:** 2026-12-08
**Status:** revision 2 — target changed by the user's decision (2026-12-08): the PC is a **remote
workspace server** for the phone, and Desktop Commander is dropped. Revision 1 (Desktop Commander
first, PC bridge for desktop agents) is superseded; see §9 for the difference.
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
7. **Desktop Commander is dropped (revision 2, user decision).** It is not installed, not attached
   and not referenced by the product. A second MCP server would give the phone *some* PC tools, but
   no workspace, no allow-list of our own, and no way to pick a project folder. Our own companion
   owns those, so it is the only PC server we ship.

---

## 2. Corrected target architecture

```
PC (paired once from phone Settings)
  mika_pc server ── 0.0.0.0:8766 or 127.0.0.1:8766 + bearer token
    pc_workspace_list / pc_workspace_create / pc_workspace_open
    pc_list_files / pc_read_file / pc_write_file / pc_search_files / pc_shell_run
      each takes an optional `workspace`, default = the opened one
  ▲  LAN (http://<pc-ip>:8766/mcp)  or  USB (`adb forward`, 127.0.0.1:8766)
  │
Mika on Android
  ├─ Settings ▸ Computers —— pair = write one McpServerConfig (token encrypted)
  ├─ sidebar: Chat | Coding
  └─ Coding tab — workspace picker
       local  → existing sandbox workspace (WorkspaceKey.Project, TerminalHub)
       remote → pc_* tools of the paired computer, scoped to one workspace name
```

The chat screen, its tool loop and its prompt do not change. A coding conversation differs in three
things only: its system prompt, the workspace it names, and the origin rule that lets it call the
`pc_*` tools.

Revision 2 makes the PC the **server** and the phone the client, in the direction the user asked for:
the phone pairs with a computer from Settings, sees that computer's workspaces, and a coding
conversation runs its shell and file tools on that computer instead of in the local sandbox. The
existing phone agent, its tool loop and its chat are untouched; the Coding tab is a new surface that
selects *where* the tools run.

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
  mika_pc/config.py                      # token from env/file, never tracked; workspace root
  mika_pc/mcp_http.py                    # Streamable HTTP protocol
  mika_pc/server.py                      # loopback/LAN listener + bearer check
  mika_pc/workspaces.py                   # workspace registry (list/create/open)
  mika_pc/phone.py                       # forwards /mcp to 127.0.0.1:8765
  mika_pc/safety.py                      # allow-list + blocklist, single enforcement point
  mika_pc/filetools.py                   # list/read/write/search, per-workspace
  mika_pc/shell.py                       # pc_shell_run, per-workspace
  tests/

app/src/main/java/com/wangzan101/mika/fork/   # B: Android side, one concern per file
  ForkFeatures.kt                        # one flag object, default off
  computer/PairComputerStore.kt          # pairing → one McpServerConfig + test
  computer/PairComputerScreen.kt         # Settings ▸ Computers
  coding/CodingPrompt.kt                 # separate coding system prompt (resource-backed)
  coding/CodingDesk.kt                   # coding conversation surface, reuses DeskRegistry
  coding/CodingWorkspaces.kt             # local sandbox vs remote PC workspace list
  ui/CodingRoute.kt                      # the tab's screen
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

### Phase 1 — PC serves its workspaces (revision 2; was: attach Desktop Commander)

- `mika_pc` gains a workspace registry: `pc_workspace_list`, `pc_workspace_create`,
  `pc_workspace_open`. A workspace is one folder under the configured workspace root.
- Every existing file/shell tool accepts an optional `workspace` name; relative paths resolve inside
  that workspace instead of the first allowed directory.
- The server can listen on the LAN, but only with an access token: `--host <lan-ip>` without
  `--access-token-file` / `MIKA_PC_TOKEN` is a startup error. `/mcp` then requires
  `Authorization: Bearer <token>`; `/health` stays open and returns no data.
- **Exit:** on the PC, a phone-shaped client with the token lists `pc_*` tools, creates a workspace,
  reads a file and runs a command; a request without the token gets 401. `unittest` green.

### Phase 2 — pair a computer from Settings (phone side, still zero core edits)

- A paired computer is **an existing MCP server entry** (`McpServerConfig`, transport
  `streamable-http`, token encrypted by `McpServerStore`). No second connection stack is written;
  the pairing screen only writes the entry and runs the normal connection test.
- New fork files: `app/.../fork/computer/PairComputerStore.kt` (what the screen needs: URL, token,
  name) and `app/.../fork/computer/PairComputerScreen.kt`. One `Route.PairComputer` entry (S4) and
  one Settings row (a new entry in the existing list).
- **Exit:** add `http://192.168.x.x:8766/mcp` + token from Settings, see *connected* with tool count,
  restart the app, entry still there, token still encrypted (`mcp-servers.json` holds no secret).

### Phase 3 — Coding tab (local or remote workspace)

- One new `Route.Coding` + one sidebar row beside Chat. The tab lists two workspace kinds:
  **local** (the existing sandbox workspace, `WorkspaceKey.Project`) and **remote** (a workspace name
  from a paired computer).
- Coding mode is a normal chat conversation with a coding system prompt (`CodingPrompt.kt`,
  resource-backed) and the paired computer's `pc_*` tools allowed for that origin only (`S3`).
- No second conversation store, no second terminal stack: the local side reuses `DeskRegistry`,
  `WorkspaceKey` and `TerminalHub`; the remote side reuses the MCP endpoint from Phase 2.
- **Exit:** create a remote workspace on the PC, ask for a file change and a command, see the change
  on the PC; switch the same tab to a local workspace and get the sandbox tools instead; the chat
  tab behaves exactly as before with the flag off.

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

Taken (revision 2):
- **Desktop Commander is dropped.** One PC server, ours; no external bridge in the product.
- The PC is the server and the phone is the client; pairing is a Settings action.
- A paired computer is an existing `McpServerConfig`; we do not write a second transport.
- Workspace = one folder under the PC's workspace root; local workspace = existing
  `WorkspaceKey.Project`; no new registry on either side.
- Coding tab is a new `Route` beside Chat, not a mode of the chat screen. The chat screen and its
  tool loop stay untouched; the tab only changes which tools a coding conversation may call.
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

---

## 9. Revision 2 — concrete shapes

### Pairing

1. On the PC: `py -3 -m mika_pc --allow-dir E:/work --workspace-root E:/work --host 0.0.0.0
   --access-token-file ~/.config/mika-pc/access-token`. The process prints
   `http://<lan-ip>:8766/mcp` and `token required`.
2. On the phone: Settings ▸ Computers ▸ Add computer → URL + token → *Test* → shows the tool count.
3. What is stored: one `McpServerConfig(name, url="http://<ip>:8766/mcp", transport="streamable-http",
   allowLocalHttp=true, auth="token")`; the token goes to the encrypted secrets file only.
4. Unpair = remove that entry (existing `McpServerStore.remove`).

No new protocol and no new transport class: the phone already has `HttpMcpEndpoint` with
`Authorization: Bearer`, health checks and per-server `allowedTools`.

### PC tool names (all new ones are in the `pc_` namespace)

| Tool | Arguments | Returns |
| --- | --- | --- |
| `pc_workspace_list` | — | root, current name, workspaces (name, entries, modified) |
| `pc_workspace_create` | `name`, `init_git?` | name, path, `created: true` |
| `pc_workspace_open` | `name` | name, path, `current: true` |
| `pc_list_files` `pc_read_file` `pc_write_file` `pc_search_files` `pc_shell_run` | existing + optional `workspace` | unchanged shapes |

Rules that keep this safe:

- A workspace name matches `[A-Za-z0-9][A-Za-z0-9._-]{0,63}`; no separators, no leading dot, no `..`.
- Every resolved path still goes through `Guard.resolve` — the workspace only picks the base folder.
- `pc_workspace_create` makes one folder; it never overwrites and never recurses on an existing path.
- A workspace that no longer exists is refused by name, not silently replaced.

### Coding tab (phase 3)

- Workspace picker: **Local** (existing sandbox workspace of the conversation/project) or
  **Remote** (list from `pc_workspace_list`, then `pc_workspace_open`).
- The coding conversation carries its workspace in its own system prompt; no new conversation file
  format.
- `pc_*` tools are allowed only for the coding origin (S3 row), so a normal chat cannot touch the
  PC even when a computer is paired.

