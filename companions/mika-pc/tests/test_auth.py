"""The bearer check on a non-loopback listener: a paired phone must present the token."""

import http.client
import json
import threading
import unittest

from mika_pc.mcp_http import Response
from mika_pc.server import serve

TOKEN = "phone-access-token"


class _Echo:
    """Minimal endpoint: proves a request reached the MCP handler."""

    def handle(self, headers, body):
        return Response(
            status=200,
            body=json.dumps({"ok": True, "has_auth": "authorization" in headers}).encode(),
            headers={"Content-Type": "application/json"},
        )


class AuthTests(unittest.TestCase):
    def setUp(self):
        self.server = serve(_Echo(), "127.0.0.1", 0, TOKEN)
        self.port = self.server.server_address[1]
        self.thread = threading.Thread(target=self.server.serve_forever, daemon=True)
        self.thread.start()

    def tearDown(self):
        self.server.shutdown()
        self.server.server_close()
        self.thread.join(timeout=5)

    def _post(self, headers=None, body=b"{}"):
        conn = http.client.HTTPConnection("127.0.0.1", self.port, timeout=5)
        try:
            conn.request("POST", "/mcp", body=body, headers=headers or {})
            response = conn.getresponse()
            return response.status, response.read()
        finally:
            conn.close()

    def test_a_request_without_a_token_is_refused(self):
        status, _ = self._post()
        self.assertEqual(status, 401)

    def test_a_wrong_token_is_refused(self):
        status, _ = self._post({"Authorization": "Bearer nope"})
        self.assertEqual(status, 401)

    def test_a_non_bearer_scheme_is_refused(self):
        status, _ = self._post({"Authorization": f"Basic {TOKEN}"})
        self.assertEqual(status, 401)

    def test_the_right_token_reaches_the_handler(self):
        status, body = self._post({"Authorization": f"Bearer {TOKEN}"})
        self.assertEqual(status, 200)
        self.assertTrue(json.loads(body)["ok"])

    def test_health_stays_open_and_carries_no_data(self):
        conn = http.client.HTTPConnection("127.0.0.1", self.port, timeout=5)
        try:
            conn.request("GET", "/health")
            response = conn.getresponse()
            self.assertEqual(response.status, 200)
            self.assertEqual(json.loads(response.read())["name"], "mika-pc")
        finally:
            conn.close()

    def test_a_loopback_server_needs_no_token(self):
        other = serve(_Echo(), "127.0.0.1", 0)
        port = other.server_address[1]
        thread = threading.Thread(target=other.serve_forever, daemon=True)
        thread.start()
        try:
            conn = http.client.HTTPConnection("127.0.0.1", port, timeout=5)
            try:
                conn.request("POST", "/mcp", body=b"{}")
                self.assertEqual(conn.getresponse().status, 200)
            finally:
                conn.close()
        finally:
            other.shutdown()
            other.server_close()
            thread.join(timeout=5)


if __name__ == "__main__":
    unittest.main()
