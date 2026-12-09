"""The workspace registry and the per-workspace form of every PC tool."""

import tempfile
import unittest
from pathlib import Path

from mika_pc.mcp_http import InvalidParams
from mika_pc.safety import Guard, SafetyError
from mika_pc.workspace import Workspace
from mika_pc.workspaces import Workspaces


class WorkspaceRegistryTests(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.root = Path(self.tmp.name).resolve()
        (self.root / "existing").mkdir()
        (self.root / "existing" / "app.py").write_text("one\ntwo\n", encoding="utf-8", newline="\n")
        (self.root / ".hidden").mkdir()
        (self.root / "loose.txt").write_text("root file\n", encoding="utf-8", newline="\n")
        self.guard = Guard((self.root,), ("format c:",))
        self.spaces = Workspaces(self.guard, self.root)
        self.tools = Workspace(self.guard, self.spaces)

    def tearDown(self):
        self.tmp.cleanup()

    def test_list_shows_folders_only(self):
        listing = self.tools.call("pc_workspace_list", {})
        names = [item["name"] for item in listing["workspaces"]]
        self.assertEqual(names, ["existing"])
        self.assertEqual(listing["root"], self.root.as_posix())
        self.assertIsNone(listing["current"])

    def test_create_adds_a_listed_workspace(self):
        created = self.tools.call("pc_workspace_create", {"name": "new-app"})
        self.assertTrue(created["created"])
        self.assertTrue((self.root / "new-app").is_dir())
        listing = self.tools.call("pc_workspace_list", {})
        self.assertIn("new-app", [item["name"] for item in listing["workspaces"]])

    def test_create_twice_is_refused(self):
        self.tools.call("pc_workspace_create", {"name": "new-app"})
        with self.assertRaises(SafetyError):
            self.tools.call("pc_workspace_create", {"name": "new-app"})

    def test_names_with_separators_or_dots_are_refused(self):
        for name in ("../escape", "a/b", ".hidden", "..", "", "a b", "x" * 80):
            # An empty name is caught by the argument checker, the rest by the name rule.
            with self.subTest(name=name), self.assertRaises((SafetyError, InvalidParams)):
                self.tools.call("pc_workspace_create", {"name": name})

    def test_open_switches_the_default_and_is_reported(self):
        self.tools.call("pc_workspace_open", {"name": "existing"})
        listing = self.tools.call("pc_workspace_list", {})
        self.assertEqual(listing["current"], "existing")
        info = self.tools.call("pc_info", {})
        self.assertEqual(info["workspace"], "existing")
        # A relative path now resolves inside the opened workspace.
        read = self.tools.call("pc_read_file", {"path": "app.py"})
        self.assertEqual(read["text"], "one\ntwo\n")

    def test_open_an_unknown_workspace_is_refused(self):
        with self.assertRaises(SafetyError):
            self.tools.call("pc_workspace_open", {"name": "missing"})

    def test_tools_take_an_explicit_workspace_without_opening_it(self):
        written = self.tools.call("pc_write_file", {"workspace": "existing", "path": "notes.md", "content": "hi\n"})
        self.assertEqual(written["path"], "existing/notes.md")
        self.assertTrue((self.root / "existing" / "notes.md").is_file())
        self.assertIsNone(self.spaces.current_name)

    def test_default_without_an_open_workspace_is_the_root(self):
        self.tools.call("pc_write_file", {"path": "top.txt", "content": "x"})
        self.assertTrue((self.root / "top.txt").is_file())

    def test_shell_runs_inside_the_named_workspace(self):
        sentinel = "sentinel.txt"
        result = self.tools.call(
            "pc_shell_run",
            {"workspace": "existing", "command": f"python -c \"open('{sentinel}','w').write('ok')\""},
        )
        if result["exit_code"] != 0:
            self.skipTest(f"python not runnable here: {result['stderr'][:120]}")
        self.assertTrue((self.root / "existing" / sentinel).is_file())

    def test_a_workspace_cannot_escape_the_root(self):
        with self.assertRaises(SafetyError):
            self.tools.call("pc_read_file", {"workspace": "..", "path": "anything"})
        outside = Path(tempfile.gettempdir()).resolve() / "mika-pc-outside.txt"
        with self.assertRaises(SafetyError):
            self.tools.call("pc_read_file", {"workspace": "existing", "path": str(outside)})

    def test_workspace_argument_is_validated(self):
        with self.assertRaises(Exception):
            self.tools.call("pc_read_file", {"path": "x", "workspace": 5})

    def test_surrounding_spaces_in_a_name_are_trimmed(self):
        created = self.tools.call("pc_workspace_create", {"name": "  padded  "})
        self.assertEqual(created["name"], "padded")


if __name__ == "__main__":
    unittest.main()
