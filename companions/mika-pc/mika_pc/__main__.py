"""Entry point: argument parsing, wiring, and a readable failure. No tool logic lives here.

``mika-pc`` with no arguments serves MCP on loopback. To let a phone pair with this computer, listen
on the LAN address and give it an access token; the phone then stores that token encrypted.
``--check`` validates the configuration and probes the phone, then exits, which is the one thing to
run when a paired computer does not show up.
"""

from __future__ import annotations

import argparse
import json
import socket
import sys

from . import __version__
from .config import ConfigError, load
from .mcp_http import McpEndpoint
from .phone import PhoneTools
from .safety import Guard
from .server import serve
from .tools import Registry
from .workspace import Workspace
from .workspaces import Workspaces


def _parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(
        prog="mika-pc",
        description="Local MCP server that gives a paired phone or desktop agent PC file/shell "
                    "tools inside your workspaces, and forwards the phone's own Mika tools.",
    )
    parser.add_argument("--config", metavar="FILE",
                        help="JSON config; a token in it is ignored on purpose")
    parser.add_argument("--allow-dir", action="append", default=[], metavar="DIR",
                        help="directory the PC tools may touch (repeatable; default: current directory)")
    parser.add_argument("--workspace-root", metavar="DIR",
                        help="folder that holds the workspaces (default: the first allowed directory)")
    parser.add_argument("--token-file", metavar="FILE",
                        help="file holding the phone token printed by `mika connect`")
    parser.add_argument("--access-token-file", metavar="FILE",
                        help="file holding the token a paired phone must send "
                             f"(or set MIKA_PC_TOKEN); required when --host is not loopback")
    parser.add_argument("--host", help="address to listen on (default 127.0.0.1; use your LAN IP or "
                                       "0.0.0.0 so a phone can reach it)")
    parser.add_argument("--port", type=int, help="port to listen on (default 8766)")
    parser.add_argument("--no-phone", action="store_true", help="serve only the PC tools")
    parser.add_argument("--check", action="store_true",
                        help="validate the configuration, probe the phone, print JSON and exit")
    parser.add_argument("--version", action="version", version=f"mika-pc {__version__}")
    return parser


def _print_json(payload: dict) -> None:
    print(json.dumps(payload, ensure_ascii=False, indent=2, default=str))


def lan_address(hint_host: str) -> str | None:
    """Best-effort LAN IP to show the user; a guess for a printed hint, never used for listening."""
    if hint_host not in ("0.0.0.0", "::"):
        return hint_host if hint_host not in ("127.0.0.1", "localhost", "::1") else None
    try:
        with socket.socket(socket.AF_INET, socket.SOCK_DGRAM) as probe:
            probe.settimeout(0.5)
            probe.connect(("192.0.2.1", 9))  # TEST-NET-1: no packet leaves the machine
            return probe.getsockname()[0]
    except OSError:
        return None


def main(argv: list[str] | None = None) -> int:
    args = _parser().parse_args(argv)
    try:
        config = load(
            config_file=args.config,
            allow_dirs=tuple(args.allow_dir),
            token_file=args.token_file,
            port=args.port,
            host=args.host,
            phone=not args.no_phone,
            access_token_file=args.access_token_file,
            workspace_root=args.workspace_root,
        )
    except ConfigError as error:
        print(f"mika-pc: {error}", file=sys.stderr)
        return 2

    guard = Guard(config.allowed_directories, config.blocked_commands)
    workspaces = Workspaces(guard, config.workspace_root)
    phone = PhoneTools(config.phone_url, config.phone_token) if config.phone_url else None
    registry = Registry(Workspace(guard, workspaces), phone)
    base_url = f"http://{config.host}:{config.port}/mcp"

    if args.check:
        report = {
            "version": __version__,
            "listen": base_url,
            "reachable_at": [url for url in (base_url, _lan_url(config)) if url],
            "roots": [str(root) for root in config.allowed_directories],
            "workspace_root": str(config.workspace_root),
            "workspaces": [w["name"] for w in workspaces.list()["workspaces"]],
            "token_required": config.serve_token is not None,
            "phone": phone.status() if phone else None,
            "tools": [tool["name"] for tool in registry.definitions()],
        }
        _print_json(report)
        return 0 if phone is None or report["phone"]["connected"] else 2

    endpoint = McpEndpoint(registry)
    try:
        server = serve(endpoint, config.host, config.port, config.serve_token)
    except OSError as error:
        print(f"mika-pc: {error}", file=sys.stderr)
        return 2

    print(f"mika-pc {__version__} listening on {base_url}", file=sys.stderr)
    lan_url = _lan_url(config)
    if lan_url and lan_url != base_url:
        print(f"pair a phone with: {lan_url}", file=sys.stderr)
    print(f"token required: {'yes' if config.serve_token else 'no (loopback only)'}", file=sys.stderr)
    print(f"allowed: {', '.join(str(root) for root in config.allowed_directories)}", file=sys.stderr)
    print(f"workspace root: {config.workspace_root}", file=sys.stderr)
    if phone is not None:
        print(f"phone: {config.phone_url} (tools are read when a client asks for tools/list)", file=sys.stderr)
    try:
        server.serve_forever()
    except KeyboardInterrupt:
        print("\nmika-pc stopped", file=sys.stderr)
    finally:
        server.server_close()
    return 0


def _lan_url(config) -> str | None:
    host = lan_address(config.host)
    return None if host is None else f"http://{host}:{config.port}/mcp"


if __name__ == "__main__":
    raise SystemExit(main())
