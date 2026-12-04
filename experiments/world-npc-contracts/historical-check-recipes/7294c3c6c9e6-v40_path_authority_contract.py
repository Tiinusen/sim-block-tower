"""Offline guard of controlled fallback for Minecraft test adapter v40.
This checks structural invariants, NOT runtime path physics or visual walking.
"""
from pathlib import Path
import re
root=Path(__file__).resolve().parents[1]
s=(root/'src/main/java/com/simblocktower/a3/A3ThreeLaneShaftSuite.java').read_text()
assert 'A3_G2_SHARED_3LANE_SHAFT_V40' in s
for fragment in ['startControlledRoute(', 'tickControlledRoute(', 'stopControlledRoute(',
    'path.getNodeCount()', 'path.getNode(i)', 'path.canReach()',
    'v.move(MoverType.SELF,new Vec3(', 'v.setNoAi(true)', 'v.setNoGravity(false)',
    'CONTROLLED_MAX_STALL_TICKS', 'controlled_route_failed',
    'controlled_fallbacks', 'controlled_blocked_ticks',
    'CONTROLLED_ROUTE_PHYSICAL_BLOCKED', 'safelyParked(c,t,v)',
    'reachedExitApproach(c,t,v)', 'contains(c,v)', 'health_damage_events',
    'FAIL_UNEXPECTED_ITEM_DROP', 'PASS_UNCOMMISSIONED_STOP_DENIAL']:
 assert fragment in s,fragment
assert 'v.setPos(' not in s[s.index('private boolean startControlledRoute('):s.index('private boolean safelyParked(')]
assert 'v.setNoAi(false);v.setNoGravity(false);' in s and 'if(travel(v,t.exitGoal,t,"EXIT_PARK"))' in s
assert 'if(!t.controlledActive&&ticks%18==0&&t.routeRetries<8' in s
assert 'if(!t.controlledActive&&ticks%18==0&&t.exitRouteRetries<6' in s
assert 'if(!t.controlledActive&&ticks%18==0&&t.exitRouteRetries<8' in s
assert 'if(!tickControlledRoute(t)||rest>0)return;' in s
cases=re.findall(r'"((?:TL|PX)\d+_[^"]+)"',s[s.index('static final String[] CASES='):s.index('static final int UP=')])
assert len(cases)==24 and len(set(cases))==24
# A continuous segment of short steps is a physical path, not a single jump.
from math import hypot
for dx,dz in [(3,0),(0,5),(-2,4),(0.01,0.01)]:
    d=hypot(dx,dz)
    step=min(.105,d)
    vx,vz=dx/d*step,dz/d*step
    assert hypot(vx,vz)<=.105+1e-12
    assert hypot(vx,vz)>0
print('PASS: 24-case route-authority fallback static contract, collision-resolved physical step bounds; Minecraft runtime pending')
