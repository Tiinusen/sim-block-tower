# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.topic.v1](https://github.com/Tiinex/docs/blob/e33bd7ebea209203f8ea41e966ec7b51d1c27f1c/.topics/.schemas/core/topic/tiinex.topic.v1.schema.md)
  - Created At: 2026-12-03 14:00:49
  - Trace: [001-rooms.trace.md](001-rooms.trace.md)
  - Origin:
    - [relative](001-rooms.trace.md)
- Current
  - Current Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-03 14:29:39
  - Authors: Forge (ChatGPT)
  - Why: Extract current semantic content from the frozen baseline; independent migration review pending.
  - Summary: Room commissioning and materialization
  - Status: ready/local

---

# Room commissioning and materialization

This records the inherited operative design, not a new game-design decision or a claim that the behavior is implemented.

## Decision

- State: inherited rule; migration candidate
- Subject: Room commissioning and materialization

- RoomVolumeReadback.Profile describes section, actual support, air, service, door and route observations and state groups. Require fresh complete observations and canonical bindings; one proof cell or plan fingerprint insufficient. RoomInputBook owns reviewed profiles and latest input/guard. Recipe/Bindings/Digest preserve generation, review/bind/suspend and same-session baseline. Trusted office composition with explicit installation has no legacy fallback; atomic create/commission/bind, no invented facts. Inbox orders original due work, no retroactive income.
- Loaded producer observes world; StoredRoomReader observes saved blocks without loading/writing, with save UUID, journal seal, profile scope/digest and session controls. Saved entity-region reading is separate diagnostic observation, not general absence or custody proof.
- RoomBoundaryWitness and RoomMaterializationBarrier arm local guard before unload, preserve lifecycle/fingerprint and original mutation identities. Rejoin needs actual ENTITY_TICKING, checks bodies/BE/ingress, only original operations and actual readback before release. Seven tested K3 ingress paths are not exhaustive or normal startup acceptance. K3 fixture manipulates only identified own planks.
- OperationalCommissionReceipt is not WorldEffectReceipt. Diagnostic certification and projected-office test seam use synthetic premises. G-U0 remains open; functional offscreen commissioning prohibited until reviewed dependent profile and all gates. Loaded M1 work need not wait for unsafe offscreen activation. Permanent physical blockers require normal safe recovery, not timeout-DONE.

## Basis

IMPLEMENTATION §4; [offscreen certification](../architecture/001-9-offscreen-certification.decision.trace.md), [room function](001-1-function-design.decision.trace.md).

## Consequences

Keep the shared materialization path and distinguish diagnostic certification from product activation; no new room owner or speculative income.

## Review Conditions

The semantic migration remains a candidate until independently reviewed against every source clause; no implementation or new product acceptance is implied.

## References

- [IMPLEMENTATION.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `DOKUMENTATION/IMPLEMENTATION.md`, lines 42–46.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-rooms.trace.md](001-rooms.trace.md)
  - Value: ZTudolu5eCBq-O9C-AlQtEz_SMuLOadbsFBo7JY6sSE

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: UGMsJfEDRHc4nyubXdpT-hsaPFC6Tfkhy5vC7futO_k