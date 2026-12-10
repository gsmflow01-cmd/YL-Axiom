"""Drive the phone through one coding task with adb, then leave the result for check_repo.py.

This is the repeatable form of the 2026-12-11 run, updated for the Chat / Code sidebar: open the
sidebar, tap **Code**, tap the plus on the workspace row (its name is the accessibility label,
"New chat in <workspace>"), type the task, send it, wait, take a screenshot.

It is a helper, not a proof: a tap can land on the wrong window (the test phone uses freeform
windows), so always read the screenshots. The PC half is proven by
``companions/mika-pc/tests/test_coding_flow.py`` and ``tools/coding-e2e/check_repo.py``.

Example:
  py -3 ./tools/coding-e2e/phone_task.py --workspace zclaw --task-file /tmp/task.txt --wait 480
  py -3 ./tools/coding-e2e/check_repo.py --repo E:/ylstack-space/mika-workspaces/zclaw \\
      --old cron_validate_periodic_interval --new cron_interval_is_valid --files 5

Text and accessibility-label taps come from `uiautomator dump`, so label changes do not move a tap.
The chat input box and the send button stay coordinates; move them with --tap name=x,y.
"""

from __future__ import annotations

import argparse
import re
import subprocess
import sys
import time
from pathlib import Path

PACKAGE = "com.wangzan101.mika.forkdev"
ACTIVITY = f"{PACKAGE}/com.wangzan101.mika.ui.MainActivity"

# Only the two free taps stay coordinates. The rest is found by text or accessibility label.
TAPS = {
    "input": (508, 2400),  # chat input box
    "send": (1113, 1636),  # send button
}

# Characters the device shell or `input text` mangles. The task is plain English on purpose.
FORBIDDEN = set("()&|<>%`'\"$\\")

NODE = re.compile(r"<node [^>]*?/?>")
BOUNDS = re.compile(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"')


def adb(serial: str | None, *args: str, check: bool = True) -> subprocess.CompletedProcess:
    command = ["adb", *(["-s", serial] if serial else []), *args]
    done = subprocess.run(command, capture_output=True, text=True, encoding="utf-8", errors="replace")
    if check and done.returncode != 0:
        raise SystemExit(f"{' '.join(command)} failed: {done.stderr.strip()}")
    return done


def tap(serial: str | None, point: tuple[int, int], wait: float) -> None:
    adb(serial, "shell", "input", "tap", str(point[0]), str(point[1]))
    time.sleep(wait)


def swipe(serial: str | None, start: tuple[int, int], end: tuple[int, int], wait: float) -> None:
    adb(serial, "shell", "input", "swipe", str(start[0]), str(start[1]), str(end[0]), str(end[1]), "300")
    time.sleep(wait)


def nodes(serial: str | None) -> list[str]:
    """Visible accessibility nodes. The phone writes the dump; adb reads it back."""
    adb(serial, "shell", "uiautomator", "dump", "/sdcard/mika-ui.xml")
    xml = adb(serial, "shell", "cat", "/sdcard/mika-ui.xml").stdout
    adb(serial, "shell", "rm", "-f", "/sdcard/mika-ui.xml", check=False)
    return NODE.findall(xml)


def find_center(items: list[str], text: str | None = None, desc: str | None = None) -> tuple[int, int] | None:
    for node in items:
        if text is not None and f'text="{text}"' not in node:
            continue
        if desc is not None and f'content-desc="{desc}"' not in node:
            continue
        box = BOUNDS.search(node)
        if not box:
            continue
        left, top, right, bottom = (int(box.group(i)) for i in range(1, 5))
        if right > left and bottom > top:
            return (left + right) // 2, (top + bottom) // 2
    return None


def tap_named(
    serial: str | None,
    *,
    text: str | None = None,
    desc: str | None = None,
    what: str,
    wait: float = 2.0,
    scrolls: int = 0,
) -> None:
    """Tap a node by its text or accessibility label; scroll the list up to [scrolls] times."""
    for attempt in range(scrolls + 1):
        center = find_center(nodes(serial), text=text, desc=desc)
        if center is not None:
            tap(serial, center, wait)
            return
        if attempt < scrolls:
            swipe(serial, (600, 2100), (600, 1300), 1.0)
    raise SystemExit(f"could not find {what} on the screen (text={text!r}, desc={desc!r})")


def type_words(serial: str | None, text: str, key_delay: float) -> None:
    words = text.split()
    for index, word in enumerate(words):
        cleaned = "".join(ch for ch in word if ch not in FORBIDDEN and ch.isprintable())
        dropped = len(word) - len(cleaned)
        if dropped:
            print(f"  note: removed {dropped} unsupported character(s) from {word!r}")
        if not cleaned:
            continue
        adb(serial, "shell", "input", "text", cleaned)
        if index < len(words) - 1:
            adb(serial, "shell", "input", "keyevent", "62")  # space
        time.sleep(key_delay)


def main() -> int:
    parser = argparse.ArgumentParser(description="Run one coding task on the phone with adb.")
    parser.add_argument("--workspace", required=True, help="workspace name shown in the Code tab")
    parser.add_argument("--task-file", type=Path, help="file with the task text")
    parser.add_argument("--text", help="task text on the command line")
    parser.add_argument("--serial", help="adb serial, when more than one device is attached")
    parser.add_argument("--tap", action="append", default=[], metavar="NAME=X,Y", help="move one free tap")
    parser.add_argument("--wait", type=float, default=480, help="seconds to wait for the run (default 480)")
    parser.add_argument("--key-delay", type=float, default=0.15, help="seconds between words")
    parser.add_argument("--screenshot", type=Path, help="where to keep the final screenshot")
    parser.add_argument("--dry-run", action="store_true", help="print the plan and stop")
    args = parser.parse_args()

    if args.task_file:
        task = args.task_file.read_text(encoding="utf-8")
    elif args.text:
        task = args.text
    else:
        parser.error("give --task-file or --text")

    taps = dict(TAPS)
    for item in args.tap:
        name, _, value = item.partition("=")
        if name not in taps:
            parser.error(f"unknown tap name {name!r}; known: {', '.join(taps)}")
        x, _, y = value.partition(",")
        taps[name] = (int(x), int(y))

    plan = (
        f"open {ACTIVITY}; swipe the sidebar out; tap Code; "
        f"tap 'New chat in {args.workspace}'; type {len(task.split())} words; send"
    )
    print(plan)
    if args.dry_run:
        return 0

    devices = [line.split()[0] for line in adb(args.serial, "devices").stdout.splitlines()[1:] if line.strip()]
    print(f"devices: {devices}")
    if not devices:
        return 2

    adb(args.serial, "shell", "am", "start", "-n", ACTIVITY)
    time.sleep(4)
    # The chat page has no menu button on every layout, so use the same gesture a finger uses.
    swipe(args.serial, (3, 1200), (900, 1200), 2.0)
    tap_named(args.serial, text="Code", what="the Code tab")
    tap_named(
        args.serial,
        desc=f"New chat in {args.workspace}",
        what=f"the plus on the {args.workspace!r} workspace row",
        scrolls=4,
    )
    tap(args.serial, taps["input"], 1)
    type_words(args.serial, task, args.key_delay)
    time.sleep(1)
    tap(args.serial, taps["send"], 1)

    print(f"sent; waiting {args.wait:.0f}s for the run")
    time.sleep(args.wait)

    shot = args.screenshot or Path("/tmp/mika-coding-e2e.png")
    adb(args.serial, "shell", "screencap", "-p", "/sdcard/mika-e2e.png")
    adb(args.serial, "pull", "/sdcard/mika-e2e.png", str(shot))
    adb(args.serial, "shell", "rm", "-f", "/sdcard/mika-e2e.png")
    print(f"screenshot: {shot}")
    print("now check the PC: py -3 ./tools/coding-e2e/check_repo.py --repo <repo> --old <old> --new <new>")
    return 0


if __name__ == "__main__":
    sys.exit(main())
