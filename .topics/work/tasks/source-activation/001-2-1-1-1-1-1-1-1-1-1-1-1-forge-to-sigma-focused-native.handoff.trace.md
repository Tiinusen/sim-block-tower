# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.evidence.v1](https://github.com/Tiinex/docs/blob/9ef3c2caed38152b1948c93cb45c985786660d91/.topics/.schemas/core/evidence/tiinex.evidence.v1.schema.md)
  - Created At: 2026-12-06 01:52:24
  - Trace: [001-2-1-1-1-1-1-1-1-1-1-1-focused-candidate.evidence.trace.md](001-2-1-1-1-1-1-1-1-1-1-1-focused-candidate.evidence.trace.md)
  - Origin:
    - [relative](001-2-1-1-1-1-1-1-1-1-1-1-focused-candidate.evidence.trace.md)
- Current
  - Current Schema: [tiinex.handoff.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/coordination/handoff/tiinex.handoff.v1.schema.md)
  - Created At: 2026-12-06 01:52:49
  - Authors: Forge (ChatGPT)
  - Why: Bounded operator execution after local scope and progress controls
  - Summary: Forge to Sigma: focused Windows native experiment
  - Status: ready/local

---

# Forge to Sigma: focused native experiment

## Handoff Parties

- Purpose: Attempt actual Minecraft start, automated stop and same-save restart using the canonical production JAR, without unrelated full Foundation regression before the selected experiment.
- From: Forge
- From Kind: role
- From Reference: [Forge](../../../roles/001-2-forge.role.trace.md)
- To: Sigma
- To Kind: role
- To Reference: [Sigma](../../../roles/001-1-sigma.role.trace.md)

## Transfers

- focused-native-experiment
  - Transfer Kind: work
  - Description: Ensure the previous task has ended before applying the new candidate. Apply this workspace update and run Ctrl+V once. The runner clears dist before starting. If Minecraft opens, create one new Creative Superflat world with any name, then allow both sessions to run, close and restart automatically. Return the new dist/test/SBT-ACTIVATION-LATEST.zip, even on failure. If no fresh ZIP is exported, report final terminal output; never return stale evidence. No manual debugging, rerun or Ctrl+B requested.
  - Controlling Artifact: [Focused native experiment Task](001-2-1-1-1-1-1-1-1-1-1-lean-native-experiment.task.trace.md)
  - Boundary: Only the scoped integrated client test. Full regression and historical replay explicitly NOT_RUN; native compile and independent lifecycle checks remain mandatory. No Foundation PASS, product acceptance, transport correction or persistence decision.

## Required Context

- candidate
  - Material: Candidate Evidence
  - Material Reference: [Candidate Evidence](001-2-1-1-1-1-1-1-1-1-1-1-focused-candidate.evidence.trace.md)
  - Purpose: Establish actual preparation, source identities and limits.
  - Availability: available
- workflow
  - Material: Clean and focused test decision
  - Material Reference: [Clean and focused test decision](../../../specification/engineering/001-1-1-1-1-clean-and-focused-test.decision.trace.md)
  - Purpose: Preserve the fresh-dist convention and separate strict Build from selected Test.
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
  - Material: Sigma runner-friction evidence
  - Material Reference: [Sigma runner-friction evidence](001-2-1-1-1-1-1-1-1-1-sigma-runner-friction.evidence.trace.md)
  - Purpose: Explain the selected scope and observed operator feedback; not a new native result.
  - Availability: available

## Retained Responsibilities

- technical-work
  - Retained By: Forge
  - Responsibility: Audit returned observations, diagnose any failure, preserve causal lineage, resolve Windows Foundation separately and determine the next bounded action.
  - Retained By Reference: [Forge](../../../roles/001-2-forge.role.trace.md)

## Exclusions And Dependencies

- exclusions
  - Kind: excluded-scope
  - Description: No normal Build, product acceptance, transport correction, remote mutation or other manual test action. All previous dist evidence is disposable; preserve any desired prior result before new execution.
- native-verification
  - Kind: unresolved-dependency
  - Description: Target compilation, native Minecraft startup/shutdown/restart and Windows host behavior remain unverified. Cold dependency downloads may recur because all caches remain inside dist. Full Windows Foundation gate remains open.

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
  - Towards: [001-2-1-1-1-1-1-1-1-1-1-1-focused-candidate.evidence.trace.md](001-2-1-1-1-1-1-1-1-1-1-1-focused-candidate.evidence.trace.md)
  - Value: K6NfGSydoUTrJn9tWk36_WJ0iwzyRBLKG2kF7sL3Wv4

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: n88YXgcLgJp6ZasA68qU-vf6AJjh2ptmp3lUkuGFucM