"""The one tool registry mika-pc serves.

Two groups, deliberately namespaced so a desktop agent can tell where a tool runs:

* ``pc_*`` — local tools, implemented by :class:`mika_pc.workspace.Workspace` and gated by the
  single :class:`mika_pc.safety.Guard`.
* everything else — forwarded unchanged to the phone. Upstream keeps ownership of those names
  (``mika_*`` today), so mika-pc must not rename or reinterpret them.

A phone tool whose name collides with a local one is skipped rather than shadowed: local names win,
because a silent swap of where a tool runs is exactly the kind of surprise a bridge must not have.
"""

from __future__ import annotations

import json
from typing import Any

from .mcp_http import InvalidParams, ToolResult
from .phone import PhoneError, PhoneTools
from .safety import SafetyError
from .workspace import Workspace

STATUS_TOOL = {
    "name": "pc_phone_status",
    "description": "Whether the phone is reachable from this bridge, and how many of its tools are offered.",
    "inputSchema": {"type": "object", "properties": {}, "additionalProperties": False},
}


def _wrap(payload: dict[str, Any]) -> ToolResult:
    return ToolResult(
        text=json.dumps(payload, ensure_ascii=False, indent=2, default=str),
        structured=payload,
    )


def _from_phone(raw: dict) -> ToolResult:
    content = raw.get("content")
    parts = [
        str(part.get("text", ""))
        for part in (content if isinstance(content, list) else [])
        if isinstance(part, dict) and part.get("type") == "text"
    ]
    structured = raw.get("structuredContent")
    return ToolResult(
        text="\n".join(p for p in parts if p) or "(the phone returned no text)",
        structured=structured if isinstance(structured, dict) else None,
        is_error=bool(raw.get("isError")),
    )


class Registry:
    def __init__(self, workspace: Workspace, phone: PhoneTools | None = None):
        self._workspace = workspace
        self._phone = phone
        self._pc = {tool["name"]: tool for tool in workspace.definitions()}
        if phone is not None:
            self._pc[STATUS_TOOL["name"]] = STATUS_TOOL

    def definitions(self) -> list[dict]:
        tools = [dict(tool) for tool in self._pc.values()]
        if self._phone is None:
            return tools
        seen = {tool["name"] for tool in tools}
        for tool in self._phone.definitions():
            name = tool.get("name")
            if isinstance(name, str) and name not in seen:
                tools.append(tool)
                seen.add(name)
        return tools

    def has(self, name: str) -> bool:
        if name in self._pc:
            return True
        if self._phone is None:
            return False
        if self._phone.has(name):
            return True
        # A client is allowed to call before it lists (the modern generation has no handshake), so
        # an unanswered name triggers exactly one lazy tools/list. PhoneTools.definitions() keeps
        # the failure in its status instead of raising, which is why this stays safe to call.
        return any(tool.get("name") == name for tool in self._phone.definitions())

    def call(self, name: str, args: dict) -> ToolResult:
        if name == STATUS_TOOL["name"]:
            return _wrap(self._status())
        if name in self._pc:
            try:
                return _wrap(self._workspace.call(name, args))
            except InvalidParams:
                raise
            except (SafetyError, OSError, ValueError) as error:
                return ToolResult.error(str(error))
        if self._phone is not None and self.has(name):
            try:
                return _from_phone(self._phone.call(name, args))
            except PhoneError as error:
                return ToolResult.error(str(error))
        raise InvalidParams(f"Unknown tool: {name}")

    def _status(self) -> dict:
        if self._phone is None:
            return {"configured": False, "connected": False, "last_error": "--no-phone was used"}
        report = self._phone.status()
        report["configured"] = True
        return report
