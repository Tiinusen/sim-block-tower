"""Read-only validation of ZC scaffold native evidence against source and replay output."""
import zipfile,hashlib,gzip,zlib,uuid,sys,collections,re,datetime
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
assert a['k3-auto-exit.ready'].decode().splitlines()==[token,'PASS_M12_SCAFFOLD_SCOPED'] and rows[-1][2:]==['STOP','journal drained']
counts=collections.Counter(r[2] for r in rows);assert counts['STEP']==40 and counts['STEP_DONE']==39 and counts['SUPPORT_OBSERVED']==10 and counts['SCAFFOLD_ARRIVAL']==2 and counts['FS4_RETIRE']==3
builder='ad0aa940-a1be-4609-88d0-5ae460e4bee7';assert all('entity='+builder+';' in r[3] for r in rows if r[2] in ('BUILDER_BODY','SUPPORT_OBSERVED','FS4_RETIRE','FS4_RETREAT','SCAFFOLD_ARRIVAL'))
observed=[re.search(r'support=([0-9a-f-]{36});',r[3]).group(1) for r in rows if r[2]=='SUPPORT_OBSERVED'];assert len(set(observed))==10
if len(sys.argv)>4:
 journal=Path(sys.argv[4]).read_text();assert set(observed)==set(re.findall(r"^SUPPORT_ORIGINAL ([0-9a-f-]{36}) ",journal,re.M));print("TRACE_JOURNAL_SUPPORT_IDS_MATCH",len(observed))
order=[r[2] for r in rows];early=[i for i,r in enumerate(rows) if r[2]=='FS4_RETIRE' and 'safeOrigin=false;' in r[3]];assert len(early)>=1 and order.index('FS4_BLOCK')<early[0]<order.index('FS4_UNBLOCK')<order.index('FS4_RETREAT')
assert all('ground=true; gravityFence=false;' in r[3] for r in rows if r[2] in ('FS4_RETREAT','SCAFFOLD_ARRIVAL'))
assert 'supports=10; writes=20; noTransport=true' in next(r[3] for r in rows if r[2]=='RESULT')
print('TRACE',dict(counts),'progressive retirement',len(early))
marker=NBT(gzip.decompress(a[p+'world_identity.dat'])).root()['data']['binding'];assert marker=='4b081c0e-1c7e-4a30-9fe6-0d62bb0e1f48;13e82a0c-1e4d-4b33-a92f-347e8358809f;267;e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855';print('NATIVE_SEAL',marker)
region=a[p+'r.2.2.mca'];chunks={};count=0
for line in Path(sys.argv[3]).read_text().splitlines():
 x,y,z0,exp=line.split('\t');x,y,z0=map(int,(x,y,z0));key=(x//16,z0//16)
 if key not in chunks:chunks[key]=chunk(region,*key)
 actual=block(chunks[key],x,y,z0);assert actual==exp,(x,y,z0,exp,actual);count+=1
assert count==47;print('RAW_WORLD_MATCH',count,'/47; chunks',sorted(chunks),'data versions',sorted({v['DataVersion'] for v in chunks.values()}))
r=a[p+'entities-r.2.2.mca'];records={}
for i in range(1024):
 off=int.from_bytes(r[i*4:i*4+3],'big')*4096
 if not off:continue
 extent=r[i*4+3]*4096;assert off>=8192 and off+extent<=len(r)
 n=int.from_bytes(r[off:off+4],'big');assert 1<n<=extent-4 and r[off+4]==2
 for ent in NBT(zlib.decompress(r[off+5:off+4+n])).root()['Entities']:
  ident=str(uuid.UUID(int=sum((v&0xffffffff)<<(96-32*i) for i,v in enumerate(ent['UUID']))));assert ident not in records;records[ident]=ent
ent=records[builder];assert ent['id']=='minecraft:villager' and ent['OnGround']==1 and ent['NoAI']==1 and not ent.get('NoGravity',0)
assert ent['NeoForgeData']['simblocktower:body_binding']=='4b081c0e-1c7e-4a30-9fe6-0d62bb0e1f48:00005342-544d-3132-0000-000000000029:1'
assert int(ent['Pos'][0])==1044 and ent['Pos'][1]==-52 and int(ent['Pos'][2])==1044
print('BUILDER_RAW',builder,ent['Pos'],'OnGround',ent['OnGround'],'NoGravity',ent.get('NoGravity',0),'entity records',len(records))
for label in ['actual horizontal scaffold crossing and cleanup','actual FS4 safe retreat and progressive cleanup','actual vertical JIT climb and cleanup']:
 times=[datetime.datetime.fromisoformat(r[0].replace('Z','+00:00')) for r in rows if r[2] in ('STEP','STEP_DONE') and r[3]==label];assert len(times)==2;print('DURATION',label,round((times[1]-times[0]).total_seconds(),3),'s')
print('NATIVE_ZC_SCAFFOLD_RAW_PASS')
