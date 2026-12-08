"""The PC tools, exercised against a real temporary directory."""

import tempfile
import unittest
from pathlib import Path

from mika_pc.safety import Guard, SafetyError
from mika_pc.workspace import Workspace
from mika_pc.workspaces import Workspaces


class WorkspaceTests(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.root = Path(self.tmp.name).resolve()
        (self.root / "src").mkdir()
        (self.root / "src" / "app.py").write_text("first\nneedle here\nlast\n", encoding="utf-8", newline="\n")
        guard = Guard((self.root,), ("format c:", "shutdown"))
        self.spaces = Workspaces(guard, self.root)
        self.workspace = Workspace(guard, self.spaces)

    def tearDown(self):
        self.tmp.cleanup()

    def test_write_then_read_round_trip(self):
        result = self.workspace.call("pc_write_file", {"path": "notes/说明.txt", "content": "第一行\nsecond\n"})
        self.assertEqual(result["path"], "notes/说明.txt")
        read = self.workspace.call("pc_read_file", {"path": "notes/说明.txt"})
        self.assertEqual(read["text"], "第一行\nsecond\n")
        self.assertEqual(read["total_lines"], 2)

    def test_read_window(self):
        read = self.workspace.call("pc_read_file", {"path": "src/app.py", "offset": 2, "limit": 1})
        self.assertEqual(read["text"], "needle here\n")
        self.assertEqual(read["lines"], 1)

    def test_read_refuses_binary(self):
        (self.root / "blob.bin").write_bytes(b"\x00\x01\x02")
        with self.assertRaises(SafetyError):
            self.workspace.call("pc_read_file", {"path": "blob.bin"})

    def test_missing_file_is_an_error(self):
        with self.assertRaises(SafetyError):
            self.workspace.call("pc_read_file", {"path": "nope.txt"})

    def test_write_outside_the_root_is_refused(self):
        with self.assertRaises(SafetyError):
            self.workspace.call("pc_write_file", {"path": "../escape.txt", "content": "x"})

    def test_write_without_create_dirs_needs_the_parent(self):
        with self.assertRaises(SafetyError):
            self.workspace.call(
                "pc_write_file", {"path": "missing/file.txt", "content": "x", "create_dirs": False}
            )

    def test_list_files_is_recursive(self):
        result = self.workspace.call("pc_list_files", {"path": "."})
        paths = [entry["path"] for entry in result["entries"]]
        self.assertIn("src", paths)
        self.assertIn("src/app.py", paths)

    def test_search_reports_line_numbers(self):
        result = self.workspace.call("pc_search_files", {"query": "needle"})
        self.assertEqual(len(result["matches"]), 1)
        self.assertEqual(result["matches"][0]["line"], 2)
        self.assertEqual(result["matches"][0]["path"], "src/app.py")

    def test_search_is_case_insensitive_by_default(self):
        (self.root / "upper.txt").write_text("NEEDLE\n", encoding="utf-8")
        self.assertEqual(len(self.workspace.call("pc_search_files", {"query": "needle"})["matches"]), 2)
        sensitive = self.workspace.call("pc_search_files", {"query": "needle", "case_sensitive": True})
        self.assertEqual(len(sensitive["matches"]), 1)

    def test_shell_run_reports_output_and_exit_code(self):
        result = self.workspace.call("pc_shell_run", {"command": "echo hi"})
        self.assertEqual(result["exit_code"], 0)
        self.assertIn("hi", result["stdout"])
        self.assertEqual(result["cwd"], ".")

    def test_shell_run_refuses_blocked_commands(self):
        with self.assertRaises(SafetyError):
            self.workspace.call("pc_shell_run", {"command": "shutdown /s"})

    def test_unknown_arguments_are_rejected(self):
        with self.assertRaises(Exception):
            self.workspace.call("pc_info", {"surprise": True})

    def test_info_lists_roots(self):
        info = self.workspace.call("pc_info", {})
        self.assertEqual(info["roots"], [self.root.as_posix()])


if __name__ == "__main__":
    unittest.main()
