#!/usr/bin/env python3
from pathlib import Path
import re,csv
r=Path(__file__).resolve().parents[1]
s=(r/'D1-BASLINJE/HUVUDKRAV.md').read_text().splitlines()
start=next(i for i,l in enumerate(s) if l.startswith('#### 21.0f'))
end=next(i for i,l in enumerate(s[start+1:],start+1) if l.startswith('#### 21.0g'))
rows=[]
priorities={3:'I0.2/4',4:'I0.4',5:'I0.4',6:'I0.4',8:'I0.5',10:'I0.7',11:'I0.7',12:'I0.6',13:'I0.6',14:'I0.6',15:'I0.6',17:'I1',18:'I1',19:'I1',20:'I0.2/5',22:'I0.4',24:'I1',25:'I0.2',26:'I0.2'}
for i,line in enumerate(s[start:end],start+1):
 m=re.match(r'^\|\s*(\d{1,2})\s*\|\s*(.*?)\s*\|\s*(.*?)\s*\|\s*(.*?)\s*\|$',line)
 if m:
  n=int(m.group(1))
  rows.append([n,i,m.group(2),m.group(3),m.group(4),priorities.get(n,'per feature'), 'DESIGNED_NOT_RUNTIME_ACCEPTED'])
assert len(rows)==26 and [x[0] for x in rows]==list(range(1,27)),rows
p=r/'SPARBARHET'/'A1.4-26-SPELKEDJOR-KALLINDEX.csv'
with p.open('w',newline='',encoding='utf-8') as f:
 w=csv.writer(f);w.writerow(['original_id','original_source_line','exact_source_flow','source_owner_failure_contract','source_remaining_validation','first_relevant_implementation_gate','independent_audit_status']);w.writerows(rows)
print('A1.4_FLOW_INDEX 26/26 exact original flow rows preserved as text; runtime not upgraded.')
