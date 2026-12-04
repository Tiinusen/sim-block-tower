# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.topic.v1](https://github.com/Tiinex/docs/blob/e33bd7ebea209203f8ea41e966ec7b51d1c27f1c/.topics/.schemas/core/topic/tiinex.topic.v1.schema.md)
  - Created At: 2026-12-03 14:00:29
  - Trace: [001-construction.trace.md](001-construction.trace.md)
  - Origin:
    - [relative](001-construction.trace.md)
- Current
  - Current Schema: [tiinex.decision.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/core/decision/tiinex.decision.v1.schema.md)
  - Created At: 2026-12-03 14:00:35
  - Authors: Forge (ChatGPT)
  - Why: Retain the PoC stair exclusion distinction and the old crew dispatch/lease safety boundary without adopting old geometry.
  - Summary: Foreman, visible work and safe builder motion
  - Status: ready/local

---

# Foreman, visible work and safe builder motion

This records the inherited operative design, not a new game-design decision or a claim that the behavior is implemented.

## Decision

- State: inherited rule; applicability governed by the shared migration acceptance lineage
- Subject: Foreman, visible work and safe builder motion

- Foreman builds first reception. Order-specific crews arrive through reception, travel to work, visibly perform and return/leave after last task including superseded jobs. Choose safe work position with headroom, real support or explicitly allowed workspace flight. Do not wall in workers or obstruct next step. Sequence nearby coherent sections, not repeated long trips per layer. Upper shaft work from safe floor below requires verified lift access and door state.
- Use normal Minecraft navigation to area, avoid repeated identical orders causing jitter. If blocked by another NPC, short wait, safe alternative work spot or common movement arbitration; never require killing blocker. No timer teleport. Controlled visible builder flight may change height in bounded active work volume (facade/shaft); collision-tested, no crossing world walls, bodies, protected volumes or occupied cars. No free flight as travel authority. Unreachable jobs pause with understandable reason.
- Work is completed on verified intended result, not attempted motion, timer or display. Do not hold active crews/chunks loaded solely for accounting or progress; retain logical obligations and safe pending physical work. Crew size, labor price, killed crew replacement and broad real end-user cases still open.

- A historically useful stair-worksite negative: travel on a legitimate completed flight may be permitted, but a stationary construction feet anchor must not occupy the future rising-tread/upper-landing swept volume. Include unfinished paid transit plans and other crews, not only the current builder's job, in conflict checks; a completed job must not leave a phantom corridor reservation. The PoC's hard-coded stair lane/dimensions are historical geometry, not authority to replace current plans, shared physical ownership or actual readback. The original source identity is retained with the selected PoC recipe.

## Basis

D1 §8. [Transport](../transport/001-6-safe-work-access.decision.trace.md) owns access; actual work requires current mandate and resource ownership.

## Consequences

Use historical A3 v29 and current physical evidence for scaffold access; preserve route and body safety on interruption. Historical R7.79 CrewRecoveryClock and RecoveryNudgePolicy replay passed 14+14 assertions in `make test EXPERIMENT=poc-policies`. Reuse the distinction between active reachable worksite drought and elapsed travel/waiting (pause during travel, reset on actual installed piece), and the nontrivial cardinal two-block displacement example instead of diagonal jitter. Historical 300/600 tick nudges and 1200 tick last-resort threshold with at least 80 ticks after last nudge are fixture constants, not approved product timings or a permission for timer teleport/remote completion. The current safety and worksite authority above supersede old fallback behavior. [Exact source selection](../../experiments/preserved/poc-recipes/checks/standalone-policy-source-manifest.json).

## Review Conditions

The [migration acceptance lineage](../verification/001-2-migration-acceptance.condition.trace.md) governs adoption; implementation and product acceptance require separate evidence.

## References

- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 291–305.
- `HUVUDKRAV.md` (historical source locator) — archive member `DOKUMENTATION/HUVUDKRAV.md`, lines 311–319.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-construction.trace.md](001-construction.trace.md)
  - Value: M_xOzYEDlpepoV7G6oR7mcVkmz16vWVqmFLjZYyl0GE

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: LDe3QHqBbO5vgSNgUrKP29zaR2UK_FYOVYUk2WtJkfg