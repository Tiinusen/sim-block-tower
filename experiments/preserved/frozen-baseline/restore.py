"""Verify/reconstruct inactive historical source, not a product build."""
from pathlib import Path, PurePosixPath
import argparse, base64, hashlib, json
if not __debug__:
    raise SystemExit('Refusing optimized Python: verification requires assertions')
HERE=Path(__file__).resolve().parent
ROOT=HERE.parents[2]
def sha(b):return hashlib.sha256(b).hexdigest()
def read(path):return json.loads(path.read_text(encoding='utf-8'))
def safe(root, rel):
    p=PurePosixPath(rel)
    if p.is_absolute() or not p.parts or '..' in p.parts or '\\' in rel:
        raise ValueError(rel)
    t=(root/rel).resolve()
    if not t.is_relative_to(root.resolve()):raise ValueError(rel)
    return t
def content(row):
    b=base64.b64decode(row['data'],validate=True) if row.get('encoding')=='base64' else safe(ROOT,row['path']).read_bytes()
    if sha(b)!=row['sha256'] or len(b)!=row['bytes']:raise ValueError(row['member'])
    return b
def output_dir(output):
    output=output.resolve();root=(ROOT/'dist/test').resolve()
    if not output.is_relative_to(root) or output==root or any(p.is_symlink() for p in (ROOT/'dist',ROOT/'dist/test')):
        raise ValueError('output must be fresh under dist/test')
    output.mkdir(parents=True,exist_ok=False)
    return output
def verify(path,output=None):
    rows=read(path)['records'];seen=set()
    if output is not None:output=output_dir(output)
    for r in rows:
        n=r['member'];assert n not in seen;seen.add(n);b=content(r)
        if output is not None:
            p=safe(output,n);p.parent.mkdir(parents=True,exist_ok=True);p.write_bytes(b)
    print(f'EXACT_SOURCE_IDENTITY_PASS {len(seen)} members: {path.name}',flush=True)
    return rows
def frozen(output=None):
    rows=verify(HERE/'source-manifest.json',output)
    by={r['member']:r for r in rows}
    checks=content(by['VERIFIERING/SHA256-KALLKOD.txt']).decode('utf-8-sig').splitlines()
    assert len(by)==329 and len(checks)==328
    expected={n:h for h,n in (l.split('  ',1) for l in checks)}
    assert expected=={n:r['sha256'] for n,r in by.items() if n!='VERIFIERING/SHA256-KALLKOD.txt'}
    print('FROZEN_I0.18zk_SOURCE_TRANSFER_PASS; 328 original checksum entries; no product build',flush=True)
    return rows
if __name__=='__main__':
    p=argparse.ArgumentParser(description=__doc__);p.add_argument('--output',type=Path);a=p.parse_args();frozen(a.output)
