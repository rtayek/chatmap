---
id: CM-IMPL-01
lifecycle: working
status: active
provenance: git-history
---
# ChatMap Implementation Notes

This file tracks the current implementation of `design.md`. It changes
freely as libraries, versions, and package layout evolve. `design.md` should
never need to change because of anything in here.

## Architecture

```text
src/chatmap
├── app
│   ├── application bootstrap and composition roots
│   ├── service graph and optional-integration wiring
│   └── serialized background execution, path resolution, and logging bootstrap
├── application
│   ├── model    — import and export transfer models
│   ├── port     — command, export, handoff, import, LLM, persistence, and provider interfaces
│   ├── service  — use cases and orchestration
│   └── support  — shared application logging and locking helpers
├── domain
│   └── chats, projects, tags, prompt routing, and worker-lifecycle model types
├── infrastructure
│   ├── command      — subprocess execution
│   ├── exporter     — Markdown chat and handoff formatters
│   ├── handoff      — filesystem handoff storage
│   ├── importer     — plain-text, Markdown, ChatGPT JSON, and archive readers
│   ├── llm          — Claude, Codex, Antigravity, Ollama, and JShell adapters
│   ├── persistence  — SQLite repositories, transactions, schema, and read-only opening
│   ├── document     — fixed project-document filesystem reads
│   └── provider     — CLI-history and live-web/CDP chat providers
├── metadata             — project-document metadata validation and CLI
└── presentation
    ├── cli  — import, inventory, prompt, handoff, and lifecycle entry points
    ├── mcp  — bounded read-only stdio tools and direct CLI entry point
    └── ui   — JavaFX application, controller, chat-list coordinator, view construction, and UI state
```

`HandoffWatcher` is a transport utility that collects stable handoff files into
an inbox; it does not interpret or route their contents. Its source is
`src/chatmap/util/HandoffWatcher.java` but it declares `package handoff`, run
by the `handoffWatcher` Gradle task. Two other files also declare packages
outside `chatmap`: `src/chatmap/anExperiment/Enums.java` (`anExperiment`) and
`src/chatmap/facets/Facets.java` (`junk`). All three are kept by Ray's
decision.

## Gradle Projects

Core is the root Gradle project. The bounded A2A experiment
(`chatmap.a2a.experiment`: server, clients, recorder, and semantic probe) is
the `:experiment` subproject under `experiment/`, which depends on core's jar;
core's classpath has no Quarkus, A2A, or Jakarta artifacts. Core's `lib/` is
checked in so Eclipse opens core without running Gradle; `experiment/lib/` is
generated, so run `./gradlew eclipse` once after checkout before opening the
experiment in Eclipse.

## Layer Boundaries

Checkstyle ImportControl (`config/checkstyle/import-control.xml`, error
severity, production sources only) enforces:

* domain imports no other ChatMap package
* application imports only application and domain
* infrastructure imports neither presentation nor app
* infrastructure.persistence does not import application.service
* presentation does not import infrastructure
* app (the composition root) does not import presentation
* `java.sql`, `javax.sql`, and `org.sqlite` appear only in
  infrastructure.persistence; the experiment's `A2aTaskRecorder` has a
  class-level exemption for `java.sql.SQLException`

ImportControl checks import statements only, not inline fully qualified names.
The three files outside `chatmap` are excluded by the check's `path` regex.
`ArchitectureBoundaryTest` covers what ImportControl cannot express: the A2A
experiment boundary, JavaFX confinement, the removed `StandardCliBackend`, and
the `LlmResponse` default.

## Chat-List Concurrency

`ChatListCoordinator` owns the chat list and filter criteria. Each querying
operation holds an operation lock from reading the criteria through applying
the results, so a backend-lane refresh cannot overwrite a newer filter. The
inner state lock is never held during a query, so `select` and `snapshot`
never wait behind one. Lock order is operation lock, then repository
connection lock.

## Technology Choices

* Language & Runtime: Java 25 (Gradle 9.8.0, Kotlin DSL)
* UI: JavaFX 25.0.1 (javafx.controls)
* Storage: SQLite (sqlite-jdbc 3.53.2.0)
* Search: SQLite FTS5
* Browser Automation: Chrome DevTools Protocol
* Agent Protocol (`:experiment` only): A2A 1.0 using Java SDK 1.3.0.Final and JSON-RPC
* A2A Server Runtime (`:experiment` only): Quarkus 3.39.1 reference JSON-RPC server
* Model Context Protocol: official Java SDK 2.1.0 (`mcp-core` and
  `mcp-json-jackson2`), stdio transport only
* Quality Assurance: JUnit 5, JaCoCo, Checkstyle, PMD, SpotBugs (`./gradlew check`)

## Storage Details

`messages` stores durable message rows.

`messageFts` is an external-content FTS5 table synchronized by triggers in `schema.sql`.

`ledgerJournal` is the hash-chained journal of worker-lifecycle writes (see
`design.md`, Ledger Audit). `WorkerLifecycleRepository` appends through
`LedgerJournal` inside a `TransactionRunner` unit, so a row write and its entry
commit or roll back together. The payload is the row as canonical JSON:
columns in declared order, with integers as numbers, text as strings, and
nulls as null. Sequence is assigned explicitly; `previousHash` is UNIQUE, so a
concurrent fork fails instead of branching. The table is created only by the
migration, not by `schema.sql`; the migration backfills existing lifecycle rows
only in the run that creates it. Rows written later without the repository
stay unjournaled, and verification reports them. Repository and journal code
never close the caller's connection.

`chatmap.domain.LedgerEntry` defines the export line and hash, and `LedgerChain`
checks the links. `LedgerAuditService` adds the row-agreement check and the
export. Commands:

```text
gradlew.bat ledgerAudit [-Phome=<dir>]                      verify; exit 1 on problems
gradlew.bat ledgerAudit [-Phome=<dir>] -Pexport=<new-file>  export, then verify
sh verify-ledger-export.sh <export-file>                    standalone check
```

The export's first line is `# chatmap ledger export v1`. Each following line has
nine tab-separated fields: sequence, recordedAt, origin, entity, entityId,
operation, previousHash, Base64 payload, entryHash. The entryHash is the SHA-256
of the line's bytes before its final tab. The export is LF-only, and the script
rejects carriage returns.

## Current Implementation

```text
1. Domain model and SQLite storage
2. FTS5 message search with synchronization triggers
3. Plain text, Markdown, ChatGPT JSON, ChatGPT archive (ZIP), and extracted
   Gemini Workspace Takeout directory import (see README.md)
4. Project and tag organization
5. Single-chat Markdown export
6. Deterministic project handoff export
7. JavaFX list/detail, import, search, and export workflow
8. CLI-history acquisition for Claude Code, Codex, and Gemini, plus live-web/CDP
   acquisition for Claude, ChatGPT, and Gemini
9. Optional LLM prompt execution, deterministic routing, summaries, and tags
10. File-based handoff orchestration and collection utilities
11. Durable worker assignments, sessions, lifecycle events, artifacts, semantic
    handoffs, retirement, and successor chains
12. Bounded A2A Agent Card and JSON-RPC server, deterministic and local Ollama
    workers, same-task continuation, isolated lifecycle recording, persisted
    task and text artifacts, and deterministic structured-response acceptance
13. A bounded read-only MCP stdio adapter for project-scoped chat search,
    citable message retrieval, and one explicitly configured working-context
    document
```

## Read-only MCP adapter

`ReadOnlyMcpServerCli` is a separate composition path from normal application
startup. It requires an existing `--home` and positive `--project-id`; an
optional `--project-root` enables only `.llm/working-context.md`. It neither
creates directories nor initializes or migrates the database, changes journal
mode, starts providers or models, or initializes file logging. SQLite opens
with driver read-only and explicit-read-only flags plus connection-local
`query_only`, then validates only the tables, columns, and FTS capability these
reads require. Normal application startup retains its existing initialization
and migration behavior.

The adapter exposes exactly three tools:

* `searchChats`: configured-project prefix-token OR search; query maximum 256
  Unicode code points, default/maximum results 5/10, snippets capped at 600
  code points. Snippets are navigation aids, not message citations.
* `readChatMessages`: configured-project enforcement after chat lookup;
  default/maximum message chunks 5/10; deterministic sequence then message-ID
  order; 12,000 Unicode-code-point text budget. Results identify stored
  normalized text, not original bytes or `rawJson`.
* `readWorkingContext`: fixed relative path only; default/maximum chunk 4,000/
  12,000 Unicode code points; real-path containment rejects escaping links.
  The document is labeled mutable working-state evidence rather than authority.

Message and document cursors are opaque URL-safe Base64 values bound to an
observed SHA-256 content version. A changed version returns `changedSource`
instead of joining chunks from different states. The current search and chat
load seams materialize all matching chats/messages before bounding their MCP
projection; this fixture-proven slice is not database pagination or a
scalability result.

Build the direct launcher with:

```text
gradlew.bat installDist
```

On Windows, connect a client directly so Gradle output cannot enter protocol
stdout:

```text
java -cp "build\install\chatmap\lib\*" chatmap.presentation.mcp.ReadOnlyMcpServerCli --home <existing-home> --project-id <id> [--project-root <project-root>]
```

`readOnlyMcpServer` provides the equivalent Gradle JavaExec entry point for
manual use with `-Pargs="..."`; MCP clients should use the direct launcher.
`readOnlyMcpFixture -Poutput=<new-build-directory>` creates an isolated
synthetic fixture and refuses an existing output path.

## Supported Live Provider & Automation Capabilities

These provider integrations and browser automation tools are supported in the codebase:

* live web readers for Claude, ChatGPT, and Gemini (`Source` values
  `claudeWeb`, `chatGptWeb`, `geminiWeb`)
* browser automation for those readers (Chrome DevTools Protocol)
* CLI-history readers (Claude Code, Codex, Gemini)
* prompt execution against local CLIs, with automatic chat recording
* Claude-generated chat summaries (`chatSummaries`)
* experimental A2A requests through a deterministic worker or local Ollama,
  with opt-in lifecycle recording and one fixed structured semantic probe
