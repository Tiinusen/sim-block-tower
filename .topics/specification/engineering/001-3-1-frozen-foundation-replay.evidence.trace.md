# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.evidence.v1](https://github.com/Tiinex/docs/blob/9ef3c2caed38152b1948c93cb45c985786660d91/.topics/.schemas/core/evidence/tiinex.evidence.v1.schema.md)
  - Created At: 2026-12-03 18:52:13
  - Trace: [001-3-current-quality.evidence.trace.md](001-3-current-quality.evidence.trace.md)
  - Origin:
    - [relative](001-3-current-quality.evidence.trace.md)
- Current
  - Current Schema: [tiinex.evidence.v1](https://github.com/Tiinex/docs/blob/9ef3c2caed38152b1948c93cb45c985786660d91/.topics/.schemas/core/evidence/tiinex.evidence.v1.schema.md)
  - Created At: 2026-12-05 18:18:08
  - Authors: Forge (ChatGPT)
  - Why: Bind actual local execution of the restored I0.18zk baseline to the engineering evidence lineage
  - Summary: Exact archive-independent local Foundation compile and verification replay
  - Status: ready/local

---

# Frozen Foundation replay and development-baseline qualification

## Supported Claim Or Question

- Supported Claim Or Question: Can the archive-independent inactive I0.18zk source transfer restore and execute the historical Foundation verification list, and can the retained ZK local model runner execute from the same package?
- Evidence Role: New bounded local execution against frozen source; a source-activation feasibility result, not a new product or milestone acceptance.

## Provenance

- Known Source: [Frozen source manifest](../../../experiments/preserved/frozen-baseline/source-manifest.json), SHA-256 `81d9f0df586880863c66032c4cb741ca8a8e1cb6d81883f1003fe2af72b564a8`; original I0.18zk archive SHA-256 `1a86a8110c301cd0b417ad82bc853a13892036b51b4d2406a5580b5da1accb1f`.
- Preservation Basis: Exact 329-member restoration, compile input identity and individual stdout/stderr/exit receipts are retained in the natural experiment.
- Provenance Limits: Forge local Linux/JDK21 execution, not independent review, NeoForge/Minecraft execution, JDK25 build or installed Windows acceptance.

## Evidence Material

- foundation-replay
  - Material: [Frozen Foundation replay receipt](../../../experiments/preserved/foundation-regression/evidence/frozen-foundation-replay-20261205.json), SHA-256 `85da37a1847ad94f4f70297a9f93e822f78a3be6da26afdb7cec0c4b5ad67690`.
  - Material Kind: Exact source-bound compilation and individual process receipts.
  - Description: `make test EXPERIMENT=frozen-source` restored all 329 members, including 328 original checksum entries. Compiled the 94 production and 56 test Foundation Java files together with `javac --release 21 -encoding UTF-8`; exit 0, 706 class files. Ran all 54 main classes named in the exact restored `KOR-RENA-TESTER.sh` individually in the restored working directory, including 52 JVM suites, ArchitectureGate and SourceMetrics; all exit 0, no retry. OpenJDK 21.0.12.1. No source modification. This is equivalent invocation coverage of the historical list, not execution of its shell wrapper.
  - Material Limits: No adapter production build, active source activation, native world/body acceptance or proof of scale outside the actual fixtures.
- zk-model-recheck
  - Material: [Frozen-source local model recheck](../../../experiments/capacity-and-shared-support/evidence/migration-zk-local-replay/frozen-source-recheck.json); [original ZK evidence and failed witness](../../work/verification-of-historical-evidence/001-4-zk-local-candidates.evidence.trace.md).
  - Material Kind: One new exact local API-model execution with preserved scoped result lines and input identities.
  - Description: `make test EXPERIMENT=zk-models` exited 0; shared floor 393 checks, five supports, ten effects, three final bodies, both original uses at handoff, zero pending supports/mandates; capacity step182, 742 writes, 21 original arrivals and unique landings, one overflow, 26 groups, 263/263 client frames/ACKs. No rerun or selection for PASS. The prior underfilled departure remains an open intermittent failure; no cause or stability conclusion.
  - Material Limits: Same local model, no new negative control or native result. Repeated success telemetry reduced to scoped terminal lines; decisive earlier negative journal/trace unchanged.

## Preservation And Fidelity

- Preservation State: Keep the exact compile/source/run receipt and compact local model result with the existing experiments. Restore and execute from the existing frozen manifest and retained runner; no second active production tree.
- Fidelity Notes: Suite and gate exit codes are scoped execution observations, not migration or product acceptance. Exact test input list and original runner identity are in the receipt.
- Known Losses: No exact new class binaries or repeated successful model trace/journal retained. No actual Minecraft or JDK25 build attempted.

## Interpretation Limits

- Does Not Prove: Stable ZK capacity in all runs, native transport or shared support, M1.2 acceptance, or a runnable product mod.
- Must Not Be Treated As: An approved migration or permission to activate product source.
- Not Yet Used As: A substitute for independent material review and Sigma acceptance.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-3-current-quality.evidence.trace.md](001-3-current-quality.evidence.trace.md)
  - Value: -WDjDlnqWfAIRGi-SuN2lwa90gzcjRGEqUyJrWYCYng

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: Y4JJIvGOWXxfADRF6ixLVwnLXtrYNI5la9E1vPcSV3E