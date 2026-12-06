# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.evidence.v1](https://github.com/Tiinex/docs/blob/9ef3c2caed38152b1948c93cb45c985786660d91/.topics/.schemas/core/evidence/tiinex.evidence.v1.schema.md)
  - Created At: 2026-12-06 01:31:41
  - Trace: [001-2-1-1-1-1-1-1-native-diagnostic-candidate.evidence.trace.md](001-2-1-1-1-1-1-1-native-diagnostic-candidate.evidence.trace.md)
  - Origin:
    - [relative](001-2-1-1-1-1-1-1-native-diagnostic-candidate.evidence.trace.md)
- Current
  - Current Schema: [tiinex.handoff.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/coordination/handoff/tiinex.handoff.v1.schema.md)
  - Created At: 2026-12-06 01:33:18
  - Authors: Forge (ChatGPT)
  - Why: Bounded operator-only native execution after local preparation
  - Summary: Forge to Sigma: Windows native diagnostic
  - Status: ready/local

---

# Forge to Sigma: bounded Windows native diagnostic

## Handoff Parties

- Purpose: Attempt the actual isolated Minecraft client start, stop and same-save restart against the canonical production candidate while retaining the unresolved Windows Foundation gate.
- From: Forge
- From Kind: role
- From Reference: [Forge](../../../roles/001-2-forge.role.trace.md)
- To: Sigma
- To Kind: role
- To Reference: [Sigma](../../../roles/001-1-sigma.role.trace.md)

## Transfers

- windows-native-diagnostic
  - Transfer Kind: work
  - Description: Apply the new workspace candidate in the Windows project. Run Ctrl+V once. If Minecraft opens, create one Creative Superflat world with any name, then allow both sessions to run, close and restart automatically. Return the newly generated dist/test/SBT-ACTIVATION-LATEST.zip, including failure; if export fails, provide final terminal lines or the reported raw result path. No EULA interaction, manual debugging, rerun or Ctrl+B requested.
  - Controlling Artifact: [Windows portability Task](001-2-1-1-1-1-1-windows-portability.task.trace.md)
  - Boundary: Only bounded local diagnostic execution. Continue beyond Foundation solely if the runner qualifies the two exact known Windows directory-sync failures and every other Foundation check passes. This is not a Foundation PASS, a change to product acceptance or delegation of persistence decisions.

## Required Context

- candidate
  - Material: Candidate Evidence
  - Material Reference: [Candidate Evidence](001-2-1-1-1-1-1-1-native-diagnostic-candidate.evidence.trace.md)
  - Purpose: Establish actual local verification and the limits of the diagnostic.
  - Availability: available
- candidate-receipt
  - Material: Compact candidate receipt
  - Material Reference: [Compact candidate receipt](001-2-1-1-1-1-1-1-native-diagnostic-candidate.json)
  - Purpose: Identify tested candidate and preserved local results.
  - Availability: available
- execution
  - Material: Native runner
  - Material Reference: [Native runner](../../../../scripts/native_activation.py)
  - Purpose: Actual executable for Ctrl+V and controlled continuation.
  - Availability: available
- process
  - Material: Operator evidence process v2
  - Material Reference: [Operator evidence process v2](../../../processes/operator-evidence/001-operator-evidence-process.trace.md)
  - Purpose: Explicitly select the bounded operator process and re-ground its relevant positions.
  - Availability: available

## Reference Context

- prior-result
  - Material: Sigma Windows evidence
  - Material Reference: [Sigma Windows evidence](001-2-1-1-1-1-sigma-client-result.evidence.trace.md)
  - Purpose: Distinguish new attempt from prior 51/54 run.
  - Availability: available

## Retained Responsibilities

- technical-work
  - Retained By: Forge
  - Responsibility: Audit returned evidence and its identity, diagnose any failure, preserve causal lineage, resolve Windows directory durability separately, and decide the next technical action.
  - Retained By Reference: [Forge](../../../roles/001-2-forge.role.trace.md)

## Exclusions And Dependencies

- exclusions
  - Kind: excluded-scope
  - Description: No normal Build, product acceptance, transport correction, remote mutation or other manual test action. Generated material stays disposable in dist.
- native-verification
  - Kind: unresolved-dependency
  - Description: Actual NeoForge compilation and Minecraft start/stop/restart are not yet observed for this candidate; the two managed-headless Windows failures remain open.

## Completion Expectation

- Signal Kind: result
- Signal Meaning: A newly produced result ZIP from this run, or observed terminal/export failure, supplied directly in chat. Forge authors the subsequent Evidence with Sigma provenance; no operator-authored Trace required.
- Return To: Forge
- Return To Reference: [Forge](../../../roles/001-2-forge.role.trace.md)

## Interpretation Limits

- Does Not Mean: Sigma has already executed this work, or that source activation or Windows portability is accepted.
- Must Not Be Used To Claim: Foundation success when blocked, actual native success before evidence, product acceptance or wider responsibility transfer.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-2-1-1-1-1-1-1-native-diagnostic-candidate.evidence.trace.md](001-2-1-1-1-1-1-1-native-diagnostic-candidate.evidence.trace.md)
  - Value: hrNDwzEdIHQAOS_hHoLP1DXdln3ffm26o6krZTw7IMw

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: mrWOhPbS9N1LJ6-FhHSiccG4p_Vf-W2mE7ckhNC36_Y