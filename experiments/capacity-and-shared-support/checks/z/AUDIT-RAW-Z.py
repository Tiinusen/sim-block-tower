"""Independent read-only raw/save and source validation for exact Z native timeout."""
import zipfile,hashlib,gzip,zlib,uuid,sys,collections,re
from pathlib import Path
from region_decoder import NBT,chunk,block
z=zipfile.ZipFile(sys.argv[1]);s=zipfile.ZipFile(sys.argv[2]);assert z.testzip() is None and s.testzip() is None
names=[n.replace('\\','/') for n in z.namelist()];assert len(names)==len(set(names));a={n.replace('\\','/'):z.read(n) for n in z.namelist()}
assert a['SHA256-SOURCE.txt'].decode('utf-8-sig').splitlines()==s.read('SHA256-SOURCE.txt').decode('utf-8-sig').splitlines()
for l in a['SHA256-SOURCE.txt'].decode('utf-8-sig').splitlines():
 h,n=l.split('  ',1);assert hashlib.sha256(s.read(n)).hexdigest()==h,n
print('SOURCE_MATCH',len(a['SHA256-SOURCE.txt'].splitlines()))
p='sbt-k3-evidence/storage-transport/'
for l in a[p+'SHA256-SAVED.txt'].decode('utf-8-sig').splitlines():
 h,n=l.split('  ',1);assert hashlib.sha256(a[p+n]).hexdigest()==h,n
print('SAVED_HASHES',len(a[p+'SHA256-SAVED.txt'].splitlines()))
rows=[r.split('\t',3) for r in a[next(n for n in a if n.endswith('.tsv'))].decode('utf-8-sig').splitlines()];token=a['k3-session.token'].decode().strip();assert all(r[1]==token for r in rows)
assert a['k3-auto-exit.ready'].decode().splitlines()==[token,'INCOMPLETE_TIMEOUT'] and rows[-1][2:]==['STOP','journal drained']
assert len([r for r in rows if r[2]=='RIDE'])==2 and len([r for r in rows if r[2]=='PARK_VERIFIED'])==1 and len([r for r in rows if r[2]=='CARRIER_RECEIPT'])==34
assert not any(r[2] in ('PLAYER_BOARD','RESTORE_VERIFIED','BUILDER_BODY','PLAYER_STEP','SUPPORT_OBSERVED') for r in rows)
print('TRACE',dict(collections.Counter(r[2] for r in rows)));print('TERMINAL',next(r[3] for r in rows if r[2]=='COMPLETE'))
marker=NBT(gzip.decompress(a[p+'world_identity.dat'])).root()['data']['binding'];assert marker=='685b85a6-1542-403f-a5d5-78b40b340bf7;6c1806be-b578-4420-a306-94ac0af89214;961;e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855';print('NATIVE_SEAL',marker)
region=a[p+'r.2.2.mca'];chunks={};count=0
for line in Path(sys.argv[3]).read_text().splitlines():
 x,y,z0,exp=line.split('\t');x,y,z0=map(int,(x,y,z0));key=(x//16,z0//16)
 if key not in chunks:chunks[key]=chunk(region,*key)
 actual=block(chunks[key],x,y,z0);assert actual==exp,(x,y,z0,exp,actual);count+=1
assert count==738;print('RAW_WORLD_MATCH',count,'/738; chunks',sorted(chunks),'data versions',sorted({v['DataVersion'] for v in chunks.values()}))
r=a[p+'entities-r.2.2.mca'];records={}
for i in range(1024):
 off=int.from_bytes(r[i*4:i*4+3],'big')*4096
 if not off:continue
 extent=r[i*4+3]*4096;assert off>=8192 and off+extent<=len(r)
 n=int.from_bytes(r[off:off+4],'big');assert 1<n<=extent-4 and r[off+4]==2
 for ent in NBT(zlib.decompress(r[off+5:off+4+n])).root()['Entities']:
  ident=str(uuid.UUID(int=sum((v&0xffffffff)<<(96-32*i) for i,v in enumerate(ent['UUID']))));assert ident not in records;records[ident]=ent
npc='a45d8686-943d-498a-b2a9-a4fe2bb6d9cc';ent=records[npc];assert ent['id']=='minecraft:villager' and ent['OnGround']==1 and ent['NoAI']==1
assert ent['NeoForgeData']['simblocktower:body_binding']=='685b85a6-1542-403f-a5d5-78b40b340bf7:00005342-544d-3132-0000-00000000000c:1'
assert int(ent['Pos'][0])==1032 and ent['Pos'][1]==-60 and int(ent['Pos'][2])==1042
print('NPC_RAW',npc,ent['Pos'],'OnGround',ent['OnGround'],'NoAI',ent['NoAI'],'entity records',len(records))
player='380df991-f603-344c-a090-369bad2a924a';data=NBT(gzip.decompress(a[p+'player-'+player+'.dat'])).root();ident=str(uuid.UUID(int=sum((v&0xffffffff)<<(96-32*i) for i,v in enumerate(data['UUID']))));assert ident==player
assert data['OnGround']==1 and data['abilities']['flying']==0 and data['Pos'][1]==-55
assert abs(data['Pos'][0]-1034.5)<.2 and data['Pos'][2]>1040
# Exact required start is x=1034,z=1038 at feet y=-55, registered by fixture code.
assert int(data['Pos'][2])!=1038
print('PLAYER_RAW',player,data['Pos'],'OnGround',data['OnGround'],'flying',data['abilities']['flying'],'required cell=(1034,-55,1038)')
print('NATIVE_Z_PARTIAL_RAW_PASS; physical parking and NPC journey accepted within scope; player/scaffold NOT_RUN')
