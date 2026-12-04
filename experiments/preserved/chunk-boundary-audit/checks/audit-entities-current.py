"""Independent terminal entity-region audit; no claim about historical position or custody."""
import pathlib,uuid,zlib,re,sys
from region_decoder import NBT,need
root=pathlib.Path(sys.argv[1]); trace=(root/'trace.tsv').read_text().splitlines();events={}
for row in trace:
 _,_,kind,detail=row.split('\t',3)
 if kind.startswith('AUTH_') or kind in ('COMPLETE','STOP'):
  need(kind not in events or kind=='AUTH_DUE','duplicate witness');events.setdefault(kind,[]).append(detail)
marker=re.search(r'uuid=([0-9a-f-]+)',events['AUTH_ENTITY_STORAGE'][0]).group(1)
need(all(marker in events[k][0] for k in ('AUTH_ENTITY_MARKER','AUTH_ENTITY_REJOIN')),'identity mismatch')
wait=events['AUTH_BODY_WAIT'][0];need(re.search(r'^actual WAIT_BODY; preflight waits=([0-9]+); actual refusals=0; original writes=0;',wait) is not None and int(re.search(r'preflight waits=([0-9]+)',wait).group(1))>=16,'body refusal missing');fixture=re.search(r'fixture blocker=([0-9a-f-]+)',wait).group(1);blockers=set(re.search(r'blockers=\[([^]]+)\]',wait).group(1).split(', '));need(len(blockers)>=1 and fixture in blockers,'blocker witness mismatch');need(events['AUTH_BODY_CLEARED']==['only identified fixture items relocated; no body exclusion; no writes'],'fixture cleanup witness');need(events['AUTH_FIRST_ACTUAL_INPUT']==['condition=BLOCKED; after committed physical release'],'actual input order');need(events['AUTH_DUE'][0].startswith('period=1; A=1000; B=1000; writes=0;') and events['AUTH_DUE'][1].startswith('period=2; A=2000; B=1000; writes=2;'),'rent trace');need(events['COMPLETE'][0].startswith('PASS_K3_BOUNDARY_ENTITY_STORAGE_SCOPED;') and events['STOP']==['journal drained'],'terminal trace');keys=list(events);need(keys.index('AUTH_BODY_WAIT')<keys.index('AUTH_BODY_CLEARED')<keys.index('AUTH_EXPOSURE_FENCE')<keys.index('AUTH_BARRIER_RELEASE')<keys.index('AUTH_FIRST_ACTUAL_INPUT'),'order');r=(root/'phase1/entities-r.6.2.mca').read_bytes();records={}
for cx in (192,193):
 i=4*(cx%32+32*(64%32));p=int.from_bytes(r[i:i+3],'big')*4096;extent=r[i+3]*4096;need(p>=8192 and p+extent<=len(r),'region extent');n=int.from_bytes(r[p:p+4],'big');need(1<n<=extent-4 and r[p+4]==2,'compression/size');obj=NBT(zlib.decompress(r[p+5:p+4+n])).root();need(list(obj['Position'])==[cx,64],'entity chunk position');
 for e in obj['Entities']:
  ident=str(uuid.UUID(int=sum((v&0xffffffff)<<(96-32*i) for i,v in enumerate(e['UUID']))));need(ident not in records,'duplicate UUID');records[ident]=e;print('entity',e['id'],ident,'pos',e['Pos'],'item',e.get('Item'))
need(records[marker]['id']=='minecraft:armor_stand','marker type');need(all(records[b]['id']=='minecraft:item' and records[b]['Item']=={'count':1,'id':'minecraft:oak_planks'} for b in blockers),'fixture items not preserved');extras=set(records)-(blockers|{marker});print('ADDITIONAL_SAVED_ENTITIES', sorted(extras));print('RAW_ENTITY_AND_TRACE_SCOPED_PASS; marker and trace-identified blocker UUIDs persisted; additional entity identity not trace-correlated; no claim of complete entity inventory or historical location')
