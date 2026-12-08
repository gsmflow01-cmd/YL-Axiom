# mika-pc

A small MCP server on your computer that a desktop AI agent (Claude Code, Codex, Cursor …) can use to
work on PC files and run PC shell commands, and to hand whole tasks to **Mika on your phone** through
the phone's existing `/mcp` endpoint.

Fork-owned component: `docs/design/plans/2026-12-08-pc-bridge-and-fork-layer.md`, Phase 2. **No
upstream file is modified**, and deleting this directory removes the feature.

```
desktop agent ──MCP/HTTP──▶ mika-pc (127.0.0.1:8766)
                              ├─ pc_*      files/shell on this computer
                              └─ mika_*    forwarded to the phone, names unchanged
                                             ▲ http://127.0.0.1:8765/mcp
                                             │ adb forward tcp:8765 tcp:8765
                                          Mika on Android
```

## What it can reach

Two separate checks, and they are **not** equivalent:

* **Paths are bounded.** Every path is resolved (symlinks included) and must sit inside one of the
  `--allow-dir` roots. The first root is the workspace root for relative paths.
* **Commands are only filtered.** `pc_shell_run` refuses a short blocklist (`format c:`, `rm -rf /`,
  `mkfs`, …), but a shell can do anything *your user account* can. The blocklist stops accidents, not
  intent. Do not run this as a different, more privileged user, and keep the allow-list tight.

The listener is loopback-only, and any request carrying an `Origin` header is refused, so a web page
cannot drive the bridge through your browser. The phone token is never logged or printed.

## Install

Python 3.10+, no third-party dependencies. Either run it from the package directory:

```bash
cd companions/mika-pc
py -3 -m mika_pc --help
```

or install the `mika-pc` command:

```bash
py -3 -m pip install -e companions/mika-pc
```

## Connect the phone

```bash
adb forward tcp:8765 tcp:8765
adb shell cat /sdcard/Android/data/com.wangzan101.mika/files/mcp-usb.json   # has the token
```

Keep the token in a file the repository does not contain, then start the bridge:

```bash
py -3 -m mika_pc --allow-dir E:/work --token-file ~/.config/mika-pc/token
```

`--no-phone` serves only the PC tools. `--check` validates the configuration, probes the phone and
prints a JSON summary without serving — run it first when a desktop agent cannot connect.

## Point a desktop agent at it

Add a Streamable HTTP MCP server:

```json
{
  "mcpServers": {
    "mika-pc": { "type": "http", "url": "http://127.0.0.1:8766/mcp" }
  }
}
```

No header is needed: the server is loopback-only. If the port is taken, the process exits with a
message naming the address — pick another with `--port`.

## Tools

| Tool | Purpose |
| --- | --- |
| `pc_info` | Allowed roots, platform, the active command blocklist. |
| `pc_list_files` | Recursive listing under a root, capped (default 200 entries). |
| `pc_read_file` | UTF-8 text with `offset` (1-based line) and `limit`; binary files are refused. |
| `pc_write_file` | Write UTF-8 text, creating parent folders by default. |
| `pc_search_files` | Literal string search; returns `path:line` and the matching line. |
| `pc_shell_run` | Run a command in a root; returns exit code, stdout, stderr, `timed_out`. |
| `pc_phone_status` | Whether the phone is reachable and how many of its tools are offered. |
| `mika_*` | The phone's own tools, forwarded unchanged (`mika_run_task`, `mika_wait_task`, …). |

Phone tool definitions are fetched from the phone when a client asks for `tools/list`, so a newer
phone app is picked up without changing this package. If the phone is off, only the PC tools are
listed and `pc_phone_status` says why.

## Configuration file

`--config config.json` (command-line flags win; a `token` key in the file is ignored with a warning):

```json
{
  "allowed_directories": ["E:/work", "E:/scratch"],
  "port": 8766,
  "blocked_commands": ["format c:", "shutdown", "rm -rf /"],
  "phone_url": "http://127.0.0.1:8765/mcp"
}
```

## Protocol

The server speaks MCP Streamable HTTP with two generations, mirroring
`core/src/main/kotlin/com/wangzan101/mika/core/mcp/McpRpc.kt`:

* **modern `2026-07-28`** — no handshake; `MCP-Protocol-Version`, `Mcp-Method` and (for calls)
  `Mcp-Name` headers must agree with `_meta`; results carry `resultType`, cache hints for
  `tools/list`, and `_meta.io.modelcontextprotocol/serverInfo`.
* **legacy `2025-11-25` and older** — `initialize` first, then plain calls.

Batches are rejected, notifications get `202`, JSON goes back as `application/json` (no SSE).

## Tests

```bash
cd companions/mika-pc
py -3 -m unittest discover -s tests -v
```

`pytest` is not required: the tests are plain `unittest` cases, so both runners work.
