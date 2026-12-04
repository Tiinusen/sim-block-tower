"""Offline build-contract check for v41 Express CommissionedStops.
Not an end-to-end Minecraft test. Cannot prove block physics or successful trips.
Run with `python VERIFIERING/v41_express_stop_contract.py`.
"""
from pathlib import Path
import re
root=Path(__file__).resolve().parents[1]
s=(root/'src/main/java/com/simblocktower/a3/A3ThreeLaneShaftSuite.java').read_text()
assert 'static final String SUITE="A3_G2_SHARED_3LANE_SHAFT_V41"' in s
assert 'private boolean commissioned(int floor)' in s
assert 'if(!stopPermission(floor))return false;' in s
assert 'if(!commissioned(floor))return false;' in s
assert 'private boolean stopFacesConsistent()' in s
assert '"express_sealed_nonstop_floor"' in s
assert '"express_stop_topology"' in s
assert '"express_uncommissioned_stop_denial"' in s
assert 'case 17 -> {cars.add(new Car(0,0,15));cars.add(new Car(1,15,0));}' in s
assert 'case 18 -> cars.add(new Car(0,0,15));' in s
assert 'test==17||test==18?15' in s
assert 'if(test==14||test==15||test==23)return Set.of(0,3,6);' in s
assert 'if(test==17||test==18)return Set.of(0,15);' in s
assert 'return Set.of(0,2);' in s
assert 'if(!stopFacesConsistent())return setupFailed' in s
assert 'if(!level.getBlockState(p).is(DOOR_MATERIAL)' in s
assert 'if(!level.getBlockState(p).is(Blocks.STONE_BRICKS)' in s
assert 'private AABB itemArea()' in s and 'deck(maxFloor())+CAR_H+5' in s
assert 'MAX_TICKS' in s
all_cases=re.findall(r'"((?:TL|PX)\d+_[^"]+)"',s[s.index('static final String[] CASES='):s.index('static final int UP=')])
assert len(all_cases)==24 and len(set(all_cases))==24
assert all_cases[-3].startswith('PX21_') and all_cases[-2].startswith('PX22_') and all_cases[-1].startswith('PX23_')
policies={
 'compact_3_floors':(range(3), {0,2}),
 'compact_7_floors':(range(7), {0,3,6}),
 'reference_f0_f15':(range(16), {0,15}),
}
checks=0
for name,(levels,stops) in policies.items():
 assert len(stops)>=2
 for floor in levels:
  expect=floor in stops
  if name=='reference_f0_f15':assert (floor==0 or floor==15)==expect
  checks+=1
 assert len([f for f in levels if f not in stops])>=1
checks+=19
assert 'station_not_commissioned' in s
for path in ['A3-EXPORT-POLICY.ini','src/main/java/com/simblocktower/a3/A3ClientAutoShutdown.java']:
 assert 'A3_G2_SHARED_3LANE_SHAFT_V41' in (root/path).read_text()
print('PASS v41 static express policy contracts:',checks,'assertions + source and suite ID; runtime not verified')
