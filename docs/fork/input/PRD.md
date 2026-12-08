> **SUPERSEDED (2026-12-08).** Archived input for
> [the PC-bridge plan](../../design/plans/2026-12-08-pc-bridge-and-fork-layer.md).
> Do not implement from this file; the plan is the authority.
>
> **Still useful:** the `AND-*` / `BR-*` / `PC-*` requirement IDs and the `remote_fs_*` /
> `remote_shell_run` tool names, which the plan reuses.
>
> **Stale or wrong:** Phase 1 (a PC-side proxy combining Mika tools and Desktop Commander) already
> exists upstream — Mika serves `/mcp` and `/api/v1` and is itself an MCP client, so Desktop
> Commander is a configuration entry; PC-01 asks for a stdio proxy while `PRD-PC-BRIDGE.md` asks for
> an HTTP/WebSocket server, and neither matches upstream; the Workspace model duplicates the
> existing `WorkspaceKey` project workspaces.

# Product Requirements Document (PRD)
## Mika Remote Workspace & Shell Bridge

**Project:** Mika AI Assistant (Android)
**Version:** 1.0
**Status:** Draft
**Scope:** PC-side wrapper + Android app addon for remote workspace, shell, file system, and coding capabilities

---

## 1. Overview

Mika is an AI assistant that lives on an Android phone. Today, users interact with Mika through the phone's own UI (chat, apps, browser, files, calls). The Mika Remote Workspace & Shell Bridge extends Mika so that:

- **From a PC:** Users and AI agents can run shell commands, read/write files, and manage workspaces on both the local PC and the connected Mika phone — through a single MCP endpoint.
- **On the phone:** A new **Workspace/Coding** addon tab appears in Mika's sidebar, separate from the existing chat screen. It provides project folders, a code-focused agent, remote shell, and remote file system — without modifying the existing chat experience.

This PRD defines the functional and non-functional requirements for both sides and the bridge between them.

---

## 2. Goals & Objectives

| Goal | Objective |
|------|-----------|
| **PC-side control** | Allow a PC-based AI agent to run shell commands and file operations on both the Windows PC and the Mika Android phone through one MCP server. |
| **Phone-side workspace** | Add a separate coding/workspace tab to Mika's Android app with project folders, file management, and a code-focused agent. |
| **Zero disruption** | The existing Mika chat agent and UI must remain unchanged and fully functional. |
| **Bridge PC ↔ Phone** | Enable discovery, selection, and use of phone workspaces from the PC proxy, and vice versa. |
| **MCP-first** | All new capabilities must be exposed as MCP tools so any MCP client (Claude Desktop, Cursor, VS Code, etc.) can use them. |

---

## 3. User Stories

### PC Side

**As a PC-based AI agent user**, I want to:
1. Connect to Mika on my phone through one MCP endpoint (no separate phone UI needed).
2. Run PowerShell and CMD commands on my Windows PC.
3. Read, write, create, list, and delete files on my PC's file system.
4. Upload files from PC to Mika's phone workspace and download results back.
5. See a list of available workspaces on the phone and connect to one.
6. Run coding tasks on the phone (Python, Node, shell) from my PC agent.

### Phone Side (Mika App Addon)

**As a Mika user on Android**, I want to:
1. Open a new **Workspace** tab in Mika's sidebar (separate from Chat).
2. Create a new workspace with a name and folder path on the phone's file system.
3. Load an existing workspace and see its files.
4. Chat with a coding-focused agent that understands shell and file operations.
5. Run shell commands in the phone's Linux sandbox from the workspace tab.
6. Read and write files inside the current workspace folder.
7. Use the same workspace from both the phone app and the PC proxy.

---

## 4. Functional Requirements

### 4.1 PC-Side MCP Proxy

| ID | Requirement | Priority |
|----|-------------|----------|
| PC-01 | The proxy must run on Windows as a standalone MCP server (stdio transport). | P0 |
| PC-02 | The proxy must combine Mika CLI tools and Desktop Commander tools into a single MCP endpoint. | P0 |
| PC-03 | The proxy must forward Mika tool calls to `http://127.0.0.1:8765/mcp` via the existing ADB forward (`adb forward tcp:8765 tcp:8765`). | P0 |
| PC-04 | The proxy must authenticate to Mika using the Bearer token from Mika's `mcp-usb.json`. | P0 |
| PC-05 | The proxy must expose Desktop Commander filesystem tools: read, write, list, create folder, move, delete. | P0 |
| PC-06 | The proxy must expose Desktop Commander shell tools: PowerShell, CMD, process list. | P0 |
| PC-07 | The proxy must restrict file system access to user-configured allowed paths (`FS_ALLOWED_PATHS`). | P0 |
| PC-08 | The proxy must expose workspace bridge tools: list phone workspaces, connect to a workspace, disconnect. | P1 |
| PC-09 | The proxy must handle Mika task lifecycle: run, wait, status, answer, cancel. | P0 |
| PC-10 | The proxy must expose Mika device tools: device state, wake, unlock. | P1 |

**PC-Side MCP Tools:**

| Tool | Source | Description |
|------|--------|-------------|
| `mika_run_task` | Mika CLI | Hand Mika a task on the phone |
| `mika_task_status` | Mika CLI | Check task state and answer |
| `mika_wait_task` | Mika CLI | Wait for task completion |
| `mika_answer` | Mika CLI | Answer Mika's question during a task |
| `mika_cancel_task` | Mika CLI | Cancel a running task |
| `mika_list_tasks` | Mika CLI | List recent tasks |
| `mika_device_state` | Mika CLI | Check phone screen/lock/helper state |
| `mika_wake_device` | Mika CLI | Wake phone screen |
| `mika_unlock_device` | Mika CLI | Unlock phone (if credential saved) |
| `fs_read_file` | Desktop Commander | Read a file on PC |
| `fs_write_file` | Desktop Commander | Write a file on PC |
| `fs_list_directory` | Desktop Commander | List PC directory contents |
| `fs_create_folder` | Desktop Commander | Create a folder on PC |
| `fs_move_file` | Desktop Commander | Move/rename a PC file |
| `fs_delete_file` | Desktop Commander | Delete a PC file |
| `shell_run_powershell` | Desktop Commander | Run PowerShell command on PC |
| `shell_run_cmd` | Desktop Commander | Run CMD command on PC |
| `workspace_list_remote` | Proxy | List workspaces available on Mika phone |
| `workspace_connect_remote` | Proxy | Connect to a phone workspace from PC |
| `workspace_disconnect_remote` | Proxy | Disconnect from phone workspace |

---

### 4.2 Android App Addon: Workspace & Coding Agent

| ID | Requirement | Priority |
|----|-------------|----------|
| AND-01 | The app must add a new **Workspace** tab in the sidebar, separate from the existing Chat tab. | P0 |
| AND-02 | The Workspace tab must not modify, reuse, or break the existing Chat agent, UI, or conversation data. | P0 |
| AND-03 | The app must allow creating a workspace with: name, folder path (Android file system picker or custom path), and type (local/remote). | P0 |
| AND-04 | The app must list existing workspaces (local phone folders + remote PC-connected workspaces). | P0 |
| AND-05 | The app must allow loading a workspace, making it the active context for the coding agent. | P0 |
| AND-06 | The coding agent must use a **separate system prompt** from the chat agent, optimized for code, shell, and file operations. | P0 |
| AND-07 | The coding agent must have access to workspace-scoped tools: shell run, file read, file write, file list, folder create, file delete. | P0 |
| AND-08 | The coding agent must run shell commands in Mika's existing Linux sandbox (Python, Node, shell). | P0 |
| AND-09 | The coding agent must read/write files only within the active workspace folder (sandboxed). | P0 |
| AND-10 | The UI for the coding agent must resemble the chat screen (message list, input field) but be visually distinct (e.g., different accent color). | P1 |
| AND-11 | The app must persist workspace definitions (id, name, path, type, createdAt) in local storage (DataStore or SQLite). | P0 |
| AND-12 | The app must expose new MCP tools for remote access: `workspace_list`, `workspace_create`, `workspace_load`, `remote_shell_run`, `remote_fs_read`, `remote_fs_write`, `remote_fs_list`, `remote_fs_create_folder`, `remote_fs_delete`. | P0 |

**Android-Side MCP Tools (new, in existing Mika MCP server):**

| Tool | Description |
|------|-------------|
| `workspace_list` | List all workspaces on the phone |
| `workspace_create` | Create a new workspace (name, path, type) |
| `workspace_load` | Load/set active workspace |
| `workspace_info` | Get details of active workspace |
| `remote_shell_run` | Run shell command in active workspace |
| `remote_fs_read` | Read file in active workspace |
| `remote_fs_write` | Write file in active workspace |
| `remote_fs_list` | List files in active workspace |
| `remote_fs_create_folder` | Create folder in active workspace |
| `remote_fs_delete` | Delete file/folder in active workspace |

---

### 4.3 PC ↔ Phone Remote Workspace Bridge

| ID | Requirement | Priority |
|----|-------------|----------|
| BR-01 | The PC proxy must discover workspaces on the Mika phone via Mika's MCP `workspace_list` tool. | P1 |
| BR-02 | The PC user/agent must be able to select a phone workspace and connect to it. | P1 |
| BR-03 | When connected, the PC agent must be able to read/write files in the phone workspace through the proxy. | P1 |
| BR-04 | When connected, the PC agent must be able to run shell commands in the phone's Linux sandbox through the proxy. | P1 |
| BR-05 | The bridge must work over USB (ADB forward) as the primary transport. | P0 |
| BR-06 | The bridge must support Wi-Fi/private network mode as secondary transport (same as existing Mika computer access). | P2 |
| BR-07 | The bridge must handle disconnect gracefully (phone unplugged, ADB lost) and show connection status. | P1 |
| BR-08 | Workspace changes made from PC must be visible on the phone app, and vice versa. | P1 |

---

### 4.4 System Prompts & Agent Configuration

| ID | Requirement | Priority |
|----|-------------|----------|
| SP-01 | The coding agent must have its own system prompt, stored separately from the chat agent prompt. | P0 |
| SP-02 | The coding system prompt must define: role (code agent), available tools (shell, FS), workspace context, safety rules (no payments, workspace-only file access). | P0 |
| SP-03 | The coding agent must use a lower temperature (more deterministic) than the chat agent (recommended: 0.3 vs 0.7). | P1 |
| SP-04 | Each workspace may optionally have a custom `.mika-agent.md` file that overrides or appends to the default coding system prompt. | P2 |
| SP-05 | The user must be able to view and edit the coding agent's system prompt in Settings. | P2 |

---

## 5. Non-Functional Requirements

| Category | Requirement |
|----------|-------------|
| **Performance** | MCP tool response time < 2 seconds for local PC operations; < 5 seconds for phone operations over USB. |
| **Reliability** | Proxy must auto-reconnect after ADB/USB disconnect and resume pending tasks. |
| **Security** | Mika Bearer token must not be logged or exposed in plain text in UI. File system access restricted to allowed paths. |
| **Compatibility** | Android 12+ (phone), Windows 10/11 (PC), Node.js + Python for proxy dependencies. |
| **Installability** | PC proxy requires no installation of Mika APK changes; Android addon requires APK rebuild and install. |
| **Observability** | All MCP tool calls and errors must be logged locally on PC and phone. |
| **Scalability** | Support up to 10 workspaces per device, up to 5 concurrent MCP clients. |

---

## 6. Out of Scope

The following are explicitly **not** included in this version:

- Interactive SSH server on the phone (use task-based shell instead).
- Real-time terminal streaming (PTY over MCP) — initial version uses command/response shell.
- Multi-user collaboration on the same workspace.
- Cloud sync of workspaces (local device only).
- Modifying the existing Mika chat agent or its conversations.
- Running the PC proxy on macOS/Linux (Windows only in v1).
- Wi-Fi-only bridge without USB initial setup (USB required for first pairing).

---

## 7. Success Metrics

| Metric | Target |
|--------|--------|
| PC-to-phone task round-trip | < 10 seconds for simple shell command |
| File transfer PC ↔ Phone | 1 MB file in < 5 seconds over USB |
| Workspace create/load on phone | < 2 seconds |
| Existing chat unaffected | 100% of existing chat tests pass |
| MCP client compatibility | Works with Claude Desktop, Cursor, VS Code |
| Proxy startup time | < 3 seconds |

---

## 8. Release Phases

| Phase | Scope |
|-------|-------|
| **Phase 1** | PC-side proxy: Mika CLI + Desktop Commander combined into one MCP endpoint. No Android APK changes. |
| **Phase 2** | Android app addon: Workspace tab, coding agent, separate system prompt, workspace-scoped shell/FS tools. |
| **Phase 3** | PC ↔ Phone bridge: discover, connect, and use phone workspaces from PC proxy. |

---

## 9. Open Questions

1. Should the coding agent use a different AI model than chat (e.g., code-specialized model)?
2. Should workspaces support Git integration?
3. Should the PC proxy run as a Windows service or user application?
4. What is the maximum file size for PC ↔ Phone transfer?

---

**End of PRD**