"""Replay selected exact I0.18zk local models, using verified inactive frozen source by default.
No archives or Minecraft dependencies are consumed. Never modifies source or retained evidence.
The inactive source transfer is not a product build.
"""

if not __debug__:
    raise SystemExit('Refusing optimized Python: verification requires assertions')
from pathlib import Path
import argparse, os, shutil, subprocess
from check_fixture_pool import HERE, ROOT, materialize, read, safe, sha

def run_models(main, output):
    root=(ROOT/'dist/test').resolve()
    if (ROOT/'dist').is_symlink() or (ROOT/'dist/test').is_symlink() or not output.resolve().is_relative_to(root):
        raise ValueError('output must be under disposable dist/test')
    output=output.resolve()
    if main is not None and (main.resolve().is_relative_to(output) or output.is_relative_to(main.resolve())):
        raise ValueError('source and output must be separate')
    output.mkdir(parents=True,exist_ok=False)
    k=output/'KALLKOD';k.mkdir()
    manifest=read(HERE/'zk-java-inputs.json')
    frozen={r['member']:r for r in read(ROOT/'experiments/preserved/frozen-baseline/source-manifest.json')['records']}
    for row in manifest['inputs']:
        if row['role']=='deferred-main':
            src=safe(main,row['path']) if main is not None else safe(ROOT,frozen[row['path']]['path'])
        else:
            src=safe(ROOT,row['retained_path'])
        b=src.read_bytes();assert sha(b)==row['sha256'] and len(b)==row['bytes'],src
        dst=safe(k,row['path']);dst.parent.mkdir(parents=True,exist_ok=True);dst.write_bytes(b)
    p=materialize('I0.18zk',output/'fixture')
    f=output/'fixture';core=output/'core';ad=output/'adapter';core.mkdir();ad.mkdir()
    def run(args):
        subprocess.run(list(map(str,args)),cwd=k,check=True,timeout=180)
    run(['javac','--release','21','-d',core,*sorted((k/'src').rglob('*.java'))])
    paths=[k/n for n in p['adapter_source_paths']]
    paths+=sorted((k/'adapter/src/main/java').rglob('*.java'))+sorted((f/'stubs').rglob('*.java'))+sorted((f/'audits').glob('*Audit.java'))
    paths.append(k/'adapter/src/continuityprobe/test/com/simblocktower/foundation/OperationalAuthorityJournalAudit.java')
    run(['javac','--release','21','-cp',core,'-d',ad,*dict.fromkeys(paths),*sorted((k/'adapter/src/transportprobe/java').rglob('*.java'))])
    audits=[]
    for a in manifest['audit_inputs']:
        src=safe(ROOT,a['retained_path']);b=src.read_bytes();assert sha(b)==a['sha256'] and len(b)==a['bytes'];audits.append(src)
    run(['javac','--release','21','-cp',core,'-d',core,*audits])
    cp=os.pathsep.join(map(str,(core,ad)))
    journal=output/'shared-floor.journal';run(['java','-cp',cp,'com.simblocktower.k3.SharedFloorCompositionAudit',journal]);copy=output/'floor-audit.journal';shutil.copyfile(journal,copy);run(['java','-cp',core,'SharedFloorJournalAudit',copy])
    trace=output/'capacity.tsv';run(['java','-Dsbt.model.armedAckDelay=2','-cp',cp,'com.simblocktower.transportprobe.CapacityCompositionAudit',trace]);copy=output/'capacity-audit.journal';shutil.copyfile(Path(str(trace)+'.journal'),copy);run(['java','-cp',core,'CapacityJournalAudit',copy,trace])
    print('ZK_POSITIVE_MODEL_REPLAY_PASS; exact historical source, local API model only; not a new native run or negative-control comparison')

if __name__=='__main__':
    ap=argparse.ArgumentParser(description=__doc__);ap.add_argument('--main-source-root',type=Path);ap.add_argument('--output',type=Path,required=True);a=ap.parse_args();run_models(a.main_source_root.resolve() if a.main_source_root else None,a.output)
