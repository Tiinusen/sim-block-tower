# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.task.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/task/tiinex.task.v1.schema.md)
  - Created At: 2026-12-06 16:24:58
  - Trace: [001-2-2-1-1-native-boarding-candidate.task.trace.md](001-2-2-1-1-native-boarding-candidate.task.trace.md)
  - Origin:
    - [relative](001-2-2-1-1-native-boarding-candidate.task.trace.md)
- Current
  - Current Schema: [tiinex.evidence.v1](https://github.com/Tiinex/docs/blob/9ef3c2caed38152b1948c93cb45c985786660d91/.topics/.schemas/core/evidence/tiinex.evidence.v1.schema.md)
  - Created At: 2026-12-06 16:42:25
  - Authors: Forge (ChatGPT)
  - Why: Qualify the final local preparation for one actual target test
  - Summary: Prepared grounded native held-capacity candidate
  - Status: ready/local

---

# Grounded native boarding-correction candidate prepared

## Supported Claim Or Question

- Supported Claim Or Question: Can the existing exact boarding-opportunity candidate be delivered for one meaningful held-capacity native execution with automatic, physically qualified player preparation, rather than asking Sigma to debug Creative flight?
- Evidence Role: Actual local source-bound preparation, API review, host negative controls and model typecheck. NOT target compilation or native execution.

## Provenance

- Known Source: [Native candidate Task](001-2-2-1-1-native-boarding-candidate.task.trace.md); [full candidate verification](001-2-2-1-full-candidate-verification.evidence.trace.md); [actual v12 precondition failure](001-1-2-1-1-1-1-1-1-1-1-sigma-v12-return.evidence.trace.md); exact [candidate recipe](../../../../experiments/capacity-and-shared-support/diagnostics/boarding-opportunity/candidate.json); [current historical native fixture adaptation](../../../../scripts/native-diagnostic/src/main/java/com/simblocktower/transportprobe/TransportProbe.java); actual earlier Sigma `allt.zip` returned target source artifact `diag-project/dist/test/build/moddev/artifacts/minecraft-patched-26.3.0.103-sources.jar`.
- Preservation Basis: [Source and preparation receipt](../../../../experiments/capacity-and-shared-support/diagnostics/boarding-opportunity/native-preparation/receipt.json), [52 host control outputs](../../../../experiments/capacity-and-shared-support/diagnostics/boarding-opportunity/native-preparation/runner-controls.txt), [model typecheck](../../../../experiments/capacity-and-shared-support/diagnostics/boarding-opportunity/native-preparation/model-typecheck.txt). The receipt preserves the exact target source archive and five source-member SHA-256 identities, API observations, base/candidate identities and all five changed workflow-file identities. The actual raw external source archive remains in the previous operator return and is not copied into the repository.
- Provenance Limits: Linux/JDK21 local environment; no actual native JDK25 compilation or runtime result. The exact target source artifact from the prior native return was read, not an external web source; no new native binary is claimed. The model typecheck used existing candidate model classes and a disposable no-op signature-only extension of ServerPlayer; it does not simulate client ability synchronization or true ground physics.

## Evidence Material

- API and fixture
  - Material: [Preparation receipt](../../../../experiments/capacity-and-shared-support/diagnostics/boarding-opportunity/native-preparation/receipt.json), [test-only probe](../../../../scripts/native-diagnostic/src/main/java/com/simblocktower/transportprobe/TransportProbe.java).
  - Material Kind: Exact source review and bounded test-only change.
  - Description: v12 failed at player scenario step61 with Creative flight and not grounded. In the actual retained patched target source, Abilities.flying is public; ServerPlayer itself sets flying=false then calls onUpdateAbilities, which sends the abilities packet; ClientPacketListener installs flying from the packet. ServerGamePacketListenerImpl accepts ordinary client flight requests subject to mayFly; LocalPlayer naturally clears Creative flight on ground. The new helper requires a Creative player in the test level without an existing lift ticket, no gravity fence, physically clear stone-supported start cell and no other entity in its two-block volume. It clears flying, synchronizes abilities and performs the existing initial fixture placement, with zero initial velocity. No flight permission removal, onGround write, gravity change, transport movement or receipt fabrication. The same setup helper covers the previously failing separate player initialization. Normal physics and original readiness predicates still require actual onGround, no gravity fence, no flight and the entire player within the origin cell before any queue operation. Capacity trace now retains distinct initial setup and later ready observations. No repeated flight correction after ticket ownership begins.
- target selection
  - Material: [VS Code tasks](../../../../.vscode/tasks.json), [runner](../../../../scripts/native_activation.py), [scenario module](../../../../scripts/native_scenarios/mobility_diagnostics.py), [README](../../../../README.md).
  - Material Kind: Bounded test dispatch change.
  - Description: Ctrl+V explicitly uses v13 --mode test --scenario capacity-held --candidate boarding-opportunity. One direct boot, no seed/reload, no Windows or headless rerun, no control replay. Ctrl+B unchanged; base JSON still transport-integration; runner itself unchanged (v13 and hash unchanged). This temporary explicit test-task override is deliberate for the present formal Handoff and should be removed or replaced at the next qualified selection. Existing candidate staging rejects mismatched recipe/base and builds exact same candidate classes in both inspected ordinary and disposable test compositions. 121 base hashes, four replacements and the same exact recipe hash e63c20037fb1d8db747f406aa311db171c96aacfcef7b12a232d0990131e238c revalidated. All 121 canonical production files and original independent capacity journal oracle unchanged. No production landing.
- local controls
  - Material: [Runner outputs](../../../../experiments/capacity-and-shared-support/diagnostics/boarding-opportunity/native-preparation/runner-controls.txt), [model typecheck](../../../../experiments/capacity-and-shared-support/diagnostics/boarding-opportunity/native-preparation/model-typecheck.txt), [controls](../../../../scripts/activation_checks.py).
  - Material Kind: Actual local verification.
  - Description: 52/52 host controls pass; new checks for exact Ctrl+V candidate scope versus unchanged Ctrl+B/base selection, missing or contradictory grounded evidence (order, duplicate, player identity, ground, flight, ticket), and candidate success cannot omit grounded readiness. Existing strict candidate oracle/intervention controls remain. Full adapted test Java typechecked under JDK21 against existing compiled ZK candidate API-model classes with the source-confirmed no-op signature extension in a disposable stub; exit0 with existing unchecked-reflection warning. The actual target compile remains unverified. No full 54-invocation rerun because exact four-file recipe and original tests unchanged from full candidate verification. No other local gameplay replay requested.
- disposition
  - Material: [Controlling Task](001-2-2-1-1-native-boarding-candidate.task.trace.md), [prior verification](001-2-2-1-full-candidate-verification.evidence.trace.md).
  - Material Kind: Prepared, bounded operator gate.
  - Description: One focused local preparation iteration consumed as planned. One actual target execution remains. Candidate success requires genuine full mixed occupancy and complete independent original journal audit, 120 sampled hold Posts with actual pending journal, one stationary observed pose, no failsafe, actual ground readiness, original arrival/overflow and physical receipts. Missing trigger, contradictory grounding, compile or timeout must remain incomplete or failed rather than be retried automatically. Original negative and normal control already preserved. Even a positive native held result will not prove ordinary loaded BOARD restart/rejoin, general chunk absence, full M1.2, Windows durability or movement/egress improvements. Review returned evidence before landing or further design. No additional Sigma task beyond one world creation and returned ZIP.

## Preservation And Fidelity

- Preservation State: 2398 previous files retained; five explicitly listed workflow/test/documentation files changed. Exact recipe, all active production files, all original tests and historical evidence unchanged. New compact receipts and this Evidence; no compiled outputs, cache, ZIP or worlds in Workspace.
- Fidelity Notes: Keep target source API qualification separate from actual native compile; local model typecheck and host controls cannot prove target physics. Temporary keybinding selects only a disposable candidate, not product.
- Known Losses: No actual JDK25 native build/run, no observed true flight synchronization, no new ordinary recovery evidence. The target source jar is retained externally in Sigma's original return, not duplicated.

## Interpretation Limits

- Does Not Prove: Actual native correction PASS, production landing, native ordinary recovery, Windows durability, speed/egress or M1.2 acceptance.
- Must Not Be Treated As: An automatic retry, a new product rule or permission to waive any physical proof.
- Not Yet Used As: A production change or product acceptance.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-2-2-1-1-native-boarding-candidate.task.trace.md](001-2-2-1-1-native-boarding-candidate.task.trace.md)
  - Value: gdgz4sGvchlgxUPN4TAEkHFPXoygbvZs0SXhKK3pL_4

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: mNT1F8f_HvIizHz_XNDqmOAUh8Zi-CpzlgnOCHJn-VA