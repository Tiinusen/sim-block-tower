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
  - Created At: 2026-12-03 20:08:12
  - Authors: Forge (ChatGPT)
  - Why: Complete exact source-delta review and maintain one semantic owner; preserve historical limitations without implementation.
  - Summary: Safe transport maintenance and builder access
  - Status: ready/local

---

# Safe transport maintenance and builder access

When a shaft needs repairs, passengers need a safe way out and builders need a safe place to work. A shaft cannot be available for traffic just because one block has been repaired.

This records the inherited operative design, not a new game-design decision or a claim that the behavior is implemented.

## Decision

- State: inherited rule; applicability governed by the shared migration acceptance lineage
- Subject: Safe transport maintenance and builder access

- Registered moving bearing car blocks can be protected while system-owned. Real station buttons, doors, fixed shaft walls remain destructible. Missing button stops its call, missing door stops station, damaged shaft blocks dependent traffic. Never send occupied cars into unsafe volume or leave riders unsupported. No general auto-respawn; maintenance has budget, actual repairer and revision/lease proof. Real player/world edits are primary damage source; random wear not implicitly included.
- Disable is distinct from room/lease termination. Prevent new calls, drain riders onto safe landings, park and only then allow a requested limited construction lease, safe door opening and work. Builder access requires actual clearance and valid work space; no timer teleport or flight bypass. On completion/interruption/death, exit and verify openings/occupancy before service reopens; avoid permanent lease or unsafe restart. An authorized temporary construction opening is not damage or identity retirement. Preserve shaft and car identity. Pending older floor/roof orders cannot occupy registered transit openings.
- Evacuees, escorts and pursuing guards use the same commissioned connections and policy priorities. In a chase a guard and suspect may share queue/car; no arrest/shooting during boarding or ride, resume after safe exit. If full, wait and possibly lose contact. Evacuation service elevator access includes everyone with staff priority; escort eligibility must prevent trapping guards/prisoners. Detailed incident rules belong to security.
- Ordinary block mining protection is not proof against explosions, piston, foreign writes or unload. Test these separately before broad safety acceptance. The historical v58.1 damage probes Q139–Q143 used synthetic edits/ownership predicates, not a real player attack or maintenance worker: missing F3 button denies its call only, missing F3 door denies the station while intact stops remain available, missing fixed wall denies the affected segment even if cleanup records the changed block, wrong repair owner is refused. Reopening requires readback of the complete commissioned profile and actual release of the work lease. No automatic recreation from a stale fault report: if a foreign block now occupies the target, reconcile rather than overwrite. An expected-denial PASS establishes the refusal, not successful repair, normal operation under damage or an end-to-end Construction Disable sequence. See the [historical oracle distinction](../verification/001-18-intermediate-exchange-recipes.evidence.trace.md).

- Affected waiting trips replan against actual available service or remain explicitly paused. Manual opening for construction requires explicit service disable, safe drained/parked state and acknowledged work-access locks; no manual override of rider custody.

- In the historical shared-shaft model a work permit covered one original mutation and an exclusive absolute body/work envelope, not general building access. It required current disabled/unsafe scope, no overlapping car/sweep, other permit, active mutation or support obligation. Reservation survives boot or observation invalidation but write authority must be freshly reconciled. Release requires actual retreat/clearance and no outstanding world or support obligation; a single completed mutation does not release the shaft. Health cannot become traffic-ready while the permit remains. This narrow model did not support complete multi-operation scaffold access or real native construction disable; use the existing M1.4 scope rather than adopting it as a permanent limitation.

- The older health reducer allowed shaft-level READY or SHAFT_UNSAFE; the frozen reducer also admits shaft-level PLANNED_DISABLED. Do not equate damage and planned disable or narrow the current access contract to station-only disable.

## Basis

D1 §§8,10–10.1 and §6.3. A1.12 defines general resource and operation discipline. The full legitimate shaft-work sequence belongs to later M1.4, not a competing M1.2 engine.

## Consequences

Safety fences and lease ownership must survive missing body or timeout until actual release can be proven; related [architecture](../architecture/001-3-physical-resources.decision.trace.md).

## Review Conditions

The [migration acceptance lineage](../verification/001-2-migration-acceptance.condition.trace.md) governs adoption; implementation and product acceptance require separate evidence.

## References

- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 391–391.
- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 423–431.
- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 453–456.
- Historical `I0.10a-DOMANKONTRAKT.md` — SHA-256 `833c4b0908e9902d4da4a59330f6cb7b0cd165b2c5114fbb5360fd86579adbac`; [original member identity](../../experiments/preserved/source-provenance/source-members.json).
- Historical `LiftHealth.java` — SHA-256 `24074ec7c5345797b554dbb37606980f7257ddda3ce918e8a0d56a26a0730b2f`; [original member identity](../../experiments/preserved/source-provenance/source-members.json).

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-transport.trace.md](001-transport.trace.md)
  - Value: 9_4Y-7RVl9KPFwPvE71_PyNpWHef25o6FLnKj-f5hi8

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: 5H8NzbqpJvrSsa5t4jndjBsHX-tE-eHM7iBPpFWMvVg