# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.milestone.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/coordination/milestone/tiinex.milestone.v1.schema.md)
  - Created At: 2026-12-06 05:22:00
  - Trace: [001-1-2-m1-2-loaded-mobility.milestone.trace.md](../../plan/sim-block-tower/001-1-2-m1-2-loaded-mobility.milestone.trace.md)
  - Origin:
    - [relative](../../plan/sim-block-tower/001-1-2-m1-2-loaded-mobility.milestone.trace.md)
- Current
  - Current Schema: [tiinex.task.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/task/tiinex.task.v1.schema.md)
  - Created At: 2026-12-07 01:52:19
  - Authors: Forge (ChatGPT)
  - Why: Bound the post-006 responsiveness work and Sigma playtest target
  - Summary: Calibrate safe exchange and prepare an interactive mobility playtest
  - Status: ready/local

---

# Exchange cadence and interactive mobility playtest

## Objective

Use the canonical landed Major 006 baseline to improve loaded boarding and alighting responsiveness while preserving the original ticket, collision, custody, ACK and recovery oracles. Move from automated diagnostics toward an explicitly scoped manual mobility playtest, without falsely asserting ordinary product activation or M1.2 closure.

## Done Criteria

- Compare actual physical exchange steps, elapsed eligible Posts and receipts against the exact active baseline; cover retained full demand, interruption, obstruction, delayed ACK and restart cases. No timing constants presented as native speed proof.
- Investigate the observed direction-dependent cabin latency separately. Measure physical motion, owner/queue, journal, observation and ACK boundaries rather than assume the cause. Preserve receipt and physical guards.
- Resolve corridor-entry handoff with actual whole-body clearance, terminal or onward-trip disposition, distinct occupied destinations and explicit release authority. No arbitrary nearer landing if the subsequent trip has no movement owner.
- Prepare a disposable, deliberately interactive mobility fixture with an understandable player flow, real doors, tickets and movement and useful observation; no manual debug steps required of Sigma. Ordinary Ctrl+B and configured Ctrl+V remain unaffected unless a bounded qualified operator transfer explicitly selects a new profile.
- Consolidate the next genuinely necessary native work and actual playtest acceptance questions. Keep the existing governing test/landing discipline; no repeated narrow operator probes.

## Scope

Continue from the exact canonical boarding/recovery landing. Initial local iteration is isolated exchange step and regrant candidate; do not land unverified product bytes. Cabin cadence and terminal/through egress are distinct subsequent work. A prepared mobility fixture is not M1.2 acceptance or full game loop; actual mixed-player and shared work access still require independent proof. Rough planning from Major 006: 3–5 productive Forge iterations to an interactive mobility fixture including the first calibration iteration; 18–30 to a first legitimate M1.5 tower loop, conditional on M1.2–M1.5 gates and real native host needs. These are speculative effort ranges, not dates, promised outcomes, or acceptance. Re-estimate after five productive iterations or a material blocker. User should not act as routine live debugger.

## Dependencies

- [Canonical landed boarding/recovery](001-2-2-1-1-1-1-1-1-1-1-1-1-1-1-1-1-canonical-boarding-landed.evidence.trace.md)
- [Responsive cabin, boarding and safe alighting design](001-2-1-movement-and-handoff-design.task.trace.md)
- [M1.2](../../plan/sim-block-tower/001-1-2-m1-2-loaded-mobility.milestone.trace.md)
- [Native cadence history](../../../specification/transport/001-10-native-cadence-history.evidence.trace.md)
- [Passenger custody](../../../specification/transport/001-3-passenger-custody.decision.trace.md), [station queue](../../../specification/transport/001-2-station-queues.decision.trace.md), [dock lifecycle](../../../specification/transport/001-5-dock-lifecycle.decision.trace.md), [test discipline](../../../specification/verification/001-1-test-discipline.decision.trace.md).

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-1-2-m1-2-loaded-mobility.milestone.trace.md](../../plan/sim-block-tower/001-1-2-m1-2-loaded-mobility.milestone.trace.md)
  - Value: iMjhCq_X0L4_qP4Pk-bxNOePzJKnsrQnX-Gq3-_7BTw

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: ttkmuzRe-_FVzSCo_YoHcY_9gynfbYsP5aKVifjsEkk