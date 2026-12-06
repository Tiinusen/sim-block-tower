# Run all 54 original Foundation invocations against the exact four-file
# boarding candidate in a disposable tree. No canonical/frozen source edits.
# The original runner is hash-bound; only its production identity gate and
# receipt label are derived. All test and compatibility bytes remain exact.
if not __debug__: raise SystemExit("Assertions required")
from pathlib import Path
import argparse, hashlib, json, shutil, subprocess, sys
HERE=Path(__file__).resolve().parent
ROOT=HERE.parents[3]
BASE_RUNNER_SHA="3037a99ba89acb1f3fa05ce7e342825a40da7e76e69698dab9a3410d708ebf8c"
RECIPE_SHA="e3ec28d662ba66c35a91e9e55fce529873b77ef72ef0da3e6f367dbc776d3eac"
def sha(raw): return hashlib.sha256(raw).hexdigest()
def replace_once(text,old,new):
    assert text.count(old)==1,old
    return text.replace(old,new,1)
def main(out):
    out=out.absolute()
    parent=ROOT/'dist/test'
    assert out.parent==parent and out.name.startswith('boarding-full-')
    for p in (ROOT/'dist',parent,out):
        assert not p.is_symlink() and not (hasattr(p,'is_junction') and p.is_junction())
        assert not (p.exists() and getattr(p.lstat(),'st_file_attributes',0)&0x400)
    out.mkdir(parents=True,exist_ok=False)
    stage=out/'candidate-workspace';stage.mkdir()
    recipe=(HERE/'candidate.json').read_bytes()
    original=(ROOT/'scripts/run_active_foundation.py').read_bytes()
    assert sha(original)==BASE_RUNNER_SHA and sha(recipe)==RECIPE_SHA
    changes=json.loads(recipe)['changes'];assert len(changes)==4
    shutil.copytree(ROOT/'src',stage/'src')
    base=ROOT/'experiments/preserved/frozen-baseline'
    for name in ['restore.py','source-manifest.json']:
        dest=stage/base.relative_to(ROOT)/name
        dest.parent.mkdir(parents=True,exist_ok=True)
        shutil.copyfile(base/name,dest)
    rows=json.loads((base/'source-manifest.json').read_text())['records']
    historical=0
    for row in rows:
        if row.get('encoding')=='base64':continue
        rel=Path(row['path']); assert not rel.is_absolute() and '..' not in rel.parts and rel.parts[0]=='experiments'
        raw=(ROOT/rel).read_bytes()
        assert sha(raw)==row['sha256'] and len(raw)==row['bytes']
        dest=stage/rel;dest.parent.mkdir(parents=True,exist_ok=True)
        if dest.exists(): assert dest.read_bytes()==raw
        else: dest.write_bytes(raw)
        historical+=1
    for name in ['activation-source-map.json','activation-composition-map.json']:
        dest=stage/'experiments/preserved/foundation-regression'/name
        dest.parent.mkdir(parents=True,exist_ok=True)
        shutil.copyfile(ROOT/dest.relative_to(stage),dest)
    for rel,spec in changes.items():
        p=stage/rel;raw=p.read_bytes()
        assert sha(raw)==spec['before_sha256'] and raw==(ROOT/rel).read_bytes()
        text=raw.decode()
        for old,new in spec['replacements']:text=replace_once(text,old,new)
        raw=text.encode(); assert sha(raw)==spec['after_sha256']; p.write_bytes(raw)
    derived=original.decode()
    derived=replace_once(derived,'def main():','''CANDIDATE = '''+repr(changes)+'''
def expected(path, baseline):
    spec=CANDIDATE.get(path)
    if spec is None:return baseline
    assert spec['before_sha256']==baseline,path
    return spec['after_sha256']

def main():''')
    derived=replace_once(derived,"sha(p)==by[p.relative_to(ROOT).as_posix()]['sha256'] for p in prod","sha(p)==expected(p.relative_to(ROOT).as_posix(),by[p.relative_to(ROOT).as_posix()]['sha256']) for p in prod")
    derived=replace_once(derived,"sha(p)==by['adapter/'+rel]['sha256']","sha(p)==expected(rel,by['adapter/'+rel]['sha256'])")
    derived=replace_once(derived,'Active source Foundation JVM only; native adapter source membership only, native compile NOT_RUN','Exact disposable loaded BOARD rejoin candidate Foundation JVM only; native adapter source membership only, native compile NOT_RUN')
    derived=replace_once(derived,'ACTIVE_FOUNDATION_JVM_PASS; NATIVE_NOT_RUN','CANDIDATE_FOUNDATION_JVM_PASS; NATIVE_NOT_RUN')
    derived_path=stage/'scripts/run_active_foundation.py'
    derived_path.parent.mkdir();derived_path.write_text(derived,encoding='utf-8')
    meta={'scope':'candidate full Foundation, no canonical source mutation','runner_before':BASE_RUNNER_SHA,'runner_derived':sha(derived_path.read_bytes()),'recipe':RECIPE_SHA,'verified_historical_references':historical,'changes':{k:{n:v[n] for n in ('before_sha256','after_sha256')} for k,v in changes.items()}}
    (out/'stage-receipt.json').write_text(json.dumps(meta,indent=2)+'\n')
    proc=subprocess.run([sys.executable,'-B',str(derived_path)],cwd=stage,timeout=900)
    return proc.returncode
if __name__=='__main__':
    p=argparse.ArgumentParser();p.add_argument('--output',type=Path,required=True)
    raise SystemExit(main(p.parse_args().output))
