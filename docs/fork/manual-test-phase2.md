# Manual test — Phase 2: pair a computer from Settings

Run this on a real phone and a real computer on the same LAN. Tick every box. Write the result
you saw next to the box if it differs from the expected one.

Plan: `docs/design/plans/2026-12-08-pc-bridge-and-fork-layer.md` § Phase 2.
Code under test: `app/.../fork/computer/`, seams S4/S5, `companions/mika-pc/`.

---

## 0. Before you start

Our builds install under `com.wangzan101.mika.forkdev` (from `forkAppId` in `gradle.properties`), so they
never clash with the official Mika. The app name and UI stay "Mika". The phone's own MCP files sit under
`/sdcard/Android/data/com.wangzan101.mika.forkdev/files/`. The `mika connect` helper defaults to the
official id; pass `--package com.wangzan101.mika.forkdev` when it asks for a package.


- [ ] Phone and PC are on the same LAN (same Wi-Fi, no client isolation).
- [ ] JDK 17 and the Android SDK are set: `JAVA_HOME=F:/toolchain/jdk-17`.
- [ ] `companions/mika-pc` has its tests green: `cd companions/mika-pc && py -3 -m unittest discover -s tests`
      (expect 95 passed).
- [ ] No secret is in the repo. The token lives outside it, for example
      `~/.config/mika-pc/token`.

## 1. Build with the flag on

The flag is `ForkFeatures.pcBridge`, default `false`. Flip it for this test only:

- [ ] Edit `app/src/main/java/com/wangzan101/mika/fork/ForkFeatures.kt` to `val pcBridge: Boolean = true`.
- [ ] Build and install: `JAVA_HOME="F:/toolchain/jdk-17" ./gradlew :app:installDebug`
- [ ] Revert the flag after testing. Do not commit `true`.

## 2. Start the computer side

The phone needs to reach the PC over the LAN, so listen on the LAN address with an access token.

- [ ] Make a token file outside the repo:
      `mkdir -p ~/.config/mika-pc && py -3 -c "import secrets,pathlib;pathlib.Path.home().joinpath('.config/mika-pc/token').write_text(secrets.token_urlsafe(32))"`
- [ ] Pick one folder the PC tools may touch. It must already exist:
      `--allow-dir <folder>` below.
- [ ] Check the config first, without serving:
      `cd companions/mika-pc && py -3 -m mika_pc --host 0.0.0.0 --allow-dir <folder> --access-token-file ~/.config/mika-pc/token --no-phone --check`
- [ ] The output shows the LAN URL (`http://<pc-ip>:8766/mcp`) and `token_required: true`.
- [ ] Note the PC IP and the port. Expected port: **8766**.
- [ ] Windows Firewall allows that port for the Python process (accept the prompt on first run).
- [ ] From the phone's browser, open `http://<pc-ip>:8766/health`. Expected: a small reply, no
      token needed, no secrets in it.

## 3. Reach the pairing screen

- [ ] Settings ▸ (advanced section) shows a **`Pair computer`** row.
- [ ] Tapping it opens the screen titled **`Pair computer`**.
- [ ] With the flag back at `false`, the row is gone and the screen is unreachable. (Check at the end.)

## 4. Field validation

- [ ] Tap **`Save`** with an empty URL. Expected: `URL is required`, nothing saved.
- [ ] Type `not a url` and tap **`Save`**. Expected: an error about an invalid URL, nothing saved.
- [ ] Type `https://example.com/mcp` with "Allow local HTTP" on. Expected: it saves. This is a
      valid remote entry, not an error.
- [ ] Type `http://192.168.1.20:8766/mcp` with **"Allow local HTTP" off**. Expected: an error that
      HTTP is only allowed for local/private servers after enabling it.
- [ ] Turn the switch on and save the same URL. Expected: it saves. The switch is the only source
      of `allowLocalHttp`.

## 5. Save and test — happy path

Use the real PC address and the real token from step 2.

- [ ] Fill Name `pc`, URL `http://<pc-ip>:8766/mcp`, Token `<token>`. Leave "Allow local HTTP" on.
- [ ] The token field shows dots, not the token text. Check by rotating the phone.
- [ ] Tap **`Save & test`**. Expected: `Connected: <number> tools`, where the number is the PC tool
      count from step 2 (`--no-phone` mode).
- [ ] The button shows `Testing…` while it runs and is disabled during the test.

## 6. Repeat save makes one entry, not two

- [ ] Tap **`Save & test`** again with the same fields.
- [ ] Check Settings ▸ MCP servers (the normal MCP list). Expected: **one** `pc` entry, not two.
- [ ] Change the name to `desk` and tap **`Save & test`**. Expected: still one entry, now named
      `desk` with the new tool count. No duplicate.

## 7. Bad token and wrong port

- [ ] Set the token to `wrong` and tap **`Save & test`**. Expected: an error (401 / unauthorized),
      shown in red under the fields. The app does not crash.
- [ ] Set the port to `8799` and tap **`Save & test`**. Expected: a connection error within the
      server timeout, not a hang. The app stays usable.
- [ ] Put the correct token and port back.

## 8. Restart keeps the entry and the token

- [ ] Save the entry, then kill the app (swipe it away) and open it again.
- [ ] The tool count after the restart matches the count from step 5.
- [ ] Settings ▸ MCP servers still lists the computer entry.
- [ ] Open the entry, or tap into the pairing flow again. Expected: no token text in the clear.
- [ ] The entry still connects (`Save & test` → `Connected: N tools`).
- [ ] Check that no secret is in plain config. On the phone, the config file holds the URL only:
      `adb shell run-as com.wangzan101.mika.forkdev cat files/settings/mcp-servers.json` — look for
      the entry; the token must not be in it. (Debug build only; `run-as` needs the debuggable flag.
      Use `com.wangzan101.mika` if you built without `forkAppId`.)
- [ ] The encrypted store exists and is not empty:
      `adb shell run-as com.wangzan101.mika.forkdev ls -l files/settings/mcp-server-secrets.bin`

## 9. Token gate on the computer

- [ ] From a desktop MCP client, call a tool on `http://<pc-ip>:8766/mcp` with **no**
      `Authorization` header. Expected: HTTP 401.
- [ ] Call with `Authorization: Bearer <token>`. Expected: the tool runs.
- [ ] Send a request with an `Origin` header. Expected: refused.

## 10. Phone direction (still unproven, run if a phone task is easy)

- [ ] Start the bridge with the phone reachable: `adb forward tcp:8765 tcp:8765`, then
      `py -3 -m mika_pc --allow-dir <folder> --token-file <phone-token>` (no `--no-phone`).
- [ ] `pc_phone_status` reports the phone as reachable and gives a tool count.
- [ ] `pc_read_file` reads one file from the workspace root.
- [ ] `pc_shell_run` runs `echo hello` in the workspace root and returns exit code 0.
- [ ] `mika_run_task` hands one task to the phone and `mika_wait_task` returns its result.

## 11. After the test

- [ ] Set `ForkFeatures.pcBridge` back to `false`.
- [ ] Remove the test MCP entry from Settings (or keep it on your own device only).
- [ ] Delete the token file if you do not need it: `rm ~/.config/mika-pc/token`.
- [ ] Record the result in `.memory/log/YYYY-MM-DD.md` and update `.memory/todo.md`.
- [ ] If the token ever appeared on screen, in a log or in the repo: rotate it.

---

## Failure log

| # | Step | Saw | Expected | Notes |
|---|---|---|---|---|
| | | | | |
