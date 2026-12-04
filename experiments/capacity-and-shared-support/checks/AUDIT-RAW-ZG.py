"""Read-only exact ZG timeout audit. This is negative evidence, not native capacity acceptance."""
import collections, gzip, hashlib, re, sys, uuid, zipfile
from pathlib import Path
from region_decoder import NBT, chunk, block
z=zipfile.ZipFile(sys.argv[1]);assert z.testzip() is None
names=[n.replace('\\','/') for n in z.namelist()];assert len(names)==len(set(names));a={n.replace('\\','/'):z.read(n) for n in z.namelist()}
# Exact old source can be supplied as ZIP. Manifest is identical to actual export.
s=zipfile.ZipFile(sys.argv[2]);assert s.testzip() is None
m=a['SHA256-SOURCE.txt'].decode('utf-8-sig').splitlines();assert len(m)==132
exact=m==s.read('SHA256-SOURCE.txt').decode('utf-8-sig').splitlines()
previous=Path(__file__).resolve().parent/'PREVIOUS-SOURCE'
if not exact:assert m==(previous/'SHA256-SOURCE.txt').read_text(encoding='utf-8-sig').splitlines()
for l in m:
 h,n=l.split('  ',1);member=previous/n
 b=member.read_bytes() if not exact and member.is_file() else s.read(n)
 assert hashlib.sha256(b).hexdigest()==h,n
print('SOURCE_MATCH',len(m))
p='sbt-k3-evidence/storage-transport/'
saved=a[p+'SHA256-SAVED.txt'].decode('utf-8-sig').splitlines()
for l in saved:
 h,n=l.split('  ',1);assert hashlib.sha256(a[p+n]).hexdigest()==h,n
print('SAVED_HASHES',len(saved),'entity region not exported; no NPC materialization according to journal')
rows=[r.split('\t',3) for r in a[next(n for n in a if n.endswith('.tsv'))].decode('utf-8-sig').splitlines()];token=a['k3-session.token'].decode().strip();assert all(r[1]==token for r in rows)
assert a['k3-auto-exit.ready'].decode().splitlines()==[token,'INCOMPLETE_TIMEOUT'] and rows[-1][2:]==['STOP','journal drained']
assert not any(r[2] in ('CAPACITY_READY','CAPACITY_BODY','CAPACITY_DEPARTURE','CAPACITY_STEP','CAPACITY_EXIT') for r in rows)
terminal=next(r[3] for r in rows if r[2]=='COMPLETE');assert 'actual player at first queue cell' in terminal and 'writes=0' in terminal
print('TRACE',dict(collections.Counter(r[2] for r in rows)));print('TERMINAL',terminal)
marker=NBT(gzip.decompress(a[p+'world_identity.dat'])).root()['data']['binding'];assert marker=='14294972-f700-4d4b-b70e-4615174f9f12;039efb2d-88f3-4cd9-ab7e-cd4cd5e28278;71;e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855';print('NATIVE_SEAL',marker)
region=a[p+'r.2.2.mca'];chunks={};count=0
for line in Path(sys.argv[3]).read_text().splitlines():
 x,y,z0,exp=line.split('\t');x,y,z0=map(int,(x,y,z0));key=(x//16,z0//16)
 if key not in chunks:chunks[key]=chunk(region,*key)
 actual=block(chunks[key],x,y,z0);assert actual==exp,(x,y,z0,exp,actual);count+=1
assert count==1673;print('RAW_WORLD_MATCH',count,'/1673; chunks',sorted(chunks),'data versions',sorted({v['DataVersion'] for v in chunks.values()}))
player='380df991-f603-344c-a090-369bad2a924a';data=NBT(gzip.decompress(a[p+'player-'+player+'.dat'])).root();ident=str(uuid.UUID(int=sum((v&0xffffffff)<<(96-32*i) for i,v in enumerate(data['UUID']))));assert ident==player
assert data['OnGround']==1 and data['abilities']['flying']==0 and data['Pos']==[1042.5,-60.0,1038.5] and not data.get('NoGravity',0)
print('PLAYER_RAW',player,data['Pos'],'OnGround',data['OnGround'],'flying',data['abilities']['flying'],'NoGravity',data.get('NoGravity',0))
log=a['k3-client.log'].decode('utf-8-sig',errors='replace')
frames=re.findall(r'SBT_PLAYER_FRAME player='+player+r' Frame\[session=([0-9a-f-]+), ticket=(\d+), sequence=(\d+), armed=(true|false), x=([^,]+), y=([^,]+), z=([^\]]+)\]',log)
acks=re.findall(r'SBT_PLAYER_ACK player='+player+r' session=([0-9a-f-]+) ticket=(\d+) seq=(\d+) armed=(true|false)',log)
assert len(frames)==1 and not acks and frames[0][1:4]==('1','1','false') and tuple(map(float,frames[0][4:]))==(1042.5,-60.0,1038.5)
assert 'BUILD SUCCESSFUL' in a['k3-build.log'].decode(errors='replace')
print('FRAME_ACK_MATCH',len(frames),len(acks),'first',frames[0]);print('NATIVE_ZG_NEGATIVE_RAW_AUDIT_PASS; capacity NOT_RUN; no NPC or entity-region acceptance')
