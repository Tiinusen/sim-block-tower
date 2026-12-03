# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.project.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/coordination/project/tiinex.project.v1.schema.md)
  - Created At: 2026-12-03 13:03:25
  - Trace: [001-sim-block-tower.project.trace.md](../001-sim-block-tower.project.trace.md)
  - Origin:
    - [relative](../001-sim-block-tower.project.trace.md)
- Current
  - Current Schema: [tiinex.topic.v1](https://github.com/Tiinex/docs/blob/e33bd7ebea209203f8ea41e966ec7b51d1c27f1c/.topics/.schemas/core/topic/tiinex.topic.v1.schema.md)
  - Created At: 2026-12-03 13:17:10
  - Authors: ChatGPT
  - Why: Etablera roller som en avgränsad gren till det befintliga projektet.
  - Summary: SimBlockTowers bestående samarbets- och rollmodell
  - Status: ready/local

---

# Roller och samarbete

## Current Read

SimBlockTower har två kompletterande, återanvändbara projektkapaciteter: en mänsklig produktroll och en operativ teknisk utvecklingsroll. Produktrollen ska kunna vara övervägande passiv utan att tappa insyn eller mandat över spelets riktning. Utvecklingsrollen driver arbetet självständigt inom projektets beslutade gränser och ansvarar för att upptäcka när framdrift, kvalitet eller kontinuitet brister.

## Design Direction

Rollerna äger sina avgränsade ansvarsområden; ingen behöver agera kontinuerlig arbetsledare åt den andra. Ett faktiskt produktbeslut, en teknisk slutsats, en observation eller en överföring av arbete ska bevaras i rätt artefakt, inte gömmas i rollbeskrivningen. Rollidentitet är skild från innehavare, tilldelning, Task-ägarskap och Handoff. Rollen är inte i sig ett godkännande av ett resultat eller behörighet att skriva till externa system.

Den gemensamma målsättningen och aktiva arbetets omfattning styrs av det överordnade SimBlockTower Project och dess Tasks. Vid ett verkligt ansvarsskifte används kvalificerad Handoff; vid fortsatt arbete utan ansvarsskifte används en checkpoint. Mänskliga beslutsgater ska vara tydliga och sällsynta, men får inte ersättas med antaganden.

## Maintenance Boundary

Denna Topic håller samman projektets rollmodell och arbetsrelation. Konkreta rollmandat hör till respektive Role; aktuell utvecklingsstatus, produktregler, implementation och evidens hör till sina egna artefakter. Nya roller införs bara om en verklig bestående kapacitet behöver särskiljas. Katalogen är en kontinuitetsgren, inte en organisationshierarki eller automatisk tilldelning.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-sim-block-tower.project.trace.md](../001-sim-block-tower.project.trace.md)
  - Value: _acHoTgbi09qrTAD2bjId95FQxGNLahKUOyGG_7I_Oc

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: 0q3qkhZDY0I_YPC5Qf2L-OtFH4tYOLYZHguXASDCkyA