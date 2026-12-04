"""Independent scoped native transport audit: exact source, terminal trace, saved state and journal replay cross-check."""
import collections,hashlib,math,re,sys,uuid,zipfile,zlib
from pathlib import Path
from region_decoder import NBT,chunk,block
raw,source,log=sys.argv[1:4]
with zipfile.ZipFile(raw) as z,zipfile.ZipFile(source) as s:
 assert z.testzip() is None and s.testzip() is None
 names=[n.replace('\\','/') for n in z.namelist()];assert len(names)==len(set(names));a={n.replace('\\','/'):z.read(n) for n in z.namelist()}
 assert a['SHA256-SOURCE.txt']==s.read('SHA256-SOURCE.txt')
 for l in a['SHA256-SOURCE.txt'].decode().splitlines():
  h,n=l.split('  ');assert hashlib.sha256(s.read(n)).hexdigest()==h,n
 print('SOURCE_MATCH',len(a['SHA256-SOURCE.txt'].splitlines()))
p='sbt-k3-evidence/storage-transport/'
for l in a[p+'SHA256-SAVED.txt'].decode().splitlines():
 h,n=l.split('  ');assert hashlib.sha256(a[p+n]).hexdigest()==h,n
print('SAVED_HASHES',len(a[p+'SHA256-SAVED.txt'].splitlines()))
rows=[l.split('\t',3) for l in a[next(n for n in a if n.endswith('.tsv'))].decode().splitlines()];token=a['k3-session.token'].decode().strip();assert all(r[1]==token for r in rows)
count=collections.Counter(r[2] for r in rows);assert count['STEP']==45 and count['STEP_DONE']==44 and count['BODY']==1 and count['WALK_ARRIVAL']==1 and count['BOARDING']==2 and count['RIDE']==2 and count['CARRIER_RECEIPT']==34
assert rows[-1][2:]==['STOP','journal drained'] and rows[-2][2]=='COMPLETE' and rows[-2][3].startswith('PASS_M12_NPC_TRANSPORT_SCOPED;')
assert a['k3-auto-exit.ready'].decode().splitlines()==[token,'PASS_M12_NPC_TRANSPORT_SCOPED']
assert 'BUILD_EXIT=0' in a['k3-launcher.log'].decode() and 'CLIENT_EXIT=0' in a['k3-launcher.log'].decode() and 'SAVED_COMPLETE=True' in a['k3-export-result.log'].decode('utf-8-sig')
entity='b081643a-1679-490d-b767-74c48859ba15';marker='a27344eb-fa8b-446d-ba9b-e68d127e1705:00005342-544d-3132-0000-00000000000c:1'
for r in rows:
 if r[2] in ('BODY','WALK_ARRIVAL','BOARDING','RIDE','RESULT'):assert f'entity={entity}' in r[3]
ride=collections.Counter();receipts={}
for r in rows:
 if r[2]=='CARRIER_RECEIPT':
  d,op,fr,to=r[3].split('; ');direction=d.split('=')[1];oid=op.split('=')[1];assert oid not in receipts;receipts[oid]=(fr[5:],to[3:]);ride[direction]+=1
assert ride=={'UP':21,'DOWN':13}
client=a['k3-client.log'].decode(errors='replace');carrier={};doors=set()
for l in client.splitlines():
 if l.startswith('SBT_CARRIER_STEP '):
  m=re.search(r'operation=([\w-]+).* from=(Pose\[.*?\]) to=(Pose\[.*?\]) .* riders=\[(.*?)\] result=APPLIED',l);assert m,l
  oid,fr,to,riders=m.groups();assert oid not in carrier and riders=='00005342-544d-3132-0000-00000000000c:'+entity+':1:1';carrier[oid]=(fr,to)
 if l.startswith('SBT_STATION_DOOR '):
  m=re.search(r'operation=([\w-]+).* result=APPLIED',l);assert m,l;assert m[1] not in doors;doors.add(m[1])
assert carrier==receipts and len(doors)==8 and not (set(carrier)&doors)
lines=Path(log).read_text().splitlines();attempts={l.split('\t')[1]:l.split('\t')[2] for l in lines if l.startswith('ATTEMPT\t')};assert set(attempts)==set(carrier)|doors and all(attempts[x]=='station-door-v1' for x in doors) and all(attempts[x]==':'.join(re.fullmatch(r'Pose\[feetY=(-?\d+), offset=(\d+)\]',carrier[x][0]).groups())+':iron:iron:glass' for x in carrier)
assert lines[-1]=='JOURNAL_AND_REDUCERS_PASS'
print('TRACE',count,'carrier',ride,'doors',len(doors),'same original IDs in client and journal')
r=a[p+'entities-r.2.2.mca'];records={}
for i in range(1024):
 s=int.from_bytes(r[i*4:i*4+3],'big')*4096
 if not s:continue
 extent=r[i*4+3]*4096;assert s>=8192 and s+extent<=len(r)
 n=int.from_bytes(r[s:s+4],'big');assert 1<n<=extent-4 and r[s+4]==2
 c=NBT(zlib.decompress(r[s+5:s+4+n])).root()
 for e in c['Entities']:
  ident=str(uuid.UUID(int=sum((v&0xffffffff)<<(96-32*i) for i,v in enumerate(e['UUID']))));assert ident not in records;records[ident]=e
e=records[entity];assert e['id']=='minecraft:villager' and e['OnGround']==1 and e['NoAI']==1 and e['NeoForgeData']['simblocktower:body_binding']==marker
assert sum(x.get('NeoForgeData',{}).get('simblocktower:body_binding')==marker for x in records.values())==1
print('ENTITY',entity,'position',e['Pos'],'NoAI',e['NoAI'],'OnGround',e['OnGround'],'marker',marker,'records',len(records))
# Extend historical decoder only for exact production iron door fingerprint vocabulary.
import region_decoder as rd
original=rd.fingerprint
def fingerprint(p):
 name=p if isinstance(p,str) else p.get('id',p.get(''));props={} if isinstance(p,str) else p.get('properties',{})
 if name=='minecraft:iron_door':
  if not props: props={'facing':'north','hinge':'left','half':'lower','open':'false','powered':'false'}
  assert set(props)=={'facing','hinge','half','open','powered'} and props['powered']=='false',props
  return 'lift-door:'+':'.join([props['facing'],props['hinge'],props['half'],'open' if props['open']=='true' else 'closed'])
 return original(p)
rd.fingerprint=fingerprint
region=a[p+'r.2.2.mca'];chunks={};cells={}
for l in lines:
 if not l.startswith('CELL\t'):continue
 _,x,y,z,fp=l.split('\t');k=tuple(map(int,(x,y,z)));assert k not in cells;cells[k]=fp
assert len(cells)==692
for (x,y,z),fp in cells.items():
 k=(x//16,z//16)
 if k not in chunks:chunks[k]=chunk(region,*k)
 actual=block(chunks[k],x,y,z);assert actual==fp,((x,y,z),fp,actual)
x,y,z=map(math.floor,e['Pos']);assert cells[x,y-1,z]=='stone' and cells[x,y,z]=='air' and cells[x,y+1,z]=='air'
print('RAW_SAVED_CELLS',len(cells),'chunks',len(chunks),collections.Counter(cells.values()),'actual support stone, feet/head air')
print('RAW_NATIVE_TRANSPORT_SCOPED_PASS; no player/scaffold/multi-car or chunk-continuity acceptance')
