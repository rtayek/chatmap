# Receipt: genuine recorded ledger run (CM-LEDGER-GENUINE-01), 2026-12-08

Closes the ledger-audit done-when criterion in
`chatmap-ledger-audit-Handoff.md`: a genuine recorded run passes hash-chain
verification, and someone other than its author verified the export.

- Pinned commit: `868e18ad0ee6e30639d6080e024b951f8943ecbb` (clean tree).
- Run started: 2026-12-08T17:03:14Z.
- Execution: three concurrent read-only Explore subagents (Claude Code), plus a
  coordinator synthesis. The coordinator spot-checked 10 cited file:line
  references against the tree; all matched.
- Recording: `./gradlew parallelLedgerRecord` into an isolated home
  (`tmp/ledger-genuine-run-2026-12-08/home`). The live home was not used.
- Sessions: coordinator 1, workers 2-4 RETIRED, synthesis 5 COMPLETED; no
  failed worker.
- Ledger: 44 entries, all `recorded`, 0 `backfilled`.
- Head hash: `7dd6bd0e6eae6459a21216e7ce13a8305df370be30b7d1fb30a79107ffa9ad18`
- Export SHA-256: `04c1b628cdf57537d3e68dcb06ee6105da270f17ca3e01e28652fe93d1f4709b`
- In-app verification: PASSED, 0 problems. Standalone script: PASSED,
  entries=44, by the author and then independently by Ray.
- Report SHA-256 (the ledger stores artifact paths, not contents):
  - worker-1.md `645cbcce3395b2f0eeb5d893c850fc508dc32a16570d5a0756610e33642a287d`
  - worker-2.md `10b7e73f7d2ae91dd20bbf3cf47a0f622247884d476179ab0ac5c5f1942c5cd8`
  - worker-3.md `b946b834e6ace6439c1341ce05c7ec8978266aa1b861d0873f3101f23f1308b0`
  - synthesis.md `87a59f8ba350280acf82aa068b013259f0b0e99db30f6bb77347fc5f813838de`

Evidence (export, reports, home, local receipt) remains in the gitignored
`tmp/ledger-genuine-run-2026-12-08/`; it is not committed.

The run found one defect, fixed in `926e3e2`: `verify-ledger-export.sh`
dropped a final line without a trailing newline. It did not affect this
export, which ends in a newline.

Other worker findings, open for Ray's review:

- Artifact rows hold path and description, not a content hash.
- `backfillIfEmpty` runs whenever the journal is empty, not only once at the
  migration that adds it; design.md says "backfilled once".
- No test covers fork rejection (UNIQUE `previousHash`) or that a caller's
  connection stays open.
- The standalone script checks the chain only, not row agreement.
- `parallelLedgerRecord` accepts any `--home`; isolation is procedural.
