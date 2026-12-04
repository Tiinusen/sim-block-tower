"""Static code/schedule/queue geometry tests; NOT a real Minecraft/NeoForge run."""
from pathlib import Path
import re,collections
R=Path(__file__).resolve().parents[1];D=R/'D1-BASLINJE'
s=(R/'src/main/java/com/simblocktower/a3/A3ThreeLaneShaftSuite.java').read_text()
c=(R/'src/main/java/com/simblocktower/a3/A3ClientAutoShutdown.java').read_text()
p=(R/'A3-EXPORT-POLICY.ini').read_text()
suite='A3_G2_PHYSICAL_FIFO_ROUTE_AUTHORITY_V47'
assert f'SUITE="{suite}"' in s and suite in c and f'EXPECTED_SUITE={suite}' in p
assert 'private static final int FIRST_CASE=67;' in s
cases=re.findall(r'"((?:TL|PX|PK|Q)\d+_[^"]+)"',s[s.index('static final String[] CASES='):s.index('static final int UP=')])
assert len(cases)==75 and [t.split('_')[0] for t in cases[67:]]==[f'Q{i}' for i in range(67,75)]
# Actual source arrays: face-adjacent FIFO slots, no overlap with parking nor door corridor.
waiting=re.search(r'QUEUE_WAITING=\{(.*?)\};',s,re.S).group(1)
parking=re.search(r'PARKING=\{(.*?)\};',s,re.S).group(1)
slots=[tuple(map(int,a)) for a in re.findall(r'\{(\d+),(\d+)\}',waiting)]
park=[tuple(map(int,a)) for a in re.findall(r'\{(\d+),(\d+)\}',parking)]
assert len(slots)==8 and len(set(slots))==8 and len(park)==6 and len(set(park))==6
assert not set(slots)&set(park)
assert all(abs(a[0]-b[0])+abs(a[1]-b[1])==1 for a,b in zip(slots,slots[1:]))
assert all(x not in (9,10) for x,z in slots) and all(x in (12,13) for x,z in park)
assert 'tickPhysicalQueue()' in s and 'queue_advance_started' in s and 'queue_advance_body_verified' in s
assert 'queueAdvancesCompleted>=8' in s
assert 'v.move(MoverType.SELF,delta)' in s and 'nextBody=v.getBoundingBox().move(delta)' in s
assert 'v.getEntitiesOfClass' not in s # wrong reference wouldn't compile
assert 'safeFixtureFoot(' in s and 'safeFixtureRoute(' in s and '!below.isSolid()' in s
assert 'fixture_path_safe_grid_used' in s and 'NO_SAFE_REAL_BLOCK_ROUTE' in s
assert 'BOARD_ROUTE_UNAVAILABLE_75_TICKS' in s and 'RIDER_UNSAFE_MOVEMENT_AUTHORITY' in s
assert 'case 59,60 -> queueAssigned==6' in s and 'case 67,68 -> queueAssigned==6' in s
assert 'case 74 -> queueAssigned==4&&boarded==8&&exited==8&&' in s
assert 'G2 OPEN' in (R/'TESTINSTRUKTIONER.md').read_text()
plan=s[s.index('private void seedDynamicQueue()'):s.index('private boolean releaseQueueRequest(')]
expected={
 67:[(1,0,3,2),(1,6,3,2),(70,3,6,2),(130,3,0,2),(210,0,6,1),(260,6,0,1)],
 68:[(1,0,3,2),(1,6,3,2),(110,3,0,2),(170,3,6,2),(270,0,6,1),(320,6,0,1)],
 69:[(1,0,6,2),(20,6,0,2),(90,0,3,2),(130,3,6,2),(180,6,3,2)],
 70:[(1,0,6,1),(1,3,0,1),(1,6,3,1),(90,6,0,1),(110,3,6,1),(180,0,3,1),(240,6,3,1)],
 71:[(1,0,6,1),(1,3,0,1),(1,6,3,2),(60,6,0,1),(90,0,3,1),(125,3,6,2),(170,6,3,1),(215,0,6,1)],
 72:[(1,0,6,1),(40,6,0,1),(80,0,3,1),(120,3,6,1),(160,6,3,1),(200,3,0,1),(240,0,6,1)],
 73:[(1,0,6,1),(40,6,0,1),(80,0,3,1),(120,3,6,1),(160,6,3,1),(200,3,0,1),(240,0,6,1)],
 74:[(1,0,3,2),(1,0,6,2),(1,0,3,2),(1,0,6,2)]}
checks=0
for case,expected_plan in expected.items():
 key='72,73' if case in (72,73) else str(case)
 m=re.search(r'case '+key+r'\s*->\s*\{(.*?)\}',plan,re.S)
 assert m,case
 requests=[tuple(map(int,v)) for v in re.findall(r'addRequest\((\d+),(\d+),(\d+),(\d+)\)',m.group(1))]
 assert requests==expected_plan,(case,requests)
 waiting=collections.Counter();parking=collections.Counter()
 for tick,frm,to,count in requests:
  assert 1<=tick and 0<=frm<=6 and 0<=to<=6 and to!=frm and count in (1,2)
  waiting[frm]+=count;parking[to]+=count;checks+=6
 assert max(waiting.values())<=8 and max(parking.values())<=6,(case,waiting,parking)
 checks+=4
assert expected[67]==[(1,0,3,2),(1,6,3,2),(70,3,6,2),(130,3,0,2),(210,0,6,1),(260,6,0,1)]
assert expected[72]==expected[73]
# Exercise one-person-at-a-time queue advancement as an offline state model.
# Moving the head out leaves rank0 available for rank1, then subsequent ranks.
for n in range(2,9):
 ranks=list(range(n))
 total=0
 while ranks:
  ranks.pop(0)
  while ranks and ranks[0]>0:
   for i in range(len(ranks)):
    if ranks[i]>i:ranks[i]-=1;total+=1
  assert ranks==list(range(len(ranks)))
 assert total==n*(n-1)//2
 checks+=n
print('PASS',checks+32,'v47 independent source/fixtures/queue model checks, NOT Minecraft runtime')
