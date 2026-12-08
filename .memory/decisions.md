# Decisions (append-only)

Never rewrite an entry. To change a decision, append a new entry that supersedes it and say which one.
Entries marked **[observed]** were inferred from code/tests during the initial survey, not from a
recorded discussion — verify before treating them as settled intent.

---

## 2026-12-08 — Split into `:core` (pure JVM) and `:app` (Android host) **[observed]**

**Why:** the agent loop, tools, and capability logic must be testable on a desktop with fake models,
without an emulator. 88k lines of core logic run under plain JUnit.
**Consequence:** Android work is always "implement a `:core` port in `:app`". Adding an Android type
to `:core` breaks the guarantee.

## 2026-12-08 — Capabilities are isolated; only `core/assembly` knows several **[observed]**

**Why:** prevents a combinatorial dependency mess between phone / web / sandbox / calls / mcp.
**Consequence:** enforced by `PackageDependencyTest` and `SingleEntryTest`; a capability needing
another capability's behavior must express it through a shared core interface instead.

## 2026-12-08 — `ActionExecutor` is the single execution entry point **[observed]**

**Why:** one place decides approval, irreversibility, pacing, recording, and outward-action marking.
**Consequence:** new side-effecting tools register through the dispatcher/executor; bypassing it loses
confirmation, audit, and steerability.

## 2026-12-08 — Steering appends, never rewrites **[observed]**

**Why:** the model request prefix must stay append-only for caching and for a truthful transcript;
"did what I already saw happen" must remain true.
**Consequence:** interrupted partial replies are persisted and displayed rather than discarded.

## 2026-12-08 — No Mika server; BYO model provider **[observed]**

**Why:** privacy ("your data stays on your phone") and zero operating cost.
**Consequence:** there is no backend to add features to; remote access is opt-in via user-hosted
MCP/relay, and secrets are encrypted on-device only.

## 2026-12-08 — Chinese is the working language of code comments and design docs **[observed]**

**Why:** reflects the primary maintainer and the built-in app/site knowledge, which is Chinese.
**Consequence:** AGENTS/contributors must read `docs/dev/` rather than assume the English README is
complete. User-facing strings remain fully localized (12 languages).
