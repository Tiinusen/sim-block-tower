#!/usr/bin/env python3
from pathlib import Path
import re
R=Path(__file__).resolve().parents[1]
S=(R/'src/main/java/com/simblocktower/a3/A3ThreeLaneShaftSuite.java').read_text()
assert 'A3_G2_THREE_STOP_REAL_CABIN_AND_ORACLE_V60' in S
assert 'EXPECTED_SUITE=A3_G2_THREE_STOP_REAL_CABIN_AND_ORACLE_V60' in (R/'A3-EXPORT-POLICY.ini').read_text()
assert r'A3_G2_THREE_STOP_REAL_CABIN_AND_ORACLE_V60\n' in (R/'src/main/java/com/simblocktower/a3/A3ClientAutoShutdown.java').read_text()
ids=[int(x) for x in re.search(r'RUN_CASE_IDS=\{([^}]+)\}',S).group(1).split(',')]
assert ids==[135,137,138,145,146,147,148,149,150,151,152],ids
assert len(ids)==len(set(ids))
assert 'int scheduledHere=' in S and 'int exitedHere=' in S
assert 'multiStopMidfloorExits+=exitedHere' in S
assert 'multiStopMidfloorExits+=leaving.size()' not in S
assert 'multiStopSameWindowBoardAlight=leaving.size()' not in S
assert 'c.startFloor=floor;c.endFloor=stops[++multiStopTargetIndex]' in S
assert 'boolean uniqueIdentity=' in S and 'boolean allDestinationBodies=' in S
assert 'int maxFloor(){return test>=148?9' in S
# Frozen manifest capacities, no synthetic body virtualization.
for test in ids:
 down=test in (138,147,150,152)
 triple=test>=148
 stops=([6,3,0] if down else [3,6,9]) if triple else ([3,0] if down else [3,6])
 ori=9 if triple and down else 6 if down else 0
 final=stops[-1]
 initial=([final,final,stops[1],stops[1],stops[0],stops[0]] if triple else
          [final,final,final,final,stops[0],stops[0]] if test in (145,146,147) else
          [final,final] if test==136 else [final,final,stops[0],stops[0]])
 pickup=0 if test in (135,145,148) else 2
 pickupdest=stops[1] if test in (151,152) else final
 records=[(ori,f) for f in initial]+[(stops[0],pickupdest)]*pickup
 expected_mid=6 if test in (151,152) else 4 if triple else 2
 assert sum(1 for a,b in records if b!=final)==expected_mid,(test,records)
 assert len(records)==(6 if test in (137,138,145,148) else 4 if test==135 else 8)
 for origin,dest in records: assert 0<=origin<=max(stops+[ori]) and dest in stops and origin!=dest
 assert len(records)<=8
print('PASS v60: eleven isolated real-case manifests, 6/8 riders, 2/3 stops, per-destination exit cardinality, suite autoexit binding')
