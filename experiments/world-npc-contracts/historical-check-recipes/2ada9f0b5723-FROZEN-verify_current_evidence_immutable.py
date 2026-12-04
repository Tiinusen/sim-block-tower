#!/usr/bin/env python3
from pathlib import Path
from zipfile import ZipFile
from hashlib import sha256
import json
R=Path(__file__).resolve().parents[1];D=R/'D1-BASLINJE';E=D/'EVIDENS'
files=list(E.glob('*.zip'))
assert len(files)==47,(len(files),"47 raw zip include new v54")
reg=json.loads((D/'BEVISREGISTER-RAW.json').read_text())
assert len(reg)==47,(len(reg),"raw register rows")
assert len({p.name for p in files})==len(files)
for name in ['A3-v53-Q118-Q122-PRIMARY-EVIDENCE.zip','A3-v53-Q118-Q122-SECOND-VERIFIED-RUN-171701.zip','A3-v53-Q118-Q122-THIRD-VERIFIED-RUN-175930.zip']:
 with ZipFile(E/name) as z:
  assert z.testzip() is None
  rows=[json.loads(line) for n in z.namelist() if n.endswith('.jsonl') for line in z.read(n).splitlines() if line]
  assert sum(r.get('event')=='suite_complete' for r in rows)==1
  assert sum(r.get('status')=='PASS_REAL_DYNAMIC_QUEUE_DISPATCH' for r in rows if r.get('event')=='result')==5
assert sha256((E/'A3-v54-Q123-Q125-REAL-MINECRAFT-20261122-191819.zip').read_bytes()).hexdigest()=='935aaa8e0736ea07c429b21aff06056e10328ff72bcfab6b62420a92d6a892a3'
print('PASS: 47 historical RAW archives, all three v53 runs with 5 PASS each, v54 SHA256')
print('NOT TESTED: v56 Minecraft execution')
