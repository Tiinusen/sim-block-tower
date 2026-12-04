from pathlib import Path
import re,collections,zipfile,hashlib,json,subprocess,tempfile
root=Path(__file__).resolve().parents[1]
s=(root/'src/main/java/com/simblocktower/a3/A3ThreeLaneShaftSuite.java').read_text()
expected='A3_G2_CABIN_BODY_ENTRY_COMMIT_V62'
assert expected in s and expected in (root/'A3-EXPORT-POLICY.ini').read_text() and expected in (root/'src/main/java/com/simblocktower/a3/A3ClientAutoShutdown.java').read_text()
ids=[int(x) for x in re.search(r'RUN_CASE_IDS=\{([^}]+)\}',s).group(1).split(',')]
assert ids==[149,150,153,154,155,156,157,158],ids
assert 'private boolean commitFullBodyCabinEntry(Car c,Ticket t,Villager v,String witness)' in s
assert 'if(isRealMultistop()&&!t.boarded&&' in s
assert s.index('if(commitFullBodyCabinEntry(owner,t,v,"CONTROLLED_ROUTE_FULL_BODY"))return true;')<s.index('Vec3 target=t.controlledNodes.get(t.controlledNodeIndex);')
assert s.count('commitFullBodyCabinEntry(c,t,v,"CABIN_CONTROLLER_BODY_CHECK")')==2
assert 't.boarded=true;t.boardTick=ticks;boarded++;cabinEntryBodyVerified++;' in s
for safety in ['t.waitingSlot>0','c.mode!=Mode.WAIT_BOARD','c.startFloor!=t.startFloor','!contains(c,v)','v.getBoundingBox().maxZ>=door(c.startFloor,0).getZ()-.03','!retainVisibleNpcAfterEntry(c,t,v)','t.seatIndex<2&&c.riders.size()>=2','permittedCabinBodyOverlap(t,nextBody,e)','stageNextStopAlightersBeforePickup(c)']:
 assert safety in s,safety
assert 'setNoClip' not in s and 'v.teleportTo(' not in s and 'v.setPos(' not in s[s.index('private boolean commitFullBodyCabinEntry('):s.index('private boolean permittedCabinBodyOverlap(')]
assert 'return test>=155&&test<=158;' in s
assert 'test==151||test==152||test==157||test==158' in s
assert 'case 148,149,150,151,152,153,154,155,156,157,158' in s
cases=[]
for q in ids:
 down=q in (150,154,156,158)
 seq=[6,3,0] if down else [3,6,9]
 initial=[seq[-1],seq[-1],seq[1],seq[1],seq[0],seq[0]]
 riders=[(9 if down else 0,d) for d in initial]
 if q in (149,150,155,156,157,158):
  riders.extend((seq[0],seq[1] if q in (157,158) else seq[-1]) for _ in range(2))
 if q in (153,154,155,156,157,158): riders.extend((seq[1],seq[-1]) for _ in range(2))
 assert len(riders)==(10 if q>=155 else 8),(q,riders)
 assert max(collections.Counter(d for o,d in riders).values())<=6
 assert len([r for r in riders if r[1]==seq[0]])==2
 assert len([r for r in riders if r[1]==seq[1]])==(4 if q>=157 else 2)
 assert len([r for r in riders if r[1]==seq[-1]])==(4 if q>=157 else 6 if q in (155,156) else 4)
 active=set(range(6));peak=len(active)
 for stop in seq[:-1]:
  active={i for i in active if riders[i][1]!=stop}
  active.update(i for i,(origin,dest) in enumerate(riders) if origin==stop)
  peak=max(peak,len(active))
 assert peak<=6,(q,peak)
 cases.append({'Q':q,'riders':len(riders),'direction':'DOWN' if down else 'UP','midfloor_alights':[sum(d==st for _,d in riders) for st in seq[:-1]],'stops':seq,'peak_live':peak})
raw=root/'D1-BASLINJE/EVIDENS/A3-v61-Q149-Q156-REAL-MINECRAFT-20261122-213308.zip'
assert hashlib.sha256(raw.read_bytes()).hexdigest()=='130c118e2461e0db9d058af78eb53427130a467e8a2210b69e2c68ab1e4cca24'
with zipfile.ZipFile(raw) as z:
 assert z.testzip() is None
 rr=[json.loads(line) for name in z.namelist() for line in z.read(name).decode().splitlines() if line.strip()]
 res=[r for r in rr if r.get('event')=='result'];cl=[r for r in rr if r.get('event')=='fixture_cleanup'];complete=[r for r in rr if r.get('event')=='suite_complete']
 assert len(res)==6 and len(cl)==6 and len(complete)==1
 assert {r['test'].split('_')[0] for r in res if r['status'].startswith('PASS')}=={'Q153','Q154'}
 assert collections.Counter(r['status'] for r in res if not r['status'].startswith('PASS'))=={'CONTROLLED_ROUTE_ENTITY_CONGESTION':4}
 assert all(r['restored']=='true' and r['unexpected_item_entities']=='0' for r in cl)
print('PASS v61 RAW: 2/6 successful, 4/6 unchanged FAIL, all 6 clean')
print('PASS v62: 8 manifests, strict physical-boarding before any more seat movement')
for a in cases:print(a)
print('PASS v62 safety: all physical AABB, collision, FIFO, UUID and staging gates present')
print('Minecraft runtime: NOT_RUN, NeoForge compile: NOT_RUN')
