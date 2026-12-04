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
  - Created At: 2026-12-03 14:00:51
  - Authors: Forge (ChatGPT)
  - Why: Requalify the unaccepted migration candidate under stable Project ancestry and consolidate historical evidence; prior audit snapshot remains separate.
  - Summary: Room type, design, classification and custom rooms
  - Status: ready/local

---

# Room type, design, classification and custom rooms

This records the inherited operative design, not a new game-design decision or a claim that the behavior is implemented.

## Decision

- State: inherited rule; applicability governed by the shared migration acceptance lineage
- Subject: Room type, design, classification and custom rooms

- Room type describes function; design describes geometry/furnishings. Classify both marker-purchased and hand-built rooms by size, item category/count, doors, stations, staff position, actual NPC access and queues. Type may permit free/partially locked/fully locked layout (e.g. Cinema animation). Imported designs obey normal protection rules. Allowed variant can be saved and selected from conditional menu; good variants may become defaults without changing type semantics. Custom Room is a separate freely furnished nonbusiness category, not custom Office design; Maintenance normally leaves its contents but may maintain registered shell/openings.
- Classifier reports observations/validation, never deregisters a room, lease or lift. Track planned/building/vacant/leased/operating/paused/damaged/editing states separately while preserving room ID. Temporary valid work openings are not automatic destroyed business. Dirty-cell event collection per room and bounded validation, no per-tick whole-tower scan. RoomRegistry owns identity/edit session/revision, Lease/Key owns explicit termination/return and transfers.
- Open: exact object/count schema, manual-room addressing, variant format/import, locked-design categories and simultaneous/abandoned editor policy.

## Basis

D1 §9; [design tools](../construction/001-2-design-tools.decision.trace.md).

## Consequences

Room commission requires genuine function and access, not visual match alone. Use [offscreen certification](../architecture/001-9-offscreen-certification.decision.trace.md) only within qualified profile acceptance.

## Review Conditions

The [migration acceptance lineage](../verification/001-2-migration-acceptance.condition.trace.md) governs adoption; implementation and product acceptance require separate evidence.

## References

- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 321–351.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-rooms.trace.md](001-rooms.trace.md)
  - Value: 4lzLYCnquB9SuwRkQd_9REvowxH9upT7FWAXcFy9164

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: w_4IfO-k2C8Q5MD1C329v1VOKqP5FawNmES1Xo5nQXw