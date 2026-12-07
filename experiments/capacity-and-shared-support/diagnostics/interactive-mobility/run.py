"""Local profile verification, never native Minecraft. Reuses only an exact checked model stage.
Fresh default builds the preceding mobility-response model baseline first."""
from pathlib import Path
import argparse, copy, csv, hashlib, json, os, re, shutil, statistics, subprocess, sys
HERE=Path(__file__).resolve().parent
ROOT=HERE.parents[3]
sys.path.insert(0,str(ROOT/'scripts'))
import native_activation as api
from native_scenarios import mobility_diagnostics as profile
sha=lambda p: hashlib.sha256(p.read_bytes()).hexdigest()

def replace_once(s,old,new):
    assert s.count(old)==1,old
    return s.replace(old,new,1)

def run(out,stage):
    out=out.resolve();assert __debug__ and out.is_relative_to((ROOT/'dist/test').resolve())
    assert not (ROOT/'dist').is_symlink() and not (ROOT/'dist/test').is_symlink()
    out.mkdir(parents=True,exist_ok=False);runs=[]
    def step(name,cmd,cwd=ROOT,timeout=120):
        log=out/(name+'.log');print('STAGE',name,flush=True)
        with log.open('wb') as f:rc=subprocess.run(list(map(str,cmd)),cwd=cwd,stdout=f,stderr=subprocess.STDOUT,timeout=timeout).returncode
        runs.append({'stage':name,'exit':rc,'log_sha256':sha(log)})
        assert rc==0,(name,log)
    if stage is None:
        stage=out/'prior'
        step('prior-mobility',[sys.executable,'-B',HERE.parent/'mobility-response/run.py','--output',stage],timeout=600)
    stage=stage.resolve();base=stage/'baseline';receipt=json.loads((base/'receipt.json').read_text())
    assert receipt['source_mode']=='active-current' and receipt['fixture_profile']=='I0.18zk' and all(r['exit']==0 for r in receipt['runs'])
    assert all(r['exit']==0 for r in json.loads((stage/'summary.json').read_text())['runs'])
    for r in receipt['inputs']:
        assert sha(base/'KALLKOD'/r['path'])==sha(ROOT/r['source'])==r['sha256'],r['path']
    core=base/'core';ad=base/'adapter';cp=os.pathsep.join(map(str,(core,ad)))
    expected,overrides,identity=api.candidate_source_plan('mobility-response',api.source_members())
    src=out/'generated';src.mkdir();classes=out/'candidate-classes';classes.mkdir();files=[]
    for path,b in overrides.items():
        f=src/Path(path).name;f.write_bytes(b);assert sha(f)==expected[path];files.append(f)
    step('candidate-compile',['javac','--release','21','-cp',cp,'-d',classes,*files])
    # Explicit, pinned changes to disposable model API signatures only. Do not edit frozen pool.
    shims=[('ServerPlayer.java','192dfba8dbcceb138422869ef92ca4bb603f8a131cbad5f2d39fb0fa28bc9eef','public void sendSystemMessage','public void onUpdateAbilities(){} public void sendSystemMessage'),
           ('ServerLevel.java','685ff45abcd40a87557d6797e456dc6e5a9ce6841f0403a8eb79e8951c2da92a','public Object getGenerator(){return null;}','public Object getGenerator(){class FlatGenerator{} return new FlatGenerator();}')]
    shimfiles=[]
    for name,digest,old,new in shims:
        p=base/'fixture/stubs/net/minecraft/server/level'/name;assert sha(p)==digest
        f=src/name;f.write_text(replace_once(p.read_text(),old,new));shimfiles.append(f)
    observer=ROOT/profile.OBSERVER_ROOT/'src/main/java/com/simblocktower/transportprobe'
    model=out/'profile-classes';model.mkdir();cp=os.pathsep.join((str(classes),cp))
    step('observer-compile',['javac','--release','21','-cp',cp,'-d',model,*shimfiles,*sorted(observer.glob('*.java')),HERE/'ProfileMovementModel.java',HERE/'InteractiveMobilityModelAudit.java'])
    cp=os.pathsep.join((str(model),cp));results={};raw_full=None
    for mode in ('held','full','partial'):
        world=out/mode;world.mkdir();held=mode=='held'
        props=['-Dsbt.diagnostic.arm='+('capacity-held' if held else 'mobility-playtest'),'-Dsbt.diagnostic.cadence=true','-Dsbt.model.armedAckDelay='+('8' if held else '2')]
        if held:props+=['-Dsbt.test.capacity=true','-Dsbt.diagnostic.compactEgress=true','-Dsbt.diagnostic.diskHoldPosts=120']
        step(mode,['java',*props,'-cp',cp,'com.simblocktower.transportprobe.InteractiveMobilityModelAudit',mode],world)
        traces=list((world/'sbt-k3-evidence').glob('events-*.tsv'));assert len(traces)==1;trace=traces[0]
        events=[l.split('\t',3) for l in trace.read_text().splitlines()];terminal=(world/'k3-auto-exit.ready').read_text().splitlines()[1];journal=world/'saves/world/simblocktower/foundation-v1.journal'
        if held:
            auditcopy=out/'held-audit.journal';shutil.copy2(journal,auditcopy);step('held-independent',['java','-cp',core,'CapacityJournalAudit',auditcopy,trace]);
            rows=list(csv.DictReader((world/'sbt-k3-evidence/boarding-schedule.tsv').open(),delimiter='\t'));gate=[x for x in rows if x['gate']=='true' and x['order']=='13'];assert len(gate)==120 and any(x['pending']=='true' for x in gate) and len({(x['posX'],x['posZ']) for x in gate})==1
            assert 'DIAG_GATE_RESULT requested=120' in (out/'held.log').read_text() and 'timedOut=false' in (out/'held.log').read_text()
            arrivals=[e[3] for e in events if e[2]=='CAPACITY_EXIT'];assert len(arrivals)==21
            positions=[tuple(map(int,re.search(r'cell=CellKey\[dimension=minecraft:overworld, x=(\d+), y=(-?\d+), z=(\d+)\]',x).groups())) for x in arrivals]
            player=profile.grounded_capacity_witness(events,api)['player'];player_cell=[p for p,x in zip(positions,arrivals) if 'person='+player+';' in x];assert len(player_cell)==1 and player_cell[0][0]==1042 and player_cell[0][2]==1041
            npc=[abs(x-1041)+abs(z-1040) for (x,y,z),text in zip(positions,arrivals) if 'person='+player+';' not in text]
            results[mode]={'terminal':terminal,'exits':len(arrivals),'gate_samples':len(gate),'gate_pending':sum(x['pending']=='true' for x in gate),'distinct_gate_poses':1,'player_cell':player_cell[0],'npc_mean_slot_distance':statistics.mean(npc),'npc_max_slot_distance':max(npc),'journal':api.raw_boundaries(journal),'independent_oracle':'PASS'}
        else:
            results[mode]=profile.audit_interactive(events,journal,terminal,api)
            if mode=='full':raw_full=(events,api.raw_boundaries(journal,profile.PLAYTEST_KINDS)['selected_events'],terminal)
    # Exercise the actual independent witness on the unmodified positive run,
    # then change only one observation/event at a time (never the source journal).
    events,raw,terminal=raw_full;negative=[]
    def rejected(name,change):
        ev,rr=copy.deepcopy(events),copy.deepcopy(raw);t=change(ev,rr,terminal)
        try:profile.interactive_witness(ev,rr,t,api)
        except (RuntimeError,ValueError,KeyError) as ex:negative.append({'case':name,'rejected':str(ex)});return
        raise AssertionError('false result accepted: '+name)
    def alter(kind,pattern,repl):
        def edit(ev,rr,t):
            v=next(x for x in ev if x[2]==kind);v[3]=re.sub(pattern,repl,v[3],count=1);return t
        return edit
    rejected('wrong call order',alter('PLAYTEST_CALL',r'order=\d+','order=999'))
    rejected('wrong physical entity',alter('PLAYTEST_EXIT_PROOF',r'entity=[0-9a-f-]+','entity=00000000-0000-0000-0000-000000000000'))
    def missing(ev,rr,t):ev.remove(next(x for x in ev if x[2]=='PLAYTEST_RIDE'));return t
    rejected('missing ride',missing)
    def duplicate(ev,rr,t):v=next(x for x in ev if x[2]=='PLAYTEST_RIDE');ev.append(v.copy());return t
    rejected('duplicated ride',duplicate)
    def wrong_revision(ev,rr,t):v=next(x for x in rr if x['kind']=='lift.player.exit.v1');step=next(x for x in rr if x['kind']=='lift.car.step.v1' and x['seq']==v['seq']);step['fields'][6]=str(int(step['fields'][6])+1);return t
    rejected('wrong committed revision',wrong_revision)
    rejected('false terminal class',lambda ev,rr,t:'PLAYTEST_PARTIAL_COLLECTED')
    summary={'result':'PASS_LOCAL_PROFILE_NOT_NATIVE','prior_stage_reused':stage!=out/'prior','baseline_receipt_sha256':sha(base/'receipt.json'),'source_inputs_checked':len(receipt['inputs']),'recipe':identity,'runs':runs,'results':results,'negative_controls':negative,'observer_inputs':{str(p.relative_to(ROOT)):sha(p) for p in sorted(observer.glob('*.java'))},'model_inputs':{p.name:sha(p) for p in (HERE/'ProfileMovementModel.java',HERE/'InteractiveMobilityModelAudit.java',Path(__file__))},'limits':['Retained API doubles and prior compiled core/adapter stage; candidate and actual observer freshly compiled. Model-only manual input, initial ground seeding and skipped native chunk warmup. No native build, loader, real latency, visual speed or product acceptance.']}
    (out/'summary.json').write_text(json.dumps(summary,indent=2)+'\n');print('INTERACTIVE_MODEL_ALL_PASS',len(runs),'stages',len(negative),'negative controls')

if __name__=='__main__':
    p=argparse.ArgumentParser();p.add_argument('--output',type=Path,required=True);p.add_argument('--verified-stage',type=Path);a=p.parse_args();run(a.output,a.verified_stage)
