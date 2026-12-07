"""Exact staged BOARD-rejoin candidate: one held-capacity regression and one real model journal stop/reopen witness."""
if not __debug__: raise SystemExit("assertions required")
from pathlib import Path
import sys, os, subprocess, hashlib, json, shutil, argparse, time

HERE=Path(__file__).resolve().parent
ROOT=HERE.parents[3]
sys.path.insert(0,str(ROOT/'experiments/preserved/adapter-model-fixtures'))
from check_fixture_pool import HERE as FIX, materialize, read, safe, sha
def replace_once(text,old,new):
    assert text.count(old)==1,old
    return text.replace(old,new,1)
def main(out,diagnostic=False,return_correction=False,active=False):
    if active:
        assert not diagnostic and not return_correction, "Select active or experimental recipe, not both"
        return_correction=True
        sys.path.insert(0,str(ROOT/"scripts"))
        import active_source_identity as identity
        current,revision=identity.verify_production(ROOT)
        assert identity.exact_recovery_revision(revision), "Current BOARD witness requires the exact landed revision"
    out=out.resolve()
    assert out.is_relative_to((ROOT/'dist/test').resolve())
    assert not (ROOT/'dist').is_symlink() and not (ROOT/'dist/test').is_symlink()
    out.mkdir(parents=True,exist_ok=False)
    m=read(FIX/'zk-java-inputs.json')
    k=out/'KALLKOD';k.mkdir()
    records=[]
    recipe=HERE/('return-candidate.json' if return_correction else 'diagnostic-candidate.json' if diagnostic else 'candidate.json')
    candidate=json.loads(recipe.read_text())['changes']; applied=set()
    for row in m['inputs']:
        if row['role']=='deferred-main':
            path=row['path'].removeprefix('adapter/')
            src=safe(ROOT,path)
        else:
            src=safe(ROOT,row['retained_path'])
        raw=src.read_bytes()
        rel=src.relative_to(ROOT).as_posix()
        before=row['sha256']
        if active and row['role']=='deferred-main':
            assert sha(raw)==current[rel],src
            if rel in candidate:
                spec=candidate[rel];assert before==spec['before_sha256'] and sha(raw)==spec['after_sha256'];applied.add(rel)
            else:assert sha(raw)==before and len(raw)==row['bytes'],src
        else:assert sha(raw)==before and len(raw)==row['bytes'],src
        if not active and rel in candidate:
            spec=candidate[rel];assert before==spec['before_sha256']
            text=raw.decode()
            for old,new in spec['replacements']:text=replace_once(text,old,new)
            raw=text.encode();assert sha(raw)==spec['after_sha256'];applied.add(rel)
        dst=safe(k,row['path']);dst.parent.mkdir(parents=True,exist_ok=True);dst.write_bytes(raw)
        records.append(dict(path=row['path'],source=rel,before_sha256=before,sha256=sha(raw)))
    assert applied==set(candidate),set(candidate)-applied
    f=out/'fixture';profile=materialize('I0.18zk',f)
    a=f/'audits/CapacityCompositionAudit.java'
    original=a.read_text()
    modified=replace_once(original,
        '   var presence=(NativeStationPresence)field(rt,"stationPresence");',
        '   BoardingScheduleObservation.before(s,rt,probe);\n   var presence=(NativeStationPresence)field(rt,"stationPresence");')
    modified=replace_once(modified,'   link.deliver(player);\n   player.ground=',
        '   BoardingScheduleObservation.afterMovement(s,rt,probe,clock.get());\n   link.deliver(player);\n   player.ground=')
    modified=replace_once(modified,'  }finally{if(args.length>0&&Files.exists',
        '  }finally{BoardingScheduleObservation.finish(Path.of(args[0]+".schedule.tsv"));if(args.length>0&&Files.exists')
    a.write_text(modified)
    shutil.copyfile(HERE.parent/'boarding-schedule/BoardingScheduleObservation.java',f/'audits/BoardingScheduleObservation.java')
    audit_source=(HERE/'LoadedBoardRecoveryAudit.java').read_text()
    if diagnostic or return_correction:
        audit_source=replace_once(audit_source,'        var result=reconcile(rt,ports);',"""        var result=reconcile(rt,ports);
        var observation=((NativeLiftAccess)ports.motion()).rejoinDiagnostic();
        var reason=switch(label){
            case "missing original entity","wrong generation marker" -> "NPC_BOUND_BODY_UNAVAILABLE";
            case "door readback mismatch" -> "OPEN_DOOR_READBACK";
            case "foreign cabin body" -> "FOREIGN_BODY_OVERLAP";
            case "duplicate binding in loaded station" -> "DUPLICATE_BINDING";
            case "unloaded entities" -> "CABIN_READBACK WAIT_LOADED";
            default -> throw new AssertionError(label);
        };
        need(observation.startsWith(reason),"diagnosis "+label+": "+observation);
        System.out.println("RECOVERY_DIAGNOSIS "+label+" "+observation);""")
        audit_source=replace_once(audit_source,'            System.out.println("RECOVERY_NEGATIVE_PASS missing new client ACK "+noAck);',"""            need(lift.rejoinDiagnostic().startsWith("WAIT_FRESH_PLAYER_ACK"),"missing ACK diagnosis: "+lift.rejoinDiagnostic());
            System.out.println("RECOVERY_DIAGNOSIS no ACK "+lift.rejoinDiagnostic());
            System.out.println("RECOVERY_NEGATIVE_PASS missing new client ACK "+noAck);""")
    if return_correction:
        audit_source=replace_once(audit_source,'            // Fresh BOARD can acknowledge genuinely deep bodies;',
            (HERE/'ReturnQueueRegression.java.inc').read_text()+'\n            // Fresh BOARD can acknowledge genuinely deep bodies;')
    (f/'audits/LoadedBoardRecoveryAudit.java').write_text(audit_source)
    core=out/'core';ad=out/'adapter';core.mkdir();ad.mkdir()
    receipt={'source_mode':'active-current' if active else 'isolated-recipe','inputs':records,'candidate_recipe':sha(recipe.read_bytes()),'fixture_profile':'I0.18zk','original_audit':sha(original.encode()),'instrumented_audit':sha(modified.encode()),'observer':sha((HERE.parent/'boarding-schedule/BoardingScheduleObservation.java').read_bytes()),'runner':sha(Path(__file__).read_bytes()),'runs':[]}
    def run(name,args,timeout):
        start=time.monotonic();log=out/(name+'.log')
        cmd=list(map(str,args));print('STAGE',name,flush=True)
        try:
            with log.open('wb') as stream:
                code=subprocess.run(cmd,cwd=k,stdout=stream,stderr=subprocess.STDOUT,timeout=timeout).returncode
        except subprocess.TimeoutExpired:code='TIMEOUT'
        receipt['runs'].append({'name':name,'cmd':cmd,'exit':code,'seconds':round(time.monotonic()-start,3),'log_sha256':sha(log.read_bytes())})
        (out/'receipt.json').write_text(json.dumps(receipt,indent=2))
        print('DONE',name,code,flush=True);return code
    if run('core-compile',['javac','--release','21','-d',core,*sorted((k/'src').rglob('*.java'))],180)!=0:return 1
    paths=[k/n for n in profile['adapter_source_paths']]
    paths+=sorted((k/'adapter/src/main/java').rglob('*.java'))+sorted((f/'stubs').rglob('*.java'))+sorted((f/'audits').glob('*Audit.java'))+[f/'audits/BoardingScheduleObservation.java']
    paths.append(k/'adapter/src/continuityprobe/test/com/simblocktower/foundation/OperationalAuthorityJournalAudit.java')
    if run('adapter-compile',['javac','--release','21','-cp',core,'-d',ad,*dict.fromkeys(paths),*sorted((k/'adapter/src/transportprobe/java').rglob('*.java'))],180)!=0:return 1
    audit=safe(ROOT,next(x['retained_path'] for x in m['audit_inputs'] if x['path']=='CapacityJournalAudit.java'))
    assert sha(audit.read_bytes())==next(x['sha256'] for x in m['audit_inputs'] if x['path']=='CapacityJournalAudit.java')
    if run('journal-audit-compile',['javac','--release','21','-cp',core,'-d',core,audit],60)!=0:return 1
    cp=os.pathsep.join(map(str,(core,ad)))
    for label,hold in [('held',120)]:
        trace=out/(label+'.tsv')
        run(label,['java','-Dsbt.model.armedAckDelay=2',f'-Dsbt.diagnostic.diskHoldPosts={hold}','-cp',cp,'com.simblocktower.transportprobe.CapacityCompositionAudit',trace],180)
        journal=Path(str(trace)+'.journal')
        if journal.exists() and trace.exists():
            copy=out/(label+'-audit.journal');shutil.copyfile(journal,copy)
            run(label+'-journal-audit',['java','-cp',core,'CapacityJournalAudit',copy,trace],60)
        # Keep all output, including failed oracle and raw original journal.
    trace=out/'recovery.tsv'
    run('recovery',['java','-Dsbt.model.armedAckDelay=2','-cp',cp,'com.simblocktower.transportprobe.LoadedBoardRecoveryAudit',trace],180)
    return 0 if all(row['exit']==0 for row in receipt['runs']) else 1
if __name__=='__main__':
    ap=argparse.ArgumentParser();ap.add_argument('--output',type=Path,required=True)
    ap.add_argument('--diagnostic',action='store_true')
    ap.add_argument('--return-correction',action='store_true')
    ap.add_argument('--active',action='store_true')
    args=ap.parse_args();raise SystemExit(main(args.output,args.diagnostic,args.return_correction,args.active))
