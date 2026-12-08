"""The single enforcement point for what mika-pc may touch on this computer.

Every PC tool goes through a :class:`Guard` before it opens a file or spawns a shell. There is
exactly one of these in the process (see ``__main__``); tools receive it, they never build their
own. Keeping it in one class is what lets a reviewer answer "what can this reach?" by reading one
file.

Two separate checks, and they are not equivalent:

* :meth:`Guard.resolve` is a real boundary. Paths are resolved (symlinks included) and must sit
  inside a configured allowed directory.
* :meth:`Guard.check_command` is a floor. A shell command can do anything the user can, so the
  blocklist only stops accidental catastrophes (formatting a disk, wiping a root). Do not describe
  it as sandboxing; README.md says the same.
"""

from __future__ import annotations

import os
import re
from pathlib import Path

WINDOWS_DRIVE = re.compile(r"^[a-zA-Z]:")


class SafetyError(Exception):
    """A path or command was refused. The message is safe to show to the calling agent."""


def _is_within(path: Path, root: Path) -> bool:
    try:
        path.relative_to(root)
        return True
    except ValueError:
        return False


class Guard:
    def __init__(self, allowed_directories: tuple[Path, ...], blocked_commands: tuple[str, ...]):
        if not allowed_directories:
            raise SafetyError("no allowed directories configured")
        self.allowed_directories = tuple(Path(d).resolve() for d in allowed_directories)
        self.blocked_commands = tuple(b.strip().lower() for b in blocked_commands if b.strip())

    # -- paths -------------------------------------------------------------------------------
    def resolve(self, value: str | os.PathLike[str] | None, *, must_exist: bool = False) -> Path:
        """Resolve ``value`` inside the allowed directories.

        Relative paths resolve against the first allowed directory, which is the workspace root.
        Absolute paths are accepted only when they are already inside an allowed directory.
        """
        raw = "" if value is None else str(value).strip()
        if raw == "":
            raw = "."
        candidate = Path(raw).expanduser()
        if not candidate.is_absolute():
            # A drive-relative "C:foo" is absolute in intent but not in pathlib; refuse it rather
            # than guessing which directory it meant.
            if WINDOWS_DRIVE.match(raw):
                raise SafetyError(f"ambiguous drive-relative path: {raw}")
            candidate = self.allowed_directories[0] / candidate
        try:
            resolved = candidate.resolve()
        except OSError as e:
            raise SafetyError(f"cannot resolve {raw}: {e.strerror or e}") from e
        if not any(_is_within(resolved, root) for root in self.allowed_directories):
            raise SafetyError(f"path outside the allowed directories: {raw}")
        if must_exist and not resolved.exists():
            raise SafetyError(f"no such file or directory: {raw}")
        return resolved

    def root_of(self, path: Path) -> Path:
        """The allowed directory that contains an already-resolved path."""
        for root in self.allowed_directories:
            if _is_within(path, root):
                return root
        raise SafetyError(f"path outside the allowed directories: {path}")

    # -- commands ----------------------------------------------------------------------------
    def check_command(self, command: str) -> str:
        if not isinstance(command, str) or not command.strip():
            raise SafetyError("command must be a non-empty string")
        normalized = " ".join(command.lower().split())
        segments = re.split(r"&&|\|\||;|\|", normalized)
        for needle in self.blocked_commands:
            for segment in segments:
                if needle in segment:
                    raise SafetyError(f"refused: command matches blocked pattern {needle!r}")
        return command
