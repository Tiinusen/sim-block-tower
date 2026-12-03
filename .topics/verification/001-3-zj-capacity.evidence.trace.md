# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.topic.v1](https://github.com/Tiinex/docs/blob/e33bd7ebea209203f8ea41e966ec7b51d1c27f1c/.topics/.schemas/core/topic/tiinex.topic.v1.schema.md)
  - Created At: 2026-12-03 13:47:16
  - Trace: [001-verification.trace.md](001-verification.trace.md)
  - Origin:
    - [relative](001-verification.trace.md)
- Current
  - Current Schema: [tiinex.evidence.v1](https://github.com/Tiinex/docs/blob/9ef3c2caed38152b1948c93cb45c985786660d91/.topics/.schemas/core/evidence/tiinex.evidence.v1.schema.md)
  - Created At: 2026-12-03 13:48:07
  - Authors: Forge (ChatGPT)
  - Why: Consolidate durable verification or repository semantics without beginning product implementation.
  - Summary: ZJ mixed STANDARD capacity and same-operation resume
  - Status: ready/local

---

# ZJ mixed STANDARD capacity and same-operation resume

## Supported Claim Or Question

- Supported Claim Or Question: Can the ZJ native candidate transport 20 NPCs and one player in a STANDARD cabin, preserve the extra waiting NPC's ticket, and safely resume the same blocked group operation?
- Evidence Role: Accepted bounded native result; establishes the specified loaded integration, not full transport acceptance.

## Provenance

- Known Source: I0.18zj actual Minecraft test; `EVIDENS/I0.18zj-NATIVE-CAPACITY-PASS-original.zip` and `EVIDENS/I0.18zj-NATIVE-CAPACITY-SOURCE.zip` in the [exact I0.18zk baseline](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip); `EVIDENS/I0.18zk-M1.2-VERIFIERING.zip` contains prior independent raw/journal audit and reproduction instructions.
- Preservation Basis: Exact raw and source archives retained in the frozen baseline; current artifact extracts the bounded observed result and proof limits, not a new test.
- Provenance Limits: This migration rechecked archive CRC and SHA-256, not a fresh native run or a fresh journal replay. The accepted prior audit supplies the observed measurements.

## Evidence Material

- native-original
  - Material: [Exact ZJ native raw archive](../../evidence/transport/I0.18zj-NATIVE-CAPACITY-PASS-original.zip), SHA-256 `38390c6c57eaf626f332f7253fd1201fd8d606e830cc8528b9848a24c2e00eb9`.
  - Material Kind: Exact native raw archive with event trace, journal, saved chunks/entities/player and logs.
  - Description: Build/client exit 0, `PASS_M12_SHARED_CAPACITY_SCOPED`, 182 steps plus terminal; 20 NPC riders plus one player and one additional waiting NPC. 21 verified carrier steps, 21 distinct exits, 21 original NPC bodies including overflow, 264/264 client frame/ACK pairs, 1,673/1,673 saved cells across six chunks, 26 verified group operations (702 changed cells), 6/6 saved hashes, seal 318. After nine steps, obstruction held the same operation `e459fe8b-e4d8-3b3f-9683-44ea25b025b2` for 20 Posts without writes; resume preserved tickets, overflow order 22 waiting, 20 NPC exits and one player exit, no cancels or pending group. The measured span was 441 Posts / 22.048 s including deliberate obstruction, median 27 Posts between steps; observed slow/uneven movement remains product feedback.
  - Material Provenance: Original user-exported evidence, retained byte-identically.
  - Material Limits: Only the named native scope; no claim for multiple players, all profiles, actual rejoin, damage recovery or accepted speed.
- exact-source
  - Material: [Exact ZJ tested source](../../evidence/transport/I0.18zj-NATIVE-CAPACITY-SOURCE.zip), SHA-256 `24722af75f1e9188d283e90ad7226e1155bb79addce458417a893ae3403caa54`.
  - Material Kind: Exact tested source package, prior 133/133 source hash match.
  - Description: Reproduce against exact native candidate, not an arbitrary new source.
  - Material Provenance: The source archive is byte-identical to the test package according to `RESULTAT/source-audit.txt` in the verification archive.
  - Material Limits: Source integrity is not behavioral proof by itself.
- independent-audit
  - Material: [Exact independent verification archive](../../evidence/verification/I0.18zk-M1.2-VERIFIERING.zip), SHA-256 `ba001fffb491e74ceeda3126ac83e6a515e03bbebf7e0a44e1af706beffa535d`.
  - Material Kind: Preserved independent journal/raw save verification and reproduction recipe.
  - Description: Relevant members include CapacityJournalAudit.java, CapacitySavedAudit.java, AUDIT-RAW-ZJ.py, RESULTAT/native-journal.log, RESULTAT/native-raw.log and LAS-MIG.md. Replay the original journal only on separate copies (replay adds `job.boot`), compile audit classes against exact core, compare cell/body output with raw chunks and source. This preserves an oracle stronger than terminal PASS.
  - Material Provenance: Prior ZK audit and prior-conversation grounding review; archive CRC/hash rechecked in this migration.
  - Material Limits: Not a new native execution and not general clean rejoin or damage proof.

## Preservation And Fidelity

- Preservation State: Exact original archives retained within the frozen source archive; key observations extracted into this English Evidence record.
- Fidelity Notes: Keep native counts, blocked original ID, measured cadence, extra waiting NPC and acceptance scope together. Preserve actual test source and raw files for independent review.
- Known Losses: No new native replay or live visual observation performed in this migration; no claim of unrecorded conditions. Exact detailed trace is in raw source, not duplicated in this artifact.

## Interpretation Limits

- Does Not Prove: Full M1.2, all profiles, multi-player behavior, intermediate-floor exchange, ordinary rejoin/damage recovery, post-ZK native speed or visual acceptance.
- Must Not Be Treated As: New test order, generalized transport proof, authorization to repeat already accepted scope without a changed question, or proof of complete product.
- Not Yet Used As: Proof of the remaining M1.2 cases or post-ZK cadence.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-verification.trace.md](001-verification.trace.md)
  - Value: SR48KNNBNx5BmwFKfAwJ2KvXRqJ5vU27PbAAwLAJvJc

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: 6uGRjL2zxFx4Sh6Q26JTAHvW0tNVjCKrgmtItZbr5jU