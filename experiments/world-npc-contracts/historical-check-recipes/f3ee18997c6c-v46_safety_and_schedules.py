"""Offline source checks, NOT Java 25/NeoForge or physical queue evidence."""
from pathlib import Path
import re,collections
root=Path(__file__).resolve().parents[1]
s=(root/'src/main/java/com/simblocktower/a3/A3ThreeLaneShaftSuite.java').read_text()
c=(root/'src/main/java/com/simblocktower/a3/A3ClientAutoShutdown.java').read_text()
p=(root/'A3-EXPORT-POLICY.ini').read_text()
suite='A3_G2_ROUTE_GRANT_GUARD_V46'
assert f'SUITE="{suite}"' in s and suite in c and f'EXPECTED_SUITE={suite}' in p
assert 'private static final int FIRST_CASE=59;' in s
cases=re.findall(r'"((?:TL|PX|PK|Q)\d+_[^"]+)"',s[s.index('static final String[] CASES='):s.index('static final int UP=')])
assert len(cases)==67,(len(cases),cases[-8:])
assert [v.split('_')[0] for v in cases[59:]]==[f'Q{i}' for i in range(59,67)]
assert 'v.setNoAi(false);routeGrantsBeforeWake++;' in s
travel=s[s.index('private boolean travel('):s.index('private boolean startControlledRoute(')]
assert travel.index('v.setNoAi(true);')<travel.index('v.getNavigation().createPath(')<travel.index('v.getNavigation().moveTo(')<travel.index('v.setNoAi(false);')
assert 'route_grant_denied_actor_frozen' in s
assert 'riderMotionAuthority()' in s and s.index('if(!riderMotionAuthority())return;')<s.index('if(!health()){')
assert 'RIDER_UNSAFE_MOVEMENT_AUTHORITY' in s and 'v.setDeltaMovement(Vec3.ZERO)' in s
assert 'MAX_RIDER_TICK_DISPLACEMENT=1.35' in s and 'MAX_PLATFORM_HEIGHT_ERROR=.48' in s
assert 'G2-SYNLIG-HISSKO-OCH-RORELSEKVALITET.md' in (root/'D1-BASLINJE/00-LAS-MIG-AKTUELL-STATUS.md').read_text()
plan=s[s.index('private void seedDynamicQueue()'):s.index('private boolean releaseQueueRequest(')]
expected={
59:[(1,0,3,2),(1,6,3,2),(70,3,6,2),(130,3,0,2),(210,0,6,1),(260,6,0,1)],
60:[(1,0,3,2),(1,6,3,2),(110,3,0,2),(170,3,6,2),(270,0,6,1),(320,6,0,1)],
61:[(1,0,6,2),(20,6,0,2),(90,0,3,2),(130,3,6,2),(180,6,3,2)],
62:[(1,0,6,1),(1,3,0,1),(1,6,3,1),(90,6,0,1),(110,3,6,1),(180,0,3,1),(240,6,3,1)],
63:[(1,0,6,1),(1,3,0,1),(1,6,3,2),(60,6,0,1),(90,0,3,1),(125,3,6,2),(170,6,3,1),(215,0,6,1)],
64:[(1,0,6,1),(40,6,0,1),(80,0,3,1),(120,3,6,1),(160,6,3,1),(200,3,0,1),(240,0,6,1)],
65:[(1,0,6,1),(40,6,0,1),(80,0,3,1),(120,3,6,1),(160,6,3,1),(200,3,0,1),(240,0,6,1)],
66:[(1,0,6,2),(1,3,0,1),(1,6,3,1),(80,6,0,2),(120,3,6,1),(160,0,3,1),(220,6,3,2)]
}
checks=0
for case,expect in expected.items():
 match=re.search(r'case '+str(case)+r'\s*->\s*\{(.*?)\}',plan,re.S)
 if case in (64,65):match=re.search(r'case 57,58,64,65\s*->\s*\{(.*?)\}',plan,re.S)
 assert match,case
 found=[tuple(map(int,a)) for a in re.findall(r'addRequest\((\d+),(\d+),(\d+),(\d+)\)',match.group(1))]
 assert found==expect,(case,found)
 wait=collections.Counter();park=collections.Counter()
 for tick,origin,dest,riders in found:
  assert origin!=dest and 0<=origin<=6 and 0<=dest<=6
  assert 1<=riders<=2 and tick>=1
  wait[origin]+=riders;park[dest]+=riders
  checks+=7
 assert max(wait.values())<=8 and max(park.values())<=6,(case,wait,park)
 checks+=4
assert expected[59] == [(1,0,3,2),(1,6,3,2),(70,3,6,2),(130,3,0,2),(210,0,6,1),(260,6,0,1)]
assert expected[64] == expected[65]
print('PASS',checks+20,'v46 static ownership, schedules, capacity and evidence-boundary assertions (NOT runtime)')
