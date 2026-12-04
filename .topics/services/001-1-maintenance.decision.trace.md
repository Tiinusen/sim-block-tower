# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.topic.v1](https://github.com/Tiinex/docs/blob/e33bd7ebea209203f8ea41e966ec7b51d1c27f1c/.topics/.schemas/core/topic/tiinex.topic.v1.schema.md)
  - Created At: 2026-12-03 14:11:04
  - Trace: [001-services.trace.md](001-services.trace.md)
  - Origin:
    - [relative](001-services.trace.md)
- Current
  - Current Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-03 14:13:02
  - Authors: Forge (ChatGPT)
  - Why: Consolidate exact historical source-body comparison into the existing domain boundary; no new implementation.
  - Summary: Budgeted maintenance and damage ownership
  - Status: ready/local

---

# Budgeted maintenance and damage ownership

This records the inherited operative design, not a new game-design decision or a claim that the behavior is implemented.

## Decision

- State: inherited rule; applicability governed by the shared migration acceptance lineage
- Subject: Budgeted maintenance and damage ownership

- Trade physical gold coins with reception Maintenance villager into separate durable maintenance balance. Ordinary repair and corridor clearing require sufficient funds, safe actual access and visible work when loaded. Among feasible work, corridor passage/valid openings are highest priority, not free. Waiting cause visible. Only registered reception and its entrance arches may be repaired at zero balance by creating negative maintenance debt; subsequent coin deposits offset debt first. One cost per actual action, save/reload persists; price and credit cap open.
- Approved reference geometry and ownership, never current arbitrary block arrangement, determine damage. Protect corridor clearance and legitimate openings; shell, load-bearing registered parts, lifts, stairs and special facilities remain maintenance responsibilities even in adjacent edit sessions. Ordinary active rooms repaired against last approved version. Authorized edits of disabled/available ordinary room's editable cells temporarily excluded; other player's damage still damage. Free custom-room interior ignored, registered walls/openings retained. Unregistered free building left alone unless obstructing registered clearance or another explicit protection.
- Only actual verified block changes update durable per-cell damage refs; use common registry and budgeted orders rather than scan every floor every tick. Later approved construction/edit takes precedence over stale repair, no foreign inventory demolition or fighting live lift. Legitimate temporary leased scaffold is not debris; decorative flight is not physical obstruction. Real body/work clearance still required. Demolition only via ordered process; actual block break does not unregister a room or lease. Respect server protection.
- Consequences follow actual impaired function, traffic stress, service and evaluation. Explain defects in inspection/reception. Facade or reception damage may have local condition effect, not arbitrary tower-wide punishment. Logical plan may wait unloaded, no fictitious physical repair receipt. PoC MaintenancePlanner, MaintenanceCrew, MaintenanceDeskService, ReceptionTrades are experience/recipe references, not authority to port competing owners.

- Frozen `MaintenanceBudget` source comparison: releasing an unused repair reservation is a distinct durable transition, not charging for a completed action and not depositing new funds. The release decreases only reserved value, preserves balance and funding serial, and rejects an absent/insufficient reservation both at planning and replay. It requires the actual repair owner to close or cancel the original obligation safely; the earlier fund/reserve/charge-only version is not a reason to strand or erase a reservation. No new price, debt limit or native repair acceptance is implied.

## Basis

D1 §16. [Resource ownership](../architecture/001-3-physical-resources.decision.trace.md), [construction](../construction/001-construction.trace.md) and [room editing](../rooms/001-2-disable-edit.decision.trace.md).

## Consequences

Maintenance and Hotel housekeeping are separate jobs; use actual damage receipts and shared work protocol, no second world writer.

## Review Conditions

The [migration acceptance lineage](../verification/001-2-migration-acceptance.condition.trace.md) governs adoption; implementation and product acceptance require separate evidence.

## References

- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 648–664.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-services.trace.md](001-services.trace.md)
  - Value: dv6myrygsm9Ahl3nobOQWIAfPvxdQ3Padtkaqc7m-6o

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: L5X8ZRwmvKpME85ocwusq0b1D-io0leL8uejSlEf0fQ