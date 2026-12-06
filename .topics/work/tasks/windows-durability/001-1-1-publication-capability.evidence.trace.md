# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.task.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/task/tiinex.task.v1.schema.md)
  - Created At: 2026-12-06 05:25:10
  - Trace: [001-1-qualify-platform-capability.task.trace.md](001-1-qualify-platform-capability.task.trace.md)
  - Origin:
    - [relative](001-1-qualify-platform-capability.task.trace.md)
- Current
  - Current Schema: [tiinex.evidence.v1](https://github.com/Tiinex/docs/blob/9ef3c2caed38152b1948c93cb45c985786660d91/.topics/.schemas/core/evidence/tiinex.evidence.v1.schema.md)
  - Created At: 2026-12-06 12:43:04
  - Authors: Forge (ChatGPT)
  - Why: Local primitive evidence and explicit remaining capability blocker
  - Summary: First directory publication capability diagnostic
  - Status: ready/local

---

# Directory-publication diagnostic: current primitive and portability boundary

## Supported Claim Or Question

- Supported Claim Or Question: Which storage guarantees are required at the managed offline generation cutover, which current primitives are established, and does a portable substitute have sufficient evidence to implement?
- Evidence Role: First bounded local diagnostic of the existing Task; source comparison, historical operator evidence, official API contract review and two disposable Linux primitive observations.

## Provenance

- Known Source: The preceding qualified roadmap carrier; exact [HeadlessSave](../../../../src/main/java/com/simblocktower/foundation/HeadlessSave.java), [FileJournal](../../../../src/main/java/com/simblocktower/foundation/journal/FileJournal.java), [HeadlessSaveSuite](../../../../src/test/java/com/simblocktower/foundation/HeadlessSaveSuite.java), [HeadlessIntegrationSuite](../../../../src/test/java/com/simblocktower/foundation/HeadlessIntegrationSuite.java), [Sigma original Windows result](../source-activation/001-2-1-1-1-1-sigma-client-result.evidence.trace.md), [historical platform boundary](../../../specification/engineering/001-3-current-quality.evidence.trace.md), [later Linux receipt](../source-activation/001-2-1-1-1-1-1-1-native-diagnostic-candidate.json), actual local execution.
- Preservation Basis: [Compact probe receipt](001-1-directory-publication-probe.json) retains exact input hashes, both attempted execution outputs, target scope and baseline comparison. [Probe source](../../../../experiments/windows-durability/DirectoryPublicationProbe.java) is test-only and outside canonical production and selected native scenario.
- Provenance Limits: Linux/JDK21/overlay filesystem only. Original full Linux composition receipt matches 176/177 active input bytes; the sole mismatch is the subsequently corrected CheckpointRetentionSuite, which matches the later 54/54 candidate receipt. All 121 production members match that later receipt. No new full regression or target Windows execution. The existing negative Windows observation is not a new experiment.

## Evidence Material

- publication-contract
  - Material: HeadlessSave and FileJournal active source, identified above.
  - Material Kind: Exact source review
  - Description: HeadlessSave takes the exclusive save.lock; initialization creates a candidate journal and forces directory metadata before publishing CURRENT. Rotation requires idle owner, exports a forced checkpoint, restores and verifies base+1, forces the parent directory, writes and forces CURRENT temporary bytes, atomically replaces CURRENT, then forces directory again. An uncertain rotation fences the manager; reopening reads only CURRENT, rejects missing/invalid generations, never silently falls back. Existing process-abort tests target CANDIDATE_WRITTEN, CANDIDATE_VERIFIED and POINTER_REPLACED, plus malformed/missing selection, exclusive owner and native world seal. HeadlessIntegrationSuite exercises 30-day continuous versus rotated digest equivalence. FileJournal.append forces transaction bytes before acknowledging, and writeCheckpoint forces bytes but explicitly does not claim active-generation publication. No other active src/main Java file references HeadlessSave; this is managed offline rotation, not ordinary native append/save binding. The distinction does not waive strict verification.
- actual-probe
  - Material: [Compact probe receipt](001-1-directory-publication-probe.json)
  - Material Kind: actual local execution and source identity
  - Description: On Linux/JDK21 overlay, file force, pre-publication directory force, atomic replacement of an existing pointer, post-publication directory force and normal readback/retention all reported PASS. First preliminary attempt used separate force handles after writing; corrected same-handle write/force and repeated once (exit 0, 0.760s). Both outputs retained. Target recipe for later bounded batch: use actual target java, run source-file mode `java experiments/windows-durability/DirectoryPublicationProbe.java dist/diagnostic` from Workspace root with a 20s outer process timeout; disposable unique directory deleted in finally; retain stdout/stderr/exit, JDK/OS/filesystem and exact source SHA-256. Inspect each observation, not exit code alone. Expected discriminating outcomes: directory-force fails on target as previously observed while atomic replacement/reopen may succeed; either observation does not establish missing durability. No Gradle, Minecraft, or production journal needed.
- contract-review
  - Material: [Java 25 FileChannel.force](https://docs.oracle.com/en/java/javase/25/docs/api/java.base/java/nio/channels/FileChannel.html#force(boolean)); [Java 25 Files.move](https://docs.oracle.com/en/java/javase/25/docs/api/java.base/java/nio/file/Files.html); [Microsoft FlushFileBuffers](https://learn.microsoft.com/en-us/windows/win32/api/fileapi/nf-fileapi-flushfilebuffers); [Microsoft MoveFileEx](https://learn.microsoft.com/en-us/windows/win32/api/winbase/nf-winbase-movefileexa).
  - Material Kind: official API documentation consulted in this iteration
  - Description: FileChannel.force documents force of file changes made via the channel, not a portable parent-directory publication primitive. Files.move ATOMIC_MOVE ignores other options and replacement of an existing target is implementation-specific. FlushFileBuffers requires a GENERIC_WRITE handle; the documented MoveFileEx write-through guarantee expressly describes copy-and-delete flush as well as waiting for the move. None of these reviewed contracts establishes the full existing pre/post parent-directory barrier with non-admin Java on the target. No universal Windows impossibility claim and no tested native replacement.
- disposition
  - Material: [Correction Task](001-2-close-managed-journal-regression.task.trace.md); [transport diagnosis Task](../transport-stability/001-1-boarding-expiry-diagnosis.task.trace.md); [active JVM regression script](../../../../scripts/run_active_foundation.py)
  - Material Kind: bounded technical assessment
  - Description: Current Windows implementation is unsupported on the observed target (AccessDenied on directory open); do not suppress it or use normal readback as proof of durability. Correction remains blocked on a justified alternative. One local diagnostic iteration consumed against 1–2; one remaining bounded review of a design preserving the same durable publication and fail-closed contract, including whether avoiding directory namespace changes is feasible. If no candidate can be justified, stop and explicitly disposition the capability/dependency; no repeated workaround attempts. Target probe is ready for a combined operator batch only if it can change a design decision. Strict baseline remains open. Separately, the active regression script currently asserts original production hashes: later genuine behavior changes require an explicit reviewed active-source identity update mechanism while immutable transfer checks and regression oracles remain strict. This is a discovered integration prerequisite, not authorization to change build tooling now.

## Preservation And Fidelity

- Preservation State: Actual local source and result retained; historical bytes unchanged; generated files remain disposable.
- Fidelity Notes: Original errors and known limits preserved. First local probe flaw corrected explicitly; no conflation of candidate verification and actual native test.
- Known Losses: No new Windows probe, no power-loss fault injection, no independently verified native alternative.

## Interpretation Limits

- Does Not Prove: Full Windows support, successful managed rotation on Windows, physical power-loss safety, gameplay correctness, or strict baseline closure.
- Must Not Be Treated As: a justification to weaken the durability contract or alter the transport Task prerequisite.
- Not Yet Used As: authority for a product change; next correction Task still blocked.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-1-qualify-platform-capability.task.trace.md](001-1-qualify-platform-capability.task.trace.md)
  - Value: U9OaNAfZloFsPIpU8u6E3pGCDm9WFgjIuI2BoMyNY28

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: pzSgxSSgRAD342eI8x3pIHJPrBuqVbEi5vSXA2wHSOE