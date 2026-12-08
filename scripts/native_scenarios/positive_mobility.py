"""Opt-in ordinary product mobility probe with explicitly synthetic construction input.
No success is inferred from a fixture, observer terminal marker or a JAR build alone.
One V execution, at most three isolated boots; a failed stage never authorizes the next.
"""
import collections, gzip, hashlib, math, os, re, shutil, struct, uuid
from pathlib import Path

SCENARIO_ID='positive-mobility'
PASS_STATE='NATIVE_POSITIVE_MOBILITY_PASS_FOUNDATION_NOT_RUN'
WORLD='sbt-positive-mobility'
PROFILE='POSITIVE_MOBILITY_V1'
OBSERVER_ROOT='scripts/native-positive'
OPTIONS_FILE='TEST-CLIENT-OPTIONS.defaults.txt'
OBSERVER_FILES=('build.gradle','settings.gradle',OPTIONS_FILE,'fixture/PositiveMobilitySeed.java','fixture/PositiveMobilityAudit.java',
                'src/main/resources/META-INF/neoforge.mods.toml',
                *('src/main/java/com/simblocktower/activationtest/'+name+'.java' for name in ('ActivationSignals','ActivationClient','ActivationTest','PositiveFixture')))
SERVICE='00000000-0000-07ef-0000-000000000004'
TOWER='00000000-0000-07ef-0000-000000000001'
NPC='00000000-0000-07ef-0000-000000001388'
ARGS=SERVICE+' 40 0 Z_POS 65 70 75 2 1 400'
CAR='cf644441-5ab5-34c6-9f13-9acec76247a0'
FROM='2a135c9c-5dbf-304c-b28c-1c186e3b3e1a'
TO='8475266b-d1ac-38d4-ba20-478aa0090fc0'
CORRIDOR='e049403c-e57d-3e9a-9840-96b75052a4da'
EMPTY=hashlib.sha256(b'').hexdigest()
MARKER=Path('dimensions/minecraft/overworld/data/simblocktower/world_identity.dat')
PREFIX=b'\n\x00\x00\n\x00\x04data\x08\x00\x07binding'
SUFFIX=b'\x00\x03\x00\x0bDataVersion'


def canonical_uuid(text):
    return str(uuid.UUID(text))==text


def marker_parts(path,api):
    """Strict schema of the actual observed native SavedData; preserve its DataVersion.
    No broad NBT editing and no accepting a substring as a matched boundary."""
    raw=api.marker_payload(path.read_bytes()); off=len(PREFIX)
    api.require(raw.startswith(PREFIX) and len(raw)>=off+2,'Native marker NBT prefix')
    size=struct.unpack('>H',raw[off:off+2])[0];off+=2
    api.require(0<size<=40000 and len(raw)==off+size+len(SUFFIX)+5,'Native marker NBT size')
    value=raw[off:off+size].decode('ascii');tail=raw[off+size:]
    api.require(tail.startswith(SUFFIX) and tail.endswith(b'\x00'),'Native marker NBT trailer')
    fields=value.split(';');api.require(4<=len(fields)<=260 and all(canonical_uuid(v) for v in fields[:2]) and fields[2].isdigit() and int(fields[2])>0,'Native marker boundary fields')
    entries=fields[4:];api.require(entries==sorted(set(entries)) and len({v.split('=')[0] for v in entries})==len(entries) and all(re.fullmatch(r'[0-9a-f]{64}:[1-9][0-9]{0,18}=[0-9a-f]{64}',v) for v in entries),'Native marker scope rows')
    digest=hashlib.sha256(''.join(v+'\n' for v in entries).encode('ascii')).hexdigest()
    api.require(fields[3]==digest,'Native marker evidence digest')
    return {'save':fields[0],'session':fields[1],'seal':int(fields[2]),'digest':digest,'scopes':entries,'binding':value},tail


def verify_boundary(folder,life,journal,api,prior=None):
    marker=folder/'native-marker'/MARKER
    api.require(api.safe_local_file(marker,folder) and list((folder/'native-marker').rglob('*.dat'))==[marker],'Expected exactly one native marker')
    m,_=marker_parts(marker,api);events=journal['events'];opening,sealing=events[-2:]
    api.require(events[0]['kind']=='save.bind.v1' and events[0]['fields']==[m['save']] and opening['kind']=='save.world.open.v1' and sealing['kind']=='save.world.seal.v1','Raw boundary order')
    api.require(opening['fields']==[m['save'],m['session']] and sealing['fields']==[m['save'],m['session'],str(m['seal']),m['digest']] and sealing['seq']==journal['sequence']==m['seal']==life['seal'],'Native journal/marker seal mismatch')
    api.require(life['save']==m['save'] and opening['seq']<=life['start']<sealing['seq'],'Native bind order/identity')
    if prior:
        api.require(prior['save']==m['save'] and prior['session']!=m['session'] and life['matched']==prior['seal'] and life['matched_session']==prior['session'] and events[-3]['fields']==[prior['save'],prior['session'],str(prior['seal']),prior['digest']],'Native restart did not match previous exact seal')
    else: api.require(life['matched']==0 and life['matched_session']=='none' and not m['scopes'],'Fresh world has previous identity')
    api.require((folder/'level.dat').is_file(),'Missing level.dat')
    return m


def signals(folder,index,token,api):
    control=folder/'control';read=lambda name:api.read_signal(control,name,token)
    api.require((control/'request').read_text(encoding='utf-8').splitlines()==[token,str(index),'-' if index==1 else WORLD],'Captured request mismatch')
    api.require(read('test-profile')==PROFILE and read('client-ready')=='READY' and read('world-claimed')==WORLD and read('terminal')=='READY_TO_STOP' and read('client-failure') is None and read('stop-request') is None,'Incomplete or failed positive observer')
    api.require(read('seed-requested')==(WORLD if index==1 else None),'Wrong world creation phase')
    if index==1:
        raw=read('seed-player');api.require(raw is not None,'Missing authenticated seed player');player,day=raw.split(';');api.require(canonical_uuid(player) and day.isdigit(),'Invalid seed player/clock');return {'player':player,'day':int(day)}
    api.require(read('client-arrival')=='UPPER_EGRESS_GROUNDED','Missing actual client arrival')
    if index==2:
        expected={'seed-installed':'TEST_ONLY_EXACT_1159_CELLS','admin-staged':'TEST_ONLY_BEFORE_COMMISSION','commission-issued':'ORDINARY_ADMIN_COMMAND_ACCEPTED','player-staged':'TEST_ONLY_BEFORE_CALL','call-ready':'SOURCE_ANCHOR_GROUNDED','call-request':'VANILLA_USE_ITEM_ON','menu-selection':'Floor 1  (Y 70);Floor 2  (Y 75);SELECTED=2'}
        api.require(all(read(k)==v for k,v in expected.items()),'Missing actual commissioning/call/menu signal')
        body=read('server-arrival')
    else:
        api.require(all(read(k) is None for k in ('seed-installed','admin-staged','commission-issued','player-staged','call-ready','call-request','menu-selection')),'Restart repeated a fixture stimulus')
        body=read('restart-arrival')
    api.require(body is not None and canonical_uuid(body),'Missing exact NPC body identity');return {'body':body}


def properties(path,api):
    lines=path.read_text(encoding='ascii').splitlines();pairs=[line.split('=',1) for line in lines]
    api.require(all(len(p)==2 for p in pairs) and len({p[0] for p in pairs})==len(pairs),'Malformed fixture properties')
    p=dict(pairs);expected={'scope':'TEST_ONLY_SYNTHETIC_CONSTRUCTION','npc':NPC,'service':SERVICE,'car':CAR,'from':FROM,'to':TO,'corridor':CORRIDOR,'commission':ARGS,'button':'43,66,12'}
    api.require(set(p)==set(expected)|{'player','boundary'} and all(p[k]==v for k,v in expected.items()) and canonical_uuid(p['player']),'Unexpected fixture properties');return p


def verify_seed(seed,original,player,prior,api):
    p=properties(seed/'seed.properties',api);api.require(p['player']==player,'Seed player changed')
    path=seed/'seed.journal';api.require(path.read_bytes().startswith(original.read_bytes()),'Seed journal rewrote the real empty prefix')
    j=api.raw_boundaries(path,all_events=True);save,session,seq,digest=p['boundary'].split(';');seq=int(seq)
    api.require(save==prior['save'] and canonical_uuid(session) and session!=prior['session'] and digest==EMPTY and j['sequence']==seq,'Seed seal mismatch')
    api.require(j['events'][-2]['fields']==[save,session] and j['events'][-1]['fields']==[save,session,str(seq),EMPTY] and [v['kind'] for v in j['events']]==['save.bind.v1','save.world.open.v1','save.world.seal.v1','save.world.open.v1','save.world.seal.v1'],'Seed boundary history')
    events=j['selected_events'];api.require(not any(v['kind'].startswith(('lift.','commission.','build.shaft.transfer')) for v in events),'Seed contains native success state')
    paid=[v for v in events if v['kind']=='build.payment.phase.v1' and v['fields'][1]=='CONSUMED'];api.require(len(paid)==19 and len({v['fields'][0] for v in paid})==19,'Seed paid section count')
    trip=[v for v in events if v['kind']=='trip.start.v1'];api.require(len(trip)==1 and trip[0]['fields'][0]==NPC,'Seed NPC demand identity')
    rows=[line.split('\t') for line in (seed/'cells.tsv').read_text(encoding='ascii').splitlines()]
    api.require(len(rows)==1159 and all(len(r)==5 and r[0]=='minecraft:overworld' and all(re.fullmatch(r'-?[0-9]+',v) for v in r[1:4]) for r in rows) and len({tuple(r[:4]) for r in rows})==1159,'Seed cell manifest')
    api.require(sum(r[-1].startswith('lift-door:') for r in rows)==12 and sum(r[-1].startswith('lift-call-') for r in rows)==3,'Seed paired doors/call blocks')
    return {'save':save,'session':session,'seal':seq,'digest':digest,'binding':p['boundary'],'journal_sha256':api.sha(path),'cells_sha256':api.sha(seed/'cells.tsv'),'properties_sha256':api.sha(seed/'seed.properties'),'scope':p['scope'],'player':player}


def install_seed(e,installed,first,prior,api):
    """Only after qualified shutdown. New fixture files belong solely to this V run.
    If either replacement fails the whole run fails; no boot is attempted."""
    seed=api.directory(e.evidence/'positive-fixture');api.require(not any(seed.iterdir()),'Seed evidence not empty')
    world=e.client/'saves'/WORLD;original=first/'foundation-v1.journal';j=world/'simblocktower/foundation-v1.journal';m=world/MARKER
    api.require(api.one_world(e.client)==WORLD and api.safe_local_file(j,world) and api.safe_local_file(m,world) and api.sha(j)==api.sha(original) and api.sha(m)==api.sha(first/'native-marker'/MARKER),'Closed seed world changed since capture')
    shutil.copy2(original,seed/'seed.journal')
    classes=api.directory(e.run/'positive-seed-classes');src=e.client_project/'fixture/PositiveMobilitySeed.java'
    audit=src.with_name('PositiveMobilityAudit.java')
    for source in (src,audit):api.require(api.sha(source)==e.receipt['observer_inputs'][OBSERVER_ROOT+'/fixture/'+source.name],'Fixture helper source changed')
    e.log_command('positive-seed-compile',[api.exe(e.jdk,'javac'),'--release','21','-encoding','UTF-8','-proc:none','-cp',installed,'-d',classes,src,audit],e.run,120)
    e.log_command('positive-seed-owners',[api.exe(e.jdk,'java'),'-cp',str(classes)+os.pathsep+str(installed),'com.simblocktower.testfixture.PositiveMobilitySeed',seed/'seed.journal',seed,first_player(e,first,api)['player'],prior['binding'],str(first_player(e,first,api)['day'])],e.run,180)
    result=verify_seed(seed,original,first_player(e,first,api)['player'],prior,api)
    _,tail=marker_parts(m,api);value=result['binding'].encode('ascii');raw=PREFIX+struct.pack('>H',len(value))+value+tail
    (seed/'world_identity.dat').write_bytes(gzip.compress(raw,mtime=0));check,_=marker_parts(seed/'world_identity.dat',api);api.require(check['binding']==result['binding'],'Synthetic marker reconstruction')
    stage=api.directory(e.client/'sbt-positive-fixture');api.require(not any(stage.iterdir()),'Fixture input dir not empty')
    for name in ('seed.properties','cells.tsv'):shutil.copy2(seed/name,stage/name)
    for src,dst in ((seed/'seed.journal',j),(seed/'world_identity.dat',m)):
        temp=dst.with_name(dst.name+'.positive-test-tmp');api.require(not temp.exists() and not api.redirect(temp),'Fixture replacement temp exists')
        with temp.open('xb') as f:f.write(src.read_bytes())
        os.replace(temp,dst);api.require(api.sha(src)==api.sha(dst),'Fixture replacement changed bytes')
    return result


def first_player(e,first,api):return signals(first,1,e.receipt['native_runs'][0]['token'],api)


def read_poses(path,roles,api):
    api.require(api.safe_local_file(path,path.parent) and path.stat().st_size<=4_000_000,'Missing or overbudget pose file')
    out=collections.defaultdict(list);last={}
    for line in path.read_text(encoding='ascii').splitlines():
        f=line.split('\t');api.require(len(f)==8 and f[1] in roles and canonical_uuid(f[2]) and f[6] in ('true','false') and f[7] in ('true','false'),'Malformed pose row')
        tick=int(f[0]);xyz=tuple(map(float,f[3:6]));api.require(0<tick<=10000 and tick>last.get(f[1],0) and all(math.isfinite(v) for v in xyz),'Pose tick/coordinate order')
        last[f[1]]=tick;out[f[1]].append((tick,f[2],*xyz,f[6]=='true',f[7]=='true'))
    api.require(set(out)==set(roles) and all(len({p[1] for p in rows})==1 for rows in out.values()),'Pose role/identity continuity');return out


def physical(folder,index,player,body,api):
    control=folder/'control';server=read_poses(control/'server-poses.tsv',('player','npc'),api);client=read_poses(control/'client-poses.tsv',('player',),api)['player']
    api.require(server['player'][0][1]==client[0][1]==player and server['npc'][0][1]==body,'Physical actor identity mismatch')
    egress=lambda p:p[5] and not p[6] and abs(p[3]-75)<.03 and 40<=p[2]<47 and 16<=p[4]<19
    corridor=lambda p:p[5] and not p[6] and math.floor(p[2])==43 and abs(p[3]-75)<=.05 and math.floor(p[4])==15
    api.require(all(egress(p) for p in server['player'][-20:]) and len(server['player'])>=20 and all(corridor(p) for p in server['npc'][-20:]) and len(server['npc'])>=20 and any(egress(p) for p in client),'Missing final grounded server/client/player/NPC positions')
    result={'server_samples':len(server['player']),'client_samples':len(client),'npc_samples':len(server['npc']),'grounded_upper_exit':True,'npc_onward_corridor':True,'body':body}
    if index==2:
        # Same server Post, both real bodies within the cabin lane, intermediate heights.
        inside=lambda p:41<=p[2]<43 and 65.5<=p[3]<=74.5 and 1<=p[4]<3
        npc={p[0]:p for p in server['npc'] if inside(p)};shared=[p for p in server['player'] if inside(p) and p[0] in npc and abs(p[3]-npc[p[0]][3])<.05]
        api.require(len({round(p[3]) for p in shared})>=5 and any(p[6] and 65.5<=p[3]<=74.5 for p in client),'No actual mixed-cabin vertical motion or client armed observation')
        # Report observed step intervals, not a predeclared performance improvement.
        first={}
        for p in shared:
            y=round(p[3]);first.setdefault(y,p[0])
        result['shared_cabin_first_posts_by_y']=first;result['shared_cabin_observations']=len(shared)
    return result


def positive_journal(events,player,body,api):
    by=collections.defaultdict(list)
    for row in events:by[row['kind']].append(row)
    services=by['lift.service.v1'];api.require(len(services)==1 and services[0]['fields'][:6]==[SERVICE,TOWER,'STANDARD','2','1','400'] and services[0]['fields'][6].split(';')[0]==FROM+',65' and services[0]['fields'][6].split(';')[-1]==TO+',75','Positive service identity/capacity')
    api.require(len(by['lift.layout.v1'])==1 and by['lift.layout.v1'][0]['fields'][0]==SERVICE and len(by['lift.car.create.v1'])==1 and by['lift.car.create.v1'][0]['fields'][:3]==[CAR,SERVICE,FROM],'Positive layout/car identity')
    transfers=by['build.shaft.transfer.v1'];api.require(transfers and all(r['seq']==services[0]['seq'] and r['fields'][1]==SERVICE for r in transfers),'Missing atomic shaft transfer')
    access=by['lift.station.access.v2'];api.require(len(access)==3 and len({r['fields'][1] for r in access})==3 and len({r['seq'] for r in access})==1 and all(r['fields'][0]==SERVICE for r in access) and {FROM,TO}<={r['fields'][1] for r in access},'Missing exact three-stop room-bound access')
    rooms=by['commission.phase.v1'];api.require(len(rooms)==3 and all(r['fields'][1]=='COMMISSIONED' for r in rooms) and max(r['seq'] for r in rooms)<access[0]['seq'],'Missing actual transit commissioning')
    queue=by['lift.ticket.queue.v1'];api.require(len(queue)==2 and [r['fields'][0] for r in queue]==[NPC,player] and all(r['fields'][3:6]==[SERVICE,FROM,TO] and r['fields'][7:9]==['WAITING',''] for r in queue) and len(queue[0]['fields'])==9 and queue[1]['fields'][9:]==['PLAYER'] and int(queue[0]['fields'][6])<int(queue[1]['fields'][6]) and queue[0]['seq']>access[0]['seq'],'Mixed queue order or scope')
    api.require(not any(by[k] for k in ('lift.player.cancel.v1','lift.ticket.cancel.v1','lift.ticket.withdraw.v1','lift.leg.cancel.v1','trip.cancel.v1')),'Unexpected cancellation')
    riding={};groups={};phases={};steps=[];motion=[];exits={};offered=set()
    for row in events:
        f=row['fields'];kind=row['kind']
        if kind=='lift.ticket.state.v1':
            api.require(f[0] in (NPC,player) and f[3:6]==[SERVICE,FROM,TO] and f[8]==CAR and f[7] in ('OFFERED','RIDING'),'Unexpected ticket state identity');riding[f[0]]=f[7]
            if f[7]=='OFFERED':offered.add(f[0])
            else:api.require(f[0] in offered,'Riding without offered seat')
        elif kind=='cell.group.attempt.v1':
            api.require(f[0] not in groups or phases.get(f[0]) in ('PREPARED','SUPERSEDED'),'Unexpected repeated group attempt identity');groups[f[0]]=f;phases[f[0]]='ATTEMPTED'
        elif kind=='cell.group.phase.v1':
            api.require(f[1]!='QUARANTINED','Quarantined positive group');g=groups.get(f[0]);api.require(g is not None,'Group phase without new attempt');phases[f[0]]=f[1]
            if g[2]==CAR and re.fullmatch(r'\d+:\d+:iron:iron:glass',g[6]) and f[1]=='VERIFIED':
                api.require(riding=={NPC:'RIDING',player:'RIDING'},'Carrier step without both riders');y,offset=map(int,g[6].split(':')[:2]);motion.append((y,offset))
                if offset==0 and 65<=y<75:steps.append(y)
        elif kind in ('lift.player.exit.v1','lift.ticket.exit.v1'):
            expected=player if kind=='lift.player.exit.v1' else NPC;api.require(f[0]==expected and f[3]==TO and riding.get(expected)=='RIDING' and expected not in exits,'Unexpected terminal rider receipt');exits[expected]=row['seq'];riding.pop(expected)
    expected_motion=[(65,z) for z in range(8,0,-1)]+[(y,0) for y in range(65,75)]+[(75,z) for z in range(8)]
    api.require(offered=={NPC,player} and steps==list(range(65,75)) and motion==expected_motion and set(exits)=={NPC,player},'Missing shared-capacity transit or exact 26 verified carrier steps')
    onward=[r for r in by['person.update.v1'] if r['fields'][0]==NPC and r['fields'][3]==CORRIDOR and r['fields'][7:10]==['1',body,'ACTIVE'] and r['seq']>exits[NPC]]
    api.require(onward and any(r['fields'][:3]==[NPC,'1','1'] and r['seq']>=onward[0]['seq'] for r in by['trip.step.v1']),'Missing actual onward WALK completion')
    return {'shared_carrier_steps':motion,'shared_vertical_steps':steps,'queue_orders':[int(r['fields'][6]) for r in queue],'terminal_sequences':exits,'onward_sequence':onward[0]['seq'],'commissioned_rooms':3,'capacity':2,'shaft_transfer_sections':len(transfers)}


def replay_audit(e,installed,path,index,player,body,boundary,api):
    # Never open the actual stopped native save with this host-only tool.
    copy=e.run/('positive-audit-'+str(index)+'.journal');api.require(not copy.exists(),'Audit copy already exists');shutil.copy2(path,copy)
    before=api.sha(path)
    try:e.log_command('positive-replay-audit-'+str(index),[api.exe(e.jdk,'java'),'-cp',str(e.run/'positive-seed-classes')+os.pathsep+str(installed),'com.simblocktower.testfixture.PositiveMobilityAudit',copy,player,body,boundary['binding']],e.run,120)
    finally:copy.unlink(missing_ok=True)
    api.require(api.sha(path)==before,'Replay audit changed captured journal')
    return 'PASS_SCOPED_EXACT_OWNER_REPLAY'


def initial_receipt():
    return {'scope':'TEST_ONLY_SYNTHETIC_CONSTRUCTION; ordinary native commissioning, UI, mixed mobility, grounded exit and rejoin separately required','human_acceptance':'NOT_RUN_NOT_A_PLAYTEST','product_construction':'NOT_RUN_SYNTHETIC_FIXTURE_ONLY'}

def run(e,api):
    e.receipt['positive_mobility']=initial_receipt();e.receipt['native_runs']=[];e.save()
    installed=e.stage_selected_client();prior=None;seed=None;player=None;body=None;previous=None
    for index in (1,2,3):
        api.require(api.sha(installed)==e.receipt['jar']['sha256'],'Product JAR changed')
        if index>1:api.require(api.one_world(e.client)==WORLD,'Wrong sole isolated world')
        life,world=e.boot_client(index,None if index==1 else WORLD,positive=True)
        api.require(world==WORLD and api.one_world(e.client)==WORLD and api.sha(installed)==e.receipt['jar']['sha256'],'Positive boot identity changed')
        folder=e.evidence/f'client-{index}';token=e.receipt['stages'][-1]['token']
        api.require(all(old['token']!=token for old in e.receipt['native_runs']),'Positive boot reused test token')
        sig=signals(folder,index,token,api)
        api.require(not list(folder.glob('*.txt')),'Native crash report')
        loader=api.verify_ordinary_loader((folder/'latest.log').read_text(encoding='utf-8',errors='replace'),installed,api)
        path=folder/'foundation-v1.journal';j=api.raw_boundaries(path,all_events=True);bound=verify_boundary(folder,life,j,api,prior)
        if previous:api.require(path.read_bytes().startswith(previous.read_bytes()),'Native journal prefix changed')
        row={'world_folder':world,'token':token,'loader':loader,'lifecycle':life,'boundary':bound,'journal_sha256':j['sha256'],'sequence':j['sequence'],'signals':sig}
        if index==1:
            api.verify_empty_world(j,1,api);player=sig['player'];e.receipt['native_runs'].append(row);e.save()
            seed=install_seed(e,installed,folder,bound,api);e.receipt['positive_mobility']['synthetic_seed']=seed;e.save();prior=seed;previous=e.evidence/'positive-fixture/seed.journal';continue
        appended=[r for r in j['selected_events'] if r['seq']>prior['seal']]
        if index==2:
            body=sig['body'];row['journal_disposition']=positive_journal(appended,player,body,api);row['physical']=physical(folder,index,player,body,api)
        else:
            api.require(sig['body']==body,'Restart changed exact body UUID')
            api.require(not any(r['kind'].startswith(('lift.ticket.','lift.player.','lift.service.','lift.layout.','lift.car.create','lift.station.access','build.shaft.transfer','commission.phase','cell.group.attempt')) for r in appended),'Restart repeated product commissioning, ticket or physical effect')
            row['physical']=physical(folder,index,player,body,api)
        row['owner_replay']=replay_audit(e,installed,path,index,player,body,bound,api)
        e.receipt['native_runs'].append(row);e.save();prior=bound;previous=path
    e.receipt['native']='PASS_SCOPED_POSITIVE_MOBILITY_WITH_SYNTHETIC_CONSTRUCTION';e.receipt['client']='PASS_SCOPED_ORDINARY_CALL_MENU_AND_GROUNDED_EXIT';e.save();return PASS_STATE
