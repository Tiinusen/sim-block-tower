"""Independent diagnostic of actual exported terminal Anvil/SavedData and journal scope. No runtime authority grant."""
import sys, gzip, hashlib, struct, pathlib
from collections import Counter
from region_decoder import NBT,need,chunk,block
root=pathlib.Path(sys.argv[1]);sha=lambda b:hashlib.sha256(b).hexdigest()
for phase in (1,):
 p=root/f'phase{phase}'; files={}
 for line in (p/'SHA256-SAVED.txt').read_text(encoding='utf-8-sig').splitlines():
  digest,name=line.split('  ',1);need(name in ('level.dat','world_identity.dat','r.2.2.mca','r.6.2.mca','entities-r.6.2.mca') and name not in files,'saved manifest shape'); files[name]=(p/name).read_bytes();need(sha(files[name])==digest,'saved hash mismatch')
 need(len(files)==5,'missing saved file')
 marker=NBT(gzip.decompress(files['world_identity.dat'])).root();parts=marker['data']['binding'].split(';');evidence=dict(row.split('=') for row in parts[4:]);need(len(evidence)==len(parts)-4==2,'scope count')
 need(sha(''.join(f'{k}={evidence[k]}\n' for k in sorted(evidence)).encode())==parts[3],'manifest digest')
 profiles={};cells={};seals=[]
 for row in (root/f'scope{phase}.tsv').read_text().splitlines():
  kind,*f=row.split('\t')
  if kind=='SEAL':seals.append(f)
  elif kind=='PROFILE':need(f[1] not in profiles,'duplicate profile');profiles[f[1]]=f[0]
  elif kind=='CELL':cells.setdefault(f[0],[]).append((f[1],*map(int,f[2:])))
  else:raise ValueError('unknown row')
 need(parts[:4]==seals[-1],'native seal differs from last journal seal');need(set(cells)==set(profiles)==set(evidence),'scope mismatch')
 print(f'Phase {phase}: DataVersion={marker["DataVersion"]}; native marker matches journal sequence {parts[2]}; 5/5 raw file hashes match; 2/2 scope manifest entries')
 chunks={}
 for k in sorted(cells):
  need(len(cells[k])==len(set(cells[k]))==252,'cell count');digest=hashlib.sha256();counts=Counter()
  for dim,x,y,z in sorted(cells[k]):
   need(dim=='minecraft:overworld','dimension');cx,cz=x//16,z//16
   if (cx,cz) not in chunks:chunks[cx,cz]=chunk(files[f'r.{cx//32}.{cz//32}.mca'],cx,cz)
   fp=block(chunks[cx,cz],x,y,z);counts[fp]+=1
   for v in (dim,str(x),str(y),str(z),fp):
    b=v.encode();digest.update(struct.pack('>I',len(b)));digest.update(b)
  need(digest.hexdigest()==evidence[k],'raw region scope digest mismatch')
  print(profiles[k], '252 raw blocks matched sealed digest',dict(counts))
 print('FULL chunks',len(chunks))
print('RAW_NATIVE_SEAL_PASS; 5 saved file hashes; 1 native seal boundary; 2 scope digests; 504 actual saved block values; terminal scope only, no closure claim')
