# Handoff: layering inversion complete

Date: 2026-11-29
From: Ray (drafted with Claude)
To: next ChatMap session
Status: checkpoint. No work in progress; no next step committed.

## State

- `master` at `19aba08`, pushed, clean. Branches: `master` and the retained
  `feature/read-only-mcp` (its worktree is
  `C:/Users/ray/eclipse-workspace/chatmap-read-only-mcp-2026-10-30`).
- Last full `check` (in a scratch worktree): core 640 tests, `:experiment`
  14, 0 failures, 4 skipped.
- About 38k lines of Java (src 19.8k, tst 16.6k, experiment 1.5k).

## What was done

Four-step incremental inversion, each on its own branch, merged and pushed:

1. Storage-neutral persistence ports; SQLite composition centralized
   (9522fcc, f2a1579).
2. A2A/Quarkus moved to the `:experiment` Gradle subproject (1768acb,
   1a2a241, f20eff1).
3. `ChatMapController` slimmed; list state and filtering moved to
   package-private `ChatListCoordinator`; `ChatMapControllerFactory`
   removed; `ChatMapRuntime` exposes `services()` (86d30f4).
4. Checkstyle ImportControl enforces layer boundaries at error severity
   (`config/checkstyle/import-control.xml`); duplicate architecture tests
   removed (887591e).

External-review follow-ups:

- JDBC and SQLite imports confined to `infrastructure.persistence` (4efc90f).
- Stale-results race fixed: an outer `operationLock` monitor serializes each
  querying operation in `ChatListCoordinator`; regression test
  `ChatListCoordinatorConcurrencyTest` failed before, passes after (a7a4d99).
- Docs given one home per fact: history in `evo.md`, current mechanism in
  `implementation-notes.md`, operational state in `working-context.md`
  (19aba08).

## Open (decide only on Ray's request)

- Keep `HandoffWatcher`, `Enums`, `Facets` (packages outside `chatmap`); do
  not delete. `HandoffWatcher` is live.
- `A2aTaskRecorder` imports `java.sql.SQLException`, exempted by class in
  ImportControl; probably a migration leftover.
- Parked MCP live-read feasibility follow-up (see working-context Next Action).
- Broad restructuring is paused.

## Build caveat

Gradle repeatedly failed with "Unable to delete directory" under `build/`
while Gradle 9.1 and wrapper 9.8 daemons both ran (cause unconfirmed). Use
one Gradle version. The global `post-merge` hook runs a Gradle check; stop
any daemon it leaves behind.

## Start here

Read `.llm/working-context.md`; then `implementation-notes.md` (Layer
Boundaries, Chat-List Concurrency) if touching those areas.
