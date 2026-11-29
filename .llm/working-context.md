---
id: CM-CTX-01
lifecycle: working
status: active
provenance: git-history
---
# ChatMap Working Context

**Updated:** 2026-11-28
**Authority:** current operational state; update or replace this file as work changes

## Purpose

ChatMap imports, preserves, searches, organizes, and exports conversations. Its
long-term purpose is to produce durable semantic knowledge from those
conversations and keep that knowledge current while retaining provenance and
history.

## Incremental inversion (2026-11-28)

The four-step restructuring is complete; all steps are merged to `master`
and pushed (`887591e`).

1. Done (`f2a1579`): centralize SQLite persistence composition.
2. Done (`a089e21`): the A2A/Quarkus experiment is its own `:experiment`
   Gradle subproject that depends on core's jar; core compiles with no
   Quarkus, A2A, or Jakarta on its classpath. Core stays the root project
   (shape A). Core's `lib/` stays checked in; `experiment/lib/` is generated,
   so run `./gradlew eclipse` once after checkout before opening that project.
   Detail: `handoffs/chatmap-experiment-subproject-split-handoff-2026-11-26.md`.
3. Done (`86d30f4`): `ChatMapRuntime` exposes `services()` and no longer
   builds the controller, so `chatmap.app` does not import presentation
   (now enforced by ImportControl, step 4). `ChatListCoordinator` owns list
   state, filter criteria, the state lock, and status labels; the controller
   delegates to it. `ChatMapControllerFactory` was removed. The Builder and
   pass-through methods remain. "Loaded 1 chats." pluralization is preserved.
4. Done (`887591e`): Checkstyle ImportControl
   (`config/checkstyle/import-control.xml`, error severity, production
   sources only) enforces the layer rules: domain imports no other ChatMap
   package; application imports only application and domain; infrastructure
   imports neither presentation nor app; infrastructure.persistence does not
   import application.service; presentation does not import infrastructure;
   app does not import presentation. Chosen over ArchUnit to avoid a new
   dependency; it checks import statements only, not inline fully qualified
   names. `ArchitectureBoundaryTest` keeps only the four checks ImportControl
   cannot express. Each rule was verified to reject a planted violation.

Open: `src/chatmap/anExperiment/Enums.java` (`package anExperiment`),
`src/chatmap/facets/Facets.java` (`package junk`), and
`src/chatmap/util/HandoffWatcher.java` (`package handoff`) declare packages
outside `chatmap` and are excluded from ImportControl by its `path` regex.
Ray decided on 2026-11-28 to keep all three for now; do not delete them.
`HandoffWatcher` is a live tool, not junk: it has the `handoffWatcher` Gradle
run task (`mainClass` `handoff.HandoffWatcher`) and the test
`tst/handoff/HandoffWatcherTestCase.java`. `Enums` has
`tst/anExperiment/EnumsTest.java`. `Facets` has no references. If they are
later moved under `chatmap`, drop the `path` exclusion.

Build note (2026-11-28, cause not confirmed): Gradle repeatedly failed with
"Unable to delete directory" under `build/` and `experiment/build/` while
Gradle 9.1 and wrapper 9.8 daemons were both running. Suspected cause is
cross-daemon directory handles; using one Gradle version consistently should
avoid it.

Ray does not oppose a Gradle multi-project split; the earlier friction was
Gradle+Eclipse integration, not the split itself.

## Current checkpoint and focus (2026-11-04)

- Semantic evaluation is parked after evaluator v3. Ray's local CLI report says
  the isolated repository
  `C:/Users/ray/eclipse-workspace/chatmap-semantic-evaluator-v3-2026-10-20/`
  is complete and independently reverified. Preregistered specification:
  `7396843f76ba05fbdc725724bb8ea03291d5a7b2`; executable freeze:
  `a671e4581ffb0e00c0877ba2604eb8f97247b036`; metadata-only receipt:
  `d0aab8912de6dd9445b33ffeefb472bbb176e061`. These local artifacts were
  reported in the conversation; the GitHub source review has not rerun them.
- Reported verification: B-corpus controls 64/64, focused v3 regressions 88/88,
  v2 safeguards 80/80, v1 regression 286/286, structural/schema 19/19,
  warning checks 7/7, and inventory/provenance 29/29. Matching remains lexical
  and fixture-declared. The B-corpus is development evidence, not blind
  validation or proof of model quality. No new corpus, model run, or evaluator
  v4 is the next action.
- The first small read-only MCP slice is implemented on `master` at `b8cd525`.
  `master`, `origin/master`, and the retained `feature/read-only-mcp` branch
  currently point to that commit (the stale-branch fix from 2026-11-04). It
  exposes only `searchChats`, `readChatMessages`, and `readWorkingContext` over
  stdio; external runtimes still own execution. Semantic extraction, trace
  ingestion, graph UI, A2A productization, scheduling, and native-memory
  synchronization remain outside this slice. Adopted-change detail is in
  `evo.md`; full handoff is
  `handoffs/chatmap-first-read-only-mcp-final-handoff-2026-10-30.md`.
- Test evidence for the slice: isolated synthetic fixture and real MCP protocol
  tests passed; a fresh Codex CLI session used the three tools in four calls and
  correctly cited messages 1002, 2001, and 2002 plus the working-context
  path/hash; the full Gradle gate passed 650 tests with 4 skipped. This proves
  bounded connectivity and supported continuity on the fixture, not semantic
  quality, improvement over a baseline, scalability, or live concurrent-WAL
  behavior.

## Filed evidence (moved from this file on 2026-11-26)

Adopted structural changes are summarized in `evo.md`: the deterministic
substrate, optional model/provider integration and Gemini Takeout import,
durable work continuity and ledger repairs, the bounded A2A adapter, the
read-only MCP slice, governing-instruction consolidation, and the metadata
pilot/validator. Experiment detail stays in these handoffs:

- Parallel ledger recorded run: `handoffs/2026-09-12-CM-parallel-ledger-recorded-run-handoff.md`
- Parallel failure experiment (2026-09-17): `handoffs/2026-09-17-cm-parallel-failure-experiment.md`
- A2A experiment detail: `handoffs/a2a-experiment-findings.md`
- Semantic eval CM-EXP-SEMANTIC-01: `handoffs/chatmap-semantic-evaluation-experiment-handoff-2026-09-13.md`
- Independent audit of that experiment (VERIFIED WITH QUALIFICATIONS): `handoffs/2026-11-26-CM-semantic-eval-audit-archive-handoff.md`
- Semantic refinement 02/03 (stop 7B prompt refinement): `handoffs/chatmap-semantic-refinement-3-final-handoff-2026-10-07.md`
- Semantic stronger-model 04 (14B, strong evidence not production): `handoffs/chatmap-semantic-stronger-model-final-handoff-2026-10-11.md`
- Semantic output contract 05 (frozen three-gate contract): `handoffs/chatmap-semantic-output-contract-final-handoff-2026-10-12.md`
- OpenWorker bounded evaluation (INCONCLUSIVE) and ownership transition to Ray's
  separate, paused OpenWorker project:
  `handoffs/openworker-bounded-evaluation-report-2026-09-14.md`,
  `handoffs/handoff-chatmap-to-openworker-ownership-transition-2026-10-12.md`
- Shell LLM relay experiment: successful, tested, archived externally in
  `rtayek/bin` branch `archive/llm-relay`.

Keep four concepts distinct: subagents (temporary runtime instances launched by
external runtimes), worker definitions (portable Markdown contracts), skills
(reusable capability instructions plus optional scripts), and parallel workflows
(fan-out, isolation, collection, failure handling, fan-in). External runtimes
execute subagents; ChatMap records the work. Stable reusable worker definitions
and skills will probably belong in `dotmdfiles` once their form is established.

## Active Agenda (open)

1. Skills: identify a small useful set, test how each runtime supplies them to
   workers, and distinguish project-specific skills from reusable templates.
2. Portable CLI execution: conduct a bounded, isolated evaluation of Mark
   Pollack's Agent Client as a common Java adapter for Claude Code, Codex,
   Gemini CLI, and possibly Anti-Gravity. Pin one released version, use
   conservative permissions in disposable worktrees, and assess its Business
   Source License, dependency footprint, failure normalization, session
   portability, and trajectory mapping. Recommended investigation only.
3. Caller-chain escalation model. VERIFIED 2026-09-13, no schema change made.
   Findings: (a) caller identity is recorded only via the single
   `workerAssignments.predecessorSessionId` edge plus free-text
   `workerSessions.workerIdentity`; that edge is overloaded (both "who called
   me" and "who I succeed") and cannot represent fan-in. (b) Decision raising is
   recorded, and `escalationBehavior` stores policy, but resolution provenance
   is not modeled (no resolver identity, resolved-at-level, per-decision rows,
   or link back to the raising event), so the model is not queryable today.
   Making it queryable is an architectural change; do not implement without
   Ray's go-ahead.
4. Decide whether to wire `A2aTaskRecorder` into the production path or keep A2A
   recording bounded to the experiment (it now lives in the `:experiment`
   subproject and is exercised only by `ModelRecordingClient` against an
   isolated temporary ChatMap home).
5. Change all filenames to lower case when practical.
6. Investigate real-time capture for the live web-CDP providers (Claude,
   ChatGPT, Gemini web). Today `latestChat()` is a single on-demand snapshot per
   run of `importAllChats`. CDP supports a persistent connection with polling or
   page mutation events using the existing `CdpBrowserConnection`/`CdpPage`
   classes. This is continuity (recording), not an autonomous harness, so it
   does not cross the scheduler/harness line in Deferred -- still an
   investigation, not committed to build.
7. A bounded no-schema provenance experiment may record the governing
   instruction path, SHA-256, and optional Git revision plus one exact skill
   identity, path, SHA-256, and optional version in the existing assignment
   context. Verify database reopen, artifact continuity, successor handoff, and
   exact provenance lookup before proposing normalized skill tables.

## Deferred

- Handoff-watcher provenance, content-hash duplicate detection, explicit queue
  states, Git-checkout move-versus-copy behavior, and fetch/acknowledgement
  policy
- Semantic-preservation tests; existing lifecycle and soak tests validate
  durable structure rather than preservation of meaning
- Worker-lifecycle expansion such as mandatory handoffs before retirement,
  multiple sessions per assignment, and cross-worker queries
- A2A implementation beyond the bounded experiment
- a general scheduler, router, permissions framework, or agent harness
- full semantic-extraction implementation
- embeddings, semantic search, and broad UI redesign
- automated detection of stale ordinary copies deployed from dotmdfiles; this
  remains a dotmdfiles/System deployment concern unless a ChatMap catalog
  experiment later demonstrates a useful continuity role

## Next Action

The incremental inversion is complete; no next step is committed. The three
misplaced source files listed under "Incremental inversion" are kept for now
by Ray's decision.

Parked MCP follow-up: review the completed isolated MCP slice and its final
handoff. The smallest optional follow-up is a separately authorized live-read feasibility test that
first defines backup/concurrency safeguards and observes WAL coordination-file
behavior; no live home has been accessed or authorized here. Before any such
test, consider reducing response duplication and avoiding retrieval of a large
irrelevant message after the needed evidence has already been found. Do not
infer database pagination, lower context cost, semantic quality, or production
readiness from the one synthetic run, and do not expand this adapter into a
scheduler, general harness, semantic extractor, or automatic-memory system.
No new corpus, model run, or evaluator v4 is the next action.
