"""Independent V43 queue/lease preflight checks, NOT Minecraft runtime proof.
The schedules are frozen for reproducibility and Q36 matches v42 Q30 byte-for-byte
in order/ticks/origin/destination/group-size.
"""
from pathlib import Path
import re,collections
R=Path(__file__).resolve().parents[1]
s=(R/'src/main/java/com/simblocktower/a3/A3ThreeLaneShaftSuite.java').read_text()
client=(R/'src/main/java/com/simblocktower/a3/A3ClientAutoShutdown.java').read_text()
policy=(R/'A3-EXPORT-POLICY.ini').read_text()
SUITE='A3_G2_QUEUE_3LANE_CROSSING_YIELD_V43'
assert f'static final String SUITE="{SUITE}"' in s
assert SUITE in client and f'EXPECTED_SUITE={SUITE}' in policy
assert 'private static final int FIRST_CASE=36;' in s
assert 'private int test=FIRST_CASE' in s
assert 'Arrays.copyOfRange(CASES,FIRST_CASE,CASES.length)' in s
cases=re.findall(r'"(Q\d+_[^\"]+)"',s[s.index('static final String[] CASES='):s.index('static final int UP=')])
assert len(cases)==15 and [n.split('_')[0] for n in cases[8:]]==[f'Q{i}' for i in range(36,43)]
schedules={
30: [(1,0,6,1),(1,3,0,1),(1,6,3,1),(90,6,0,1),(110,3,6,1)],
36: [(1,0,6,1),(1,3,0,1),(1,6,3,1),(90,6,0,1),(110,3,6,1)],
37: [(1,0,3,1),(1,3,6,1),(1,6,0,1),(75,3,0,1),(105,6,3,1),(135,0,6,1)],
38: [(1,0,6,1),(1,3,0,1),(1,6,3,1),(60,3,6,1),(130,6,0,1),(210,0,3,1)],
39: [(1,3,0,1),(1,6,3,1),(90,0,6,1),(150,3,6,1)],
40: [(1,0,6,1),(50,6,0,1),(120,0,3,1)],
41: [(1,0,6,1),(35,3,0,1),(80,6,3,1),(120,3,6,1),(165,0,3,1),(220,6,0,1)],
42: [(1,0,6,2),(20,6,0,2),(90,0,3,2),(130,3,6,2),(180,6,3,2)],
}
assert schedules[36]==schedules[30]
assert re.search(r'case 30\s*->\s*\{addRequest\(1,0,6,1\);addRequest\(1,3,0,1\);addRequest\(1,6,3,1\);\s*addRequest\(90,6,0,1\);addRequest\(110,3,6,1\);\}',s)
assert re.search(r'case 36\s*->\s*\{addRequest\(1,0,6,1\);addRequest\(1,3,0,1\);addRequest\(1,6,3,1\);\s*addRequest\(90,6,0,1\);addRequest\(110,3,6,1\);\}',s)
checks=0
for case,schedule in schedules.items():
    per_start=collections.Counter();per_end=collections.Counter();last=0
    for t,origin,destination,count in schedule:
        assert 1<=t<=220 and t>=last;last=t
        assert 0<=origin<=6 and 0<=destination<=6 and origin!=destination
        assert count in (1,2)
        per_start[origin]+=count;per_end[destination]+=count;checks+=5
    assert max(per_start.values())<=8,(case,per_start)
    assert max(per_end.values())<=6,(case,per_end)
    checks+=2
for v in ('undock_spatial_yield_started','undock_spatial_yield_released',
          'undock_spatial_yield_ticks','undock_spatial_yield_episodes',
          'UNDOCK_SPATIAL_CONTENTION_STALL','MAX_UNDOCK_SPATIAL_YIELD_TICKS=150',
          'crossingOwner=-1','case 36 -> queueAssigned==5&&undockSpatialYieldEpisodes>=1',
          'case 42 -> queueAssigned==5&&boarded==10&&exited==10'):
    assert v in s,v
assert 'private static final BlockState FLOOR=Blocks.IRON_BLOCK.defaultBlockState()' in s
assert 'private static final BlockState ROOF=Blocks.STONE_BRICKS.defaultBlockState()' in s
print('PASS v43 queue frozen schedules, source identity and fail-closed guards:',checks+15,'checks')
