"""Drive the phone through one coding task with adb, then leave the result for check_repo.py.

This is the repeatable form of the 2026-12-11 run: open Coding, tap the PC row, tap "Code here",
type the task, send it, wait, take a screenshot.

It is a helper, not a proof: a tap can land on the wrong window (the test phone uses freeform
windows), so always read the screenshots. The PC half is proven by
``companions/mika-pc/tests/test_coding_flow.py`` and ``tools/coding-e2e/check_repo.py``.

Example:
  py -3 tools/coding-e2e/phone_task.py --task-file /tmp/task.txt --wait 480
  py -3 tools/coding-e2e/check_repo.py --repo E:/ylstack-space/mika-workspaces/zclaw \
      --old cron_validate_periodic_interval --new cron_interval_is_valid --files 5

Coordinates default to the Xiaomi 2312CRAD3C at 1220x2712. Pass --tap name=x,y to move one.
"""

from __future__ import annotations

import argparse
import shlex
import subprocess
import sys
import time
from pathlib import Path

PACKAGE = "com.wangzan101.mika.forkdev"
ACTIVITY = f"{PACKAGE}/com.wangzan101.mika.ui.MainActivity"

TAPS = {
    "coding": (250, 620),      # sidebar row
    "pc": (508, 900),          # the pc row under Remote computers
    "code_here": (1032, 1498),  # button on the pc row
    "input": (508, 2400),      # chat input box
    "send": (1113, 1636),      # send button
}

# Characters the device shell or `input text` mangles. The task is plain English on purpose.
FORBIDDEN = set("()&|<>%`'\"$\\")


def adb(serial: str | None, *args: str, check: bool = True) -> subprocess.CompletedProcess:
    command = ["adb", *(["-s", serial] if serial else []), *args]
    done = subprocess.run(command, capture_output=True, text=True, encoding="utf-8", errors="replace")
    if check and done.returncode != 0:
        raise SystemExit(f"{' '.join(command)} failed: {done.stderr.strip()}")
    return done


def tap(serial: str | None, point: tuple[int, int], wait: float) -> None:
    adb(serial, "shell", "input", "tap", str(point[0]), str(point[1]))
    time.sleep(wait)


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
    parser.add_argument("--task-file", type=Path, help="file with the task text")
    parser.add_argument("--text", help="task text on the command line")
    parser.add_argument("--serial", help="adb serial, when more than one device is attached")
    parser.add_argument("--tap", action="append", default=[], metavar="NAME=X,Y", help="move one tap target")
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

    words = len(task.split())
    print(f"task: {words} words; taps: " + ", ".join(f"{n}={p[0]},{p[1]}" for n, p in taps.items()))
    if args.dry_run:
        return 0

    devices = [line.split()[0] for line in adb(args.serial, "devices").stdout.splitlines()[1:] if line.strip()]
    print(f"devices: {devices}")
    if not devices:
        return 2

    adb(args.serial, "shell", "am", "start", "-n", ACTIVITY)
    time.sleep(3)
    tap(args.serial, taps["coding"], 2)
    tap(args.serial, taps["pc"], 2)
    tap(args.serial, taps["code_here"], 3)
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
    print("now check the PC: py -3 tools/coding-e2e/check_repo.py --repo <repo> --old <old> --new <new>")
    return 0


if __name__ == "__main__":
    sys.exit(main())
