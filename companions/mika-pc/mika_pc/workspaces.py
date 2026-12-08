"""The workspace registry: named folders under one root, the unit a coding agent works in.

A workspace is a directory ``<root>/<name>``; there is no second store and no metadata file. Listing
reads the disk, because a folder the user made in Explorer is a workspace too, and a deleted folder
must not linger in a list.

Two things live here:

* :class:`Workspaces` — resolves a workspace name to a directory and remembers which one is open.
  Every path it returns has already passed :meth:`mika_pc.safety.Guard.resolve`, so a name can pick
  the base folder but can never leave the allowed roots.
* the three ``pc_workspace_*`` tools in :class:`WorkspaceTools`.

The open workspace is process state and is not persisted: after a restart the root itself is the
default, which is the same answer a fresh client gets from ``pc_workspace_list``.
"""

from __future__ import annotations

import os
import re
import subprocess
import time
from pathlib import Path
from typing import Any

from .arguments import boolean, check_keys
from .mcp_http import InvalidParams
from .safety import Guard, SafetyError

# One path segment, no separators, no leading dot, no "..". A window-limited name keeps the
# containment story short: the workspace is exactly one level under the root.
NAME = re.compile(r"^[A-Za-z0-9][A-Za-z0-9._-]{0,63}$")

MAX_WORKSPACES = 200
MAX_COUNTED_ENTRIES = 1000

WORKSPACE_TOOLS: tuple[dict, ...] = (
    {
        "name": "pc_workspace_list",
        "description": "List the workspaces (folders under the workspace root) and which one is open.",
        "inputSchema": {"type": "object", "properties": {}, "additionalProperties": False},
    },
    {
        "name": "pc_workspace_create",
        "description": "Create a workspace folder; fails if the name is taken.",
        "inputSchema": {
            "type": "object",
            "properties": {
                "name": {"type": "string", "description": "Folder name under the workspace root."},
                "init_git": {"type": "boolean", "default": False, "description": "Also run `git init`."},
            },
            "required": ["name"],
            "additionalProperties": False,
        },
    },
    {
        "name": "pc_workspace_open",
        "description": "Make a workspace the default for this process; later tools may then omit `workspace`.",
        "inputSchema": {
            "type": "object",
            "properties": {"name": {"type": "string"}},
            "required": ["name"],
            "additionalProperties": False,
        },
    },
)

# Accepted by every file/shell tool as an optional base-folder selector.
WORKSPACE_ARG = {
    "type": "string",
    "description": "Workspace name; defaults to the open workspace, then the workspace root.",
}


def check_name(value: str) -> str:
    name = value.strip()
    if name in ("", ".", "..") or not NAME.match(name):
        raise SafetyError(
            f"invalid workspace name: {value!r} (letters, digits, dot, dash and underscore only; "
            "no separators, no leading dot)"
        )
    return name


class Workspaces:
    def __init__(self, guard: Guard, root: str | os.PathLike[str] | None = None):
        self.guard = guard
        base = Path(root) if root is not None else guard.allowed_directories[0]
        self.root = guard.resolve(base, must_exist=True)
        if not self.root.is_dir():
            raise SafetyError(f"workspace root is not a directory: {self.root}")
        self._current: str | None = None

    # -- lookups -----------------------------------------------------------------------------
    @property
    def current_name(self) -> str | None:
        return self._current

    def current(self) -> Path:
        return self.root / self._current if self._current else self.root

    def path_of(self, value: str | None) -> Path:
        """Directory for ``value``; ``None``/empty means the open workspace, else the root."""
        if value is None or not str(value).strip():
            return self.current()
        name = check_name(str(value))
        path = self.guard.resolve(self.root / name, must_exist=True)
        if not path.is_dir():
            raise SafetyError(f"not a workspace: {name}")
        return path

    # -- operations --------------------------------------------------------------------------
    def list(self) -> dict[str, Any]:
        items: list[dict[str, Any]] = []
        truncated = False
        try:
            children = sorted(self.root.iterdir(), key=lambda p: p.name.lower())
        except OSError as error:
            raise SafetyError(f"cannot list {self.root.as_posix()}: {error.strerror or error}") from error
        for child in children:
            if not child.is_dir() or child.name.startswith("."):
                continue
            if len(items) >= MAX_WORKSPACES:
                truncated = True
                break
            items.append(self._describe(child))
        return {
            "root": self.root.as_posix(),
            "current": self._current,
            "workspaces": items,
            "truncated": truncated,
        }

    def create(self, name_value: str, init_git: bool = False) -> dict[str, Any]:
        name = check_name(name_value)
        target = self.root / name
        if target.exists():
            raise SafetyError(f"workspace already exists: {name}")
        # Resolve the parent first so the containment check happens before mkdir.
        self.guard.resolve(self.root, must_exist=True)
        try:
            target.mkdir()
        except OSError as error:
            raise SafetyError(f"cannot create {name}: {error.strerror or error}") from error
        result: dict[str, Any] = {"name": name, "path": target.as_posix(), "created": True}
        if init_git:
            result["git"] = _git_init(target)
        return result

    def open(self, name_value: str) -> dict[str, Any]:
        name = check_name(name_value)
        path = self.path_of(name)
        self._current = name
        return {"name": name, "path": path.as_posix(), "current": True}

    def _describe(self, path: Path) -> dict[str, Any]:
        entries = 0
        try:
            for entries, _ in enumerate(os.scandir(path), 1):
                if entries >= MAX_COUNTED_ENTRIES:
                    break
        except OSError:
            pass
        try:
            modified = int(path.stat().st_mtime)
        except OSError:
            modified = None
        return {
            "name": path.name,
            "path": path.as_posix(),
            "entries": entries,
            "modified_at": modified,
            "open": path.name == self._current,
        }


def _git_init(path: Path) -> dict[str, Any]:
    """Best effort: a missing git is a note in the result, not a failed workspace."""
    try:
        done = subprocess.run(
            ["git", "init", "--quiet"], cwd=str(path), capture_output=True, timeout=30,
        )
    except (OSError, subprocess.TimeoutExpired) as error:
        return {"ok": False, "error": str(error)}
    return {
        "ok": done.returncode == 0,
        "error": None if done.returncode == 0 else (done.stderr.decode("utf-8", "replace")[:400] or "git failed"),
    }


class WorkspaceTools:
    """The three registry tools, with the same argument checking as the file tools."""

    def __init__(self, workspaces: Workspaces):
        self.workspaces = workspaces
        self._handlers = {
            "pc_workspace_list": self.list_workspaces,
            "pc_workspace_create": self.create_workspace,
            "pc_workspace_open": self.open_workspace,
        }
        self.names = frozenset(self._handlers)

    def definitions(self) -> list[dict]:
        return [dict(tool) for tool in WORKSPACE_TOOLS]

    def call(self, name: str, args: dict) -> dict[str, Any]:
        handler = self._handlers.get(name)
        if handler is None:
            raise InvalidParams(f"Unknown PC workspace tool: {name}")
        return handler(args)

    def list_workspaces(self, args: dict) -> dict[str, Any]:
        check_keys(args, set())
        return self.workspaces.list()

    def create_workspace(self, args: dict) -> dict[str, Any]:
        check_keys(args, {"name", "init_git"})
        raw = args.get("name")
        if raw is None:
            raise InvalidParams("name is required")
        if not isinstance(raw, str):
            raise InvalidParams("name must be a string")
        return self.workspaces.create(
            raw,
            init_git=boolean(args, "init_git", False),
        )

    def open_workspace(self, args: dict) -> dict[str, Any]:
        check_keys(args, {"name"})
        raw = args.get("name")
        if raw is None:
            raise InvalidParams("name is required")
        if not isinstance(raw, str):
            raise InvalidParams("name must be a string")
        return self.workspaces.open(raw)
