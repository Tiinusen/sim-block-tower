"""Offline A3 v64 validation: static source contract + immutable v63 evidence.
This cannot compile NeoForge or demonstrate Minecraft runtime.
"""
import json, hashlib, re, zipfile
from pathlib import Path
BASE=Path(__file__).resolve().parents[1]
SRC=BASE/'src/main/java/com/simblocktower/a3/A3ThreeLaneShaftSuite.java'
ROOT=SRC.read_text()
raw=BASE/'D1-BASLINJE/EVIDENS/A3-v63-Q149-Q162-REAL-MINECRAFT-20261122-220710.zip'
EXPECTED='2b91ed501a56ba0cf3d103c950f7d3fb3aca06f41f3f220357b8d073db5f5233'
assert hashlib.sha256(raw.read_bytes()).hexdigest()==EXPECTED
outcomes=[]; cleans=[]; suites=[]
with zipfile.ZipFile(raw) as z:
 assert z.testzip() is None
 for member in z.namelist():
  if not member.endswith('.jsonl'):continue
  for line in z.read(member).decode('utf-8-sig').splitlines():
   row=json.loads(line)
   if row.get('event')=='result':outcomes.append(row)
   if row.get('event')=='fixture_cleanup':cleans.append(row)
   if row.get('event')=='suite_complete':suites.append(row)
assert len(outcomes)==12 and len(cleans)==12 and len(suites)==1
assert sum(str(x.get('status','')).startswith('PASS') for x in outcomes)==4
assert all(x.get('restored')=='true' and x.get('remaining_cells')=='0' and x.get('unexpected_item_entities')=='0' for x in cleans)
run_ids=list(map(int,re.search(r'RUN_CASE_IDS\s*=\s*\{([^}]+)\}',ROOT).group(1).replace(' ','').split(',')))
assert run_ids==[141,144,149,150,153,154,155,156,157,158,159,160,161,162,163,164,165,166]
assert len(set(run_ids))==len(run_ids)
assert all(re.search(r'"Q%s_' % x,ROOT) for x in run_ids)
for obsolete in ('stageNextStopAlightersBeforePickup','stageVisibleCabinRiders','multiStopFrontRebalance',
                 'A3CabinIngressGate','setCabinOverlapAllowed','physicalSeats','dualExitPhysicalYieldTicks'):
 assert obsolete not in ROOT, obsolete
assert not (BASE/'src/main/java/com/simblocktower/a3/A3CabinIngressGate.java').exists()
assert (BASE/'src/main/java/com/simblocktower/a3/A3SoftNpcCollisionPolicy.java').is_file()
assert 'maxVisibleCabinOccupancy>=8&&ownedSoftOverlapChecks>0' in ROOT
assert '!maySoftOverlapOwnedNpc(t,e)' in ROOT
assert 'profile.gameplayCapacity' in ROOT
client=(BASE/'src/main/java/com/simblocktower/a3/A3ClientAutoShutdown.java').read_text()
ini=(BASE/'A3-EXPORT-POLICY.ini').read_text()
assert 'A3_G2_SOFT_OWNED_NPC_V64' in ROOT and 'A3_G2_SOFT_OWNED_NPC_V64' in client and 'A3_G2_SOFT_OWNED_NPC_V64' in ini
assert (BASE/'00-START-A3-WINDOWS.bat').exists()
assert (BASE/'D1-BASLINJE/G2-V64-SOFT-NPC-KOLLISION-OCH-TEKNISK-SKULDSANERING.md').exists()
print('PASS v63 raw 4/12+8 FAIL, 12 restored, sha verified; v64 18 unique manifests')
print('PASS active legacy methods/classes/fields removed; hard capacity/ownership markers present')
print('NOT_RUN v64 Minecraft/NeoForge compilation and physical safety: requires user Windows run')
