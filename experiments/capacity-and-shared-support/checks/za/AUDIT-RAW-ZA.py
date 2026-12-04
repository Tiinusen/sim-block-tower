"""Independent read-only raw/save and source validation for exact ZA native timeout."""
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
assert sum(r[2]=='RESTORE_VERIFIED' for r in rows)==1
assert not any(r[2] in ('PLAYER_BOARD','BUILDER_BODY','PLAYER_STEP','SUPPORT_OBSERVED') for r in rows)
print('TRACE',dict(collections.Counter(r[2] for r in rows)));print('TERMINAL',next(r[3] for r in rows if r[2]=='COMPLETE'))
marker=NBT(gzip.decompress(a[p+'world_identity.dat'])).root()['data']['binding'];assert marker=='6c57cf60-ddc1-4e78-93c7-c21e95e73661;b1c85134-0c48-40d6-9d2f-eecaf62e8685;917;e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855';print('NATIVE_SEAL',marker)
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
npc='844705b2-b04d-4d85-87d8-8a825bef61fa';ent=records[npc];assert ent['id']=='minecraft:villager' and ent['OnGround']==1 and ent['NoAI']==1
assert ent['NeoForgeData']['simblocktower:body_binding']=='6c57cf60-ddc1-4e78-93c7-c21e95e73661:00005342-544d-3132-0000-00000000000c:1'
assert int(ent['Pos'][0])==1032 and ent['Pos'][1]==-60 and int(ent['Pos'][2])==1042
print('NPC_RAW',npc,ent['Pos'],'OnGround',ent['OnGround'],'NoAI',ent['NoAI'],'entity records',len(records))
player='380df991-f603-344c-a090-369bad2a924a';data=NBT(gzip.decompress(a[p+'player-'+player+'.dat'])).root();ident=str(uuid.UUID(int=sum((v&0xffffffff)<<(96-32*i) for i,v in enumerate(data['UUID']))));assert ident==player
assert data['OnGround']==0 and data['abilities']['flying']==0 and data['Pos']==[1033.5,-55.0,1035.5]
assert data['Motion']==[0.0,0.0,0.0] and not data.get('NoGravity',0)
# STOP releases the temporary runtime gravity fence; journal deliberately retains OFFERED.
c=chunks[(1033//16,1035//16)];assert block(c,1033,-56,1035)=='iron' and block(c,1033,-55,1035)=='air' and block(c,1033,-54,1035)=='air'
print('PLAYER_RAW',player,data['Pos'],'OnGround',data['OnGround'],'flying',data['abilities']['flying'],'NoGravity after STOP',data.get('NoGravity',0),'iron deck, feet/head air')
log=a['k3-client.log'].decode('utf-8-sig',errors='replace')
frames=re.findall(r'SBT_PLAYER_FRAME player='+player+r' Frame\[session=([0-9a-f-]+), ticket=(\d+), sequence=(\d+), armed=(true|false), x=([^,]+), y=([^,]+), z=([^\]]+)\]',log)
acks=re.findall(r'SBT_PLAYER_ACK player='+player+r' session=([0-9a-f-]+) ticket=(\d+) seq=(\d+) armed=(true|false)',log)
assert len(frames)==len(acks)==98 and [f[:4] for f in frames]==acks and frames[-1][3]=='true' and tuple(map(float,frames[-1][4:]))==(1033.5,-55.0,1035.5)
print('FRAME_ACK_MATCH',len(acks),'final',frames[-1])
inputname=next(n for n in a if n.endswith('player-input.tsv'));masks={r.split('\t')[1] for r in a[inputname].decode().splitlines()};assert {'1000000','0100000','0010000','0001000','0000100','0000010','1000001'}<=masks
print('INPUT_MASKS',sorted(masks))
print('NATIVE_ZA_PARTIAL_RAW_PASS; physical park/restore and NPC journey accepted within scope; real player at deep deck, OFFERED, no completed boarding or scaffold')
