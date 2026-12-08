"""Facade over the PC tools: one namespace, one dispatch table, one informational tool.

The actual work lives in :mod:`mika_pc.workspaces` (list/create/open a workspace),
:mod:`mika_pc.filetools` (list/read/write/search) and :mod:`mika_pc.shell` (``pc_shell_run``); this
class exists so the registry has a single object to talk to and so ``pc_info`` can answer "what may
you touch?" from the same Guard the tools use.
"""

from __future__ import annotations

import platform
import sys
from pathlib import Path
from typing import Any

from .arguments import check_keys
from .filetools import FileTools
from .mcp_http import InvalidParams
from .safety import Guard
from .shell import ShellTools
from .workspaces import WorkspaceTools, Workspaces

INFO_TOOL = {
    "name": "pc_info",
    "description": "Which directories this bridge may touch, the open workspace, plus platform details.",
    "inputSchema": {"type": "object", "properties": {}, "additionalProperties": False},
}


class Workspace:
    def __init__(self, guard: Guard, workspaces: Workspaces):
        self.guard = guard
        self.workspaces = workspaces
        self._files = FileTools(guard, workspaces)
        self._shell = ShellTools(guard, workspaces)
        self._spaces = WorkspaceTools(workspaces)
        self._known = frozenset(
            {INFO_TOOL["name"]} | self._files.names | self._shell.names | self._spaces.names
        )

    def definitions(self) -> list[dict]:
        return [
            dict(INFO_TOOL),
            *self._spaces.definitions(),
            *self._files.definitions(),
            *self._shell.definitions(),
        ]

    def call(self, name: str, args: dict) -> dict[str, Any]:
        if name == INFO_TOOL["name"]:
            return self.info(args)
        if name in self._spaces.names:
            return self._spaces.call(name, args)
        if name in self._files.names:
            return self._files.call(name, args)
        if name in self._shell.names:
            return self._shell.call(name, args)
        raise InvalidParams(f"Unknown PC tool: {name}")

    def info(self, args: dict) -> dict[str, Any]:
        check_keys(args, set())
        return {
            "platform": f"{platform.system()} {platform.release()}",
            "python": sys.version.split()[0],
            "cwd": Path.cwd().as_posix(),
            "roots": [root.as_posix() for root in self.guard.allowed_directories],
            "workspace_root": self.workspaces.root.as_posix(),
            "workspace": self.workspaces.current_name,
            "blocked_commands": list(self.guard.blocked_commands),
        }
