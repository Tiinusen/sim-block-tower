# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.topic.v1](https://github.com/Tiinex/docs/blob/e33bd7ebea209203f8ea41e966ec7b51d1c27f1c/.topics/.schemas/core/topic/tiinex.topic.v1.schema.md)
  - Created At: 2026-12-03 13:43:00
  - Trace: [001-tower.trace.md](001-tower.trace.md)
  - Origin:
    - [relative](001-tower.trace.md)
- Current
  - Current Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-03 13:43:05
  - Authors: Forge (ChatGPT)
  - Why: Requalify the unaccepted migration candidate under stable Project ancestry and consolidate historical evidence; prior audit snapshot remains separate.
  - Summary: Global Start and issued Core lifecycle
  - Status: ready/local

---

# Global Start and issued Core lifecycle

This records the inherited operative design, not a new game-design decision or a claim that the behavior is implemented.

## Decision

- State: inherited rule; applicability governed by the shared migration acceptance lineage
- Subject: Global Start and issued Core lifecycle

- Autostart On starts the shared simulation when at least one Core allocation exists and **all** issued allocations are validly placed and registered. Issue all planned shovels before confirming the last registration, or use Off while preparing. With Off, registered towers wait for the host's Start action, and their provisional locations remain movable. Consume a shovel only at activation.
- First Start is durable and idempotent. Lock active tower locations, consume/invalidate their shovels and allow the first Foreman reception/lobby construction; reception staff arrive after completion. Repeated Start or restart must not duplicate economy, calendar events, NPC schedules or work.
- First Start invalidates all still unplaced/unregistered allocations issued during preparation. Remove reachable spent/invalid items from inventories and world entities; inaccessible copies in chunks, chests or logged-out players are removed on access. Old IDs may never register towers later. Safely dismantle any unregistered provisional marker and restore its source block, without scanning or force-loading the whole world.
- After Start, the deployed Core is not a destructible vulnerability: it may be hidden, invisible or removed as an interactive block. Durable server identity, geographic registration, residents, contracts and economy survive its absence. It cannot be picked up and used to move the active tower.

## Basis

D1 §2 steps 5–8. The technical contract keeps a single allocation and activation authority.

## Consequences

Invalidate old IDs independently of reachability of stale physical items. Do not conflate first Start with later tower activation or create duplicated world effects.

## Review Conditions

The [migration acceptance lineage](../verification/001-2-migration-acceptance.condition.trace.md) governs adoption; implementation and product acceptance require separate evidence.

## References

- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 97–103.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-tower.trace.md](001-tower.trace.md)
  - Value: XsMxtbfxxulFhxl4kWyqbLnB-P7tp8MTDhbjxzG4j5c

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: xHczl9qytArU1UAjYouF95V_4Lt1M4h3HTKoz13qhwM