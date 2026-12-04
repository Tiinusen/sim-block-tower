#!/usr/bin/env python3
from pathlib import Path
import re,csv
r=Path(__file__).resolve().parents[1]
s=(r/'D1-BASLINJE/HUVUDKRAV.md').read_text(encoding='utf-8').splitlines()
a=next(i for i,l in enumerate(s) if l.startswith('#### 21.0h'))
b=next(i for i,l in enumerate(s[a+1:],a+1) if l.startswith('### 21.1 '))
rows=[]
for i,line in enumerate(s[a:b],a+1):
 m=re.match(r'^\|\s*`(F\d\d)`\s+(.*?)\s*\|\s*(.*?)\s*\|\s*(.*?)\s*\|\s*(.*?)\s*\|$',line)
 if m:rows.append([i]+list(m.groups())+['SOURCE_DESIGN_NO_NEW_RUNTIME_PASS'])
assert len(rows)==14,[row[:3] for row in rows]
p=r/'SPARBARHET'/'A1.4-14-OMSTARTSFEL-KALLINDEX.csv'
with p.open('w',encoding='utf-8',newline='') as f:
 w=csv.writer(f);w.writerow(['source_line','id','source_failure','source_single_owner_and_receipt','source_recovery_rule','source_design_and_runtime_status','A1_4_independent_status']);w.writerows(rows)
print('A1.4_FAILURE_CASE_INDEX 14/14 exact source error rows; no Minecraft evidence upgraded')
