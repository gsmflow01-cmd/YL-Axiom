> **SUPERSEDED (2026-12-08).** Archived input for
> [the PC-bridge plan](../../design/plans/2026-12-08-pc-bridge-and-fork-layer.md).
> Do not implement from this file; the plan is the authority.
>
> **Still useful:** the endpoint and tool-name tables, the `Workspace` / `Execution` / `Task` JSON
> models, the error-handling table, and the smoke-test commands.
>
> **Stale or wrong:** the referenced paths (`…/opensource/AI/agents/Mika/`, `.pi/mcp.json`,
> `mika-mobile-fs/`) do not exist in this repo; the "own HTTP + WebSocket server" transport
> contradicts `PRD.md` PC-01 and sits behind the current MCP revision (`2026-07-28`); the phone
> bearer token is redacted below.

# Mika PC Bridge — Implementation Prompt

Use this prompt with any AI coding agent to build the Mika PC Bridge system.

---

## Project Overview

**Goal:** Build a Mika CLI server on Windows PC that serves its own WebSocket + HTTP API for workspace management, coding, shell, and phone task operations. Desktop Commander serves as the fast backend bridge for PC file system + shell. ADB forward connects to Mika on Android phone for phone tasks.

**Key Principle:** Mika CLI is the server. No VS Code. No Claude Desktop. No external MCP client middleware. Minimal layers: Client → Mika CLI Server → [Desktop Commander OR ADB] → Target.

---

## Reference Files (read these first)

| File | Location | Purpose |
|------|----------|---------|
| PRD.md | `E:/ylstack-space/Developments/opensource/AI/agents/Mika/PRD.md` | Overall product requirements (Android app addon + PC bridge) |
| PRD-PC-BRIDGE.md | `E:/ylstack-space/Developments/opensource/AI/agents/Mika/PRD-PC-BRIDGE.md` | PC bridge specific requirements (Mika CLI as server, Desktop Commander bridge) |
| .pi/mcp.json | `E:/ylstack-space/Developments/opensource/AI/agents/Mika/.pi/mcp.json` | Mika MCP server config (phone connection) |
| mika-mobile-fs/ | `E:/ylstack-space/Developments/opensource/AI/agents/Mika/mika-mobile-fs/` | Mobile file system test project (scripts + miniapp for phone) |

**Phone connection already verified:**
- Mika APK installed on Android phone
- `adb forward tcp:8765 tcp:8765` connects to phone MCP server
- Phone MCP URL: `http://127.0.0.1:8765/mcp`
- Phone token: `<REDACTED: from mika connect / --token-file>` (from `/sdcard/Android/data/com.wangzan101.mika/files/mcp-usb.json`)
- `mika_run_task`, `mika_wait_task`, `mika_device_state` all verified working on phone

---

## System Architecture

```
Client (WebSocket or HTTP)
    │
    ▼
Mika CLI Server (own server, port 8766)
    │
    ├──► Desktop Commander (child process, stdio)
    │      └──► PC File System (read/write/list/create/delete)
    │      └──► PC Shell (PowerShell/CMD)
    │
    └──► ADB forward tcp:8765 → http://127.0.0.1:8765/mcp
           └──► Mika Phone MCP (tasks, device state, phone FS)
```

**Maximum 3 layers.** No external MCP clients.

---

## Build Requirements

### Tech Stack

| Component | Technology | Version |
|-----------|-----------|---------|
| Mika CLI Server | Python 3.11+ | With `httpx`, `websockets`, `uvicorn` or `fastapi` |
| Desktop Commander | Node.js + npx | `@wonderwhy-er/desktop-commander@latest` |
| Phone Connection | ADB + HTTP | `adb forward tcp:8765 tcp:8765` |
| Config | JSON | Mika CLI config file |

### Required Files to Create

```
mika-cli-server/
├── main.py              # Entry point: starts HTTP + WebSocket server
├── config.json          # Mika CLI configuration
├── server.py            # HTTP + WebSocket server logic
├── workspace.py         # Workspace CRUD logic
├── coding.py            # Code execution logic
├── desktop_commander.py # Desktop Commander child process bridge
├── phone_bridge.py      # ADB/Mika phone HTTP bridge
├── models.py            # Data models (Workspace, Execution, Task)
└── requirements.txt     # Python dependencies
```

---

## Detailed Specifications

### 1. Mika CLI Server (main.py + server.py)

**Transport:**
- HTTP REST on `127.0.0.1:8766`
- WebSocket on `127.0.0.1:8766/ws`
- Configurable port in `config.json`

**Authentication:**
- Bearer token from phone's `mcp-usb.json`
- Or API key from `config.json`

**CORS:** Enabled for local development, configurable allowed origins.

---

### 2. API Endpoints (HTTP + WebSocket)

#### Workspace Management

| Endpoint | Method | Request Body | Response |
|----------|--------|--------------|----------|
| `/api/workspace/list` | GET | — | `{workspaces: [{id, name, path, type, active, created_at}]}` |
| `/api/workspace/create` | POST | `{name, path, type: "local"\|"remote"}` | `{workspace: {id, name, path, type, active, created_at}}` |
| `/api/workspace/set` | POST | `{workspace_id}` | `{workspace: {...}, active: true}` |
| `/api/workspace/get` | GET | — | `{workspace: {...}}` |
| `/api/workspace/read` | GET | `?path=<file_path>` | `{path, content, size_bytes}` |
| `/api/workspace/write` | POST | `{path, content}` | `{path, bytes_written}` |
| `/api/workspace/delete` | DELETE | `?path=<path>` | `{deleted: true}` |
| `/api/workspace/list-files` | GET | `?path=<dir_path>` | `{files: [{name, size, is_dir, modified}]}` |
| `/api/workspace/create-folder` | POST | `{path}` | `{path, created: true}` |

#### Coding

| Endpoint | Method | Request Body | Response |
|----------|--------|--------------|----------|
| `/api/coding/run` | POST | `{language, code, workspace_id}` | `{execution_id, status, output, error, exit_code}` |
| `/api/coding/shell` | POST | `{command, shell, workspace_id}` | `{execution_id, status, output, error, exit_code}` |
| `/api/coding/result` | GET | `?execution_id=<id>` | `{execution_id, status, output, error, exit_code}` |

#### Phone (Mika on Android)

| Endpoint | Method | Request Body | Response |
|----------|--------|--------------|----------|
| `/api/phone/connect` | POST | — | `{connected: true, token}` |
| `/api/phone/task` | POST | `{goal, conversation_id, request_id}` | `{task_id, status, conversation}` |
| `/api/phone/status` | GET | `?task_id=<id>` | `{task_id, status, answer, progress}` |
| `/api/phone/wait` | POST | `{task_id, timeout_s}` | `{task_id, status, answer}` |
| `/api/phone/device-state` | GET | — | `{interactive, locked, helper_available, ready}` |
| `/api/phone/wake` | POST | — | `{woken: true}` |
| `/api/phone/unlock` | POST | — | `{unlocked: true}` |

---

### 3. Mika CLI Own MCP Tools (Served Directly)

Expose these as MCP tools from Mika CLI's own server:

| Tool | Backend | Parameters | Target |
|------|---------|------------|--------|
| `workspace_list` | Mika CLI | — | PC + Phone |
| `workspace_create` | Mika CLI | `{name, path, type}` | PC + Phone |
| `workspace_set` | Mika CLI | `{workspace_id}` | PC + Phone |
| `workspace_read` | → Desktop Commander | `{path}` | PC file system |
| `workspace_write` | → Desktop Commander | `{path, content}` | PC file system |
| `workspace_list_files` | → Desktop Commander | `{path}` | PC file system |
| `workspace_create_folder` | → Desktop Commander | `{path}` | PC file system |
| `workspace_delete` | → Desktop Commander | `{path}` | PC file system |
| `shell_run` | → Desktop Commander | `{command, shell}` | PC PowerShell/CMD |
| `coding_run` | → Desktop Commander + ADB | `{language, code, workspace_id}` | PC + Phone |
| `phone_task` | → ADB:8765 | `{goal, conversation_id}` | Mika phone |
| `phone_task_status` | → ADB:8765 | `{task_id}` | Mika phone |
| `phone_device_state` | → ADB:8765 | — | Mika phone |

---

### 4. Desktop Commander Bridge (desktop_commander.py)

Mika CLI spawns Desktop Commander as a child process via stdio:

```python
# Launch Desktop Commander
proc = await asyncio.create_subprocess_exec(
    "npx", "-y", "@wonderwhy-er/desktop-commander@latest",
    stdin=asyncio.subprocess.PIPE,
    stdout=asyncio.subprocess.PIPE,
    stderr=asyncio.subprocess.PIPE
)
```

**Tool Mapping:**

| Mika CLI Tool | Desktop Commander Tool |
|---------------|----------------------|
| `workspace_read` | `read_file` |
| `workspace_write` | `write_file` |
| `workspace_list_files` | `list_directory` |
| `workspace_create_folder` | `create_directory` |
| `workspace_delete` | Shell `rm` via `start_process` |
| `shell_run` | `start_process` + `interact_with_process` |

**Configuration:**
```json
{
  "desktopCommander": {
    "allowedDirectories": ["E:/ylstack-space/Developments", "C:/Users/SawYeLin/Documents"],
    "defaultShell": "powershell"
  }
}
```

---

### 5. Phone Bridge (phone_bridge.py)

Mika CLI connects to phone MCP server via HTTP:

```python
MIKA_URL = "http://127.0.0.1:8765/mcp"
MIKA_TOKEN = "<REDACTED: from mika connect / --token-file>"  # from config
```

**Phone MCP Tool Mapping:**

| Mika CLI Tool | Phone MCP Tool |
|---------------|---------------|
| `phone_task` | `mika_run_task` |
| `phone_task_status` | `mika_task_status` |
| `phone_task_wait` | `mika_wait_task` |
| `phone_device_state` | `mika_device_state` |
| `phone_wake` | `mika_wake_device` |
| `phone_unlock` | `mika_unlock_device` |

**Authentication:** Bearer token in `Authorization` header.

---

### 6. Data Models

**Workspace:**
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

**Execution:**
```json
{
  "execution_id": "exec_789",
  "workspace_id": "ws_abc123",
  "language": "python",
  "code": "print('Hello')",
  "status": "running",
  "output": "",
  "error": "",
  "exit_code": null,
  "created_at": "2026-12-08T20:00:00Z"
}
```

**Task:**
```json
{
  "task_id": "550e8400-...",
  "status": "running",
  "conversation": "mcp-xxx",
  "goal": "...",
  "started_at_ms": 1796734935449
}
```

---

### 7. Config File (config.json)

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

## Build Steps (Step-by-Step)

### Step 1: Verify Prerequisites
- [ ] Python 3.11+ installed on PC
- [ ] Node.js 18+ installed on PC (for Desktop Commander via npx)
- [ ] ADB installed and `adb devices` shows phone
- [ ] `adb forward tcp:8765 tcp:8765` run and active
- [ ] Mika phone MCP server accessible at `http://127.0.0.1:8765/mcp`

### Step 2: Create Project Structure
```
mika-cli-server/
├── main.py
├── server.py
├── workspace.py
├── coding.py
├── desktop_commander.py
├── phone_bridge.py
├── models.py
├── config.json
└── requirements.txt
```

### Step 3: Install Python Dependencies
```bash
pip install httpx websockets uvicorn fastapi
```

### Step 4: Implement Each Module (in order)

1. **models.py** — Workspace, Execution, Task dataclasses
2. **config.json** — Server, Desktop Commander, ADB, Workspace config
3. **server.py** — HTTP + WebSocket server with all endpoints
4. **workspace.py** — Workspace CRUD (local files via Desktop Commander)
5. **desktop_commander.py** — Spawn Desktop Commander child process, forward FS/shell calls
6. **coding.py** — Code execution via Desktop Commander (PC) or phone (ADB)
7. **phone_bridge.py** — Forward phone task/device calls to Mika phone MCP
8. **main.py** — Entry point, start server

### Step 5: Test Each Component

**Test 1: Server starts**
```bash
python main.py
# Should listen on 127.0.0.1:8766
```

**Test 2: Workspace list**
```bash
curl http://127.0.0.1:8766/api/workspace/list
```

**Test 3: Workspace create + write + read**
```bash
curl -X POST http://127.0.0.1:8766/api/workspace/create \
  -H "Content-Type: application/json" \
  -d '{"name":"test","path":"E:/test","type":"local"}'

curl -X POST http://127.0.0.1:8766/api/workspace/write \
  -H "Content-Type: application/json" \
  -d '{"path":"E:/test/hello.txt","content":"Hello Mika"}'

curl "http://127.0.0.1:8766/api/workspace/read?path=E:/test/hello.txt"
```

**Test 4: Phone connection**
```bash
curl -X POST http://127.0.0.1:8766/api/phone/connect
curl -X POST http://127.0.0.1:8766/api/phone/task \
  -H "Content-Type: application/json" \
  -d '{"goal":"Test phone connection"}'
```

**Test 5: Desktop Commander shell**
```bash
curl -X POST http://127.0.0.1:8766/api/coding/shell \
  -H "Content-Type: application/json" \
  -d '{"command":"echo Hello from PC","shell":"powershell"}'
```

### Step 6: WebSocket Test
Connect to `ws://127.0.0.1:8766/ws` and send/receive JSON messages for real-time operations.

---

## Error Handling Requirements

| Error | Handling |
|-------|----------|
| ADB disconnect | Auto-reconnect on next request, return `503` if unreachable |
| Desktop Commander fails | Return descriptive error, suggest `npx -y @wonderwhy-er/desktop-commander@latest setup` |
| Phone token expired | Return `401`, suggest re-running phone computer access setup |
| File not found | Return `404` with path details |
| Permission denied | Return `403` with suggested allowed directories |
| Workspace not found | Return `404` with workspace ID |

---

## Out of Scope (Do Not Build)

- ❌ VS Code integration
- ❌ Claude Desktop integration
- ❌ External MCP client requirement
- ❌ Docker requirement
- ❌ Complex MCP proxy layers
- ❌ macOS/Linux support (Windows only in v1)
- ❌ Wi-Fi-only bridge without USB initial setup

---

## Success Criteria

- [ ] Mika CLI server starts on `127.0.0.1:8766` (HTTP + WebSocket)
- [ ] Workspace CRUD works via HTTP and WebSocket
- [ ] PC file system operations work via Desktop Commander bridge
- [ ] PC shell commands work via Desktop Commander bridge
- [ ] Phone task submission works via ADB forward to Mika MCP
- [ ] Phone device state check works via ADB
- [ ] Total layers: Client → Mika CLI → Backend (3 max)
- [ ] No external MCP client required

---

## Deliverables

When complete, the AI coding agent should deliver:

1. Complete `mika-cli-server/` project with all files listed above
2. Working `config.json` with PC paths and phone token
3. Test results showing all endpoints functional
4. Documentation on how to start the server and connect clients

---

**End of Implementation Prompt**

Save this file as: `E:/ylstack-space/Developments/opensource/AI/agents/Mika/IMPLEMENTATION_PROMPT.md`

Give this file to any AI coding agent to build the Mika PC Bridge system.