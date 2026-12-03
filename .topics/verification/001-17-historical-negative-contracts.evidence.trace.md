# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.topic.v1](https://github.com/Tiinex/docs/blob/e33bd7ebea209203f8ea41e966ec7b51d1c27f1c/.topics/.schemas/core/topic/tiinex.topic.v1.schema.md)
  - Created At: 2026-12-03 13:47:16
  - Trace: [001-verification.trace.md](001-verification.trace.md)
  - Origin:
    - [relative](001-verification.trace.md)
- Current
  - Current Schema: [tiinex.evidence.v1](https://github.com/Tiinex/docs/blob/9ef3c2caed38152b1948c93cb45c985786660d91/.topics/.schemas/core/evidence/tiinex.evidence.v1.schema.md)
  - Created At: 2026-12-03 20:08:05
  - Authors: Forge (ChatGPT)
  - Why: Restore exact inherited source details during semantic review; independent acceptance pending.
  - Summary: Reproduced negative durability and liveness cases
  - Status: ready/local

---

# Reproduced negative durability and liveness cases

## Supported Claim Or Question

- Supported Claim Or Question: What precise historical counterexamples must remain detectable?
- Evidence Role: Negative regression and design-risk record.

## Provenance

- Known Source: A1.3/20, A1.4/22, D1 model attacks.
- Preservation Basis: Exact baseline retained; scoped extraction from the identified source ranges.
- Provenance Limits: Reported historical results or baseline code observations, not a new native execution. Numerical checks do not constitute product acceptance.

## Evidence Material

- baseline-material
  - Material: [Frozen baseline](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip).
  - Material Kind: Source-bound technical evidence and limitations.
  - Description: Scope and observations follow.
    - RED-GW-01: v0.1 WorldMutationGateway.stage lines 48–52 excluded QUARANTINED from conflict filter; a distinct write was accepted on the same cell. A quarantined cell must fence every new write until durable reconciliation or new owner revision.
    - RED-SCH-02: BoundedScheduler.due lines 17–31 removed work before a durable claim; restore lost the job. Durable claim epoch, expiry, retry and dedupe are necessary.
    - RED-GW-03: advance lines 85–87 installed RAM VERIFIED before failing persist; same-process COMPLETED while disk remained ATTEMPTED. RED-GW-04: stage installed RAM PENDING before failed PREPARED persist; restore could accept it anew. Candidate persist before install; unconfirmed durability must fail closed with reconciliation, no guessed world ACK.
    - register/quarantine share the RAM-before-persist defect by inspection, not separate executed regressions. EffectOutbox RAM map does not prove durable queue/ACK or receiver dedupe. An ordinary persist return or setDirty does not prove fsync or atomic journal/chunk persistence. Registration needs actual readback and authority, not caller's initial block assertion.
    - A1.4 attack review and D1 boundary explorer are models/design challenges, not physical implementation proof. Preserve F0–F9 failure windows, same-ID effect retry, blocked resource isolation, stale generation and safe fences; test physical processkill separately when appropriate.

    - D1-felmatris.py reported 24 separate cash-save snapshots (12 inconsistent combinations requiring quarantine), six denomination/residual cases, eight cell/lift permit cases, six NPC binding/generation steps, nine proposed offscreen-treasury assertions and 10,000 deterministic randomized cash snapshots. PASS means detecting risks, not quietly minting replacement money. Three D0 model corrections concerned a ghost tower after relocation, zero/negative withdrawal credit and continued calendar effects during critical pause; they were not observed PoC bugs.

## Preservation And Fidelity

- Preservation State: Original source, evidence and reference indexes retained in frozen baseline.
- Fidelity Notes: Keep implementation, test scope, normative rules and open gaps separate. Original historical status is not rewritten.
- Known Losses: Detailed trace, exact fixture setup and full code remain in the original material; no new native experiment here.

## Interpretation Limits

- Does Not Prove: Current full crash tolerance, native recovery or proof every old failure is fixed.
- Must Not Be Treated As: New acceptance, a requirement change, a duplicate owner, or authorization to implement before migration approval.
- Not Yet Used As: A substitute for independent clause-level migration review.

## References

- [HUVUDKRAV.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 1805–1814.
- [20-NEGATIVA-REGRESSIONER-OCH-KRASCHGRENAR.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `REFERENSER/RECEPTUNDERLAG/ARKITEKTUR/20-NEGATIVA-REGRESSIONER-OCH-KRASCHGRENAR.md`, lines 1–47.
- [22-A1.4-TVARDOMAN-INTERLOCK-ATTACK.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `REFERENSER/RECEPTUNDERLAG/ARKITEKTUR/22-A1.4-TVARDOMAN-INTERLOCK-ATTACK.md`, lines 1–52.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-verification.trace.md](001-verification.trace.md)
  - Value: SR48KNNBNx5BmwFKfAwJ2KvXRqJ5vU27PbAAwLAJvJc

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: oQHPdei-lHStOGlERdTAtHIstBzHa4oZ3ktbgF_WWso