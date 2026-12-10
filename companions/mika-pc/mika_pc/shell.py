"""``pc_shell_run``: the one PC tool that is not a filesystem operation.

The command blocklist is a floor, not a sandbox — a shell can do anything the user account can. The
Guard checks the command and the working directory; the working directory is the only containment
this tool has, so README.md states the residual risk instead of implying more.
"""

from __future__ import annotations

import subprocess
from pathlib import Path
from typing import Any

from .arguments import check_keys, integer, string
from .filetools import MAX_OUTPUT_CHARS
from .mcp_http import InvalidParams
from .safety import Guard, SafetyError
from .workspaces import WORKSPACE_ARG, Workspaces

SHELL_TOOLS: tuple[dict, ...] = (
    {
        "name": "pc_shell_run",
        "description": "Run a shell command inside an allowed directory and return exit code, stdout and stderr.",
        "inputSchema": {
            "type": "object",
            "properties": {
                "command": {"type": "string"},
                "cwd": {"type": "string", "description": "Working directory; defaults to the workspace."},
                "workspace": WORKSPACE_ARG,
                "timeout_s": {"type": "integer", "minimum": 1, "maximum": 600, "default": 60},
            },
            "required": ["command"],
            "additionalProperties": False,
        },
    },
)


def _decode(raw: bytes | None) -> str:
    if not raw:
        return ""
    text = raw.decode("utf-8", "replace")
    if len(text) > MAX_OUTPUT_CHARS:
        return text[:MAX_OUTPUT_CHARS] + f"\n… truncated at {MAX_OUTPUT_CHARS} characters"
    return text


class ShellTools:
    def __init__(self, guard: Guard, workspaces: Workspaces):
        self.guard = guard
        self.workspaces = workspaces
        self.names = frozenset({"pc_shell_run"})

    def definitions(self) -> list[dict]:
        return [dict(tool) for tool in SHELL_TOOLS]

    def call(self, name: str, args: dict) -> dict[str, Any]:
        if name != "pc_shell_run":
            raise InvalidParams(f"Unknown PC shell tool: {name}")
        return self.run(args)

    def run(self, args: dict) -> dict[str, Any]:
        check_keys(args, {"command", "cwd", "workspace", "timeout_s"})
        command = self.guard.check_command(string(args, "command", required=True))
        base = self.workspaces.path_of(string(args, "workspace"))
        raw_cwd = string(args, "cwd")
        if raw_cwd is None:
            cwd = self.guard.resolve(base, must_exist=True)
        else:
            candidate = Path(raw_cwd).expanduser()
            cwd = self.guard.resolve(candidate if candidate.is_absolute() else base / candidate, must_exist=True)
        if not cwd.is_dir():
            raise SafetyError(f"cwd is not a directory: {self._display(cwd)}")
        timeout = integer(args, "timeout_s", default=60, minimum=1, maximum=600)
        try:
            done = subprocess.run(command, shell=True, cwd=str(cwd), capture_output=True, timeout=timeout)
        except subprocess.TimeoutExpired as expired:
            return {
                "command": command,
                "cwd": self._display(cwd),
                "exit_code": None,
                "timed_out": True,
                "stdout": _decode(expired.stdout),
                "stderr": _decode(expired.stderr),
            }
        return {
            "command": command,
            "cwd": self._display(cwd),
            "exit_code": done.returncode,
            "timed_out": False,
            "stdout": _decode(done.stdout),
            "stderr": _decode(done.stderr),
        }

    def _display(self, path: Path) -> str:
        # Workspace first, for the same reason as FileTools.display: that is the base the agent
        # sends paths against.
        for base in (self.workspaces.current(), self.guard.root_of(path)):
            try:
                return path.relative_to(base).as_posix() or "."
            except ValueError:
                continue
        return path.as_posix()
