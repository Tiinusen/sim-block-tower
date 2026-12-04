import sys,zipfile,hashlib,collections,uuid,zlib,gzip
from region_decoder import NBT,chunk,block,need
h=lambda b:hashlib.sha256(b).hexdigest()
with zipfile.ZipFile(sys.argv[1]) as z,zipfile.ZipFile(sys.argv[2]) as t:
 need(z.testzip() is t.testzip() is None,'archive CRC');need(z.read('SHA256-SOURCE.txt')==t.read('SHA256-SOURCE.txt'),'source manifest mismatch');rows=t.read('SHA256-SOURCE.txt').decode().splitlines();need(len(rows)==146,'source rows');need(all(h(t.read(n))==d for d,n in (ln.split('  ',1) for ln in rows)),'source bytes');print('146/146 exact source hashes')
 p='sbt-k3-evidence\\storage-phase1\\';rows=z.read(p+'SHA256-SAVED.txt').decode('utf-8-sig').splitlines();need(len(rows)==5,'save manifest count');need(all(h(z.read(p+n))==d.lower() for d,n in (ln.split('  ',1) for ln in rows)),'save bytes');print('5/5 exact saved hashes')
 tr=next(n for n in z.namelist() if n.endswith('.tsv'));trace=z.read(tr).decode().splitlines();marker=next(row.split('uuid=')[1].split(';')[0] for row in trace if '\tAUTH_ENTITY_STORAGE\t' in row);need(any('\tAUTH_ENTITY_REJOIN\t' in row and marker in row for row in trace),'rejoin identity');
 entities=z.read(p+'entities-r.6.2.mca');records=[]
 for cx in (192,193):
  idx=4*((cx%32)+(64%32)*32);start=int.from_bytes(entities[idx:idx+3],'big')*4096;size=int.from_bytes(entities[start:start+4],'big');need(start>=8192 and entities[start+4]==2,'entity region extent/compression');obj=NBT(zlib.decompress(entities[start+5:start+4+size])).root();need(tuple(obj['Position'])==(cx,64),'entity chunk position');
  for e in obj['Entities']:
   ident=str(uuid.UUID(int=sum((v&0xffffffff)<<(96-32*i) for i,v in enumerate(e['UUID']))));records.append((e,ident));print('entity',e['id'],ident,'pos',e['Pos'],'item',e.get('Item'),'falling block',e.get('BlockState'))
 need(sum(e['id']=='minecraft:armor_stand' and ident==marker for e,ident in records)==1,'native marker identity');need(any(e['id']=='minecraft:item' and e.get('Item',{}).get('id')=='minecraft:oak_planks' for e,_ in records),'plank entity');need(any(e['id']=='minecraft:falling_block' and e.get('BlockState')=='minecraft:sand' for e,_ in records),'sand entity')
 r=z.read(p+'r.6.2.mca');need(all(block(chunk(r,x//16,64),x,-54,1034)=='air' for x in (3087,3088)),'both roofs remain air');print('RAW_FAILURE_AUDIT_PASS; same armor stand UUID, plank and falling sand, 2/2 roof cells air; positions are terminal, exact runtime refusal reason not recorded')
 print('raw SHA256',h(open(sys.argv[1],'rb').read()));print('test SHA256',h(open(sys.argv[2],'rb').read()))
