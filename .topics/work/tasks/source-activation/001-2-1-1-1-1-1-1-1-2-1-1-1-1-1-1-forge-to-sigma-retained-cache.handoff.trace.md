# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.evidence.v1](https://github.com/Tiinex/docs/blob/9ef3c2caed38152b1948c93cb45c985786660d91/.topics/.schemas/core/evidence/tiinex.evidence.v1.schema.md)
  - Created At: 2026-12-06 03:10:22
  - Trace: [001-2-1-1-1-1-1-1-1-2-1-1-1-1-1-retained-cache-candidate.evidence.trace.md](001-2-1-1-1-1-1-1-1-2-1-1-1-1-1-retained-cache-candidate.evidence.trace.md)
  - Origin:
    - [relative](001-2-1-1-1-1-1-1-1-2-1-1-1-1-1-retained-cache-candidate.evidence.trace.md)
- Current
  - Current Schema: [tiinex.handoff.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/coordination/handoff/tiinex.handoff.v1.schema.md)
  - Created At: 2026-12-06 03:10:44
  - Authors: Forge (ChatGPT)
  - Why: Bounded operator execution after local cache and cleanup verification
  - Summary: Forge to Sigma: focused native test with retained cache
  - Status: ready/local

---

# Forge to Sigma: focused native test with retained dependency cache

## Handoff Parties

- Purpose: Attempt the actual scoped Minecraft client lifecycle after safe legacy cleanup with an explicitly retained dependency cache; verify the current candidate rather than repeat full unrelated regressions.
- From: Forge
- From Kind: role
- From Reference: [Forge](../../../roles/001-2-forge.role.trace.md)
- To: Sigma
- To Kind: role
- To Reference: [Sigma](../../../roles/001-1-sigma.role.trace.md)

## Transfers

- retained-cache-native-experiment
  - Transfer Kind: work
  - Description: Ensure the previous task has ended. Apply this workspace update and run Ctrl+V once. Confirm the terminal identifies sbt-native-activation-client-v6. The runner removes previous generated output while retaining the approved dist/cache. If Minecraft opens, create one new Creative Superflat world with any name, then allow both sessions to run, close and restart automatically. Return the new dist/test/SBT-ACTIVATION-LATEST.zip even on failure. If startup/cleanup blocks before a fresh ZIP, return the final terminal output; never return stale evidence. No manual debugging, rerun or Ctrl+B requested.
  - Controlling Artifact: [Retained cache and cleanup Task](001-2-1-1-1-1-1-1-1-2-1-1-1-1-retained-cache-and-cleanup.task.trace.md)
  - Boundary: Only the scoped integrated client test. Full regression and historical replay explicitly NOT_RUN; native compile and independent lifecycle checks remain mandatory. No Foundation PASS, product acceptance, transport correction or persistence decision.

## Required Context

- candidate
  - Material: Candidate Evidence
  - Material Reference: [Candidate Evidence](001-2-1-1-1-1-1-1-1-2-1-1-1-1-1-retained-cache-candidate.evidence.trace.md)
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

- prior-report
  - Material: Sigma v5 cleanup observation
  - Material Reference: [Sigma v5 cleanup observation](001-2-1-1-1-1-1-1-1-2-1-1-1-sigma-v5-cleanup-failure.evidence.trace.md)
  - Purpose: Distinguish the prior pre-initialization failure from the new run.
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
  - Description: Actual Windows cleanup, cache reuse, complete compiled dependency gate and native Minecraft startup/shutdown/restart remain unverified. First use may be cold. Full Windows Foundation gate remains open.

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
  - Towards: [001-2-1-1-1-1-1-1-1-2-1-1-1-1-1-retained-cache-candidate.evidence.trace.md](001-2-1-1-1-1-1-1-1-2-1-1-1-1-1-retained-cache-candidate.evidence.trace.md)
  - Value: gf8zGMvNj4VX7Q4cRs5PtoOgxfPCCamm0zDiqEiSeuM

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: 92ro3bUFfT9pZJHon09diwiMdR4OA1VBlMd0L1KAdaE