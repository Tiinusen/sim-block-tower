# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.topic.v1](https://github.com/Tiinex/docs/blob/e33bd7ebea209203f8ea41e966ec7b51d1c27f1c/.topics/.schemas/core/topic/tiinex.topic.v1.schema.md)
  - Created At: 2026-12-03 13:47:16
  - Trace: [001-verification.trace.md](../../specification/verification/001-verification.trace.md)
  - Origin:
    - [relative](../../specification/verification/001-verification.trace.md)
- Current
  - Current Schema: [tiinex.evidence.v1](https://github.com/Tiinex/docs/blob/9ef3c2caed38152b1948c93cb45c985786660d91/.topics/.schemas/core/evidence/tiinex.evidence.v1.schema.md)
  - Created At: 2026-12-03 20:08:05
  - Authors: Forge (ChatGPT)
  - Why: Revise the local migration candidate for source consolidation, experiment preservation and Sigma archive-retirement policy.
  - Summary: Reproduced negative durability and liveness cases
  - Status: ready/local

---

# Reproduced negative durability and liveness cases

## Supported Claim Or Question

- Supported Claim Or Question: What precise historical counterexamples must remain detectable?
- Evidence Role: Negative regression and design-risk record.

## Provenance

- Known Source: A1.3/20, A1.4/22, D1 model attacks.
- Preservation Basis: Scoped extraction from the identified historical source ranges; original inputs are retained temporarily during review.
- Provenance Limits: Reported historical results or baseline code observations, not a new native execution. Numerical checks do not constitute product acceptance.

## Evidence Material

- baseline-material
  - Material: [Preserved design counterexamples](../../../experiments/preserved/design-counterexamples/retained-test-source-manifest.json).
  - Material Kind: Source-bound technical evidence and limitations.
  - Description: Scope and observations follow.
    - RED-GW-01: v0.1 WorldMutationGateway.stage lines 48–52 excluded QUARANTINED from conflict filter; a distinct write was accepted on the same cell. A quarantined cell must fence every new write until durable reconciliation or new owner revision.
    - RED-SCH-02: BoundedScheduler.due lines 17–31 removed work before a durable claim; restore lost the job. Durable claim epoch, expiry, retry and dedupe are necessary.
    - RED-GW-03: advance lines 85–87 installed RAM VERIFIED before failing persist; same-process COMPLETED while disk remained ATTEMPTED. RED-GW-04: stage installed RAM PENDING before failed PREPARED persist; restore could accept it anew. Candidate persist before install; unconfirmed durability must fail closed with reconciliation, no guessed world ACK.
    - register/quarantine share the RAM-before-persist defect by inspection, not separate executed regressions. EffectOutbox RAM map does not prove durable queue/ACK or receiver dedupe. An ordinary persist return or setDirty does not prove fsync or atomic journal/chunk persistence. Registration needs actual readback and authority, not caller's initial block assertion.
    - A1.4 attack review and D1 boundary explorer are models/design challenges, not physical implementation proof. Preserve F0–F9 failure windows, same-ID effect retry, blocked resource isolation, stale generation and safe fences; test physical processkill separately when appropriate.

    - D1-felmatris.py reported 24 separate cash-save snapshots (12 inconsistent combinations requiring quarantine), six denomination/residual cases, eight cell/lift permit cases, six NPC binding/generation steps, nine proposed offscreen-treasury assertions and 10,000 deterministic randomized cash snapshots. PASS means detecting risks, not quietly minting replacement money. Three D0 model corrections concerned a ghost tower after relocation, zero/negative withdrawal credit and continued calendar effects during critical pause; they were not observed PoC bugs.

- executable-design-models
  - Material: [Exact model sources](../../../experiments/preserved/design-counterexamples/retained-test-source-manifest.json).
  - Material Kind: Offline design counterexamples, rerun during migration, not production/native validation.
  - Description: A1.3: 1372 small configurations/5488 checks, non-blocked work completes while blocked work remains visible. A1.4: 68 named policy checks and 216 resource combinations, old Java REDs remain RED. A1.8: 3120 callback fencing checks and 42129 parity/safety assertions (120 seeds, four visibility patterns); actual entity lifecycle/unload NOT_RUN. Treasury model: 32 independent five-surface saves; local-only release permits player +1 with unchanged treasury; under a strong UNVERIFIED durable WAL assumption, 17 possible states including 14 HOLD_RECONCILIATION. Normal setDirty/save is not a durability fence. A1.9: same progress and final blocks but 4 vs 0 revenue; virtual commissioning yields 3 revenue events despite a real conflicting block; 16 limited assertions. Chunk reference: 1501 assertions/100 seeds, no native unload. Do not promote any of these model outcomes into actual production or adapter acceptance.

- historical-visitor-journal
  - Material: [Exact R7.79 VisitorJournal and test](../../../experiments/preserved/poc-recipes/checks/physical-and-visitor-policy-source-manifest.json).
  - Material Kind: Offline replay, six checks PASS.
  - Description: Exact visitor snapshot roundtrip, checksum corruption rejection, backup recovery, preservation of a good backup when saving after a corrupt-primary recovery, legacy missing-file empty behavior and stable visitor UUID were checked. Preserve the recovery principle but do not transplant the historical SBVJ/CRC32 format as current JournalEngine, interpret missing current storage as empty, or infer native save durability.

## Preservation And Fidelity

- Preservation State: Inherited source observations are preserved in this artifact; original archives are temporary migration review inputs, not repository dependencies.
- Fidelity Notes: Keep implementation, test scope, normative rules and open gaps separate. Original historical status is not rewritten.
- Known Losses: Seven selected exact standalone Python models are preserved and runnable with `make test EXPERIMENT=design-counterexamples`. No native experiment or proof of product correctness.

## Interpretation Limits

- Does Not Prove: Current full crash tolerance, native recovery or proof every old failure is fixed.
- Must Not Be Treated As: New acceptance, a requirement change, a duplicate owner, or authorization to implement before migration approval.
- Not Yet Used As: A substitute for independent clause-level migration review.

## References

- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 1805–1814.
- `20-NEGATIVA-REGRESSIONER-OCH-KRASCHGRENAR.md` (historical source locator) — archive member `REFERENSER/RECEPTUNDERLAG/ARKITEKTUR/20-NEGATIVA-REGRESSIONER-OCH-KRASCHGRENAR.md`, lines 1–47.
- `22-A1.4-TVARDOMAN-INTERLOCK-ATTACK.md` (historical source locator) — archive member `REFERENSER/RECEPTUNDERLAG/ARKITEKTUR/22-A1.4-TVARDOMAN-INTERLOCK-ATTACK.md`, lines 1–52.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-verification.trace.md](../../specification/verification/001-verification.trace.md)
  - Value: cBsr__rKKm43Tt0X1MHIFjiqBvqlKK6avS0zEofdcmw

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: 8ss5-ADze_lN2U4Qq1EjNiEIsc0-KlK9rSIrPSum1CA