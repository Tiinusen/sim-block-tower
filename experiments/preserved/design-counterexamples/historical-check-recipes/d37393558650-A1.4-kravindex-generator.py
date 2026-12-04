#!/usr/bin/env python3
"""Traceable headings inventory, NOT machine verification of requirement semantics."""
from pathlib import Path
import re, csv, hashlib
root=Path(__file__).resolve().parents[1]
src=root/'D1-BASLINJE'/'HUVUDKRAV.md'
lines=src.read_text(encoding='utf-8').splitlines()
chapters={
1:('ServerLifecycle','01,02','I0.3'), 2:('CoreRegistry/TowerAuthority','02,07,14','I0.3'),
3:('Cashier/Lease/Security','02,05,07','I0.6'),4:('CalendarScheduler','03,07,19','I0.2/I0.5'),
5:('TowerGeometry/SpatialClaimRegistry','07,12,14','I0.3/I0.4'),
6:('ConstructionPlan','03,07,12','I0.4'),7:('WorldMutation/ConstructionPlan','04,12,20','I0.2/I0.4'),
8:('BuilderWork/ScaffoldSupport','13,18,19','I0.4'),
9:('RoomRegistry','07,12','I0.4'),10:('Fleet/Trips/PlayerCarrier','06,13,14,19','I0.7'),
11:('PersonRegistry','02,06,14','I0.5'),12:('Calendar/ScheduleAndTrips','06,07,19','I0.5'),
13:('QueueRegistry/RoomOperations','06,13','I0.5+'),14:('LeaseAndKeys','02,07','I0.5'),
15:('RoomProfile/Operations','07,08','I0.4+'),16:('Service/Maintenance','07,12,13','I1+'),
17:('Security/Trips/Movement','02,06,19','I1+'),18:('EconomyLedger/Inventory','05,19,20','I0.6'),
19:('Progression/Calendar','07,10','I1+'),20:('Persistence/TowerAuthority','04,06,14,19,20','I0.2/I0.3'),
21:('ALL OWNERS + ServerKernel','01–21','I0.2+'),22:('IntegrationAcceptance/UX','08,09,21','per feature'),
23:('BalanceRegistry/DesignDecision','10,21','per feature')
}
subowner={
'3.3':'LeaseAndKeys','3.4':'Security','4.':'CalendarScheduler',
'6.':'ConstructionPlan','7.':'WorldMutationGateway',
'8.':'BuilderWork','10.1':'ShaftWorkPermit/Fleet',
'16.1':'RecyclingOperations','16.2':'HotelOperations','16.3':'Medical/Parking/Metro','16.4':'Cinema/Events', '16.5':'Treasure',
'17.3':'Security/Escort','17.4':'Security','17.6':'Security/BombDefusal','17.7':'Security/Fire',
'18.4':'EconomyLedger','18.5':'Economy/Person/Trips','18.6':'Economy/Inventory/Security',
'21.0':'CrossDomainGovernance','21.2':'Movement/Trip','21.3':'WorldMutation','21.4':'Scheduler',
'21.11':'Persistence/Identity','21.12':'Persistence','21.13':'Population/Fleet/Trips','21.14':'WorldMutation','21.15':'Calendar/Economy',
'21.18':'Application/Effects','21.19':'CashLot','21.20':'Construction/Population','21.24':'EntityBinding/WorldMutation',
}
rows=[];current=None
for n,line in enumerate(lines,1):
 m=re.match(r'^(#{2,4})\s+(.*)',line)
 if not m:continue
 h=m.group(2).strip();main=re.match(r'^([1-9]|1\d|2[0-3])\.\s',h)
 if main:current=int(main.group(1))
 if current is None or h.startswith('SENASTE') or h.startswith('Del ') or h.startswith('Källkompass') or h.startswith('Referenser och källstatus') or h.startswith('Originalspelet'):
  rows.append((n,len(m.group(1)),h,'HISTORIK/STRUKTUR','—','—','NOT_A_PRODUCT_ACCEPTANCE'))
  continue
 owner,docs,stage=chapters[current]
 for prefix,v in sorted(subowner.items(),key=lambda x:-len(x[0])):
  if h.startswith(prefix):owner=v;break
 status='ARCHITECTURE_COVERED_VERIFICATION_OPEN'
 if current in (7,8,10,18,20,21):status='CRITICAL_SCOPE_REQUIRES_GATE_REVIEW'
 if current==23:status='KNOWN_PRODUCT_DETAIL_DECISION_OPEN'
 rows.append((n,len(m.group(1)),h,owner,'ARKITEKTUR/'+docs,stage,status))
out=root/'SPARBARHET'/'A1.4-KRAVRUBRIKER-SPARINDEX.csv'
out.parent.mkdir(parents=True,exist_ok=True)
with out.open('w',encoding='utf-8',newline='') as f:
 w=csv.writer(f);w.writerow(('source_line','level','source_heading','proposed_single_owner','architecture_sections','implementation_gate','audit_status'));w.writerows(rows)
sha=hashlib.sha256(src.read_bytes()).hexdigest()
print(f'A1.4_SOURCE_HEADING_INDEX {len(rows)} headings, {sum(bool(re.match(r"^(?:[1-9]|1[0-9]|2[0-3])\. ",r[2])) for r in rows)} top-level requirements, SHA256={sha}')
print('CAVEAT: index checks headings/owners only, not every individual normative sentence.')
