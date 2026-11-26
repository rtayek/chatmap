# Handoff: trim ChatMap working-context.md

Date: 2026-11-26
From: Ray (drafted with Claude)
To: ChatMap
Status: short, bounded housekeeping task. No code changes.

## Why

`.llm/working-context.md` (CM-CTX-01) is now about 397 lines. It is meant
to be current operational state, but most of it is September and October
history. A cold-start agent has to load all of it to learn what is current.

## Scope

Edit only these files:

- `.llm/working-context.md`
- `.llm/evo.md` (only for adopted items, see below)
- `.llm/handoffs/` (only to add a pointer target if one is missing)

Do not change source code, tests, build files, AGENTS.md, or other
.llm documents. Do not start any experiment or model run.

## What to do

1. Keep in working-context.md: Purpose, the current checkpoint, the
   Active Agenda, Deferred, and Next Action, with only what an agent needs
   to act now.
2. The section "Earlier implementation and experiment evidence"
   (about lines 62-241) is the main source of length. For each item there:
   - If it is an ADOPTED change (for example the worker lifecycle slice,
     the A2A source on master, the read-only MCP slice), add a short entry
     to `evo.md`. evo.md records adopted evolution only.
   - If it is an experiment result, leave the detail in the handoff that
     already holds it and replace the text here with one line that names
     the handoff file.
   - If no handoff holds it, move the text into a new handoff named
     `2026-11-26-CM-<topic>-archive-handoff.md`, then point to it.
3. Do the same for "Closed Work" and "Worker, Skill, and Parallel Work"
   where they repeat material filed elsewhere.
4. Update the "Updated:" date.

## Rules

- Move, do not delete. Every moved item leaves a one-line pointer.
- Keep dates and commit hashes with anything that moves.
- Do not reword claims. Carry qualifiers verbatim, for example
  "proves connectivity, not semantic quality" and "development evidence,
  not blind validation".
- Plain ASCII markdown. No YAML front matter except what the files
  already have.
- Do not recursively read all handoffs. Open only the ones needed to
  confirm a pointer target exists.

## Acceptance criteria

- [ ] working-context.md is under 120 lines. (Ray may change this target.)
- [ ] Every item removed from working-context.md has a pointer line naming
      the file that now holds it, and that file exists.
- [ ] Every item added to evo.md is an adopted change, with its date and
      commit hash.
- [ ] No qualified claim lost its qualifier. Spot-check at least five
      moved claims against the original in git history.
- [ ] The stale-branch fix from 2026-11-04 is preserved: the MCP slice is
      on master at b8cd525.
- [ ] Next Action still states that no new corpus, model run, or
      evaluator v4 is the next action.
- [ ] Changes are in one commit, message starts with "Trim working context".
- [ ] Report back: new line count, list of pointers added, anything left
      that you were unsure whether to move.

## Not part of this task

- Project-location migration (paused by Ray).
- Removing the committed jars in lib/.
- Real-data testing of the MCP slice.
