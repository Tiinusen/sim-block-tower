from pathlib import Path
import re, json, zipfile, hashlib, collections, subprocess, tempfile, shutil
root=Path(__file__).resolve().parents[1]
s=(root/'src/main/java/com/simblocktower/a3/A3ThreeLaneShaftSuite.java').read_text()
assert 'A3_G2_MULTIWAVE_PHYSICAL_RESEATING_V61' in s
assert 'EXPECTED_SUITE=A3_G2_MULTIWAVE_PHYSICAL_RESEATING_V61' in (root/'A3-EXPORT-POLICY.ini').read_text()
assert 'A3_G2_MULTIWAVE_PHYSICAL_RESEATING_V61' in (root/'src/main/java/com/simblocktower/a3/A3ClientAutoShutdown.java').read_text()
ids=[int(x) for x in re.search(r'RUN_CASE_IDS=\{([^}]+)\}',s).group(1).split(',')]
assert ids==[149,150,153,154,155,156],ids
assert len(ids)==len(set(ids))
assert s.count('mode(c,Mode.WAIT_BOARD,"MIDFLOOR_KEEP_RIDERS_PICKUP_COMPATIBLE")')==1
assert s.count('stageNextStopAlightersBeforePickup(c)')==1
assert 'if(multiStopFrontRebalancePending || c.mode!=Mode.WAIT_BOARD' in s
assert 'v.move(MoverType.SELF,delta)' in s
assert 'bodyWithinCabin(c,nextBody,v.getY())' in s
assert 'permittedCabinBodyOverlap(t,nextBody,e)' in s
assert 'multiStopFrontRebalanceVerified>=2' in s
assert 'multiStopSameWindowBoardAlight==expectedPickupStops()' in s
assert 'multiStopFrontRebalanceMoves>0' in s
assert 'actualMidCount==targetMid' in s and 'uniqueIdentity&&allDestinationBodies' in s
assert 'tickRealMultistopExit(c)' in s
assert 'finish("MULTISTOP_REBALANCE_FOREIGN_BODY_BLOCKED")' in s
assert 'finish("MULTISTOP_REBALANCE_EXCEEDS_PHYSICAL_CABIN")' in s
assert 'c.riders.add(t)' in s and 't.startFloor==floor&&t.carId<0' in s
assert 'private int expectedPickups(){return twoPhysicalPickupWaves()?4' in s
# manifest model anchored in source literals: must fit pre-reserved physical landing slots.
# This is pure test-data cardinality validation, not a claim of real runtime success.
cases=[]
for q in ids:
 down=q in [150,154,156]
 stops=[6,3,0] if down else [3,6,9]
 origin=9 if down else 0
 final=stops[-1]
 initial=[final,final,stops[1],stops[1],stops[0],stops[0]]
 riders=[(origin,d) for d in initial]
 if q in (149,150,155,156):riders.extend((stops[0],final) for _ in range(2))
 if q in (153,154,155,156):riders.extend((stops[1],final) for _ in range(2))
 assert len(riders)==(10 if q in (155,156) else 8), (q,riders)
 assert all(o!=d and d in stops and 0<=o<=9 for o,d in riders)
 assert collections.Counter(d for _,d in riders)[stops[0]]==2
 assert collections.Counter(d for _,d in riders)[stops[1]]==2
 assert collections.Counter(d for _,d in riders)[stops[2]] in (4,6)
 assert len({(o,d) for o,d in riders})==(5 if q in (155,156) else 4)
 assert max(collections.Counter(d for _,d in riders).values())<=6
 # max live occupancy: 6 initially, then 2 exit and 2 board (if wave)
 remaining=len(initial);highest=remaining;doors=0
 for st in stops[:-1]:
  remaining-=sum(d==st for o,d in riders if o==origin)
  atstop=[(o,d) for o,d in riders if o==st]
  remaining+=len(atstop)
  if atstop: doors+=1
  highest=max(highest,remaining)
 assert highest<=6,(q,highest)
 cases.append(dict(id='Q'+str(q),direction='down' if down else 'up',individual_riders=len(riders),floor_sequence=stops,midfloor_boarding_sessions=doors,peak_physical_cabin_occupancy=highest,passenger_destinations=dict(collections.Counter(d for o,d in riders))))
# actual v60 raw preserved
p=root/'D1-BASLINJE/EVIDENS/A3-v60-Q135-Q152-REAL-MINECRAFT-20261122-211428.zip'
assert p.exists() and hashlib.sha256(p.read_bytes()).hexdigest()=='5cc9e010aac025650882314dedc8a0a8ba708c24fd5acbac73acd0f9800b0f5d'
with zipfile.ZipFile(p) as z:
 assert z.testzip() is None
 allrows=[json.loads(line) for f in z.namelist() for line in z.read(f).decode().splitlines() if line.strip()]
 result=[r for r in allrows if r.get('event')=='result']; final=[r for r in allrows if r.get('event')=='suite_complete'];clean=[r for r in allrows if r.get('event')=='fixture_cleanup']
 assert len(result)==11 and len(clean)==11 and len(final)==1
 assert sum(r['status'].startswith('PASS') for r in result)==9
 assert collections.Counter(r['status'] for r in result if not r['status'].startswith('PASS'))=={'CONTROLLED_ROUTE_ENTITY_CONGESTION':2}
 assert all(r.get('restored')=='true' and r.get('unexpected_item_entities')=='0' for r in clean)
print('PASS six source-matched manifests',*cases,sep='\n')
print('PASS same ZIP expected suite autoexport, cabin front-rebalance full-body/fail-closed gates')
print('PASS v60 raw 9/11+2 FAIL preserved unchanged, 11/11 clean')
