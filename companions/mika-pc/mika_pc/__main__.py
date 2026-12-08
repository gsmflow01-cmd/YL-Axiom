"""Entry point: argument parsing, wiring, and a readable failure. No tool logic lives here.

``mika-pc`` with no arguments serves MCP on loopback. ``--check`` validates the configuration and
probes the phone, then exits, which is the one thing to run when a desktop agent cannot connect.
"""

from __future__ import annotations

import argparse
import json
import sys

from . import __version__
from .config import ConfigError, load
from .mcp_http import McpEndpoint
from .phone import PhoneTools
from .safety import Guard
from .server import serve
from .tools import Registry
from .workspace import Workspace


def _parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(
        prog="mika-pc",
        description="Local MCP server that gives a desktop agent PC file/shell tools and forwards "
                    "the phone's own Mika tools.",
    )
    parser.add_argument("--config", metavar="FILE",
                        help="JSON config; a token in it is ignored on purpose")
    parser.add_argument("--allow-dir", action="append", default=[], metavar="DIR",
                        help="directory the PC tools may touch (repeatable; default: current directory)")
    parser.add_argument("--token-file", metavar="FILE",
                        help="file holding the phone token printed by `mika connect`")
    parser.add_argument("--host", help="loopback host to listen on (default 127.0.0.1)")
    parser.add_argument("--port", type=int, help="port to listen on (default 8766)")
    parser.add_argument("--no-phone", action="store_true", help="serve only the PC tools")
    parser.add_argument("--check", action="store_true",
                        help="validate the configuration, probe the phone, print JSON and exit")
    parser.add_argument("--version", action="version", version=f"mika-pc {__version__}")
    return parser


def _print_json(payload: dict) -> None:
    print(json.dumps(payload, ensure_ascii=False, indent=2, default=str))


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
        )
    except ConfigError as error:
        print(f"mika-pc: {error}", file=sys.stderr)
        return 2

    guard = Guard(config.allowed_directories, config.blocked_commands)
    phone = PhoneTools(config.phone_url, config.phone_token) if config.phone_url else None
    registry = Registry(Workspace(guard), phone)

    if args.check:
        report = {
            "version": __version__,
            "listen": f"http://{config.host}:{config.port}/mcp",
            "roots": [str(root) for root in config.allowed_directories],
            "phone": phone.status() if phone else None,
            "tools": [tool["name"] for tool in registry.definitions()],
        }
        _print_json(report)
        return 0 if phone is None or report["phone"]["connected"] else 2

    endpoint = McpEndpoint(registry)
    try:
        server = serve(endpoint, config.host, config.port)
    except OSError as error:
        print(f"mika-pc: {error}", file=sys.stderr)
        return 2

    print(f"mika-pc {__version__} listening on http://{config.host}:{config.port}/mcp", file=sys.stderr)
    print(f"allowed: {', '.join(str(root) for root in config.allowed_directories)}", file=sys.stderr)
    if phone is not None:
        print(f"phone: {config.phone_url} (tools are read when a client asks for tools/list)", file=sys.stderr)
    try:
        server.serve_forever()
    except KeyboardInterrupt:
        print("\nmika-pc stopped", file=sys.stderr)
    finally:
        server.server_close()
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
