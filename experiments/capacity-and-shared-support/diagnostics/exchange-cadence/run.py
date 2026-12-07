"""Compare exact active BOARD baseline to a disposable exchange cadence overlay.
No canonical edits. Historical fixture/model physics and oracle are unchanged."""
from pathlib import Path
import argparse, csv, hashlib, json, os, re, shutil, statistics, subprocess, sys
HERE=Path(__file__).resolve().parent
ROOT=HERE.parents[3]
sys.path.insert(0,str(ROOT/'scripts'))
import active_source_identity as identity
sha=lambda b:hashlib.sha256(b).hexdigest()
def digest(p):return sha(p.read_bytes())
def frame_metrics(log):
    frames=re.findall(r'SBT_PLAYER_FRAME player=([0-9a-f-]+) Frame\[session=([0-9a-f-]+), ticket=(\d+), sequence=(\d+), armed=(true|false), x=([^,]+), y=([^,]+), z=([^\]]+)\]',log)
    acks=re.findall(r'SBT_PLAYER_ACK player=([0-9a-f-]+) session=([0-9a-f-]+) ticket=(\d+) seq=(\d+) armed=(true|false)',log)
    assert [f[:5] for f in frames]==acks,'frame/ACK identities differ'
    steps=[]
    for a,b in zip(frames,frames[1:]):
        if a[:3]!=b[:3] or a[4]!='false' or b[4]!='false':continue
        dx,dy,dz=[abs(float(v)-float(w)) for v,w in zip(a[5:],b[5:])]
        if dx+dy+dz>1e-6:
            assert dy<.001 and min(dx,dz)<.001,'not axis-aligned guided movement'
            steps.append(round(dx+dz,6))
    return {'frames':len(frames),'acks':len(acks),'unarmed_steps':len(steps),'max_unarmed_step':max(steps),'steps_over_legacy_limit':sum(x>.126 for x in steps),'total_unarmed_distance':round(sum(steps),4)}
def motion_metrics(log):
    pattern=r'SBT_CARRIER_STEP .*?revision=(\d+) .*?from=Pose\[feetY=(-?\d+), offset=(\d+)\] to=Pose\[feetY=(-?\d+), offset=(\d+)\].*?result=(\w+) post=(\d+)'
    rows=[tuple(map(int,m[:5]))+(m[5],int(m[6])) for m in re.findall(pattern,log)]
    first=[r for r in rows if r[0]==rows[0][0] and r[5]=='APPLIED']
    assert len(first)==21
    groups={'departure':[],'vertical':[],'approach':[]}
    source=first[0][1]; target=first[-1][3]
    for a,b in zip(first,first[1:]):
        label='vertical' if b[1]!=b[3] else 'departure' if b[1]==source else 'approach' if b[1]==target else None
        assert label
        groups[label].append(b[-1]-a[-1])
    return {'first_ride_steps':len(first),'span_posts':first[-1][-1]-first[0][-1],'intervals_posts':groups,'medians_posts':{k:statistics.median(v) for k,v in groups.items()}}
def board_metrics(trace):
    with trace.open() as f: rows=list(csv.DictReader(f,delimiter='\t'))
    # The observer's rows bind original orders and actual per-Post physical positions.
    grouped={}
    for row in rows:
        grouped.setdefault(row['order'],[]).append(row)
    result=[]
    for order,rs in grouped.items():
        for a,b in zip(rs,rs[1:]):
            if a['state']!='OFFERED' or b['state']!='OFFERED':continue
            if int(b['post'])!=int(a['post'])+1:continue
            d=sum(abs(float(a[k])-float(b[k])) for k in ('posX','posZ'))
            if .19<d<.281:result.append(d)
    return {'offered_adjacent_post_displacements_0_19_to_0_281':len(result),'max':round(max(result,default=0),6)}
def run(out,existing=None):
    assert __debug__ and out.resolve().is_relative_to((ROOT/'dist/test').resolve())
    assert not (ROOT/'dist').is_symlink() and not (ROOT/'dist/test').is_symlink()
    current,revision=identity.verify_production(ROOT);assert identity.exact_recovery_revision(revision)
    out.mkdir(parents=True,exist_ok=False);logs=[]
    def execute(label,cmd,cwd,timeout):
        p=out/(label+'.log');print('STAGE',label,flush=True)
        with p.open('wb') as f: rc=subprocess.run(list(map(str,cmd)),cwd=cwd,stdout=f,stderr=subprocess.STDOUT,timeout=timeout).returncode
        logs.append({'name':label,'exit':rc,'log_sha256':digest(p)});print('DONE',label,rc,flush=True)
        if rc:raise RuntimeError(label+' failed; '+str(p))
    baseline=existing.resolve() if existing else out/'baseline'
    if existing is None:execute('baseline',[sys.executable,'-B',HERE.parent/'loaded-board-recovery/run.py','--active','--output',baseline],ROOT,480)
    receipt=json.loads((baseline/'receipt.json').read_text());assert receipt['source_mode']=='active-current' and all(r['exit']==0 for r in receipt['runs'])
    # Verify original stage membership and all carried active source identities before reuse.
    for row in receipt['inputs']:
        path=baseline/'KALLKOD'/row['path'];assert digest(path)==row['sha256']
        assert digest(ROOT/row['source'])==row['sha256'],row['source']
    core=baseline/'core';ad=baseline/'adapter';cp=os.pathsep.join(map(str,(core,ad)))
    patches=json.loads((HERE/'candidate.json').read_text())['changes'];sources=out/'candidate-sources';sources.mkdir();classes=out/'candidate-classes';classes.mkdir();java=[]
    for name,p in patches.items():
        raw=(ROOT/name).read_bytes();assert sha(raw)==current[name]==p['before_sha256'];s=raw.decode()
        for old,new in p['replacements']:assert s.count(old)==1;s=s.replace(old,new,1)
        assert sha(s.encode())==p['after_sha256'];target=sources/Path(name).name;target.write_text(s);java.append(target)
    execute('compile-candidate',['javac','--release','21','-cp',cp,'-d',classes,*java],ROOT,60)
    newcp=str(classes)+os.pathsep+cp
    results={}
    for label,delay,run_cp in [('control',0,cp),('control-delayed',8,cp),('candidate',0,newcp),('candidate-delayed',8,newcp)]:
        trace=out/(label+'.tsv')
        execute(label,['java',f'-Dsbt.model.armedAckDelay={delay}','-Dsbt.diagnostic.diskHoldPosts=120','-cp',run_cp,'com.simblocktower.transportprobe.CapacityCompositionAudit',trace],baseline/'KALLKOD',180)
        journal=Path(str(trace)+'.journal');copy=out/(label+'-audit.journal');shutil.copyfile(journal,copy)
        execute(label+'-journal',['java','-cp',core,'CapacityJournalAudit',copy,trace],ROOT,60)
        log=(out/(label+'.log')).read_text();assert 'M12_CAPACITY_COMPOSITION_MODEL_PASS' in log
        results[label]={'armed_ack_delay':delay,'frames':frame_metrics(log),'carrier':motion_metrics(log),'boarding':board_metrics(Path(str(trace)+'.schedule.tsv'))}
    execute('candidate-recovery',['java','-Dsbt.model.armedAckDelay=2','-cp',newcp,'com.simblocktower.transportprobe.LoadedBoardRecoveryAudit',out/'recovery.tsv'],baseline/'KALLKOD',180)
    execute('candidate-recovery-journal',[sys.executable,'-B',HERE.parent/'loaded-board-recovery/audit_recovery.py',out/'recovery.tsv.journal'],ROOT,30)
    for audit in ('NativeSharedCapacityAudit','NativePlayerCarrierAudit','PlayerCarrierClientAudit','NativeLiftAccessAudit'):
        execute('candidate-'+audit,['java','-cp',newcp,('com.simblocktower.neoforge.' if audit=='PlayerCarrierClientAudit' else 'com.simblocktower.k3.')+audit],baseline/'KALLKOD',180)
    a,b=results['control']['frames'],results['candidate']['frames']
    assert a['max_unarmed_step']<=.126 and a['steps_over_legacy_limit']==0
    assert .27<=b['max_unarmed_step']<=.281 and b['steps_over_legacy_limit']>0 and b['unarmed_steps']<a['unarmed_steps'],(a,b)
    assert results['candidate-delayed']['frames']['max_unarmed_step']<=.281
    summary={'result':'PASS_LOCAL_EXCHANGE_STEP_CANDIDATE_NOT_NATIVE','candidate':digest(HERE/'candidate.json'),'runner':digest(Path(__file__)),'baseline_ledger':revision,'baseline_receipt_sha256':digest(baseline/'receipt.json'),'baseline_reused':existing is not None,'runs':logs,'comparison':results,'limits':['Unchanged retained API doubles; model physics and ACK scheduling do not establish native elapsed speed or rendered smoothness.','Scope: BOARD and EXIT direct guided segments; vanilla NPC paths, egress slot ownership, queue/return motion and cabin motion scheduling unchanged.','No canonical source change or native verification.']}
    (out/'summary.json').write_text(json.dumps(summary,indent=2)+'\n');print(json.dumps(results,indent=2));return 0
if __name__=='__main__':
    p=argparse.ArgumentParser();p.add_argument('--output',type=Path,required=True);p.add_argument('--existing-verified-model-stage',type=Path);a=p.parse_args();raise SystemExit(run(a.output,a.existing_verified_model_stage))
