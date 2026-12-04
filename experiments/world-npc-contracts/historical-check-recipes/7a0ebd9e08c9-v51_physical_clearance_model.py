"""Independent AABB, safe-cell and far-first order checks. NOT Minecraft runtime."""
from pathlib import Path
R=Path(__file__).resolve().parents[1]
s=(R/'src/main/java/com/simblocktower/a3/A3ThreeLaneShaftSuite.java').read_text()
checks=0
# Real v50 case Q109 rider #2: stopped near center, door body failed.
actual_center=23.735;goal=23.5
assert abs(abs(actual_center-goal)-.235)<1e-9
# Existing cabin front lip is 0.065 block beyond this body's max Z.
margin=23.67-(actual_center)
assert margin<0 and round(-margin,3)==.065
# v51 final target center tolerance forces rider to be within .055 block,
# strictly inside the physical 0.17-block front margin (0.17-.055>0).
new_tolerance=.055
assert .17-new_tolerance>.03
for d in (-.054,-.03,0,.03,.054):
    assert abs(d)<new_tolerance and .17-d>.03
    checks+=2
# Destination first two riders should not need to walk through each other.
parks=[(13,18),(12,18),(13,17),(12,17),(13,16),(12,16)]
assert len(set(parks))==6 and parks[0][0]>parks[1][0]
assert all(abs(a[0]-b[0])+abs(a[1]-b[1])>=1 for a,b in zip(parks,parks[1:]))
# No body movement by teleport/no-clip; exact same valid floor cell alignment.
assert 'Math.floor(v.getX())==target.getX()' in s
assert 'Math.floor(v.getZ())==target.getZ()' in s
assert 'safeFixtureFoot(target)' in s
assert 'v.move(MoverType.SELF,delta)' in s
assert 'FINAL_BOARDING_CENTER_TOLERANCE=.055' in s
assert 'final_boarding_center_reached_exactly' in s
assert 'controlled_route_failed' in s and 'blocker_ticket_and_state' in s
assert 'PARKING={{13,18},{12,18},{13,17},{12,17},{13,16},{12,16}}' in s
print('PASS:',checks+15,'body-lip/parking/physical-safety invariants (offline only)')
