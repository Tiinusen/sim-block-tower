#!/usr/bin/env python3
"""V57 source consistency + independent Java21 geometry and frozen model."""
import subprocess,tempfile,shutil,json,zipfile,hashlib
from pathlib import Path
R=Path(__file__).resolve().parents[1]
path=R/'src/main/java/com/simblocktower/a3/A3ThreeLaneShaftSuite.java'
s=path.read_text()
name='A3_G2_DUAL_DOOR_APPROACH_GATE_V57'
assert name in s and name in (R/'A3-EXPORT-POLICY.ini').read_text() and name in (R/'src/main/java/com/simblocktower/a3/A3ClientAutoShutdown.java').read_text()
assert 'FIRST_CASE=126' in s and 'FIRST_DUAL_LANE=126' in s
for n in range(126,135): assert ('Q%d_'%n) in s
for n in (132,133,134): assert ('case %d ->'%n) in s
assert 'A3DoorApproachGate.reached(' in s
assert 'finalDoorApproachGoal?.095:.27' in s
assert 'v57ApproachBodyVerified==boarded' in s and 'v57BoardLaneRefusals==0' in s
assert 'historical_logical_stress_not_rerun' in s
assert 'real_physical_multistop' in s
raw=R/'D1-BASLINJE/EVIDENS/A3-v56-Q126-Q131-REAL-MINECRAFT-20261122-194502.zip'
with zipfile.ZipFile(raw) as z:
 assert z.testzip() is None
 rows=[json.loads(b) for n in z.namelist() if n.endswith('.jsonl') for b in z.read(n).splitlines() if b.strip()]
results=[x for x in rows if x.get('event')=='result']
assert len(results)==6 and sum(x['status'].startswith('PASS') for x in results)==1
assert sum(x['status']=='BOARD_ROUTE_UNAVAILABLE_75_TICKS' for x in results)==5
assert len([x for x in rows if x.get('event')=='suite_complete'])==1
assert len([x for x in rows if x.get('event')=='fixture_cleanup' and x.get('restored')=='true'])==6
logical=[x for x in rows if x.get('event')=='logical_multifloor_stress_result']
assert len(logical)==10 and all(x['status']=='PASS_LOGICAL_ONLY' for x in logical)
register=json.loads((R/'D1-BASLINJE/BEVISREGISTER-RAW.json').read_text())
assert any(x['file']==raw.name and x['hash']==hashlib.sha256(raw.read_bytes()).hexdigest() for x in register)
print('PASS: v56 1/6 physical, 5/6 real FAIL preserved, 10/10 LOGICAL only; sha256 register')
if shutil.which('javac') and shutil.which('java'):
 with tempfile.TemporaryDirectory() as d:
  pkg=R/'src/main/java/com/simblocktower/a3'
  subprocess.run(['javac','-d',d,str(pkg/'A3DoorApproachGate.java'),str(R/'VERIFIERING/A3DoorApproachGateCheck.java'),str(pkg/'A3DispatchPolicyContracts.java')],check=True)
  for main in ['A3DoorApproachGateCheck','A3DispatchPolicyContracts']:
   proc=subprocess.run(['java','-cp',d,'com.simblocktower.a3.'+main],capture_output=True,text=True,check=True)
   if main=='A3DispatchPolicyContracts':
    assert proc.stdout.count('PASS_LOGICAL_MODEL_ONLY')==16
    assert proc.stdout.count('PASS_LOGICAL_ONLY')==10
    print('PASS: independent frozen 16 policy + 10 large pure-model runs locally (NOT Minecraft)')
   else:
    assert 'checks=10006' in proc.stdout
    print('PASS: 10,006 pure Java full-body door approach geometry gates')
else: print('JAVAC NOT AVAILABLE: helper/model logic not compiled')
print('PASS: V57 Q126–Q134 source identifiers, run/autoshutdown/export consistency, gates')
print('NOT VERIFIED: JDK25/NeoForge build; actual Minecraft physical V57; multi-stop loaded/unloaded')
