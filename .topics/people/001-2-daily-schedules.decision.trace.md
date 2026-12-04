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
  - Created At: 2026-12-03 14:00:25
  - Authors: Forge (ChatGPT)
  - Why: Requalify the unaccepted migration candidate under stable Project ancestry and consolidate historical evidence; prior audit snapshot remains separate.
  - Summary: Schedules, staffing and actual lateness
  - Status: ready/local

---

# Schedules, staffing and actual lateness

This records the inherited operative design, not a new game-design decision or a claim that the behavior is implemented.

## Decision

- State: inherited rule; applicability governed by the shared migration acceptance lineage
- Subject: Schedules, staffing and actual lateness

- One schedule system combines room opening hours, staffing and stations with individual duties, preferences and trips. Fixed work/critical shifts take precedence; meals, rest, shopping use stable personal windows; optional cinema and other leisure fill available time. No random leisure overlapping work except rare explicitly modeled absences causing real short staffing.
- Replan on relevant changes and planning boundaries; maintain light due/dirty queues for trips, starts, arrivals and needs. Do not iterate every person each tick. External visitors generally scheduled only within actual visit. Real physical delays mean actual lateness, not magical arrival at planned start. Employee may arrive before public opening; actual present staff determines service.
- Guards normally remain in security room, proposed 12-hour shifts, replacement about one day; reception replacement should be quick; crew replacement needs common rule. These are unfinalized timing/balance details. Absence probability independent of name pool size.
- Everyday logical schedules continue offscreen according to the same rules subject to [chunk and physical proof](../architecture/001-8-chunk-lifecycle.decision.trace.md); when visible, genuinely followable person behavior must agree.

## Basis

D1 §12; [calendar](../time/001-time.trace.md) owns time rules.

## Consequences

Use actual arrival and service events, never scheduled start alone as proof. Exact staffing values belong to versioned balance rather than hidden constants.

## Review Conditions

The [migration acceptance lineage](../verification/001-2-migration-acceptance.condition.trace.md) governs adoption; implementation and product acceptance require separate evidence.

## References

- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 495–517.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-people.trace.md](001-people.trace.md)
  - Value: Dn_ysj7fsJT7naaUatKo9SGLrVHb_WvhGOB41QeLbeM

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: 5ERpn8mQRo--TSUh5votH25UfkubkEtIgccDM_D8iR8