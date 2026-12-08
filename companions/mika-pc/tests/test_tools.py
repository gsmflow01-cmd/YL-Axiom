"""The registry: where a tool runs, and that a call-before-list still finds the phone's tools."""

import tempfile
import unittest
from pathlib import Path

from mika_pc.safety import Guard
from mika_pc.tools import STATUS_TOOL, Registry
from mika_pc.workspace import Workspace
from mika_pc.workspaces import Workspaces


class FakePhone:
    """Duck-typed PhoneTools: only the four methods the registry uses."""

    def __init__(self, names):
        self.names = list(names)
        self.listed = 0
        self._listed = False

    def definitions(self):
        self.listed += 1
        self._listed = True
        return [{"name": n, "description": "d", "inputSchema": {"type": "object"}} for n in self.names]

    def has(self, name):
        # Like the real PhoneTools: a cold cache knows nothing until definitions() has run.
        return self._listed and name in self.names

    def call(self, name, arguments):
        return {"content": [{"type": "text", "text": f"{name}:{arguments}"}], "isError": False}

    def status(self):
        return {"url": "http://stub/mcp", "connected": True, "tool_count": len(self.names), "last_error": None}


class RegistryTests(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        guard = Guard((Path(self.tmp.name),), ())
        self.workspace = Workspace(guard, Workspaces(guard, Path(self.tmp.name)))
        self.phone = FakePhone(["mika_run_task"])
        self.registry = Registry(self.workspace, self.phone)

    def tearDown(self):
        self.tmp.cleanup()

    def test_local_tools_are_listed_with_the_status_tool(self):
        names = [tool["name"] for tool in self.registry.definitions()]
        self.assertIn("pc_info", names)
        self.assertIn(STATUS_TOOL["name"], names)
        self.assertIn("mika_run_task", names)

    def test_call_before_list_still_finds_a_phone_tool(self):
        # A modern client has no handshake and may call without listing first.
        self.assertTrue(self.registry.has("mika_run_task"))
        self.assertEqual(self.phone.listed, 1)

    def test_an_unknown_name_is_not_claimed(self):
        self.assertFalse(self.registry.has("mika_nope"))

    def test_a_phone_call_is_forwarded_and_its_text_unwrapped(self):
        result = self.registry.call("mika_run_task", {"goal": "x"})
        self.assertIn("mika_run_task", result.text)
        self.assertFalse(result.is_error)

    def test_a_local_name_wins_over_a_phone_collision(self):
        self.phone.names.append("pc_info")
        self.assertEqual(len([t for t in self.registry.definitions() if t["name"] == "pc_info"]), 1)
        self.assertIn("roots", self.registry.call("pc_info", {}).structured)

    def test_no_phone_means_pc_tools_only(self):
        registry = Registry(self.workspace, None)
        names = [tool["name"] for tool in registry.definitions()]
        self.assertNotIn(STATUS_TOOL["name"], names)
        self.assertFalse(registry.has("pc_phone_status"))


if __name__ == "__main__":
    unittest.main()
