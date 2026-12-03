# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.topic.v1](https://github.com/Tiinex/docs/blob/e33bd7ebea209203f8ea41e966ec7b51d1c27f1c/.topics/.schemas/core/topic/tiinex.topic.v1.schema.md)
  - Created At: 2026-12-03 14:00:10
  - Trace: [001-transport.trace.md](001-transport.trace.md)
  - Origin:
    - [relative](001-transport.trace.md)
- Current
  - Current Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-03 14:00:18
  - Authors: Forge (ChatGPT)
  - Why: Extract current semantic content from the frozen baseline; independent migration review pending.
  - Summary: Exclusive docking and demand-driven visible parking
  - Status: ready/local

---

# Exclusive docking and demand-driven visible parking

This records the inherited operative design, not a new game-design decision or a claim that the behavior is implemented.

## Decision

- State: inherited rule; migration candidate
- Subject: Exclusive docking and demand-driven visible parking

- An empty safely closed car normally remains visibly parked at the serviced floor indefinitely and can serve another call from there. No timed despawn, deletion of car identity or automatic removal just because a ride completed. Test fixture teardown is not gameplay.
- Only actual competing demand for the same exclusive dock may temporarily remove an empty parked car. Require verified empty manifest and body sweep, safe closed doors, known cell state, safe IDLE and checked world transaction. Keep stable car identity, configuration, tickets and saved state. Do not remove occupied cars or open/unsafe doors.
- Release dock only after complete physical car clearance, not changed logical mode. If an evicted car later needs to revive at an occupied dock, safely retire and actually release the empty old owner first. An active/occupied owner means safe wait, not fake ACK. Avoid permanent DOCK_REVIVAL_WAIT and gratuitously empty shaft; give separate wake/retry and liveness path.
- The user allowed noncolliding cars inside the shaft if real bodies and UI remain valid. V71 BlockDisplay spike was an unapproved method; no visual-only rider support. Shared shaft, exclusive safe dock and genuine body support remain required.

## Basis

D1 §§10, 10.1. Historical v68 Q188/Q190 were FAIL because oracle required all cars PARKED_VISIBLE even when lawful demand-eviction occurred; v69 scoped result corrected this, without proving later reactivation or universal fairness.

## Consequences

Use [durable operation](../architecture/001-4-durable-operation.decision.trace.md) and physical fences; no new persistent car owner. Historical evidence must retain both failures and passes.

## Review Conditions

The semantic migration remains a candidate until independently reviewed against every source clause; no implementation or new product acceptance is implied.

## References

- [HUVUDKRAV.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 373–373.
- [HUVUDKRAV.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 379–382.
- [HUVUDKRAV.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 419–419.
- [HUVUDKRAV.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 439–441.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-transport.trace.md](001-transport.trace.md)
  - Value: iIEYQ3Qgv4pu-CEVvDGq6Yc21LvppQ4AGl3mVDxdXVU

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: tpy_ilEEefigi5K1EhJzClaqoDhx2Z5WbGuM2F4rLTo