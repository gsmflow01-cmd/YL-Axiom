# Manual test — Phase 3: one real coding task on a PC repo

This test proves the whole coding path on a real project: the phone understands the repo with the
`pc_*` tools, changes code with them, checks the change, and runs shell commands in it.

Plan: `docs/design/plans/2026-12-08-pc-bridge-and-fork-layer.md`.
Code under test: `app/.../fork/ui/CodingSidebar.kt`, `app/.../fork/ui/CodingProjectDialog.kt`,
`app/.../fork/coding/CodingPrompt.kt`, `app/.../fork/coding/CodingWorkspaceStore.kt`,
`companions/mika-pc/mika_pc/filetools.py`, `companions/mika-pc/mika_pc/shell.py`.

## 0. Before you start

- [ ] The repo you want to change is a folder under the workspace root, for example
      `E:/ylstack-space/mika-workspaces/zclaw`. It must be a git repo, so `git diff` shows the change.
- [ ] The PC companion runs with that root and the folder in its allowed roots:
      `py -3 -m mika_pc --host 0.0.0.0 --port 8766 --allow-dir "E:/ylstack-space" --workspace-root "E:/ylstack-space/mika-workspaces" --access-token-file <token-file> --no-phone`
- [ ] `pc_workspace_list` shows the workspace name (`zclaw`) and the repo is clean: `git status --short`
      prints nothing.
- [ ] The phone pairs with that computer: Settings ▸ Computers. The Code tab then shows a `pc` block.

## 1. Start the chat

- [ ] Phone: open the sidebar and tap **Code** at the top (Chat | Code).
- [ ] Tap `+` in the `pc` block, choose **Clone from Git** or **Empty**, name it `zclaw`, and tap
      **Create**. If the workspace already exists, tap `+` on the `zclaw` row instead.
- [ ] The chat opens with the remote hint in the input box. It says to call `pc_workspace_list`
      first, to use the tool names exactly as listed, and to use paths relative to the open
      workspace.
- [ ] Keep the hint and type the task under it. The hint ends with "Here is the task:".

A **Device** workspace does **not** point at the PC folder. It is a phone chat project with its own
sandbox folder. Use a workspace in the **Remote** block for a PC repo.

## 2. The task

Paste this after the hint:

```
Work in the PC workspace zclaw. Use the tool names exactly as they appear in your tool list.
Step 1: pc_workspace_open with name zclaw.
Step 2: pc_list_files with path . and max_entries 60.
Step 3: pc_read_file for README.md limit 30.
Step 4: pc_search_files for cron_validate_periodic_interval.
Step 5: rename cron_validate_periodic_interval to cron_interval_is_valid in every file the search
found, including test/host/test_runtime_utils.c. Use pc_write_file for each file and change only
the name.
Step 6: pc_search_files for cron_validate_periodic_interval again; it must return zero matches.
Step 7: pc_search_files for cron_interval_is_valid; it must show every place.
Step 8: pc_shell_run with command git status --short.
Step 9: pc_shell_run with command git diff --stat.
Step 10: reply with what the project is in two lines, the files you changed, and the exit code of
each shell command.
```

`cron_validate_periodic_interval` is a small function with 11 uses in 5 files. A rename is a fair
test: the agent must search, read, write several files, search again, and then use the shell.

## 3. What must be true after the run

- [ ] Every step in **How it went** is **Done**. No step says `No such tool`.
- [ ] The reply names the project (an ESP32 assistant in C), the 5 files, and two exit codes.
- [ ] On the PC, `git status --short` lists exactly the 5 files:
      `main/cron.c`, `main/cron_utils.c`, `main/cron_utils.h`, `main/tools_cron.c`,
      `test/host/test_runtime_utils.c`.
- [ ] On the PC, `git diff --stat` shows 11 insertions and 11 deletions — the name only.
- [ ] On the PC, `grep -rn cron_validate_periodic_interval main test` finds nothing.
- [ ] On the PC, `grep -rln cron_interval_is_valid main test` lists the same 5 files.
- [ ] Revert the test change: `cd <repo> && git checkout -- .`

## 4. Result — 2026-12-11, zclaw at e3ad271

- Run: 62 steps, about 6 minutes, all **Done**.
- `main/cron_utils.c`/`.h` were written first, then `main/tools_cron.c`, then `main/cron.c` and the
  test file.
- PC side: `git diff --stat` = 5 files, 11 insertions, 11 deletions. Old name: 0 matches. New name:
  11 matches in those 5 files.
- The agent reported `git status --short` and `git diff --stat` exit code 0 for both.

Open issues this run showed:

1. **Too many steps.** The model read whole files (`pc_read_file` with no `limit`) and then re-read
  them in slices, because long tool results come back truncated. 62 steps for a 5-file rename is
  costly. The hint could ask for `limit` on big files.
2. **Line endings.** `pc_write_file` writes the string as given, so a CRLF repo gets LF files. Git
  still shows a clean 11-line diff (the index normalizes), but the working copy changed. A future
  `pc_write_file` option could keep the file's own line endings.
3. **No compile check.** The test PC has no `gcc`/`cmake`, so `./scripts/test.sh host` could not run.
  The change is checked by grep and diff only, not by a build.

Fixed after the run (2026-12-11): tool output showed paths relative to the allowed root
(`mika-workspaces/zclaw/main/cron.c`), not the open workspace. A model that copied one back got
`no such file or directory`. `FileTools.display` and `ShellTools._display` now try the open
workspace first. `test_coding_flow.py` caught this before a phone run did.

## 5. Automated form

Same task, without the manual taps. Use this for each new build.

```bash
# 1. PC half: the wire contract and the whole tool sequence, on a temporary repo
cd companions/mika-pc && py -3 -m unittest discover -s tests -v

# 2. Phone half: open Coding > pc > Code here, type the task, send it, wait
py -3 ./tools/coding-e2e/phone_task.py --task-file /tmp/task.txt --wait 480

# 3. Judge the result with the rules in section 3
py -3 ./tools/coding-e2e/check_repo.py \
  --repo E:/ylstack-space/mika-workspaces/zclaw \
  --old cron_validate_periodic_interval --new cron_interval_is_valid --files 5
```

- `companions/mika-pc/tests/test_coding_flow.py` stands in for the PC half: it sends the same
  JSON-RPC calls the phone sends, in order, against a fixture repo (list, read, search, four
  writes, search again, shell). It needs no device, no token and no network.
- `tools/coding-e2e/phone_task.py` drives the device with adb. It is a helper, not a proof: a tap
  can miss on a freeform window, so read the screenshot it keeps. Coordinates are defaults for
  the Xiaomi 2312CRAD3C at 1220x2712; `--tap name=x,y` moves one.
- `tools/coding-e2e/check_repo.py` is the judge. It exits 1 if a rule fails.

How to use the Coding tab, including how to write a task: [`usage-coding.md`](usage-coding.md).

## Failure log

| # | Step | Saw | Expected | Notes |
|---|---|---|---|---|
| | | | | |
