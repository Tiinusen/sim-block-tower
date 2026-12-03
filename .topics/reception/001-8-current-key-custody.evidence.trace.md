# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.topic.v1](https://github.com/Tiinex/docs/blob/e33bd7ebea209203f8ea41e966ec7b51d1c27f1c/.topics/.schemas/core/topic/tiinex.topic.v1.schema.md)
  - Created At: 2026-12-03 13:43:10
  - Trace: [001-reception.trace.md](001-reception.trace.md)
  - Origin:
    - [relative](001-reception.trace.md)
- Current
  - Current Schema: [tiinex.evidence.v1](https://github.com/Tiinex/docs/blob/9ef3c2caed38152b1948c93cb45c985786660d91/.topics/.schemas/core/evidence/tiinex.evidence.v1.schema.md)
  - Created At: 2026-12-03 14:48:10
  - Authors: Forge (ChatGPT)
  - Why: Extract current semantic content from the frozen baseline; independent migration review pending.
  - Summary: Current reception key transaction boundary
  - Status: ready/local

---

# Current reception key transaction boundary

## Supported Claim Or Question

- Supported Claim Or Question: Which physical key and reception guarantees are present in the candidate?
- Evidence Role: Current source/report boundary for M1.3; not accepted gameplay.

## Provenance

- Known Source: IMPLEMENTATION §6 and active NativeOfficeKeyCustody source.
- Preservation Basis: Exact baseline retained; scoped extraction from the identified source ranges.
- Provenance Limits: Reported historical results or baseline code observations, not a new native execution. Numerical checks do not constitute product acceptance.

## Evidence Material

- baseline-material
  - Material: [Frozen baseline](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip).
  - Material Kind: Source-bound technical evidence and limitations.
  - Description: Scope and observations follow.
    - OfficeBook.KeyAction durable prepare→native effect→complete or explicit no-effect cancel. Binds room/revision/key generation/actor/recipient/terms/source and destination slots; unique reservations and applicant. Replay validates original transition and atomic employment; pending fence even without opt-in after restart; additive events, no downgrade. ReceptionBook v2 separate applicant node and shared rental handover; RoomCommissioning accepts versioned v1/v2. Old six-node fixture is not actual reception acceptance.
    - NativeOfficeKeyCustody opt-in, cap32 and bounded inventory scan 256, one round-robin per Post, real native transaction API modeled readback/rollback, 20 Posts no-effect backoff. Exact save/room/generation marker and item count, endpoint only, plank fixture. COMMITTED_CHANGED distinguishes later change; inspectPending is diagnostic, not replay permission. 48 local checks. Actual Minecraft item/UI/cross-save/restart and negotiation remain open. MOVING_IN not arrival or earned rent.

## Preservation And Fidelity

- Preservation State: Original source, evidence and reference indexes retained in frozen baseline.
- Fidelity Notes: Keep implementation, test scope, normative rules and open gaps separate. Original historical status is not rewritten.
- Known Losses: Detailed trace, exact fixture setup and full code remain in the original material; no new native experiment here.

## Interpretation Limits

- Does Not Prove: Actual physical key issuance/return, rent and employment flow, UI, native recovery or live cash debit.
- Must Not Be Treated As: New acceptance, a requirement change, a duplicate owner, or authorization to implement before migration approval.
- Not Yet Used As: A substitute for independent clause-level migration review.

## References

- [IMPLEMENTATION.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `DOKUMENTATION/IMPLEMENTATION.md`, lines 78–78.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-reception.trace.md](001-reception.trace.md)
  - Value: Fwrk95GzkOnF1SXrQcWFd8Ozr20IYO8J39HSKPKDTbk

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: FdaZQp5smp--G-SBz7OB81HFb1YdpeepfBIdvxAw6rs