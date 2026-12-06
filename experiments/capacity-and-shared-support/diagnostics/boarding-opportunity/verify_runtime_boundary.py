"""Verify actual Root runtime Post accounting using a clean exact candidate
compilation in the full verifier's disposable output. No native execution."""
if not __debug__: raise SystemExit("Assertions required")
from pathlib import Path
import argparse,hashlib,json,os,subprocess
HERE=Path(__file__).resolve().parent
ROOT=HERE.parents[3]
def sha(p):return hashlib.sha256(p.read_bytes()).hexdigest()
def main(out):
    out=out.resolve()
    assert out.parent==(ROOT/'dist/test').resolve() and out.name.startswith('boarding-full-')
    stage=out/'candidate-workspace'
    full=stage/'dist/test/active-foundation/receipt.json'
    r=json.loads(full.read_text())
    assert len(r['results'])==54 and all(x['exit']==0 for x in r['results']) and r['negative_control']['passed']
    recipe=json.loads((HERE/'candidate.json').read_text())['changes']
    inputs={x['path']:x['sha256'] for x in r['inputs']}
    actual={p.relative_to(ROOT).as_posix() for p in (ROOT/'src/main').rglob('*') if p.is_file()}
    actual|={p.relative_to(ROOT).as_posix() for p in (ROOT/'src/test/java/com/simblocktower/foundation').rglob('*.java')}
    assert len(inputs)==177 and set(inputs)==actual
    for path,digest in inputs.items():
        spec=recipe.get(path)
        assert sha(ROOT/path)==(spec['before_sha256'] if spec else digest)
        assert digest==(spec['after_sha256'] if spec else digest) and sha(stage/path)==digest
    root=out/'runtime-boundary-clean';root.mkdir(exist_ok=False)
    dirs=[root/n for n in ('core','tests','extension','empty','tmp')]
    for d in dirs:d.mkdir()
    core,tests,ext,empty,tmp=dirs
    rec={'scope':'real Foundation Root/Driver runtime Post seam, fixture logical operations, native NOT_RUN',
         'full_receipt_sha256':sha(full),'recipe_sha256':sha(HERE/'candidate.json'),
         'extension_sha256':sha(HERE/'runtime-boarding-boundary-test.java.inc'),'runs':[]}
    def call(name,cmd,timeout):
        p=subprocess.run(list(map(str,cmd)),cwd=root,env={**os.environ,'CLASSPATH':''},capture_output=True,text=True,timeout=timeout)
        rec['runs'].append({'name':name,'cmd':list(map(str,cmd)),'exit':p.returncode,'out':p.stdout,'err':p.stderr})
        (root/'receipt.json').write_text(json.dumps(rec,indent=2)+'\n')
        print(name,p.returncode,flush=True)
        if p.returncode:raise SystemExit(p.returncode)
    def compile(name,paths,dest,cp):
        args=root/(name+'.args')
        tokens=['--release','21','-encoding','UTF-8','-proc:none','-cp',str(cp).replace('\\','/'),'-d',dest.as_posix(),*[p.as_posix() for p in paths]]
        assert all('"' not in v and '\n' not in v for v in tokens)
        args.write_text('\n'.join('"'+v+'"' for v in tokens)+'\n')
        call(name,['javac','@'+str(args)],180)
    prod=sorted((stage/'src/main/java/com/simblocktower/foundation').rglob('*.java'))
    current=sorted((stage/'src/test/java/com/simblocktower/foundation').rglob('*.java'))
    assert len(prod)==94 and len(current)==56
    compile('clean-foundation',prod,core,empty)
    compile('clean-tests',current,tests,core)
    original=next(p for p in current if p.name=='LiftFleetSuite.java')
    text=original.read_text(encoding='utf-8')
    insertion='    public static void main(String[] args)throws Exception{'
    old='if(args.length==1&&args[0].equals("demand-dwell")){demandDwell();}'
    assert text.count(insertion)==1 and text.count(old)==1
    text=text.replace(insertion,(HERE/'runtime-boarding-boundary-test.java.inc').read_text(encoding='utf-8')+insertion)
    text=text.replace(old,'if(args.length==1&&args[0].equals("runtime-boarding-boundary")){runtimeBoardingBoundary(dir);}else '+old)
    source=ext/'LiftFleetSuite.java';source.write_text(text,encoding='utf-8')
    rec['derived_test_sha256']=sha(source)
    cp=os.pathsep.join(map(str,(core,tests)))
    compile('clean-extension',[source],ext,cp)
    call('runtime-boarding-boundary',['java','-Djava.io.tmpdir='+str(tmp),'-cp',os.pathsep.join(map(str,(ext,core,tests))),'com.simblocktower.foundation.LiftFleetSuite','runtime-boarding-boundary'],60)
    return 0
if __name__=='__main__':
    p=argparse.ArgumentParser();p.add_argument('--output',type=Path,required=True)
    raise SystemExit(main(p.parse_args().output))
