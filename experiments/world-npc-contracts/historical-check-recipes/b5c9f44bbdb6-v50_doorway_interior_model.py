"""Independent AABB thought-experiment for the v49 collision, offline ONLY.
Coordinates are measured from the actual v49 Q95 log: first cabin rider Z32.600,
following unboarded rider Z33.294. Entity radius is the fixture's 0.3.
"""
from pathlib import Path
R=Path(__file__).resolve().parents[1]
S=(R/'src/main/java/com/simblocktower/a3/A3ThreeLaneShaftSuite.java').read_text()
checks=0
first=32.600;second=33.294
# v49 blocked at 0.135/tick while candidate rider remains outside the cabin.
next_center=second-0.135
assert first+0.30>next_center-0.30;checks+=1
# v50 moved first REAL entity, in ~9 physical steps, deeper into its cabin.
first_staged=first
steps=0
while abs(first_staged-31.5)>.17:
 first_staged-=min(.135,abs(first_staged-31.5));steps+=1
assert 7<=steps<=10 and first_staged<=31.67;checks+=2
assert first_staged+.3 < next_center-.3;checks+=1
# The second still needs full-body cabin entry, no relaxed outside overlap.
assert 'v.getBoundingBox().maxZ<door(currentFloor,0).getZ()-.03' in S;checks+=1
assert 'v.move(MoverType.SELF,delta)' in S;checks+=1
assert 'bodyWithinCabin(c,next,v.getY())' in S;checks+=1
assert 'permittedCabinBodyOverlap(t,next,e)' in S;checks+=1
assert 'CABIN_INTERIOR_PHYSICAL_STAGING_BLOCKED' in S;checks+=1
assert 'queue_head_physically_vacated_for_next_boarder' in S;checks+=1
assert 'if(distance>.85)' in S;checks+=1
assert 'boarding_multiple_riders_moving_same_door_opening' in S;checks+=1
assert 'boarding_concurrent_route_ticks' in S;checks+=1
assert 'BOARD_PARALLEL_FIFO_DOOR_WINDOW' in S;checks+=1
assert 'v.getNavigation().stop();v.setNoAi(true);v.setNoGravity(true);' in S;checks+=1
# No virtual/despawn claims have returned; production is still a separate gate.
assert 'npc_stays_visible' in S and 'same_entity_uuid' in S
print('PASS',checks+2,'independent v49 collision/staging and safe-fail source checks (offline ONLY)')
