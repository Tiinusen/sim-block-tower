"""ZI failed boarding evidence: exact sources, saved cells, original bodies and terminal journal.
The intentionally inserted future blocker remains, because no carrier step was executed."""
import collections, gzip, hashlib, re, sys, uuid, zipfile, zlib
from pathlib import Path
from region_decoder import NBT, chunk, block
z=zipfile.ZipFile(sys.argv[1]);assert z.testzip() is None
names=[n.replace('\\','/') for n in z.namelist()];assert len(names)==len(set(names));a={n.replace('\\','/'):z.read(n) for n in z.namelist()}
s=zipfile.ZipFile(sys.argv[2]);assert s.testzip() is None
m=a['SHA256-SOURCE.txt'].decode('utf-8-sig').splitlines();assert len(m)==133
exact=m==s.read('SHA256-SOURCE.txt').decode('utf-8-sig').splitlines();previous=Path(__file__).resolve().parent/'PREVIOUS-SOURCE'
if not exact:assert m==(previous/'SHA256-SOURCE.txt').read_text(encoding='utf-8-sig').splitlines()
for l in m:
 h,n=l.split('  ',1);member=previous/n;b=member.read_bytes() if not exact and member.is_file() else s.read(n);assert hashlib.sha256(b).hexdigest()==h,n
print('SOURCE_MATCH',len(m))
p='sbt-k3-evidence/storage-transport/';saved=a[p+'SHA256-SAVED.txt'].decode('utf-8-sig').splitlines();assert len(saved)==6
for l in saved:
 h,n=l.split('  ',1);assert hashlib.sha256(a[p+n]).hexdigest()==h,n
print('SAVED_HASHES',len(saved))
rows=[r.split('\t',3) for r in a[next(n for n in a if n.endswith('.tsv'))].decode('utf-8-sig').splitlines()];token=a['k3-session.token'].decode().strip();assert all(r[1]==token for r in rows)
assert rows[-1][2]=='STOP' and rows[-2][2]=='COMPLETE' and 'departure without full mixed occupancy' in rows[-2][3]
counts=collections.Counter(r[2] for r in rows);assert counts['STEP_DONE']==180 and counts['CAPACITY_BODY']==21 and counts['CAPACITY_READY']==22 and counts['CAPACITY_STEP']==counts['CAPACITY_DEPARTURE']==0
assert counts['STOP']==1 and counts['CAPACITY_BLOCK']==1;print('TRACE',dict(counts));print('LAST',rows[-2][3][:220]);assert 'BUILD SUCCESSFUL' in a['k3-build.log'].decode(errors='replace');assert not any(n.startswith('crash-reports/') for n in a)
marker=NBT(gzip.decompress(a[p+'world_identity.dat'])).root()['data']['binding'];save=marker.split(';')[0];assert marker=='96970eec-296f-448f-8d23-44e2c293d3eb;7642b720-f98d-4a2c-a6b8-f2c5fcce797a;237;e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855';print('NATIVE_SEAL_MARKER',marker)
region=a[p+'r.2.2.mca'];chunks={};count=0;differences=[]
for line in Path(sys.argv[3]).read_text().splitlines():
 x,y,z0,exp=line.split('\t');x,y,z0=map(int,(x,y,z0));key=(x//16,z0//16)
 if key not in chunks:chunks[key]=chunk(region,*key)
 actual=block(chunks[key],x,y,z0);count+=1
 if actual!=exp:differences.append((x,y,z0,exp,actual))
assert count==1673 and differences==[(1041,-55,1025,'air','stone')],differences;print('RAW_WORLD_MATCH',count-1,'/1673; deliberate obstruction retained',differences,'; chunks',sorted(chunks),'data versions',sorted({v['DataVersion'] for v in chunks.values()}))
def uid(d):return str(uuid.UUID(int=sum((v&0xffffffff)<<(96-32*i) for i,v in enumerate(d['UUID']))))
expected={}
for line in Path(sys.argv[4]).read_text().splitlines():
 person,body,generation,state,order=line.split('\t');assert body not in expected;expected[body]=(person,generation,state,order)
assert len(expected)==21
trace_bodies={}
for _,_,kind,d in rows:
 if kind=='CAPACITY_BODY':
  mm=re.match(r'person=([0-9a-f-]{36}); generation=(\d+); entity=([0-9a-f-]{36});',d);assert mm;person,generation,body=mm.groups();assert body not in trace_bodies;trace_bodies[body]=(person,generation)
assert trace_bodies=={b:(v[0],v[1]) for b,v in expected.items()}
ents=a[p+'entities-r.2.2.mca'];actual={}
for i in range(1024):
 start=int.from_bytes(ents[i*4:i*4+3],'big')*4096;extent=ents[i*4+3]*4096
 if not start:continue
 assert start>=8192 and extent>0 and start+extent<=len(ents);n=int.from_bytes(ents[start:start+4],'big');assert 1<n<=extent-4 and ents[start+4]==2
 d=NBT(zlib.decompress(ents[start+5:start+4+n])).root();assert tuple(d['Position'])==(64+i%32,64+i//32)
 for e in d['Entities']:
  b=uid(e);assert e['id']=='minecraft:villager' and b in expected and b not in actual;person,generation,_,_=expected[b];assert e['NeoForgeData']['simblocktower:body_binding']==f'{save}:{person}:{generation}' and e['OnGround']==1 and not e.get('NoGravity',0);actual[b]=e['Pos']
assert set(actual)==set(expected);print('RAW_BODY_MATCH',len(actual),'of 21 original UUID/marker/generation, all grounded in exported region')
player='380df991-f603-344c-a090-369bad2a924a';data=NBT(gzip.decompress(a[p+'player-'+player+'.dat'])).root();assert uid(data)==player and data['OnGround']==0 and data['abilities']['flying']==0 and data['Pos']==[1042.5,-60.0,1035.5] and not data.get('NoGravity',0)
print('PLAYER_RAW',player,data['Pos'],'OnGround',data['OnGround'],'flying',data['abilities']['flying'])
log=a['k3-client.log'].decode('utf-8-sig',errors='replace')
frames=re.findall(r'SBT_PLAYER_FRAME player='+player+r' Frame\[session=([0-9a-f-]+), ticket=(\d+), sequence=(\d+), armed=(true|false), x=([^,]+), y=([^,]+), z=([^\]]+)\]',log)
acks=re.findall(r'SBT_PLAYER_ACK player='+player+r' session=([0-9a-f-]+) ticket=(\d+) seq=(\d+) armed=(true|false)',log)
assert len(frames)==154 and len(acks)==154 and len(set(acks))==154 and set(acks)=={v[:4] for v in frames}
assert all(v[1]=='1' for v in frames) and frames[-1][:4]==acks[-1] and tuple(map(float,frames[-1][4:]))==tuple(data['Pos']);assert 'SBT_CARRIER_STEP' not in log
print('FRAME_ACK_MATCH',len(frames),len(acks),'last ack',acks[-1]);print('ACTUAL_CARRIER_STEPS 0')
waits=[]
for line in log.splitlines():
 if 'SBT_MOVEMENT ' in line and 'lift=BOARD' in line and 'WAIT_REPLAN' in line:
  who=re.search(r'person=([^ ]+)',line)[1];box=list(map(float,re.search(r' box=([^ ]+)',line)[1].split(',')));waits.append((who,box))
lip=[(who,box) for who,box in waits if abs(box[2]-1038)<1e-8 and 1041.15<box[0]<1041.1875]
assert len(waits)==157 and len(lip)==92 and len({who for who,_ in lip})==15
print('DOOR_LIP_BOARD_WAIT',len(lip),'observations;',len({who for who,_ in lip}),'original NPCs; total board WAIT_REPLAN',len(waits));print('NATIVE_ZI_BOARDING_RAW_AUDIT_PASS; capacity/ride/normal rejoin NOT_ACCEPTED')
