# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.handoff.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/coordination/handoff/tiinex.handoff.v1.schema.md)
  - Created At: 2026-12-07 11:21:38
  - Trace: [002-1-1-1-2-forge-to-sigma-mobility-playtest.handoff.trace.md](002-1-1-1-2-forge-to-sigma-mobility-playtest.handoff.trace.md)
  - Origin:
    - [relative](002-1-1-1-2-forge-to-sigma-mobility-playtest.handoff.trace.md)
- Current
  - Current Schema: [tiinex.evidence.v1](https://github.com/Tiinex/docs/blob/9ef3c2caed38152b1948c93cb45c985786660d91/.topics/.schemas/core/evidence/tiinex.evidence.v1.schema.md)
  - Created At: 2026-12-07 11:44:26
  - Authors: Forge (ChatGPT)
  - Why: Preserve observed native result and changed acceptance boundary before handover
  - Summary: Native scoped capacity return, interactive witness rejection and Sigma product feedback
  - Status: ready/local

---

# Sigma native mobility return — partial technical success, product rejection

## Supported Claim Or Question
- Supported Claim Or Question: What actually happened when Sigma executed the previously handed-off mobility-response diagnostic, and does it establish a playable product experience?
- Evidence Role: Original native operator return plus actual human feedback and local read-only replay; a negative product disposition, not candidate promotion.

## Provenance
- Known Source: [Exact preceding Handoff](002-1-1-1-2-forge-to-sigma-mobility-playtest.handoff.trace.md), original returned `SBT-ACTIVATION-LATEST(20261207-113032).zip` SHA-256 `6ff9ae45a128e9fe07287f6863dfd7ddab84894b4746059aaac57efc8f9a1ef1`, Sigma's direct observations on 2026-12-07 and three screenshots of the interactive boot.
- Preservation Basis: Original ZIP passes CRC; exact receipt SHA-256 `31fa319d2192a1d536f3fc32f8c327623adc87a08e83b4e77e016fc495c6dafc`. Capacity console `27250b8ac03d112ebff3d24b4f0564dd8897dbd6cc5e5a8cc945024222a2ca71`, interactive console `60ff2474f8f9b6598331bc5c746e253904640ed9913279fd84c97a7a471037a1`; original checked journals `0c307c40b8a92d10ad24047b3527210a27baf2d32aed6184fb194fe862c9ccc1` and `8306ecb22cd034afc4c1f6057fea867cbdb1bc7d11246b50d4ffcbae838419c8`. Archive kept separately by Sigma; do not copy it, screenshots or raw logs into Git. Returned recipe `mobility-response` SHA-256 `b972c8de8afb1892ed9a4f4472bd38cae483943bc027b35cc2bde8306ee48a7a`, explicitly `DISPOSABLE_TEST_ONLY_NOT_ACTIVE_PRODUCT`. Three arms ran and clients exited normally; host receipt nevertheless BLOCKED_OR_FAILED.
- Provenance Limits: Human observations are direct reports, not a visual frame analysis. Read-only replay verified journal structure and original independent interactive witness; held PASS reported by native receipt, not a fresh independent Java capacity replay in this turn. No new native execution, no source landing.

## Evidence Material
- capacity
  - Material: Original receipt and `native-capacity-held` members of the returned archive.
  - Material Kind: Actual Minecraft diagnostic result.
  - Description: Seed collected; automatic capacity arm SCOPED_PROBE_PASS, original 21-person manifest (one player and 20 NPCs) and overflow, transport terminal PASS_M12_SHARED_CAPACITY_SCOPED; checked journal 470 frames. Not general multiplayer, complete shared access or product acceptance.
- interactive
  - Material: Actual `native-mobility-playtest` events, console and checked journal, plus Sigma feedback.
  - Material Kind: Actual diagnostic with two human-directed trips and failed independent witness.
  - Description: Terminal says PLAYTEST_ROUND_TRIP_COLLECTED, rides=2 UP/DOWN, exit0. Receipt arm FAILED_OR_INCOMPLETE, audit_error Physical EXIT observation disagrees. Local rerun of unmodified Python raw_boundaries and interactive_witness reproduces that rejection on 2850 checked frames. Original player orders 13/14 had committed lift.player.exit.v1 at sequences 739/990 and near landing x1042,z1041 at y-55/-60. Observed full body in cell, gravityFence=false but ground=false in both EXIT observations (revisions 55/68); do not change the oracle to pass or infer unsupported safety. Reconcile collision/support/ground settling and release with actual native samples before deciding whether guard or observer is incorrect. Twelve NPC physical EXIT observations correspond to two trips each; no claim independent interactive acceptance. No repeat requested.
- cadence
  - Material: Exact native consoles, SBT_CARRIER_STEP, SBT_CARRIER_PLAN, SBT_PLAYER_FRAME/ACK_WAIT/RETRY/ACK and SBT_CLIENT_CARRIER_PENDING/RETRY.
  - Material Kind: Observed native directional latency and original identity-linked example.
  - Description: Held revision29 21 APPLIED steps. Departure intervals 4,2,4,2,4,2,4 Posts; vertical 2,28,2,4,2 (deliberate obstruction); arrival 4 then seven times14. Interactive NPC-only revision14 arrival 4,2,4,2,4,2,4,2; player-containing revision53 arrival 4 then seven times14. Historical 26-Post asymmetry improved but not removed. Held seq74 carrier effect post1471, serverMatch=true/clientMatch=false then both false at1472; client same-frame retry observed=true after2 client ticks, serverMatch=false/clientMatch=true at1473; server retransmit1483; accepted ACK1484; next carrier effect1485. Eight held arrival retransmissions; all eight client retries reported observed=true. Interactive log has 17 local pending/retry successes and 21 total server retry markers (not all necessarily arrival). Actual server/client disagreement is a discriminating remaining mechanism; exact packet ordering/movement reconciliation cause not yet proved. Do not remove dual actual-pose guard, assume Posts always equal wall time, or add speed constants as a substitute.
- human-disposition
  - Material: Sigma direct 2026-12-07 return and screenshots.
  - Material Kind: Experienced quality and explicit product/workflow direction.
  - Description: First boot of substance repeated automatic suite, second restart allowed free control. Dock approach still slow. No actual yellow call button or selectable destination; iron pad is experiment-only control, debug chat, finite six-minute fixture and thin two-floor experience not acceptable final product playtest. Sigma rejects calling this a product playtest. User asks that Test be automatic via Ctrl+Shift+V, Play and Playtest via Ctrl+Shift+B using main code; Playtest can initialize a scenario only, no routine debug/evidence export unless explicit debug mode or crash. Multiple floors, multiple rooms, all lift types, distributed stations and stairs/transfers, free Chaos Monkey at final acceptance. The old estimated 3–5 turns only reached an interactive diagnostic and does not satisfy the clarified actual product target. Re-estimate before further implementation.

## Preservation And Fidelity
- Preservation State: Original native archive identified by exact hash, not duplicated in Workspace; previous candidate recipes and history retained unmodified. Human rejection and machine failure both preserved.
- Fidelity Notes: Original native terminal and host disposition intentionally distinguished. Ground field discrepancy reported as an unresolved evidence/physical boundary, not a presumed observer false negative.
- Known Losses: No new native measurements, no rendered frame timing, no independent dedicated-server/multiplayer proof or general NPC onward-travel handoff. Source archive retrieval depends on retaining the exact returned ZIP.

## Interpretation Limits
- Does Not Prove: Full mobility, safe complete grounded release, resolved cadence, real product activation, milestone or release acceptance.
- Must Not Be Treated As: Permission to land four experimental after-images, rerun the same diagnostic for Sigma, relax safety, or erase original negative evidence.
- Not Yet Used As: A completed product playtest or closure receipt.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [002-1-1-1-2-forge-to-sigma-mobility-playtest.handoff.trace.md](002-1-1-1-2-forge-to-sigma-mobility-playtest.handoff.trace.md)
  - Value: glOUQvDOCP7VrZ34uDS1X6GZbANxKfHHpClMHxYiT_g

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: 8FmeYXNQMyn3ZlUjuxQDgKvnuoVt4BkoX95i3AaKkNA