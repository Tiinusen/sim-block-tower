"""Offline regression for A3 v41 interface contracts. NOT Minecraft/NeoForge proof.
Run: python VERIFIERING/v41_door_parking_yield_contract.py
"""
from pathlib import Path
import re,collections
root=Path(__file__).resolve().parents[1]
s=(root/'src/main/java/com/simblocktower/a3/A3ThreeLaneShaftSuite.java').read_text()
client=(root/'src/main/java/com/simblocktower/a3/A3ClientAutoShutdown.java').read_text()
policy=(root/'A3-EXPORT-POLICY.ini').read_text()
assert 'A3_G2_SHARED_3LANE_SHAFT_V41' in s and 'A3_G2_SHARED_3LANE_SHAFT_V41' in client and 'A3_G2_SHARED_3LANE_SHAFT_V41' in policy
assert 'Direction.NORTH' in s and 'DoorHingeSide.LEFT:col==doorCount()-1?DoorHingeSide.RIGHT' in s
assert 'lo.getValue(DoorBlock.FACING)!=Direction.NORTH' in s
assert 'private boolean safelyParked' in s and 'whole_body_clear' in s
assert 'vertical_yield_to_other_car' in s and 'MAX_VERTICAL_YIELD_TICKS' in s
assert 'EXIT_CLEAR_REASSERT' in s and 'EXIT_PARK_REASSERT' in s and 'EXIT_CLEAR_DOOR_TIMEOUT' in s
p=re.search(r'PARKING=\{(\{[^;]+\})\};',s)
assert p, 'PARKING mapping not found'
spots=[tuple(map(int,m)) for m in re.findall(r'\{(\d+),(\d+)\}',p.group(1))]
assert len(spots)==6 and len(set(spots))==6
assert all(6<=x<=13 and 16<=z<=18 for x,z in spots)
# The physical lift test is the authority on motion; these are independent
# design checks that catch duplicate destinations before a Windows run.
cases={
0:[(2,1),(0,1)],1:[(1,1),(1,1)],2:[(2,2),(0,1)],
3:[(6,1),(0,1)],4:[(6,1),(0,1),(3,1)],5:[],6:[],7:[],
8:[(2,2),(0,2)],9:[(6,2),(0,2),(3,2)],19:[(2,1)],20:[(2,3)],21:[(0,3)],22:[(2,2)],23:[(6,2),(0,2),(3,2)]}
checks=0
for n,groups in cases.items():
    used=collections.defaultdict(set)
    for floor,count in groups:
        for _ in range(count):
            slot=spots[len(used[floor])]
            assert slot not in used[floor],(n,floor,slot)
            used[floor].add(slot)
            # Even a Villager-size bounding box must fit supported landing.
            x,z=slot[0]+.5,slot[1]+.5
            assert 6.03<x-.3 and x+.3<13.97
            assert 15.12<z-.3 and z+.3<18.96
            checks+=4
    for sl in used.values():
        for a in sl:
            for b in sl:
                if a!=b:assert abs(a[0]-b[0])>=2 or abs(a[1]-b[1])>=2
# v36.3 transient collision: descending cabin at Y5/Z4 wants Y4/Z4,
# while a departing car at Y0/Z7 still overlaps in BOTH axes.
def overlaps(y1,z1,y2,z2):
    return y1<=y2+4 and y2<=y1+4 and z1<=z2+3 and z2<=z1+3
assert overlaps(4,4,0,7)
assert not overlaps(4,4,0,0)
print('PASS v41 static door/parking/yield contracts, checks:',checks+8)
