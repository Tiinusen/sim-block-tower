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
  - Created At: 2026-12-03 13:48:07
  - Authors: Forge (ChatGPT)
  - Why: Differentiate historical replay layers and require the precise accepted terminal group scope; bind the new local receipt to exact inputs.
  - Summary: ZJ mixed STANDARD capacity and same-operation resume
  - Status: ready/local

---

# ZJ mixed STANDARD capacity and same-operation resume

## Supported Claim Or Question

- Supported Claim Or Question: Can the ZJ native candidate transport 20 NPCs and one player in a STANDARD cabin, preserve the extra waiting NPC's ticket, and safely resume the same blocked group operation?
- Evidence Role: Accepted bounded native result; establishes the specified loaded integration, not full transport acceptance.

## Provenance

- Known Source: I0.18zj actual Minecraft test; raw archive SHA-256 `38390c6c57eaf626f332f7253fd1201fd8d606e830cc8528b9848a24c2e00eb9`, tested-source archive SHA-256 `24722af75f1e9188d283e90ad7226e1155bb79addce458417a893ae3403caa54`, I0.18zk verification archive SHA-256 `ba001fffb491e74ceeda3126ac83e6a515e03bbebf7e0a44e1af706beffa535d`. These are historical source identities, not repository dependencies.
- Preservation Basis: Compact [native saved witness](../../../experiments/capacity-and-shared-support/evidence/zj/saved-witness/saved-witness-manifest.json), [original journal](../../../experiments/capacity-and-shared-support/evidence/zj/original.journal), [exact frame/ACK identities](../../../experiments/capacity-and-shared-support/evidence/zj/client-frame-ack.json), [source selection](../../../experiments/capacity-and-shared-support/producer/source-manifest.json). Original archives remain temporary review input only.
- Provenance Limits: The earlier migration replay used the compatible frozen I0.18zk JDK21 core; its regenerated cell/body tables matched the archival tables but it was not a byte-complete reconstruction of the ZJ tested source. The later exact-profile replay below uses the identified 133-member ZJ tested source and original oracles. Neither is a new native execution.

## Evidence Material

- native-original
  - Material: [Raw-world audit](../../../experiments/capacity-and-shared-support/evidence/zj/zj-raw.txt), [expected cells](../../../experiments/capacity-and-shared-support/evidence/zj/expected-cells.tsv), [expected bodies](../../../experiments/capacity-and-shared-support/evidence/zj/expected-bodies.tsv).
  - Material Kind: Exact scoped compressed NBT chunk payloads and saved player/identity data; verified journal projection and reduced native trace.
  - Description: Build/client exit 0, `PASS_M12_SHARED_CAPACITY_SCOPED`, 182 steps plus terminal; 20 NPC riders plus one player and one additional waiting NPC. 21 verified carrier steps, 21 distinct exits, 21 original NPC bodies including overflow, 264/264 client frame/ACK pairs matched by identity and sequence in order, 1673/1673 saved cells across six chunks, 26 verified group operations (702 changed cells), 6/6 original saved-file hashes, seal 318. After nine steps, obstruction held the same operation `e459fe8b-e4d8-3b3f-9683-44ea25b025b2` for 20 Posts without writes; resume preserved tickets, overflow order 22 waiting, 20 NPC exits and one player exit, no cancels or pending group. The measured span was 441 Posts / 22.048 s including deliberate obstruction, median 27 Posts between steps; observed slow/uneven movement remains product feedback.
  - Material Provenance: Original scoped bytes extracted from the verified native export; [original tested-source hash list](../../../experiments/capacity-and-shared-support/evidence/zj/tested-source-hashes.txt) and [original saved-file hash list](../../../experiments/capacity-and-shared-support/evidence/zj/original-saved-hashes.txt) identify the source run.
  - Material Limits: Only the named native scope; no claim for multiple players, all profiles, actual rejoin, damage recovery or accepted speed.
- independent-audit
  - Material: [Journal replay](../../../experiments/capacity-and-shared-support/evidence/zj/zj-replay.txt), [saved projection audit](../../../experiments/capacity-and-shared-support/evidence/zj/zj-saved.txt), [audit sources](../../../experiments/capacity-and-shared-support/source-manifest.json).
  - Material Kind: Re-executed independent journal/raw save verification and preserved reproduction method.
  - Description: Replay original journal only on separate copies (replay adds `job.boot`), compile audit classes against compatible core, compare cell/body output with raw chunks and source. This oracle is stronger than terminal PASS. The [standalone preserved-witness checker](../../../experiments/capacity-and-shared-support/checks/verify-preserved-witnesses.py) checks seven historical native saved-state scopes without opening any original ZIP: 57 manifest entries, 7981 cell comparisons (7980 matches plus the expected ZI mismatch), original ZJ body/exit identities and all 264 retained ACK pairs, plus the K3 uncorrelated entity. This is a saved-state witness check, not full source or journal replay. Original full archive not needed to interpret these observations; the historical full-source/ZIP-oriented audit script is retained as a recipe and not the archive-independent replay below.
  - Material Limits: Not a new native execution and not general clean rejoin or damage proof.

- archive-independent-domain-replay
  - Material: [Exact ZJ tested source](../../../experiments/capacity-and-shared-support/checks/zj-independent/tested-source-manifest.json), [journal/source/oracle binding](../../../experiments/capacity-and-shared-support/checks/zj-independent/replay-manifest.json), [runner](../../../experiments/capacity-and-shared-support/checks/zj-independent/replay.py), [original trace](../../../experiments/capacity-and-shared-support/evidence/zj/original-trace.tsv), [Forge replay receipt](../../../experiments/preserved/adapter-model-fixtures/negative-controls/observations.json).
  - Material Kind: Original journal and actual retained NBT independently compared using exact identified ZJ source (133/133), original CapacityJournalAudit and CapacitySavedAudit from the ZK verification package; no original ZIP or cached expected-state tables used as replay input.
  - Description: `make test EXPERIMENT=zj-independent` compiles the original oracles, derives cells and body/arrival identities afresh on disposable journal copies, compares 1673 derived physical cells to original compressed Minecraft chunk payloads, confirms exact save marker/seal 318, 21 original NPCs, 21 distinct traced exits, same original blocked-operation resume, 26 verified groups, 702 changed cells and one waiting overflow. This replay passed. The strengthened supplemental wrapper explicitly requires sequence 318, 26 total/verified groups, 702 changed cells, no OTHER_GROUP and no other pending groups; the original Java oracle sources are unchanged. A new [scoped execution receipt](../../../experiments/capacity-and-shared-support/checks/zj-independent/terminal-replay-receipt.json) binds the updated runner, tested-source and replay manifests, runtime and actual terminal observations. Use `python3 -B scripts/check_replay_receipt.py --receipt experiments/capacity-and-shared-support/checks/zj-independent/terminal-replay-receipt.json` to check applicability including the recursively bound source, oracle and witness inputs. Changed or missing inputs are not covered by the old PASS. The earlier aggregate receipt remains historical after this wrapper change, not a new failure of the original evidence. The original journal remains unchanged. The older scoped witness checker is a cheaper check, not the domain journal replay path.
  - Material Limits: Scoped original chunk payloads and player/marker NBT, not whole original region files or new native execution. Client ACK scope remains the earlier retained frame/ACK evidence. No broadened acceptance or external reviewer approval.

## Preservation And Fidelity

- Preservation State: Exact original scoped journal, region chunk payloads, player/identity data, tested-source hashes and selected experiment producer are preserved. Whole world terrain, redundant routine logs and a duplicate production tree are not required for this bounded saved-state evidence.
- Fidelity Notes: Keep native counts, blocked original ID, measured cadence, extra waiting NPC and acceptance scope together. Exact compressed chunk payloads are not complete region files. The manifest identifies original region hash and member, chunk coordinates and witness hash.
- Known Losses: Complete historical regions, detailed trace outside retained scopes, and exact old full production tree are not reconstructed by this reduction. No new native replay or live visual observation was performed.

## Interpretation Limits

- Does Not Prove: Full M1.2, all profiles, multi-player behavior, intermediate-floor exchange, ordinary rejoin/damage recovery, post-ZK native speed or visual acceptance.
- Must Not Be Treated As: New test order, generalized transport proof, authorization to repeat already accepted scope without a changed question, or proof of complete product.
- Not Yet Used As: Proof of the remaining M1.2 cases or post-ZK cadence.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-verification.trace.md](../../specification/verification/001-verification.trace.md)
  - Value: cBsr__rKKm43Tt0X1MHIFjiqBvqlKK6avS0zEofdcmw

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: N1_UxP3dkMKoWp0Q02CUS4a86lzgVK8kGyUM-us8_7s