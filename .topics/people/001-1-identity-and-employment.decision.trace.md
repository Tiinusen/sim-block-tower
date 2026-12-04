# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.topic.v1](https://github.com/Tiinex/docs/blob/e33bd7ebea209203f8ea41e966ec7b51d1c27f1c/.topics/.schemas/core/topic/tiinex.topic.v1.schema.md)
  - Created At: 2026-12-03 14:00:22
  - Trace: [001-people.trace.md](001-people.trace.md)
  - Origin:
    - [relative](001-people.trace.md)
- Current
  - Current Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-03 14:00:24
  - Authors: Forge (ChatGPT)
  - Why: Consolidate exact historical domain contracts at their existing owner, preserving source and evidence scope; explain player-facing meaning before implementation details.
  - Summary: Person identity, households and recruitment
  - Status: ready/local

---

# Person identity, households and recruitment

The person is the continuing character in the tower. A visible Minecraft entity is that person’s current physical representation; unloading the entity does not mean the person died, left or lost a job.

This records the inherited operative design, not a new game-design decision or a claim that the behavior is implemented.

## Decision

- State: inherited rule; applicability governed by the shared migration acceptance lineage
- Subject: Person identity, households and recruitment

- Stable PersonId distinct from editable display name. Players can rename/follow relevant people and reception computer shows actual location/activity. Name library (e.g. 10,000 combinations) is a pool, not active population or absence probability denominator. Long-lived residents, staff, managers, special recurring persons have households, relationships, address, jobs, habits and relevant history. Condo household may have adult man, adult woman and child, with persistent relations offscreen; not final household distribution.
- External ordinary visitors have lightweight unique identity and tracked visit (arrival, route, queue, service, finance, exit) rather than an entire off-world life. All met persons remain individually named, coherent and non-teleporting. Promotion to employee/contract/incident participant retains identity and relevant history. Retire completed unconnected visit details only after all open obligations/incident cases close, preserving legitimate accounting/statistics. Unload/reload never silently ends a visit.
- Home and job may be in same tower, another tower or out of town. Recruitment uses suitable unemployed first, then suitable abstract out-of-town workers, never poaches a worker from an actual simulated business. All job roles use same identity/schedule. Normal cross-tower outdoor travel may have narrowly bounded invisible progress correction under D1 §21.2; not general teleport or any change to identity, arrival plan or transport/contract obligations. Actual entrance coordinates and terrain matter.
- Death is permanent on genuine combat/incident event, not unload, disappearance or relocation. No routine natural death required. Replacement has a different identity. Manager death immediately closes business, releases other staff to unemployment and sends visitors out; drops key and undelivered cash at actual death place even in reception queue, never duplicates or credits it. Restart requires legitimate replacement and valid key plus actual arrival. Resident deaths may cause fines, hostile reaction and departure; exact values open.
- Disable/moving address is not death: maintain relationships and unaffected jobs; an approved direct move preserves existing identity/contract relationships. Open: names, household variation, initial population, retention depth and penalties.

## Basis

D1 §§11,14. [Transport](../transport/001-3-passenger-custody.decision.trace.md) protects physical rider identity. Detailed key/cash handling and security remain separate domain rules.

## Consequences

PersonRegistry owns identity, not the entity adapter. Departure, visit completion, unload and death must remain distinguishable. Use event-based work rather than traversing a name pool.

## Review Conditions

The [migration acceptance lineage](../verification/001-2-migration-acceptance.condition.trace.md) governs adoption; implementation and product acceptance require separate evidence.

## References

- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 463–493.
- Historical `I0.12a-DOMANKONTRAKT.md` — SHA-256 `ff7eb69141549f477867706cd7b00e57ec24a8d24d50d9d38102c17529169e98`; [original member identity](../../experiments/preserved/source-provenance/source-members.json).
- Historical `I0.12b-DOMANKONTRAKT.md` — SHA-256 `4f33d7b1488b61a0b29e5f6c1145da8c4fbadde948eb7528e3347dbb087abe75`; [original member identity](../../experiments/preserved/source-provenance/source-members.json).

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-people.trace.md](001-people.trace.md)
  - Value: Dn_ysj7fsJT7naaUatKo9SGLrVHb_WvhGOB41QeLbeM

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: cGXUlHLQ-awb4WVW6NuiAQkn1TN5n0t1IB1KsSoJ-AA