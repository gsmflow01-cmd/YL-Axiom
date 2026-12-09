"""Loopback HTTP server around :class:`mika_pc.mcp_http.McpEndpoint`.

Only ``POST /mcp`` matters; ``GET /health`` exists so a script can wait for readiness without
speaking MCP. The listener is bound to a loopback address by ``config``, and the endpoint refuses any
request that carries an ``Origin`` header, so a web page cannot drive it through the browser.
"""

from __future__ import annotations

import hmac
import sys
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

from .mcp_http import McpEndpoint, Response

MAX_BODY = 8_000_000


class BridgeServer(ThreadingHTTPServer):
    daemon_threads = True
    # Fail loudly instead of silently sharing a busy port with whatever else is listening.
    allow_reuse_address = False

    def __init__(self, address: tuple[str, int], endpoint: McpEndpoint, token: str | None = None):
        self.endpoint = endpoint
        # None means loopback-only: no device but this one can connect, so nothing to present.
        self.token = token
        super().__init__(address, _Handler)


class _Handler(BaseHTTPRequestHandler):
    server_version = "mika-pc"
    protocol_version = "HTTP/1.1"

    def do_POST(self) -> None:  # noqa: N802 - http.server naming
        # A trailing slash is the same route: people copy `http://host:8766/mcp/` from a browser.
        if self.path.split("?", 1)[0].rstrip("/") != "/mcp":
            # Say where the route is: a client that posts to `/` otherwise only sees a bare 404.
            self._refuse(404, b'{"error":"not found","hint":"the MCP route is POST /mcp"}')
            return
        try:
            length = int(self.headers.get("Content-Length") or 0)
        except ValueError:
            self._refuse(400, b'{"error":"bad Content-Length"}')
            return
        if length < 0 or length > MAX_BODY:
            self._refuse(413, b'{"error":"request body too large"}')
            return
        body = self.rfile.read(length)
        if not self._authorized():
            # Answer as if the route did not exist; a wrong token learns nothing about the server.
            self._refuse(401, b'{"error":"unauthorized"}', {"WWW-Authenticate": "Bearer"})
            return
        headers = {key.lower(): value for key, value in self.headers.items()}
        self._emit_response(self.server.endpoint.handle(headers, body))

    def _authorized(self) -> bool:
        expected = self.server.token
        if expected is None:
            return True
        header = self.headers.get("Authorization") or ""
        prefix = "Bearer "
        if not header.startswith(prefix):
            return False
        return hmac.compare_digest(header[len(prefix):].strip(), expected)

    def do_GET(self) -> None:  # noqa: N802 - http.server naming
        if self.path.split("?", 1)[0] == "/health":
            self._emit(200, b'{"ok":true,"name":"mika-pc"}')
        else:
            self._emit(404, b'{"error":"not found"}')

    def _refuse(self, status: int, body: bytes, extra: dict[str, str] | None = None) -> None:
        """Answer without consuming the body, so the connection must not be reused afterwards.

        HTTP/1.1 keep-alive would otherwise read the unread body as the next request line and
        answer garbage; closing is cheaper than draining a body we have already rejected.
        """
        self.close_connection = True
        headers = {"Content-Type": "application/json", "Connection": "close"}
        headers.update(extra or {})
        self._emit(status, body, headers)

    def _emit_response(self, response: Response) -> None:
        self._emit(response.status, response.body, response.headers)

    def _emit(self, status: int, body: bytes, headers: dict[str, str] | None = None) -> None:
        self.send_response(status)
        for key, value in (headers or {"Content-Type": "application/json"}).items():
            self.send_header(key, value)
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        if body:
            self.wfile.write(body)

    def log_message(self, fmt: str, *args) -> None:
        # Same shape as http.server's, minus nothing: the path carries no token.
        print(f"mika-pc: {self.address_string()} {fmt % args}", file=sys.stderr)


def serve(endpoint: McpEndpoint, host: str, port: int, token: str | None = None) -> BridgeServer:
    try:
        return BridgeServer((host, port), endpoint, token)
    except OSError as error:
        raise OSError(
            f"cannot listen on {host}:{port}: {error.strerror or error}. "
            "Another program may be using it; pass --port to pick a free one."
        ) from error
