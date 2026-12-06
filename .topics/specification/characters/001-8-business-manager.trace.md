# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.topic.v1](https://github.com/Tiinex/docs/blob/e33bd7ebea209203f8ea41e966ec7b51d1c27f1c/.topics/.schemas/core/topic/tiinex.topic.v1.schema.md)
  - Created At: 2026-12-06 17:18:08
  - Trace: [001-game-roles.trace.md](001-game-roles.trace.md)
  - Origin:
    - [relative](001-game-roles.trace.md)
- Current
  - Current Schema: [tiinex.topic.v1](https://github.com/Tiinex/docs/blob/e33bd7ebea209203f8ea41e966ec7b51d1c27f1c/.topics/.schemas/core/topic/tiinex.topic.v1.schema.md)
  - Created At: 2026-12-06 17:51:26
  - Authors: Forge (ChatGPT)
  - Why: Apply Sigma-approved project organization and process guidance
  - Summary: Business manager / responsible tenant
  - Status: ready/local

---

# Business manager / responsible tenant

Maintained game-role specification: NPC business responsibility and physical custody. Not a Tiinex session-assignment role.

## Current Read

Responsible for a legitimate business contract and actual arrival; ordinary staff and visitor service depend on operation. Collects own qualified cash lots, travels to the actual shared cashier and settles once. Death closes operation, releases staff and requires distinct physical key/cash handling and legitimate replacement.

## Design Direction

No fictitious manager for a self-activating service, ownership of other managers’ money, free credit or automatic start at key handover. Exact service and economic terms remain domain-owned. Actual holder/assignment is determined by the server's existing identity, employment, membership, custody and service rules; the role is not the person, current body or transient task. This record is a bounded navigational description of responsibility, not a new independent rule owner. The following Decisions remain authoritative:

- [tenure relocation](../rooms/001-3-tenure-relocation.decision.trace.md)
- [identity and employment](../people/001-1-identity-and-employment.decision.trace.md)
- [manager cash](../economy/001-2-manager-cash.decision.trace.md)
- [revenue settlement](../economy/001-1-revenue-settlement.decision.trace.md)

## Next Artifacts

When implementing or verifying this role, recover its actual domain contracts and applicable work Task. Do not infer implemented features, accepted balance, real holder or product acceptance from this description. A typed Party Role with no Tiinex assignment modes is currently blocked; this maintained domain Topic is usable without granting any machine assignment authority. Reconsider schema only after Anchor's disposition.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-game-roles.trace.md](001-game-roles.trace.md)
  - Value: MzLphtUwDlZ0vXSiCifxjjmjfYPpDbzySVVFbvdgHYg

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: v5VEwDCK6oxqDO7p5AgYapO5ROiOyd8FZt1aFwQElIw