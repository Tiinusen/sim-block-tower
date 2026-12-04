"""Pure source contract, NOT Minecraft/NeoForge runtime."""
from pathlib import Path
import re,collections
R=Path(__file__).resolve().parents[1]
s=(R/'src/main/java/com/simblocktower/a3/A3ThreeLaneShaftSuite.java').read_text()
S='A3_G2_VISIBLE_CO_RIDERS_V49'
assert S in s and S in (R/'src/main/java/com/simblocktower/a3/A3ClientAutoShutdown.java').read_text()
assert f'EXPECTED_SUITE={S}' in (R/'A3-EXPORT-POLICY.ini').read_text()
assert 'private static final int FIRST_CASE=85;' in s
assert 'private boolean retainVisibleNpcAfterEntry' in s
assert 'private boolean verifyVisibleNpcAtDestination' in s
assert 'private static final class A3LiftVillager extends Villager' in s
assert 'v.discard();t.entity=null' not in s
assert 'visibleCabinStepChecks++' in s
assert 'v.move(MoverType.SELF,new Vec3(0,dy,dz));' in s
assert 'sourceEntityUuid.equals(v.getUUID())' in s
assert 'v.getZ()-t.exitGoal.getZ()-.5)<.30' in s
assert 'r.riderCount>profile.gameplayCapacity' in s
plan=s[s.index('private void seedDynamicQueue()'):s.index('private boolean releaseQueueRequest(')]
frozen={
85:[(1,0,3,2),(1,6,3,2),(70,3,6,2),(130,3,0,2),(210,0,6,1),(260,6,0,1)],
86:[(1,0,3,2),(1,6,3,2),(110,3,0,2),(170,3,6,2),(270,0,6,1),(320,6,0,1)],
87:[(1,0,6,2),(20,6,0,2),(90,0,3,2),(130,3,6,2),(180,6,3,2)],
88:[(1,0,6,1),(1,3,0,1),(1,6,3,2),(60,6,0,1),(90,0,3,1),(125,3,6,2),(170,6,3,1),(215,0,6,1)],
89:[(1,0,3,2),(1,0,6,2),(1,0,3,2),(1,0,6,2)],
90:[(1,0,3,2),(45,0,6,2),(90,0,3,2),(135,0,6,2)],
91:[(1,3,0,2),(1,3,6,2),(75,3,0,2),(150,0,6,2)],
92:[(1,0,6,1),(1,3,0,1),(1,6,3,1),(90,6,0,1),(110,3,6,1),(180,0,3,1),(240,6,3,1)],
93:[(1,0,6,1),(40,6,0,1),(80,0,3,1),(120,3,6,1),(160,6,3,1),(200,3,0,1),(240,0,6,1)],
94:[(1,0,6,1),(40,6,0,1),(80,0,3,1),(120,3,6,1),(160,6,3,1),(200,3,0,1),(240,0,6,1)],
95:[(1,0,6,6)],96:[(1,0,3,4),(1,6,3,2)]}
count=0
for number,series in frozen.items():
    case='84,91' if number==91 else '93,94' if number in (93,94) else str(number)
    m=re.search(r'case '+case+r'\s*->\s*(\{.*?\}|addRequest\(.*?\);)',plan,re.S)
    assert m, number
    got=[tuple(map(int,t)) for t in re.findall(r'addRequest\((\d+),(\d+),(\d+),(\d+)\)',m.group(1))]
    assert got==series,(number,got,series)
    wc=collections.Counter();pc=collections.Counter()
    for tick,origin,dest,riders in got:
        assert tick>=1 and origin!=dest and 0<=origin<=6 and 0<=dest<=6 and riders<=21
        wc[origin]+=riders;pc[dest]+=riders;count+=4
    assert max(wc.values())<=8 and max(pc.values())<=6
assert frozen[93]==frozen[94]
print('PASS',count+28,'frozen schedules, rider-body identity and capacity assertions; NOT Minecraft')
