"""Selected diagnostic batch: real Minecraft native test compositions, one manual seed world.
No production acceptance is inferred from a successfully collected batch.
"""
from pathlib import Path
import csv, json, os, re, shutil, subprocess, uuid, zipfile

SCENARIO_ID = 'mobility-diagnostics'
SCENARIO_IDS = (SCENARIO_ID, 'transport-integration', 'scaffold-only', 'capacity-control', 'capacity-held')
PASS_STATE = 'DIAGNOSTIC_COLLECTION_PASS_NOT_PRODUCT_ACCEPTANCE'
OBSERVER_ROOT = 'scripts/native-diagnostic'
OBSERVER_FILES = ('TEST-CLIENT-OPTIONS.defaults.txt', 'build.gradle', 'checks/CapacityJournalAudit.java', 'checks/DirectoryPublicationProbe.java', 'settings.gradle', 'src/main/java/com/simblocktower/transportprobe/ActivationClient.java', 'src/main/java/com/simblocktower/transportprobe/ActivationSignals.java', 'src/main/java/com/simblocktower/transportprobe/BoardingNativeObservation.java', 'src/main/java/com/simblocktower/transportprobe/DiagnosticSession.java', 'src/main/java/com/simblocktower/transportprobe/TransportDeadline.java', 'src/main/java/com/simblocktower/transportprobe/TransportInputStress.java', 'src/main/java/com/simblocktower/transportprobe/TransportProbe.java', 'src/main/java/com/simblocktower/transportprobe/TransportScenario.java', 'src/main/resources/META-INF/neoforge.mods.toml')
OPTIONS_FILE = 'TEST-CLIENT-OPTIONS.defaults.txt'
ARMS = ('capacity-control','capacity-held','transport','scaffold')
ARM_LABELS = {'seed':'Clean world template (no gameplay test)',
              'capacity-control':'Mixed capacity control (no disk hold)',
              'capacity-held':'Mixed capacity with deliberate 120-Post disk hold',
              'transport':'Transport integration + scaffold retreat/climb',
              'scaffold':'Independent scaffold retreat/climb'}
def plan_for(scenario):
    if scenario == SCENARIO_ID: return ('seed', *ARMS)
    if scenario == 'transport-integration': return ('transport',)
    if scenario == 'scaffold-only': return ('scaffold',)
    if scenario in ('capacity-control','capacity-held'): return (scenario,)
    raise RuntimeError('Unknown diagnostic plan: '+str(scenario))
EXPECTED = {'capacity-control':'PASS_M12_SHARED_CAPACITY_SCOPED',
            'capacity-held':'PASS_M12_SHARED_CAPACITY_SCOPED',
            'transport':'PASS_M12_LOADED_INTEGRATION_SCOPED',
            'scaffold':'PASS_M12_SCAFFOLD_SCOPED'}
EXCLUDED = ('src/main/java/com/simblocktower/neoforge/SimBlockTower.java',
            'src/main/resources/META-INF/neoforge.mods.toml')


def copy_tree(src, dest, api):
    """Clone only a stopped, fresh, suite-owned seed. Never copy a user save or redirect."""
    api.require(src.is_dir() and not api.redirect(src) and not dest.exists(),'Unsafe seed clone')
    api.require(not (src/'simblocktower').exists(),'Seed already contains runtime state')
    for p in src.rglob('*'):
        api.require(not api.redirect(p) and (p.is_dir() or p.is_file()),'Unsafe seed member: '+str(p))
        api.require('world_identity' not in p.name,'Seed contains a native identity marker')
    shutil.copytree(src,dest)
    api.require(api.sha(src/'level.dat')==api.sha(dest/'level.dat'),'Seed level.dat changed')


def prepare_arm_control(client, world, api):
    control=client/'sbt-activation-control'
    if world is None:
        token=api.prepare_control(control,1)
    else:
        api.require(api.one_world(client)==world and not control.exists(),'Invalid isolated clone')
        token=str(uuid.uuid4()); control.mkdir()
        (control/'request').write_text(f'{token}\n2\n{world}\n',encoding='utf-8')
    (client/'k3-session.token').write_text(token+'\n',encoding='utf-8')
    return token


def snapshot(client, folder, api):
    api.directory(folder)
    for name in ('logs/latest.log','logs/debug.log','k3-session.token','k3-session.claimed',
                 'k3-auto-exit.ready','k3-heartbeat.txt','options.txt'):
        p=client/name
        if api.safe_local_file(p,client):
            shutil.copy2(p,folder/p.name)
    for name in ('sbt-activation-control','sbt-k3-evidence','crash-reports'):
        base=client/name
        if base.is_dir() and not api.redirect(base):
            for p in base.rglob('*'):
                if api.safe_local_file(p,base):
                    dst=folder/name/p.relative_to(base)
                    api.directory(dst.parent); shutil.copy2(p,dst)
    saves=client/'saves'
    if saves.is_dir() and not api.redirect(saves):
        worlds=[p for p in saves.iterdir() if p.is_dir() and not api.redirect(p)]
        if len(worlds)==1:
            world=worlds[0]
            for name in ('simblocktower/foundation-v1.journal','level.dat'):
                p=world/name
                if api.safe_local_file(p,world): shutil.copy2(p,folder/p.name)
            for p in world.rglob('*world_identity*'):
                if api.safe_local_file(p,world):
                    dst=folder/'native-marker'/p.relative_to(world)
                    api.directory(dst.parent); shutil.copy2(p,dst)


def verify_composition_classes(candidate, derived, api):
    """Require every Foundation/adapter class in the test artifact to be the
    exact compiled ordinary candidate bytes; only the lifecycle entry is excluded."""
    entry='com/simblocktower/neoforge/SimBlockTower.class'
    with zipfile.ZipFile(candidate) as a, zipfile.ZipFile(derived) as b:
        api.require(a.testzip() is None and b.testzip() is None,'Bad compiled archive')
        names={n for n in a.namelist() if n.endswith('.class')}
        actual={n for n in b.namelist() if n.endswith('.class') and
                n.startswith(('com/simblocktower/foundation/','com/simblocktower/neoforge/'))}
        api.require(entry in names and entry not in actual and actual==names-{entry},
                    'Diagnostic composition class membership differs from product')
        # Byte identity is checked before any native boot, not inferred from source hashes.
        bad=sorted(n for n in actual if a.read(n)!=b.read(n))
        api.require(not bad,'Diagnostic compiled production classes differ: '+str(bad[:12]))
        for n in a.namelist():
            if n.endswith('/') or n.endswith('.class') or n in ('META-INF/MANIFEST.MF','META-INF/neoforge.mods.toml'):continue
            api.require(n in b.namelist() and a.read(n)==b.read(n),'Diagnostic runtime resource mismatch: '+n)
    return {'ordinary_candidate_sha256':api.sha(candidate),'diagnostic_jar_sha256':api.sha(derived),
            'matching_product_classes':len(actual),'excluded_entry':entry,'ordinary_mod_loaded':False}


def verify_loaded_output(project, derived, folder, api):
    """The dev run uses source-set classes, not the jar itself. Verify its
    output against the already inspected diagnostic jar after each boot."""
    classes=project/'dist/test/build/classes/java/main'
    with zipfile.ZipFile(derived) as z:
        names={n for n in z.namelist() if n.endswith('.class')}
        actual={p.relative_to(classes).as_posix() for p in classes.rglob('*.class')}
        api.require(actual==names,'Dev-run compiled class membership changed')
        api.require(all(api.safe_local_file(classes/n,classes) and (classes/n).read_bytes()==z.read(n)
                        for n in names),'Dev-run compiled class bytes changed')
    log=folder/'latest.log'
    api.require(log.is_file(),'No native loader log')
    text=log.read_text(encoding='utf-8',errors='replace')
    lists=re.findall(r'Mod List:\s*Name Version \(Mod Id\)\s*\n((?:[ \t]+[^\r\n]+\r?\n)+)',text)
    api.require(len(lists)==1,'Expected one native loader mod list')
    mods=re.findall(r'\(([a-z][a-z0-9_]+)\)\s*$',lists[0],re.M)
    api.require(len(mods)==len(set(mods)) and set(mods)=={'minecraft','neoforge','sbtk3probe'}
                and 'SBT_ACTIVATION mod_loaded' not in text,'Unexpected diagnostic loaded mods: '+str(mods))
    return {'mods':sorted(mods),'compiled_classes':len(names),'jar_sha256':api.sha(derived)}


def run_boot(e, api, project, gradle, arm, world=None, seed=None):
    client=api.directory(e.run/('diag-'+arm))
    api.require(not list(client.iterdir()),'Diagnostic client must be fresh')
    if seed is not None: copy_tree(seed,client/'saves'/world,api)
    (client/'options.txt').write_text(api.client_options((project/OPTIONS_FILE).read_text(encoding='utf-8')),encoding='utf-8')
    token=prepare_arm_control(client,world,api)
    folder=api.directory(e.evidence/('native-'+arm))
    log=folder/'console.log'
    plan=e.receipt['diagnostic_plan']
    ordinal=len(e.receipt['diagnostic_native_arms'])+1
    api.require(ordinal<=len(plan) and plan[ordinal-1]==arm,'Invalid diagnostic boot order')
    progress=f'Boot {ordinal}/{len(plan)}: {ARM_LABELS[arm]}'
    cmd=list(map(str,[gradle,'--no-daemon','--no-build-cache','--console=plain','--project-cache-dir',
        'dist/test/project-cache','-Porg.gradle.java.installations.fromEnv=JAVA_HOME',
        '-PsbtDiagnosticArm='+arm,f'-PsbtDiagnosticOrdinal={ordinal}',
        f'-PsbtDiagnosticTotal={len(plan)}','--stacktrace','runClient']))
    row={'name':arm,'ordinal':ordinal,'total':len(plan),'command':cmd,'token':token,'world':world,'state':'RUNNING'}
    e.receipt['diagnostic_native_arms'].append(row); e.save()
    print(progress,flush=True)
    if world is None:
        print('Create ONE new Creative Superflat world. Leave Minecraft focused.',flush=True)
        if len(plan)>1: print('Later isolated worlds load automatically.',flush=True)
    print('Automatic exit after this boot. '+('Final boot; no further Minecraft start.' if ordinal==len(plan)
          else f'{len(plan)-ordinal} planned boot(s) remain.'),flush=True)
    try:
        with log.open('wb') as out:
            proc=subprocess.Popen(api.host_command(cmd),cwd=project,env=e.env,stdout=out,stderr=subprocess.STDOUT,**api.process_group())
            try:
                result=api.watch_client(proc,client/'sbt-activation-control',token,world,
                      run_wait=900,world_wait=300,startup=1200,shutdown=90,grace=60,log=api.LiveLog(log))
                row.update(result);row['exit']=proc.returncode
            except BaseException:
                row['exit']=proc.poll()
                if proc.poll() is None:api.terminate_tree(proc)
                raise
        api.require(api.one_world(client)==row['world'],'Actual native world differs from claim')
        row['state']='COLLECTED'
    except KeyboardInterrupt:
        row['state']='CANCELLED';row['error']='Operator interrupted this boot'
        print(progress+' cancelled; no further boot will start.',flush=True)
        raise
    except Exception as exc:
        row['state']='FAILED_OR_INCOMPLETE';row['error']=str(exc)
        print(progress+': '+str(exc)+'; stopping suite before further boots.',flush=True)
    finally:
        try:snapshot(client,folder,api)
        except Exception as exc:row['snapshot_error']=str(exc);row['state']='FAILED_OR_INCOMPLETE'
        e.save()
    if row['state']=='COLLECTED':
        try:
            row['loader']=verify_loaded_output(project,e.evidence/'diagnostic-composition.jar',folder,api)
        except Exception as exc:
            row['state']='FAILED_OR_INCOMPLETE';row['loader_error']=str(exc)
        e.save()
    return row,client,folder


def grounded_capacity_witness(events, api):
    """The setup is not the ground proof: require the later real ready observation."""
    def one(kind):
        matches=[(i,r[3]) for i,r in enumerate(events) if r[2]==kind]
        api.require(len(matches)==1,'Expected one '+kind)
        return matches[0]
    setup_i,setup=one('DIAG_GROUNDED_SETUP')
    initial_i,initial=one('CAPACITY_PLAYER_INITIAL')
    ready_i,ready=one('DIAG_GROUNDED_READY')
    api.require(setup_i<initial_i<ready_i,'Grounded fixture observations out of order')
    def who(text):
        found=re.match(r'^entity=([0-9a-f-]{36});',text)
        api.require(found is not None,'Missing grounded player identity')
        return str(uuid.UUID(found[1]))
    person=who(setup)
    api.require(who(initial)==person and who(ready)==person and
                '; gravityFence=false; wasFlying=' in setup and
                setup.endswith('; flying=false; ticket=none') and
                ready.endswith('; ground=true; gravityFence=false; flying=false; ticket=none'),
                'Grounded player evidence contradicts fixture preconditions')
    return {'player':person,'was_flying':'; wasFlying=true;' in setup,
            'setup_row':setup_i+1,'ready_row':ready_i+1,'actual_ground_ready':True}


def classify_arm(row,folder,api):
    if row['state']!='COLLECTED': return
    try:
        token=row['token']
        api.require((folder/'k3-session.claimed').read_text(encoding='utf-8').strip()==token,'Transport session claim mismatch')
        lines=(folder/'k3-auto-exit.ready').read_text(encoding='utf-8').splitlines()
        api.require(len(lines)==2 and lines[0]==token,'Transport terminal mismatch')
        row['transport_terminal']=lines[1]
        traces=list((folder/'sbt-k3-evidence').glob('events-*.tsv'))
        api.require(len(traces)==1 and traces[0].name=='events-'+token+'.tsv','Missing exact transport trace')
        trace=traces[0].read_text(encoding='utf-8',errors='strict')
        events=[l.split('\t',3) for l in trace.splitlines()]
        api.require(all(len(l)==4 and l[1]==token for l in events),'Malformed or foreign native trace')
        complete=[l[3] for l in events if l[2]=='COMPLETE']
        api.require(len(complete)==1 and complete[0].startswith(lines[1]+';'),'Native terminal differs from trace')
        api.require(len([l for l in events if l[2]=='STOP'])==1 and not any(l[2]=='STOP_FAILED' for l in events),'No normal journal closure')
        row['terminal_detail']=complete[0]
        row['trace_sha256']=api.sha(traces[0])
        journal=api.raw_boundaries(folder/'foundation-v1.journal')
        ev=journal['events']
        api.require([v['kind'] for v in ev]==['save.bind.v1','save.world.open.v1','save.world.seal.v1'] and ev[-1]['seq']==journal['sequence'],'Expected one fresh native runtime and terminal seal')
        seal=ev[-1]['fields'];api.require(len(seal)==4 and seal[0]==ev[0]['fields'][0] and seal[:2]==ev[1]['fields'] and seal[2]==str(journal['sequence']),'Native journal seal identity mismatch')
        marker=list((folder/'native-marker').rglob('*.dat'))
        api.require(len(marker)==1 and api.marker_payload(marker[0].read_bytes()).count(';'.join(seal).encode('ascii'))==1,'Native marker does not bind journal seal')
        row['journal']=journal;row['marker_sha256']=api.sha(marker[0])
        departures=[v[3] for v in events if v[2]=='DIAG_DEPARTURE_MANIFEST']
        row['departure_manifest']=departures
        row['failed_departure_physical_step']=[v[3] for v in events if v[2]=='DIAG_FAILED_DEPARTURE_FIRST_STEP']
        if 'departure without full mixed occupancy' in complete[0]:
            api.require(len([v for v in events if v[2]=='DIAG_ORIGINAL_ORACLE_FAIL'])==1 and
                        len(row['failed_departure_physical_step'])==1,'Incomplete bounded underfill observation')
        if row['name'].startswith('capacity'):
            p=folder/'sbt-k3-evidence/boarding-schedule.tsv'
            with p.open(encoding='utf-8',newline='') as f: samples=list(csv.DictReader(f,delimiter='\t'))
            api.require(bool(samples),'No actual boarding samples')
            text=(folder/'console.log').read_text(encoding='utf-8',errors='replace')
            matches=re.findall(r'DIAG_GATE_RESULT requested=(\d+) start=(-?\d+) timedOut=(true|false)',text)
            api.require(len(matches)==1,'Missing unique intervention disposition')
            requested,start,timeout=matches[0]
            gate=[v for v in samples if v['gate']=='true' and v['order']=='13']
            pending=[v for v in gate if v['pending']=='true']
            row['boarding']={'samples':len(samples),'requested_posts':int(requested),'start_post':int(start),
                'timed_out':timeout=='true','order13_gate_samples':len(gate),'order13_pending_samples':len(pending),
                'order13_distinct_poses_while_gate':len({(v['posX'],v['posZ']) for v in gate}),
                'schedule_sha256':api.sha(p)}
            if row['name']=='capacity-control':
                api.require(requested=='0' and start=='-1' and not gate,'Unexpected control intervention')
            else:
                api.require(requested=='120' and int(start)>=0 and timeout=='false' and len(gate)>0 and pending,
                            'Held condition not established')
        if row['name'].startswith('capacity') and lines[1]==EXPECTED[row['name']]:
            row['grounded_setup']=grounded_capacity_witness(events,api)
        row['question_disposition']=('SCOPED_PROBE_PASS' if lines[1]==EXPECTED[row['name']]
            else 'UNDERFILL_OBSERVED' if 'departure without full mixed occupancy' in complete[0] and departures
            else 'SCOPED_PROBE_FAIL_OR_TIMEOUT')
    except Exception as exc:
        row['state']='FAILED_OR_INCOMPLETE';row['audit_error']=str(exc)


def audit_underfill(row, folder, api):
    """Audit the original negative assertion independently of the full-ride
    success oracle. Only durable ticket/first-step evidence is accepted here;
    the later live readback and all uncompleted exit claims remain separate."""
    api.require(row.get('question_disposition')=='UNDERFILL_OBSERVED','Not an underfill witness')
    car='00005342-544d-3132-0000-000000000005'
    kinds=('lift.ticket.queue.v1','lift.ticket.state.v1','lift.car.step.v1',
           'lift.ticket.exit.v1','lift.player.exit.v1','lift.ticket.cancel.v1',
           'lift.player.cancel.v1','lift.ticket.withdraw.v1',
           'cell.group.attempt.v1','cell.group.phase.v1')
    journal=api.raw_boundaries(folder/'foundation-v1.journal',kinds)
    states={}; initial={}; offered=set(); departure=None; first=None; verified=None
    for event in journal['selected_events']:
        kind=event['kind']; f=event['fields']; seq=event['seq']
        if kind in ('lift.ticket.queue.v1','lift.ticket.state.v1'):
            api.require(len(f) in (9,10),'Unexpected ticket encoding')
            order=int(f[6]); identity=tuple(f[:7])+(f[9] if len(f)==10 else 'NPC',)
            if kind=='lift.ticket.queue.v1':
                api.require(order not in initial and f[7]=='WAITING','Unexpected initial ticket')
                initial[order]=identity
            else:
                api.require(initial.get(order)==identity,'Ticket identity changed')
            states[order]=(f[7],f[8],identity)
            if f[7]=='OFFERED': offered.add(order)
        elif kind in ('lift.ticket.exit.v1','lift.player.exit.v1','lift.ticket.cancel.v1',
                      'lift.player.cancel.v1','lift.ticket.withdraw.v1') and first is None:
            raise RuntimeError('Ticket removed before first underfilled step')
        elif kind=='lift.car.step.v1' and f[0]==car and f[5]=='MOVING' and departure is None:
            departure={'seq':seq,'revision':int(f[6]),'states':dict(states)}
        elif kind=='cell.group.attempt.v1' and departure and first is None and f[2]==car and f[3]==str(departure['revision']):
            first={'seq':seq,'op':f[0],'command':f[6],'states':dict(states)}
        elif kind=='cell.group.phase.v1' and first and f[0]==first['op'] and f[1]=='VERIFIED':
            api.require(verified is None and f[2]=='GROUP_PHYSICAL_READBACK_CONFIRMED','Unexpected first-step receipt')
            verified=seq
    api.require(departure is not None and first is not None and verified is not None and
                departure['seq']<first['seq']<verified,'Missing ordered durable departure/first step')
    api.require(len(initial)==22 and set(initial)==set(range(1,23)) and offered==set(range(1,22)),'Original capacity fixture identity/offer scope')
    def split(state):
        return sorted(i for i,v in state.items() if v[0]=='RIDING' and v[1]==car),sorted(i for i,v in state.items() if v[0]=='WAITING' and not v[1])
    riders,waiting=split(first['states'])
    api.require(split(departure['states'])==(riders,waiting) and 1<=len(riders)<21 and
                len(riders)+len(waiting)==22 and 22 in waiting and 1 in riders,'Not a settled underfilled departure')
    manifests=row.get('departure_manifest',[])
    failures=row.get('failed_departure_physical_step',[])
    api.require(len(manifests)==len(failures)==1,'Expected one original manifest and failed-departure witness')
    for text in manifests+failures:
        trace_orders=[int(x) for x in re.findall(r'order=(\d+), state=RIDING',text)]
        api.require(sorted(trace_orders)==riders,'Native trace and raw journal manifest disagree')
    match=re.search(r'^op=([0-9a-f-]{36}); verified=(true|false); liveReadback=(true|false); post=(\d+);',failures[0])
    api.require(match and match[1]==first['op'] and match[2]=='true','Native first-step witness differs from receipt')
    text=(folder/'console.log').read_text(encoding='utf-8',errors='replace')
    physical=[l for l in text.splitlines() if 'SBT_CARRIER_STEP operation='+first['op']+' ' in l]
    api.require(len(physical)==1 and ' result=APPLIED ' in physical[0] and
                ' car='+car+' ' in physical[0],'Missing actual adapter first-step application')
    observed=re.search(r' riders=\[(.*?)\] result=APPLIED post=(\d+)',physical[0])
    api.require(observed is not None,'Malformed adapter rider observation')
    actual=[entry.split(':',1)[0].strip() for entry in observed[1].split(',')]
    api.require(len(actual)==len(riders) and set(actual)=={initial[i][0] for i in riders},'Actual carrier riders differ from raw journal')
    return {'state':'NEGATIVE_DURABLE_FIRST_STEP_CONFIRMED','journal_sha256':journal['sha256'],
            'sequence':journal['sequence'],'departure_seq':departure['seq'],'attempt_seq':first['seq'],
            'verified_seq':verified,'first_operation':first['op'],'riding_orders':riders,
            'waiting_orders':waiting,'original_offered':len(offered),'adapter_applied_post':int(observed[2]),
            'later_live_readback':match[3]=='true','later_readback_post':int(match[4]),
            'scope':'Underfilled first step, not completed ride or live later readback success'}


def headless_diagnostics(e, api, project):
    """Two original failing invocations, exact test identities; not full Foundation."""
    e.receipt['headless_diagnostics']={'scope':'two previously failing suites only','results':[]}
    data=e.receipt['headless_diagnostics']
    try:
        root=api.ROOT/'src/test/java'
        known={r['path']:r['active_sha256'] for r in api.read_json(api.MAP/'activation-source-map.json')['members']
               if r['path'].startswith('src/test/java/')}
        paths=sorted(root.rglob('*.java'))
        api.require(len(paths)==56 and {p.relative_to(api.ROOT).as_posix() for p in paths}==set(known),'Original test source membership mismatch')
        for p in paths:api.require(api.safe_local_file(p,root) and api.sha(p)==known[p.relative_to(api.ROOT).as_posix()],'Original test source identity mismatch')
        data['inputs']=known;e.save()
        # Use the exact compiled Foundation classes extracted by the ordinary build.
        fc=e.run/'native-foundation-classes';tc=api.directory(e.run/'diag-headless-classes')
        args=e.run/'diag-headless-javac.args'
        tokens=['--release','21','-encoding','UTF-8','-proc:none','-cp',fc.as_posix(),'-d',tc.as_posix(),*[p.as_posix() for p in paths]]
        api.require(all('"' not in v and '\n' not in v for v in tokens),'Unsafe javac argument')
        args.write_text('\n'.join('"'+v+'"' for v in tokens)+'\n',encoding='utf-8')
        e.log_command('diagnostic-headless-compile',[api.exe(e.jdk,'javac'),'@'+str(args)],project,120)
        cp=str(fc)+os.pathsep+str(tc)
        for suite in ('HeadlessIntegrationSuite','HeadlessSaveSuite'):
            try:
                code=e.log_command('diagnostic-'+suite,[api.exe(e.jdk,'java'),'-Djava.io.tmpdir='+str(e.run/'tmp'),'-cp',cp,'com.simblocktower.foundation.'+suite],project,180,observe_nonzero=True)
                data['results'].append({'suite':suite,'exit':code})
            except Exception as exc:data['results'].append({'suite':suite,'error':str(exc)})
            e.save()
    except Exception as exc:data['error']=str(exc)
    e.save()


def collect_arms(e,api,project,gradle,plan,audit):
    world=seed=None
    for arm in plan:
        row,client,folder=run_boot(e,api,project,gradle,arm,world,seed)
        # A manual close, timeout or infrastructure error is not permission to
        # launch another client. Properly collected gameplay FAIL still permits
        # subsequent independent arms.
        api.require(row['state']=='COLLECTED','Native boot incomplete; no further client starts')
        if arm=='seed':
            world=row['world']; seed=client/'saves'/world
            api.require(not (seed/'simblocktower').exists(),'Seed contains a product runtime')
            row['seed_level_sha256']=api.sha(seed/'level.dat');e.save()
            continue
        classify_arm(row,folder,api);e.save()
        if arm.startswith('capacity') and (folder/'foundation-v1.journal').is_file():
            traces=list((folder/'sbt-k3-evidence').glob('events-*.tsv'))
            if len(traces)==1:
                auditcopy=e.run/('audit-'+arm+'.journal');shutil.copy2(folder/'foundation-v1.journal',auditcopy)
                try:
                    if row.get('question_disposition')=='UNDERFILL_OBSERVED':
                        row['independent_negative_audit']=audit_underfill(row,folder,api)
                        api.write_json(e.evidence/(arm+'-independent-negative-audit.json'),row['independent_negative_audit'])
                    else:
                        code=e.log_command(arm+'-independent-oracle',[api.exe(e.jdk,'java'),'-cp',str(e.evidence/'candidate.jar')+os.pathsep+str(audit),'CapacityJournalAudit',auditcopy,traces[0]],project,120,observe_nonzero=True)
                        row['independent_oracle_exit']=code
                        if row.get('question_disposition')=='SCOPED_PROBE_PASS' and code!=0:row['state']='FAILED_OR_INCOMPLETE';row['audit_error']='Independent capacity oracle disagrees'
                except Exception as exc:row['state']='FAILED_OR_INCOMPLETE';row['audit_error']=str(exc)
                e.save()


def require_candidate_success(plan, result, api):
    api.require(len(plan)==1 and plan[0] in ('capacity-control','capacity-held'),
                'Unexpected candidate test scope')
    api.require(result.get('name')==plan[0] and result.get('state')=='COLLECTED'
                and result.get('question_disposition')=='SCOPED_PROBE_PASS'
                and result.get('independent_oracle_exit')==0,'Candidate capacity oracle did not pass')
    api.require(result.get('grounded_setup',{}).get('actual_ground_ready') is True,
                'Candidate grounded player precondition not observed')
    if plan[0]=='capacity-held':
        samples=result.get('boarding',{})
        api.require(samples.get('requested_posts')==120 and samples.get('order13_gate_samples')==120
                    and samples.get('order13_pending_samples',0)>0
                    and samples.get('order13_distinct_poses_while_gate')==1
                    and samples.get('timed_out') is False,
                    'Candidate intervention not established across all 120 Posts')


def run(e, api):
    e.receipt['native']='STARTED';e.receipt['client']='STARTED'
    e.receipt['diagnostic_native_arms']=[]
    plan=plan_for(e.scenario_identity['id'])
    e.receipt['diagnostic_plan']=list(plan)
    e.receipt['maximum_client_boots']=len(plan)
    print(f'Finite diagnostic plan: {len(plan)} Minecraft boot(s); no automatic reruns.',flush=True)
    for i,arm in enumerate(plan,1): print(f'  {i}/{len(plan)} {ARM_LABELS[arm]}',flush=True)
    e.receipt['diagnostic_scope']='Native test composition of byte-identical production classes; ordinary lifecycle smoke is separate. No product acceptance.'
    e.save()
    project=api.directory(e.run/'diag-project')
    for name,digest in e.receipt['observer_inputs'].items():
        src=api.ROOT/name; dst=project/src.relative_to(api.ROOT/OBSERVER_ROOT)
        api.directory(dst.parent);shutil.copy2(src,dst);api.require(api.sha(dst)==digest,'Diagnostic input changed')
    for path,digest in e.receipt['inputs'].items():
        if path in EXCLUDED:continue
        dst=project/path;api.require(not dst.exists(),'Diagnostic source overlap')
        e.materialize_source(path,dst)
        api.require(api.sha(dst)==digest,'Product input changed')
    shutil.copy2(api.ROOT/'gradle.properties',project/'gradle.properties')
    gradle=api.stage_wrapper(project,e.receipt['build_inputs'])
    # Only the expressly selected broad profile repeats these independent questions.
    if plan[0]=='seed':
        try:
            code=e.log_command('windows-publication-probe',[api.exe(e.jdk,'java'),project/'checks/DirectoryPublicationProbe.java',e.run/'publication-probe'],project,90,observe_nonzero=True)
            text=(e.evidence/'windows-publication-probe.log').read_text(encoding='utf-8',errors='replace')
            e.receipt['windows_publication']={'exit':code,'all_primitives': 'all-current-primitives=true' in text,
                'scope':'API capability and readback only, not power-loss durability'}
        except Exception as exc:e.receipt['windows_publication']={'error':str(exc)}
        e.save()
        headless_diagnostics(e,api,project)
    else:
        e.receipt['windows_publication']={'state':'NOT_RUN_FOCUSED_PROFILE'}
        e.receipt['headless_diagnostics']={'state':'NOT_RUN_FOCUSED_PROFILE'}
        e.save()
    common=[gradle,'--no-daemon','--no-build-cache','--console=plain','--project-cache-dir','dist/test/project-cache',
        '-Porg.gradle.java.installations.fromEnv=JAVA_HOME','--stacktrace']
    e.log_command('native-diagnostic-build',[*common,'jar','downloadAssets'],project,1800)
    jars=list((project/'dist/test/build/libs').glob('*.jar'))
    api.require(len(jars)==1,'Expected one diagnostic composition jar')
    e.receipt['diagnostic_composition']=verify_composition_classes(e.evidence/'candidate.jar',jars[0],api)
    shutil.copy2(jars[0],e.evidence/'diagnostic-composition.jar');e.save()
    # Independent positive capacity oracle uses exact inspected Foundation classes.
    audit=None
    if any(arm.startswith('capacity') for arm in plan):
        audit=api.directory(e.run/'capacity-audit')
        e.log_command('capacity-oracle-compile',[api.exe(e.jdk,'javac'),'--release','21','-cp',e.evidence/'candidate.jar','-d',audit,project/'checks/CapacityJournalAudit.java'],project,90)
    collect_arms(e,api,project,gradle,plan,audit)
    e.receipt['native']='DIAGNOSTIC_COLLECTION_COMPLETE' if all(r['state']=='COLLECTED' for r in e.receipt['diagnostic_native_arms']) else 'DIAGNOSTIC_COLLECTION_PARTIAL'
    e.receipt['client']='MULTIPLE_ISOLATED_NATIVE_BOOTS' if len(plan)>1 else 'SINGLE_NATIVE_BOOT';e.save()
    print('Finite native plan finished. No more Minecraft starts. Exporting evidence.',flush=True)
    e.receipt['diagnostic_exclusions']=['ordinary product v10 two-boot regression','two distinct real online players','multi-worker floor takeover','general unloaded/reconnect recovery','power-loss durability','full strict Foundation and M1.2 acceptance']
    e.save()
    api.require(all(r['state']=='COLLECTED' for r in e.receipt['diagnostic_native_arms']),'One or more native arms incomplete; inspect individual evidence')
    if e.receipt.get('source_candidate') is not None:
        require_candidate_success(plan,e.receipt['diagnostic_native_arms'][0],api)
    return PASS_STATE
