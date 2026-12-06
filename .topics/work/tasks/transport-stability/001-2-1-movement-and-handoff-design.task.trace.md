# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.task.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/task/tiinex.task.v1.schema.md)
  - Created At: 2026-12-05 20:01:41
  - Trace: [001-2-causal-correction-and-regression.task.trace.md](001-2-causal-correction-and-regression.task.trace.md)
  - Origin:
    - [relative](001-2-causal-correction-and-regression.task.trace.md)
- Current
  - Current Schema: [tiinex.task.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/task/tiinex.task.v1.schema.md)
  - Created At: 2026-12-06 14:34:38
  - Authors: Forge (ChatGPT)
  - Why: Preserve Sigma speed and egress requirements without masking demonstrated causal failure
  - Summary: Qualify responsive transport and safe release design
  - Status: ready/local

---

# Qualify responsive cabin, boarding and safe alighting design

## Objective

Resolve Sigma's observed slow/stiff cabin and passenger movements without hiding the native boarding-expiry counterexample or compromising the transport owner and durable physical proof. Use the actual v11 evidence before deciding implementation.

## Done Criteria

- Separate cabin commanded speed from actual physical step, journal, readback and ACK latency; explain direction/phase-dependent cadence using targeted instrumentation or existing evidence. Record baseline and candidate blocks/second and relevant stage durations; no inferred global TPS. Measure actual observer-on/off same workload and MSPT before attributing overhead or expanding scans.
- Preserve the demonstrated native negative counterexample: time during which system fences prevent progress must be distinguished from actual eligible boarding time. Keep original positive/negative controls, lower demand, blocked/cancel/return/overflow and recovery checks. No blanket timeout/speed-only workaround.
- Define boarding target with Sigma's requested roughly doubled movement and Minecraft sprint-speed reference for both real player and NPC; measure actual effective movement, not just a doubled speed constant. Keep orderly queue, collision, one movement owner, original tickets and verified custody. Agree exact cabin speed from measured baseline and gameplay feedback; do not silently infer a numeric product target.
- Define safe corridor-entry release using whole-body clearance and durable physical/ownership evidence, not compulsory far corridor-edge or column march. Reconcile historical distinct-landing oracle with transient occupancy, clearance, conflict handling and next movement owner. No teleport, fabricated ACK, premature control release or single shared occupied destination.
- First deliver a grounded owner-local design and revised acceptance mapping. Implement causal correction, responsiveness and egress as independently testable changes (not one opaque mega patch). Freeze relevant positive and negative baselines and compare. Use a candidate-specific active source verifier; do not accidentally test immutable migrated sources.

## Scope

Forge owns technical design and integration; Sigma supplies gameplay direction/acceptance. Preserve good queue and current manual/native launch mechanism. No production modification in this diagnostic continuation, no claim of solved speed/expiry, no two-client/multi-worker/full M1.2 acceptance. Initial design budget 1-2 focused local iterations, re-estimate from stage evidence; escalate unresolved owner boundary before coding rather than extending unboundedly.

## Dependencies

- [Actual v11 return and Sigma requirements](001-1-2-1-1-1-1-sigma-native-mobility-return.evidence.trace.md), [controlled local journal delay](001-1-2-controlled-journal-delay.evidence.trace.md), [causal correction task](001-2-causal-correction-and-regression.task.trace.md), [passenger custody](../../../specification/transport/001-3-passenger-custody.decision.trace.md), [dock lifecycle](../../../specification/transport/001-5-dock-lifecycle.decision.trace.md), [dispatch](../../../specification/transport/001-4-collective-dispatch.decision.trace.md).

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-2-causal-correction-and-regression.task.trace.md](001-2-causal-correction-and-regression.task.trace.md)
  - Value: WHm5-Qegj5T0NzWhc9P0YJLtcEGfjD8o4a4FUWcS7EA

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: 5AwYqIfzd2sj5-DZCrPQCQ-Mttit4ci7SMkLQV06r1w