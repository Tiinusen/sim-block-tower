from pathlib import Path
import collections,hashlib,json,re,zipfile,subprocess,tempfile
root=Path(__file__).resolve().parents[1]
source=(root/'src/main/java/com/simblocktower/a3/A3ThreeLaneShaftSuite.java').read_text()
client=(root/'src/main/java/com/simblocktower/a3/A3ClientAutoShutdown.java').read_text()
policy=(root/'A3-EXPORT-POLICY.ini').read_text()
suite='A3_G2_INGRESS_AISLE_V63'
assert all(suite in x for x in [source,client,policy])
ids=[int(x) for x in re.search(r'RUN_CASE_IDS=\{([^}]+)\}',source).group(1).split(',')]
assert ids==[149,150,153,154,155,156,157,158,159,160,161,162],ids
assert 'if(newPassengers>0){' in source and 'multiStopFrontRebalancePending=true' in source
assert source.count('stageNextStopAlightersBeforePickup(c)')==1
assert source.count('if(multiStopFrontRebalancePending || c.mode!=Mode.WAIT_BOARD')==1
assert 'A3CabinIngressGate.realBodyBehindPlane(v.getBoundingBox().maxZ,frontStripBlockZ)' in source
assert '!A3CabinIngressGate.realBodyBehindPlane(v.getBoundingBox().maxZ,frontStripBlockZ)' in source
assert source.count('no_new_boarder_released_before_certificate')==1
assert source.count('commitFullBodyCabinEntry(c,t,v,"CABIN_CONTROLLER_BODY_CHECK")')==2
assert 'if(commitFullBodyCabinEntry(owner,t,v,"CONTROLLED_ROUTE_FULL_BODY"))return true;' in source
for phrase in ['!contains(c,v)','!doorMatch(c.startFloor,true)','!bodyWithinCabin(c,nextBody,v.getY())',
               'permittedCabinBodyOverlap(t,nextBody,e)','v.move(MoverType.SELF,delta)',
               'MULTISTOP_INGRESS_FINAL_AABB_OR_UUID_UNVERIFIED',
               'MULTISTOP_INGRESS_FOREIGN_BODY_BLOCKED','expectedSharedAlightBoardStops()']:
 assert phrase in source,phrase
# The world run is NOT equivalent to a local test. Frozen manifest model only.
manifest=[]
for q in ids:
 down=q in (150,154,156,158,160,162)
 stops=[6,3,0] if down else [3,6,9]
 origin=9 if down else 0
 final=stops[-1]
 if q>=159:
  initial=[final]*4+[stops[0]]*2
 else:
  initial=[final]*2+[stops[1]]*2+[stops[0]]*2
 riders=[(origin,d) for d in initial]
 early=q in (149,150,155,156,157,158,159,160)
 late=q in (153,154,155,156,157,158,159,160,161,162)
 if early:riders.extend([(stops[0],stops[1] if q in (157,158,159,160) else final)]*2)
 if late:riders.extend([(stops[1],final)]*2)
 want=10 if q in (155,156,157,158,159,160) else 8
 assert len(riders)==want,(q,len(riders),want)
 assert all(d!=o for o,d in riders)
 # Explicit entrance/exit counters at EVERY station, not just last stop.
 active=set(range(6));peak=len(active)
 expectedAlightBoard=0
 stageSessions=0
 stopObservations=[]
 for st in stops[:-1]:
  exiting={i for i in active if riders[i][1]==st}
  active.difference_update(exiting)
  boarding={i for i,(o,_) in enumerate(riders) if o==st}
  if boarding:stageSessions+=1
  if boarding and exiting:expectedAlightBoard+=1
  active.update(boarding)
  peak=max(peak,len(active))
  stopObservations.append({'floor':st,'alight':len(exiting),'pickup':len(boarding),'onboard_after':len(active)})
 assert active and all(riders[i][1]==final for i in active)
 assert peak<=6,(q,peak)
 assert max(collections.Counter(d for _,d in riders).values())<=6,(q,collections.Counter(d for _,d in riders))
 assert expectedAlightBoard==(0 if q in (161,162) else 2 if q in (155,156,157,158,159,160) else 1),q
 assert stageSessions==(2 if q in (155,156,157,158,159,160) else 1)
 assert [x['alight'] for x in stopObservations]==([2,4] if q in (157,158) else [2,2] if q in (149,150,153,154,155,156,159,160) else [2,0]),(q,stopObservations)
 manifest.append({'scenario':f'Q{q}','dir':'DOWN' if down else 'UP','stops':stops,'riders':want,'max_body_occupancy':peak,'intermediate':stopObservations,'combined_alight_board_windows':expectedAlightBoard})
# Cross-check the actual delivered user-run export, unchanged bytes.
raw=root/'D1-BASLINJE/EVIDENS/A3-v62-Q149-Q158-REAL-MINECRAFT-20261122-214626.zip'
assert raw.exists()
with zipfile.ZipFile(raw) as z:
 assert z.testzip() is None
 rows=[json.loads(line) for name in z.namelist() for line in z.read(name).decode().splitlines() if line.strip()]
 results=[x for x in rows if x['event']=='result']
 cleanup=[x for x in rows if x['event']=='fixture_cleanup']
 suite_complete=[x for x in rows if x['event']=='suite_complete']
 assert len(results)==8 and len(cleanup)==8 and len(suite_complete)==1,(len(results),len(cleanup),len(suite_complete))
 assert {int(x['test'][1:].split('_')[0]) for x in results if x['status'].startswith('PASS')}=={153,154}
 assert collections.Counter(x['status'] for x in results if not x['status'].startswith('PASS'))=={'CONTROLLED_ROUTE_ENTITY_CONGESTION':6}
 assert all(x['restored']=='true' and x['unexpected_item_entities']=='0' for x in cleanup)
 fails=[x for x in rows if x['event']=='controlled_route_failed']
 assert len(fails)==6
 assert all(x['ticket']=='6' and x['reason']=='OTHER_LIVING_BODY_BLOCKED' and x['blocker_ticket_and_state']=='2/IN_TRIP' for x in fails)
 metric=[x for x in rows if x['event']=='stage_metrics']
 assert len(metric)==8 and all(x['health_damage_events']=='0' and x['rider_motion_envelope_violations']=='0' for x in metric)
 # All six fail at the real same-world 2-D body gap in the aisle.
 assert all(x['pose'].endswith(',30.126') or x['pose'].endswith(',30.125') for x in fails),[x['pose'] for x in fails]
 assert all(abs(float(x['blocker_pose'].split(',')[-1])-29.459)<.02 for x in fails)
 print('PASS v62 raw integrity: 8 results, 2 PASS, 6 real body-congestion FAIL, 8/8 clean, 0 damage')
 print('PASS v62 root cause: six #6 entrants blocked at Z30.126 by through rider #2 at Z29.459')
 print('Raw v62 SHA256:',hashlib.sha256(raw.read_bytes()).hexdigest())
print('PASS v63 new manifests:',len(manifest),'physical cases,',sum(x['riders'] for x in manifest),'planned real rider journeys; max concurrent bodies 6')
for m in manifest:print(json.dumps(m,ensure_ascii=False))
print('PASS v63 source gates: rear clearance before admit, world+AABB+UUID/cabin safety unchanged')
print('Minecraft physical runtime: NOT_RUN. NeoForge JDK25 compiler: NOT_RUN.')
(root/'VERIFIERING/v63-manifest-safety-scope.json').write_text(json.dumps({'suite':suite,'cases':manifest,'result':'OFFLINE_MANIFEST_ONLY','minecraft':'NOT_RUN'},indent=2,ensure_ascii=False)+'\n')
