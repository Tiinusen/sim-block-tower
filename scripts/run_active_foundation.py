"""Clean active Foundation regression, never a native build or product jar."""
from pathlib import Path
import argparse, hashlib, json, os, re, shutil, subprocess, sys
if not __debug__: raise SystemExit('Refusing optimized Python')
ROOT=Path(__file__).resolve().parents[1]
BASE=ROOT/'experiments/preserved/frozen-baseline'
sys.path.insert(0,str(BASE))
from restore import frozen, content

def sha(p): return hashlib.sha256(p.read_bytes()).hexdigest()
def run(cmd,cwd,timeout=180):
    try:
        p=subprocess.run(list(map(str,cmd)),cwd=cwd,env={**os.environ,'CLASSPATH':''},capture_output=True,text=True,encoding="utf-8",errors="replace",timeout=timeout)
        return {'command':list(map(str,cmd)),'exit':p.returncode,'out':p.stdout,'err':p.stderr}
    except subprocess.TimeoutExpired as e:
        return {'command':list(map(str,cmd)),'exit':None,'out':(e.stdout or b'').decode(errors='replace'),'err':'TIMEOUT '+(e.stderr or b'').decode(errors='replace')}

def main():
    rows=frozen(); by={r['member']:r for r in rows}
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--output', type=Path, help='Fresh run-specific output beneath dist/test')
    args=parser.parse_args()
    out=args.output.absolute() if args.output else ROOT/'dist/test/active-foundation'
    assert out.parent==ROOT/'dist/test' and out.name.startswith('active-foundation'), 'Unsafe active Foundation output'
    if args.output and out.exists(): raise SystemExit('Refusing existing per-run Foundation output')
    for p in (ROOT/'dist',ROOT/'dist/test',out):
        if p.is_symlink() or (hasattr(p,'is_junction') and p.is_junction()) or (os.name=='nt' and p.exists() and getattr(p.lstat(),'st_file_attributes',0)&0x400): raise SystemExit(f'Redirected output: {p}')
    if out.exists(): shutil.rmtree(out)
    out.mkdir(parents=True)
    for r in rows:
        if r['member'].startswith('VERIFIERING/compatibility/'):
            p=out/r['member']; p.parent.mkdir(parents=True,exist_ok=True); p.write_bytes(content(r))
    src=ROOT/'src/main/java'; foundation=src/'com/simblocktower/foundation'
    tests=ROOT/'src/test/java/com/simblocktower/foundation'
    prod=sorted(foundation.rglob('*.java')); test=sorted(tests.rglob('*.java'))
    adapters=sorted((src/'com/simblocktower/neoforge').rglob('*.java'))
    resources=sorted(p for p in (ROOT/'src/main/resources').rglob('*') if p.is_file())
    additions={r['path']:r['sha256'] for r in json.loads((ROOT/'experiments/preserved/foundation-regression/activation-composition-map.json').read_text())['additions']}
    assert set(additions)=={'src/main/java/com/simblocktower/neoforge/SimBlockTower.java','src/main/resources/META-INF/neoforge.mods.toml'}
    for path, digest in additions.items(): assert sha(ROOT/path)==digest,path
    # Membership is separate from target compilation: no adapter classes on JVM classpath.
    for prefix, paths in [('src/main/java/',prod),('src/test/java/',test),('adapter/src/main/java/',adapters),('adapter/src/main/resources/',resources)]:
        wanted={n.removeprefix('adapter/') for n in by if n.startswith(prefix)}
        assert wanted=={p.relative_to(ROOT).as_posix() for p in paths if p.relative_to(ROOT).as_posix() not in additions},prefix
    assert set(src.rglob('*.java'))==set(prod+adapters)
    assert len(prod)==94 and len(test)==56 and len(adapters)==23 and len(resources)==4
    assert all(sha(p)==by[p.relative_to(ROOT).as_posix()]['sha256'] for p in prod)
    mapped={r['path']:r['active_sha256'] for r in json.loads((ROOT/'experiments/preserved/foundation-regression/activation-source-map.json').read_text())['members']}
    for p in test: assert sha(p)==mapped[p.relative_to(ROOT).as_posix()],p
    for p in adapters+resources:
        rel=p.relative_to(ROOT).as_posix()
        if rel not in additions: assert sha(p)==by['adapter/'+rel]['sha256']
    classes=out/'foundation-classes'; tc=out/'test-classes'; empty=out/'empty-classpath'; tmp=out/'tmp'
    for p in (classes,tc,empty,tmp): p.mkdir()
    receipt={'boundary':'Active source Foundation JVM only; native adapter source membership only, native compile NOT_RUN','runtime':run(['java','-version'],out),'javac':run(['javac','-version'],out),'inputs':[{'path':p.relative_to(ROOT).as_posix(),'sha256':sha(p)} for p in prod+test+adapters+resources],'compile':[],'results':[]}
    def save(): (out/'receipt.json').write_text(json.dumps(receipt,indent=2)+'\n')
    def compile(files,dest,cp):
        # javac supports argument files; use slash paths and quote each argument to stay under Windows command-line limits.
        argfile=out/('javac-'+dest.name+'.args')
        tokens=['--release','21','-encoding','UTF-8','-proc:none','-classpath',str(cp).replace('\\','/'),'-d',dest.as_posix(),*[p.as_posix() for p in files]]
        argfile.write_text('\n'.join('\"'+v.replace('\"','\\\"')+'\"' for v in tokens)+'\n',encoding='utf-8')
        result=run(['javac','@'+str(argfile)],out)
        result['argfile_tokens']=tokens
        return result
    for files,dest,cp in [(prod,classes,empty),(test,tc,classes)]:
        result=compile(files,dest,cp); receipt['compile'].append(result); save()
        if result['exit']!=0: raise SystemExit(result['err'])
    runner=content(by['KOR-RENA-TESTER.sh']).decode()
    names=re.findall(r'^java -cp "\$build/classes" (com\.simblocktower\.foundation\.\w+)$',runner,re.M)
    assert len(names)==54 and len(set(names))==54
    cp=os.pathsep.join(map(str,(classes,tc)))
    java=['java','-Djava.io.tmpdir='+str(tmp),'-cp',cp]
    for name in names:
        args=[str(src),str(classes)] if name.endswith('.ArchitectureGate') else [str(foundation)] if name.endswith('.SourceMetrics') else []
        r=run([*java,name,*args],out); r['suite']=name; receipt['results'].append(r); save()
        print(name.rsplit('.',1)[1],r['exit'],flush=True)
    # Negative control: introduce a compiled Foundation -> test-only class edge in a disposable copy.
    ns=out/'negative-src'; nc=out/'negative-classes'; nc.mkdir(); shutil.copytree(src,ns)
    target=ns/'com/simblocktower/foundation/SimulationManifest.java'; orig=target.read_text(); i=orig.rfind('}'); target.write_text(orig[:i]+'\n    private static com.simblocktower.foundation.ArchitectureGate forbiddenTestDependency;\n'+orig[i:])
    shutil.copytree(classes,nc,dirs_exist_ok=True)
    negative_compile=compile([target],nc,cp)
    neg=run([*java,'com.simblocktower.foundation.ArchitectureGate',ns,nc],out) if negative_compile['exit']==0 else None
    passed=bool(neg and neg['exit'] not in (0,None) and 'external/test dependency' in neg['err'] and 'ArchitectureGate' in neg['err'])
    receipt['negative_control']={'compile':negative_compile,'result':neg,'passed':passed}; save()
    print('negative control',passed,flush=True)
    if not passed or any(r['exit']!=0 for r in receipt['results']): raise SystemExit(1)
    print('ACTIVE_FOUNDATION_JVM_PASS; NATIVE_NOT_RUN',flush=True)
if __name__=='__main__': main()
