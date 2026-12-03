# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.topic.v1](https://github.com/Tiinex/docs/blob/e33bd7ebea209203f8ea41e966ec7b51d1c27f1c/.topics/.schemas/core/topic/tiinex.topic.v1.schema.md)
  - Created At: 2026-12-03 14:00:10
  - Trace: [001-transport.trace.md](001-transport.trace.md)
  - Origin:
    - [relative](001-transport.trace.md)
- Current
  - Current Schema: [tiinex.evidence.v1](https://github.com/Tiinex/docs/blob/9ef3c2caed38152b1948c93cb45c985786660d91/.topics/.schemas/core/evidence/tiinex.evidence.v1.schema.md)
  - Created At: 2026-12-03 14:48:08
  - Authors: Forge (ChatGPT)
  - Why: Extract current semantic content from the frozen baseline; independent migration review pending.
  - Summary: Current physical transport ports and custody
  - Status: ready/local

---

# Current physical transport ports and custody

## Supported Claim Or Question

- Supported Claim Or Question: Which native behaviors are already present, and which constraints are still candidate-specific?
- Evidence Role: Baseline implementation boundary for later transport work.

## Provenance

- Known Source: IMPLEMENTATION §5 and active source NativeLiftAccess, NativePlayerCarrier; ZJ/ZK scope documented separately.
- Preservation Basis: Exact baseline retained; scoped extraction from the identified source ranges.
- Provenance Limits: Reported historical results or baseline code observations, not a new native execution. Numerical checks do not constitute product acceptance.

## Evidence Material

- baseline-material
  - Material: [Frozen baseline](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip).
  - Material Kind: Source-bound technical evidence and limitations.
  - Description: Scope and observations follow.
    - LiftFleet owns direction/FIFO/manifest/permits/sweeps. Source dock retained until arrival; efficient undock open. STANDING_FEET deck Y−1 and roof Y+3; legacy replay distinct. CabinGeometry three profiles/four directions. Explicit opt-in NativeCabinReadback MATCH is observation, not receipt; StationDoor two iron halves and supports via common CellGroup. Current local 541 cabin/door and 512 passenger checks incl432 setup. Ready FIFO prefix, no head skipping; expired offer requires safe return; ARRIVE requires original receipt chain and closed doors. Partial exit preserves remaining custody and dock reservation.
    - DOCK_LIFECYCLE binds car/action/revision; only empty demand PARKING/RESTORING, fresh door/body/BE/wall support checks, support removed last, verified readback and Fleet commit before release. Same ID revival, no foreign overwrite. U 59 local; Z/ZA native scoped parking/revival. NPC/PLAYER ticket discriminator; allowedPlayer default false; original player UUID/serial, no synthetic NPC or offscreen player ACK, additive replay, distinct PersonRegistry identities. X reverse-order exit candidates retain legitimate occupied slots; actual grounded full-body egress; 523 local incl432 fixture, full occupied egress unresolved.
    - Current shared STANDARD path 21 total, one player, separate column, at least 21 distinct landings. D1 allows multiple players and in-korg overlap; current NativeLiftAccess.mixedOffer/knownCabin limitations are implementation gaps, not general policy. ZJ guidedNpcDoor separate axes max .18/tick, lane center .625 vs .5, 1/64 alignment before depth and 3/16 open leaf, measured Entity.move and whole body/grounding, same controller and grant. ZF–ZI failures and ZJ proof in verification branch.
    - NativePlayerCarrier disposable 64 sessions; Post at most 16 online players. Explicit client module registration and network path. Session nonce/ticket/sequence with actual server and client pose; armed ACK before movement is not physical completion; retry same frame/operation. Rebind only from verified stationary safe body/support and current receipt cursor. Actual reconnect, death/dimension, menu/cancel, unrestricted WASD/jump/sprint and mixed state remain open. NoGravity lifecycle needs recovery. Client-only accessor clears both keyPresses and moveVector; local V45+432 and codec15, not general native stress.
    - ArrivalSources atomically qualifies/adopts person/trip/parking/metro; retain parking return obligation until verified return even after promotion, metro quota per period. Actual ramp/station geometry, provider commuters, alternative source selection and closure/reconfiguration absent.

## Preservation And Fidelity

- Preservation State: Original source, evidence and reference indexes retained in frozen baseline.
- Fidelity Notes: Keep implementation, test scope, normative rules and open gaps separate. Original historical status is not rewritten.
- Known Losses: Detailed trace, exact fixture setup and full code remain in the original material; no new native experiment here.

## Interpretation Limits

- Does Not Prove: All transport profiles, multiple real clients, representative exchange, physical rejoin, unrestricted player motion or native post-ZK cadence.
- Must Not Be Treated As: New acceptance, a requirement change, a duplicate owner, or authorization to implement before migration approval.
- Not Yet Used As: A substitute for independent clause-level migration review.

## References

- [IMPLEMENTATION.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `DOKUMENTATION/IMPLEMENTATION.md`, lines 58–72.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-transport.trace.md](001-transport.trace.md)
  - Value: iIEYQ3Qgv4pu-CEVvDGq6Yc21LvppQ4AGl3mVDxdXVU

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: WTLSzhHV8trIvEv-Ni1YbDPlfrUwk7Zr2rEkMs83tt0