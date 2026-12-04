"""Check exact historical API doubles, overlay bindings, and retained model sources.
No Minecraft runtime or product-source qualification is inferred.
"""

if not __debug__:
    raise SystemExit('Refusing optimized Python: verification requires assertions')
from pathlib import Path, PurePosixPath
import argparse, hashlib, json, subprocess, tempfile

HERE=Path(__file__).resolve().parent
ROOT=HERE.parents[2]
def sha(b):return hashlib.sha256(b).hexdigest()
def read(path):return json.loads(path.read_text(encoding='utf-8'))
def safe(root, rel):
    p=PurePosixPath(rel)
    if p.is_absolute() or '..' in p.parts or '\\' in rel or not rel:raise ValueError(rel)
    t=(root/rel).resolve()
    if not t.is_relative_to(root.resolve()):raise ValueError(t)
    return t

def audit_bytes(a):
    p=safe(ROOT,a['retained_path']);b=p.read_bytes()
    if a['representation']=='verified git patch':
        assert sha(b)==a['patch_sha256']
        base=safe(ROOT,a['base_path']).read_bytes();assert sha(base)==a['base_sha256']
        with tempfile.TemporaryDirectory() as td:
            target=Path(td)/a['member'];target.write_bytes(base)
            subprocess.run(['git','apply','--no-index','-p2','--whitespace=nowarn',str(p)],cwd=td,check=True,timeout=20)
            b=target.read_bytes()
    else:assert a['representation']=='exact'
    assert sha(b)==a['source_sha256'],a['member']
    return b

def load():
    d=read(HERE/'source-pool.json');assert d['format']=='sbt-exact-api-double-source-pool-v1'
    sources=[];assert len(set(d['paths']))==len(d['paths'])
    for h,n,ar,mp,ids in d['records']:
        raw=''.join(d['lines'][i] for i in ids).encode('utf-8');assert sha(raw)==h and len(raw)==n
        sources.append(raw)
    assert len({r[0] for r in d['records']})==len(sources)
    sets={a:{d['paths'][p]:i for p,i in pairs} for a,pairs in d['archive_sets']}
    for i,rec in enumerate(d['records']):assert sets[rec[2]][d['paths'][rec[3]]]==i
    for name,p in d['profiles'].items():
        merged={}
        for j,a in enumerate(p['ordered_overlays']):
            prefix='LOCAL/stubs/' if j==0 else 'PATCH/stubs/'
            for k,v in sets.get(a,{}).items():
                if k.startswith(prefix):merged[k.removeprefix(prefix)]=v
        assert merged=={d['paths'][k]:v for k,v in p['fixture_paths']},name
        assert len({a['member'] for a in p['audits']})==len(p['audits'])
        for a in p['audits']:audit_bytes(a)
    t=d['standalone_test'];b=safe(ROOT,t['path']).read_bytes();assert sha(b)==t['sha256'] and len(b)==t['bytes']
    manifest=read(HERE/'zk-java-inputs.json')
    assert len({a['path'] for a in manifest['inputs']})==255
    frozen={a['member']:a for a in read(ROOT/'experiments/preserved/frozen-baseline/source-manifest.json')['records']}
    for a in [*manifest['inputs'],*manifest['audit_inputs']]:
        if a.get('role')=='deferred-main':
            row=frozen[a['path']];raw=safe(ROOT,row['path']).read_bytes()
            assert sha(raw)==a['sha256'] and len(raw)==a['bytes'],a['path']
            continue
        raw=safe(ROOT,a['retained_path']).read_bytes();assert sha(raw)==a['sha256'] and len(raw)==a['bytes'],a['path']
    assert sum(a['role']=='deferred-main' for a in manifest['inputs'])==116
    print(f'API_DOUBLE_FIDELITY_PASS {len(sources)} exact sources, {sum(len(s) for s in sources)} bytes, {sum(len(m) for m in sets.values())} archived path bindings, {len(d["profiles"])} exact overlay profiles; NOT_NATIVE_PROOF')
    return d,sources

def materialize(profile, output):
    d,src=load();p=d['profiles'][profile];output=output.resolve()
    # Never overwrite existing sources or evidence.
    output.mkdir(parents=True,exist_ok=False)
    for k,v in p['fixture_paths']:
        target=safe(output/'stubs',d['paths'][k]);target.parent.mkdir(parents=True,exist_ok=True);target.write_bytes(src[v])
    for a in p['audits']:
        target=safe(output/'audits',a['member']);target.parent.mkdir(parents=True,exist_ok=True);target.write_bytes(audit_bytes(a))
    return p

if __name__=='__main__':
    ap=argparse.ArgumentParser(description=__doc__);ap.add_argument('--profile');ap.add_argument('--output',type=Path);args=ap.parse_args()
    if args.profile:
        if not args.output:ap.error('--output is required for materialization')
        # The CLI is only allowed to emit disposable files under the workspace's dist/test.
        assert args.output.resolve().is_relative_to((ROOT/'dist/test').resolve())
        materialize(args.profile,args.output)
    else:load()
