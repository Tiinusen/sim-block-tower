# Loaded stationary BOARD rejoin candidate

This is an isolated successor recipe to `../boarding-opportunity/candidate.json`.
Neither canonical production sources nor historical fixture sources are edited.
The unchanged 4-file timer recipe is extended in LiftStepper and NativeLiftAccess.
Use the active canonical baseline as input, not already patched source.

From the workspace root with Python 3 and JDK 21, use distinct empty disposable
output directories:
```
python -B experiments/capacity-and-shared-support/diagnostics/loaded-board-recovery/run.py --output dist/test/loaded-board-rejoin-reproduce
python -B experiments/capacity-and-shared-support/diagnostics/loaded-board-recovery/audit_recovery.py dist/test/loaded-board-rejoin-reproduce/recovery.tsv.journal
python -B experiments/capacity-and-shared-support/diagnostics/loaded-board-recovery/verify_full_candidate.py --output dist/test/boarding-full-loaded-rejoin-reproduce
```
The original positive capacity oracle and original independent journal audit
are unchanged; the held arm retains the prior diagnostic observation only.
The recovery witness uses a normal FileJournal stop/open, existing SavedData
and model level/body objects, a new runtime and new LocalPlayer at the retained
server pose. It is not native serialization, native login or a fresh JVM.
The compact `evidence/execution-summary.json` records all five attempts,
including the four test-only failures. The final Java source is the corrected
witness; `evidence/recovery-journal-audit.json` independently validates attempt 5.
The full Foundation run uses the final candidate recipe and all 54 unchanged
original invocations. The original full receipts, logs, journals and failed
test-source snapshots are in the detached evidence archive identified by
`evidence/archive-manifest.json`, not in the tracked tree. For exceptional
audit, obtain that exact archive (or the exact predecessor carrier), verify its
hash and member identities, and extract to a disposable directory outside Git.
For example, run `audit_recovery.py` against the extracted
`evidence/attempt-5-recovery.tsv.journal`. Normal reproduction needs no archived
run outputs; rerun the source commands above into disposable `dist/test/`.

Next: prepare a qualified two-start native witness. Resume the same native
save without re-running configuration/admission/body creation, reconstruct
only reviewed adapter configuration from persisted state, prove native body
and BrainFence availability, enforce the normal save/stop boundary, a fresh
client connection and phase-specific readback. The model's retained entity
objects and modeled login placement cannot establish those facts. The prior
native held PASS covers the previous timer recipe only. No canonical landing,
native recovery acceptance, general waiting-body or unloaded recovery, or
Windows managed durability waiver is implied.

## Selected native verification (005-1-1 successor)

`Ctrl+V` selects `loaded-board-recovery` with its exact isolated four-file
candidate recipe. Ctrl+B remains the ordinary canonical product. This is
one focused recovery question, not the broad regression suite. Create one
new Creative Superflat world on the first boot and leave the client focused.
The first boot stages original 22 requests, reaches actual mixed BOARD with
the leading player already riding and at least one outstanding offer, records
original ticket/body/car identities, stops the runtime, then exits normally.
Only if terminal trace, raw journal, original mixed custody, saved native
marker and level data all qualify will the host move the stopped save into
the fresh second client directory and quick-load it. No third boot or retry.
The second boot uses persisted geometry and the reviewed station profiles,
no new fixture commands, teleport, body or ticket creation. It requires a
new unarmed session, actual loaded original bodies, fresh rejoin, conservative
offer settlement, original verified close and first physical motion. The
host audits both raw journal boundaries, original prefix and exact compiled
native class identity; a missed checkpoint, timeout, failure or incomplete
shutdown stops the sequence. Return `dist/test/SBT-ACTIVATION-LATEST.zip`
also on failure.

Local reproducer (JDK 21, API doubles, not native JDK25):
```
python -B experiments/capacity-and-shared-support/diagnostics/loaded-board-recovery/verify_native_profile_model.py --output dist/test/board-recovery-profile-reproduce
```
The exact new native probe compiled against the staged candidate and retained
API doubles with two explicitly model-only compatibility shims; the model
executes the real checkpoint and resume methods. Both original model oracles
and the new profile/journal oracle pass, including six host negative controls.
See `evidence/native-profile-model-summary.json` for actual compact outcomes
and identities. No new native compilation, Minecraft run or actual native
serialization/reconnect proof has yet occurred. The selected native batch
itself is the next verification gate; do not land product code based on this
model. Ordinary product source bytes and previous model witnesses are unchanged.
