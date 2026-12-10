"""Check a repo after a phone coding run. Prints a report and exits 1 on any failed check.

Usage:
  py -3 tools/coding-e2e/check_repo.py --repo E:/ylstack-space/mika-workspaces/zclaw \
      --old cron_validate_periodic_interval --new cron_interval_is_valid

The checks are the ones in docs/fork/manual-test-phase3.md section 3, so a run is judged by the
same rules whoever starts it.
"""

from __future__ import annotations

import argparse
import subprocess
import sys
from pathlib import Path


def git(repo: Path, *args: str) -> subprocess.CompletedProcess:
    return subprocess.run(["git", *args], cwd=str(repo), capture_output=True, text=True, encoding="utf-8", errors="replace")


def main() -> int:
    parser = argparse.ArgumentParser(description="Verify the result of a coding task on a PC repo.")
    parser.add_argument("--repo", required=True, type=Path)
    parser.add_argument("--old", required=True, help="the name that must no longer exist")
    parser.add_argument("--new", required=True, help="the name that must now exist")
    parser.add_argument("--files", type=int, default=0, help="expected changed-file count (0 = no check)")
    args = parser.parse_args()

    repo = args.repo.resolve()
    if not (repo / ".git").exists():
        print(f"FAIL  {repo} is not a git repo")
        return 1

    failures = 0

    def check(ok: bool, label: str, detail: str = "") -> None:
        nonlocal failures
        print(f"{'PASS' if ok else 'FAIL'}  {label}{('  ' + detail) if detail else ''}")
        if not ok:
            failures += 1

    status = git(repo, "status", "--short")
    changed = sorted(
        line[3:].strip() for line in status.stdout.splitlines() if line[3:].strip()
    )
    check(status.returncode == 0, "git status", f"exit {status.returncode}")
    check(bool(changed), "working copy changed", f"{len(changed)} file(s)")
    for path in changed:
        print(f"      {path}")
    if args.files:
        check(len(changed) == args.files, "changed-file count", f"{len(changed)} of {args.files}")

    stat = git(repo, "diff", "--stat")
    print("      " + stat.stdout.strip().replace("\n", "\n      "))

    # Use git grep, so only tracked text files are searched (fast, and skips build folders).
    old = git(repo, "grep", "-n", "-F", args.old)
    check(old.returncode == 1, f"old name gone: {args.old}", "0 matches" if old.returncode == 1 else old.stdout.strip()[:400])

    new = git(repo, "grep", "-l", "-F", args.new)
    new_files = sorted(line for line in new.stdout.splitlines() if line)
    check(new.returncode == 0, f"new name present: {args.new}", f"{len(new_files)} file(s)")
    for path in new_files:
        print(f"      {path}")

    print()
    if failures:
        print(f"{failures} check(s) failed")
    else:
        print("all checks passed")
    return 1 if failures else 0


if __name__ == "__main__":
    sys.exit(main())
