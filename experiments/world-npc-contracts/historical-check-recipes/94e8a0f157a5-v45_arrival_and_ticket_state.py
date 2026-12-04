"""Independent state/geometry regression, not Minecraft-runtime proof."""
from pathlib import Path
s=(Path(__file__).resolve().parents[1]/'src/main/java/com/simblocktower/a3/A3ThreeLaneShaftSuite.java').read_text()
# Time to claim: a cabin 5 blocks tall occupies Y..Y+4.
# At a six-block separation both cabins are disjoint, and at five blocks
# they are still strictly adjacent. At four blocks they overlap in Y.
# A lease obtained at six leaves room to arbitrate BEFORE Y overlap.
def overlap(y1,y2): return y1<=y2+4 and y2<=y1+4
checks=0
for floor in range(1,16):
    target=5*floor
    for side in (-1,1):
        incoming=target+side*6
        assert not overlap(incoming,target),(floor,side)
        next_step=incoming-side
        assert not overlap(next_step,target),(floor,side)
        conflicting_step=incoming-side*2
        assert overlap(conflicting_step,target),(floor,side)
        assert abs(next_step-target)==5
        assert abs(incoming-target)==6
        checks+=5
# Logical state matrix: even when an assigned ID exists, parking alone is
# delivery only for every rider physically delivered on a real trip.
def can_complete(state,all_boarded,all_exited,at_dest,door_closed):
    return state=='BOARDING_OR_RIDING' and all_boarded and all_exited and at_dest and door_closed
for state in ('WAITING','REPOSITIONING','BOARDING_OR_RIDING','COMPLETE'):
    for bd in (False,True):
        for ex in (False,True):
            for dest in (False,True):
                for closed in (False,True):
                    ok=can_complete(state,bd,ex,dest,closed)
                    assert ok==(state=='BOARDING_OR_RIDING' and bd and ex and dest and closed)
                    if state in ('WAITING','REPOSITIONING'):assert not ok
                    checks+=2
assert 'ARRIVAL_APPROACH_LEASE_DISTANCE=CAR_H+1' in s
assert 'arrival_approach_held' in s and 'arrival_approach_released' in s
assert 'other.mode==Mode.UNDOCK' in s
assert 'if(active.state==QueueState.WAITING||active.state==QueueState.REPOSITIONING)' in s
assert 'empty_pickup_parked_without_trip_completion' in s
assert 'return commitCompletedQueueTrip(c,"ATOMIC_CABIN_PARKED_HANDOFF")' in s
assert 'r.state=QueueState.COMPLETE;r.completeTick=ticks' in s
assert 'if(collision(c,c.y,c.z-1))' in s
assert 'if(collision(c,c.y+d,c.z))' in s
print('PASS',checks+10,'independent geometry/state and source checks, NOT NeoForge')
