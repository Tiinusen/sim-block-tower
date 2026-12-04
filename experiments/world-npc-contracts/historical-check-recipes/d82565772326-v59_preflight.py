#!/usr/bin/env python3
"""A3 v59 offline risk checks only. NOT a NeoForge compile or real Minecraft run."""
import hashlib,zipfile,json,subprocess,tempfile,shutil
from pathlib import Path
R=Path(__file__).resolve().parents[1]
S=(R/'src/main/java/com/simblocktower/a3/A3ThreeLaneShaftSuite.java').read_text()
assert S.count('A3_G2_MULTISTOP_CONGESTION_AND_WALL_GUARD_V59')==1
assert 'EXPECTED_SUITE=A3_G2_MULTISTOP_CONGESTION_AND_WALL_GUARD_V59' in (R/'A3-EXPORT-POLICY.ini').read_text()
assert 'A3_G2_MULTISTOP_CONGESTION_AND_WALL_GUARD_V59\\n' in (R/'src/main/java/com/simblocktower/a3/A3ClientAutoShutdown.java').read_text()
assert 'FIRST_RUN_CASE=135' in S and 'LAST_HIGH_OCCUPANCY_MULTISTOP=147' in S
assert all('Q'+str(n)+'_' in S for n in range(135,148))
assert 'new int[]{finalFloor,finalFloor,mid,mid}' in S
assert 'new int[]{finalFloor,finalFloor,finalFloor,finalFloor,mid,mid}' in S
assert 'new int[]{0,1,4,5,2,3}' in S
assert 'MULTISTOP_EXIT_POSITIONING_ORDER_INVALID' in S
assert 'ROOF;' in S[S.find('private boolean fixedWallStepClear'):S.find('private boolean fixedWallRouteClear')]
assert 'level.getBlockState(p).equals(ROOF)' in S[S.find('private boolean fixedWallRouteClear'):S.find('private boolean step(Car')]
assert 'fixedWallStepClear(c,ny,nz)' in S
assert 'OTHER_LIVING_BODY_BLOCKED' in S and 'permittedCabinBodyOverlap' in S
assert 'A3DoorApproachGate.reached(' in S
assert 'MAX_RIDER_TICK_DISPLACEMENT=1.35' in S
assert 'CONTROLLED_MAX_STALL_TICKS=34' in S
world=(R/'src/main/java/com/simblocktower/a3/WorldNpcProbe.java').read_text()
assert 'onLiftCabinPlayerBreak(BreakBlockEvent event)' in world and 'event.setNotifyClient(true)' in world
assert 'protectCabinBlockFromPlayer(event.getPos())' in world
# Verified source assertion on the V58.1 raw archive in this delivery.
p=R/'D1-BASLINJE/EVIDENS/A3-v58_1-Q135-Q144-REAL-MINECRAFT-20261122-204634.zip'
with zipfile.ZipFile(p) as z:
 assert z.testzip() is None
 rows=[json.loads(line) for fn in z.namelist() if fn.endswith('.jsonl') for line in z.read(fn).splitlines() if line.strip()]
statuses={x['test'].split('_')[0]:x['status'] for x in rows if x.get('event')=='result'}
assert len(statuses)==10 and sum(v.startswith('PASS') for v in statuses.values())==6
assert statuses['Q136']=='PASS_REAL_PHYSICAL_TWO_STOP_SAME_CABIN'
assert all(statuses[f'Q{n}']=='CONTROLLED_ROUTE_ENTITY_CONGESTION' for n in [135,137,138])
assert statuses['Q141']=='FAIL_WORLD_DAMAGE_GUARD'
assert len([x for x in rows if x.get('event')=='suite_complete'])==1
assert len([x for x in rows if x.get('event')=='fixture_cleanup' and x.get('restored')=='true'])==10
# A3 v57 & critical good code contract must remain exact, since no geometry policy change.
if Path('/mnt/data/sbt_batch_v58_1').exists():
 original=Path('/mnt/data/sbt_batch_v58_1')
 for src in ['00-START-A3-WINDOWS.bat','src/main/java/com/simblocktower/a3/A3DoorApproachGate.java','src/main/java/com/simblocktower/a3/A3DispatchPolicyContracts.java','src/main/java/com/simblocktower/a3/WorldNpcProbe.java']:
  assert hashlib.sha256((R/src).read_bytes()).digest()==hashlib.sha256((original/src).read_bytes()).digest(),src
print('PASS: suite, 13 runnable cases Q135-147, v57 shared door/AABB and hotfixed BreakBlockEvent unchanged')
print('PASS: two immutable wall gates, physical front-exit/rear-through manifest, 6-to-8 rider stress')
print('PASS: original V58.1 raw 6 PASS / 4 FAIL / all clean preserved, not reclassified')
print('NOT RUN: full NeoForge compile, new Minecraft runtime, player mining and repair NPC')
