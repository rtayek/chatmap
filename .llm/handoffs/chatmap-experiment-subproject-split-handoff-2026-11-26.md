# Handoff: split the A2A/Quarkus experiment into its own `:experiment` Gradle subproject; core now compiles with no Quarkus or A2A on its classpath. `check` passes core-alone and whole-build (core 638 + experiment 14 = 652 tests, 4 skipped).

Date: 2026-11-26
From: Ray (drafted with Claude)
To: ChatMap
Status: completed. Step 2 of 4 in the incremental inversion. Branch
`split-experiment-subproject`, based on `f2a1579` (Step 1 merged). No schema
change, no stored-data change, no UI behavior change.

## What was done

The bounded A2A experiment was moved out of core into a sibling Gradle
subproject that depends on core only through core's jar.

- `chatmap.a2a.experiment` (11 sources + 4 tests) and the Quarkus
  `application.properties` moved from `src/`/`tst/` to `experiment/src/` and
  `experiment/tst/`. Git recorded them as 100% renames.
- The Quarkus plugin, `quarkus-bom`, and the three `a2a-java-sdk` artifacts
  were removed from core's `build.gradle.kts`, along with the `a2aRequest`,
  `a2aContinue`, `a2aModelRecord`, and `a2aSemanticProbe` run tasks. Those
  tasks now live in `experiment/build.gradle.kts`.
- The wrong-way edge from the edge experiment into presentation was removed:
  `ModelRecordingClient` and `ContinuationClient` no longer import
  `presentation.cli.CliBootstrap`. A package-local `ExperimentBootstrap` opens
  an isolated `ServiceGraph` through `chatmap.app` (ApplicationBootstrap /
  ChatMapPaths / LoggingBootstrap) directly.

## Shape implemented

Shape A, low-churn variant: **core stays the root Gradle project and publishes
its jar; the experiment is a `:experiment` subproject** (`implementation(project(":"))`).
`settings.gradle.kts` adds `include("experiment")`. This was chosen over an
empty aggregator root with symmetric `:core`/`:experiment` because the
handoff's governing constraint was to minimize Gradle+Eclipse friction and
avoid a wholesale layout migration that shape A does not require; only ~15
files moved and core's working Eclipse setup was left intact. Reversible:
promoting root to a `:core` subproject later is a pure directory move.

## lib/ decision

Core's `lib/` stays checked in (the `!lib/**/*.jar` negation in `.gitignore`),
so a fresh checkout opens core in Eclipse without first running Gradle. The
`copyLibs` Sync task pruned the now-unused Quarkus/A2A jars from core's `lib/`
(139 -> 30 jars). The experiment's `lib/` is left generated-only — the default
`*.jar` ignore already covers `experiment/lib/` — matching the handoff's
preferred "generate, don't check in" outcome and avoiding ~110 Quarkus jars of
repo bloat. Run `./gradlew eclipse` once after checkout to populate
`experiment/lib/` before opening that project. This decision is recorded in
both build files' `copyLibs` comments.

## Verification (all passed)

1. `./gradlew :check` (core alone) and `./gradlew check` (whole build,
   including Checkstyle/PMD/SpotBugs/JaCoCo) both BUILD SUCCESSFUL.
2. Core's `compileClasspath` and `runtimeClasspath` contain no Quarkus, A2A,
   or Jakarta artifacts (`./gradlew :dependencies`).
3. No core production code imports `chatmap.a2a.experiment`, `io.a2a`, or
   `io.quarkus`. The only textual match is the string literal inside
   `ArchitectureBoundaryTest`, which asserts that very boundary.
4. `:experiment` compileClasspath shows `root project 'chatmap'` — it builds
   against core's jar, not core's source tree.
5. `./gradlew eclipse` generates both projects; `experiment/.classpath`
   references the core Eclipse project `/chatmap` plus its own `lib/`.
6. Test counts unchanged end to end: baseline 652 (4 skipped); after the split
   core 638 + experiment 14 = 652 (4 skipped), 0 failures.

## Files that moved for a reason other than the split

`src/application.properties` (the Quarkus HTTP-port / A2A-auth config) moved to
`experiment/src/application.properties`. It is Quarkus server configuration and
belongs with the experiment; it is not a split of experiment Java sources but
is required for `quarkusDev` to run from the subproject.

## Correction to the docs' premise

The `.llm` docs record that Ray does not want a Gradle multi-project split
(`working-context.md` Deferred: layer-boundary enforcement "in preference to a
Gradle multi-project split, which Ray does not want"). That premise is wrong as
of 2026-11-26: Ray does not oppose a multi-project split; the friction was
Gradle+Eclipse, not the split itself, and he chose shape A for this step. The
docs are intentionally not rewritten here; this correction is noted per the
step's scope.

## Not done (later steps)

No rewrite, no `ChatMapController` slimming (step 3), no new ArchUnit/Checkstyle
boundary test (step 4 — the existing source-level `ArchitectureBoundaryTest`
was left as is), no Stage 2 atomic-fact extraction. The branch is not pushed.
