"""Startup configuration for mika-pc.

The token never comes from the tracked config file: it is read from ``--token-file`` or the
``MIKA_TOKEN`` environment variable only. A ``token`` key in the JSON config is ignored with a
warning, because that file is the one people copy around and commit by accident.

Precedence for every other key: command line > config file > built-in default.
"""

from __future__ import annotations

import json
import os
import sys
from dataclasses import dataclass
from pathlib import Path

DEFAULT_HOST = "127.0.0.1"
# 8765 is the phone's port (reached through `adb forward`); 8766 is ours and deliberately different.
DEFAULT_PORT = 8766
DEFAULT_PHONE_URL = "http://127.0.0.1:8765/mcp"
TOKEN_ENV = "MIKA_TOKEN"
# Token the phone presents to us. Separate from TOKEN_ENV, which we present to the phone.
ACCESS_TOKEN_ENV = "MIKA_PC_TOKEN"
LOOPBACK_HOSTS = ("127.0.0.1", "localhost", "::1")

# Commands that destroy the machine rather than do work. This is a floor, not a security boundary:
# a shell can reach anything the user can, so the allow-list on paths is the real limit and the
# residual risk is documented in README.md.
DEFAULT_BLOCKED_COMMANDS: tuple[str, ...] = (
    "mkfs",
    "diskpart",
    "format c:",
    "format d:",
    "shutdown",
    "reboot",
    "bcdedit",
    "reg delete",
    "rm -rf /",
    "rm -fr /",
    "rd /s /q c:\\",
    "del /f /s /q c:\\",
    "dd if=",
    "chmod -r 777 /",
    "takeown /f c:\\",
    "icacls c:\\",
    "netsh advfirewall",
    "net user",
    ":(){",
)


class ConfigError(Exception):
    """Bad or missing configuration; message is written to stderr and the process exits 2."""


@dataclass(frozen=True)
class Config:
    host: str
    port: int
    allowed_directories: tuple[Path, ...]
    blocked_commands: tuple[str, ...]
    phone_url: str | None
    phone_token: str | None
    # Root that holds the workspaces; a folder inside one of the allowed directories.
    workspace_root: Path
    # Bearer token a paired phone must send. Required for any non-loopback listener.
    serve_token: str | None


def _read_token_file(path: str | os.PathLike[str]) -> str:
    try:
        token = Path(path).read_text(encoding="utf-8").strip()
    except OSError as e:
        raise ConfigError(f"cannot read token file {path}: {e.strerror or e}") from e
    if not token:
        raise ConfigError(f"token file {path} is empty")
    return token


def _load_json(path: Path) -> dict:
    try:
        data = json.loads(path.read_text(encoding="utf-8"))
    except OSError as e:
        raise ConfigError(f"cannot read config {path}: {e.strerror or e}") from e
    except json.JSONDecodeError as e:
        raise ConfigError(f"config {path} is not valid JSON: {e.msg} (line {e.lineno})") from e
    if not isinstance(data, dict):
        raise ConfigError(f"config {path} must be a JSON object")
    if "token" in data or "phone_token" in data:
        print("mika-pc: ignoring a token in the config file; use --token-file or MIKA_TOKEN",
              file=sys.stderr)
    return data


def _directories(values, base: Path) -> tuple[Path, ...]:
    out: list[Path] = []
    for value in values:
        if not isinstance(value, str) or not value.strip():
            raise ConfigError("allowed_directories entries must be non-empty strings")
        path = Path(value).expanduser()
        if not path.is_absolute():
            path = base / path
        path = path.resolve()
        if not path.is_dir():
            raise ConfigError(f"allowed directory does not exist: {path}")
        if path not in out:
            out.append(path)
    if not out:
        raise ConfigError("at least one allowed directory is required (default: current directory)")
    return tuple(out)


def _workspace_root(value: str | None, directories: tuple[Path, ...], base: Path) -> Path:
    """The workspace root: given explicitly, else the first allowed directory."""
    if value is None or not str(value).strip():
        return directories[0]
    path = Path(str(value)).expanduser()
    if not path.is_absolute():
        path = base / path
    path = path.resolve()
    if not path.is_dir():
        raise ConfigError(f"workspace root does not exist: {path}")
    if not any(path == root or root in path.parents for root in directories):
        raise ConfigError(f"workspace root must be inside an allowed directory: {path}")
    return path


def load(
    *,
    config_file: str | None = None,
    allow_dirs: tuple[str, ...] = (),
    token_file: str | None = None,
    port: int | None = None,
    host: str | None = None,
    phone: bool = True,
    access_token_file: str | None = None,
    workspace_root: str | None = None,
) -> Config:
    """Build a validated Config. Raises ConfigError with a message fit for the terminal."""
    data: dict = {}
    cwd = Path.cwd()
    if config_file:
        data = _load_json(Path(config_file).expanduser().resolve())

    raw_dirs = allow_dirs or tuple(data.get("allowed_directories") or ()) or (str(cwd),)
    directories = _directories(raw_dirs, cwd)

    raw_blocked = data.get("blocked_commands")
    if raw_blocked is None:
        blocked = DEFAULT_BLOCKED_COMMANDS
    elif isinstance(raw_blocked, list) and all(isinstance(v, str) for v in raw_blocked):
        blocked = tuple(v.strip().lower() for v in raw_blocked if v.strip())
    else:
        raise ConfigError("blocked_commands must be a list of strings")

    phone_url = None if not phone else (data.get("phone_url") or DEFAULT_PHONE_URL)
    if phone_url is not None and not isinstance(phone_url, str):
        raise ConfigError("phone_url must be a string")

    token = None
    if phone_url is not None:
        if token_file:
            token = _read_token_file(token_file)
        else:
            token = (os.environ.get(TOKEN_ENV) or "").strip() or None
        if token is None:
            raise ConfigError(
                "the phone needs a bearer token: pass --token-file or set MIKA_TOKEN "
                "(take it from `mika connect`), or start with --no-phone"
            )

    raw_port = port if port is not None else data.get("port", DEFAULT_PORT)
    # A stray string or bool in the JSON must be a readable ConfigError, not a ValueError traceback
    # from int() — the whole point of this module is that a bad file exits 2 with a sentence.
    if isinstance(raw_port, bool) or not isinstance(raw_port, int):
        raise ConfigError(f"port must be an integer, not {raw_port!r}")
    chosen_port = raw_port
    if not 1 <= chosen_port <= 65535:
        raise ConfigError(f"port out of range: {chosen_port}")

    chosen_host = host or data.get("host") or DEFAULT_HOST
    if not isinstance(chosen_host, str) or not chosen_host.strip():
        raise ConfigError("host must be a non-empty string")
    chosen_host = chosen_host.strip()

    # A phone on the same network can only reach us on a non-loopback address, so that listener is
    # allowed — but never without a token. Loopback needs none: only this account can reach it.
    serve_token: str | None = None
    if chosen_host not in LOOPBACK_HOSTS:
        if access_token_file:
            serve_token = _read_token_file(access_token_file)
        else:
            serve_token = (os.environ.get(ACCESS_TOKEN_ENV) or "").strip() or None
        if serve_token is None:
            raise ConfigError(
                f"listening on {chosen_host} needs an access token: pass --access-token-file or set "
                f"{ACCESS_TOKEN_ENV}. Without one any device on your network could use these tools"
            )

    root = _workspace_root(
        workspace_root if workspace_root is not None else data.get("workspace_root"),
        directories,
        cwd,
    )

    return Config(
        host=chosen_host,
        port=chosen_port,
        allowed_directories=directories,
        blocked_commands=tuple(blocked),
        phone_url=phone_url,
        phone_token=token,
        workspace_root=root,
        serve_token=serve_token,
    )
