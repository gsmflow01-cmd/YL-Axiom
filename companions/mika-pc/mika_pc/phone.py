"""Client for the phone's existing ``/mcp`` endpoint.

Nothing about the phone's tools is redefined here: ``tools/list`` is read once and forwarded as-is,
and ``tools/call`` is sent through with the same name and arguments. That is what keeps mika-pc
compatible with whatever the phone app offers (task tools, mini apps, calls, wake/unlock …) without
a release for every upstream addition.

The connection is the documented one: ``adb forward tcp:8765 tcp:8765``, then
``Authorization: Bearer <token>`` with the token from ``mika connect``. The token lives in this
object and is never logged or returned.
"""

from __future__ import annotations

import json
import threading
import urllib.error
import urllib.request

from . import __version__
from .mcp_http import (
    LEGACY_VERSIONS,
    META_CAPABILITIES,
    META_CLIENT,
    META_VERSION,
    MODERN,
    UNSUPPORTED_VERSION,
)

MAX_BODY = 2_000_001


class PhoneError(Exception):
    """The phone is unreachable, refused the request, or answered something unexpected."""


class _UnsupportedVersion(PhoneError):
    """The phone does not speak the modern generation; fall back to the handshake."""


def _decode(raw: bytes) -> dict | None:
    try:
        value = json.loads(raw.decode("utf-8"))
    except (UnicodeDecodeError, json.JSONDecodeError):
        return None
    return value if isinstance(value, dict) else None


class PhoneTools:
    def __init__(self, url: str, token: str, *, timeout: float = 60.0):
        self.url = url
        self.timeout = timeout
        self._token = token
        self._lock = threading.Lock()
        self._tools: list[dict] = []
        self._last_error: str | None = None
        self._legacy = False
        self._initialized = False
        self._next_id = 0

    # -- tools ------------------------------------------------------------------------------
    def definitions(self) -> list[dict]:
        """The phone's tool definitions; empty (with ``last_error`` set) when it cannot be reached."""
        with self._lock:
            if not self._tools:
                try:
                    self._fetch()
                except PhoneError as error:
                    self._last_error = str(error)
            return [dict(tool) for tool in self._tools]

    def refresh(self) -> list[dict]:
        with self._lock:
            return [dict(tool) for tool in self._fetch()]

    def has(self, name: str) -> bool:
        return any(tool.get("name") == name for tool in self._tools)

    def call(self, name: str, arguments: dict) -> dict:
        with self._lock:
            if not self.has(name):
                self._fetch()
            if not self.has(name):
                raise PhoneError(f"the phone does not offer {name}; check `mika connect` and the app version")
            return self._post("tools/call", {"name": name, "arguments": arguments})

    def status(self) -> dict:
        with self._lock:
            report = {
                "url": self.url,
                "connected": False,
                "tool_count": len(self._tools),
                "last_error": self._last_error,
            }
            try:
                self._post("ping", {})
                if not self._tools:
                    self._fetch()
            except PhoneError as error:
                report["last_error"] = str(error)
                return report
            report.update(connected=True, tool_count=len(self._tools), last_error=None)
            return report

    # -- protocol ---------------------------------------------------------------------------
    def _fetch(self) -> list[dict]:
        result = self._post("tools/list", {})
        tools = result.get("tools")
        if not isinstance(tools, list):
            raise PhoneError("the phone returned an unexpected tools/list result")
        self._tools = [tool for tool in tools if isinstance(tool, dict) and isinstance(tool.get("name"), str)]
        self._last_error = None
        return self._tools

    def _post(self, method: str, params: dict) -> dict:
        if not self._legacy:
            try:
                return self._post_modern(method, params)
            except _UnsupportedVersion:
                self._legacy = True
        if not self._initialized:
            self._post_legacy("initialize", {
                "protocolVersion": LEGACY_VERSIONS[0],
                "capabilities": {},
                "clientInfo": {"name": "mika-pc", "version": __version__},
            })
            self._initialized = True
        return self._post_legacy(method, params)

    def _post_modern(self, method: str, params: dict) -> dict:
        payload = {
            "jsonrpc": "2.0",
            "id": self._new_id(),
            "method": method,
            "params": {
                **params,
                "_meta": {
                    META_VERSION: MODERN,
                    META_CLIENT: {"name": "mika-pc", "version": __version__},
                    META_CAPABILITIES: {},
                },
            },
        }
        headers = {**self._headers(), "MCP-Protocol-Version": MODERN, "Mcp-Method": method}
        if method == "tools/call":
            name = params.get("name")
            if not isinstance(name, str) or not name:
                raise PhoneError("tools/call needs a tool name")
            headers["Mcp-Name"] = name
        return self._send(payload, headers)

    def _post_legacy(self, method: str, params: dict) -> dict:
        payload = {"jsonrpc": "2.0", "id": self._new_id(), "method": method, "params": params}
        return self._send(payload, self._headers())

    def _send(self, payload: dict, headers: dict[str, str]) -> dict:
        status, body = self._http(payload, headers)
        if body is None:
            raise PhoneError(f"the phone answered HTTP {status} without JSON")
        error = body.get("error")
        if isinstance(error, dict):
            code = error.get("code")
            message = str(error.get("message") or "the phone refused the request")
            if code == UNSUPPORTED_VERSION:
                raise _UnsupportedVersion(message)
            raise PhoneError(f"{message} ({code})" if code is not None else message)
        result = body.get("result")
        if not isinstance(result, dict):
            raise PhoneError(f"the phone answered HTTP {status} without a result")
        return result

    def _http(self, payload: dict, headers: dict[str, str]) -> tuple[int, dict | None]:
        request = urllib.request.Request(
            self.url,
            data=json.dumps(payload).encode("utf-8"),
            method="POST",
            headers=headers,
        )
        try:
            with urllib.request.urlopen(request, timeout=self.timeout) as response:
                return response.status, _decode(response.read(MAX_BODY))
        except urllib.error.HTTPError as error:
            return error.code, _decode(error.read(MAX_BODY))
        except urllib.error.URLError as error:
            raise PhoneError(f"cannot reach the phone at {self.url}: {error.reason}") from error
        except (OSError, TimeoutError) as error:
            raise PhoneError(f"cannot reach the phone at {self.url}: {error}") from error

    def _headers(self) -> dict[str, str]:
        return {
            "Authorization": f"Bearer {self._token}",
            "Content-Type": "application/json",
            "Accept": "application/json",
            "User-Agent": f"mika-pc/{__version__}",
            "X-Mika-Client": "mika-pc",
        }

    def _new_id(self) -> int:
        self._next_id += 1
        return self._next_id
