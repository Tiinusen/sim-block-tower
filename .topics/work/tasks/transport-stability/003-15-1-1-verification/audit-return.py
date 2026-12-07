"""Read-only rerun of v15 evidence oracles. Pass returned ZIP and exact predecessor carrier.
Requires exact v15 script bytes from predecessor. No native execution, no cache mutation.
"""
import hashlib,io,json,pathlib,sys,tempfile,zipfile,types,ntpath
from pathlib import Path, PureWindowsPath
artifact=Path(sys.argv[1]); carrier=Path(sys.argv[2])
h=lambda b:hashlib.sha256(b).hexdigest()
with zipfile.ZipFile(carrier) as c:
    raw=c.read('001-3-sim-block-tower.workspace.zip')
with zipfile.ZipFile(io.BytesIO(raw)) as w, zipfile.ZipFile(artifact) as z, tempfile.TemporaryDirectory() as d:
    assert z.testzip() is None and len(z.namelist())==len(set(z.namelist()))
    r=json.loads(z.read('receipt.json')); assert r['format']=='sbt-native-activation-client-v15'
    assert r['state']=='NATIVE_SMOKE_PASS_FOUNDATION_NOT_RUN'
    assert r['selected_scenario']['id']=='ordinary-mobility-gate' and not r['selected_scenario']['explicit_override']
    for key in ('inputs','build_inputs','observer_inputs','manual_inputs'):
        for p,digest in r[key].items(): assert h(w.read(p))==digest,(key,p)
    assert len(r['inputs'])==136 and set(r['inputs'])=={n for n in w.namelist() if n.startswith('src/main/') and not n.endswith('/')}
    assert r['runner_sha256']==h(w.read('scripts/native_activation.py'))
    sel=r['selected_scenario'];assert h(w.read('scripts/selected-native-test.json'))==sel['selection_sha256'] and h(w.read(sel['module']))==sel['module_sha256']
    assert h(w.read(r['active_source_identity']['ledger']))==r['active_source_identity']['ledger_sha256']
    for v in r['active_source_identity']['revisions']:assert h(w.read(v['recipe']))==v['sha256']
    # Use the preserved original v15 oracle files, even after local fullscreen correction.
    work=Path(d); scripts=work/'scripts'; scripts.mkdir();
    for p in ('scripts/native_activation.py','scripts/active_source_identity.py','scripts/native_scenarios/lifecycle_smoke.py'):
        dst=work/p;dst.parent.mkdir(exist_ok=True,parents=True);dst.write_bytes(w.read(p))
    sys.path.insert(0,str(scripts));import native_activation as a
    from native_scenarios import lifecycle_smoke as g
    # The receipt is returned from the target; the actual compile cache is not present here.
    for n in z.namelist():
        p=pathlib.PurePosixPath(n);assert not p.is_absolute() and '..' not in p.parts and '\\' not in n
        if n.endswith('/'):continue
        dst=work/p;dst.parent.mkdir(parents=True,exist_ok=True);dst.write_bytes(z.read(n))
    jar=work/'candidate.jar';j=a.inspect_jar(jar,r['inputs']);assert j==r['jar']
    dep=a.inspect_dependencies((work/'compiled-dependencies.log').read_text(encoding='utf-8'),j['classes']);assert dep==r['compiled_dependency_gate']
    assert all(s['state']=='EXITED' and s['exit']==0 for s in r['stages']) and len(r['stages'])==9
    assert 'BUILD SUCCESSFUL' in (work/'gradle-build.log').read_text() and 'BUILD SUCCESSFUL' in (work/'ordinary-play-launcher-prepare-only.log').read_text()
    stages={s['name']:s for s in r['stages']}; prior=None; first=None; boots=[]
    for i in (1,2):
        folder=work/f'client-{i}';row=r['native_runs'][i-1];stage=stages[f'client-{i}'];world=row['world_folder'];assert world==g.GATE_WORLD==stage['world'];assert stage['expected_world']==(None if i==1 else world)
        text=(folder/'latest.log').read_text(encoding='utf-8');life=a.parse_lifecycle(text);jp=folder/'foundation-v1.journal';journal=a.raw_boundaries(jp,all_events=True);g.verify_empty_world(journal,i,a);verified=a.verify_boundary(life,journal,prior);assert verified==row['lifecycle'] and journal==row['journal'];assert life['posts']>=200
        if first is None:first=jp.read_bytes()
        else:assert jp.read_bytes().startswith(first)
        marker=list((folder/'native-marker').rglob('*.dat'));assert len(marker)==1;binding=f"{verified['save']};{verified['session']};{verified['seal']};{verified['digest']}".encode('ascii');payload=a.marker_payload(marker[0].read_bytes());assert payload.count(binding)==1 and b'binding' in payload;assert a.sha(marker[0])==row['marker_sha256'];assert a.sha(folder/'level.dat')==row['level_dat_sha256']
        # Windows absolute path comparison is grounded in the launched client-project directory.
        expected=str(PureWindowsPath(stage['cwd']).parent/'evidence'/'candidate.jar');logged=row['loader']['loaded_jar'];assert ntpath.normcase(ntpath.normpath(expected))==ntpath.normcase(ntpath.normpath(logged));api=types.SimpleNamespace(require=a.require,sha=lambda p:a.sha(jar));loader=g.verify_gate_loader(text,logged,api);assert loader==row['loader']
        signals=g.verify_gate_signals(folder,i,world,a);assert signals==row['ordinary_gate'] and signals['token']==stage['token'] and stage['terminal']=='READY_TO_STOP';assert not any(folder.glob('*.txt'))
        if boots:assert signals['token']!=boots[0]['token']
        boots.append({'seal':verified['seal'],'posts':verified['posts'],'prior_seal':verified['matched'],'token':signals['token'],'world':world,'command_negative':signals['command_negative'],'client_input':signals['client_input']});prior=verified
    assert r['ordinary_gate']['play_launcher_preparation']=='PASS_SCOPED_CONFIG_PREPARE_ONLY'
    assert r['ordinary_gate']['positive_paid_commissioning']=='NOT_RUN_NO_LEGITIMATE_PREPARED_INPUT'
    out={'result':'PASS_SCOPED_RETURN_AUDIT','return_sha256':h(artifact.read_bytes()),'predecessor_workspace_sha256':h(raw),'input_counts':{k:len(r[k]) for k in ('inputs','build_inputs','observer_inputs','manual_inputs')},'jar_sha256':j['sha256'],'jar_top_level_count':j['top_level_count'],'compiled_dependency_gate':dep,'stages':[{k:s[k] for k in ('name','state','exit')} for s in r['stages']],'boots':boots,'observed_scope':r['ordinary_gate'],'client_options':(work/'client-options.txt').read_text(),'limits':'Exact returned evidence replay; no independent native execution, no returned dependency artifact bytes, no full save tree or actual B launch.'}
    print(json.dumps(out,indent=2))
