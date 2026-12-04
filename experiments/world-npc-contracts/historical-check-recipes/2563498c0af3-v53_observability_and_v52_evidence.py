"""Source/evidence contracts for v53 versus real v52 Minecraft export.
Cannot prove future v53 outcomes, real player sharing, direction optimization or client FPS."""
from pathlib import Path
from zipfile import ZipFile
from collections import Counter
import json,hashlib
R=Path(__file__).resolve().parents[1]
s=(R/'src/main/java/com/simblocktower/a3/A3ThreeLaneShaftSuite.java').read_text()
raw=R/'D1-BASLINJE/EVIDENS/A3-v52-Q115-Q117-PRIMARY-EVIDENCE.zip'
assert hashlib.sha256(raw.read_bytes()).hexdigest()=='2e4f35a0c799caf56199d2bbb1dac365f5dafa8aa592e036add6f37292f87d62'
with ZipFile(raw) as z:
 assert z.testzip() is None
 a=[json.loads(l) for name in z.namelist() for l in z.read(name).splitlines() if l]
r=[x for x in a if x['event']=='result']
m=[x for x in a if x['event']=='stage_metrics']
c=[x for x in a if x['event']=='fixture_cleanup']
q=[x for x in a if x['event']=='suite_complete']
assert len(r)==len(m)==len(c)==3 and len(q)==1
assert q[0]['suite']=='A3_G2_EXIT_SLOT_EGRESS_AISLE_V52'
assert {x['test'].split('_')[0] for x in r}=={'Q115','Q116','Q117'}
assert all(x['status']=='PASS_REAL_DYNAMIC_QUEUE_DISPATCH' for x in r)
for field,target in [('boarded',22),('alighted',22),('real_block_steps',445),('queue_advance_body_verified',34),('npc_same_uuid_at_destination',22),('exit_exact_parking_verifications',22),('boarding_concurrent_route_ticks',150),('health_damage_events',0)]:
 assert sum(int(x[field]) for x in m)==target
assert all(x['restored']=='true' and x['conflicts']=='0' and x['unexpected_item_entities']=='0' for x in c)
assert 'observeOpposingFloorDemand();' in s
assert 'directional_bypass_implemented","false"' in s
assert 'opposing_direction_pending_ticks_diagnostic' in s
assert 'fleet_policy_scope' in s
assert 'npc_player_shared_carrier","NOT_IMPLEMENTED"' in s
assert 'v.move(MoverType.SELF,delta)' in s
assert 'int park=parkingBase+(r.riderCount-1-i)' in s
assert 'physicalExitAisleRoute' in s
assert 'if(!health())' in s
assert 'FAIL_UNEXPECTED_ITEM_ENTITY' in s
assert 'G2_final_approval","false"' in s
print('PASS',24,'real v52 evidence retained, observer-only scope and physical safety code paths; OFFLINE ONLY')
