# Handoff: independent audit of CM-EXP-SEMANTIC-01 evidence (archived)

Date: 2026-11-26 (text moved verbatim from working-context.md during the
2026-11-26 working-context trim; original content dates from 2026-09-13)
From: working-context.md (CM-CTX-01)
To: evidence archive
Status: archived evidence. No code changes.

## Why this exists

The 2026-11-26 working-context trim moved history out of
`.llm/working-context.md`. This audit result had no existing handoff to hold
it, so its text is preserved here verbatim. It relates to
`chatmap-semantic-evaluation-experiment-handoff-2026-09-13.md`
(CM-EXP-SEMANTIC-01).

## Audit result (verbatim)

An independent read-only audit of that experiment's evidence returned
VERIFIED WITH QUALIFICATIONS. It reproduced the scores byte-for-byte,
recomputed and matched the prompt and corpus SHA-256 hashes, confirmed the
7/10 semantic result by manual inspection of all ten fixtures and thirty raw
responses, and confirmed all three runs per case are byte-identical. No LLM
was used in the audit. Qualifications, none of which change the result: the
pre-relaxation scorer is not preserved so the disclosed S06 empty-object fix
cannot be reconstructed from evidence alone (it affects only S06, and format
is 10/10 under the relaxed rule or 9/10 under a strict non-empty-object rule);
raw responses are stored CRLF rather than the LF Ollama emits (content-
faithful, not byte-faithful); and the corpus-hash procedure is not codified in
a preserved script. The next safe action remains REFINE, then rerun the same
frozen corpus. Audit evidence is outside the repository at
`C:\Users\ray\eclipse-workspace\chatmap-semantic-eval-audit-2026-09-13\`.
