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
  - Created At: 2026-12-03 16:46:19
  - Authors: Forge (ChatGPT)
  - Why: Extract current semantic content from the frozen baseline; independent migration review pending.
  - Summary: Historical reception construction recipe
  - Status: ready/local

---

# Historical reception construction recipe

## Supported Claim Or Question

- Supported Claim Or Question: Which historical design and source observations should inform a physical reception build?
- Evidence Role: Preserve the A1.6 PoC source review and prior human experience judgment; distinguish source assertions and model tests from native product acceptance.

## Provenance

- Known Source: A1.12 §§9–9.4; source review dated 2026-11-25. PoC original SHA-256 `bb669781a5b0b115e19922be0fadf5ca99ade27118139b7a30aa0590ceeec714`; reuploaded source reported byte-identical to preserved original.
- Preservation Basis: Exact baseline documentation and reference archive remain available; bounded extraction of the source review, not a fresh re-run.
- Provenance Limits: Human satisfaction with reception construction, real coins and merchant interface does not establish crash-safe transactions or complete new production reception.

## Evidence Material

- reception-source-recipe
  - Material: [Frozen baseline](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip), A1.12 §9.1 and §9.4.
  - Material Kind: Reported historical source observations and test results.
  - Description: `core/ReceptionPlan.fixtures()` describes a 5×5 reception, floor-anchored unchanged logical Core coordinate, two entrance arches with three clear middle columns, four stations/counter indicators, two separate key barrels, roof and ceiling light. `ReceptionLayout.installOnNewTower()` registers a versioned plan after preflight; it does not place the whole reception immediately. `ReceptionLayout.builderStep()` first constructs arches with supported reachable workspots, then fixtures, and checks actual blocks. `ReceptionServices.ensure()` does not spawn cashier before real completion. After `complete()` the `receptionCommissioned` flag and Foreman return follow; only Maintenance initiates repair after commissioning. The newer D1 computer, four phones, lobby guard, alert buttons and four bells/shared exchange remain product requirements, not verified by the historical 5×5 plan.
- review-results
  - Material: A1.12 §9.4, reported A1.6 checks.
  - Material Kind: Prior source and JVM checks.
  - Description: CoinMathTest 40,018 PASS; CoinTenderTest 435 PASS; R753ReceptionAuditTest 14 PASS; R754DeploySafetyAuditTest 10 PASS. The last two are source/resource assertions, not a native MerchantScreen test. R754PhysicalBuilderWorldTest is a Java 21 world-adapter test, not real Minecraft. The exact previously observed merchant sequence belongs to [merchant adapter](001-7-merchant-adapter.decision.trace.md).

## Preservation And Fidelity

- Preservation State: Bounded source-review facts preserved with exact reference; original remains recoverable from the reference material.
- Fidelity Notes: Keep historical footprint distinct from starter land 11×17 and from the final D1 reception design. Keep actual human UX judgment distinct from technical acceptance.
- Known Losses: Full source methods, fixture coordinates and raw historical observations remain in retained sources; this artifact is not a duplicate implementation.

## Interpretation Limits

- Does Not Prove: Full D1 reception, native new-code merchant acceptance, legitimate paid build chain, all inventory paths or storage atomicity.
- Must Not Be Treated As: An approved final footprint, permission to copy PoC's competing writers, new runtime evidence, or a request to repeat historical tests without a specific remaining question.
- Not Yet Used As: Independent migration acceptance or evidence of current production behavior.

## References

- [TEKNISK-DESIGN.md](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip) — archive member `DOKUMENTATION/TEKNISK-DESIGN.md`, lines 128–172.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-reception.trace.md](001-reception.trace.md)
  - Value: Fwrk95GzkOnF1SXrQcWFd8Ozr20IYO8J39HSKPKDTbk

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: wmvzRI0IqfHIr552MVfvRrYFjJulrn07-dHqJ4TBX4Q