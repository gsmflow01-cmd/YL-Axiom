"""Path containment and the command blocklist."""

import tempfile
import unittest
from pathlib import Path

from mika_pc.safety import Guard, SafetyError


class GuardTests(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.root = Path(self.tmp.name).resolve()
        (self.root / "src").mkdir()
        (self.root / "src" / "a.txt").write_text("hello", encoding="utf-8")
        self.outside = tempfile.TemporaryDirectory()
        self.outside_root = Path(self.outside.name).resolve()
        self.guard = Guard((self.root,), ("format c:", "rm -rf /", "shutdown"))

    def tearDown(self):
        self.tmp.cleanup()
        self.outside.cleanup()

    def test_relative_path_resolves_against_workspace_root(self):
        self.assertEqual(self.guard.resolve("src/a.txt"), self.root / "src" / "a.txt")

    def test_none_means_the_workspace_root(self):
        self.assertEqual(self.guard.resolve(None), self.root)

    def test_absolute_path_inside_a_root_is_accepted(self):
        target = self.root / "src" / "a.txt"
        self.assertEqual(self.guard.resolve(str(target)), target)

    def test_parent_escape_is_refused(self):
        with self.assertRaises(SafetyError):
            self.guard.resolve("../secret.txt")

    def test_absolute_path_outside_every_root_is_refused(self):
        with self.assertRaises(SafetyError):
            self.guard.resolve(str(self.outside_root / "secret.txt"))

    def test_must_exist_checks_the_disk(self):
        with self.assertRaises(SafetyError):
            self.guard.resolve("src/missing.txt", must_exist=True)

    def test_drive_relative_path_is_refused(self):
        with self.assertRaises(SafetyError):
            self.guard.resolve("C:temp/file.txt")

    def test_root_of_returns_the_containing_root(self):
        self.assertEqual(self.guard.root_of(self.guard.resolve("src/a.txt")), self.root)

    def test_blocked_command_is_refused(self):
        with self.assertRaises(SafetyError):
            self.guard.check_command("shutdown /s /t 0")

    def test_blocked_command_behind_a_separator_is_refused(self):
        with self.assertRaises(SafetyError):
            self.guard.check_command("echo hi && rm -rf / --no-preserve-root")

    def test_ordinary_command_passes(self):
        self.assertEqual(self.guard.check_command("git status"), "git status")

    def test_empty_command_is_refused(self):
        with self.assertRaises(SafetyError):
            self.guard.check_command("   ")


if __name__ == "__main__":
    unittest.main()
