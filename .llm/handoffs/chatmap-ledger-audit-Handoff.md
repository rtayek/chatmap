# ChatMap: harden the ledger for audit — brief for Claude

Decision Ray made Dec 7, 2026 (evening): keep ChatMap, leave semantic
extraction parked, harden the worker-lifecycle ledger for audit. No Muse
import — project work lives in the other LLMs, so there is nothing to
import from Muse.

## What "harden the ledger" means

1. **Tamper-evidence, real not claimed.** The durable worker-lifecycle
   ledger exists, with ledger repairs. A hash-chained SQLite journal /
   audit seam was mapped onto it in the Sep 14, 2026 OpenWorker
   evaluation, but that evaluation's verdict was INCONCLUSIVE: no
   genuine successful run was observed (the local model fabricated
   method names, line numbers, and its own report file). Work: make
   the hash chain verifiable inside ChatMap itself, with a verify
   command that passes on a genuine recorded run. Do not claim
   auditability until that run exists.
2. **An exportable audit report.** Nothing in the current analysis
   describes an audit export a third party can check without running
   the app. Work: produce a deterministic export of ledger entries
   with their hashes and provenance, so an auditor can verify the
   chain from the export alone.
3. **The identity gap.** Two known holes, fix or explicitly scope out:
   - Gemini Takeout identity is openly unverified: one real 16-turn
     conversation validated; filename stability across separate
     exports or accounts not established; direct ZIP input
     unsupported.
   - Caller-chain escalation: the `predecessorSessionId` edge is
     overloaded (caller vs successor), cannot represent fan-in, and
     resolution provenance is not modeled. Making it queryable needs
     Ray's go-ahead.

## Out of scope

- Semantic extraction (parked after evaluator v3; no new corpus,
  model run, or evaluator v4).
- Muse import (decided against, Dec 7).
- Prompt routing ("which LLM should answer this") — out per Ray's
  Nov 26 boundary decision.
- No rewrite. Invert incrementally; the working substrate (import /
  store / search / export, MCP slice, 650 tests) stays.

## Done when

- A genuine recorded run passes hash-chain verification, and the
  verify step is runnable by someone other than the author.
- The audit export verifies standalone, without the app.
- Each identity hole is either closed or written down as an accepted
  limitation, with Ray's sign-off on the accepted ones.

## Sources in the ChatMap workspace

- `files/chatmap-analysis.md` — current state, ledger, identity gaps.
- `files/chatmap-cleanup-plan.md` — Ray's Nov 26 boundary decisions.
- `files/chatmap-handoff-history.md` — Sep 14 OpenWorker verdict.
