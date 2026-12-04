#!/usr/bin/env python3
"""Strict V58 source/immutability/portable offline logic verification. No Minecraft claims."""
import hashlib,json,subprocess,tempfile,zipfile,shutil
from pathlib import Path
R=Path(__file__).resolve().parents[1]
pkg=R/'src/main/java/com/simblocktower/a3'
s=(pkg/'A3ThreeLaneShaftSuite.java').read_text()
suite='A3_G2_MULTISTOP_AND_WORLD_DAMAGE_V58'
assert all(suite in (R/f).read_text() for f in ['A3-EXPORT-POLICY.ini','src/main/java/com/simblocktower/a3/A3ThreeLaneShaftSuite.java','src/main/java/com/simblocktower/a3/A3ClientAutoShutdown.java'])
assert 'FIRST_RUN_CASE=135' in s and 'FIRST_REAL_MULTISTOP=135, LAST_REAL_MULTISTOP=138' in s
assert 'FIRST_WORLD_DAMAGE=139' in s and 'test>=FIRST_WORLD_DAMAGE&&test<=143' in s
for n in range(135,145):assert f'Q{n}_' in s, n
for n in range(135,139):assert f'case {n}' in s or f'{n},' in s
assert 'c.riders.stream().filter(t->t.boarded&&!t.exited).map(t->t.endFloor).distinct()' in s
assert 'multiStopSameWindowBoardAlight==1' in s
assert 'MULTISTOP_NO_THROUGH_RIDERS' in s
assert 'startControlledRoute(' in s and 'progressExitPassenger(' in s
assert 'fixedWallStepClear(c,ny,nz)' in s and 'fixedWallRouteClear(0,6)' in s
assert 'repairStationDoorWithLease(3,"INVALID_OWNER")' in s
assert 'repairStationDoorWithLease(3,"EXPLICIT_REPAIR_LEASE:STATION:3")' in s
assert 'return false; // doors, calls, corridors and structural walls are NOT indestructible' in s
world=(pkg/'WorldNpcProbe.java').read_text()
assert 'onLiftCabinPlayerBreak(BreakBlockEvent event)' in world and 'event.setCanceled(true)' in world and 'event.setNotifyClient(true)' in world and 'protectCabinBlockFromPlayer(event.getPos())' in world
assert 'A3DoorApproachGate.reached(' in s
raw=R/'D1-BASLINJE/EVIDENS/A3-v57-Q126-Q134-REAL-MINECRAFT-20261122-195857.zip'
with zipfile.ZipFile(raw) as z:
 assert z.testzip() is None
 rows=[json.loads(l) for n in z.namelist() if n.endswith('.jsonl') for l in z.read(n).splitlines() if l.strip()]
results=[a for a in rows if a.get('event')=='result'];stages=[a for a in rows if a.get('event')=='stage_metrics'];cleanup=[a for a in rows if a.get('event')=='fixture_cleanup']
assert len(results)==len(stages)==len(cleanup)==9
assert all(a['status']=='PASS_REAL_DYNAMIC_QUEUE_DISPATCH' for a in results)
assert all(a['restored']=='true' for a in cleanup)
assert sum(int(a['boarded']) for a in stages)==sum(int(a['alighted']) for a in stages)==64
assert sum(int(a['real_block_steps']) for a in stages)==906
assert len([a for a in rows if a.get('event')=='suite_complete'])==1
reg=json.loads((R/'D1-BASLINJE/BEVISREGISTER-RAW.json').read_text())
assert any(a['file']==raw.name and a['hash']==hashlib.sha256(raw.read_bytes()).hexdigest() for a in reg)
assert (R/'D1-BASLINJE/HUVUDKRAV.md').exists() and (R/'D1-BASLINJE/TEKNISK-DESIGN.md').exists()
print('PASS: source maps 10 new cases Q135-Q144 to V58 autoexport, owner-guard paths and body probes')
print('PASS: immutable V57 real Minecraft 9/9, 64/64 riders, 906 real cabin steps, 9 clean restarts')
if shutil.which('java') and shutil.which('javac'):
 with tempfile.TemporaryDirectory() as d:
  subprocess.run(['javac','-d',d,str(pkg/'A3DoorApproachGate.java'),str(R/'VERIFIERING/A3DoorApproachGateCheck.java'),str(pkg/'A3DispatchPolicyContracts.java')],check=True,capture_output=True)
  a=subprocess.run(['java','-cp',d,'com.simblocktower.a3.A3DoorApproachGateCheck'],check=True,capture_output=True,text=True)
  b=subprocess.run(['java','-cp',d,'com.simblocktower.a3.A3DispatchPolicyContracts'],check=True,capture_output=True,text=True)
  assert 'checks=10006' in a.stdout
  assert b.stdout.count('PASS_LOGICAL_MODEL_ONLY')==16 and b.stdout.count('PASS_LOGICAL_ONLY')==10
  print('PASS: 10,006 Java full-body gate checks, frozen 16 + 10 logical model checks (NOT Minecraft)')
else:print('SKIP: java/javac offline helper unavailable, not a Minecraft runtime assertion')
print('NOT RUN: Q135-Q144 actual NeoForge Minecraft runtime; player mining; player co-ride; 15-30 floor physical chaos')
