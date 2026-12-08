"""MCP Streamable HTTP endpoint for mika-pc: JSON in, JSON out, no sessions, no SSE.

The phone (``core/.../mcp/McpRpc.kt``) is the reference, and mika-pc mirrors it so one desktop agent
can talk to both. Modern (``2026-07-28``) has no handshake: version, method and — for ``tools/call`` —
the tool name travel in both ``_meta`` and headers and must agree; results carry ``resultType`` and
cache hints. Legacy (``2025-11-25`` and older) does ``initialize`` then plain calls. Everything here
is pure — headers and bytes in, :class:`Response` out — so the contract is testable without a port.
"""

from __future__ import annotations

import json
from dataclasses import dataclass, field
from typing import Any, Mapping, Protocol

from . import __version__

MODERN = "2026-07-28"
MODERN_VERSIONS = (MODERN,)
LEGACY_VERSIONS = ("2025-11-25", "2025-06-18", "2025-03-26")

CACHEABLE = frozenset({"server/discover", "tools/list"})
LIST_TTL_MS = 300_000

PARSE_ERROR = -32700
INVALID_REQUEST = -32600
METHOD_NOT_FOUND = -32601
INVALID_PARAMS = -32602
HEADER_MISMATCH = -32020
UNSUPPORTED_VERSION = -32022

META_VERSION = "io.modelcontextprotocol/protocolVersion"
META_CLIENT = "io.modelcontextprotocol/clientInfo"
META_CAPABILITIES = "io.modelcontextprotocol/clientCapabilities"
META_SERVER = "io.modelcontextprotocol/serverInfo"

INSTRUCTIONS = (
    "mika-pc gives you two kinds of tools. pc_* tools list, read, write and search files inside the "
    "directories the user allowed, and run shell commands there; every path is checked against that "
    "allow-list. mika_* tools are the phone's own tools, forwarded unchanged to Mika on the Android "
    "device: hand it whole tasks with mika_run_task, follow them with mika_wait_task, answer its "
    "questions with mika_answer. Payments and confirmations happen on the phone only."
)


class InvalidParams(Exception):
    """The request itself is malformed (protocol level), not the tool's work."""


class ToolFailure(Exception):
    """A tool refused or failed; the message is meant for the calling agent."""


@dataclass(frozen=True)
class ToolResult:
    text: str
    structured: dict[str, Any] | None = None
    is_error: bool = False

    @classmethod
    def error(cls, message: str) -> "ToolResult":
        return cls(text=message, is_error=True)


@dataclass(frozen=True)
class Response:
    status: int
    body: bytes = b""
    headers: dict[str, str] = field(default_factory=dict)

    @classmethod
    def json(cls, status: int, payload: dict) -> "Response":
        return cls(
            status=status,
            body=json.dumps(payload, ensure_ascii=False, separators=(",", ":")).encode("utf-8"),
            headers={"Content-Type": "application/json"},
        )

    @classmethod
    def empty(cls, status: int) -> "Response":
        return cls(status=status)


class Registry(Protocol):
    """What the endpoint needs from the tool layer; ``tools.Registry`` implements it."""

    def definitions(self) -> list[dict]: ...

    def has(self, name: str) -> bool: ...

    def call(self, name: str, args: dict) -> ToolResult: ...


def _error(status: int, rid: Any, code: int, message: str) -> Response:
    payload: dict[str, Any] = {"jsonrpc": "2.0"}
    if rid is not None:
        payload["id"] = rid
    payload["error"] = {"code": code, "message": message}
    return Response.json(status, payload)


def _decode_header(value: str) -> str:
    """Undo the ``=?base64?…?=`` form used when a header cannot carry the raw value."""
    if value.startswith("=?base64?") and value.endswith("?=") and len(value) >= 11:
        import base64

        try:
            return base64.b64decode(value[9:-2]).decode("utf-8")
        except (ValueError, UnicodeDecodeError):
            return value
    return value


class McpEndpoint:
    def __init__(self, registry: Registry, *, name: str = "mika-pc", version: str = __version__):
        self.registry = registry
        self.name = name
        self.version = version

    # -- transport ---------------------------------------------------------------------------
    def handle(self, headers: Mapping[str, str], body: bytes) -> Response:
        """Handle one POST. ``headers`` keys must already be lowercase."""
        if headers.get("origin"):
            # Same rule as the phone: a web page must never reach this port through a browser.
            return _error(403, None, INVALID_REQUEST, "Requests carrying Origin are not allowed")
        content_type = headers.get("content-type", "").split(";")[0].strip().lower()
        if content_type != "application/json":
            return _error(415, None, INVALID_REQUEST, "Content-Type must be application/json")
        accept = headers.get("accept", "").lower()
        if accept and not any(t in accept for t in ("application/json", "*/*", "application/*", "text/event-stream")):
            return _error(406, None, INVALID_REQUEST, "Accept must include application/json")

        try:
            message = json.loads(body.decode("utf-8"))
        except (UnicodeDecodeError, json.JSONDecodeError):
            return _error(400, None, PARSE_ERROR, "Parse error")
        if isinstance(message, list):
            return _error(400, None, INVALID_REQUEST, "Batches are not supported")
        if not isinstance(message, dict) or message.get("jsonrpc") != "2.0":
            return _error(400, None, INVALID_REQUEST, "Not a JSON-RPC 2.0 message")

        method = message.get("method")
        if not isinstance(method, str) or not method:
            # We never send requests of our own, so a message with a result or an error is the
            # client's answer to something that cannot exist. Accept it silently, like the phone
            # does; anything else without a method is simply broken.
            if "result" in message or "error" in message:
                return Response.empty(202)
            return _error(400, None, INVALID_REQUEST, "Missing method")
        if "id" not in message:
            return Response.empty(202)  # a notification: accept, answer nothing

        rid = message["id"]
        if isinstance(rid, bool) or not isinstance(rid, (str, int, float)):
            return _error(400, None, INVALID_REQUEST, "id must be a string or a number")

        params = message.get("params")
        if params is None:
            params = {}
        if not isinstance(params, dict):
            # No _meta means no generation to route by; the reference answers 400 either way.
            return _error(400, rid, INVALID_PARAMS, "params must be an object")

        meta = params.get("_meta")
        version = meta.get(META_VERSION) if isinstance(meta, dict) else None
        if isinstance(version, str) and method != "initialize":
            return self._modern(headers, rid, method, params, meta, version)
        return self._legacy(headers, rid, method, params)

    # -- protocol generations ----------------------------------------------------------------
    def _modern(self, headers: Mapping[str, str], rid: Any, method: str, params: dict,
                meta: dict, version: str) -> Response:
        header_version = headers.get("mcp-protocol-version")
        if header_version is None:
            return _error(400, rid, HEADER_MISMATCH, "Missing MCP-Protocol-Version header")
        if header_version != version:
            return _error(400, rid, HEADER_MISMATCH,
                          f"Header mismatch: MCP-Protocol-Version '{header_version}' does not match body '{version}'")
        if version not in MODERN_VERSIONS:
            return self._unsupported(rid, version)
        header_method = headers.get("mcp-method")
        if header_method is None:
            return _error(400, rid, HEADER_MISMATCH, "Missing Mcp-Method header")
        if header_method != method:
            return _error(400, rid, HEADER_MISMATCH,
                          f"Header mismatch: Mcp-Method '{header_method}' does not match body '{method}'")
        if method == "tools/call":
            header_name = headers.get("mcp-name")
            if header_name is None:
                return _error(400, rid, HEADER_MISMATCH, "Missing Mcp-Name header")
            if _decode_header(header_name) != params.get("name"):
                return _error(400, rid, HEADER_MISMATCH, "Header mismatch: Mcp-Name does not match body")
        if not isinstance(meta.get(META_CAPABILITIES), dict):
            return _error(400, rid, INVALID_PARAMS, f"Missing {META_CAPABILITIES} in _meta")

        try:
            result = self._dispatch(method, params)
        except InvalidParams as error:
            return _error(400, rid, INVALID_PARAMS, str(error))
        except _UnknownMethod as error:
            return _error(404, rid, METHOD_NOT_FOUND, str(error))

        complete: dict[str, Any] = {"resultType": "complete", **result}
        if method in CACHEABLE:
            complete["ttlMs"] = LIST_TTL_MS
            complete["cacheScope"] = "private"
        complete["_meta"] = {META_SERVER: self._server_info()}
        return Response.json(200, {"jsonrpc": "2.0", "id": rid, "result": complete})

    def _legacy(self, headers: Mapping[str, str], rid: Any, method: str, params: dict) -> Response:
        header_version = headers.get("mcp-protocol-version")
        if header_version is not None and method != "initialize" and header_version not in LEGACY_VERSIONS:
            # The header names a generation the body does not speak: either a modern client that
            # forgot the mandatory _meta block, or a version neither side knows. The phone answers
            # these two cases differently, so mirror it instead of guessing.
            if header_version in MODERN_VERSIONS:
                return _error(400, rid, INVALID_PARAMS, f"Missing _meta.{META_VERSION}")
            return self._unsupported(rid, header_version)
        try:
            result = self._dispatch(method, params)
        except InvalidParams as error:
            return _error(200, rid, INVALID_PARAMS, str(error))
        except _UnknownMethod as error:
            return _error(200, rid, METHOD_NOT_FOUND, str(error))
        return Response.json(200, {"jsonrpc": "2.0", "id": rid, "result": result})

    def _dispatch(self, method: str, params: dict) -> dict:
        if method == "initialize":
            requested = params.get("protocolVersion")
            return {
                "protocolVersion": requested if requested in LEGACY_VERSIONS else LEGACY_VERSIONS[0],
                "capabilities": {"tools": {"listChanged": False}},
                "serverInfo": self._server_info(),
                "instructions": INSTRUCTIONS,
            }
        if method == "server/discover":
            return {
                "supportedVersions": list(MODERN_VERSIONS + LEGACY_VERSIONS),
                "capabilities": {"tools": {"listChanged": False}},
                "instructions": INSTRUCTIONS,
            }
        if method == "ping":
            return {}
        if method == "tools/list":
            return {"tools": self.registry.definitions()}
        if method == "tools/call":
            return self._tool_call(params)
        raise _UnknownMethod(f"Method not found: {method}")

    def _tool_call(self, params: dict) -> dict:
        name = params.get("name")
        if not isinstance(name, str) or not name:
            raise InvalidParams("params.name must be a string")
        if not self.registry.has(name):
            raise InvalidParams(f"Unknown tool: {name}")
        arguments = params.get("arguments")
        if arguments is None:
            arguments = {}
        if not isinstance(arguments, dict):
            raise InvalidParams("params.arguments must be an object")
        try:
            out = self.registry.call(name, arguments)
        except InvalidParams:
            raise
        except Exception as error:  # a broken tool must not take the endpoint down
            return _tool_result(f"mika-pc could not do that: {error}", None, True)
        return _tool_result(out.text, out.structured, out.is_error)

    # -- helpers -----------------------------------------------------------------------------
    def _unsupported(self, rid: Any, requested: str) -> Response:
        return Response.json(400, {
            "jsonrpc": "2.0",
            "id": rid,
            "error": {
                "code": UNSUPPORTED_VERSION,
                "message": "Unsupported protocol version",
                "data": {"supported": list(MODERN_VERSIONS + LEGACY_VERSIONS), "requested": requested},
            },
        })

    def _server_info(self) -> dict:
        return {"name": self.name, "title": "Mika PC", "version": self.version}


class _UnknownMethod(Exception):
    pass


def _tool_result(text: str, structured: dict | None, is_error: bool) -> dict:
    payload: dict[str, Any] = {
        "content": [{"type": "text", "text": text}],
        "isError": is_error,
    }
    if structured is not None:
        payload["structuredContent"] = structured
    return payload
