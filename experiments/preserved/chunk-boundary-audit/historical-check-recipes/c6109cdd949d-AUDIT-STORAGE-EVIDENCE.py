"""Independent K3r6 trace and raw saved-file integrity audit. No NBT decode/authority claim.
Usage: python AUDIT-STORAGE-EVIDENCE.py K3-stage1-evidence.zip K3-evidence.zip K3r6-WINDOWS.zip
Or --local API-double batch log to verify the sample oracle only.
"""
import base64, hashlib, re, sys, zipfile
from pathlib import Path

def require(v, why):
    if not v: raise ValueError(why)

def sha(b): return hashlib.sha256(b).hexdigest()

def samples(rows):
    maps, summaries, order = {}, {}, []
    for kind, detail in rows:
        if kind == 'STORAGE_CELL':
            label, dim, x, y, z, value = detail.split(';')
            key = dim, int(x), int(y), int(z)
            require(dim == 'minecraft:overworld', 'wrong dimension')
            row = ';'.join([dim, x, y, z, value])
            m = maps.setdefault(label, {})
            require(key not in m, 'duplicate cell')
            m[key] = (base64.b64decode(value, validate=True).decode('utf-8'), row)
        elif kind == 'STORAGE_SAMPLE':
            m = re.fullmatch(r'label=([A-Z_]+); cells=252; sha256=([0-9a-f]{64}); profile=([0-9a-f]{64}); structural=(MATCH|FINGERPRINT_CHANGED)', detail)
            require(m is not None, 'malformed summary')
            label,digest,profile,condition=m.groups();require(label not in summaries,'duplicate summary')
            summaries[label] = digest,profile,condition;order.append(label)
    require(set(maps)==set(summaries), 'sample set mismatch')
    for label,m in maps.items():
        require(len(m)==252,'incomplete declared scope')
        require(sha(''.join(m[k][1]+'\n' for k in sorted(m)).encode())==summaries[label][0],'sample digest mismatch')
    return {k:{cell:v[0] for cell,v in m.items()} for k,m in maps.items()},summaries,order

def compare(first,second):
    a, sa, oa = samples(first);b, sb, ob = samples(second)
    require(oa==['REFERENCE_OPEN'] and ob==['RESTART_OPEN','LIVE_OPEN','LIVE_BLOCKED','ABSENT_BLOCKED','LIVE_BLOCKED_REJOIN'],'wrong sample order')
    require(len({s[1] for s in [*sa.values(),*sb.values()]})==1,'profile digest changed')
    reference=a['REFERENCE_OPEN']; blocked=b['LIVE_BLOCKED']
    require(reference==b['RESTART_OPEN']==b['LIVE_OPEN'],'stored restart differs from actual live reference')
    require(blocked==b['ABSENT_BLOCKED']==b['LIVE_BLOCKED_REJOIN'],'stored blocker differs from actual live reference')
    require(set(reference)==set(blocked) and { (k[1]>>4,k[3]>>4) for k in reference }=={(64,64),(65,64)},'wrong chunk scope')
    changed=[k for k in reference if reference[k]!=blocked[k]]
    require(len(changed)==1 and changed[0][1]==1038 and changed[0][3]==1034 and reference[changed[0]]=='air' and blocked[changed[0]]=='obsidian','wrong blocker delta')
    doors=[v for v in reference.values() if 'oak_door' in v];require(len(doors)==2 and all('open=true' in v for v in doors),'door state not preserved')
    require(sa['REFERENCE_OPEN'][2]==sb['RESTART_OPEN'][2]==sb['LIVE_OPEN'][2]=='MATCH','open classification')
    require(sb['LIVE_BLOCKED'][2]==sb['ABSENT_BLOCKED'][2]==sb['LIVE_BLOCKED_REJOIN'][2]=='FINGERPRINT_CHANGED','blocked classification')
    print('K3_STORAGE_TRACE_PASS; six exact 252-cell samples, same profile, one actual blocker delta; no authority claim')

def read_trace(z, status):
    token=z.read('k3-session.token').decode().strip();ready=z.read('k3-auto-exit.ready').decode().splitlines();require(ready==[token,status],'terminal/session mismatch')
    trace=next(n for n in z.namelist() if n.endswith('events-'+token+'.tsv'))
    rows=[]
    for line in z.read(trace).decode('utf-8-sig').splitlines():
        _,run,kind,detail=line.split('\t',3);require(run==token,'mixed sessions');rows.append((kind,detail))
    require(rows[-1]==('STOP','journal drained'),'missing clean stop')
    require('STATUS='+status in z.read('k3-export-result.log').decode('utf-8-sig'),'bad export status')
    return rows,token

def saved(z,phase):
    manifest=next(n for n in z.namelist() if n.endswith(f'storage-phase{phase}/SHA256-SAVED.txt'))
    prefix=manifest.rsplit('/',1)[0]+'/';names=set()
    for line in z.read(manifest).decode('ascii').splitlines():
        digest,name=line.split('  ',1);require(name not in names and '/' not in name and '\\' not in name,'saved manifest path/duplicate');names.add(name)
        require(sha(z.read(prefix+name))==digest,'saved file hash mismatch')
    require({'level.dat','r.2.2.mca'}<=names,'missing actual save bytes')

if __name__=='__main__':
    if sys.argv[1]=='--local':
        grouped=[[],[]]
        for line in Path(sys.argv[2]).read_text().splitlines():
            if line.startswith(('P1\t','P2\t')):
                phase,kind,detail=line.split('\t',2);grouped[int(phase[1])-1].append((kind,detail))
        compare(*grouped)
    else:
        p1,p2,source=map(Path,sys.argv[1:]);
        with zipfile.ZipFile(p1) as a,zipfile.ZipFile(p2) as b,zipfile.ZipFile(source) as s:
            require(all(z.testzip() is None for z in [a,b,s]),'CRC')
            require(b.read('K3-stage1-evidence.zip')==p1.read_bytes(),'stage1 archive mismatch')
            require(a.read('SHA256-SOURCE.txt')==b.read('SHA256-SOURCE.txt')==s.read('SHA256-SOURCE.txt'),'source manifest mismatch')
            for line in s.read('SHA256-SOURCE.txt').decode().splitlines():
                digest,n=line.split('  ',1);require(sha(s.read(n))==digest,'source hash mismatch')
            first,t1=read_trace(a,'PASS_K3_STORAGE_REFERENCE_SCOPED');second,t2=read_trace(b,'PASS_K3_STORAGE_RESTART_SCOPED');require(t1!=t2,'same session token')
            compare(first,second);saved(a,1);saved(b,2)
            require(b.read('foundation-v1.journal').startswith(a.read('foundation-v1.journal')),'journal byte prefix mismatch')
            print('K3_STORAGE_EXPORT_INTEGRITY_PASS; raw save bytes verified by hash, not decoded; run independent Java journal audit too')
