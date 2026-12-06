# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.evidence.v1](https://github.com/Tiinex/docs/blob/9ef3c2caed38152b1948c93cb45c985786660d91/.topics/.schemas/core/evidence/tiinex.evidence.v1.schema.md)
  - Created At: 2026-12-06 03:27:48
  - Trace: [001-2-1-1-1-1-1-1-1-2-1-1-1-1-1-1-1-1-1-java-25-asset-launcher-candidate.trace.md](001-2-1-1-1-1-1-1-1-2-1-1-1-1-1-1-1-1-1-java-25-asset-launcher-candidate.trace.md)
  - Origin:
    - [relative](001-2-1-1-1-1-1-1-1-2-1-1-1-1-1-1-1-1-1-java-25-asset-launcher-candidate.trace.md)
- Current
  - Current Schema: [tiinex.handoff.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/coordination/handoff/tiinex.handoff.v1.schema.md)
  - Created At: 2026-12-06 03:28:18
  - Authors: Forge (ChatGPT)
  - Why: Transfer only the remaining operator-native execution after local controls
  - Summary: Forge to Sigma: scoped native launch with explicit Java 25 asset launcher
  - Status: ready/local

---

# Forge to Sigma: native test with explicit Java 25 asset launcher

## Handoff Parties

- Purpose: Attempt the scoped two-boot integrated Minecraft lifecycle after resolving the observed asset-launcher toolchain mismatch, using the retained dependency cache.
- From: Forge
- From Kind: role
- From Reference: [Forge](../../../roles/001-2-forge.role.trace.md)
- To: Sigma
- To Kind: role
- To Reference: [Sigma](../../../roles/001-1-sigma.role.trace.md)

## Transfers

- native-asset-toolchain-experiment
  - Transfer Kind: work
  - Description: Apply the workspace update after the previous run ended. Run Ctrl+V once; terminal must identify sbt-native-activation-client-v7. Keep dist/cache; runner removes old results itself. When Minecraft opens, create ONE new Creative Superflat world (any name), then let both sessions stop and restart automatically. Do not create a second world. Return the new dist/test/SBT-ACTIVATION-LATEST.zip even on failure; if no fresh ZIP is created, return the actual terminal output. No extra Java installation, manual debugging, rerun or Ctrl+B requested.
  - Controlling Artifact: [Asset launcher Task](001-2-1-1-1-1-1-1-1-2-1-1-1-1-1-1-1-1-resolve-asset-launcher-toolchain.trace.md)
  - Boundary: Only the scoped integrated client test. Full regression and historical replay explicitly NOT_RUN; native compile and independent lifecycle checks remain mandatory. No Foundation PASS, product acceptance, transport correction or persistence decision.

## Required Context

- candidate
  - Material: Java 25 asset launcher candidate Evidence
  - Material Reference: [Candidate Evidence](001-2-1-1-1-1-1-1-1-2-1-1-1-1-1-1-1-1-1-java-25-asset-launcher-candidate.trace.md)
  - Purpose: Establish actual preparation, source identities and limits.
  - Availability: available
- workflow
  - Material: Retained dependency cache decision
  - Material Reference: [Retained dependency cache decision](../../../specification/engineering/001-1-1-1-1-1-retained-tool-cache.decision.trace.md)
  - Purpose: Preserve the explicit operator exception and clean current result boundary.
  - Availability: available
- execution
  - Material: Native runner
  - Material Reference: [Native runner](../../../../scripts/native_activation.py)
  - Purpose: Actual executable for Ctrl+V, visible progress and bounded stages.
  - Availability: available
- process
  - Material: Operator evidence process v2
  - Material Reference: [Operator evidence process v2](../../../processes/operator-evidence/001-operator-evidence-process.trace.md)
  - Purpose: Explicitly select operator process and re-ground relevant positions.
  - Availability: available

## Reference Context

- prior-run
  - Material: Sigma v6 result
  - Material Reference: [Sigma v6 result](001-2-1-1-1-1-1-1-1-2-1-1-1-1-1-1-1-sigma-v6-native-attempt.trace.md)
  - Purpose: Establish passed build and actual asset-launcher failure, distinguish within-run from cross-run cache reuse.
  - Availability: available

## Retained Responsibilities

- technical-work
  - Retained By: Forge
  - Responsibility: Audit returned observations, diagnose any failure, preserve causal lineage, resolve Windows Foundation separately and determine the next bounded action.
  - Retained By Reference: [Forge](../../../roles/001-2-forge.role.trace.md)

## Exclusions And Dependencies

- exclusions
  - Kind: excluded-scope
  - Description: No normal Build, product acceptance, transport correction, remote mutation or other manual test action. All prior disposable dist evidence must be retained elsewhere if needed; only the owned cache survives.
- native-verification
  - Kind: unresolved-dependency
  - Description: Actual MDG asset preparation with Java25, Minecraft startup, exact production mod load, shutdown and restart, cross-run cache performance and full Windows Foundation gate remain open.

## Completion Expectation

- Signal Kind: result
- Signal Meaning: A newly produced result ZIP from this run, or observed terminal/export failure, supplied directly in chat. Forge authors subsequent Evidence with Sigma provenance; no operator-authored Trace required.
- Return To: Forge
- Return To Reference: [Forge](../../../roles/001-2-forge.role.trace.md)

## Interpretation Limits

- Does Not Mean: Sigma has already executed this work, or that source activation or Windows portability is accepted.
- Must Not Be Used To Claim: Foundation success, native success before evidence, product acceptance or wider responsibility transfer.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-2-1-1-1-1-1-1-1-2-1-1-1-1-1-1-1-1-1-java-25-asset-launcher-candidate.trace.md](001-2-1-1-1-1-1-1-1-2-1-1-1-1-1-1-1-1-1-java-25-asset-launcher-candidate.trace.md)
  - Value: PQLjxr-cv_9Szo3Ciwvo3bjxn2Hj-kOjjW-q-E4md1I

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: ShC3p16c9mf1_OSf9W-71Mht11hZVordmmpnfKD5MBY