"""Source-only v50 exact schedule proofs. NOT a Minecraft runtime test."""
from pathlib import Path
import re,collections
R=Path(__file__).resolve().parents[1]
S=(R/'src/main/java/com/simblocktower/a3/A3ThreeLaneShaftSuite.java').read_text()
C=(R/'src/main/java/com/simblocktower/a3/A3ClientAutoShutdown.java').read_text()
P=(R/'A3-EXPORT-POLICY.ini').read_text()
SUITE='A3_G2_PARALLEL_DOOR_INTAKE_V50'
assert f'static final String SUITE="{SUITE}"' in S and SUITE in C and f'EXPECTED_SUITE={SUITE}' in P
assert 'private static final int FIRST_CASE=97;' in S
assert 'private int test=FIRST_CASE' in S
assert 'Arrays.copyOfRange(CASES,FIRST_CASE,CASES.length)' in S
names=re.findall(r'"((?:TL|PX|PK|Q)\d+_[^"]+)"',S[S.index('static final String[] CASES='):S.index('static final int UP=')])
assert len(names)==111,len(names)
assert [n.split('_')[0] for n in names[97:]] == [f'Q{i}' for i in range(97,111)]
plan=S[S.index('private void seedDynamicQueue()'):S.index('private boolean releaseQueueRequest(')]
entries={}
for label,body in re.findall(r'case ([0-9,]+)\s*->\s*(\{.*?\}|addRequest\(.*?\);)',plan,re.S):
 for name in label.split(','):
  entries[int(name)]=[tuple(int(v) for v in row) for row in re.findall(r'addRequest\((\d+),(\d+),(\d+),(\d+)\)',body)]
assert all(i in entries for i in range(85,111)),[i for i in range(85,111) if i not in entries]
for old in range(85,97):
 new=old+12
 assert entries[old]==entries[new],(old,new,entries[old],entries[new])
assert entries[95]==entries[107]==entries[109]
assert entries[89]==entries[101]==entries[110]
assert len(entries[109])==1 and entries[109][0][3]==6
assert len(entries[110])==4 and sum(r[3] for r in entries[110])==8
checks=0
for case in range(97,111):
 starts=collections.Counter();ends=collections.Counter()
 for tick,frm,to,count in entries[case]:
  assert tick>=1 and 0<=frm<=6 and 0<=to<=6 and frm!=to
  assert 1<=count<=6
  starts[frm]+=count;ends[to]+=count
  checks+=5
 assert max(starts.values())<=8, (case,starts)
 assert max(ends.values())<=6, (case,ends)
 checks+=2
for item in ('case 109 -> queueAssigned==1&&boarded==6&&exited==6',
 'case 110 -> queueAssigned==4&&boarded==8&&exited==8',
 'boardingConcurrentRouteTicks>0','onboardInteriorStagingConfirmed>=5',
 'queueAdvancesCompleted>=8'):
 assert item in S,item
print('PASS',checks+23,'strict frozen v49 schedule, profile scope, and oracle checks (offline ONLY)')
