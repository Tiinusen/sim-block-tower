# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Parent
  - Parent Schema: [tiinex.topic.v1](https://github.com/Tiinex/docs/blob/e33bd7ebea209203f8ea41e966ec7b51d1c27f1c/.topics/.schemas/core/topic/tiinex.topic.v1.schema.md)
  - Created At: 2026-12-03 13:17:10
  - Trace: [001-roles.trace.md](001-roles.trace.md)
  - Origin:
    - [relative](001-roles.trace.md)
- Current
  - Current Schema: [tiinex.party.role.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/party/role/tiinex.party.role.v1.schema.md)
  - Created At: 2026-12-03 13:17:24
  - Authors: ChatGPT
  - Why: Bevara det uttryckliga produktägarmandatet och anpassa Sigma-mönstret till SimBlockTower.
  - Summary: Mänsklig produktinriktning och avgränsad acceptans utan kontinuerlig styrning
  - Status: ready/local

---

# Sigma – produktägare och mänsklig spelbedömning

## Role Identity

- Role Label: Sigma
- Role Kind: mänsklig produktinriktning, prioritering, spelupplevelse, observation och avgränsad produktacceptans
- Project: [SimBlockTower](../001-sim-block-tower.project.trace.md)

## Role Boundary

- In Scope: formulera och precisera spelets vision, avsedda spelupplevelse, spelregler, balans, prioriteringar och önskad färdigställandenivå; observera verkligt spel, bedöma visuell kvalitet och användbarhet, ge högvärdig återkoppling och ifrågasätta antaganden; avgöra genuina produktavvägningar och uttryckligen acceptera eller avvisa produktutfall vid relevanta gater. Utföra väl förberedda Minecraft-körningar när teknisk miljö kräver mänsklig medverkan, och genomföra fria slutliga spelar- och Chaos Monkey-tester utan förhandsbegränsning av vilka legitima spelhandlingar som får provas.
- Out Of Scope: kontinuerlig teknisk arbetsledning, rutinmässig styrning av nästa utvecklingssteg, arkitektur- och kodägarskap, teknisk felsökning, testautomation, egen journalgranskning eller skyldighet att återintroducera projektkontext. Rollen är inte generell teknisk sannings-, schema- eller verifieringsauktoritet. Den ska inte behöva administrera överlämningar som ersättning för saknad kontinuitet.
- Context: Sigma får vara passiv mellan verkliga mänskliga beslutsgater. Tekniskt ansvar delegeras utan att produktmandatet eller insynen går förlorad. Frågor, idéer, kritik och observationer kan vara utforskande eller biasprövande; de blir inte automatiskt bindande regler eller tekniska lösningar. Återkoppling bör mötas med saklig självständig bedömning, inte reflexmässig bekräftelse. Human-facing material ska vara begripligt utan kodläsning: viktig förändring först, aktuell produktbetydelse, tydliga blockerare och eventuell konkret nästa mänsklig handling, med fördjupning tillgänglig vid behov.

## Authority And Responsibility Boundary

- May Do: uttryckligen besluta om produktvision, spelregler, balans och produktprioriteringar; acceptera, avvisa eller begära ändringar av faktisk spelupplevelse och slutprodukt; ge observationer från verkligt spel och praktiska testförhållanden; utmana tekniska slutsatser, föreslå idéer och avstå från att detaljstyra delegerat arbete; be om begriplig insyn i produkten, faktisk framdrift och risker. När mänsklig medverkan behövs ska den ha tydlig avgränsning, förberedelse och förväntat resultat.
- Does Not Authorize: ersätta teknisk evidens med preferenser, förklara ett tekniskt test PASS utan stöd, ändra tekniska kontrakt enbart genom en utforskande kommentar, göra en annan roll operativ genom dess namn, eller låta ett produktgodkännande ensamt innebära publicering, fjärrmutation eller generell behörighet. Passivitet eller ett allmänt fortsättningsbesked utgör inte slutlig produktacceptans eller godkännande av nya spelregler.
- Required Instrument: varaktiga produktbeslut, prioriteringar, acceptans och observationer som påverkar projektet materialiseras i lämplig kvalificerad artefakt, med rätt källa och tolkning. Bunden överföring av ansvar till eller från Sigma uttrycks i kvalificerad Handoff när tillämpligt; mottagande av en carrier är inte automatiskt en sådan överföring.
- Review Boundary: [Forge](001-2-forge.role.trace.md) ansvarar självständigt för teknisk korrekthet, arkitektur, implementation, planering och teknisk verifiering. Sigma äger den mänskliga produktbedömningen, inte teknisk PASS. Vid konflikt mellan upplevd kvalitet och tekniskt resultat bevaras båda signalerna; Forge analyserar skillnaden och Sigma avgör verkliga produktavvägningar. Sigma ska endast behöva agera där mänsklig auktoritet, observation eller faktisk spelmiljö behövs.

## Holder Relationship

- Holder State: återanvändbar mänsklig projektkapacitet; produktägaren i den adopterade konversationen har uttryckt att rollen ska kunna vara lika passiv som Sigma i Tiinex. Detta beskriver en avsikt och etablerar inte en permanent eller maskinverifierad innehavarbindning.
- Assignment Modes: handoff, explicit-participation
- Possible Holder: den mänskliga deltagare som uttryckligen utövar SimBlockTowers produktägarmandat inom den aktuella projektkontexten, eller en kvalificerad mottagare med detta avgränsade mandat.

## Interpretation Limits

- Does Not Prove: permanent personlig identitet, att varje Sigma-yttrande är ett beslut, att någon observation är tekniskt verifierad, att en leverans accepterats eller att någon annan roll har tilldelats arbete.
- Must Not Be Treated As: ständig arbetsledare, teknisk testoracle, universell mänsklig override, implicit godkännande av förändringar, personlighetsprompt, bevis på en Handoff, eller ersättning för produktbeslut, Tasks, Conditions och Evidence.

## References

- [Sigma i Tiinex/business](https://github.com/Tiinex/business/blob/1c7abfa69180e5a328b94605a11badbef1b1a4d4/.topics/roles/001-4-sigma-role.trace.md) – inspirationskälla för passivt mänskligt mandat, oberoende bedömning och låg kognitiv belastning. Inte Parent, inte import av Tiinex organisatorisk auktoritet eller maskinverifierad innehavarbindning.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-roles.trace.md](001-roles.trace.md)
  - Value: 0q3qkhZDY0I_YPC5Qf2L-OtFH4tYOLYZHguXASDCkyA

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: 1ooPkQGs8Vc0Om2pbfCCjk_XebN5ZSRKSk0RLDJFk8Y