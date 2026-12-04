#!/usr/bin/env python3
import csv
from pathlib import Path
r=Path(__file__).resolve().parents[1]
with (r/'SPARBARHET'/'A1.3-GRINDMATRIS.csv').open(newline='',encoding='utf-8') as f: old=list(csv.DictReader(f))
assert len(old)==20
scoped={'A0-B2-GATEWAY','A0-B2-CHUNK','A3-SC-NATIVE'}
design={'RED-GW-01','RED-SCH-02','RED-GW-03','RED-GW-04','APP-OUTBOX','VANILLA-BLOCK','CHUNK-CALLBACK'}
rows=[]
for v in old:
 id=v['case_id']
 if id in scoped: decision='KEEP_SCOPED_PASS_NOT_RETEST'; checkpoint='No unchanged retest; respect original scope'
 elif id in design: decision='DESIGN_CONTRACT_MUST_BE_SIGNED';checkpoint='Before D1 architecture freeze; RED remains until product fix'
 else:decision='PHYSICAL_OR_FEATURE_RELEASE_GATE';checkpoint='At owning module implementation, not before design freeze'
 rows.append({**v,'A1_4_workclass':decision,'A1_4_scheduling':checkpoint,'new_evidence':'NO_NEW_MINECRAFT_EVIDENCE'})
p=r/'SPARBARHET'/'A1.4-GRINDAR-20-BESLUT.csv'
with p.open('w',newline='',encoding='utf-8') as f:
 w=csv.DictWriter(f,fieldnames=rows[0].keys());w.writeheader();w.writerows(rows)
from collections import Counter
print('A1.4_GATE_CLASSIFICATION',dict(Counter(row['A1_4_workclass'] for row in rows)))
