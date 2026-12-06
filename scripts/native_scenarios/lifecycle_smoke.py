"""Selected lifecycle smoke: two real client boots, exact journal and save-boundary oracle.
This is one independently selectable scenario, not the default runner's global test suite.
"""
SCENARIO_ID = 'lifecycle-smoke'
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
        life,observed_world=e.boot_client(index,world_name)
        api.require(api.one_world(e.client)==observed_world,'World claim differs from actual sole save')
        api.require(world_name is None or observed_world==world_name,'Restart opened a different save')
        world_name=observed_world
        api.require(api.sha(installed)==e.receipt['jar']['sha256'],'Product jar changed during boot')
        folder=e.evidence/f'client-{index}'
        journal_path=folder/'foundation-v1.journal'; j=api.raw_boundaries(journal_path)
        verified=api.verify_boundary(life,j,prior)
        if prior: api.require(journal_path.read_bytes().startswith((e.evidence/'client-1/foundation-v1.journal').read_bytes()),'Prior journal bytes were rewritten')
        marker_files=list((folder/'native-marker').rglob('*.dat'))
        api.require(len(marker_files)==1,'Expected exactly one saved native identity marker')
        raw=api.marker_payload(marker_files[0].read_bytes())
        binding=f"{verified['save']};{verified['session']};{verified['seal']};{verified['digest']}".encode('ascii')
        api.require(raw.count(binding)==1 and b'binding' in raw,'Native marker did not contain exact sealed identity')
        api.require((folder/'level.dat').is_file(),'Native world level data missing')
        e.receipt['native_runs'].append({'world_folder':world_name,'lifecycle':verified,'journal':j,
            'marker_sha256':api.sha(marker_files[0]),'level_dat_sha256':api.sha(folder/'level.dat')})
        e.save(); prior=verified
        # Authorize second boot only after all first-stage terminal/raw/save checks pass.
    e.receipt['native']='PASS_SCOPED_INTEGRATED_TWO_BOOTS'
    e.receipt['client']='PASS_SCOPED_TWO_BOOTS'; e.save()

    return PASS_STATE
