"""The MCP wire contract, without opening a port."""

import json
import unittest

from mika_pc.mcp_http import (
    HEADER_MISMATCH,
    INVALID_PARAMS,
    INVALID_REQUEST,
    META_CAPABILITIES,
    META_SERVER,
    META_VERSION,
    MODERN,
    UNSUPPORTED_VERSION,
    InvalidParams,
    McpEndpoint,
    ToolResult,
)


class FakeRegistry:
    def __init__(self):
        self.calls = []

    def definitions(self):
        return [{"name": "pc_info", "description": "d", "inputSchema": {"type": "object"}}]

    def has(self, name):
        return name == "pc_info"

    def call(self, name, args):
        self.calls.append((name, args))
        return ToolResult(text="ok", structured={"ok": True})


def _headers(**extra):
    base = {"content-type": "application/json", "accept": "application/json, text/event-stream"}
    base.update(extra)
    return base


class EndpointTests(unittest.TestCase):
    def setUp(self):
        self.registry = FakeRegistry()
        self.endpoint = McpEndpoint(self.registry, version="0.1.0")

    def post(self, payload, headers=None):
        response = self.endpoint.handle(headers or _headers(), json.dumps(payload).encode("utf-8"))
        body = json.loads(response.body) if response.body else None
        return response, body

    def modern(self, method, params, rid=1, version=MODERN, **header_extra):
        payload = {
            "jsonrpc": "2.0",
            "id": rid,
            "method": method,
            "params": {**params, "_meta": {META_VERSION: version, META_CAPABILITIES: {}}},
        }
        headers = _headers(**{"mcp-protocol-version": version, "mcp-method": method, **header_extra})
        return self.post(payload, headers)

    # -- transport -------------------------------------------------------------------------
    def test_origin_header_is_refused(self):
        response, body = self.post({"jsonrpc": "2.0", "id": 1, "method": "ping"}, _headers(origin="http://x"))
        self.assertEqual(response.status, 403)
        self.assertEqual(body["error"]["code"], INVALID_REQUEST)

    def test_wrong_content_type_is_refused(self):
        response, _ = self.post({"jsonrpc": "2.0", "id": 1, "method": "ping"},
                                {"content-type": "text/plain", "accept": "application/json"})
        self.assertEqual(response.status, 415)

    def test_batches_are_refused(self):
        response, body = self.post([{"jsonrpc": "2.0", "id": 1, "method": "ping"}])
        self.assertEqual(response.status, 400)
        self.assertEqual(body["error"]["code"], -32600)

    def test_notification_gets_202(self):
        response, body = self.post({"jsonrpc": "2.0", "method": "notifications/initialized"})
        self.assertEqual(response.status, 202)
        self.assertIsNone(body)

    # -- legacy ----------------------------------------------------------------------------
    def test_legacy_initialize_echoes_the_offered_version(self):
        _, body = self.post({"jsonrpc": "2.0", "id": 1, "method": "initialize",
                             "params": {"protocolVersion": "2025-06-18", "capabilities": {},
                                        "clientInfo": {"name": "test", "version": "1"}}})
        self.assertEqual(body["result"]["protocolVersion"], "2025-06-18")
        self.assertEqual(body["result"]["serverInfo"]["name"], "mika-pc")

    def test_legacy_tools_list(self):
        response, body = self.post({"jsonrpc": "2.0", "id": 2, "method": "tools/list"})
        self.assertEqual(response.status, 200)
        self.assertEqual(body["result"]["tools"][0]["name"], "pc_info")

    def test_legacy_unknown_tool_is_http_200_with_jsonrpc_error(self):
        response, body = self.post({"jsonrpc": "2.0", "id": 3, "method": "tools/call",
                                    "params": {"name": "nope", "arguments": {}}})
        self.assertEqual(response.status, 200)
        self.assertEqual(body["error"]["code"], INVALID_PARAMS)

    def test_legacy_tools_call_result_shape(self):
        _, body = self.post({"jsonrpc": "2.0", "id": 4, "method": "tools/call",
                             "params": {"name": "pc_info", "arguments": {}}})
        result = body["result"]
        self.assertEqual(result["content"][0]["text"], "ok")
        self.assertFalse(result["isError"])
        self.assertEqual(result["structuredContent"], {"ok": True})

    # -- modern ----------------------------------------------------------------------------
    def test_modern_tools_list_carries_cache_hints_and_server_info(self):
        response, body = self.modern("tools/list", {})
        self.assertEqual(response.status, 200)
        result = body["result"]
        self.assertEqual(result["resultType"], "complete")
        self.assertEqual(result["ttlMs"], 300_000)
        self.assertEqual(result["cacheScope"], "private")
        self.assertEqual(result["_meta"][META_SERVER]["version"], "0.1.0")

    def test_modern_requires_the_version_header(self):
        payload = {"jsonrpc": "2.0", "id": 1, "method": "tools/list",
                   "params": {"_meta": {META_VERSION: MODERN, META_CAPABILITIES: {}}}}
        response, body = self.post(payload, _headers(**{"mcp-method": "tools/list"}))
        self.assertEqual(response.status, 400)
        self.assertEqual(body["error"]["code"], HEADER_MISMATCH)

    def test_modern_rejects_a_header_body_version_mismatch(self):
        payload = {"jsonrpc": "2.0", "id": 1, "method": "ping",
                   "params": {"_meta": {META_VERSION: MODERN, META_CAPABILITIES: {}}}}
        response, body = self.post(payload, _headers(**{"mcp-protocol-version": "2025-06-18", "mcp-method": "ping"}))
        self.assertEqual(response.status, 400)
        self.assertEqual(body["error"]["code"], HEADER_MISMATCH)

    def test_modern_unknown_version_lists_supported_versions(self):
        response, body = self.modern("ping", {}, version="1999-01-01")
        self.assertEqual(response.status, 400)
        self.assertEqual(body["error"]["code"], UNSUPPORTED_VERSION)
        self.assertIn(MODERN, body["error"]["data"]["supported"])

    def test_modern_requires_client_capabilities(self):
        payload = {"jsonrpc": "2.0", "id": 1, "method": "ping", "params": {"_meta": {META_VERSION: MODERN}}}
        response, body = self.post(payload, _headers(**{"mcp-protocol-version": MODERN, "mcp-method": "ping"}))
        self.assertEqual(response.status, 400)
        self.assertEqual(body["error"]["code"], INVALID_PARAMS)

    def test_modern_tools_call_needs_a_matching_name_header(self):
        response, body = self.modern("tools/call", {"name": "pc_info", "arguments": {}})
        self.assertEqual(response.status, 400)
        self.assertEqual(body["error"]["code"], HEADER_MISMATCH)

    def test_modern_tools_call_round_trip(self):
        response, body = self.modern("tools/call", {"name": "pc_info", "arguments": {}},
                                     **{"mcp-name": "pc_info"})
        self.assertEqual(response.status, 200)
        self.assertEqual(body["result"]["content"][0]["text"], "ok")
        self.assertEqual(self.registry.calls, [("pc_info", {})])

    def test_modern_unknown_method_is_404(self):
        response, body = self.modern("resources/list", {})
        self.assertEqual(response.status, 404)
        self.assertEqual(body["error"]["code"], -32601)

    def test_modern_missing_arguments_default_to_empty_object(self):
        _, body = self.modern("tools/call", {"name": "pc_info"}, **{"mcp-name": "pc_info"})
        self.assertEqual(body["result"]["structuredContent"], {"ok": True})

    def test_modern_invalid_arguments_are_protocol_errors(self):
        payload = {
            "jsonrpc": "2.0",
            "id": 1,
            "method": "tools/call",
            "params": {"name": "pc_info", "arguments": [], "_meta": {META_VERSION: MODERN, META_CAPABILITIES: {}}},
        }
        response, body = self.post(payload, _headers(**{"mcp-protocol-version": MODERN,
                                                       "mcp-method": "tools/call", "mcp-name": "pc_info"}))
        self.assertEqual(response.status, 400)
        self.assertEqual(body["error"]["code"], INVALID_PARAMS)

    def test_a_client_response_is_accepted_silently(self):
        # We never send server->client requests, so this cannot be answered; the phone accepts it.
        response, body = self.post({"jsonrpc": "2.0", "id": 9, "result": {}})
        self.assertEqual(response.status, 202)
        self.assertIsNone(body)

    def test_legacy_header_claiming_modern_without_meta_is_refused(self):
        payload = {"jsonrpc": "2.0", "id": 1, "method": "tools/list", "params": {}}
        response, body = self.post(payload, _headers(**{"mcp-protocol-version": MODERN}))
        self.assertEqual(response.status, 400)
        self.assertEqual(body["error"]["code"], INVALID_PARAMS)
        self.assertIn(META_VERSION, body["error"]["message"])

    def test_params_that_are_not_an_object_are_http_400(self):
        payload = {"jsonrpc": "2.0", "id": 1, "method": "tools/list", "params": [1, 2]}
        response, body = self.post(payload)
        self.assertEqual(response.status, 400)
        self.assertEqual(body["error"]["code"], INVALID_PARAMS)


class RegistryFailureTests(unittest.TestCase):
    def test_a_raising_registry_becomes_an_error_result(self):
        class Broken(FakeRegistry):
            def call(self, name, args):
                raise RuntimeError("disk on fire")

        endpoint = McpEndpoint(Broken())
        payload = {"jsonrpc": "2.0", "id": 1, "method": "tools/call",
                   "params": {"name": "pc_info", "arguments": {},
                              "_meta": {META_VERSION: MODERN, META_CAPABILITIES: {}}}}
        response = endpoint.handle(_headers(**{"mcp-protocol-version": MODERN,
                                               "mcp-method": "tools/call", "mcp-name": "pc_info"}),
                                   json.dumps(payload).encode())
        result = json.loads(response.body)["result"]
        self.assertTrue(result["isError"])
        self.assertIn("disk on fire", result["content"][0]["text"])

    def test_invalid_params_from_a_tool_stay_protocol_errors(self):
        class Picky(FakeRegistry):
            def call(self, name, args):
                raise InvalidParams("bad arguments")

        endpoint = McpEndpoint(Picky())
        payload = {"jsonrpc": "2.0", "id": 1, "method": "tools/call",
                   "params": {"name": "pc_info", "arguments": {},
                              "_meta": {META_VERSION: MODERN, META_CAPABILITIES: {}}}}
        response = endpoint.handle(_headers(**{"mcp-protocol-version": MODERN,
                                               "mcp-method": "tools/call", "mcp-name": "pc_info"}),
                                   json.dumps(payload).encode())
        self.assertEqual(response.status, 400)
        self.assertEqual(json.loads(response.body)["error"]["code"], INVALID_PARAMS)


if __name__ == "__main__":
    unittest.main()
