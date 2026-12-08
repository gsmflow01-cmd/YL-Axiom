"""The phone client, against a stub that speaks the phone's documented contract."""

import json
import threading
import unittest
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

from mika_pc.mcp_http import META_CAPABILITIES, META_VERSION, MODERN
from mika_pc.phone import PhoneError, PhoneTools


class _Stub(BaseHTTPRequestHandler):
    requests: list[tuple[dict, dict]] = []
    fail_with: dict | None = None

    def do_POST(self):  # noqa: N802 - http.server naming
        length = int(self.headers.get("Content-Length") or 0)
        payload = json.loads(self.rfile.read(length))
        type(self).requests.append(({k.lower(): v for k, v in dict(self.headers).items()}, payload))
        if type(self).fail_with is not None:
            result = {"jsonrpc": "2.0", "id": payload.get("id"), "error": type(self).fail_with}
        elif payload["method"] == "tools/list":
            result = {
                "jsonrpc": "2.0",
                "id": payload.get("id"),
                "result": {"tools": [{"name": "mika_run_task", "description": "d",
                                      "inputSchema": {"type": "object"}}]},
            }
        else:
            result = {
                "jsonrpc": "2.0",
                "id": payload.get("id"),
                "result": {"content": [{"type": "text", "text": "started"}], "isError": False},
            }
        body = json.dumps(result).encode()
        self.send_response(200)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def log_message(self, *args):
        pass


class PhoneTests(unittest.TestCase):
    def setUp(self):
        _Stub.requests = []
        _Stub.fail_with = None
        self.server = ThreadingHTTPServer(("127.0.0.1", 0), _Stub)
        self.thread = threading.Thread(target=self.server.serve_forever, daemon=True)
        self.thread.start()
        self.url = f"http://127.0.0.1:{self.server.server_address[1]}/mcp"
        self.phone = PhoneTools(self.url, "tok", timeout=5)

    def tearDown(self):
        self.server.shutdown()
        self.server.server_close()
        self.thread.join(timeout=5)

    def test_definitions_send_the_modern_contract(self):
        tools = self.phone.definitions()
        self.assertEqual([tool["name"] for tool in tools], ["mika_run_task"])
        headers, payload = _Stub.requests[-1]
        self.assertEqual(headers["authorization"], "Bearer tok")
        self.assertEqual(headers["mcp-protocol-version"], MODERN)
        self.assertEqual(headers["mcp-method"], "tools/list")
        meta = payload["params"]["_meta"]
        self.assertEqual(meta[META_VERSION], MODERN)
        self.assertEqual(meta[META_CAPABILITIES], {})

    def test_call_forwards_name_arguments_and_name_header(self):
        self.phone.definitions()
        result = self.phone.call("mika_run_task", {"goal": "open settings"})
        self.assertEqual(result["content"][0]["text"], "started")
        headers, payload = _Stub.requests[-1]
        self.assertEqual(headers["mcp-name"], "mika_run_task")
        self.assertEqual(payload["params"]["arguments"], {"goal": "open settings"})

    def test_unknown_tool_is_refused_after_a_refresh(self):
        self.phone.definitions()
        with self.assertRaises(PhoneError):
            self.phone.call("mika_nope", {})

    def test_an_error_body_becomes_a_phone_error(self):
        _Stub.fail_with = {"code": -32601, "message": "Method not found"}
        with self.assertRaises(PhoneError) as raised:
            self.phone.refresh()
        self.assertIn("Method not found", str(raised.exception))

    def test_status_reports_the_call_failure_without_raising(self):
        self.phone.url = "http://127.0.0.1:1/mcp"
        report = self.phone.status()
        self.assertFalse(report["connected"])
        self.assertTrue(report["last_error"])


if __name__ == "__main__":
    unittest.main()
