# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-03 14:24:14
  - Trace: [001-13-ordinary-recovery.decision.trace.md](001-13-ordinary-recovery.decision.trace.md)
  - Origin:
    - [relative](001-13-ordinary-recovery.decision.trace.md)
- Current
  - Current Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-03 14:41:23
  - Authors: Forge (ChatGPT)
  - Why: Requalify the unaccepted migration candidate under stable Project ancestry and consolidate historical evidence; prior audit snapshot remains separate.
  - Summary: Wait-for dependencies and safe progress
  - Status: ready/local

---

# Wait-for dependencies and safe progress

This records the inherited operative design, not a new game-design decision or a claim that the behavior is implemented.

## Decision

- State: inherited rule; applicability governed by the shared migration acceptance lineage
- Subject: Wait-for dependencies and safe progress

- Distinguish permanent logical claims, short next-step leases and physical safety fences. See [physical resources](001-3-physical-resources.decision.trace.md). Never acquire short resources while awaiting another domain, client packet, disk or chunk I/O. Vanilla callbacks observe only; defer observations with source revision and origin operation to avoid reentry. All-or-none next-step acquisition, bounded retries, no synchronous cross-domain join.
- Total resource order prevents only lock-order cycles. Detect dependency cycles too: Construction awaiting ShaftPermit → Fleet awaiting workspot → Builder awaiting Trip → Trip awaiting Fleet. Each waiting microstep exposes operation, blocked resource, resource owner, wait-since, last genuine progress, source revision, next check/event, attempt epoch and safe release policy. Build bounded wait-for graph/SCC diagnostics, expose BLOCKED_CYCLE and causal chain. Graph and resolver design are not evidence of implemented global SCC detection.
- Resolver order: finish already safe verifiable microstep; release safe short leases; physically retreat or replan own worker on actual support; select deterministic requestTick/priority/towerId/taskId with ageing/backoff; park smallest conflict set. Never evict foreign body, bypass vanilla collision, clear support by TTL or fake arrival. Builder waiting for shaft access releases safe corridor claim first; occupied cabin fence stays until actual release. Permanent obstruction is not solvable by scheduler alone. Independent jobs continue.
- INV-L01–10: real receipt, isolation, no self-inflicted short-lease cycles, durable jobs, quarantine fences, bounded other-tower progress, safe physical release, parity/restart original IDs, no unsafe callbacks, actionable bounded diagnostics. Track committed steps (not jitter), oldest-ready age, legitimate blockers/duration, cross-tower progress, fences, SCCs, persist-unknown and stale/duplicate receipts. A1.3 model 1,372 configurations/5,488 assertions is not a native deadlock-free guarantee. Red-first multi-tower/3-crew/occupied shaft/unload/changed cell/restart remains an acceptance scenario.

## Basis

A1.3/19 and A1.4/24, D1 §§21.1,21.13–14. [Recovery](001-13-ordinary-recovery.decision.trace.md) owns uncertainty and original effects; this decision owns dependency diagnosis and resolution order.

## Consequences

No second scheduler or owner merely to represent wait graph. Read actual coordinator indexes and observable progress before closing recovery gate.

## Review Conditions

The [migration acceptance lineage](../verification/001-2-migration-acceptance.condition.trace.md) governs adoption; implementation and product acceptance require separate evidence.

## References

- `19-VANILLA-DEADLOCK-OCH-LIVENESSKONTRAKT.md` (historical source locator) — archive member `REFERENSER/RECEPTUNDERLAG/ARKITEKTUR/19-VANILLA-DEADLOCK-OCH-LIVENESSKONTRAKT.md`, lines 1–96.
- `24-A1.4-EFFEKTKEDJA-RESURSORDNING-OCH-RECOVERY.md` (historical source locator) — archive member `REFERENSER/RECEPTUNDERLAG/ARKITEKTUR/24-A1.4-EFFEKTKEDJA-RESURSORDNING-OCH-RECOVERY.md`, lines 39–97.
- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 1285–1306.
- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 1648–1674.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-13-ordinary-recovery.decision.trace.md](001-13-ordinary-recovery.decision.trace.md)
  - Value: JhiGY_py0Zf_hIHsortaT9d-64UN7VuMRwamsnMvYsA

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: CWFi_yNoSgsTkigdpSAWPdI0cLdVW6zYql4bbnlrG8M