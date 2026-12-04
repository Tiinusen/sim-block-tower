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
  - Created At: 2026-12-03 19:40:49
  - Authors: Forge (ChatGPT)
  - Why: Complete exact source-delta review and maintain one semantic owner; preserve historical limitations without implementation.
  - Summary: Incident response, force and evacuation boundaries
  - Status: ready/local

---

# Incident response, force and evacuation boundaries

An alert tells the tower that something needs attention. A response remains unfinished until the actual danger or its consequence is resolved; sending a worker is not the same as solving the incident.

This records the inherited operative design, not a new game-design decision or a claim that the behavior is implemented.

## Decision

- State: inherited rule; applicability governed by the shared migration acceptance lineage
- Subject: Incident response, force and evacuation boundaries

- Arrest first for passive suspects and unauthorized release attempts, trespass or cash theft. No weapons solely because of alert, missed evacuation or old damage. In-game lethal response restricted to current violence or active sabotage, including attacks on NPC/guard, active registered destruction or violent escape from cell. Actual server/world rules apply. Cash theft gives normal physical currency, no automatic seizure or gunfire. No cell → warning/physical removal and persistent case. Recovery of physical currency requires a legitimate item transfer or actual drop, not confiscation by modifying inventory. Distinctive guard equipment is presentation; vanilla bow is an approved fallback if a custom in-game weapon is disproportionate. Use Minecraft’s actual line-of-sight and collision rules; no attacks through cover or omniscient targeting. Suspect expiry, stamina and any consequences after death remain open.
- Red evacuation button independent of Red Alert; may coexist with both alerts. Downward evacuation flow under transport, distinct safety work. Release all actually jailed players at activation regardless of time/debt and permit safe exit; no immediate arrest for mere evacuation presence; debt remains. Evacuation does not alter weapon authorization. Earlier shoot-on-noncompliance idea superseded.
- Bomb discovery creates report/job for specialized disposal unit via actual route; Mark the discovered object and area once per incident; guard may return to office to initiate, later resume interrupted search without duplicate floor completion. A response request or discovery does not stop the incident timer; only the real resolved effect does. If the in-game service arrives too late, the incident retains its actual consequence. Whether remote report vs return is open. Fire: guard may directly extinguish encountered fire without calling first, short priority interruption then resume search. Appropriate visible effect; actual removal required. Player may order paid fire helicopter via reception phone; incident owner owns response, not phone exchange, fire persists until actual extinguished. Availability, price, route and effect open.
- Handle concurrent incidents by common durable IDs and bounded task priorities. Preserve actual damage/observation, no fabricated completions or automatic outcome. Explicit safety rules, not real-world technical mechanisms.

- Historical I0.14a deadline boundary: a queued hazard response must read the latest authoritative observed time at actual planning, not the time when the request was enqueued. Use max(calendar cursor, observed time) to reject retroactive defusal after the deadline; a backward clock adjustment cannot reopen that window. Cleared-awaiting-due leaves the active work selector but retains its original due event; CONSEQUENCE_PENDING requires actual current outcome proof. A proven pre-deadline removal whose receipt arrives late is a distinct unresolved reconciliation question, not blanket permission to backdate a removal.

- Frozen hazard selector checks the later of current logical time and actual observed-through boundary against the original bomb deadline before considering removal; a delayed scheduler must not use an earlier cursor to claim timely disposal. Its observation ports are not permission to perform or fabricate world actions. Consequence-pending requires its own actual completion; discovery and removal are distinct. This is a source comparison, not a new native incident result.

## Basis

D1 §§17.2,17.4,17.6–17.8. [Reception alerts](../reception/001-6-alert-controls.decision.trace.md).

## Consequences

No fictional payment or blocked evacuation. Keep rescue and arrest/case outcomes distinct.

## Review Conditions

The [migration acceptance lineage](../verification/001-2-migration-acceptance.condition.trace.md) governs adoption; implementation and product acceptance require separate evidence.

## References

- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 731–746.
- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 797–808.
- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 819–838.
- Historical `I0.14a-DOMANKONTRAKT.md` — SHA-256 `fc5c6672135ed66ab954a0f3144e1bbc18a845aaf0e4950d60946bc1f5906423`; [original member identity](../../experiments/preserved/source-provenance/source-members.json).
- Historical `HazardBook.java` — SHA-256 `b8876004e537f9924992b126c1add1e9831d9791437fd1d258b82ad7b8ec37a2`; [original member identity](../../experiments/preserved/source-provenance/source-members.json).

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-security.trace.md](001-security.trace.md)
  - Value: 0vBXp1rf7McHNa0R90wSuuBoCJF2_xp4_-DiILbK2lc

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: 1WbXqfak6-2DwXqKpetEptRAx4aDCex44sWwzY2w5vk