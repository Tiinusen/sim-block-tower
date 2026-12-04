from pathlib import Path
from zipfile import ZipFile
import hashlib,json,re
R=Path(__file__).resolve().parents[1];D=R/'D1-BASLINJE';E=D/'EVIDENS'
assert len(re.findall(r'^## (?:[1-9]|1\d|2[0-3])\. ',(D/'HUVUDKRAV.md').read_text(),re.M))==23
assert len(list(E.glob('*.zip')))==46
assert (D/'OVERLAMNING.md').read_bytes()==(R/'OVERLAMNING-KOMPLETT-20261122.md').read_bytes()
for name in ['A3-v53-Q118-Q122-PRIMARY-EVIDENCE.zip','A3-v53-Q118-Q122-SECOND-VERIFIED-RUN-171701.zip','A3-v53-Q118-Q122-THIRD-VERIFIED-RUN-175930.zip']:
 with ZipFile(E/name) as z:
  assert z.testzip() is None
  rows=[json.loads(l) for n in z.namelist() for l in z.read(n).splitlines() if l]
  assert len([x for x in rows if x.get('event')=='suite_complete'])==1
  assert sum(x.get('status')=='PASS_REAL_DYNAMIC_QUEUE_DISPATCH' for x in rows if x.get('event')=='result')==5
  assert len([x for x in rows if x.get('event')=='fixture_cleanup' and x.get('restored')=='true' and x.get('conflicts')=='0'])==5
print('PASS: packaged historical evidence and 3 separate v53 runs integrity. No new Minecraft test executed.')
