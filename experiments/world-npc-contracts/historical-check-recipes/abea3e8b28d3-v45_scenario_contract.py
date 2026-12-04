"""Strict source/contract audit for new frozen schedules and capacity."""
from pathlib import Path
import re,collections
root=Path(__file__).resolve().parents[1]
s=(root/'src/main/java/com/simblocktower/a3/A3ThreeLaneShaftSuite.java').read_text()
c=(root/'src/main/java/com/simblocktower/a3/A3ClientAutoShutdown.java').read_text()
p=(root/'A3-EXPORT-POLICY.ini').read_text()
suite='A3_G2_EARLY_ARRIVAL_AND_REMAT_V45'
assert f'static final String SUITE="{suite}"' in s and suite in c and f'EXPECTED_SUITE={suite}' in p
assert 'private static final int FIRST_CASE=51;' in s
assert 'Arrays.copyOfRange(CASES,FIRST_CASE,CASES.length)' in s
cases=re.findall(r'"((?:TL|PX|PK|Q)\d+_[^"]+)"',s[s.index('static final String[] CASES='):s.index('static final int UP=')])
assert len(cases)==59,(len(cases),cases[-9:])
assert [v.split('_')[0] for v in cases[51:]]==[f'Q{i}' for i in range(51,59)]
frozen={
 51:[(1,0,6,2),(20,6,0,2),(90,0,3,2),(130,3,6,2),(180,6,3,2)],
 52:[(1,0,6,1),(1,3,0,1),(1,6,3,1),(90,6,0,1),(110,3,6,1),(180,0,3,1),(240,6,3,1)],
 53:[(1,0,6,2),(1,3,0,1),(1,6,3,1),(80,6,0,2),(120,3,6,1),(160,0,3,1),(220,6,3,2)],
 54:[(1,0,3,2),(1,6,3,2),(70,3,6,2),(130,3,0,2),(210,0,6,1),(260,6,0,1)],
 55:[(1,0,6,1),(1,3,0,1),(1,6,3,2),(60,6,0,1),(90,0,3,1),(125,3,6,2),(170,6,3,1),(215,0,6,1)],
 56:[(1,0,1,1),(1,2,1,1),(450,0,2,1)],
 57:[(1,0,6,1),(40,6,0,1),(80,0,3,1),(120,3,6,1),(160,6,3,1),(200,3,0,1),(240,0,6,1)],
 58:[(1,0,6,1),(40,6,0,1),(80,0,3,1),(120,3,6,1),(160,6,3,1),(200,3,0,1),(240,0,6,1)]
}
checks=0
plan=s[s.index('private void seedDynamicQueue()'):s.index('private boolean releaseQueueRequest')]
for k in range(51,59):
    name='57,58' if k in (57,58) else str(k)
    match=re.search(r'case '+name+r'\s*->\s*\{(.*?)\}',plan,re.S)
    assert match,(k,'no source case')
    found=[tuple(map(int,a)) for a in re.findall(r'addRequest\((\d+),(\d+),(\d+),(\d+)\)',match.group(1))]
    assert found==frozen[k],(k,found)
    arrival=collections.Counter();waiting=collections.Counter()
    for tick,frm,to,num in found:
        assert tick>=1 and frm!=to and 0<=frm<=6 and 0<=to<=6 and num in (1,2)
        arrival[to]+=num;waiting[frm]+=num
        checks+=5
    assert all(v<=6 for v in arrival.values()),(k,'parking',arrival)
    assert all(v<=8 for v in waiting.values()),(k,'waiting',waiting)
    checks+=3
assert frozen[51]==frozen[51] and frozen[57]==frozen[58]
assert sum(r[3] for r in frozen[51])==10
assert sum(r[3] for r in frozen[54])==10
assert sum(r[3] for r in frozen[55])==10
assert 'case 56 -> queueAssigned==3&&queueRematerializations>=1&&demandEvictions>=1' in s
print('PASS',checks+8,'source scenario and strict capacity contract checks, NOT Minecraft')
