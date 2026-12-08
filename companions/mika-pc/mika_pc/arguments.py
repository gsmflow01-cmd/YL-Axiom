"""Argument validation shared by the PC tools.

Tool arguments come from a model, so every field is checked here once instead of in each tool.
Unknown keys are rejected on purpose: a silently ignored typo (`pth`, `timeout`) turns into a tool
that "did nothing" and a user who cannot tell why.
"""

from __future__ import annotations

from .mcp_http import InvalidParams


def check_keys(args: dict, allowed: set[str]) -> None:
    extra = set(args) - allowed
    if extra:
        raise InvalidParams(f"unexpected arguments: {', '.join(sorted(extra))}")


def string(args: dict, key: str, *, required: bool = False) -> str | None:
    value = args.get(key)
    if value is None:
        if required:
            raise InvalidParams(f"{key} is required")
        return None
    if not isinstance(value, str):
        raise InvalidParams(f"{key} must be a string")
    if not value.strip():
        raise InvalidParams(f"{key} must not be empty")
    return value


def integer(args: dict, key: str, *, default: int, minimum: int, maximum: int) -> int:
    value = args.get(key, default)
    if isinstance(value, bool) or not isinstance(value, int):
        raise InvalidParams(f"{key} must be an integer")
    if not minimum <= value <= maximum:
        raise InvalidParams(f"{key} must be between {minimum} and {maximum}")
    return value


def boolean(args: dict, key: str, default: bool) -> bool:
    value = args.get(key, default)
    if not isinstance(value, bool):
        raise InvalidParams(f"{key} must be a boolean")
    return value
