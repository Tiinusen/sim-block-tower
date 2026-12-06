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
  - Created At: 2026-12-06 17:51:39
  - Authors: Forge (ChatGPT)
  - Why: Apply Sigma-approved project organization and process guidance
  - Summary: Reception maintenance / service staff
  - Status: ready/local

---

# Reception maintenance / service staff

Maintained game-role specification: NPC station capacity. Not a Tiinex session-assignment role.

## Current Read

Accept physical gold coin trade into the separate durable maintenance budget. Reception hosts the service station; repair eligibility and spending remain in the common maintenance owner.

## Design Direction

No separate maintenance balance/scheduler or repair proof from donation. Distinguish desk role from field work; no claim that these require distinct holders beyond actual staffing rules. Actual holder/assignment is determined by the server's existing identity, employment, membership, custody and service rules; the role is not the person, current body or transient task. This record is a bounded navigational description of responsibility, not a new independent rule owner. The following Decisions remain authoritative:

- [stations](../reception/001-1-stations.decision.trace.md)
- [cashier maintenance](../reception/001-5-cashier-maintenance.decision.trace.md)
- [maintenance](../services/001-1-maintenance.decision.trace.md)

## Next Artifacts

When implementing or verifying this role, recover its actual domain contracts and applicable work Task. Do not infer implemented features, accepted balance, real holder or product acceptance from this description. A typed Party Role with no Tiinex assignment modes is currently blocked; this maintained domain Topic is usable without granting any machine assignment authority. Reconsider schema only after Anchor's disposition.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-game-roles.trace.md](001-game-roles.trace.md)
  - Value: MzLphtUwDlZ0vXSiCifxjjmjfYPpDbzySVVFbvdgHYg

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: OLJZkK6jQNrS5PImmgd5LG1_zZtyl8W0qS0KYl7lO_A