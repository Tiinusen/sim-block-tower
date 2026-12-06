# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.topic.v1](https://github.com/Tiinex/docs/blob/e33bd7ebea209203f8ea41e966ec7b51d1c27f1c/.topics/.schemas/core/topic/tiinex.topic.v1.schema.md)
  - Created At: 2026-12-03 14:00:49
  - Trace: [001-rooms.trace.md](001-rooms.trace.md)
  - Origin:
    - [relative](001-rooms.trace.md)
- Current
  - Current Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-03 14:29:39
  - Authors: Forge (ChatGPT)
  - Why: Complete exact source-delta review and maintain one semantic owner; preserve historical limitations without implementation.
  - Summary: Room commissioning and materialization
  - Status: ready/local

---

# Room commissioning and materialization

A room is not operational simply because its planned blocks exist. Commissioning verifies that the room can actually perform its function, including access and external dependencies.

## Decision

- State: inherited rule
- Subject: Room commissioning and materialization

- The [versioned room definition](001-4-room-definition.decision.trace.md) supplies the required functional shape and service/route dependencies, not a physical receipt. RoomVolumeReadback.Profile describes section, actual support, air, service, door and route observations and state groups. Require fresh complete observations and canonical bindings; one proof cell or plan fingerprint insufficient. RoomInputBook owns reviewed profiles and latest input/guard. Recipe/Bindings/Digest preserve generation, review/bind/suspend and same-session baseline. Trusted office composition with explicit installation has no legacy fallback; atomic create/commission/bind, no invented facts. Inbox orders original due work, no retroactive income.
- Loaded producer observes world; StoredRoomReader observes saved blocks without loading/writing, with save UUID, journal seal, profile scope/digest and session controls. Saved entity-region reading is separate diagnostic observation, not general absence or custody proof.
- RoomBoundaryWitness and RoomMaterializationBarrier arm local guard before unload, preserve lifecycle/fingerprint and original mutation identities. Rejoin needs actual ENTITY_TICKING, checks bodies/BE/ingress, only original operations and actual readback before release. Seven tested K3 ingress paths are not exhaustive or normal startup acceptance. K3 fixture manipulates only identified own planks.
- OperationalCommissionReceipt is not WorldEffectReceipt. Diagnostic certification and projected-office test seam use synthetic premises. G-U0 remains open; functional offscreen commissioning prohibited until reviewed dependent profile and all gates. Loaded M1 work need not wait for unsafe offscreen activation. Permanent physical blockers require normal safe recovery, not timeout-DONE.

- Partial physical input may establish a stable negative contradiction only if no legitimate functional variant fits the available actual observations; a compatible partial read is never positive FUNCTIONAL. Unknown/partial repair cannot erase known BLOCKED. Require complete fresh physical observation for positive recovery. Latest durable fact is historical, not a certificate. An explicit candidate source binds canonical profile and logical dependency witness at committed idle, consumes ordered monotonic raw-tick observations through the ordinary Post/inbox before calendar advance and original due completion; dequeue after durable ACK/no-write only. Reject late/rewound/same-sealed-tick mutation, partial/missed Post, relevant palette/lifecycle ABA or a discarded sample; keep local sticky inputGap, not a second gap authority. Coverage is session-local and exact interval/profile/condition/lifecycle-bound; ABSENT must mean fully absent, not partial. Do not recover positive authority from historical FUNCTIONAL alone or reuse session coverage after restart. A new complete readback/review may qualify future work, never retroactive money. Unrelated scopes continue.
- The historic I0.17n reviewed-office composition atomically paired `office.create.v1`, `commission.phase.v1(COMMISSIONED)`, and `room.input.bind-commission.v1` in the same frame against WAITING intent; missing or refused profile waited, no legacy fallback. This is a useful candidate mechanism, not permission for offscreen product activation. Historical source/test names `CellInputWatch`, `RoomInputProducer`, `RoomInputInbox.Continuity` identify bounded session observations; original limits (64 watch keys/256 leases, 4096 cell references/8192 reads per Post, 32 inputs/batch) were engineering candidates, not proven production scaling. See [early K3 evidence](../../work/verification-of-historical-evidence/001-7-k3-method.evidence.trace.md) and shared [budgeted execution](../architecture/001-12-budgeted-execution.decision.trace.md). Full body/BE/work/custody and G-U0 remain separate gates. Frozen I0.18zk `KALLKOD/src/main/java/com/simblocktower/foundation/world/CellInputWatch.java` (SHA-256 `e9e0b0edd9a060bdb4b325f685221c82301c4233b75659f3d11229bb89a35210`) independently bounds the transient logical reverse-index to 512 cells per scope, 4096 scopes and 131072 references, rejects a budget overflow, and releases on close on the journal owner thread. Relevant ABA invalidates; unrelated cells do not. These are exact baseline implementation budgets, not game rules, physical observation or production scaling proof.

- Historical I0.17m–I0.17u candidate safeguards: reviewed binding is metadata, not a physical fact or interval authority. Recipe resolution reconstructs canonical section/nodes/edges from existing owners and must reproduce the reviewed digest (old limits 96 KiB per recipe, 256 bindings and 4096 aggregate cell references; not a production scale guarantee). A durable reviewed binding blocks legacy fallback even before a first fact. Reattach at committed idle, with fresh empty session coverage; stale logical dependency/digest or route ABA refuses only the affected scope. An initial observation at the already sealed tick waits for a new tick (`AWAIT_FRESH_TICK`), not a permanent gap; actual rewind or established same-tick edit is refused. Coverage requires an actually applied sample from the current binding before or at the original due (`firstAppliedRaw`), not an old durable fact plus a new interval assertion.
- Stored observation handoff is one-shot: retain the existing chunk lease and lifecycle stamps after asynchronous decode reaches COMPLETE; a new request must not overwrite an untaken sample. At owner-thread `takeSample`, recheck actual absence and exact lifecycle identities; load/unload ABA, untyped event or presence change discards the entire sample and releases the lease. Successful handoff consumes it once. No synchronous IO wait, forced load, positive backfill, generic save-generation authority or interval proof follows. Historical K3r6 sent source preceded this handoff change; do not attribute later local candidate improvements to its native evidence.
- Historical I0.17z boundary candidate: use full block observations and scoped BE checks plus conservative empty actual body AABB; detached acquisition rejects malformed, misplaced or duplicate BE records, BE-capable states and embedded chunk-entity records. This is not a read of separate entity-region storage or complete custody proof. Require typed unload/load identity without intervening ABA, exact original receipts and baseline adjusted only by observed original writes. Partial presence/BLOCK_DATA_ONLY or a live body waits; full mismatch/extra lifecycle keeps a sticky method failure. Exposure stays closed through logical closure and internal release readback, then obtains fresh ordinary input; reboot does not synthesize a live barrier or write permit. These local candidate details remain subject to the actual profile and G-U0 gates above.

- Preserve coherent alternatives for grouped states: a legitimate door/state-group variant must fit the entire observed group, not merely allow each leaf independently. Full physical proof requires current dependency/route observations and rechecking the same ownership and relevant sample after route inspection; BLOCK_DATA_ONLY cannot certify ENTITY_TICKING. Historical RoomVolumeReadback source comparisons identify the older per-sample/certificate helpers, not an additional certification owner; the current profile, materialization and source-gap rules above govern. A preflight certificate cannot survive an intervening change just because its original digest is still known.

- Frozen-source comparison: stored room observations and loaded shutdown fingerprints must exclude block entities in the checked scope; embedded chunk entities also exclude the stored observation. The projected office composition remains diagnostic-only. Rejoin readiness separates WAIT_BOUNDARY from WAIT_BODY and READY using the current original intent, observation and permit state; no positive authority before the required ACK. The implementation's bounded blocker-identity sample (up to 33) is not an exhaustive entity inventory. Preserve the fresh lifecycle and fingerprint/readback checks on rejoin rather than treating an old sample as current.

- The early I0.17b RoomVolumeReadback was current-only ENTITY_TICKING, no writes or certificate: max512 cells, reviewed paths 2–64, max32 nodes/max64 edges and double observation. Its fixture showed a changed external sand cell while section-only readback still passed, omitted support, external fence, stale generation and route revision refusal. A closed-door fixture was not the final room rule. The isolated roomprobe was source-only, production writes denied, actual NeoForge/client/export and physical proof NOT_RUN at that point. Later K3 evidence supersedes that historical execution status only within its tested scope.

- Earlier six-node reception records remain readable but lack a distinct applicant footprint. The frozen v2 layout separately validates every registered node's actual anchor; two different node IDs are not necessarily two safe physical positions. Old registration overloads and direct service APIs cannot bypass the installed commissioning guard. A rejoin witness may capture up to 33 blocker UUIDs for diagnostics; clearing that diagnostic list or matching the stored fingerprints alone cannot establish clear physical volume. Recheck full lifecycle, actual body absence, relevant block entities and fresh fingerprints before accepting current function. The cap bounds diagnostics, not the number of bodies that may exist.

## Basis

IMPLEMENTATION §4; [offscreen certification](../architecture/001-9-offscreen-certification.decision.trace.md), [room function](001-1-function-design.decision.trace.md).

## Consequences

Keep the shared materialization path and distinguish diagnostic certification from product activation; no new room owner or speculative income.


## References

- `IMPLEMENTATION.md` (historical source locator) — archive member `DOKUMENTATION/IMPLEMENTATION.md`, lines 42–46.
- Historical `I0.17b-DOMANKONTRAKT.md` — SHA-256 `9dbfadd2c0393b109c169cb7eee35acc891896a551ce8538c04ddc90c6672cb6`; [original member identity](../../../experiments/preserved/source-provenance/source-members.json).
- Historical `ReceptionBook.java` — SHA-256 `7cb052160b9bc84ad78f873cf88be6d176387a42d07dc512cee415c212ec9dce`; [original member identity](../../../experiments/preserved/source-provenance/source-members.json).
- Historical `ReceptionBook.java` — SHA-256 `81f386ae157d9d0f27fdbf308ed0578efe4f59c58b341d0ab80bcfde70b84e36`; [original member identity](../../../experiments/preserved/source-provenance/source-members.json).
- Historical `ServiceBook.java` — SHA-256 `d869f9f96738942ad65de3a834fd02fdae03e9866efdf09d9dd53180a04e467a`; [original member identity](../../../experiments/preserved/source-provenance/source-members.json).
- Historical `ServiceBook.java` — SHA-256 `f7201924f1de9696b3205048551ffc1eb62be124e6247e8b0c8137b211e666a5`; [original member identity](../../../experiments/preserved/source-provenance/source-members.json).
- Historical `RoomBoundaryWitness.java` — SHA-256 `dfa9bf4899769bc9f2e6489299c93d3fd1ecce5899e8640190818bb6b64283a5`; [original member identity](../../../experiments/preserved/source-provenance/source-members.json).

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-rooms.trace.md](001-rooms.trace.md)
  - Value: ja2vDEZnd5RQ6LxFPu7vflqEi8Xa_ioVp4AXO2LaWe8

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: t3eNMlO2r2kiTKOKzmZoehPrVD3BMiuX7_dPTgtaknM