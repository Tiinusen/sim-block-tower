"""Independent frozen v53 physical demand scope/novelty checks.
NOT Minecraft nor NeoForge runtime."""
from pathlib import Path
from collections import Counter
import re
R=Path(__file__).resolve().parents[1]
s=(R/'src/main/java/com/simblocktower/a3/A3ThreeLaneShaftSuite.java').read_text()
pol=(R/'A3-EXPORT-POLICY.ini').read_text()
client=(R/'src/main/java/com/simblocktower/a3/A3ClientAutoShutdown.java').read_text()
SUITE='A3_G2_NEW_TRAFFIC_COVERAGE_V53'
assert f'SUITE="{SUITE}"' in s and f'EXPECTED_SUITE={SUITE}' in pol and SUITE in client
assert 'private static final int FIRST_CASE=118;' in s
hdr=s[s.index('static final String[] CASES='):s.index('static final int UP=')]
ids=re.findall(r'"((?:TL|PX|PK|Q)\d+_[^"]+)"',hdr)
assert len(ids)==123,len(ids)
assert [n.split('_')[0] for n in ids[118:]]==[f'Q{i}' for i in range(118,123)]
assert 'Arrays.copyOfRange(CASES,FIRST_CASE,CASES.length)' in s
plan=s[s.index('private void seedDynamicQueue()'):s.index('private boolean releaseQueueRequest(')]
branches={}
for h,braced,single in re.findall(r'case ([0-9,]+)\s*->\s*(?:\{(.*?)\}|(addRequest\(.*?\);))',plan,re.S):
 for k in h.split(','):
  rows=[tuple(int(v) for v in x) for x in re.findall(r'addRequest\((\d+),(\d+),(\d+),(\d+)\)',braced or single)]
  branches[int(k)]=rows
expect={118:(1,3,8),119:(2,4,10),120:(3,6,12),121:(2,6,12),122:(3,6,14)}
assert all(i in branches for i in expect)
prev={tuple(v) for k,v in branches.items() if k<118}
checks=0
for case,(cars,tickets,riders) in expect.items():
 rows=branches[case]
 assert len(rows)==tickets and sum(t[3] for t in rows)==riders,(case,rows)
 assert tuple(rows) not in prev,('NOT A NEW TEST',case)
 assert all(t[0]>=1 and t[1] in (0,3,6) and t[2] in (0,3,6) and t[1]!=t[2] and 1<=t[3]<=6 for t in rows)
 waiting=Counter();landing=Counter()
 for tick,frm,to,n in rows:
  waiting[frm]+=n;landing[to]+=n;checks+=5
 assert all(n<=8 for n in waiting.values()),(case,waiting)
 assert all(n<=6 for n in landing.values()),(case,landing)
 checks+=2
assert branches[121][0][1]==branches[121][1][1]==3
assert (branches[121][0][2]-3)*(branches[121][1][2]-3)<0
assert 'case 118 -> queueAssigned==3&&boarded==8&&exited==8' in s
assert 'case 119 -> queueAssigned==4&&boarded==10&&exited==10' in s
assert 'case 120 -> queueAssigned==6&&boarded==12&&exited==12' in s
assert 'case 121 -> queueAssigned==6&&boarded==12&&exited==12' in s
assert 'case 122 -> queueAssigned==6&&boarded==14&&exited==14' in s
assert 'case 31,40,49,57,64,72,81,93,95,105,107,109,111,115,118 ->' in s
assert '112,116,119,121 ->' in s and '117,120,122 ->' in s
print('PASS',checks+18,'new distinct traffic series, physics capacity and selected case-oracle checks; OFFLINE ONLY')
