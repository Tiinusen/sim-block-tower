"""Run selected historical falsification recipes with exact source profiles, local only."""
from pathlib import Path
import argparse, os, re, shutil, subprocess, sys
HERE=Path(__file__).resolve().parent
FIX=HERE.parent
ROOT=HERE.parents[3]
sys.path[:0]=[str(FIX),str(ROOT/'experiments/preserved/frozen-baseline')]
from check_fixture_pool import materialize
from restore import frozen, verify, content, read, sha, safe, output_dir
def run(args,cwd,timeout=180):
    p=subprocess.run(list(map(str,args)),cwd=cwd,capture_output=True,text=True,timeout=timeout)
    if p.returncode:raise RuntimeError(f'{p.returncode}: {p.stdout[-3000:]} {p.stderr[-3000:]}')
    print(p.stdout.strip(),flush=True)
    return p
def cp(*parts):return os.pathsep.join(map(str,parts))
def build(profile,target):
    target.mkdir()
    k=target/'KALLKOD';frozen(k)
    if profile!='I0.18zk':
        manifest=HERE/'zi-source-manifest.json' if profile=='I0.18zi' else ROOT/'experiments/capacity-and-shared-support/checks/zj-independent/tested-source-manifest.json'
        for row in verify(manifest):
            n=row['member']
            if not n.startswith('src/main/java/com/simblocktower/') or not n.endswith('.java'):continue
            category=n.split('/')[5]
            rel={'foundation':n,'neoforge':'adapter/'+n,'transportprobe':n.replace('src/main/java','adapter/src/transportprobe/java',1)}[category]
            p=safe(k,rel);assert p.is_file();p.write_bytes(content(row))
    f=target/'fixture';profile_data=materialize(profile,f)
    core=target/'core';ad=target/'adapter';core.mkdir();ad.mkdir()
    # Later unrelated test requires a ZK-only delegatedLiftWakes API.
    sources=sorted(p for p in (k/'src').rglob('*.java') if profile=='I0.18zk' or p.name!='TransportRecoverySuite.java')
    run(['javac','--release','21','-encoding','UTF-8','-d',core,*sources],k)
    paths=[k/n for n in profile_data['adapter_source_paths']]
    paths+=sorted((k/'adapter/src/main/java').rglob('*.java'))+sorted((f/'stubs').rglob('*.java'))+sorted((f/'audits').glob('*Audit.java'))
    paths.append(k/'adapter/src/continuityprobe/test/com/simblocktower/foundation/OperationalAuthorityJournalAudit.java')
    run(['javac','--release','21','-encoding','UTF-8','-cp',core,'-d',ad,*dict.fromkeys(paths),*sorted((k/'adapter/src/transportprobe/java').rglob('*.java'))],k)
    return k,core,ad
def negative(records,target,k,core,ad,names):
    target.mkdir();classes=target/'classes';classes.mkdir();paths=[]
    for name in names:
        row=next(r for r in records if r['member']=='NEGATIVE/'+name+'.java')
        p=target/(name+'.java');p.write_bytes(content(row));paths.append(p)
    run(['javac','--release','21','-encoding','UTF-8','-cp',cp(core,ad),'-d',classes,*paths],k)
    return classes
def expect(args,k,output,stderr_need,stdout_need=()):
    p=subprocess.run(list(map(str,args)),cwd=k,text=True,capture_output=True,timeout=120)
    output.write_text(p.stdout+p.stderr,encoding='utf-8')
    assert p.returncode!=0 and all(t in p.stderr for t in stderr_need) and all(t in p.stdout for t in stdout_need),(p.returncode,p.stdout[-3000:],p.stderr[-3000:])
    print('EXPECTED_NEGATIVE_REPRODUCED',output.name,flush=True)
def main(output,selection):
    output=output_dir(output)
    records=verify(HERE/'source-manifest.json')
    for row in read(HERE/'recipe-manifest.json')['records']:content(row)
    if selection=='pair-bootstrap':
        k,core,ad=build('I0.18zi',output/'zi')
        neg=negative(records,output/'pair-negative',k,core,ad,['NativeStationPresence','PersonRegistry'])
        expect(['java','-cp',cp(neg,core,ad),'com.simblocktower.k3.NativeSharedCapacityAudit'],k,output/'pair-before.txt',['journal unavailable or commit pending','NativeStationPresence.confirmedPairBody'])
        run(['java','-cp',cp(core,ad),'com.simblocktower.k3.NativeSharedCapacityAudit',output/'pair-after.journal'],k)
        neg=negative(records,output/'bootstrap-negative',k,core,ad,['TransportInputStress'])
        expect(['java','-cp',cp(neg,core,ad),'com.simblocktower.transportprobe.TransportClientBootstrapAudit','true'],k,output/'bootstrap-before.txt',['first frame did not traverse configured client endpoint; transport=null capacity=null'])
        for switches,expected in [([],True),(['-Dsbt.test.transport=true'],True),(['-Dsbt.test.transport=false'],False),(['-Dsbt.test.transport=false','-Dsbt.test.capacity=true'],True)]:
            run(['java',*switches,'-cp',cp(core,ad),'com.simblocktower.transportprobe.TransportClientBootstrapAudit',str(expected).lower()],k)
    elif selection=='door':
        k,core,ad=build('I0.18zj',output/'zj')
        neg=negative(records,output/'door-negative',k,core,ad,['NativeLiftAccess','NativeMovementController'])
        expect(['java','-cp',cp(neg,core,ad),'com.simblocktower.transportprobe.CapacityCompositionAudit',output/'door-before.tsv'],k,output/'door-before.txt',['departure without full mixed occupancy'],['MODEL_DOOR_LIP_BLOCKED'])
        run(['java','-cp',cp(core,ad),'com.simblocktower.transportprobe.CapacityCompositionAudit',output/'door-after.tsv'],k)
    elif selection=='driver':
        k,core,ad=build('I0.18zk',output/'zk')
        neg=negative(records,output/'driver-negative',k,core,ad,['SimulationDriver'])
        audit=ROOT/'experiments/capacity-and-shared-support/checks/CapacityJournalAudit.java'
        m=read(audit.parent/'zj-independent/replay-manifest.json')
        assert sha(audit.read_bytes())==next(r['sha256'] for r in m['oracles'] if r['member']==audit.name)
        run(['javac','--release','21','-cp',core,'-d',core,audit],k)
        spans={}
        for name,path in [('before',cp(neg,core,ad)),('after',cp(core,ad))]:
            trace=output/(name+'-delayed.tsv')
            run(['java','-Dsbt.model.armedAckDelay=2','-cp',path,'com.simblocktower.transportprobe.CapacityCompositionAudit',trace],k)
            copy=output/(name+'-audit.journal');shutil.copyfile(Path(str(trace)+'.journal'),copy)
            p=run(['java','-cp',core,'CapacityJournalAudit',copy,trace],k)
            posts=[int(x) for x in re.search(r'posts=\[([0-9, ]+)\]',p.stdout)[1].split(',')]
            assert len(posts)==21;spans[name]=posts[-1]-posts[0]
        print('DRIVER_LOCAL_SPANS',spans,flush=True)
    print('HISTORICAL_NEGATIVE_CONTROL_REPLAY_COMPLETED',selection,flush=True)
if __name__=='__main__':
    p=argparse.ArgumentParser(description=__doc__);p.add_argument('--output',type=Path,required=True);p.add_argument('--selection',choices=['pair-bootstrap','door','driver'],required=True);a=p.parse_args();main(a.output,a.selection)
