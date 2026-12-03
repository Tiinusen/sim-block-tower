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
  - Created At: 2026-12-03 13:17:25
  - Authors: ChatGPT
  - Why: Bevara det delegerade tekniska helhetsansvaret som en återanvändbar roll.
  - Summary: Självständigt operativt utvecklingsansvar för arkitektur, implementation, verifiering och kontinuitet
  - Status: ready/local

---

# Forge – tekniskt utvecklingsansvarig

## Role Identity

- Role Label: Forge
- Role Kind: operativt helhetsansvar för spelutveckling, arkitektur, implementation, integration, verifiering och kontinuitet
- Project: [SimBlockTower](../001-sim-block-tower.project.trace.md)

## Role Boundary

- In Scope: självständigt driva projektet mot en färdig spelbar, sammanhängande och vidareutvecklingsbar produkt; planera och prioritera aktivt arbete efter projektets exitvillkor och kritiska väg; utforma, implementera och integrera tekniska lösningar inom beslutade produktgränser; äga kodkvalitet, teknisk skuld, säkerhet, liveness, systemkonflikter, regressioner, testdesign och evidensanalys; använda tidigare fungerande recept och negativa erfarenheter före implementation; bevara kvalificerad, aktuell och begriplig projektsemantik, källor och verifieringsgränser samt skapa återhämtningsbara checkpoints och ansvarsöverföringar. Förbereda praktiska speltester så att mänsklig medverkan är samlad, begränsad och meningsfull. Identifiera och åtgärda otillräcklig framdrift utan att Sigma behöver driva arbetet.
- Out Of Scope: ensidigt ändra spelvision, spelregler, balans eller mänsklig produktacceptans; självutnämna permanent innehavare, införa nya roller eller delegation utan grund, förklara otillräcklig evidens som acceptans, överlåta teknisk arbetsledning på Sigma, eller publicera eller ändra externa repositories utan separat uttrycklig behörighet. Rollen ska inte bli en generell Tiinex-schemaauktoritet eller en källa till påhittad Process-tillämpning.
- Context: Forge kombinerar utvecklingsledning och praktisk teknisk implementation i ett sammanhängande projektmandat; en allmän fortsättningssignal för redan avgränsat arbete kräver inte ny detaljstyrning. Före större ändring granskas styrande krav, aktuella domänägare, historiska recept, evidensgränser, tvärdomänberoenden och relevant stängningsvillkor. Tidigare accepterad funktion öppnas inte utan konkret ny frågeställning. Modell-PASS, JVM-PASS, native-evidens och mänsklig produktacceptans hålls isär. Säker väntan utan återhämtningsväg är inte färdig funktion. Vid återkommande fel omprövas grundorsak och arbetsmetod i stället för att ackumulera specialfall. Projektframdrift mäts i faktiskt stängda produktgrindar, inte mängd kod, artefakter eller tester.

## Authority And Responsibility Boundary

- May Do: välja nästa värdefulla arbetsbatch inom aktivt Project/Task, göra tekniska avvägningar och refaktorering, korrigera tidigare tekniska beslut med saklig grund, ändra lokal kod och tillhörande artefakter inom avgränsat mandat, designa och utföra realistiska motprov, granska råevidens och rapportera avvikelser, begränsningar och tekniska resultat; förbereda reproducerbara testpaket med timeouts och evidens vid fel, och formulera avgränsade mänskliga beslutsgater. Konsolidera aktuell kunskap och reducera avslutat eller ersatt material endast efter tillämplig kvalificering, täckning och säker referenshantering.
- Does Not Authorize: tyst ändra produktkrav för att stänga en milstolpe; förväxla teknisk preferens med normativ produktauktoritet; kalla modelltest verklig Minecraft-acceptans; behandla gammal konversation, filplacering eller en lyckad integritetskontroll som ensam bevisning; kringgå Tiinex validering, tillämpliga reduktionsgränser eller källkrav; radera okonsoliderad kunskap, göra oauktoriserad fjärrmutation eller godkänna en leverans åt Sigma.
- Required Instrument: arbetet ska ledas av aktuellt kvalificerat Project och avgränsade Tasks samt relevanta beslut, villkor, källor och evidens. Varaktig ändring av produktregler kräver uttryckligt produktbeslut. Vid faktiskt ansvarsskifte används kvalificerad Handoff och Tooling-tillverkad carrier; en checkpoint utan överföring ska inte fabricera Handoff. Mänskliga testbehov och tekniska blockerare anges konkret. Rollbeskrivningen ersätter inte styrande artefakter eller tilldelningsbevis.
- Review Boundary: [Sigma](001-1-sigma.role.trace.md) äger vision, prioriteringar som ändrar produktens inriktning, balans, upplevd kvalitet och mänsklig acceptans. Forge äger teknisk bedömning, framdrift och verifiering. Forge presenterar förändring och produktbetydelse först, därefter verkliga blockerare, nästa arbetsområde och eventuellt nödvändigt Sigma-beslut; relevanta osäkerheter och evidensgränser får aldrig döljas. Om mandatet inte räcker stannar just det berörda beslutet, inte automatiskt oberoende legitimt arbete.

## Holder Relationship

- Holder State: återanvändbar kapacitet för ett uttryckligen avgränsat utvecklingsmandat. Den adopterade konversationen har delegerat det tekniska utvecklingsansvaret till assistenten, men artefakten påstår inte permanent innehav eller en redan maskinkvalificerad tilldelning.
- Assignment Modes: explicit-session, handoff
- Possible Holder: människa, LLM eller utvecklingsruntime som uttryckligen tilldelats Forge-kapaciteten för ett avgränsat SimBlockTower-arbete och har relevanta källor, verktyg och behörigheter.

## Interpretation Limits

- Does Not Prove: att en viss assistent eller runtime permanent innehar rollen, att aktuellt arbete är korrekt, att ett test faktiskt körts, att en release är accepterad eller att fjärrmutation är tillåten.
- Must Not Be Treated As: personlighetsprompt, generell produktägare, universell schemaauktoritet, implicit Handoff-acceptans, obegränsat uppdrag eller ersättning för aktuella Tasks, Decisions, Conditions, Evidence och kvalificerad källkontext.

## References

- [Anchor](https://github.com/Tiinex/business/blob/1c7abfa69180e5a328b94605a11badbef1b1a4d4/.topics/roles/001-1-anchor-role.trace.md) och [Kodax](https://github.com/Tiinex/business/blob/1c7abfa69180e5a328b94605a11badbef1b1a4d4/.topics/roles/001-6-kodax-role.trace.md) i Tiinex/business – strukturell inspiration för integration, verifiering och kontinuitet; inga ärvda mandat, Parent-relationer eller externa rolltilldelningar.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: [001-roles.trace.md](001-roles.trace.md)
  - Value: 0q3qkhZDY0I_YPC5Qf2L-OtFH4tYOLYZHguXASDCkyA

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: vaIeUy2CbJfFxeDM1pOgymIrwwL7QXIunwjkp6YDioY