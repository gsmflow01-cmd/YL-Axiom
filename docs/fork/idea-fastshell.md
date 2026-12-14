# Idea (not implemented): fastshell as a fallback shell backend

**Status:** idea only. Nothing is integrated, no seam is planned, no code depends on it.
Recorded on 2026-12-12 after a read-only review of
`E:\ylstack-space\Developments\opensource\AI\Tools\fastshell` (Apache-2.0, v0.3.8).

## What it is

fastshell is a shell written in Rust. It runs **inside our app process** — no Linux download, no
PRoot. It has 180+ commands, pipelines, glob, `jq`, `sqlite3`, and `git` through libgit2. It calls
`curl`/`wget`/`ping` only when the app allows them (it returns exit code 100 otherwise). Python is
RustPython, not CPython. It does not start real processes: `allow_subprocess=false` on mobile, so
`&` is a synchronous call, not a background job. Its file view is a virtual root with `..` and
symlink checks.

The repo has **no prebuilt `.so`/`.a`**. A build needs Rust, NDK r27c and the `fastshell_c`
CMake/JNI path. Published size numbers are not consistent: README says a ~48 MB `.so`, `docs/mobile.md`
says ~10 MB. Only arm64 libffi is vendored, so x86_64 (WSA, emulator) needs extra work.

## Why we do not replace PRoot with it

Our coding agent loop is "write a file, build it, fix it". PRoot gives real Linux with a real gcc,
real Python with C extensions, real `node` and real package managers. fastshell gives a
re-implementation of the commands and no compiler, so that loop fails at the build step.

Also, fastshell does not change the agent loop. It only changes the process that answers a shell
call. The loop (`AgentLoop.run`) and the prompt stay the same.

## What it could be used for later

Use it as a **fallback backend** when PRoot cannot run:

- x86_64 devices (WSA; today the sandbox refuses, see `.memory/blockers.md`).
- Devices with too little free space for a rootfs.
- A failed or slow rootfs install, so the agent still has `ls`, `cat`, `grep`, `git`.

Possible positive points: no install step, fast commands, a clean error contract
(`124` timeout, `126` not allowed, `127` not found, `100` permission needed) that the prompt can
explain.

## If we ever do it

- Implement it behind `SandboxPort` (`app/.../cap/sandbox/AndroidSandbox.kt`), as a second backend.
  Do not touch the prompt or the loop.
- Add the `.so` by ABI. Keep the arm64 build out of `:core`.
- Add a capability row so the agent knows which commands are missing (no compiler, no real Python).
- Measure APK growth before it ships.

## Cheaper wins for the same loop (do these first)

- `SandboxState.read()`: return `Unsupported` when the device ABI has no native bridge, so WSA says
  "not supported" instead of failing at run time.
- Prompt: say that a non-zero exit is useful data, and give a hint when output is empty.
