"""ZH crash evidence: exact sources, journal-prefix cells and saved original bodies.
A matching snapshot is NOT a valid clean stop, rejoin proof or capacity acceptance."""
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
p='sbt-k3-evidence/storage-transport/';saved=a[p+'SHA256-SAVED.txt'].decode('utf-8-sig').splitlines();assert len(saved)==5
for l in saved:
 h,n=l.split('  ',1);assert hashlib.sha256(a[p+n]).hexdigest()==h,n
print('SAVED_HASHES',len(saved))
rows=[r.split('\t',3) for r in a[next(n for n in a if n.endswith('.tsv'))].decode('utf-8-sig').splitlines()];token=a['k3-session.token'].decode().strip();assert all(r[1]==token for r in rows)
assert rows[-1][2:]==['STEP','request lift trip 18'];counts=collections.Counter(r[2] for r in rows);assert counts['STEP_DONE']==159 and counts['CAPACITY_BODY']==18 and counts['CAPACITY_READY']==1 and counts['CAPACITY_STEP']==counts['STOP']==0
print('TRACE',dict(counts));print('LAST',rows[-1]);assert 'BUILD SUCCESSFUL' in a['k3-build.log'].decode(errors='replace');crash=a[next(n for n in a if n.startswith('crash-reports/'))].decode(errors='replace');assert all(k in crash for k in ('Ticking entity','journal unavailable or commit pending','NativeStationPresence.confirmedPairBody','NativeStationPresence.softPair','ManagedVillagerPushMixin'))
marker=NBT(gzip.decompress(a[p+'world_identity.dat'])).root()['data']['binding'];save=marker.split(';')[0];assert marker==save+';;0;';print('NATIVE_UNSEALED_MARKER',marker)
region=a[p+'r.2.2.mca'];chunks={};count=0
for line in Path(sys.argv[3]).read_text().splitlines():
 x,y,z0,exp=line.split('\t');x,y,z0=map(int,(x,y,z0));key=(x//16,z0//16)
 if key not in chunks:chunks[key]=chunk(region,*key)
 actual=block(chunks[key],x,y,z0);assert actual==exp,(x,y,z0,exp,actual);count+=1
assert count==1673;print('RAW_WORLD_MATCH',count,'/1673; chunks',sorted(chunks),'data versions',sorted({v['DataVersion'] for v in chunks.values()}))
def uid(d):return str(uuid.UUID(int=sum((v&0xffffffff)<<(96-32*i) for i,v in enumerate(d['UUID']))))
expected={}
for line in Path(sys.argv[4]).read_text().splitlines():
 person,body,generation,queued=line.split('\t');assert body not in expected;expected[body]=(person,generation,queued)
assert len(expected)==18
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
  b=uid(e);assert e['id']=='minecraft:villager' and b in expected and b not in actual;person,generation,_=expected[b];assert e['NeoForgeData']['simblocktower:body_binding']==f'{save}:{person}:{generation}' and e['OnGround']==1 and not e.get('NoGravity',0);actual[b]=e['Pos']
assert set(actual)==set(expected);print('RAW_BODY_MATCH',len(actual),'of 18 original UUID/marker/generation, all grounded in exported region; no clean session seal')
player='380df991-f603-344c-a090-369bad2a924a';data=NBT(gzip.decompress(a[p+'player-'+player+'.dat'])).root();assert uid(data)==player and data['OnGround']==1 and data['abilities']['flying']==0 and data['Pos']==[1043.5,-60.0,1041.5] and not data.get('NoGravity',0)
print('PLAYER_RAW',player,data['Pos'],'OnGround',data['OnGround'],'flying',data['abilities']['flying'])
log=a['k3-client.log'].decode('utf-8-sig',errors='replace')
frames=re.findall(r'SBT_PLAYER_FRAME player='+player+r' Frame\[session=([0-9a-f-]+), ticket=(\d+), sequence=(\d+), armed=(true|false), x=([^,]+), y=([^,]+), z=([^\]]+)\]',log)
acks=re.findall(r'SBT_PLAYER_ACK player='+player+r' session=([0-9a-f-]+) ticket=(\d+) seq=(\d+) armed=(true|false)',log)
assert len(frames)==39 and len(acks)==34 and len(set(acks))==34 and set(acks)<={v[:4] for v in frames};assert all(v[1]=='1' and v[3]=='false' for v in frames) and frames[-1][:4]==acks[-1] and tuple(map(float,frames[-1][4:]))==tuple(data['Pos'])
print('FRAME_ACK_MATCH',len(frames),len(acks),'last ack',acks[-1]);print('NATIVE_ZH_CRASH_RAW_AUDIT_PASS; capacity/ride/normal shutdown NOT_ACCEPTED')
