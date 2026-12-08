# Conventions and commands

## Build and test

Run from the repository root, with `./gradlew` (wrapper is committed). Requires JDK 17 and — for
`:app` — an Android SDK.

```bash
./gradlew :core:test                 # all pure-JVM core tests (also runs :core:repoTest)
./gradlew :core:test --tests "com.wangzan101.mika.core.agent.*"
./gradlew :app:testDebugUnitTest     # app unit tests (debug only by design)
./gradlew :app:assembleDebug         # APK
./gradlew :app:lint                  # fails on NEW lint issues only
```

Special verification tasks (not on `check`, run deliberately):

```bash
./gradlew :core:repoTest                 # consistency tests: docs, README, app sources, eval set
./gradlew :core:cliTest                  # Python 3.10+ CLI contract tests
./gradlew :core:relayTest                # needs Go; real relay gateway
./gradlew :core:chatgptSignInCheck       # real OpenAI sign-in walk (desktop)
./gradlew updateReadme                   # regenerates README generated sections
```

Snapshot tests: `-PupdateSnapshots` regenerates loop snapshots and the prompt-surface goldens
(`core/src/test/resources/loop-snapshots`, `.../prompt-surface`). Only do this when the change is
intended, and say so.

## Build gotchas

- `:core` and `:app` both run Kotlin compilation with 3 GB daemon heaps; low-memory machines OOM.
- `:core` test classpath is reordered on purpose (`sourceSets.main.output + classpath`) so tests that
  read resources by directory find them. Do not "clean up" that line.
- Knowledge/skills index is generated at build time by `KnowledgeIndex`; malformed `APP.md` /
  `SITE.md` / `SKILL.md` headers **fail the build**.
- App instrumentation assets include `eval/tasks`; unit tests are disabled for non-debug variants.
- Release signing reads properties from the local `~/.gradle/gradle.properties` and silently skips if
  absent — an unsigned APK is not a bug in that case.

## Testing protocol — self review before any real test

A real test (a phone on `adb forward`, a live MCP client, an installed APK) is expensive to set up and
hard to read when it fails. Do the cheap pass first, in this order:

1. **Read functions in call order, not files in alphabetical order.** Start at the entry point
   (`__main__` / the route handler / the Gradle task) and walk every branch down to the leaf. Write the
   call path out; if you cannot, the code is not understood yet.
2. **Simulate one concrete request per branch by hand** — happy path, bad input, missing field,
   unauthenticated, oversized/truncated, and the documented error path. Trace the actual values through
   the code to the output and note the expected status/bytes at every boundary.
3. **Compare the seam field by field.** Wherever two sides must agree (client vs server, header vs
   `_meta`, config vs tool defaults, Kotlin `McpRpc` vs the Python mirror), diff the names and constants
   directly — never "looks the same".
4. **Pre-fix what the walk finds.** A defect caught here costs one edit; the same defect caught with a
   phone attached costs a round trip. Fix it, or record why it is deliberately deferred.
5. **Only then run the real test**, and record separately what was reviewed, what was simulated, and
   what was only ever executed — "the unit tests pass" must never be read as "the wire format was
   traced".

This is a review pass, not a second test suite: add a test case only when the walk exposes a real gap.

## Code conventions

- `:core` must stay Android-free. Capabilities must not import each other. Tool engine must not
  import `core/screen/uistate/`. Tests enforce all three — do not work around them.
- One execution entry point: actions go through `ActionExecutor`; do not add a second path.
- Capability selection per run is data (`RunSpec.capabilities` + `OriginCapabilities`), not branchy code.
- Comments explain **why** and are long-form; match that style rather than adding terse labels.
- Comments, design docs, and commit-scale notes are **Simplified Chinese**. User-facing UI strings go
  through `app/.../i18n/` (12 languages).
- The app stores Kotlin sources under `app/src/main/java/…` — that is intentional, not a Java project.

## Documentation conventions

- `README.md` has generated blocks (`<!-- generated:knowledge:start -->` etc.). Edit the source of
  truth and run `./gradlew updateReadme`; `ReadmeSectionsTest` fails if the two disagree.
- `docs/dev/architecture.md` is written against current code and is the canonical map. Section-level
  splits: `capabilities.md`, `ui.md`, `voice-input.md`, `calls.md`.
- Dated, one-off records live under `docs/dev/` with the date in the filename; they are historical,
  not maintained.
- Change proposals use `openspec/changes/<name>/`.

## This machine (Windows)

- Shell is **Git Bash**: POSIX commands, forward-slash paths, `/dev/null`.
- No `lsof`/`pkill`: use `netstat -ano | grep :PORT` then `taskkill //F //PID <pid>`.
- `python` is often the Microsoft Store stub; use `py -3` or `node`/`bun`.
