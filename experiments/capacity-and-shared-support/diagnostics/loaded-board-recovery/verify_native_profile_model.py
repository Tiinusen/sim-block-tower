"""Exercise the actual selected two-start probe in the retained JVM API model.
This is not a native Minecraft/JDK25 build or vanilla serialization witness.
All outputs are disposable; retain compact results, not raw runs in Git.
"""
from pathlib import Path
import argparse, copy, hashlib, json, os, subprocess, sys
HERE=Path(__file__).resolve().parent
ROOT=HERE.parents[3]
sys.path.insert(0,str(ROOT/'scripts'))
import native_activation as api
from native_scenarios import mobility_diagnostics as profile

def once(text,old,new):
    assert text.count(old)==1,old
    return text.replace(old,new,1)

def main(out,return_correction=False,active=False):
    assert not (active and return_correction), "Select active or experimental recipe, not both"
    if active:return_correction=True
    assert __debug__ and out.resolve().is_relative_to((ROOT/'dist/test').resolve())
    assert not (ROOT/'dist').is_symlink() and not (ROOT/'dist/test').is_symlink()
    out=out.resolve();out.mkdir(parents=True,exist_ok=False)
    stage=out/'baseline';logs=[]
    def execute(label,cmd,cwd,timeout):
        path=out/(label+'.log');cmd=list(map(str,cmd))
        with path.open('wb') as f:
            code=subprocess.run(cmd,cwd=cwd,stdout=f,stderr=subprocess.STDOUT,timeout=timeout).returncode
        logs.append({'name':label,'exit':code,'log_sha256':api.sha(path)})
        print(label,code,flush=True)
        if code: raise RuntimeError(label+' failed; '+str(path))
    execute('baseline',[sys.executable,'-B',HERE/'run.py','--output',stage,'--active' if active else '--return-correction' if return_correction else '--diagnostic'],ROOT,480)
    core=stage/'core';adapter=stage/'adapter';cp=os.pathsep.join(map(str,(core,adapter)))
    model=stage/'fixture/stubs';overlay=out/'model-shims';overlay.mkdir()
    # Existing frozen model lacked a native ability-sync method and a flat
    # generator name; neither shim implements product/recovery semantics.
    p=model/'net/minecraft/server/level/ServerPlayer.java'
    player=overlay/p.name
    player.write_text(once(p.read_text(),'public void sendSystemMessage',
        'public void onUpdateAbilities(){} public void sendSystemMessage'))
    p=model/'net/minecraft/server/level/ServerLevel.java'
    level=overlay/p.name
    level.write_text(once(p.read_text(),'public Object getGenerator(){return null;}',
        'public Object getGenerator(){class FlatGenerator{} return new FlatGenerator();}'))
    # Reuse the exact existing model physics loop, with probe.tick owning the
    # only Post on reopen (not a second simulation advance).
    original=(stage/'fixture/audits/CapacityCompositionAudit.java').read_text()
    start=original.index('   var presence=(NativeStationPresence)field(rt,"stationPresence");')
    end=original.index('   BoardingScheduleObservation.afterMovement',start)
    movement=overlay/'ProfileMovementModel.java'
    movement.write_text(original[:original.index('/** Runs')]+
        'final class ProfileMovementModel {\n static void move(MinecraftServer s,ServerFoundationRuntime rt,AtomicLong clock,TransportProbe probe,ServerPlayer player,CapacityCompositionAudit.ClientLink link)throws Exception{\n'+
        once(original[start:end],'t->path(v,t,rt,probe)','t->CapacityCompositionAudit.path(v,t,rt,probe)')+
        '\n   link.deliver(player);player.ground=!player.isNoGravity();s.level.modelTime=clock.incrementAndGet();\n }\n}\n')
    src=ROOT/'scripts/native-diagnostic/src/main/java/com/simblocktower/transportprobe'
    classes=out/'classes';classes.mkdir();world=out/'world';world.mkdir()
    execute('compile-exact-probe-model',['javac','--release','21','-cp',cp,'-d',classes,player,level,*sorted(src.glob('*.java')),HERE/'NativeBoardLifecycleModelAudit.java',movement],ROOT,120)
    execute('actual-profile-model',['java','-Dsbt.model.armedAckDelay=2','-cp',str(classes)+os.pathsep+cp,'com.simblocktower.transportprobe.NativeBoardLifecycleModelAudit'],world,240)
    first,second=(world/'first.journal',world/'second.journal')
    assert second.read_bytes().startswith(first.read_bytes())
    a=api.raw_boundaries(first,profile.RECOVERY_KINDS);b=api.raw_boundaries(second,profile.RECOVERY_KINDS)
    result=profile.audit_recovery_pair(a,b,api);result['scope']='JVM model only; actual new probe methods, retained model world objects'
    tests=[]
    def mutate(name,change):
        c=copy.deepcopy(b);change(c)
        try:profile.audit_recovery_pair(a,c,api)
        except (RuntimeError,AssertionError,KeyError,ValueError) as e:tests.append({'case':name,'outcome':'REJECTED','reason':str(e)})
        else:raise AssertionError(name+' accepted')
    mutate('wrong save identity',lambda x:x['events'][-2]['fields'].__setitem__(0,'wrong'))
    mutate('reused save session',lambda x:x['events'][-2]['fields'].__setitem__(1,a['events'][1]['fields'][1]))
    def first_settlement(x):return next(e for e in x['selected_events'] if e['seq']>a['sequence'] and e['kind']=='lift.ticket.state.v1')
    mutate('unsettled offer',lambda x:x['selected_events'].remove(first_settlement(x)))
    mutate('changed ticket identity',lambda x:first_settlement(x)['fields'].__setitem__(0,'wrong'))
    mutate('premature close',lambda x:next(e for e in x['selected_events'] if e['seq']>a['sequence'] and e['kind']=='lift.car.step.v1' and e['fields'][5]=='CLOSING').__setitem__('seq',a['sequence']+3))
    mutate('missing door receipt',lambda x:x['selected_events'].remove(next(e for e in x['selected_events'] if e['seq']==result['verified_close'] and e['kind']=='cell.group.phase.v1')))
    baseline=json.loads((stage/'receipt.json').read_text())
    inputs={p.relative_to(ROOT).as_posix():api.sha(p) for p in [HERE/('return-candidate.json' if return_correction else 'diagnostic-candidate.json'),HERE/'run.py',HERE/'NativeBoardLifecycleModelAudit.java',Path(__file__),ROOT/'scripts/native_activation.py',ROOT/'scripts/native_scenarios/mobility_diagnostics.py',*sorted(src.glob('*.java'))]}
    summary={'result':'PASS_LOCAL_PROFILE_MODEL_NOT_NATIVE','candidate':baseline['candidate_recipe'],'source_mode':baseline['source_mode'],
        'inputs':inputs,'baseline_runs':[{k:r[k] for k in ('name','exit','log_sha256')} for r in baseline['runs']],
        'profile_runs':logs,'model_shims':{p.name:api.sha(p) for p in (player,level,movement)},
        'independent_journal':result,'negative_host_oracle_controls':tests,
        'first_journal_sha256':api.sha(first),'second_journal_sha256':api.sha(second),'original_prefix_preserved':True,
        'limits':['Model retains same MinecraftServer/ServerLevel and entity objects across actual journal stop/open; new modeled LocalPlayer. No native compile, actual vanilla world serialization, real player login or Windows execution.','Two model-only API compatibility shims and movement-loop extraction; actual source mode '+baseline['source_mode']+'.','Host audit negative cases are mutated parsed event views, not actual modified raw journal runs.']}
    (out/'summary.json').write_text(json.dumps(summary,indent=2)+'\n')
    print('PROFILE_MODEL_AND_HOST_ORACLE_PASS',len(tests),'negative controls; native=NOT_RUN')
if __name__=='__main__':
    ap=argparse.ArgumentParser();ap.add_argument('--output',type=Path,required=True)
    ap.add_argument('--return-correction',action='store_true')
    ap.add_argument('--active',action='store_true')
    args=ap.parse_args(); main(args.output,args.return_correction,args.active)
