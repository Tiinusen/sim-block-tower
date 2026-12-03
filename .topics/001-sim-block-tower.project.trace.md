# Continuity Context

- Envelope Schema: [tiinex.root.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/tiinex.root.v1.schema.md)
- Current
  - Current Schema: [tiinex.project.v1](https://github.com/Tiinex/docs/blob/302506f90537dc23d6f88ad0bd0bb9c97c6cf9f6/.topics/.schemas/coordination/project/tiinex.project.v1.schema.md)
  - Created At: 2026-12-03 13:03:25
  - Authors: ChatGPT
  - Why: Adoptera befintligt projekt från synlig konversation och bevarad I0.18zk-baslinje utan att ändra normkrav.
  - Summary: SimBlockTower – första avgränsade kontinuitetsingång
  - Status: ready/local

---

# SimBlockTower

## Project Identity

- Description: SimBlockTower är ett Minecraft-modprojekt för en sammanhängande tornsimulering inspirerad av SimTower. Spelaren leder tornet och befinner sig själv fysiskt i simuleringen.
- Boundary: Denna Project-artefakt etablerar en läsbar Tiinex-ingång till det redan pågående projektet. Den ersätter inte D1, A1.12 eller tidigare beslut och gör inte en ny produktvision normativ. Tower Havoc är en strukturell förebild, inte en källa till SimBlockTowers spelregler.

## Project Purpose And Scope

- Description: Färdigställ en spelbar, sammanhängande och vidareutvecklingsbar produkt där byggande, människor, resor, verksamheter, tillträde, tid, ekonomi och progression påverkar varandra. Verkliga kroppar och fysisk Minecraft-interaktion ska samverka med beständiga logiska tillstånd.
- Boundary: Bevara gällande normativa krav och fungerande arkitektur; återanvänd tidigare tekniska lärdomar innan ny implementation. Ingen ny generell PoC eller arkitekturfas. Tiinex ska ge produktägaren återvunnen överblick utan konkurrerande dokumentationsauktoritet. Den fullständiga semantiska migreringen av befintliga dokument är ännu inte utförd.

## Parties And Resources

- Relevant Parties: Produktägaren ansvarar för spelvision, regler, balans, upplevd kvalitet och mänsklig acceptans samt faktiska Minecraft-körningar när det behövs. Assistenten har i den synliga konversationen fått tekniskt utvecklingsansvar för arkitektur, implementation, verifiering, planering, dokumentation och kontinuitet. Detta är inte en formell Tiinex Role-tilldelning eller en routad Handoff.
- Relevant Resources: [I0.18zk – KOMPLETT](../../sources/adoption/SimBlockTower-I0.18zk-M1.2-KOMPLETT.zip), SHA-256 `1a86a8110c301cd0b417ad82bc853a13892036b51b4d2406a5580b5da1accb1f`, 61 325 606 byte, 669 poster, CRC kontrollerad vid adoption. Arkivet innehåller styrande D1 (`DOKUMENTATION/HUVUDKRAV.md`), A1.12 (`DOKUMENTATION/TEKNISK-DESIGN.md`), aktuell implementation, plan, bevis/kunskapsbank, kod, historiska referenser och råevidens. [Föregående assistents godkända grounding-review](../../sources/adoption/grounding-review.md) är ett bevarat överlämningsunderlag, inte självständig native-evidens. [Tower Havoc](https://github.com/Tiinusen/boardgame-tower-havoc) som orienterande strukturell referens; dess aktuella mutable repository-länk utgör inte en normativ eller kvalificerad Parent.

## Coordination State

- Description: I0.18zk är senast levererade kompletta produktionsbaslinje. Övertagandets audit har granskats och godkänts av föregående assistent i bifogat underlag; ingen ny generell grounding beställdes. Inga efterföljande kodändringar eller väntande manuella tester har rapporterats. M1.1 är accepterad; M1.2 aktiv. Den senaste prestandaoptimeringen och delade scaffoldstöd/golvövertagande har lokal PASS, inte native-acceptans. ZJ:s blandade STANDARD-kapacitet (20 NPC + en spelare) och återupptagning av blockerad operation har avgränsad native PASS enligt bevarad evidens.
- Boundary: Föregående audit rapporterade riktade lokala kontroller och oberoende ZJ-granskning; denna adoption har endast nykontrollerat baslinjens ZIP-byte/CRC och Tiinex-orienteringen. Inget nytt native-test eller fullständigt testresultat påstås. Källa, evidens, acceptans och plan måste fortsatt skiljas åt. Den lokala Tiinex-kopian är inte publicerad; det inkommande paketet var pointerless.

## Milestones And Outcomes

- Description: M1 spelbar grundkedja: M1.1 runtime/fysisk grund accepterad; M1.2 kropp, rörelse, transport och byggaråtkomst aktiv; M1.3 fysisk ekonomi och nycklar; M1.4 legitim byggkedja; M1.5 sammanhängande verksamhet. Därefter M2 generell chunkkontinuitet, M3 spelbredd, M4 robusthet och slutacceptans.
- Boundary: M1.2 ska stänga gemensam fysisk transportmekanik inklusive flera spelare/NPC, representativt mellanvåningsutbyte, normal lokal recovery, representativ profilkompatibilitet, scaffold och kadens. Full byggkedja tillhör M1.4, generell chunkparitet M2, full variantkatalog M3, extrema robusthetsfall M4. Detta är teknisk planeringsavgränsning godkänd i grounding-review, inte ändrade produktkrav. Nästa arbetsområde är samlad transport/recovery, inte ytterligare generell grounding.

## Interpretation Limits

- Does Not Prove: komplett produkt, godkänd M1.2, aktuell native-prestanda, allmän chunkkontinuitet, full historisk reproduktion eller att alla normativa krav migrerats.
- Must Not Be Treated As: ersättning för D1/A1.12, formell Role- eller Handoff-auktoritet, användarens slutacceptans av en ny spelregel, tillstånd till remote mutation eller bevis för att alla åtta historiska delarkiv ingår. De gamla delarkiven är externa vid denna checkpoint; den exakta aktuella kompletta baslinjen med dess lokala referenser bevaras i detta Workspace. Externa historiska original måste hämtas vid konkret behov.

---

# Continuity Integrity

- [sha256-base64url-c14n-v2](https://github.com/Tiinex/docs/blob/3988951208eb9a8926e84ab42625d4b42fa00c2d/.topics/.validators/sha256-base64url-c14n-v2.validator.md)
  - Towards: self
  - Value: _acHoTgbi09qrTAD2bjId95FQxGNLahKUOyGG_7I_Oc