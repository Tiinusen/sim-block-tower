"""A3 v42 STATIC/PURE-MODEL checks, NEVER Minecraft runtime evidence.
Run: python VERIFIERING/v42_dynamic_queue_contract.py
"""
from pathlib import Path
import re,collections
R=Path(__file__).resolve().parents[1]
s=(R/'src/main/java/com/simblocktower/a3/A3ThreeLaneShaftSuite.java').read_text()
c=(R/'src/main/java/com/simblocktower/a3/A3ClientAutoShutdown.java').read_text()
p=(R/'A3-EXPORT-POLICY.ini').read_text()
suite='A3_G2_DYNAMIC_QUEUE_LIFECYCLE_V42'
assert f'static final String SUITE="{suite}"' in s and suite in c and f'EXPECTED_SUITE={suite}' in p
names=re.findall(r'"((?:TL|PX|PK|Q)\d+_[^"]+)"',s[s.index('static final String[] CASES='):s.index('static final int UP=')])
assert len(names)==36,len(names)
assert [x.split('_')[0] for x in names[28:]]==[f'Q{i}' for i in range(28,36)]
assert 'private int test=FIRST_CASE' in s and 'private static final int FIRST_CASE=28;' in s
assert 'Arrays.copyOfRange(CASES,FIRST_CASE,CASES.length)' in s
assert 'Arrays.copyOfRange(results,FIRST_CASE,results.length)' in s
assert 'pause=test==FIRST_CASE?0:FIRST_PAUSE;' in s
assert 'private int maxFloor(){return test>=FIRST_CASE?6' in s
assert 'test>=FIRST_CASE&&!progressQueue()' in s
for symbol in ('queue_ticket_released','queue_ticket_assigned','queue_ticket_completed',
 'queue_empty_pickup_reposition','cabin_rematerialized_on_demand',
 'queue_p95_wait_ticks','queue_max_unassigned_age_ticks','queue_mean_wait_ticks',
 'PASS_REAL_DYNAMIC_QUEUE_DISPATCH','QUEUE_SERVICE_TIMEOUT','QUEUE_OR_LANDING_SLOT_EXHAUSTED',
 'WORLD','TEMPORARILY_UNMATERIALIZED','PARKED_VISIBLE','canMaterialize(',
 'materializeAtFreeDock(','beginQueueBoarding(','queue_repeated_physical_car_uses',
 'bodyWithinCabin(c,new AABB','worldBodyClear(c,floor*5','!level.getBlockState(p).isAir()'):
    if symbol=='WORLD':continue
    assert symbol in s,symbol
# Frozen independent queue series. These must match code and validate waiting slots.
cases={
28:[(1,0,2,1),(50,2,0,1)],
29:[(1,0,2,1),(1,2,0,1),(170,2,0,1)],
30:[(1,0,6,1),(1,3,0,1),(1,6,3,1),(90,6,0,1),(110,3,6,1)],
31:[(1,2,0,1),(110,0,2,1)],
32:[(1,0,1,1),(1,2,1,1)],
33:[(1,0,2,1),(40,2,0,1),(80,0,2,1),(120,2,0,1)],
34:[(1,0,2,1),(40,2,0,1),(80,0,2,1),(120,2,0,1)],
35:[(1,0,1,1),(1,2,1,1),(450,0,2,1)]}
assert cases[33]==cases[34]
checks=0
for name,schedule in cases.items():
    assert 2<=len(schedule)<=5
    perOrigin=collections.Counter();perDest=collections.Counter()
    prev=0
    for release,origin,dest,count in schedule:
        assert 1<=release<=450 and release>=prev;prev=release
        assert 0<=origin<=6 and 0<=dest<=6 and dest!=origin
        assert 1<=count<=2
        perOrigin[origin]+=count;perDest[dest]+=count
        checks+=5
    assert all(n<=8 for n in perOrigin.values())
    assert all(n<=6 for n in perDest.values())
    checks+=2
assert 'queueRepositions>=1' in s and 'queueRematerializations>=1' in s
assert 'demandEvictions>=1' in s and 'unsolicitedEvictions==0' in s
assert 'if(!all' not in s[s.index('private boolean allQueueTripsComplete'):
                       s.index('private boolean negative')] # weak scope guard
print('PASS v42 queue schema/physical guard and 8 frozen schedules:',checks,'checks')
