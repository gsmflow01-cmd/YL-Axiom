"""Configuration precedence and the token rule."""

import io
import json
import os
import tempfile
import unittest
from contextlib import redirect_stderr
from pathlib import Path
from unittest import mock

from mika_pc.config import ConfigError, DEFAULT_PORT, load


class ConfigTests(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.previous = os.getcwd()
        os.chdir(self.tmp.name)

    def tearDown(self):
        os.chdir(self.previous)
        self.tmp.cleanup()

    def _write(self, name: str, payload: dict) -> Path:
        path = Path(self.tmp.name) / name
        path.write_text(json.dumps(payload), encoding="utf-8")
        return path

    def test_pc_only_defaults(self):
        config = load(phone=False)
        self.assertEqual(config.port, DEFAULT_PORT)
        self.assertEqual(config.host, "127.0.0.1")
        self.assertIsNone(config.phone_url)
        self.assertEqual(config.allowed_directories, (Path(self.tmp.name).resolve(),))

    def test_phone_needs_a_token(self):
        with mock.patch.dict(os.environ, {}, clear=False):
            os.environ.pop("MIKA_TOKEN", None)
            with self.assertRaises(ConfigError) as raised:
                load()
        self.assertIn("token", str(raised.exception))

    def test_token_comes_from_the_environment(self):
        with mock.patch.dict(os.environ, {"MIKA_TOKEN": "tok"}):
            config = load()
        self.assertEqual(config.phone_token, "tok")

    def test_token_comes_from_the_file_and_is_stripped(self):
        token_file = Path(self.tmp.name) / "token"
        token_file.write_text("secret\n", encoding="utf-8")
        config = load(token_file=str(token_file))
        self.assertEqual(config.phone_token, "secret")

    def test_a_token_in_the_config_file_is_ignored(self):
        config_file = self._write("config.json", {"token": "leaked"})
        stderr = io.StringIO()
        with redirect_stderr(stderr):
            config = load(config_file=str(config_file), phone=False)
        self.assertIn("ignoring a token", stderr.getvalue())
        self.assertIsNone(config.phone_token)

    def test_non_loopback_host_is_refused(self):
        with self.assertRaises(ConfigError):
            load(host="0.0.0.0", phone=False)

    def test_missing_allowed_directory_is_refused(self):
        with self.assertRaises(ConfigError):
            load(allow_dirs=("does-not-exist",), phone=False)

    def test_port_must_be_in_range(self):
        with self.assertRaises(ConfigError):
            load(port=0, phone=False)

    def test_config_file_supplies_port_and_roots(self):
        (Path(self.tmp.name) / "work").mkdir()
        config_file = self._write("config.json", {"port": 9100, "allowed_directories": ["work"]})
        config = load(config_file=str(config_file), phone=False)
        self.assertEqual(config.port, 9100)
        self.assertEqual(config.allowed_directories, ((Path(self.tmp.name) / "work").resolve(),))

    def test_command_line_port_wins(self):
        config_file = self._write("config.json", {"port": 9100})
        config = load(config_file=str(config_file), port=9200, phone=False)
        self.assertEqual(config.port, 9200)

    def test_a_non_integer_port_in_the_config_is_a_config_error(self):
        config_file = self._write("config.json", {"port": "eight thousand"})
        with self.assertRaises(ConfigError) as raised:
            load(config_file=str(config_file), phone=False)
        self.assertIn("port must be an integer", str(raised.exception))

    def test_blocked_commands_must_be_a_string_list(self):
        config_file = self._write("config.json", {"blocked_commands": [1, 2]})
        with self.assertRaises(ConfigError):
            load(config_file=str(config_file), phone=False)


if __name__ == "__main__":
    unittest.main()
