> **SUPERSEDED (2026-12-08).** Archived input for
> [the PC-bridge plan](../../design/plans/2026-12-08-pc-bridge-and-fork-layer.md).
> Do not implement from this file; the plan is the authority.
>
> **Still useful:** the Desktop Commander tool-mapping table and the phone MCP tool mapping.
>
> **Stale or wrong:** "no MCP, own WebSocket server" conflicts with `PRD.md` PC-01 and with upstream's
> existing `/mcp` (Streamable HTTP, revision `2026-07-28`); a fixed port `8766` conflicts with the
> random loopback port `mika ui` already uses; Desktop Commander's `allowedDirectories` constrains
> file tools only, so "3 layers max" is not a security property; the phone bearer token is redacted
> below.

# PRD: Mika PC Bridge — Mika CLI as Own Server + Desktop Commander Backend

**Project:** Mika AI Assistant (Android + PC Bridge)
**Version:** 1.0
**Status:** Draft
**Scope:** Mika CLI serves its own WebSocket/HTTP server. Desktop Commander is the fast backend bridge for PC file system + shell. ADB forward connects to Mika phone. No external MCP clients (no VS Code, no Claude Desktop).

---

## 1. Overview

Mika CLI runs on the PC and **serves its own server** (WebSocket + HTTP). It exposes workspace management (set, read, create, list) and coding tools directly. Behind the scenes:

- **Desktop Commander** handles PC file system and shell (PowerShell/CMD) — fast, direct bridge.
- **ADB forward (tcp:8765)** connects to Mika on the Android phone for phone tasks and phone file system.

No external MCP client middleware. The user or an AI agent connects directly to Mika CLI's server via WebSocket or REST API.

---

## 2. Goals

| Goal | Description |
|------|-------------|
| **Mika CLI is the server** | Mika CLI serves its own WebSocket/HTTP server with its own tools. No dependency on VS Code, Claude Desktop, or any external MCP client. |
| **Desktop Commander as backend bridge** | PC file system (read/write/create/list) and shell (PowerShell/CMD) operations go through Desktop Commander — fast, minimal layers. |
| **ADB bridge to phone** | Phone tasks and phone file system go through `adb forward tcp:8765 tcp:8765` to Mika's MCP server on the phone. |
| **WebSocket + HTTP API** | Workspace operations (set, read, create, list) and coding operations available via WebSocket and REST API. |
| **Minimal layers** | Client → Mika CLI Server → [Desktop Commander OR ADB] → Target. Three layers maximum. |

---

## 3. Server: Mika CLI Own Server

### 3.1 Transport

| Transport | Port | Purpose |
|-----------|------|---------|
| WebSocket | 8766 (configurable) | Real-time workspace operations, coding, shell streaming |
| HTTP REST | 8766 (configurable) | Workspace CRUD, task status, device state |
| MCP (optional) | 8766 | Standard MCP over HTTP for compatibility |

### 3.2 Authentication

- Bearer token from Mika's `mcp-usb.json` (same token as phone connection)
- Or API key configured in Mika CLI config file

### 3.3 CORS

- Enabled for local development
- Configurable allowed origins

---

## 4. API Endpoints (HTTP + WebSocket)

### 4.1 Workspace Management

| Endpoint | Method | Description |
|----------|--------|-------------|
| `/api/workspace/list` | GET | List all workspaces (PC local + phone remote) |
| `/api/workspace/create` | POST | Create new workspace: `{name, path, type: "local"\|"remote"}` |
| `/api/workspace/set` | POST | Set active workspace: `{workspace_id}` |
| `/api/workspace/get` | GET | Get active workspace details |
| `/api/workspace/read` | GET | Read file: `?path=<file_path>` |
| `/api/workspace/write` | POST | Write file: `{path, content}` |
| `/api/workspace/delete` | DELETE | Delete file/folder: `?path=<path>` |
| `/api/workspace/list-files` | GET | List files in workspace: `?path=<dir_path>` |
| `/api/workspace/create-folder` | POST | Create folder: `{path}` |

### 4.2 Coding

| Endpoint | Method | Description |
|----------|--------|-------------|
| `/api/coding/run` | POST | Run code in workspace: `{language: "python"\|"node"\|"shell", code, workspace_id}` |
| `/api/coding/shell` | POST | Run shell command: `{command, shell: "powershell"\|"cmd", workspace_id}` |
| `/api/coding/result` | GET | Get coding result: `?execution_id=<id>` |

### 4.3 Phone (Mika on Android)

| Endpoint | Method | Description |
|----------|--------|-------------|
| `/api/phone/connect` | POST | Connect to Mika phone via ADB |
| `/api/phone/task` | POST | Send task to phone: `{goal, conversation_id, request_id}` |
| `/api/phone/status` | GET | Check task status: `?task_id=<id>` |
| `/api/phone/wait` | POST | Wait for task: `{task_id, timeout_s}` |
| `/api/phone/device-state` | GET | Check phone screen/lock/helper state |
| `/api/phone/wake` | POST | Wake phone screen |
| `/api/phone/unlock` | POST | Unlock phone |

---

## 5. Mika CLI Own MCP Tools (Served Directly)

These tools are exposed by Mika CLI's own server, not by an external MCP client:

| Tool | Backend | Target |
|------|---------|--------|
| `workspace_list` | Mika CLI | PC + Phone |
| `workspace_create` | Mika CLI | PC + Phone |
| `workspace_set` | Mika CLI | PC + Phone |
| `workspace_read` | → Desktop Commander | PC file system |
| `workspace_write` | → Desktop Commander | PC file system |
| `workspace_list_files` | → Desktop Commander | PC file system |
| `workspace_create_folder` | → Desktop Commander | PC file system |
| `workspace_delete` | → Desktop Commander | PC file system |
| `shell_run` | → Desktop Commander | PC PowerShell/CMD |
| `coding_run` | → Desktop Commander + ADB | PC + Phone |
| `phone_task` | → ADB:8765 | Mika phone |
| `phone_task_status` | → ADB:8765 | Mika phone |
| `phone_device_state` | → ADB:8765 | Mika phone |

---

## 6. Desktop Commander Integration (PC Backend)

### 6.1 Installation

```powershell
npx -y @wonderwhy-er/desktop-commander@latest
```

### 6.2 Configuration

Mika CLI launches Desktop Commander as a child process (stdio) and forwards calls:

| Mika CLI Tool | Desktop Commander Tool |
|---------------|----------------------|
| `workspace_read` | `read_file` |
| `workspace_write` | `write_file` |
| `workspace_list_files` | `list_directory` |
| `workspace_create_folder` | `create_directory` |
| `workspace_delete` | (file delete via shell) |
| `shell_run` | `start_process` + `interact_with_process` |

### 6.3 Allowed Directories

Configured in Mika CLI config:

```json
{
  "desktopCommander": {
    "allowedDirectories": [
      "E:/ylstack-space/Developments",
      "C:/Users/SawYeLin/Documents"
    ],
    "defaultShell": "powershell"
  }
}
```

---

## 7. ADB Bridge to Phone (Mika MCP)

### 7.1 Prerequisites

- Phone connected via USB
- USB debugging enabled
- Mika computer access enabled on phone
- ADB forward: `adb forward tcp:8765 tcp:8765`

### 7.2 Connection

Mika CLI connects to `http://127.0.0.1:8765/mcp` with Bearer token from phone's `mcp-usb.json`.

### 7.3 Phone Operations Forwarded

| Mika CLI Tool | Phone MCP Tool |
|---------------|---------------|
| `phone_task` | `mika_run_task` |
| `phone_task_status` | `mika_task_status` |
| `phone_task_wait` | `mika_wait_task` |
| `phone_device_state` | `mika_device_state` |
| `phone_wake` | `mika_wake_device` |
| `phone_unlock` | `mika_unlock_device` |

---

## 8. Workspace Model

```json
{
  "id": "ws_abc123",
  "name": "My Project",
  "path": "E:/ylstack-space/Developments/my-project",
  "type": "local",
  "created_at": "2026-12-08T20:00:00Z",
  "active": true,
  "phone_sync": false
}
```

```json
{
  "id": "ws_phone_456",
  "name": "Phone Workspace",
  "path": "/sdcard/Documents/mika-workspaces/my-project",
  "type": "remote",
  "device": "Samsung Galaxy",
  "created_at": "2026-12-08T20:00:00Z",
  "active": false,
  "phone_sync": true
}
```

---

## 9. Coding Model

```json
{
  "execution_id": "exec_789",
  "workspace_id": "ws_abc123",
  "language": "python",
  "code": "print('Hello from Mika')",
  "status": "running",
  "output": "",
  "error": "",
  "exit_code": null,
  "created_at": "2026-12-08T20:00:00Z"
}
```

---

## 10. Minimal Layer Flow (Example)

**User wants to write a Python file on PC and run it:**

```
Client (WebSocket/HTTP)
    │
    ▼
Mika CLI Server (workspace_write → Desktop Commander write_file)
    │
    ▼
Desktop Commander (writes file to PC disk)
    │
    ◀─────────────────────────────────────────────────────
Client
    │
    ▼
Mika CLI Server (coding_run → Desktop Commander start_process python)
    │
    ▼
Desktop Commander (runs Python, returns output)
    │
    ◀─────────────────────────────────────────────────────
Client receives result
```

**3 layers max.** No external MCP client.

**User wants to send a task to Mika phone:**

```
Client → Mika CLI Server → ADB forward tcp:8765 → Mika phone MCP → Mika agent on phone
```

---

## 11. Configuration File (Mika CLI)

```json
{
  "server": {
    "port": 8766,
    "host": "127.0.0.1",
    "websocket": true,
    "http": true,
    "auth_token": "<REDACTED: from mika connect / --token-file>"
  },
  "desktopCommander": {
    "command": "npx",
    "args": ["-y", "@wonderwhy-er/desktop-commander@latest"],
    "allowedDirectories": [
      "E:/ylstack-space/Developments",
      "C:/Users/SawYeLin/Documents"
    ],
    "defaultShell": "powershell"
  },
  "adb": {
    "forward": "tcp:8765 tcp:8765",
    "phoneUrl": "http://127.0.0.1:8765/mcp",
    "phoneToken": "<REDACTED: from mika connect / --token-file>"
  },
  "workspace": {
    "defaultPath": "E:/ylstack-space/Developments/mika-workspaces",
    "maxWorkspaces": 10
  }
}
```

---

## 12. Out of Scope

- No VS Code integration
- No Claude Desktop integration
- No external MCP client requirement
- No complex MCP proxy layers
- No Docker requirement (Desktop Commander runs via npx directly)

---

## 13. Success Criteria

- Mika CLI starts its own server on `127.0.0.1:8766`
- WebSocket client can connect and send workspace/coding commands
- HTTP client can REST-call workspace endpoints
- Desktop Commander executes PC file/shell ops via Mika CLI
- ADB forward connects to Mika phone and executes tasks
- Total layers: Client → Mika CLI → Backend (3 max)

---

**End of PRD**