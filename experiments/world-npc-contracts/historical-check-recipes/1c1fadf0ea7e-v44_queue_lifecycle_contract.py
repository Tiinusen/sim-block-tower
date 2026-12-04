"""Independent offline checks for v44 atomic queue completion and bounds.
These are design/regression assertions, NOT a real Minecraft/NeoForge run.
"""
from pathlib import Path
import re,collections
root=Path(__file__).resolve().parents[1]
s=(root/'src/main/java/com/simblocktower/a3/A3ThreeLaneShaftSuite.java').read_text()
client=(root/'src/main/java/com/simblocktower/a3/A3ClientAutoShutdown.java').read_text()
policy=(root/'A3-EXPORT-POLICY.ini').read_text()
suite='A3_G2_DYNAMIC_QUEUE_ATOMIC_HANDOFF_V44'
assert f'static final String SUITE="{suite}"' in s
assert suite in client and f'EXPECTED_SUITE={suite}' in policy
assert 'private static final int FIRST_CASE=43;' in s
cases=re.findall(r'"(Q\d+_[^"]+)"',s[s.index('static final String[] CASES='):s.index('static final int UP=')])
assert len(cases)==23, len(cases)
assert [t.split('_')[0] for t in cases[15:]]==[f'Q{i}' for i in range(43,51)]
assert 'Arrays.copyOfRange(CASES,FIRST_CASE,CASES.length)' in s
assert 'return commitCompletedQueueTrip(c,"ATOMIC_CABIN_PARKED_HANDOFF")' in s
assert 'parked.assignedQueueRequest>=0' in s
assert 'if(r.state==QueueState.REPOSITIONING)return true' in s
assert 'r.state=QueueState.COMPLETE;r.completeTick=ticks' in s
assert 'c.assignedQueueRequest=-1;queueCompleted++' in s
assert 'QUEUE_DUPLICATE_COMPLETION' in s
assert 'QUEUE_COMPLETION_PHYSICAL_PROOF_MISSING' in s
assert 'MAX_UNDOCK_SPATIAL_YIELD_TICKS=150' in s
assert 'EXIT_PARK_STALL_TICKS=85,EXIT_PARK_HARD_TICKS=360' in s
assert 'Math.abs(v.getY()-worldFeetY(c))<.34' in s
assert 'Math.hypot(v.getX()-t.exitGoal.getX()-.5,' in s
assert 'exit_park_progress_grace' in s
assert 'queue_final_oracle_probe' in s
assert 'if(collision(c,c.y,c.z-1))' in s
# Frozen published request schedules for precise, non-cherry-picked repeats.
schedules={
 30:[(1,0,6,1),(1,3,0,1),(1,6,3,1),(90,6,0,1),(110,3,6,1)],
 36:[(1,0,6,1),(1,3,0,1),(1,6,3,1),(90,6,0,1),(110,3,6,1)],
 39:[(1,3,0,1),(1,6,3,1),(90,0,6,1),(150,3,6,1)],
 42:[(1,0,6,2),(20,6,0,2),(90,0,3,2),(130,3,6,2),(180,6,3,2)],
 43:[(1,0,6,1),(1,3,0,1),(1,6,3,1),(90,6,0,1),(110,3,6,1)],
 44:[(1,3,0,1),(1,6,3,1),(90,0,6,1),(150,3,6,1)],
 45:[(1,0,6,2),(20,6,0,2),(90,0,3,2),(130,3,6,2),(180,6,3,2)],
 46:[(1,0,6,1),(1,3,0,1),(1,6,3,1),(90,6,0,1),(110,3,6,1),(180,0,3,1),(240,6,3,1)],
 47:[(1,0,6,2),(1,6,0,2),(120,3,6,2),(160,6,3,2)],
 48:[(1,0,3,1),(1,3,6,1),(1,6,0,1),(70,3,0,1),(95,6,3,1),(115,0,6,1),(190,3,6,1)],
 49:[(1,0,6,1),(40,6,0,1),(80,0,3,1),(120,3,6,1),(160,6,3,1)],
 50:[(1,0,6,1),(40,6,0,1),(80,0,3,1),(120,3,6,1),(160,6,3,1)],
}
assert schedules[43]==schedules[36]==schedules[30]
assert schedules[44]==schedules[39]
assert schedules[45]==schedules[42]
assert schedules[49]==schedules[50]
# Extract source branches and compare to stored schedule exact tick/floor/riders.
checks=0
for k in range(43,51):
    if k==45: match=re.search(r'case 42,45\s*->\s*\{(.*?)\}',s,re.S)
    elif k in (49,50):match=re.search(r'case 49,50\s*->\s*\{(.*?)\}',s,re.S)
    else:match=re.search(rf'case {k}\s*->\s*\{{(.*?)\}}',s,re.S)
    assert match,(k,'missing source fixture')
    actual=[tuple(map(int,m)) for m in re.findall(r'addRequest\((\d+),(\d+),(\d+),(\d+)\)',match.group(1))]
    assert actual==schedules[k],(k,actual,schedules[k]);checks+=1
    arrivals=collections.Counter();waiting=collections.Counter()
    for tick,frm,to,count in actual:
        assert 0<=frm<=6 and 0<=to<=6 and frm!=to
        assert count in (1,2) and tick>=1
        waiting[frm]+=count;arrivals[to]+=count
        checks+=4
    # The fixed lab has 8 waiting and 6 parking slots per floor, scoped to
    # the whole test. This counts cumulative riders, not simultaneous alone.
    assert all(n<=8 for n in waiting.values()),(k,waiting)
    assert all(n<=6 for n in arrivals.values()),(k,arrivals)
print('PASS v44 identity, frozen repeat schedules, safety contract:',checks,'offline checks')
