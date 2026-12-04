"""Read exact I0.18r incomplete transport export and manifest-only source snapshot."""
import sys,zipfile,hashlib,zlib,uuid,collections
from region_decoder import NBT,chunk,block
z=zipfile.ZipFile(sys.argv[1]);assert z.testzip() is None
names=[n.replace('\\','/') for n in z.namelist()];assert len(names)==len(set(names));a={n.replace('\\','/'):z.read(n) for n in z.namelist()}
t=zipfile.ZipFile(sys.argv[2]);assert t.testzip() is None and a['SHA256-SOURCE.txt']==t.read('SHA256-SOURCE.txt')
for l in a['SHA256-SOURCE.txt'].decode().splitlines():
 h,n=l.split('  ');assert hashlib.sha256(t.read(n)).hexdigest()==h,n
print('SOURCE_MATCH',len(a['SHA256-SOURCE.txt'].splitlines()))
p='sbt-k3-evidence/storage-transport/'
for l in a[p+'SHA256-SAVED.txt'].decode().splitlines():
 h,n=l.split('  ');assert hashlib.sha256(a[p+n]).hexdigest()==h,n
print('SAVED_HASHES',len(a[p+'SHA256-SAVED.txt'].splitlines()))
trace=a[next(n for n in a if n.endswith('.tsv'))].decode().splitlines();rows=[r.split('\t',3) for r in trace];token=a['k3-session.token'].decode().strip();assert all(r[1]==token for r in rows)
assert len([r for r in rows if r[2]=='STEP_DONE'])==41 and rows[-1][2:] == ['STOP','journal drained']
assert not any(r[2] in ('BODY','WALK_ARRIVAL','BOARDING','RIDE','COMPLETE') for r in rows)
print('TRACE',collections.Counter(r[2] for r in rows));print('LAST_STEP',[r[3] for r in rows if r[2]=='STEP'][-1]);print('LAST_WAIT',[r[3] for r in rows if r[2]=='WAIT_SAMPLE'][-1]);print('LAUNCHER',a['k3-launcher.log'].decode().strip());print('EXPORT',a['k3-export-result.log'].decode('utf-8-sig').strip())
r=a[p+'entities-r.2.2.mca'];records={}
for i in range(1024):
 s=int.from_bytes(r[i*4:i*4+3],'big')*4096
 if not s:continue
 extent=r[i*4+3]*4096;assert s>=8192 and s+extent<=len(r)
 n=int.from_bytes(r[s:s+4],'big');assert 1<n<=extent-4 and r[s+4]==2
 c=NBT(zlib.decompress(r[s+5:s+4+n])).root()
 for e in c['Entities']:
  ident=str(uuid.UUID(int=sum((v&0xffffffff)<<(96-32*i) for i,v in enumerate(e['UUID']))));assert ident not in records;records[ident]=e
entity='12cc07e1-dbca-462c-8ff3-867d10d2f7cf';e=records[entity];assert e['id']=='minecraft:villager' and e['OnGround']==0 and e['NoAI']==1 and e['Pos']==[1037.5,-57.0,1038.5]
marker=e['NeoForgeData']['simblocktower:body_binding'];assert marker=='105ec38d-e863-4768-aea2-affc0db3c28f:00005342-544d-3132-0000-00000000000c:1'
print('ENTITY',entity,'position',e['Pos'],'NoAI',e['NoAI'],'OnGround',e['OnGround'],'marker',marker,'motion',e['Motion'],'records',len(records))
region=a[p+'r.2.2.mca'];c=chunk(region,64,64);assert block(c,1037,-58,1038)=='stone' and block(c,1037,-57,1038)=='air' and block(c,1037,-56,1038)=='air';print('ACTUAL_SUPPORT stone; feet/head air; grounded flag false')
print('RAW_NATIVE_INCOMPLETE_VERIFIED; no body confirmation or transport acceptance')
