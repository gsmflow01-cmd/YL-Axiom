"""The PC file tools: list, read, write and search inside the Guard's roots.

Every path goes through :meth:`mika_pc.safety.Guard.resolve` before the disk is touched; this module
never reasons about containment itself. Sizes are capped because a coding agent only needs the slice
it asked for, and a huge log pasted into a model's context helps nobody.
"""

from __future__ import annotations

import os
from pathlib import Path
from typing import Any

from .arguments import boolean, check_keys, integer, string
from .mcp_http import InvalidParams
from .safety import Guard, SafetyError
from .workspaces import WORKSPACE_ARG, Workspaces

MAX_READ_BYTES = 1_000_000
MAX_WRITE_BYTES = 4_000_000
MAX_OUTPUT_CHARS = 200_000
MAX_ENTRIES = 500
MAX_SEARCH_FILES = 2_000
SKIP_DIRS = frozenset({
    ".git", ".gradle", ".idea", ".venv", "venv", "node_modules", "__pycache__",
    "dist", "build", "out", "target",
})

FILE_TOOLS: tuple[dict, ...] = (
    {
        "name": "pc_list_files",
        "description": "List files and folders under an allowed directory (recursive, capped).",
        "inputSchema": {
            "type": "object",
            "properties": {
                "path": {"type": "string", "description": "Relative to the workspace; defaults to it."},
                "workspace": WORKSPACE_ARG,
                "max_entries": {"type": "integer", "minimum": 1, "maximum": MAX_ENTRIES, "default": 200},
            },
            "additionalProperties": False,
        },
    },
    {
        "name": "pc_read_file",
        "description": "Read a UTF-8 text file inside an allowed directory.",
        "inputSchema": {
            "type": "object",
            "properties": {
                "path": {"type": "string"},
                "workspace": WORKSPACE_ARG,
                "offset": {"type": "integer", "minimum": 1, "description": "First line, 1-based.", "default": 1},
                "limit": {"type": "integer", "minimum": 0, "description": "Lines to read; 0 reads to the end.", "default": 0},
            },
            "required": ["path"],
            "additionalProperties": False,
        },
    },
    {
        "name": "pc_write_file",
        "description": "Write a UTF-8 text file inside an allowed directory, creating parent folders by default.",
        "inputSchema": {
            "type": "object",
            "properties": {
                "path": {"type": "string"},
                "workspace": WORKSPACE_ARG,
                "content": {"type": "string"},
                "create_dirs": {"type": "boolean", "default": True},
            },
            "required": ["path", "content"],
            "additionalProperties": False,
        },
    },
    {
        "name": "pc_search_files",
        "description": "Search text files for a literal string; returns path:line and the line.",
        "inputSchema": {
            "type": "object",
            "properties": {
                "query": {"type": "string"},
                "path": {"type": "string", "description": "Where to start; defaults to the workspace."},
                "workspace": WORKSPACE_ARG,
                "max_results": {"type": "integer", "minimum": 1, "maximum": 200, "default": 50},
                "case_sensitive": {"type": "boolean", "default": False},
            },
            "required": ["query"],
            "additionalProperties": False,
        },
    },
)


def _is_binary(chunk: bytes) -> bool:
    return b"\x00" in chunk


class FileTools:
    def __init__(self, guard: Guard, workspaces: Workspaces):
        self.guard = guard
        self.workspaces = workspaces
        self._handlers = {
            "pc_list_files": self.list_files,
            "pc_read_file": self.read_file,
            "pc_write_file": self.write_file,
            "pc_search_files": self.search_files,
        }
        self.names = frozenset(self._handlers)

    def definitions(self) -> list[dict]:
        return [dict(tool) for tool in FILE_TOOLS]

    def call(self, name: str, args: dict) -> dict[str, Any]:
        handler = self._handlers.get(name)
        if handler is None:
            raise InvalidParams(f"Unknown PC file tool: {name}")
        return handler(args)

    # -- path resolution ---------------------------------------------------------------------
    def _resolve(self, args: dict, key: str, *, required: bool = False, must_exist: bool = False) -> Path:
        """Resolve an argument against the workspace it names (or the open one).

        The workspace only chooses the base folder: the result still goes through the Guard, so an
        absolute path or an odd `workspace` name cannot leave the allowed roots.
        """
        base = self.workspaces.path_of(string(args, "workspace"))
        raw = string(args, key, required=required)
        if raw is None:
            return self.guard.resolve(base, must_exist=must_exist)
        candidate = Path(raw).expanduser()
        if not candidate.is_absolute():
            candidate = base / candidate
        return self.guard.resolve(candidate, must_exist=must_exist)

    def display(self, path: Path) -> str:
        """Path as the agent should see it: relative to the open workspace, else its allowed root.

        The workspace comes first because every tool takes workspace-relative paths. Showing
        ``zclaw/main/cron.c`` for a path the agent must send back as ``main/cron.c`` costs it a
        failed call and a retry.
        """
        for base in (self.workspaces.current(), self.guard.root_of(path)):
            try:
                return path.relative_to(base).as_posix() or "."
            except ValueError:
                continue
        return path.as_posix()

    # -- tools ------------------------------------------------------------------------------
    def list_files(self, args: dict) -> dict[str, Any]:
        check_keys(args, {"path", "workspace", "max_entries"})
        start = self._resolve(args, "path", must_exist=True)
        max_entries = integer(args, "max_entries", default=200, minimum=1, maximum=MAX_ENTRIES)
        entries: list[dict[str, Any]] = []
        truncated = False
        if start.is_file():
            entries.append(self._entry(start))
        else:
            for dirpath, dirnames, filenames in os.walk(start):
                dirnames[:] = sorted(d for d in dirnames if d.lower() not in SKIP_DIRS)
                for name in sorted(dirnames + filenames):
                    path = Path(dirpath) / name
                    if len(entries) >= max_entries:
                        truncated = True
                        break
                    if path.is_symlink():
                        continue
                    entries.append(self._entry(path))
                if truncated:
                    break
        return {"path": self.display(start), "entries": entries, "truncated": truncated}

    def _entry(self, path: Path) -> dict[str, Any]:
        is_dir = path.is_dir()
        try:
            size = None if is_dir else path.stat().st_size
        except OSError:
            size = None
        return {"path": self.display(path), "type": "dir" if is_dir else "file", "size": size}

    def read_file(self, args: dict) -> dict[str, Any]:
        check_keys(args, {"path", "workspace", "offset", "limit"})
        path = self._resolve(args, "path", required=True, must_exist=True)
        if not path.is_file():
            raise SafetyError(f"not a file: {self.display(path)}")
        size = path.stat().st_size
        if size > MAX_READ_BYTES:
            raise SafetyError(f"file is {size} bytes; the limit is {MAX_READ_BYTES}. Use pc_shell_run to read a slice.")
        data = path.read_bytes()
        if _is_binary(data[:8192]):
            raise SafetyError(f"{self.display(path)} looks binary; use pc_shell_run instead")
        lines = data.decode("utf-8", "replace").splitlines(keepends=True)
        offset = integer(args, "offset", default=1, minimum=1, maximum=10_000_000)
        limit = integer(args, "limit", default=0, minimum=0, maximum=MAX_OUTPUT_CHARS)
        selected = lines[offset - 1: offset - 1 + limit if limit else None]
        body = "".join(selected)
        if len(body) > MAX_OUTPUT_CHARS:
            body = body[:MAX_OUTPUT_CHARS] + f"\n… truncated at {MAX_OUTPUT_CHARS} characters"
        return {
            "path": self.display(path),
            "offset": offset,
            "lines": len(selected),
            "total_lines": len(lines),
            "text": body,
        }

    def write_file(self, args: dict) -> dict[str, Any]:
        check_keys(args, {"path", "workspace", "content", "create_dirs"})
        target = self._resolve(args, "path", required=True)
        content = args.get("content")
        if not isinstance(content, str):
            raise InvalidParams("content must be a string")
        create_dirs = boolean(args, "create_dirs", True)
        if target.exists() and target.is_dir():
            raise SafetyError(f"is a directory: {self.display(target)}")
        data = content.encode("utf-8")
        if len(data) > MAX_WRITE_BYTES:
            raise SafetyError(f"refusing to write {len(data)} bytes; the limit is {MAX_WRITE_BYTES}")
        if not target.parent.is_dir():
            if not create_dirs:
                raise SafetyError(f"parent directory does not exist: {self.display(target.parent)}")
            target.parent.mkdir(parents=True, exist_ok=True)
        target.write_bytes(data)
        return {"path": self.display(target), "bytes": len(data)}

    def search_files(self, args: dict) -> dict[str, Any]:
        check_keys(args, {"query", "path", "workspace", "max_results", "case_sensitive"})
        query = string(args, "query", required=True)
        start = self._resolve(args, "path", must_exist=True)
        max_results = integer(args, "max_results", default=50, minimum=1, maximum=200)
        case_sensitive = boolean(args, "case_sensitive", False)
        needle = query if case_sensitive else query.lower()
        matches: list[dict[str, Any]] = []
        scanned = 0
        for path in self._text_files(start):
            scanned += 1
            try:
                text = path.read_text(encoding="utf-8", errors="replace")
            except OSError:
                continue
            for number, line in enumerate(text.splitlines(), 1):
                hay = line if case_sensitive else line.lower()
                if needle in hay:
                    matches.append({"path": self.display(path), "line": number, "text": line[:400]})
                    if len(matches) >= max_results:
                        break
            if len(matches) >= max_results:
                break
        return {
            "query": query,
            "matches": matches,
            "files_scanned": scanned,
            "truncated": len(matches) >= max_results or scanned >= MAX_SEARCH_FILES,
        }

    def _text_files(self, start: Path):
        count = 0
        if start.is_file():
            yield start
            return
        for dirpath, dirnames, filenames in os.walk(start):
            dirnames[:] = sorted(d for d in dirnames if d.lower() not in SKIP_DIRS)
            for name in sorted(filenames):
                if count >= MAX_SEARCH_FILES:
                    return
                path = Path(dirpath) / name
                try:
                    if path.is_symlink() or path.stat().st_size > MAX_READ_BYTES:
                        continue
                except OSError:
                    continue
                count += 1
                yield path
