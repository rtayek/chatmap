---
id: CM-CTX-01
lifecycle: working
status: active
provenance: git-history
---
# ChatMap Working Context

**Updated:** 2026-12-08
**Authority:** current operational state; update or replace this file as work changes

## Purpose

ChatMap imports, preserves, searches, organizes, and exports conversations. Its
long-term purpose is to produce durable semantic knowledge from those
conversations and keep that knowledge current while retaining provenance and
history.

## Ledger audit (2026-12-07)

Ray's decision: keep ChatMap, keep semantic extraction parked, and harden the
worker-lifecycle ledger for audit. Brief:
`handoffs/chatmap-ledger-audit-Handoff.md`. The hash-chained `ledgerJournal`,
`ledgerAudit` verify/export, and `verify-ledger-export.sh` are implemented and
tested. A copy of the live ledger (12 rows, all backfilled) verified in both
the app and the script. The live home itself is untouched until ChatMap next
opens it; that open migrates and backfills the live database. Back it up first
with SQLite online backup or `VACUUM INTO`, not a plain file copy.

Done when met 2026-12-08: a genuine recorded run (isolated home, 44 entries)
passed verification, and Ray verified its export independently. Receipt:
`handoffs/2026-12-08-CM-ledger-genuine-run-receipt-handoff.md`. Artifact
contents are not hashed in the ledger; see the receipt for report hashes.

Open question for Ray: the chain covers only the worker-lifecycle tables. The
original 2026-09-01 concept hashed every prompt and response into one
verifiable timeline; whether chats and messages should join the chain is
undecided.

## Architecture checkpoint (2026-11-28)

The layering inversion and its review follow-ups are complete on `master`;
broad restructuring is paused. History is in `evo.md` (Layering Inversion);
architecture facts, boundary rules, and ImportControl exemptions are in
`implementation-notes.md`.

- `HandoffWatcher`, `Enums`, and `Facets` sit outside `chatmap` and are
  excluded from ImportControl. Ray decided to keep them; do not delete them.
- Build (cause not confirmed): Gradle repeatedly failed with "Unable to delete
  directory" under `build/` while 9.1 and 9.8 daemons both ran. Use one
  Gradle version consistently.

## Parked work

- Semantic evaluation is parked after evaluator v3 (complete and reverified in
  `C:/Users/ray/eclipse-workspace/chatmap-semantic-evaluator-v3-2026-10-20/`;
  commits and counts in `handoffs/chatmap-cold-start-handoff-2026-11-04.md`).
  Matching is lexical; the B-corpus is development evidence, not blind
  validation. No new corpus, model run, or evaluator v4 is planned.
- Read-only MCP slice adopted at `b8cd525`: `searchChats`,
  `readChatMessages`, and `readWorkingContext` over stdio. Any live-read
  follow-up needs separate authorization and backup/WAL safeguards; see
  `handoffs/chatmap-first-read-only-mcp-final-handoff-2026-10-30.md`. Do not
  grow it into a scheduler, harness, extractor, or memory system.

## Filed evidence

Adopted structural changes are summarized in `evo.md`. Experiment detail:

- Parallel ledger recorded run: `handoffs/2026-09-12-CM-parallel-ledger-recorded-run-handoff.md`
- Parallel failure experiment: `handoffs/2026-09-17-cm-parallel-failure-experiment.md`
- A2A experiment: `handoffs/a2a-experiment-findings.md`
- Semantic 01 and its audit: `handoffs/chatmap-semantic-evaluation-experiment-handoff-2026-09-13.md`, `handoffs/2026-11-26-CM-semantic-eval-audit-archive-handoff.md`
- Semantic 02/03, 04, 05: `handoffs/chatmap-semantic-refinement-3-final-handoff-2026-10-07.md`, `handoffs/chatmap-semantic-stronger-model-final-handoff-2026-10-11.md`, `handoffs/chatmap-semantic-output-contract-final-handoff-2026-10-12.md`
- OpenWorker (INCONCLUSIVE; moved to Ray's separate project): `handoffs/openworker-bounded-evaluation-report-2026-09-14.md`, `handoffs/handoff-chatmap-to-openworker-ownership-transition-2026-10-12.md`
- Shell LLM relay: archived in `rtayek/bin` branch `archive/llm-relay`.

Keep distinct: subagents, worker definitions (portable Markdown contracts),
skills, and parallel workflows. External runtimes execute; ChatMap records.
Stable definitions and skills probably belong in `dotmdfiles`.

## Active Agenda (open)

1. Skills: identify a small useful set, test how each runtime supplies them,
   and separate project-specific skills from reusable templates.
2. Evaluate Mark Pollack's Agent Client as a common Java CLI adapter (pinned
   release, disposable worktrees; assess its Business Source License,
   footprint, failure normalization, and session portability). Investigation
   only.
3. Caller-chain escalation: ACCEPTED LIMITATION (Ray, 2026-12-07), deferred
   until after the ledger audit. Findings are in `design.md`, Ledger Audit.
   Making it queryable is architectural; do not implement without Ray.
4. Decide whether `A2aTaskRecorder` gets a production path or stays bounded to
   `:experiment` (today only `ModelRecordingClient`, isolated home).
5. Change all filenames to lower case when practical.
6. Investigate real-time capture for the web-CDP providers via a persistent
   `CdpBrowserConnection`; today `latestChat()` is a one-shot snapshot. This
   is recording, not a harness. Investigation only.
7. A bounded no-schema provenance experiment may record the governing
   instruction path and SHA-256 plus one skill identity and SHA-256 in the
   assignment context, verified across reopen and successor handoff, before
   proposing skill tables.

## Deferred

- Handoff-watcher provenance, duplicate detection, queue states, and
  fetch/acknowledgement policy
- Semantic-preservation tests; worker-lifecycle expansion (mandatory
  handoffs, multiple sessions per assignment, cross-worker queries; today
  `chainFrom` shows only the newest session of a retried assignment)
- A2A beyond the bounded experiment
- a general scheduler, router, permissions framework, or agent harness
- full semantic extraction, embeddings, semantic search, broad UI redesign
- stale-copy detection for dotmdfiles deployments (a dotmdfiles/System concern)

## Next Action

Ledger audit is done; the run's findings are resolved or documented in
design.md. No further work is committed; broad restructuring remains paused.
