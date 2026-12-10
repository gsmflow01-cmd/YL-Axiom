# Coding on a paired PC — usage guide

This guide shows how to use the Coding tab: a chat that can work in a folder on your PC.

Plan: [`docs/design/plans/2026-12-08-pc-bridge-and-fork-layer.md`](../design/plans/2026-12-08-pc-bridge-and-fork-layer.md).
Test procedure: [`manual-test-phase3.md`](manual-test-phase3.md).

## 1. Start the PC side

On the computer, in the repo:

```bash
cd companions/mika-pc
py -3 -m mika_pc --host 0.0.0.0 --port 8766 \
  --allow-dir "E:/ylstack-space" \
  --workspace-root "E:/ylstack-space/mika-workspaces" \
  --access-token-file "C:/Users/<you>/.mika-pc/access-token.txt" \
  --no-phone
```

- `--allow-dir` is the outer limit. No tool can touch a path outside it.
- `--workspace-root` holds the workspaces. Each workspace is one folder below it.
- `--access-token-file` holds the token. The server reads the file; the token is never typed
  again and never printed. Use the same file when you pair.
- `--no-phone` keeps the phone's own tools out. The phone does not need them here.

The server prints a LAN URL, for example `http://192.168.1.112:8766/mcp`. Use that URL when you
pair. The PC and the phone must be on the same network.

## 2. Pair the computer

1. Open **Settings ▸ Computers** on the phone.
2. Type the URL with `/mcp` at the end: `http://<pc-ip>:8766/mcp`.
3. Paste the token and tap **Save**.
4. Wait for **Connected: N tools**.

If pairing fails, read the PC log. Each request prints a line with the phone IP and a status code.

## 3. Use the Coding tab

Open the sidebar ▸ **Coding**. The screen has three groups:

| Group | What it does | When to use it |
|---|---|---|
| **Local** | A workspace on the phone. It is a chat project with its own sandbox folder under `/workspace`. | Small edits, notes, work that needs no PC. |
| **Remote computers** | The paired PC. **Code here** opens a chat with the PC tools. | Real code on the PC. |
| **Shared** | Workspaces you share. | Later; the row exists, the feature is not built. |

- **Chat** on a local row opens a chat bound to that project. The chat, the terminal and the
  sandbox tools all use the same folder. The folder starts empty.
- **Code here** on the `pc` row starts a chat with a hint in the input box. Keep the hint and
  type your task under it. The hint tells the model to call `pc_workspace_list` first and to use
  paths relative to the open workspace.
- **New workspace** creates a folder. A local row creates a phone project. It does not touch the PC.

A local row named like your repo (for example `zclaw`) does **not** point at the PC folder. To
change the PC folder, use **Code here**.

## 4. What the model can do on the PC

| Tool | Use |
|---|---|
| `pc_workspace_list` | List the folders under the workspace root. Start here. |
| `pc_workspace_open` | Make one workspace the default. |
| `pc_workspace_create` | Make a new folder (optionally with `git init`). |
| `pc_list_files` | List files and folders, recursive, with a cap. |
| `pc_read_file` | Read a text file. `offset` and `limit` read a slice. |
| `pc_write_file` | Write a whole text file. Parent folders are created. |
| `pc_search_files` | Search for a literal string; returns `path:line` and the line. |
| `pc_shell_run` | Run a command inside the workspace. Returns the exit code, stdout, stderr. |

Paths in tool output are relative to the open workspace (`main/cron.c`), so the model can send them
straight back to another tool. Before 2026-12-11 they were relative to the allowed root
(`mika-workspaces/zclaw/main/cron.c`), and a model that copied one back got "not found".

`pc_shell_run` is not a sandbox. It runs with your user rights. The blocklist only stops obvious
accidents. Only allow a folder you trust, and read the command before you approve a run.

## 5. Write a good task

A task that works in one pass has these parts:

1. The workspace name and the tool names to use, exactly as the tool list shows them.
2. The steps: list, read, search, change, search again, run a command.
3. What "done" means: "the old name must return zero matches" instead of "check it".
4. A reply format: what the project is, which files changed, the exit code of each command.

Example:

```
Work in the PC workspace zclaw. Use the tool names exactly as in your tool list.
Step 1: pc_workspace_open name zclaw.
Step 2: pc_read_file README.md limit 30 and pc_list_files path . max_entries 60.
Step 3: pc_search_files for cron_validate_periodic_interval.
Step 4: rename it to cron_interval_is_valid in every file the search found. Use pc_write_file.
Step 5: search both names; the old name must have zero matches.
Step 6: pc_shell_run command git status --short, then git diff --stat.
Reply with two lines about the project, the changed files, and both exit codes.
```

Keep the task free of `(`, `)`, `&`, `|`, `>`, `%`, quotes and `$`. The phone's text input drops
or breaks those characters.

## 6. Check the result

On the PC, in the repo:

```bash
git status --short
git diff --stat
```

Then use the checker, which runs the pass rules from the test doc:

```bash
py -3 tools/coding-e2e/check_repo.py \
  --repo E:/ylstack-space/mika-workspaces/zclaw \
  --old cron_validate_periodic_interval \
  --new cron_interval_is_valid --files 5
```

It prints PASS or FAIL for each rule and exits 1 on a failure.

To undo a test change: `git checkout -- .` in the repo.

## 7. Costs to expect

- **Steps.** A whole-file read comes back cut, so the model re-reads in slices. Ask for `limit`
  on big files in the task. A 5-file rename took 62 steps and about 6 minutes.
- **Line endings.** `pc_write_file` writes the text as given, so a CRLF repo gets LF files. The
  git diff stays correct, but the working copy changes.
- **No build.** A check is only a search and a diff unless a compiler is on the PC. Say in the
  task which command proves the change, and make sure it exists.

## 8. Troubleshooting

| Saw | Cause | Do |
|---|---|---|
| `No such tool` | Long tool names are shortened with a hash. | Use the names exactly as the tool list prints them. The hint says this. |
| `not found` on a path | The path was relative to the PC root, not the workspace. | Use workspace-relative paths such as `main/cron.c`. |
| `401` in the PC log | Wrong or missing token. | Pair again with the token file's value. |
| `403` / refuses `Origin` | A browser or proxy added an `Origin` header. | Use the app, not a browser. |
| `path outside the allowed directories` | The path is outside `--allow-dir`. | Move the repo below the allowed folder, or add a wider `--allow-dir`. |
| The phone shows no Coding row | The fork build is not installed, or the flag is off. | Install `app-debug.apk` and check `ForkFeatures.pcBridge`. |

## 9. Automated tests

| What | Command | Covers |
|---|---|---|
| Companion unit tests | `cd companions/mika-pc && py -3 -m unittest discover -s tests` | Tools, safety, MCP transport, and `test_coding_flow.py`: one full coding task over the MCP endpoint. |
| Phone run driver | `py -3 tools/coding-e2e/phone_task.py --task-file task.txt --wait 480` | Taps Coding ▸ pc ▸ Code here, types the task, sends it, keeps a screenshot. |
| Result checker | `py -3 tools/coding-e2e/check_repo.py --repo <path> --old <name> --new <name>` | Changed files, old name gone, new name present. |

The phone driver is a helper. A tap can miss, so read the screenshot. The MCP test and the checker
are the proof of the PC half.
