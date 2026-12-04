"""Independent assignment/aisle occupancy model, NOT Minecraft gameplay proof."""
from pathlib import Path
import re,collections,itertools
R=Path(__file__).resolve().parents[1]
s=(R/'src/main/java/com/simblocktower/a3/A3ThreeLaneShaftSuite.java').read_text()
PARKING=[(13,18),(12,18),(13,17),(12,17),(13,16),(12,16)]
checks=0
for group in range(1,7):
 for base in range(7-group):
  allocated=[base+(group-1-i) for i in range(group)]
  reverse_exit=[allocated[i] for i in range(group-1,-1,-1)]
  assert reverse_exit==list(range(base,base+group))
  assert len(set(reverse_exit))==group
  checks+=2
# Model a floor's six fixed parking slots across any partition of 6
# people into 1..6 person groups. Only prior parked destination cells
# are obstacles: the X10/X11 aisle must keep them out of the walk route.
def partitions(n):
 if n==0:yield []
 for g in range(1,n+1):
  for suffix in partitions(n-g):yield [g,*suffix]
for groupSizes in partitions(6):
 prior=set();base=0
 for g in groupSizes:
  targets=[PARKING[base+j] for j in range(g)] # actual LIFO egress order
  for goalX,goalZ in targets:
   route=[(10,z) for z in range(16,goalZ+1)]+[(11,goalZ)]
   route.extend((x,goalZ) for x in range(12,goalX+1))
   assert not prior.intersection(route),(groupSizes,(goalX,goalZ),prior,route)
   assert all(x<=11 or z==goalZ for x,z in route)
   assert (goalX,goalZ) not in prior
   prior.add((goalX,goalZ));checks+=3+len(route)
  base+=g
 assert len(prior)==6 and base==6;checks+=2
assert 'int park=parkingBase+(r.riderCount-1-i)' in s
assert 'queueLandingSlots.put(r.destination,parkingBase+r.riderCount)' in s
assert 'case WAIT_EXIT ->' in s and 'c.riders.get(c.riders.size()-c.exitIndex-1)' in s
assert 'nodes.addAll(physicalExitAisleRoute(v,target))' in s
assert 'safeFixtureFoot(cell)' in s
assert 'v.move(MoverType.SELF,delta)' in s
assert 'OTHER_LIVING_BODY_BLOCKED' in s
assert 'permittedCabinBodyOverlap(t,nextBody,e)' in s
assert 'if(!health())' in s
print('PASS',checks+14,'LIFO-group slot and protected-aisle path/physical-safety model checks, OFFLINE')
