"""Selected lifecycle smoke: two real client boots, exact journal and save-boundary oracle.
This is one independently selectable scenario, not the default runner's global test suite.
"""
import os, re, uuid

SCENARIO_ID = 'lifecycle-smoke'
SCENARIO_IDS = (SCENARIO_ID, 'ordinary-mobility-gate')
GATE_WORLD = 'sbt-ordinary-gate'
COMMAND_RESULT = 'REGISTERED;CONSOLE_PLAYER_REQUIRED;UNAFFILIATED_PLAYER_REFUSED'
INPUT_RESULT = 'ACCESSOR_PRESENT;NO_CARRIER_GRAVITY'


def initial_gate_receipt():
    # Positive loaded commissioning and mobility cannot be tested without legitimate
    # prepared product input. Never silently substitute the historical fixture.
    return {'scope':'ordinary exact JAR, automatic empty world, negative authority and two native lifecycle boots',
            'automatic_seed':'NOT_RUN','boot_1':'NOT_RUN','boot_2':'NOT_RUN','play_launcher_preparation':'NOT_RUN',
            'positive_paid_commissioning':'NOT_RUN_NO_LEGITIMATE_PREPARED_INPUT',
            'loaded_mobility_cadence_exit':'NOT_RUN_DEPENDENT',
            'actual_call_menu_shared_capacity':'NOT_RUN_DEPENDENT',
            'human_acceptance':'NOT_RUN_NOT_A_PLAYTEST'}


def verify_gate_loader(text,installed,api):
    # Existing real-loader log grammar; no guessing from staged files or observer presence.
    lists=re.findall(r'Mod List:\s*Name Version \(Mod Id\)\s*\n((?:[ \t]+[^\r\n]+\r?\n)+)',text)
    api.require(len(lists)==1,'Expected one actual loader mod list')
    mods=re.findall(r'\(([a-z][a-z0-9_]+)\)\s*$',lists[0],re.M)
    api.require(len(mods)==len(set(mods)) and set(mods)=={'minecraft','neoforge','simblocktower','sbtactivationtest'},'Unexpected ordinary-gate mods: '+str(mods))
    paths=re.findall(r'^\s*- simblocktower \(jar\(([^\r\n]+)\)\)\s*$',text,re.M)
    norm=lambda p:os.path.normcase(str(p).replace('\\','/'))
    api.require(len(paths)==1 and norm(paths[0])==norm(installed),'Ordinary gate did not load inspected product JAR')
    return {'mods':sorted(mods),'loaded_jar':paths[0],'sha256':api.sha(installed)}


def verify_gate_signals(folder,index,world,api):
    control=folder/'control'; path=control/'request'
    api.require(api.safe_local_file(path,control),'Missing captured test request')
    lines=path.read_text(encoding='utf-8').splitlines()
    api.require(len(lines)==3 and lines[1:]==[str(index),'-' if index==1 else world],'Wrong captured test phase')
    token=lines[0]
    api.require(str(uuid.UUID(token))==token,'Invalid captured request token')
    api.require(api.read_signal(control,'test-profile',token)=='ORDINARY_MOBILITY_GATE_V1','Wrong captured test profile')
    api.require(api.read_signal(control,'client-ready',token)=='READY' and api.read_signal(control,'world-claimed',token)==world and api.read_signal(control,'terminal',token)=='READY_TO_STOP','Incomplete ordinary gate signals')
    api.require(api.read_signal(control,'client-failure',token) is None and api.read_signal(control,'stop-request',token) is None,'Ordinary gate stopped with a failure/request')
    api.require(api.read_signal(control,'seed-requested',token)==(GATE_WORLD if index==1 else None),'Automatic seed must occur on first boot only')
    api.require(api.read_signal(control,'command-negative',token)==COMMAND_RESULT,'Actual command negative observation missing')
    api.require(api.read_signal(control,'client-input',token)==INPUT_RESULT,'Actual carrier input observation missing')
    return {'token':token,'command_negative':COMMAND_RESULT,'client_input':INPUT_RESULT,'seed_created_this_boot':index==1}


def verify_empty_world(journal,index,api):
    """The only allowed durable work is binding, scheduler boot and native seals.
    Count every event; a denied command must not create product state."""
    expected=['save.bind.v1','save.world.open.v1','job.boot.v1','save.world.seal.v1']
    if index==2: expected+=['save.world.open.v1','job.boot.v1','save.world.seal.v1']
    events=journal['selected_events']
    api.require([e['kind'] for e in events]==expected and [e['seq'] for e in events]==list(range(1,len(expected)+1)) and journal['sequence']==len(expected),'Unexpected product or multi-event journal in empty world')
    api.require([e['fields'] for e in events if e['kind']=='job.boot.v1']==[[str(i)] for i in range(1,index+1)],'Unexpected scheduler boot identity')

PASS_STATE = 'NATIVE_SMOKE_PASS_FOUNDATION_NOT_RUN'
OBSERVER_ROOT = 'scripts/native-client'
OBSERVER_FILES = (
    'build.gradle','settings.gradle','TEST-CLIENT-OPTIONS.defaults.txt',
    'src/main/resources/META-INF/neoforge.mods.toml',
    'src/main/java/com/simblocktower/activationtest/ActivationSignals.java',
    'src/main/java/com/simblocktower/activationtest/ActivationTest.java',
    'src/main/java/com/simblocktower/activationtest/ActivationClient.java',
)
OPTIONS_FILE = 'TEST-CLIENT-OPTIONS.defaults.txt'


def run(e, api):
    gate=e.scenario_identity['id']=='ordinary-mobility-gate'
    if gate:
        e.receipt.setdefault('ordinary_gate',initial_gate_receipt()); e.save()
    installed=e.stage_selected_client()
    prior=None; world_name=None; e.receipt['native_runs']=[]
    for index in (1,2):
        api.require(api.sha(installed)==e.receipt['jar']['sha256'],'Product jar changed between boots')
        if index==1:
            saves=e.client/'saves'
            api.require(not api.redirect(saves) and (not saves.exists() or saves.is_dir() and not list(saves.iterdir())),
                    'Unexpected previous save')
        else:
            api.require(api.one_world(e.client)==world_name,'Restart save changed')
        life,observed_world=e.boot_client(index,world_name,ordinary_gate=True) if gate else e.boot_client(index,world_name)
        if gate: api.require(observed_world==GATE_WORLD,'Wrong automatic seed world')
        api.require(api.one_world(e.client)==observed_world,'World claim differs from actual sole save')
        api.require(world_name is None or observed_world==world_name,'Restart opened a different save')
        world_name=observed_world
        api.require(api.sha(installed)==e.receipt['jar']['sha256'],'Product jar changed during boot')
        folder=e.evidence/f'client-{index}'
        journal_path=folder/'foundation-v1.journal'; j=api.raw_boundaries(journal_path,all_events=gate)
        if gate: verify_empty_world(j,index,api)
        verified=api.verify_boundary(life,j,prior)
        if prior: api.require(journal_path.read_bytes().startswith((e.evidence/'client-1/foundation-v1.journal').read_bytes()),'Prior journal bytes were rewritten')
        marker_files=list((folder/'native-marker').rglob('*.dat'))
        api.require(len(marker_files)==1,'Expected exactly one saved native identity marker')
        raw=api.marker_payload(marker_files[0].read_bytes())
        binding=f"{verified['save']};{verified['session']};{verified['seal']};{verified['digest']}".encode('ascii')
        api.require(raw.count(binding)==1 and b'binding' in raw,'Native marker did not contain exact sealed identity')
        api.require((folder/'level.dat').is_file(),'Native world level data missing')
        row={'world_folder':world_name,'lifecycle':verified,'journal':j,
            'marker_sha256':api.sha(marker_files[0]),'level_dat_sha256':api.sha(folder/'level.dat')}
        if gate:
            api.require(not any(folder.glob('*.txt')),'Native crash report in ordinary gate')
            row['loader']=verify_gate_loader((folder/'latest.log').read_text(encoding='utf-8',errors='replace'),installed,api)
            row['ordinary_gate']=verify_gate_signals(folder,index,world_name,api)
            api.require(row['ordinary_gate']['token']==e.receipt['stages'][-1]['token'],'Captured request did not match launched process')
            if index==2: api.require(row['ordinary_gate']['token']!=e.receipt['native_runs'][0]['ordinary_gate']['token'],'Restart reused first test token')
            if index==1: e.receipt['ordinary_gate']['automatic_seed']='PASS_SCOPED_VANILLA_CREATION'
            e.receipt['ordinary_gate']['boot_'+str(index)]='PASS_SCOPED_EMPTY_WORLD_NEGATIVE_AND_SEAL'
        e.receipt['native_runs'].append(row)
        e.save(); prior=verified
        # Authorize second boot only after all first-stage terminal/raw/save checks pass.
    e.receipt['native']='PASS_SCOPED_ORDINARY_NEGATIVE_TWO_BOOTS' if gate else 'PASS_SCOPED_INTEGRATED_TWO_BOOTS'
    e.receipt['client']='PASS_SCOPED_TWO_BOOTS'; e.save()
    if gate: e.prepare_ordinary_launcher_gate(installed)

    return PASS_STATE
