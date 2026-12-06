# Disposable boarding-opportunity candidate

Do not apply these edits directly to the production tree. The candidate is a hash-bound four-file delta against the unchanged active sources. Run from the workspace root with Python assertions enabled and JDK21:

```
python3 -B experiments/capacity-and-shared-support/diagnostics/boarding-opportunity/run.py --output dist/test/boarding-opportunity-new
python3 -B experiments/capacity-and-shared-support/diagnostics/boarding-opportunity/verify_affected.py --output dist/test/boarding-opportunity-new
```

The first command verifies the historical exact input identities, applies only the declared replacement pairs to a disposable compilation and runs the same original mixed capacity oracle and journal replay for control and 120-Post hold. Inspect every subprocess exit and actual hold marker, not top-level runner exit alone. The second uses separate clean candidate Foundation and current test class directories, restores exact compatibility fixtures, runs the affected suites and a test-only extension. It does not claim native compilation or full product acceptance. The initial verification setup attempts and corrected scope are preserved in evidence/comparison.json.

Candidate timing semantics: count one journal-unfenced ordinary runtime Post before the lane pump, never calendar catch-up or a raw ordinal jump. The Fleet starts the window at committed BOARD entry, owns expiration for offers, safe returns and closure, and discards the window on departure. Adapter NPC/player target choice uses the same predicate. No new journal schema, custody state, world effect or clock owner. Recovered BOARD starts expired under runtime policy, but proof of actual boarding is considered first and unverified return cannot erase custody; direct non-runtime calls retain the old calendar policy. This is a conservative candidate recovery choice, not a fully qualified final policy. Do not equate journal-unfenced with actual available physical path. Before canonical landing, review native restart and loaded/unloaded semantics, the existing explicit scheduler/clock contract and candidate-specific native source identity gate. A new timing policy must not silently change offscreen or time-skip behavior. Existing speed and egress tasks remain independent.
