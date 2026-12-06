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
