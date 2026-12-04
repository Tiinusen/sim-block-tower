# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.topic.v1](https://github.com/Tiinex/docs/blob/e33bd7ebea209203f8ea41e966ec7b51d1c27f1c/.topics/.schemas/core/topic/tiinex.topic.v1.schema.md)
  - Created At: 2026-12-03 14:11:15
  - Trace: [001-security.trace.md](001-security.trace.md)
  - Origin:
    - [relative](001-security.trace.md)
- Current
  - Current Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-03 19:40:47
  - Authors: Forge (ChatGPT)
  - Why: Complete exact source-delta review and maintain one semantic owner; preserve historical limitations without implementation.
  - Summary: Yellow and Red alerts, witnessed damage and search
  - Status: ready/local

---

# Yellow and Red alerts, witnessed damage and search

Security acts on what people actually observed. A search must track which places were genuinely inspected, where information changed, and what still remains unresolved.

This records the inherited operative design, not a new game-design decision or a claim that the behavior is implemented.

## Decision

- State: inherited rule; applicability governed by the shared migration acceptance lineage
- Subject: Yellow and Red alerts, witnessed damage and search

- Blue reception button starts Yellow floor-by-floor search when no specific target; nonmembers are potential threats, not automatic lethal targets. Known report prioritizes location. Actual unauthorized registered treasury withdrawal is unique Economy receipt with player, amount and chest position; targeted Yellow without witness, dedupe repeated transfers. Dropped manager coins alone not this alert. Respond using last actual observation.
- Identified NPC report of violence, arson, bomb or actual unauthorized registered block destruction may trigger direct Red. Last verified position/time/reliability shared; stale information changes to ordinary search, no omniscient tracking. Red may drop to Yellow when active threat ends. Witness same registered room or bounded near distance elsewhere; no mandatory costly raycast, distant floors cannot magically know. Dedupe same incident across witnesses. Server-permitted break is not automatic guilt; authorized edit only specified player/editable cells, genuine unauthorized damage remains reportable. Denied change not damage.
- Stable incident/search-pass IDs, evidence, priorities, current tasks, last known position, expiry. Assign each location once per pass (unassigned/assigned/searching/searched/interrupted), no redundant simultaneous searches, resume interrupted action, reassign if route/guard fails. With no specific lead, allocate floors in an ordered sequence from the Security Office; a fresh concrete observation may reopen a previously searched area. Actual entry into a registered reachable room suffices for its in-game search; a registered incident object inside that room is discovered without requiring a raycast to every block. In corridors or other non-room space, discovery needs reasonable actual proximity/visibility. An unloaded or inaccessible region cannot be marked searched by assuming it empty. Yellow ends only once relevant reachable areas checked and no active urgent report/arrest remains; unreachable cause waiting/incomplete. Multiple incidents coordinate shared guards and search without duplicate reporting or completion. Open expiry/merge/alert closure details.

- I0.14a candidate used an ordered derived active case index and SearchPassBook coverage (max512 historical areas). An assignment, actual trip and current inspection are distinct. A changed job or wrong anchor after finished/recovered trip releases the assignment without checking the area; an active trip/custody cannot be released by the search step. New report reopens an area and cancels closure candidacy; closure needs full current coverage, no active theft/critical hazard and current custody/acute proof. Per-area round-robin is not proof of global floor order or fairness.

- Accept the original canonical theft event from the verified transfer owner and acknowledge its receipt only after durable installation. A resolved case does not erase economic debt or the deduplication history. A delayed but genuinely new theft event can reopen targeted work; replay of the already accepted event cannot. Search closure compares the current area's full registered coverage with actual inspection, not an empty or partial supplied list. Historical max-area counts are technical bounds only.

- Compared earlier case and area indices with frozen code: exact resolved case is removed from the active index and per-tower counts, not a payment or debt waiver. Search closure is a separate eligible work item only when every area is checked; the complete current coverage and no remaining acute/custody conditions still gate closure. A guard who cannot start due to another owner cannot be acquired via direct assignment. Derived active counts/cursors never replace actual search proof or custody authority.

## Basis

D1 §§17.2,17.5,17.8. [Maintenance](../services/001-1-maintenance.decision.trace.md) owns damage work.

## Consequences

Maintain one durable security decision owner and explicit observation. A prior incident is not standing license to use force.

## Review Conditions

The [migration acceptance lineage](../verification/001-2-migration-acceptance.condition.trace.md) governs adoption; implementation and product acceptance require separate evidence.

## References

- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 731–746.
- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 809–818.
- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 833–838.
- Historical `I0.14a-DOMANKONTRAKT.md` — SHA-256 `fc5c6672135ed66ab954a0f3144e1bbc18a845aaf0e4950d60946bc1f5906423`; [original member identity](../../experiments/preserved/source-provenance/source-members.json).
- Historical `I0.7a-DOMANKONTRAKT.md` — SHA-256 `68fcb92f81f82633c52fc61e78eabe93ce6c1c719e8522016494e584a4496d74`; [original member identity](../../experiments/preserved/source-provenance/source-members.json).
- Historical `I0.7b-DOMANKONTRAKT.md` — SHA-256 `2a8668129530a5571f17b2262088af53db14a0780f3e7238643d603b27e7dfa9`; [original member identity](../../experiments/preserved/source-provenance/source-members.json).
- Historical `SecurityIncidents.java` — SHA-256 `26c5de1bb804d2216f68727ef7d4750e61f232884814216ccf171cccbf444555`; [original member identity](../../experiments/preserved/source-provenance/source-members.json).
- Historical `SecurityIncidents.java` — SHA-256 `de160c6c20f2fe2d3234b0745d3cb88953cdf92ccaa1cd28e909b4412de9ee3c`; [original member identity](../../experiments/preserved/source-provenance/source-members.json).
- Historical `SearchPassBook.java` — SHA-256 `689a95d5cbed1c892bb11640bb3d1c6fe7af40e22939115754a804312f9757be`; [original member identity](../../experiments/preserved/source-provenance/source-members.json).
- Historical `SearchPassBook.java` — SHA-256 `75466aa25d96e24a07c47b8806dc553e79ee2a87eaafe69fba1d6ea966fb2d16`; [original member identity](../../experiments/preserved/source-provenance/source-members.json).

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-security.trace.md](001-security.trace.md)
  - Value: 0vBXp1rf7McHNa0R90wSuuBoCJF2_xp4_-DiILbK2lc

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: NKPHRb4gg6Ja9TGyzLVPDr1nQRO1zvIAGaQGKsp_rbU