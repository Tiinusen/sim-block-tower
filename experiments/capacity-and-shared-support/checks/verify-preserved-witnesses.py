"""Verify compact preserved native witnesses without any original ZIP or full world.
This verifies selected byte hashes, scoped physical cells and body/trace observations;
it is not a new native run, full region hash verification, or domain journal replay.
"""
from pathlib import Path
import collections, gzip, hashlib, json, re, statistics, uuid, zlib, datetime, struct
from region_decoder import NBT, block
ROOT=Path(__file__).resolve().parents[3]
CAP=ROOT/'experiments/capacity-and-shared-support/evidence'
K3=ROOT/'experiments/preserved/chunk-boundary-audit/evidence'

def sha(p):return hashlib.sha256(p.read_bytes()).hexdigest()
def read(p):return json.loads(p.read_text(encoding='utf-8'))
def uid(e):return str(uuid.UUID(int=sum((v&0xffffffff)<<(96-32*i) for i,v in enumerate(e['UUID']))))
def observations(d,needle):
 return next(s for s in read(d/'historical-tsv-observations.json')['sources'] if needle in s['origin'] and 'observations' in s)
def physical(d):
 manifest=read(d/'saved-witness/saved-witness-manifest.json');chunks={};entities={}
 for m in manifest:
  p=(ROOT/m['path']).resolve();assert p.is_relative_to(d.resolve());assert sha(p)==m['sha256'],p
  if m.get('type')=='block':
   c=NBT(zlib.decompress(p.read_bytes())).root();k=tuple(m['chunk']);assert k not in chunks and (c['xPos'],c['zPos'])==k and c['Status']=='minecraft:full';chunks[k]=c
  elif m.get('type')=='entity':
   c=NBT(zlib.decompress(p.read_bytes())).root();assert tuple(c['Position'])==tuple(m['chunk']) and len(c['Entities'])==m['entity_count']
   for e in c['Entities']:
    u=uid(e);assert u not in entities;entities[u]=e
 if (d/'saved-cells.json').is_file():cells=[(x,y,z,fp) for _,dim,x,y,z,fp in read(d/'saved-cells.json') if dim=='minecraft:overworld']
 else:
  p=d/'expected-cells.tsv' if (d/'expected-cells.tsv').is_file() else d/'cells.tsv';cells=[(int(x),int(y),int(z),v) for x,y,z,v in (l.split('\t') for l in p.read_text().splitlines())]
 diff=[]
 for x,y,z,v in cells:
  actual=block(chunks[x//16,z//16],x,y,z)
  if actual!=v:diff.append([x,y,z,v,actual])
 expected_diff=read(d/'reduction.json')['scoped_cell_mismatches'] if (d/'reduction.json').is_file() else []
 assert diff==expected_diff,(d,diff,expected_diff)
 print(d.name,'WITNESS_HASHES',len(manifest),'SCOPED_CELLS',len(cells),'EXPECTED_MISMATCHES',len(diff),'SAVED_ENTITIES',len(entities))
 return entities
for label in ('zb','zc','zg','zh','zi'):physical(CAP/label)
z=CAP/'zj';ents=physical(z);expected={body:(person,generation,state) for person,body,generation,state in (l.split('\t') for l in (z/'expected-bodies.tsv').read_text().splitlines())};obs=observations(CAP,'zj-NATIVE-CAPACITY-PASS-original');rows=obs['observations'];exits={};bodies={};player=None
for _,timestamp,token,kind,detail in rows:
 if kind=='CAPACITY_PLAYER_INITIAL':player=re.search(r'entity=([0-9a-f-]{36});',detail)[1]
 if kind=='CAPACITY_BODY':
  p,g,b=re.match(r'person=([0-9a-f-]{36}); generation=(\d+); entity=([0-9a-f-]{36});',detail).groups();assert b not in bodies;bodies[b]=(p,g)
 if kind=='CAPACITY_EXIT':
  m=re.search(r'cell=CellKey\[dimension=minecraft:overworld, x=(-?\d+), y=(-?\d+), z=(-?\d+)\]; entity=([0-9a-f-]{36});',detail);assert m and m[4] not in exits;exits[m[4]]=tuple(map(int,m.groups()[:3]))
assert bodies=={b:v[:2] for b,v in expected.items()};assert len(expected)==len(exits)==len(set(exits.values()))==21 and player in exits
villagers={b:e for b,e in ents.items() if e['id']=='minecraft:villager'};assert set(villagers)==set(expected)
for b,e in villagers.items():
 pos=e['Pos'];assert e.get('OnGround')==1 and not e.get('NoGravity')
 if expected[b][2]=='ARRIVED':
  x,y,z0=exits[b];assert x<=pos[0]-.299 and pos[0]+.299<=x+1 and abs(pos[1]-y)<.01 and z0<=pos[2]-.299 and pos[2]+.299<=z0+1
 else:assert b not in exits and abs(pos[1]+60)<.01
pe=NBT(gzip.decompress((z/'saved-witness'/('player-'+player+'.dat')).read_bytes())).root();assert not pe.get('NoGravity') and abs(pe['Pos'][1]-exits[player][1])<.01
ack=read(z/'client-frame-ack.json');assert ack['frame_count']==ack['ack_count']==len(ack['matched_in_order'])==264 and len(set(tuple(x) for x in ack['matched_in_order']))==264 and all(f[0]==player for f in ack['matched_in_order']);print('ZJ_BODY_TRACE_AND_RETAINED_ACK_PASS',len(villagers),len(exits),ack['frame_count'])
k=K3/'k3r10d';ents=physical(k);o=observations(K3,'K3r10d-PASS-original');events=collections.defaultdict(list)
for _,_,_,kind,detail in o['observations']:events[kind].append(detail)
marker=re.search(r'uuid=([0-9a-f-]+)',events['AUTH_ENTITY_STORAGE'][0])[1];assert all(marker in events[x][0] for x in ('AUTH_ENTITY_MARKER','AUTH_ENTITY_REJOIN'));wait=events['AUTH_BODY_WAIT'][0];assert re.search(r'preflight waits=\d+; actual refusals=0; original writes=0;',wait);fixture=re.search(r'fixture blocker=([0-9a-f-]+)',wait)[1];blockers=set(re.search(r'blockers=\[([^]]+)\]',wait)[1].split(', '));assert fixture in blockers and ents[marker]['id']=='minecraft:armor_stand';assert all(ents[b]['id']=='minecraft:item' and ents[b]['Item']=={'count':1,'id':'minecraft:oak_planks'} for b in blockers);extras=set(ents)-(blockers|{marker});assert extras=={'f68140d4-d05a-486c-9c63-88095f2aacba'};print('K3_ENTITY_TRACE_SCOPED_PASS; extra saved identity remains uncorrelated',sorted(extras))
# Earlier exact native runs; body flags corroborate the scoped terminal oracle.
for label in ('r','s','t'):
 d=CAP/label;ents=physical(d);ex=read(d/'body-expectation.json');e=ents[ex['uuid']];assert e['id']=='minecraft:villager' and e['OnGround']==ex['on_ground'] and e['NoAI']==ex['no_ai'];assert len((d/'expected-cells.tsv').read_text().splitlines())==ex['block_cell_count'];print(label,'BODY_IDENTITY_AND_GROUND_FLAG_PASS')
# Parking and revival are scoped achievements, not completed player boarding.
for label in ('z','za'):
 d=CAP/label;ents=physical(d);ex=read(d/'body-expectation.json');e=ents[ex['uuid']];assert e['id']=='minecraft:villager' and e['OnGround']==1 and e['NoAI']==1;assert len((d/'expected-cells.tsv').read_text().splitlines())==738
 player=ex['player'];p=NBT(gzip.decompress((d/'saved-witness'/('player-'+player+'.dat')).read_bytes())).root();assert uid(p)==player and p['abilities']['flying']==0
 if label=='z':assert p['OnGround']==1 and p['Pos'][1]==-55 and abs(p['Pos'][0]-1034.5)<.2 and p['Pos'][2]>1040 and int(p['Pos'][2])!=1038
 else:
  assert p['Pos']==[1033.5,-55.0,1035.5] and p['Motion']==[0.0,0.0,0.0] and p['OnGround']==0 and not p.get('NoGravity',0);ack=read(d/'client-frame-ack.json');assert ack['player']==player and len(ack['matched_in_order'])==len(set(tuple(x) for x in ack['matched_in_order']))==98 and ack['matched_in_order'][-1][-1]=='true' and list(map(float,ack['terminal_pose']))==p['Pos'];print('ZA_98_RETAINED_ACKS_AND_TERMINAL_POSE_PASS; NOT_BOARDING')
 print(label,'SCOPED_BODY_AND_PLAYER_FLAGS_PASS')
# Earlier K3 seal scopes: independently derive the saved marker digests from verified
# physical cells and compare to the last preserved historical journal scope.
for label,phases in [('k3r8',2),('k3r9',1),('k3r10c',1)]:
 for ph in range(1,phases+1):
  d=K3/label/f'phase{ph}';ents=physical(d);marker=NBT(gzip.decompress((d/'saved-witness/world_identity.dat').read_bytes())).root();parts=marker['data']['binding'].split(';');evidence=dict(row.split('=') for row in parts[4:]);assert len(evidence)==len(parts)-4==2;assert hashlib.sha256(''.join(f'{k}={evidence[k]}\n' for k in sorted(evidence)).encode()).hexdigest()==parts[3]
  scope=collections.defaultdict(list);seals=[];profiles={}
  for line in (d/'scope.tsv').read_text().splitlines():
   kind,*f=line.split('\t')
   if kind=='SEAL':seals.append(f)
   elif kind=='PROFILE':assert f[1] not in profiles;profiles[f[1]]=f[0]
   elif kind=='CELL':scope[f[0]].append((f[1],*map(int,f[2:])))
   else:raise ValueError(kind)
  assert parts[:4]==seals[-1] and set(scope)==set(profiles)==set(evidence)
  cells=collections.defaultdict(dict)
  for sc,dim,x,y,z,fp in read(d/'saved-cells.json'):
   assert (dim,x,y,z) not in cells[sc];cells[sc][dim,x,y,z]=fp
  assert set(cells)==set(scope)
  for sc in scope:
   assert len(scope[sc])==len(set(scope[sc]))==252 and set(scope[sc])==set(cells[sc]);digest=hashlib.sha256()
   for dim,x,y,z in sorted(scope[sc]):
    for value in (dim,str(x),str(y),str(z),cells[sc][dim,x,y,z]):
     b=value.encode();digest.update(struct.pack('>I',len(b)));digest.update(b)
   assert digest.hexdigest()==evidence[sc]
  print(label,ph,'TWO_SAVED_SCOPE_DIGESTS_PASS')
  if label=='k3r10c':
   assert ents['2bc30e76-cc3b-454b-b0d5-5c3902f49409']['id']=='minecraft:armor_stand'
   for b in ('1c7afe79-3a95-4c97-b1de-2d7e3018d3bd','42545ab7-c12d-4576-abbb-6c977e90c217'):assert ents[b]['id']=='minecraft:item' and ents[b]['Item']=={'count':1,'id':'minecraft:oak_planks'}
   print('K3R10C_SCOPED_ENTITY_IDENTITIES_PASS')
# K3r7 has no save-marker certificate: verify the exact terminal samples instead.
import base64, io
for ph in (1,2):
 d=K3/'k3r7'/f'phase{ph}';physical(d);spec=read(d/'terminal-sample-identities.json');expected={(dim,x,y,z):v for _,dim,x,y,z,v in read(d/'saved-cells.json')};assert len(expected)==spec['unique_cells']==504
 source=next(r for r in read(K3/'historical-tsv-observations.json')['sources'] if r['source']['sha256']==spec['trace']['sha256']);samples={}
 for group in source['cell_samples'].values():
  for lab,rows in group['by_label'].items():
   if lab in spec['labels']:
    assert lab not in samples;samples[lab]={(dim,int(x),int(y),int(z)):base64.b64decode(fp,validate=True).decode() for _,dim,x,y,z,fp in rows};assert len(samples[lab])==252
 assert set(samples)==set(spec['labels']) and sum(map(len,samples.values()))==spec['comparisons'];assert set().union(*(set(x) for x in samples.values()))==set(expected)
 assert all(expected[k]==v for ss in samples.values() for k,v in ss.items());print('K3R7',ph,'TERMINAL_SAMPLE_PASS',spec['comparisons'],'unique',len(expected))
# Read the exact framed journal of each negative run without treating it as domain replay.
def receipt_events(p, kinds=('cell.stage.v1','cell.phase.v1','logical.close.v1','save.world.seal.v1')):
 f=io.BytesIO(p.read_bytes());events=collections.defaultdict(list);seq=0
 def take(r,n):
  b=r.read(n);assert len(b)==n;return b
 def num(r,t):return struct.unpack('>'+t,take(r,struct.calcsize('>'+t)))[0]
 def text(r):return take(r,num(r,'H')).decode('utf-8')
 while f.tell()<len(f.getbuffer()):
  assert take(f,4)==b'SBT2' and num(f,'I')==1;n=num(f,'I');assert 0<n<=4*1024*1024;payload=take(f,n);assert hashlib.sha256(payload).digest()==take(f,32);r=io.BytesIO(payload);seq+=1;assert num(r,'q')==seq
  for _ in range(num(r,'i')):
   k=text(r);fields=[text(r) for _ in range(num(r,'i'))]
   if k in kinds:events[k].append(fields)
  assert r.tell()==len(payload)
 return events
for label,count in [('k3r10a',504),('k3r10b',252)]:
 d=K3/label;ents=physical(d);spec=read(d/'terminal-scope.json');assert len(read(d/'saved-cells.json'))==spec['cell_count']==count
 for item in read(d/'source-manifest.json'):assert sha(ROOT/item['path'])==item['sha256']
 marker=NBT(gzip.decompress((d/'saved-witness/world_identity.dat').read_bytes())).root()['data']['binding'].split(';');evidence=dict(row.split('=') for row in marker[4:]);assert evidence==spec['marker_scope_digests'] and hashlib.sha256(''.join(f'{k}={evidence[k]}\n' for k in sorted(evidence)).encode()).hexdigest()==marker[3]
 events=receipt_events(d/'original.journal');assert marker[:4]==events['save.world.seal.v1'][-1]
 scopes=collections.defaultdict(dict)
 for sc,dim,x,y,z,fp in read(d/'saved-cells.json'):assert (dim,x,y,z) not in scopes[sc];scopes[sc][dim,x,y,z]=fp
 assert set(scopes)==set(evidence)
 for sc,cc in scopes.items():
  digest=hashlib.sha256();assert len(cc)==252
  for (dim,x,y,z),fp in sorted(cc.items()):
   for v in (dim,str(x),str(y),str(z),fp):b=v.encode();digest.update(struct.pack('>I',len(b)));digest.update(b)
  assert digest.hexdigest()==evidence[sc]
 assert set(ents)=={e['uuid'] for e in spec['entities']} and ents[spec['trace_marker']]['id']=='minecraft:armor_stand'
 for e in spec['entities']:
  x=ents[e['uuid']];assert x['id']==e['id'] and x['Pos']==e['pos'] and x.get('Item')==e['item']
 stages=events['cell.stage.v1'];assert len(stages)==2 and len({f[0] for f in stages})==2;ops={f[0] for f in stages};phases=collections.Counter(tuple(f[1:]) for f in events['cell.phase.v1']);assert {f[0] for f in events['cell.phase.v1']}==ops
 if label=='k3r10a':
  assert phases=={('ATTEMPTED','ATTEMPT_DURABLE'):2,('VERIFIED','PHYSICAL_READBACK_CONFIRMED'):2} and len(events['logical.close.v1'])==2 and spec['trace_complete'] is None
 else:
  assert phases=={('ATTEMPTED','ATTEMPT_DURABLE'):256,('PREPARED','REFUSED_NO_WRITE'):256} and not events['logical.close.v1'];physical(d/'pending-roof');assert {(dim,x,y,z,v) for _,dim,x,y,z,v in read(d/'pending-roof/saved-cells.json')}=={(f[2],*map(int,f[3:6]),f[7]) for f in stages};assert spec['trace_complete'].startswith('INCOMPLETE_TIMEOUT')
 print(label,'SEALED_SUBSET_AND_RECEIPT_CHECK_PASS',len(scopes),count,dict(phases),'no new native acceptance')
# Earlier scoped native actual-input results. Read exact original journal bytes;
# compare receipt outcomes to the retained trace, not to an inferred product PASS.
early=K3/'early-actual-input';spec=read(early/'source-manifest.json')
trace_sources=read(K3/'historical-tsv-observations.json')['sources']
for name,interval,status_a,status_b,totals in [
 ('k3r3',1000,['QUALIFIED','NOT_OPERATING','NOT_OPERATING','QUALIFIED'],['QUALIFIED','NOT_OPERATING','QUALIFIED','QUALIFIED'],[2000,3000]),
 ('k3r4a',20000,['QUALIFIED','NOT_OPERATING','NOT_OPERATING','QUALIFIED','UNKNOWN','QUALIFIED'],['QUALIFIED','NOT_OPERATING','QUALIFIED','QUALIFIED','QUALIFIED','QUALIFIED'],[3000,5000])]:
 info=spec[name];d=early/name
 for f in [*info['files'],info['audit_source']]:assert sha(ROOT/f['path'])==f['sha256']
 assert len((d/'tested-source-hashes.txt').read_text(encoding='utf-8-sig').splitlines())==info['source_manifest_entries']
 ev=receipt_events(d/'original.journal',('cash.earn.v1','cash.pending.v1','room.input.v1','logical.build.v1','logical.close.v1','logical.conflict.v1','logical.rebase.v1'))
 earn=ev['cash.earn.v1'];assert len(earn)==2*len(status_a)
 for suffix,expected,total in [('0069',status_a,totals[0]),('00cd',status_b,totals[1])]:
  entries=[f for f in earn if f[0].endswith(suffix)];assert len(entries)==len(expected)
  assert [f[11] for f in entries]==expected and [int(f[12]) for f in entries]==[interval*(i+1) for i in range(len(expected))]
  value=0
  for f,state in zip(entries,expected):
   value+=1000*(state=='QUALIFIED');assert int(f[5])==value
  assert value==total
  if name=='k3r4a':assert [f[7] for f in ev['room.input.v1'] if f[1].endswith(suffix)]==['FUNCTIONAL','BLOCKED','FUNCTIONAL']
 if name=='k3r3':
  assert not ev['cash.pending.v1'] and not ev['room.input.v1']
  assert [f[0] for f in ev['logical.build.v1']]==['1','2'] and [f[0] for f in ev['logical.close.v1']]==['1','2']
  assert [f[0] for f in ev['logical.conflict.v1']]==['2'] and [f[0] for f in ev['logical.rebase.v1']]==['2']
 else:
  assert len(ev['cash.pending.v1'])==1 and ev['cash.pending.v1'][0][1:5]==['1','4','100000','1000']
  assert not any(ev[k] for k in ('logical.build.v1','logical.close.v1','logical.conflict.v1','logical.rebase.v1'))
 trace=next(t for t in trace_sources if t['source']==info['trace']);terminal=[x[4] for x in trace['observations'] if x[3]=='COMPLETE'];assert len(terminal)==1 and 'G-U0=NOT_PASSED' in terminal[0]
 print(name,'EARLY_SCOPED_ORIGINAL_DUE_CHECK_PASS',len(earn),'original occurrences',totals,'NO_NEW_NATIVE_PROOF')
build=spec['k3r4-build-failure'];assert sha(ROOT/build['added_helper']['path'])==build['added_helper']['sha256']
assert build['old_java_files']==115 and build['new_java_files']==116 and build['changed_original_java_files']==0
assert any('OfficeProbeLayout' in x for x in build['diagnostic_lines']) and any('compileJava FAILED' in x for x in build['diagnostic_lines'])
print('PRESERVED_WITNESS_CHECK_PASS; not a new native run or replay of historical source archives')
