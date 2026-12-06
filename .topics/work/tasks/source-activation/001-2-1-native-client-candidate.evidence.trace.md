# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.task.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/task/tiinex.task.v1.schema.md)
  - Created At: 2026-12-05 19:39:18
  - Trace: [001-2-native-lifecycle-smoke.task.trace.md](001-2-native-lifecycle-smoke.task.trace.md)
  - Origin:
    - [relative](001-2-native-lifecycle-smoke.task.trace.md)
- Current
  - Current Schema: [tiinex.evidence.v1](https://github.com/Tiinex/docs/blob/9ef3c2caed38152b1948c93cb45c985786660d91/.topics/.schemas/core/evidence/tiinex.evidence.v1.schema.md)
  - Created At: 2026-12-05 22:08:30
  - Authors: Forge (ChatGPT)
  - Why: Retain the actual correction, provenance and distinct native execution blocker
  - Summary: Prepared client smoke and locally verified failure/evidence handling
  - Status: ready/local

---

# Integrated-client activation candidate and corrected operator delivery

## Supported Claim Or Question

- Supported Claim Or Question: Can the selected activation Test reuse the qualified historical client lifecycle instead of a dedicated-server consent gate, while keeping production source identical and automatically returning scoped evidence?
- Evidence Role: Candidate preparation and actual local verification only; target build, client, integrated runtime and dedicated runtime are NOT_RUN.

## Provenance

- Known Source: Carrier 004-1-1 [activation candidate](001-1-2-native-activation-candidate.evidence.trace.md), [native lifecycle recipe](../../verification-of-historical-evidence/001-16-native-test-lifecycle.evidence.trace.md), preserved `00-START-K3-WINDOWS.bat`, `CONFIGURE-TEST-CLIENT.ps1`, `TEST-CLIENT-OPTIONS.defaults.txt`, `PREPARE-K3-RESTART.ps1` and `K3ClientAutoShutdown.java`/`K3RoomProbe.java`; Sigma's screenshot of the old EULA stop and hidden dist. No part archives were needed.
- Preservation Basis: [Compact actual local receipt](../../../../experiments/preserved/foundation-regression/evidence/native-client-candidate-20261205.json) with exact predecessor digest, source input identities, changed-file identities, 54 separate suite outcomes, negative control, 15 runner results and actual failed preflight ZIP identity.
- Provenance Limits: Linux JDK21 and system Python; no JDK25 or target compilation available. Actual client/Quick Play and Windows process handling unverified. ModDevGradle run working directory, external runtime dependency and program arguments were cross-checked against official documentation at https://docs.neoforged.net/toolchain/docs/plugins/mdg/ and https://github.com/neoforged/ModDevGradle ; Quick Play folder-name argument against Mojang's https://feedback.minecraft.net/hc/en-us/articles/14594878948237-Minecraft-Java-Edition-Snapshot-23w14a . These are method references, not proof of this pinned version's execution.

## Evidence Material

- product-identity
  - Material: [Receipt](../../../../experiments/preserved/foundation-regression/evidence/native-client-candidate-20261205.json).
  - Material Kind: Exact source byte comparison against parent carrier.
  - Description: All 121 active production members remain byte-identical; no original member deleted. Product build configuration unchanged, no game rules/transport/profile change. Foundation 54/54 invocations exit zero and negative architecture control passed again. Actual compiled native product membership and dependency gate await Windows build.
- test-observer
  - Material: [launcher](../../../../scripts/native_activation.py), [separate pinned client build](../../../../scripts/native-client/build.gradle), [server observer](../../../../scripts/native-client/src/main/java/com/simblocktower/activationtest/ActivationTest.java), [client shutdown](../../../../scripts/native-client/src/main/java/com/simblocktower/activationtest/ActivationClient.java), [signals](../../../../scripts/native-client/src/main/java/com/simblocktower/activationtest/ActivationSignals.java), [options](../../../../scripts/native-client/TEST-CLIENT-OPTIONS.defaults.txt).
  - Material Kind: Prepared source candidate with explicit test/production boundary.
  - Description: Separate staged project contains only observer code; already inspected candidate JAR is its sole product runtimeOnly dependency; test metadata requires matching product. New client game directory, exact pinned NeoForge and Gradle, defaults copied from migrated historical recipe. Observer admits one local Creative flat overworld player and 200 Posts; no product mutation or second runtime. New session UUID for each boot. On terminal marker the client invokes ordinary Minecraft.stop; Python gates actual exit, actual production log markers, journal frames/hash chain, exact persisted save marker and level.dat; only after first phase passes authorize Quick Play into exact sole save folder. Second-phase identity and previous seal/readback are independently checked. Startup 1200s, world creation/rejoin 300s, observer 120s (server own 90s deadline), ordinary shutdown 90s, failure stop grace 60s then bounded process-tree termination if necessary; compilation commands have separate deadlines. Failure is never PASS. Native dedicated classloading remains open.
- control-and-export
  - Material: [15 control tests](../../../../scripts/activation_checks.py), [workflow Decision](../../../specification/engineering/001-1-1-1-client-test-workflow.decision.trace.md), [VS Code settings](../../../../.vscode/settings.json), [README](../../../../README.md).
  - Material Kind: Actual local synthetic tests and actual missing-toolchain preflight.
  - Description: All 15 control tests pass; additional cases reject stale/missing terminal, premature zero exit, wrong restart world, observer FAIL, unauthorized restart, more than one save and timeout even when graceful shutdown succeeds. Exact 121 product members/7 observer inputs checked separately. Dependency-free Java marker codec compiled on actual JDK21 (not native API compile). New actual failed preflight due to missing JDK25 produced a CRC-verified latest ZIP with BLOCKED_OR_FAILED and native/client NOT_RUN. VS Code no longer hides dist; search/Git exclusions preserved. Stable latest result copy only after verification, actual fallback printed; raw directory reported if export fails. Initial local control failures exposed and corrected a missing latest-copy implementation; notebook Python's injected runtime warmup required system Python for reliable subprocess timing.

## Preservation And Fidelity

- Preservation State: New client observer, launcher delta, qualified workflow decision and compact receipt; preceding full carrier preserves the exact old launcher and decision. Existing historical launchers remain unchanged. No original archive recovery, no generated world/JAR/ZIP/cache included in the repository or successor snapshot.
- Fidelity Notes: Prior actual native recipe informs the client harness, but this exact new native harness has not run. Dist visibility configuration confirmed locally; actual VS Code Windows rendering awaits Sigma. Separate actual dedicated smoke and native compile remain open.
- Known Losses: Screenshot alone does not establish prior ZIP presence or contents. Local toolchain cannot execute JDK25/NeoForge. Actual Quick Play behavior, runtime-only JAR discovery, client stop and Windows process-tree behavior must be observed; export cannot be guaranteed if Python cannot start, storage fails or process is externally killed.

## Interpretation Limits

- Does Not Prove: Actual Windows build, native client launch, second boot, dedicated side safety, transport or product acceptance.
- Must Not Be Treated As: A completed lifecycle Task or proof of native PASS.
- Not Yet Used As: A native result; request one consolidated Ctrl+V execution from Sigma, one new Creative Superflat world, return latest ZIP even on failure.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-2-native-lifecycle-smoke.task.trace.md](001-2-native-lifecycle-smoke.task.trace.md)
  - Value: Nt2gyTopkCuf4gBVrbV5wEtoDwGi32pwtFt85GUTux8

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: YTnZezpyo0E0kNdx0ks4FD7FYfW7qLwfcKRCKlyVIMk