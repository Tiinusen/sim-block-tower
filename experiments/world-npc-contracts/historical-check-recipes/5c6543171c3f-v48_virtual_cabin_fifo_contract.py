"""Source, geometry and schedule regressions. NOT a Minecraft/NeoForge run."""
from pathlib import Path
import re,collections,math,zipfile,json
R=Path(__file__).resolve().parents[1];D=R/'D1-BASLINJE'
s=(R/'src/main/java/com/simblocktower/a3/A3ThreeLaneShaftSuite.java').read_text()
c=(R/'src/main/java/com/simblocktower/a3/A3ClientAutoShutdown.java').read_text()
policy=(R/'A3-EXPORT-POLICY.ini').read_text()
suite='A3_G2_VIRTUAL_NPC_FIFO_V48'
assert f'SUITE="{suite}"' in s and suite in c and f'EXPECTED_SUITE={suite}' in policy
assert 'private static final int FIRST_CASE=75;' in s
cases=re.findall(r'"((?:TL|PX|PK|Q)\d+_[^"]+)"',s[s.index('static final String[] CASES='):s.index('static final int UP=')])
assert len(cases)==85,(len(cases),cases[-10:])
assert [t.split('_')[0] for t in cases[75:]]==[f'Q{i}' for i in range(75,85)]
wait=re.search(r'QUEUE_WAITING=\{(.*?)\};',s,re.S).group(1)
park=re.search(r'PARKING=\{(.*?)\};',s,re.S).group(1)
slots=[tuple(map(int,a)) for a in re.findall(r'\{(\d+),(\d+)\}',wait)]
parking=[tuple(map(int,a)) for a in re.findall(r'\{(\d+),(\d+)\}',park)]
assert len(slots)==8 and len(parking)==6 and len(set(slots))==8 and len(set(parking))==6
assert not set(slots)&set(parking)
assert all(abs(x-x2)+abs(z-z2)==1 for (x,z),(x2,z2) in zip(slots,slots[1:]))
assert all(x not in (9,10) for x,z in slots) and all(x in (12,13) for x,z in parking)
# Corridor/door route is PHYSICAL, but in-cabin NPC occupancy is LOGICAL.
# A player is never virtualized. Seat-distance checks were deliberately
 # discarded after the user clarified mixed NPC/player transport.
assert 't.boardingApproach=at(9+i,deck(r.origin)+1,15)' in s
assert 't.boardingViaApproach=test>=FIRST_CASE;' in s
assert 'BOARD_SEAT_CENTER_TOLERANCE' not in s
assert 'BOARD_SEAT_PEER_CLEARANCE' not in s
assert 'boarding_entry_body_verified' in s
assert 'npc_virtualized_after_physical_boarding' in s
assert 'npc_restored_in_cabin_for_physical_exit' in s
assert 'virtualizeNpcAfterEntry(Car c,Ticket t,Villager v)' in s
assert 'restoreNpcForExit(Car c,Ticket t)' in s
assert 'G2-NPC-VISUALISERING-OCH-SPELARE-I-HISS.md' in (D/'00-LAS-MIG-AKTUELL-STATUS.md').read_text()
assert 'HUVUDKRAV.md' in str(list(D.glob('HUVUDKRAV.md')))
board=s[s.index('case WAIT_BOARD -> {'):s.index('case CLOSE_START -> {')]
assert 'v.getBoundingBox().maxZ<door(currentFloor,0).getZ()-.03' in board
assert 'contains(c,v)' in board
assert board.index('if(!virtualizeNpcAfterEntry(c,t,v))return;')<board.index('t.boarded=true')
assert 'seatFullyReached' not in board
assert 'BOARD_SEAT_PEER_CLEARANCE' not in board
assert 'v.discard();t.entity=null;t.virtualized=true;' in s
assert 'v.setHealth(t.health);' in s
assert 't.entity=v.getUUID();t.virtualized=false;' in s
assert 'if(t.virtualized){' in s[s.index('private boolean step('):s.index('private int maxFloor()')]
assert 'npcVirtualizedInside==npcRestoredForExit' in s
assert 'v.getNavigation().stop();v.setNoAi(true);' in s
# Type-state tests, not a claim that the world engine works.
class Rider:
 def __init__(self):self.state='QUEUE';self.health=20;self.ticket=4
 def enter(self,body_inside,door_clear):
  if self.state=='QUEUE' and body_inside and door_clear:self.state='VIRTUAL_IN_CABIN';return True
  return False
 def leave(self,safe_dock,free_body):
  if self.state=='VIRTUAL_IN_CABIN' and safe_dock and free_body:self.state='PHYSICAL_EXIT';return True
  return False
for inside in [False,True]:
 for clear in [False,True]:
  r=Rider();actual=r.enter(inside,clear)
  assert actual==(inside and clear)
  if not actual:assert r.state=='QUEUE'
r=Rider();assert r.enter(True,True)
assert not r.leave(False,True)
assert not r.leave(True,False)
assert r.leave(True,True) and r.health==20 and r.ticket==4
assert 'ServerPlayer' in s and 'v.discard()' in s
assert '.discard()' not in s[s.index('private boolean worldBodyClear'):s.index('private boolean fullCandidate')]
assert 'QUEUE_LOCAL_MOTION_STALL_LIMIT=55' in s
assert 'CONTROLLED_ROUTE_ENTITY_CONGESTION' in s and 'v.move(MoverType.SELF,delta)' in s
assert 'RIDER_UNSAFE_MOVEMENT_AUTHORITY' in s
# Frozen exact case content from v47, both failure and success sequences.
frozen={
67:[(1,0,3,2),(1,6,3,2),(70,3,6,2),(130,3,0,2),(210,0,6,1),(260,6,0,1)],
68:[(1,0,3,2),(1,6,3,2),(110,3,0,2),(170,3,6,2),(270,0,6,1),(320,6,0,1)],
69:[(1,0,6,2),(20,6,0,2),(90,0,3,2),(130,3,6,2),(180,6,3,2)],
70:[(1,0,6,1),(1,3,0,1),(1,6,3,1),(90,6,0,1),(110,3,6,1),(180,0,3,1),(240,6,3,1)],
71:[(1,0,6,1),(1,3,0,1),(1,6,3,2),(60,6,0,1),(90,0,3,1),(125,3,6,2),(170,6,3,1),(215,0,6,1)],
72:[(1,0,6,1),(40,6,0,1),(80,0,3,1),(120,3,6,1),(160,6,3,1),(200,3,0,1),(240,0,6,1)],
73:[(1,0,6,1),(40,6,0,1),(80,0,3,1),(120,3,6,1),(160,6,3,1),(200,3,0,1),(240,0,6,1)],
74:[(1,0,3,2),(1,0,6,2),(1,0,3,2),(1,0,6,2)],
}
expected={75:frozen[67],76:frozen[68],77:frozen[69],78:frozen[71],79:frozen[74],
          80:frozen[70],81:frozen[72],82:frozen[73],
          83:[(1,0,3,2),(45,0,6,2),(90,0,3,2),(135,0,6,2)],
          84:[(1,3,0,2),(1,3,6,2),(75,3,0,2),(150,0,6,2)]}
plan=s[s.index('private void seedDynamicQueue()'):s.index('private boolean releaseQueueRequest(')]
checks=0
for case,exp in expected.items():
 key='74,79' if case==79 else '81,82' if case in (81,82) else str(case)
 m=re.search(r'case '+key+r'\s*->\s*\{(.*?)\}',plan,re.S)
 assert m,(case,'missing seed')
 actual=[tuple(map(int,t)) for t in re.findall(r'addRequest\((\d+),(\d+),(\d+),(\d+)\)',m.group(1))]
 assert actual==exp,(case,actual,exp)
 origins=collections.Counter();arrivals=collections.Counter()
 for t,f,to,num in actual:
  assert t>=1 and 0<=f<=6 and 0<=to<=6 and f!=to and 1<=num<=2
  origins[f]+=num;arrivals[to]+=num;checks+=5
 assert max(origins.values())<=8,(case,'waiting',origins)
 assert max(arrivals.values())<=6,(case,'parking',arrivals)
 checks+=4
# Distinct old source schedules are never overwritten; any real Q75 success
# is directly comparable to v47 Q67 failure.
for old,new in [(67,75),(68,76),(69,77),(71,78),(74,79),(70,80),(72,81),(73,82)]:
 assert expected[new]==frozen[old];checks+=1
# Physical FIFO rank movement model (only 1 rank vacancy at a time).
for n in range(1,9):
 q=list(range(n));total=0
 while q:
  q.pop(0)
  for i in range(len(q)):
   if q[i]>i:q[i]-=1;total+=1
  assert q==list(range(len(q)))
 assert total==n*(n-1)//2
 checks+=n
assert (D/'HUVUDKRAV.md').stat().st_size>500000
assert (D/'G2-SYNLIG-HISSKO-OCH-RORELSEKVALITET.md').is_file()
print('PASS',checks+48,'v48 NPC logical occupancy, physical door, frozen schedules and FIFO checks (NOT Minecraft)')
