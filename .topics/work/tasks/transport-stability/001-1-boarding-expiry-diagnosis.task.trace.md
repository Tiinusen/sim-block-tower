# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.task.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/task/tiinex.task.v1.schema.md)
  - Created At: 2026-12-05 20:01:37
  - Trace: [001-transport-stability.task.trace.md](001-transport-stability.task.trace.md)
  - Origin:
    - [relative](001-transport-stability.task.trace.md)
- Current
  - Current Schema: [tiinex.task.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/task/tiinex.task.v1.schema.md)
  - Created At: 2026-12-05 20:01:39
  - Authors: Forge (ChatGPT)
  - Why: Turn the preserved original failure into an inspectable causal diagnostic rather than a speculative fix
  - Summary: Diagnose the offered passenger's boarding expiry
  - Status: ready/local

---

# Diagnose the offered passenger's boarding expiry

## Objective

Establish why the already offered compatible NPC with original queue order 13 did not complete physical boarding before the shared offer deadline in the retained mixed-capacity failure. Separate production, adapter, scheduler, journal and oracle hypotheses.

## Done Criteria

- Bind original baseline and active code comparison to exact source/fixture identities; reproduce with `make test EXPERIMENT=zk-models` as the existing frozen reference, and establish an explicitly active-source test invocation or controlled diagnostic harness without modifying historical inputs. Preserve every new negative result and report every attempted run, not only successes.
- Start from the retained failure, not a new random scenario: person/ticket `00005342-544d-3132-0000-00000000006f`, order13 versus overflow order22, BOARD seq181 due1097, OFFERED seq182, calendar cursor1101 seq290, safe return WAITING seq312, CLOSING seq313, MOVING seq317, observed20. The independent receiver and current Forge independently checked this journal sequence; see adoption Evidence. Check actual body/target and receipt facts, not just status counts.
- Instrument or reconstruct bounded per-offer progress with original IDs, eligible opportunities, chosen physical target/path, doorway clearance/deep cabin geometry, blocked reason, board/return evidence, calendar versus post cursor, async queue/ACK timing, lane budget and skipped/advanced wakes. Distinguish no demand, unavailable path, true physical obstruction, delayed scheduling, evidence not ready, route change and expired offer. Treat instrumentation as read-only observation, not a second authority.
- Use controlled schedule/delay variations to reproduce the causal relation, ideally one deterministic negative control on the original code. Exact host scheduling need not be reproduced if a discriminating causal mechanism is established. Verify whether `LiftStepper.boarding`'s post-deadline safe return and `planClose` are correct for the actual prerequisites; never infer that timeout alone establishes physical return.
- Produce a compact source-bound diagnostic Evidence with mechanism, observed facts, contrary evidence, affected owner(s), falsifier and recommended smallest correction, or an explicit unresolved diagnostic blocker after bounded efforts. Do not select or apply a fix on a hypothesis alone.

## Scope

- Local investigation only after active baseline closure; no production behavior change in this child. Existing components `LiftFleet`, `LiftStepper`, `NativeLiftAccess`, `NativeMovementController`, `SimulationDriver`, `AsyncCommandLane`, `TransportProbe` and actual fixture overlays define the relevant seam. Fleet remains ticket/admission owner; adapter reports actual physical facts; scheduler owns fairness, not business policy.
- First inspect exact `failed-capacity.journal`, `failed-capacity.tsv`, `observations.json`, `run_zk_models.py`, `zk-java-inputs.json` and code identified in [the independent receiver response](../../../../experiments/capacity-and-shared-support/evidence/migration-zk-local-replay/receiver-grounding-20261205.txt). It is a useful investigation, not normative or a proven root cause. Use the existing exact fixture pool; avoid a new fake world implementation.
- Stop after the first bounded diagnostic result to re-estimate. No human test while local discriminating evidence suffices.

## Dependencies

- Parent transport-stability Task; [active source/build child](../source-activation/001-1-build-and-regression.task.trace.md).
- [ZK Evidence](../../verification-of-historical-evidence/001-4-zk-local-candidates.evidence.trace.md), [independent review](../../verification-of-historical-evidence/001-2-1-independent-adoption-review.evidence.trace.md), [test discipline](../../../specification/verification/001-1-test-discipline.decision.trace.md), [clock domains](../../../specification/architecture/001-7-clock-domains.decision.trace.md), [budgeted execution](../../../specification/architecture/001-12-budgeted-execution.decision.trace.md).

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-transport-stability.task.trace.md](001-transport-stability.task.trace.md)
  - Value: gy5xwKfBMHYDMLRFpB5KmCU_CVEKYs9dLso4jQN2AbY

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: Kt-gOvi8DGE2rX-2tu1Gkx6_04TLNwasDgLeJvmgpyU