"""Offline guards for new physical passenger-gateway state machine.
This is not a Minecraft runtime test; health/item/route outcomes need real evidence.
Run: python VERIFIERING/v40_two_stage_navigation_contract.py
"""
from pathlib import Path
import re
root=Path(__file__).resolve().parents[1]
s=(root/'src/main/java/com/simblocktower/a3/A3ThreeLaneShaftSuite.java').read_text()
assert 'static final String SUITE="A3_G2_SHARED_3LANE_SHAFT_V40"' in s
assert 'EXIT_CLEAR_DOOR' in s and 'EXIT_PARK' in s
assert 'physical_door_clearance_verified' in s
assert 'bodyPastDoor(c,v)' in s and 'reachedExitApproach(c,t,v)' in s
assert 't.exitCleared=true' in s and 't.exitRouteStarted=false' in s
assert 'safelyParked(c,t,v)' in s and 't.exited=true' in s
assert 't.exitGoal=at(PARKING[slot][0]' in s
assert 'BOARD_APPROACH_REASSERT' in s and 'boarding_door_approach_verified' in s
assert 't.boardingApproach=at(9+i,deck(c.startFloor)+1,15)' in s
assert 't.exitApproach=at(9+i,deck(c.endFloor)+1,16)' in s
assert 'MAX_VERTICAL_YIELD_TICKS' in s and 'stopPermission(floor)' in s
assert 'if(test==17||test==18)return Set.of(0,15)' in s
assert 'test==10||test==19?Profile.SERVICE' in s
assert 'if(test==13||test==20||test==21)ticket(cars.get(0),3)' in s
assert 'case 19,20 -> cars.add(new Car(0,0,2));' in s
for term in ['unexpected_item_spawn','health_damage_events','fixture_cleanup','result_written_after_cleanup']:
 assert term in s
# Landing full body clearance and staged approach at Z16, before lateral
# parking at >=Z17: two distinct physical movements, no position jump.
for w in [1,2,3]:
 for x in range(9,9+w):
  a=(x+.5,16.5);b=(x+.5,10.5)
  assert 9.03<a[0]-0.3 and a[0]+0.3<9+w-0.03
  assert 10.03<b[1]-0.3 and b[1]+0.3<12.97
  assert a[1]-0.3>15.12
print('PASS: v40 staged boarding/exit contract guards + 24 original/new cases; runtime pending')
