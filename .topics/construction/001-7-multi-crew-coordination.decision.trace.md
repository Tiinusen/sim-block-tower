# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.topic.v1](https://github.com/Tiinex/docs/blob/e33bd7ebea209203f8ea41e966ec7b51d1c27f1c/.topics/.schemas/core/topic/tiinex.topic.v1.schema.md)
  - Created At: 2026-12-03 14:00:29
  - Trace: [001-construction.trace.md](001-construction.trace.md)
  - Origin:
    - [relative](001-construction.trace.md)
- Current
  - Current Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-03 14:41:27
  - Authors: Forge (ChatGPT)
  - Why: Requalify the unaccepted migration candidate under stable Project ancestry and consolidate historical evidence; prior audit snapshot remains separate.
  - Summary: Multiple crews and safe retreat coordination
  - Status: ready/local

---

# Multiple crews and safe retreat coordination

This records the inherited operative design, not a new game-design decision or a claim that the behavior is implemented.

## Decision

- State: inherited rule; applicability governed by the shared migration acceptance lineage
- Subject: Multiple crews and safe retreat coordination

- WorkTeamId, TaskId, TowerId, PlanRevision and worker generation identify every crew mandate. Separate paid jobs share one spatial/workstep/route/scaffold coordinator; no second AI, cross-tower reassignment from proximity or worker cleanup of someone else's support. Keep actual world/dimension/owner bound from purchase through physical receipt; F0 from verified ground/Core, not player Y.
- Reserve safe target AND retreat using actual support, other crews' unfinished solid/AIR cells and upcoming cabin/door sweep. Avoid same body goal, blocking others' only exit and future solid occupancy. Represent BLOCKED_CREW/ACCESS, WAITING_FOR_SCAFFOLD/LIFT_ACCESS/UNLOADED_WORLD, SUPERSEDED. Shared JIT scaffold requires current users/return-route leases; display-only flight marker cannot prove support. See [support](001-5-temporary-support.decision.trace.md) and [wait cycles](../architecture/001-13-1-wait-for-cycles.decision.trace.md).
- Acceptance: adjacent workers, retreat vs other next solid cell, opposite directions in 1-tile corridor, 3-crew cyclic workspots, demolishing occupied floor, shared support first completion, glass edge/gap/up/down and cleanup, active lift vs builder, unload/restart, worker A near tower B. Additional dimension/tower cases: simultaneous paid orders, overlapping parcel refusal, same BlockPos different dimensions, wrong-tower scaffold/queue, simultaneous rejoin, explicitly authorized intertower security/manager trip with separate receipts. These are condition scopes, not claims all passed. A1.1 multi-crew product scope unrun; ZK local shared support only.
- Earlier lexicographic dimension/tower/zone ordering is subordinate to A1.12 canonical physical key ordering; tower ownership is metadata, not physical namespace. R7.78/79 BuilderWorksiteGuard.teleport fallback rejected as normal recovery.

## Basis

A1.1/13–14; D1 §§7–8,10,20–22. [Crew motion](001-4-crew-motion.decision.trace.md), [shaft access](../transport/001-6-safe-work-access.decision.trace.md), [chunk lifecycle](../architecture/001-8-chunk-lifecycle.decision.trace.md).

## Consequences

Keep physical safety and economic job responsibility independent. Native shared floor takeover, actual paid chain and general chunk continuity are distinct gates.

## Review Conditions

The [migration acceptance lineage](../verification/001-2-migration-acceptance.condition.trace.md) governs adoption; implementation and product acceptance require separate evidence.

## References

- `13-BYGGLAG-SCAFFOLD-DEADLOCK.md` (historical source locator) — archive member `REFERENSER/RECEPTUNDERLAG/ARKITEKTUR/13-BYGGLAG-SCAFFOLD-DEADLOCK.md`, lines 1–44.
- `14-CHUNK-HISS-FLERTORN-GRANSER.md` (historical source locator) — archive member `REFERENSER/RECEPTUNDERLAG/ARKITEKTUR/14-CHUNK-HISS-FLERTORN-GRANSER.md`, lines 1–33.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-construction.trace.md](001-construction.trace.md)
  - Value: M_xOzYEDlpepoV7G6oR7mcVkmz16vWVqmFLjZYyl0GE

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: _eVhtvZ1aNiq41tSH_LfuP35c3JZcTsCOcaG8qeFufQ