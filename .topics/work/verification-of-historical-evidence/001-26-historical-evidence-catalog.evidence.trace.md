# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.topic.v1](https://github.com/Tiinex/docs/blob/e33bd7ebea209203f8ea41e966ec7b51d1c27f1c/.topics/.schemas/core/topic/tiinex.topic.v1.schema.md)
  - Created At: 2026-12-03 13:47:16
  - Trace: [001-verification.trace.md](../../specification/verification/001-verification.trace.md)
  - Origin:
    - [relative](../../specification/verification/001-verification.trace.md)
- Current
  - Current Schema: [tiinex.evidence.v1](https://github.com/Tiinex/docs/blob/9ef3c2caed38152b1948c93cb45c985786660d91/.topics/.schemas/core/evidence/tiinex.evidence.v1.schema.md)
  - Created At: 2026-12-03 15:38:30
  - Authors: Forge (ChatGPT)
  - Why: Record exact experiment-variant preservation and archive-independent reconstruction without promoting historical tests into current product acceptance.
  - Summary: Historical raw archive scope and source recovery
  - Status: ready/local

---

# Historical raw archive scope and source recovery

## Supported Claim Or Question

- Supported Claim Or Question: Which actual historical raw exports remain recoverable, and what does preservation establish?
- Evidence Role: Archive integrity and exact index provenance; not a new runtime or raw terminal recount.

## Provenance

- Known Source: Frozen raw archive index and original historical evidence register; all 54 indexed local archives re-read and verified for bytes, SHA-256 and CRC in this migration batch.
- Preservation Basis: Scoped extraction from the identified historical source ranges; original inputs are retained temporarily during review.
- Provenance Limits: Reported historical results or baseline code observations, not a new native execution. Numerical checks do not constitute product acceptance.

## Evidence Material

- baseline-material
  - Material: [A3 v53 example](../../../experiments/world-npc-contracts/evidence/a3-history/v53-run1.json), [guided v75.1 example](../../../experiments/guided-lift/evidence/historical/v75.1-pass.json), [producer manifest](../../../experiments/world-npc-contracts/variants/producer-deltas/source-manifest.json).
  - Material Kind: Producer-aware reduced observations and source provenance.
  - Description: Scope and observations follow.
    - Checked 54/54 local indexed raw ZIPs against the exact size and SHA-256; every ZIP CRC passed. The index reports 529 result rows, 517 sum of per-archive unique run/suite/test counts, 7 duplicate keys, 0 conflicting keys, and 54 suite_complete rows. Independently reopened the exact ZIP member and source line for each of the 583 raw-register rows and compared the parsed JSON event: 583/583 matched (529 result and 54 suite_complete rows, zero mismatches). This confirms the indexed events, not exhaustive event extraction, correctness of the oracle, distinct project features or a product success rate. Historical result rows and original paths remain in exact `DOKUMENTATION/SPARBARHET/raw-register.csv`; use reduced domain observations for actual scenario questions. The migration inventory identified 601 byte-unique JSONL members with 611208 source rows across 175143213 bytes. The 75 reduced JSON reports preserve 10772 selected row occurrences, including 693 result, 76 suite_complete, 527 fixture_cleanup, 517 stage_metrics and 385 provisional_result rows. Coverage and retained fields were checked against original member SHA-256 and exact source rows. These totals count observations, not distinct accepted scenarios; 54 indexed archives remain a narrower historical register scope. Do not aggregate status prefixes as all-native PASS: model-only/NOT_RUN/non-FAIL-prefix error codes also occur.
    - The historical A3 result index `A1.2-A3-HISTORISKA-RESULTATRADER.csv` (SHA-256 `0865b859c27c9c1f56fb4d38bf7fc8a8b0e7b84722d53c77c40372fb7365d7e8`) contains 386 distinct source-row identities from 46 raw archives: 248 PASS_LABEL, 114 NON_PASS_STATUS and 24 UNVERIFIED_OR_INCONCLUSIVE. All 386 match the reduced records by archive, exact event member SHA, row, run, suite, test, status and scope. No separate permanent result index is needed. Domain interpretations belong to [body/walk](001-15-body-and-walk.evidence.trace.md), [historical scaffold](../../specification/construction/001-9-historical-scaffold.evidence.trace.md), [queue/fleet](../../specification/transport/001-9-historical-queue-and-fleet.evidence.trace.md), [physical approach](../../specification/transport/001-11-physical-approach-counterexamples.evidence.trace.md), [intermediate exchange oracle discipline](001-18-intermediate-exchange-recipes.evidence.trace.md) (physical history is in queue/fleet) and [guided transport](001-8-historical-guided-transport.evidence.trace.md). Do not reinterpret original negative results on later pass.
    - `chunk_deterministic_reference.py` is a pure Python model, not actual chunk unload. `v53_two_runtime_runs.py` compares two preserved real exports offline, not another native run. Loaded vs not rendered vs truly unloaded must be verified by actual server event, no unintended force-load; compare released IDs, stop sequence, passenger/job state, cash and logical time with same seed; reconcile before expose, keep original IDs/no duplicates and real players. If actual unload is absent the result is INCONCLUSIVE. See [chunk method](../../specification/verification/001-5-chunk-method-gates.condition.trace.md).
    - R9 requires positive outcome, explicit negative protection and normal scenario cleanup, with scenario/version/run identity, actual server ticks, exact result, before/after, foreign edits, exceptions, health/UUID/AABB. Build and inconclusive fixture are not PASS; emergency cleanup does not prove egress. Historical Windows runner timing (~10s first scenario, ~1s inter-case/export shutdown) is a reusable launcher example, not product timing. Preserve original failures and log suite mismatch instead of suppressing export. Current [test discipline](../../specification/verification/001-1-test-discipline.decision.trace.md) and [reference recovery](../../specification/engineering/001-7-historical-reference-recovery.decision.trace.md) control reuse. Old A3 v1–14 and early A0/A1/A2 text history is not automatically locally complete raw proof; recover exact available originals before a stronger claim.

- historical-test-source-variants
  - Material: [World/NPC](../../../experiments/world-npc-contracts/historical-test-variants/source-manifest.json), [capacity and shared support](../../../experiments/capacity-and-shared-support/historical-test-variants/source-manifest.json), [chunk/treasury](../../../experiments/chunk-treasury-method/historical-test-variants/source-manifest.json), [chunk boundary](../../../experiments/preserved/chunk-boundary-audit/historical-test-variants/source-manifest.json), [foundation regression](../../../experiments/preserved/foundation-regression/historical-test-variants/source-manifest.json), [native foundation probe](../../../experiments/preserved/foundation-native-probe/historical-test-variants/source-manifest.json), [PoC recipes](../../../experiments/preserved/poc-recipes/historical-test-variants/source-manifest.json).
  - Material Kind: Exact historical test source versions, retained for investigation and reproducibility, not a normative backlog.
  - Description: 314 additional source identities (246 historic test sources and 68 experimental producer variants) retain 143 complete files and 171 direct deltas against exact retained bases. The 5927151 original bytes are represented by 2069080 payload bytes plus source manifests. `make verify-migration` reconstructs and verifies all 314 source hashes and lengths without original ZIPs, in addition to the earlier 93 historical source identity checks. Some versions depend on historical or deferred core/API inputs; this does not assert standalone compilation or execution. Old test constants and assertions are not current game rules. Distinct test versions are retained to preserve their actual assumptions and negative oracles; consolidate compatible tests during separately authorized source consolidation, not by indiscriminately treating all historical variants as active tests.

## Preservation And Fidelity

- Preservation State: All inventoried unique JSONL members now have reduced evidence under their experiment owner; exact source and selected deltas preserved where established. The [producer manifest](../../../experiments/world-npc-contracts/variants/producer-deltas/source-manifest.json) now contains 46 exact class variants; 15 additional known variants use 381303 retained bytes instead of 1031001 complete source bytes. `make test EXPERIMENT=transport-history` reconstructs and checks all 46 hashes, 32 v69 Java members and 48 observation pointers with maximum delta depth two; source fidelity is not native execution and missing exact producers are still explicitly marked. Original archives and temporary indexes remain review inputs until semantic disposition is complete. In addition, 246 byte-unique binary journals/checkpoints (103414 frames and 170423 events) pass original SBT2 frame/checksum/sequence validation; [frame observations](../../../experiments/preserved/compatibility-fixtures/evidence/journal-frame-observations.json) are format evidence, not domain replay. 73 unique TSVs preserve 25908 original rows by exact tables, state transitions and boundary samples; see [capacity](../../../experiments/capacity-and-shared-support/evidence/historical-tsv-observations.json) and [chunk](../../../experiments/preserved/chunk-boundary-audit/evidence/historical-tsv-observations.json). 637 distinct log files (181828 text rows) now have verified exact-row selections, deduplicated stage and diagnostic tables, packet count/imbalance and sampled phase evidence under capacity, chunk, world/NPC and preserved historical test logs. Log reduction is not certification of every contained test or complete semantic closure. Scoped physical saved-state witness checks now run without archives via `make test EXPERIMENT=preserved-witnesses`: eighteen historical runs, 13937 distinct scoped phase/cell comparisons (13936 matches and one expected ZI mismatch). All 41 byte-unique original region-file hashes have scoped witness provenance; complete original region bytes are not retained. The r7 original auditor made 2520 sampled comparisons, counted here as 1008 distinct phase/cell pairs; r10a and r10b contribute 504 and 252 sealed cells plus two separately verified pending r10b roof cells. Includes R/S/T body identity and grounding, Z/ZA saved player and NPC flags with 98 retained ZA ACK tuples, eight earlier K3 saved scope digests and r10c/r10d scoped entity identity checks. Original auditor replays are separate from this offline witness verification; unselected chunks within the original regions are not preserved, and remaining source families still need final semantic disposition. Seventy byte-unique historic regression text reports (42 Foundation, 25 PoC, three other) contain 11392 line occurrences and 1003825 source bytes. Their exact UTF-8 line dictionaries and ordered row IDs reconstruct every report byte-for-byte, verified against original member SHA-256 and length; retained JSON totals 236100 bytes. See [Foundation](../../../experiments/preserved/foundation-regression/evidence/regression-transcripts.json), [PoC](../../../experiments/preserved/poc-recipes/evidence/regression-transcripts.json) and [other reports](../../../experiments/preserved/historical-test-logs/evidence/regression-transcripts.json). `make test EXPERIMENT=preserved-resources` verifies these without original archives. These are already condensed historical transcripts, not additional raw native events or new product PASS.
- Fidelity Notes: Keep implementation, test scope, normative rules and open gaps separate. Original historical status is not rewritten.
- Known Losses: Routine intermediate events are represented by counts; repetitive critical observations may be represented by first/last samples. Exact complete trace and all historical producer versions are not reconstructed by this reduction. No new native execution.

## Interpretation Limits

- Does Not Prove: Full independent raw event replay, correctness of every historical oracle, current native acceptance, a count of distinct verified product features, complete external historical availability.
- Must Not Be Treated As: New acceptance, a requirement change, a duplicate owner, or authorization to implement before migration approval.
- Not Yet Used As: A substitute for independent clause-level migration review.

## References

- `BEVISREGISTER-ALLA-RAEXPORTER.md` (historical source locator) — archive member `REFERENSER/RECEPTUNDERLAG/D1-BASLINJE/BEVISREGISTER-ALLA-RAEXPORTER.md`, lines 59–190.
- `TEKNISKA-RECEPT-FRAN-VERKLIGA-TESTER.md` (historical source locator) — archive member `REFERENSER/RECEPTUNDERLAG/D1-BASLINJE/TEKNISKA-RECEPT-FRAN-VERKLIGA-TESTER.md`, lines 240–263.
- `README-TESTNIVAER.md` (historical source locator) — archive member `REFERENSER/RECEPTUNDERLAG/KONTRAKTVERIFIERING/README-TESTNIVAER.md`, lines 1–5.
- `raw-archive-index.csv` (historical source locator) — archive member `DOKUMENTATION/SPARBARHET/raw-archive-index.csv`, lines 1–55.
- `raw-register.csv` (historical source locator) — archive member `DOKUMENTATION/SPARBARHET/raw-register.csv`, lines 1–584.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-verification.trace.md](../../specification/verification/001-verification.trace.md)
  - Value: cBsr__rKKm43Tt0X1MHIFjiqBvqlKK6avS0zEofdcmw

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: A0swGfmNsNLa2gJpiUOENMW9xbnIEex6f6m7wZQTtkg