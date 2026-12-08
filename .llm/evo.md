---
id: CM-EVO-01
lifecycle: durable
status: active
provenance: git-history
---
# ChatMap Evolution

This document records adopted structural changes in ChatMap. Git history and
archived handoffs preserve detailed chronology and rejected proposals.
`first-principles.md` and `design.md` remain authoritative when this summary
is incomplete.

## Deterministic Conversation Substrate

ChatMap began with a deterministic local workflow:

```text
Import -> Normalize -> Store -> Search -> Organize -> Export
```

SQLite, FTS5, explicit repositories, and JavaFX provide a useful application
without requiring an LLM.

## Semantic-Knowledge Direction

The project purpose expanded from managing transcripts to mining conversations
for durable, connected, reviewable knowledge. Raw conversations remain preserved
as evidence. Semantic extraction, provenance, human acceptance, and keeping
accepted knowledge current are the longer-term direction; they are not yet a
completed subsystem.

## Optional Model and Provider Integration

CLI-history readers, live-web acquisition, and optional LLM prompting were added
around the deterministic core. Model output remains optional and must not become
trusted knowledge merely because transport or execution succeeded.

Gemini Workspace Takeout directory import was added through `importGeminiTakeout`
on the existing transactional import service with a separate `geminiTakeoutJson`
source (commit `73328c6`, 2026-09-10). One real 16-turn conversation passed
isolated import/reimport and raw-turn preservation; direct archive input and
filename identity across separate exports remain unverified. See
`handoffs/handoff-chatmap-gemini-takeout-implementation-2026-09-10.md`.

## Durable Work Continuity

The worker-lifecycle vertical slice added durable assignments, sessions,
transitions, artifacts, semantic handoffs, retirement, and successor chains.
The lifecycle and soak tests prove structural persistence, not preservation of
meaning across handoffs. `handoff.HandoffWatcher` is transport-only: it collects
stable files and does not interpret, route, commit, or update the database.

Durable-ledger repairs adopted on this substrate: caller-owned migration
transactions are protected by a JDBC savepoint that rolls back only migration
work on failure (commit `63a7ad6`, 2026-09-07); strict Ollama response-content
validation (commit `031aba9`, 2026-09-01); archive-staging failure propagation,
which returns partial failure, preserves archived artifacts, and skips the
archive commit (commits `7832eec` and `a56d463`, 2026-09-09); and preservation
of a SQL NULL root predecessor across readback plus an explicit failure report
carrying reason and partial work, now used by the A2A recorder (commit
`c68d433`, 2026-09-11).

Ledger audit hardening (2026-12-07, from `handoffs/chatmap-ledger-audit-Handoff.md`):
the hash chain mapped in the Sep 14 OpenWorker evaluation existed only on paper.
It is now implemented as `ledgerJournal`, with in-app verification
(`ledgerAudit`), a deterministic export, and a standalone shell verifier.
Pre-existing rows are backfilled and marked. Ray accepted the Gemini Takeout
identity gap and the caller-chain escalation gap as written limitations (see
`design.md`, Ledger Audit).

## Bounded A2A Adapter

A bounded A2A experiment proved Agent Card discovery, task states, same-task
continuation, artifacts, a local Ollama-backed worker, and projection into the
existing lifecycle ledger through an isolated ChatMap home. A2A remains an
adapter boundary. ChatMap is a durable ledger and status system, not a general
orchestrator. Successful A2A completion does not establish semantic correctness.
A2A was selected as the agent-to-agent wire protocol, with MCP complementary,
ACP absorbed into A2A, and ANP deferred. The experiment source lives in
`chatmap.a2a.experiment` in the `:experiment` Gradle subproject (see Layering
Inversion below). `A2aTaskRecorder` is tested but exercised
only by `ModelRecordingClient` against an isolated temporary home; wiring it
into the production path is an open decision. Experiment detail:
`handoffs/a2a-experiment-findings.md`.

## Read-Only MCP Slice

A first small read-only MCP slice was adopted on `master` at commit `b8cd525`
(2026-10-30), exposing only `searchChats`, `readChatMessages`, and
`readWorkingContext` over stdio through a dedicated read-only composition path
that does not migrate the database, start providers/models, or initialize file
logging. External runtimes own execution; ChatMap supplies preserved
conversations, selected project context, and provenance. This proves bounded
connectivity and supported continuity on a fixture, not semantic quality or
production readiness. See
`handoffs/chatmap-first-read-only-mcp-final-handoff-2026-10-30.md`.

## Layering Inversion (2026-11)

Four incremental steps made dependencies point inward and gave the layer
rules enforcement. Current facts are in `implementation-notes.md`.

1. Storage-neutral persistence ports (`9522fcc`) and centralized SQLite
   construction (`f2a1579`): application code uses its own storage contracts
   and `StorageException`/`StorageConflictException`; SQLite implements them,
   and connection ownership and repository construction live together.
2. The A2A/Quarkus experiment became the `:experiment` Gradle subproject
   (`1768acb`, `1a2a241`, `f20eff1`), so core carries none of its framework dependencies. Core stayed
   the root project to limit Gradle+Eclipse friction; Ray does not oppose a
   multi-project split as such. Detail:
   `handoffs/chatmap-experiment-subproject-split-handoff-2026-11-26.md`.
3. `ChatMapRuntime` stopped building the presentation controller, and
   `ChatListCoordinator` took sole ownership of chat-list state (`86d30f4`).
   The controller's Builder, pass-through methods, and `ServiceGraph`
   constructor were kept as an acceptable incremental compromise.
4. Checkstyle ImportControl enforces the layer rules (`887591e`), chosen over
   ArchUnit to avoid a new dependency; overlapping source-text checks were
   removed from `ArchitectureBoundaryTest`.

Follow-ups from an independent review through `7d88fe0`: JDBC and SQLite
imports were confined to infrastructure.persistence (`4efc90f`), and an
inherited stale-results race in the chat list was fixed with an operation
monitor rather than a revision counter, with a reproducing concurrency test
(`a7a4d99`). The review recommended pausing broad restructuring.

## Governing-Instruction Consolidation

Client discovery was consolidated to `CLAUDE.md` -> `AGENTS.md` (migrated in
commit `57c85ff`, 2026-09-27; marked complete in commit `fa664b7`,
2026-10-01). `AGENTS.md` carries the shared governing instructions plus
ChatMap's marked project-context section and names additional project documents
when required. The retired five-file discovery chain (`human.md`, `persona.md`,
`.llm/index.md`) is no longer active; a project-owned `.llm/index.md` may later
serve as a knowledge catalog but would not become an automatic instruction hop.
The agent-facing Markdown pilot and the project-memory discovery test (agreement
across Codex, Claude Code, and Anti-Gravity) completed alongside this work.

## Project-Context Metadata Pilot

Project guidance and handoffs were organized under `.llm/`. The pilot separates:

- Markdown bodies: project knowledge and working state
- YAML front matter: metadata intrinsic to one document
- `manifest.json`: repository-wide discovery and validation rules

The existing semantic bodies remain authoritative. The metadata layer must not
compress or replace them. Client-specific entry points remain outside this
pilot. A deterministic read-only validator enforces the manifest's strict
`validation` policy as machine-readable policy, not optional toggles, and
rejects missing or unsupported policy declarations. Duplicated document-path
lists remain an accepted small drift risk for now.
