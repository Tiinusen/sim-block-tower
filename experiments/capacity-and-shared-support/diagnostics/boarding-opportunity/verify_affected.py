"""Run original affected Foundation suites plus a focused test-only extension.
The candidate must already be compiled by the sibling run.py in a fresh output.
No active source or frozen test is modified."""
from pathlib import Path
import argparse,hashlib,json,os,subprocess,sys
HERE=Path(__file__).resolve().parent
ROOT=HERE.parents[3]
def sha(p):return hashlib.sha256(p.read_bytes()).hexdigest()
def main(out):
    out=out.resolve()
    assert out.is_relative_to((ROOT/'dist/test').resolve())
    core=out/'clean-foundation';receipt=json.loads((out/'receipt.json').read_text())
    assert receipt['candidate_recipe']==sha(HERE/'candidate.json')
    assert all(r['exit']==0 for r in receipt['runs'] if r['name'].endswith('compile'))
    for row in receipt['inputs']:
        if row['source'].startswith('src/main/'):
            assert sha(out/'KALLKOD'/row['path'])==row['sha256']
    tests=sorted((ROOT/'src/test/java/com/simblocktower/foundation').rglob('*.java'))
    baseline=json.loads((ROOT/'experiments/preserved/foundation-regression/activation-source-map.json').read_text())['members']
    known={r['path']:r['active_sha256'] for r in baseline if r['path'].startswith('src/test/java/')}
    assert len(tests)==56 and set(known)=={p.relative_to(ROOT).as_posix() for p in tests}
    assert all(sha(ROOT/p)==d for p,d in known.items())
    core.mkdir()
    tc=out/'clean-affected-tests';tc.mkdir()
    ext=out/'clean-extended';ext.mkdir()
    tmp=out/'clean-affected-tmp';tmp.mkdir()
    work=out/'KALLKOD'
    sys.dont_write_bytecode=True
    sys.path.insert(0,str(ROOT/'experiments/preserved/frozen-baseline'))
    from restore import frozen,content
    for row in frozen():
        if not row['member'].startswith('VERIFIERING/compatibility/'):continue
        dst=work/row['member'];raw=content(row)
        assert hashlib.sha256(raw).hexdigest()==row['sha256']
        if dst.exists():assert dst.read_bytes()==raw
        else:dst.parent.mkdir(parents=True,exist_ok=True);dst.write_bytes(raw)
    # The historical model's core output also includes historical test classes.
    # Never use it to qualify the current Foundation regression.
    foundation=sorted((work/'src/main/java/com/simblocktower/foundation').rglob('*.java'))
    assert len(foundation)==94
    assert {p.relative_to(work).as_posix() for p in foundation}=={p.relative_to(ROOT).as_posix() for p in (ROOT/'src/main/java/com/simblocktower/foundation').rglob('*.java')}
    empty=out/'clean-empty-classpath';empty.mkdir()
    rec={'scope':'clean candidate Foundation only, separate current original tests and one derived test-only extension; native NOT_RUN','candidate_receipt_sha256':sha(out/'receipt.json'),'test_inputs':known,'runs':[]}
    def call(name,cmd,timeout):
        try:
            p=subprocess.run(list(map(str,cmd)),cwd=work,env={**os.environ,'CLASSPATH':''},capture_output=True,text=True,timeout=timeout)
            result={'exit':p.returncode,'out':p.stdout,'err':p.stderr}
        except subprocess.TimeoutExpired as e:
            result={'exit':None,'out':(e.stdout or b'').decode(errors='replace'),'err':'TIMEOUT '+(e.stderr or b'').decode(errors='replace')}
        rec['runs'].append({'name':name,'cmd':list(map(str,cmd)),**result})
        (out/'affected-receipt.json').write_text(json.dumps(rec,indent=2)+'\n')
        print(name,result['exit'],flush=True)
        return result['exit']
    def compile(name,paths,dest,cp):
        args=out/(name+'.args')
        tokens=['--release','21','-encoding','UTF-8','-proc:none','-cp',str(cp).replace('\\','/'),'-d',dest.as_posix(),*[p.as_posix() for p in paths]]
        assert all('"' not in v and '\n' not in v for v in tokens)
        args.write_text('\n'.join('"'+v+'"' for v in tokens)+'\n')
        return call(name,['javac','@'+str(args)],180)
    if compile('foundation-compile',foundation,core,empty)!=0:return 1
    if compile('test-compile',tests,tc,core)!=0:return 1
    cp=os.pathsep.join(map(str,(core,tc)))
    java=['java','-Djava.io.tmpdir='+str(tmp),'-cp',cp]
    for name in ('LiftFleetSuite','LiftAutomationSuite','TransportRecoverySuite','DriverRecoverySuite','CheckpointRetentionSuite','ArchitectureGate','SourceMetrics'):
        args=[str(out/'KALLKOD/src/main/java'),str(core)] if name=='ArchitectureGate' else [str(out/'KALLKOD/src/main/java/com/simblocktower/foundation')] if name=='SourceMetrics' else []
        call(name,[*java,'com.simblocktower.foundation.'+name,*args],180)
    # Derive from exact existing harness, retain its original assertions.
    original=next(p for p in tests if p.name=='LiftFleetSuite.java')
    text=original.read_text(); insertion='    public static void main(String[] args)throws Exception{'
    assert text.count(insertion)==1
    text=text.replace(insertion,(HERE/'opportunity-window-test.java.inc').read_text()+insertion)
    old='if(args.length==1&&args[0].equals("demand-dwell")){demandDwell();}'
    assert text.count(old)==1
    text=text.replace(old,'if(args.length==1&&args[0].equals("opportunity")){opportunityWindow(dir);}else '+old)
    source=ext/'LiftFleetSuite.java';source.write_text(text)
    rec['derived_test_sha256']=sha(source);rec['test_extension_sha256']=sha(HERE/'opportunity-window-test.java.inc')
    if call('extension-compile',['javac','--release','21','-cp',cp,'-d',ext,source],60)!=0:return 1
    call('opportunity-window',['java','-Djava.io.tmpdir='+str(tmp),'-cp',os.pathsep.join(map(str,(ext,core,tc))),'com.simblocktower.foundation.LiftFleetSuite','opportunity'],60)
    return 0 if all(r['exit']==0 for r in rec['runs']) else 1
if __name__=='__main__':
    p=argparse.ArgumentParser();p.add_argument('--output',type=Path,required=True)
    raise SystemExit(main(p.parse_args().output))
