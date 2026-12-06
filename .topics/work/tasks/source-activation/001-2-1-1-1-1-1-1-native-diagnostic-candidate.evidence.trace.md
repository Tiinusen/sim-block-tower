# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.task.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/task/tiinex.task.v1.schema.md)
  - Created At: 2026-12-06 01:28:37
  - Trace: [001-2-1-1-1-1-1-windows-portability.task.trace.md](001-2-1-1-1-1-1-windows-portability.task.trace.md)
  - Origin:
    - [relative](001-2-1-1-1-1-1-windows-portability.task.trace.md)
- Current
  - Current Schema: [tiinex.evidence.v1](https://github.com/Tiinex/docs/blob/9ef3c2caed38152b1948c93cb45c985786660d91/.topics/.schemas/core/evidence/tiinex.evidence.v1.schema.md)
  - Created At: 2026-12-06 01:31:41
  - Authors: Forge (ChatGPT)
  - Why: Preserve local candidate verification before Windows transfer
  - Summary: 54/54 Linux Foundation, bounded native diagnostic candidate
  - Status: ready/local

---

# Windows diagnostic candidate: local verification and bounded native continuation

## Supported Claim Or Question

- Supported Claim Or Question: Does the corrected test and explicitly bounded diagnostic runner preserve the Foundation gate while enabling the next native experiment?
- Evidence Role: Forge local candidate verification; Windows and Minecraft remain unexecuted for this candidate.

## Provenance

- Known Source: [Sigma Windows result](001-2-1-1-1-1-sigma-client-result.evidence.trace.md), [historical quality evidence](../../../specification/engineering/001-3-current-quality.evidence.trace.md), actual active Foundation receipt and runner controls, locally executed on Linux with JDK 21.0.12.1. No JDK25 available locally.
- Preservation Basis: [Compact candidate receipt](001-2-1-1-1-1-1-1-native-diagnostic-candidate.json) records full suite exits, compile/negative results, checkpoint output, runner controls and source SHA-256 identities. Initial tool time limit interrupted a run at 13 suites; a separate fresh full run completed 54/54.
- Provenance Limits: Linux JVM verification does not establish Windows behavior or NeoForge compile; native preflight actually stopped for absent JDK25 and exported a valid diagnostic ZIP.

## Evidence Material

- checkpoint-correction
  - Material: [CheckpointRetentionSuite](../../../../src/test/java/com/simblocktower/foundation/CheckpointRetentionSuite.java)
  - Material Kind: active test source
  - Description: Compare complete journal bytes only after both exclusive owners close; independent equivalent no-export control. Updated active hash in [source map](../../../../experiments/preserved/foundation-regression/activation-source-map.json). All production files unchanged.
- diagnostic-boundary
  - Material: [Native runner](../../../../scripts/native_activation.py) and [runner controls](../../../../scripts/activation_checks.py)
  - Material Kind: candidate source and verification
  - Description: All Foundation suites run; only Windows Test with the exact two known HeadlessSave.forceDirectory access-denied failures and every other gate passing can proceed diagnostically. Build remains strict. Diagnostic native completion with Foundation blocked is not PASS. 16 local runner controls passed.
- local-verification
  - Material: [Compact candidate receipt](001-2-1-1-1-1-1-1-native-diagnostic-candidate.json)
  - Material Kind: derived compact execution receipt
  - Description: 54/54 Foundation invocations, both compilation stages and negative architecture control passed on Linux. Migration guard passed. No actual game launch, client compilation, Windows repeat or persistence guarantee established.

## Preservation And Fidelity

- Preservation State: Compact receipt and source identities retained; disposable raw outputs remain outside durable project source.
- Fidelity Notes: Suite names and exit results preserved; checkpoint output and controls retained; absolute local paths omitted from derivative.
- Known Losses: Full successful logs and redundant compiler argument lists omitted; no native evidence exists for this candidate.

## Interpretation Limits

- Does Not Prove: Windows checkpoint correction, Windows directory durability, native build or lifecycle success, transport correctness or product acceptance.
- Must Not Be Treated As: a relaxation of the strict Foundation build gate or authorization to ignore further failures.
- Not Yet Used As: closure of source activation; actual Windows diagnostic required.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-2-1-1-1-1-1-windows-portability.task.trace.md](001-2-1-1-1-1-1-windows-portability.task.trace.md)
  - Value: KWGh2Jrfc8LesFzNtLKM7zw1VI2tscycquvCMuGsagA

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: hrNDwzEdIHQAOS_hHoLP1DXdln3ffm26o6krZTw7IMw