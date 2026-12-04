"""Independently derive the two K3r10d journal-sealed room scopes and compare raw NBT."""
from pathlib import Path
import argparse, gzip, hashlib, struct, subprocess, sys, zlib
HERE=Path(__file__).resolve().parent
ROOT=HERE.parents[4]
sys.path[:0]=[str(ROOT/'experiments/preserved/frozen-baseline'),str(HERE.parent)]
from replay_support import prepare, compile_core, replay
from restore import sha
from region_decoder import NBT, block
def run(output):
    output,trace,journal,rows,oracles,witnesses=prepare(HERE,output)
    classes=compile_core(output,[oracles['SealScopeAudit.java'],oracles['OperationalAuthorityJournalAudit.java']])
    j=output/'journal-copy';j.write_bytes(journal.read_bytes());original=j.read_bytes()
    result=subprocess.run(['java','-cp',str(classes),'com.simblocktower.foundation.OperationalAuthorityJournalAudit','--preflight-wait',str(j)],check=True,capture_output=True,text=True,timeout=90)
    assert 'PREFLIGHT_WAIT_JOURNAL_PASS' in result.stdout and 'MATERIALIZATION_BARRIER_JOURNAL_PASS' in result.stdout
    print(result.stdout.strip(),flush=True)
    scope=subprocess.run(['java','-cp',str(classes),'SealScopeAudit',str(j)],check=True,capture_output=True,text=True,timeout=90).stdout
    assert j.read_bytes()==original and journal.read_bytes()==original
    (output/'derived-scope.tsv').write_text(scope,encoding='utf-8')
    seals=[];profiles={};cells={}
    for line in scope.splitlines():
        kind,*f=line.split('\t')
        if kind=='SEAL':seals.append(f)
        elif kind=='PROFILE':
            assert f[1] not in profiles;profiles[f[1]]=f[0]
        elif kind=='CELL':cells.setdefault(f[0],[]).append((f[1],*map(int,f[2:])))
        else:raise ValueError(line)
    chunks={};entity_payload={};marker=None
    for row,p,b in witnesses:
        if row.get('type')=='block':
            c=NBT(zlib.decompress(b)).root();k=tuple(row['chunk'])
            assert k not in chunks and (c['xPos'],c['zPos'])==k and c['Status']=='minecraft:full';chunks[k]=c
        elif row.get('type')=='entity':
            c=NBT(zlib.decompress(b)).root();k=tuple(row['chunk'])
            assert tuple(c['Position'])==k and len(c['Entities'])==row['entity_count'] and k not in entity_payload;entity_payload[k]=b
        elif p.name=='world_identity.dat':marker=NBT(gzip.decompress(b)).root()
        else:raise ValueError(row)
    parts=marker['data']['binding'].split(';');evidence=dict(row.split('=') for row in parts[4:])
    assert len(evidence)==len(parts)-4==2 and sha(''.join(f'{k}={evidence[k]}\n' for k in sorted(evidence)).encode())==parts[3]
    assert parts[:4]==seals[-1] and set(cells)==set(profiles)==set(evidence)
    for k in sorted(cells):
        assert len(cells[k])==len(set(cells[k]))==252
        digest=hashlib.sha256()
        for dim,x,y,z in sorted(cells[k]):
            assert dim=='minecraft:overworld';fp=block(chunks[x//16,z//16],x,y,z)
            for v in (dim,str(x),str(y),str(z),fp):
                b=v.encode();digest.update(struct.pack('>I',len(b)));digest.update(b)
        assert digest.hexdigest()==evidence[k]
        print('DERIVED_SCOPE_DIGEST_MATCH',k,252,flush=True)
    # Original entity oracle on an explicitly sparse synthetic region envelope.
    assert set(entity_payload)=={(192,64),(193,64)}
    region=bytearray(8192)
    for (cx,cz),payload in sorted(entity_payload.items()):
        index=4*(cx%32+32*(cz%32));start=len(region)//4096
        data=struct.pack('>I',len(payload)+1)+b'\x02'+payload
        extent=(len(data)+4095)//4096;assert 0<extent<256
        region[index:index+4]=start.to_bytes(3,'big')+bytes([extent]);region.extend(data+b'\0'*(extent*4096-len(data)))
    phase=output/'phase1';phase.mkdir();(phase/'entities-r.6.2.mca').write_bytes(region)
    (output/'trace.tsv').write_text(trace.read_text(encoding='utf-8-sig'),encoding='utf-8')
    p=subprocess.run([sys.executable,'-B',str(oracles['audit-entities-current.py']),str(output)],check=True,capture_output=True,text=True,timeout=30)
    assert 'RAW_ENTITY_AND_TRACE_SCOPED_PASS' in p.stdout and 'f68140d4-d05a-486c-9c63-88095f2aacba' in p.stdout
    print(p.stdout.strip(),flush=True)
    assert journal.read_bytes()==original
    print('K3R10D_INDEPENDENT_JOURNAL_TO_RAW_NBT_PASS 504 derived scoped cells, two sealed profile digests; original marker and blocker; extra entity uncorrelated; not whole-region hash or G-U0 acceptance',flush=True)
if __name__=='__main__':
    p=argparse.ArgumentParser(description=__doc__);p.add_argument('--output',type=Path,required=True);a=p.parse_args();run(a.output)
