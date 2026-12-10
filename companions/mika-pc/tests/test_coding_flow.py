"""The coding path, end to end, over the same MCP endpoint the phone uses.

The phone's own leg cannot be unit-tested (it needs a device and an LLM), so this test stands in for
everything on the PC side: the wire contract, the tool names the phone sees, and the exact tool
sequence a coding task uses — list, read, search, write several files, search again, run a command.
It runs against a temporary workspace, so it never touches a real repo.

The same steps are scripted for a real device in ``tools/coding-e2e/``.
"""

import json
import os
import tempfile
import unittest
from pathlib import Path

from mika_pc.mcp_http import McpEndpoint
from mika_pc.safety import Guard
from mika_pc.tools import Registry
from mika_pc.workspace import Workspace
from mika_pc.workspaces import Workspaces

OLD = "cron_validate_periodic_interval"
NEW = "cron_interval_is_valid"

FIXTURE = {
    "README.md": "# fixture\n\nAn ESP32 helper in C.\n",
    "main/cron.c": "void tick(void) {\n  if (%s(period)) { run(); }\n}\n" % OLD,
    "main/cron_utils.h": "bool %s(const char *spec);\n" % OLD,
    "main/cron_utils.c": "#include \"cron_utils.h\"\n\nbool %s(const char *spec) {\n  return spec != 0;\n}\n" % OLD,
    "test/test_runtime.c": "  assert(%s(\"5s\"));\n" % OLD,
}

LIST_COMMAND = "dir /b" if os.name == "nt" else "ls"


class CodingFlowTests(unittest.TestCase):
    """One coding task, step by step, as the phone sends it."""

    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        root = Path(self.tmp.name) / "mika-workspaces"
        (root / "fixture").mkdir(parents=True)
        for relative, text in FIXTURE.items():
            target = root / "fixture" / relative
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_text(text, encoding="utf-8", newline="\n")

        # Output paths are workspace-relative, so the agent can send them straight back in.
        self.prefix = ""
        guard = Guard((root,), ("rm -rf",))
        self.workspaces = Workspaces(guard, root)
        self.registry = Registry(Workspace(guard, self.workspaces), None)
        self.endpoint = McpEndpoint(self.registry, version="0.1.0")
        self._id = 0

    def tearDown(self):
        self.tmp.cleanup()

    # -- transport ---------------------------------------------------------------------------
    def rpc(self, method, params, rid=None):
        self._id += 1
        payload = {"jsonrpc": "2.0", "id": rid or self._id, "method": method, "params": params}
        headers = {"content-type": "application/json", "accept": "application/json, text/event-stream"}
        response = self.endpoint.handle(headers, json.dumps(payload).encode("utf-8"))
        body = json.loads(response.body) if response.body else {}
        return response.status, body

    def call(self, tool, **arguments):
        status, body = self.rpc("tools/call", {"name": tool, "arguments": arguments})
        self.assertEqual(status, 200, body)
        self.assertNotIn("error", body, body)
        result = body["result"]
        self.assertFalse(result["isError"], result["content"][0]["text"])
        return result["structuredContent"]

    # -- the task ----------------------------------------------------------------------------
    def test_the_phone_sees_every_tool_the_task_needs(self):
        status, body = self.rpc("tools/list", {})
        self.assertEqual(status, 200)
        names = {tool["name"] for tool in body["result"]["tools"]}
        for name in (
            "pc_workspace_list", "pc_workspace_open", "pc_list_files",
            "pc_read_file", "pc_search_files", "pc_write_file", "pc_shell_run",
        ):
            self.assertIn(name, names)

    def test_understand_change_and_verify_one_repo(self):
        # 1. Find the workspace (the hint tells the model to start here).
        listing = self.call("pc_workspace_list")
        self.assertIn("fixture", [item["name"] for item in listing["workspaces"]])

        # 2. Open it, then use workspace-relative paths for everything else.
        opened = self.call("pc_workspace_open", name="fixture")
        self.assertTrue(opened["current"])

        # 3. Understand the project: list, then read the readme.
        files = self.call("pc_list_files", path=".", max_entries=60)
        paths = {entry["path"] for entry in files["entries"]}
        self.assertIn(self.prefix + "main/cron.c", paths)
        readme = self.call("pc_read_file", path="README.md", limit=20)
        self.assertIn("ESP32", readme["text"])
        self.assertLessEqual(readme["lines"], 20)

        # 4. Search for the name, then change every file the search returned.
        found = self.call("pc_search_files", query=OLD)
        changed = sorted({match["path"] for match in found["matches"]})
        expected = [self.prefix + name for name in (
            "main/cron.c", "main/cron_utils.c", "main/cron_utils.h", "test/test_runtime.c",
        )]
        self.assertEqual(changed, expected)

        # The task says to write the path the search returned, so that is what a real run sends.
        for relative in changed:
            text = self.call("pc_read_file", path=relative)["text"]
            self.call("pc_write_file", path=relative, content=text.replace(OLD, NEW))

        # 5. Search again: the old name is gone, the new name is in all four files.
        self.assertEqual(self.call("pc_search_files", query=OLD)["matches"], [])
        renamed = sorted({m["path"] for m in self.call("pc_search_files", query=NEW)["matches"]})
        self.assertEqual(renamed, changed)

        # 6. Verify with a shell command inside the workspace.
        result = self.call("pc_shell_run", command=LIST_COMMAND)
        self.assertEqual(result["exit_code"], 0, result["stderr"])
        self.assertIn("main", result["stdout"])

    def test_new_files_and_folders_are_written_inside_the_workspace(self):
        self.call("pc_workspace_open", name="fixture")
        written = self.call("pc_write_file", path="docs/notes.md", content="notes\n")
        self.assertEqual(written["path"], self.prefix + "docs/notes.md")
        base = Path(self.tmp.name) / "mika-workspaces" / "fixture"
        self.assertTrue((base / "docs" / "notes.md").is_file())

    def test_a_path_outside_the_workspace_is_refused(self):
        self.call("pc_workspace_open", name="fixture")
        with self.assertRaises(AssertionError):
            self.call("pc_read_file", path="../../etc/passwd")

    def test_an_unknown_tool_name_is_a_protocol_error(self):
        # The phone invented a shortened name once; the answer must stay a clear error.
        status, body = self.rpc("tools/call", {"name": "pc_nope", "arguments": {}})
        self.assertEqual(status, 200)
        self.assertEqual(body["error"]["code"], -32602)


if __name__ == "__main__":
    unittest.main()
