"""Opt-in ordinary product mobility probe with explicitly synthetic construction input.
No success is inferred from a fixture, observer terminal marker or a JAR build alone.
One V execution, at most three isolated boots; a failed stage never authorizes the next.
"""
import collections, gzip, hashlib, math, os, re, shutil, struct, uuid, time
from pathlib import Path

SCENARIO_ID='positive-mobility'
PASS_STATE='NATIVE_POSITIVE_MOBILITY_PASS_FOUNDATION_NOT_RUN'
WORLD='sbt-positive-mobility'
PROFILE='POSITIVE_MOBILITY_V3'
MENU_SELECTION='Floor 1  (Y 70);Floor 2  (Y 75);SELECTED=2'
RETURN_SELECTION='Floor 0  (Y 65);Floor 1  (Y 70);SELECTED=0'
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


def journey_spec(index):
    if index==2:return {'from':FROM,'to':TO,'order':2,'y':75,'menu':MENU_SELECTION,'arrival':'UPPER_EGRESS_GROUNDED'}
    if index==3:return {'from':TO,'to':FROM,'order':3,'y':65,'menu':RETURN_SELECTION,'arrival':'LOWER_EGRESS_GROUNDED'}
    raise ValueError('No call journey for this phase')


def call_records(text,player,api,index=2):
    """Only complete lines from this single actual console. Duplicate/foreign or
    wrong-target callbacks are failure evidence, never normalized into success."""
    spec=journey_spec(index)
    kinds={'CHOOSE':('post','player','nonce','to'),'ACK':('post','player','nonce','service','from','to','order')}
    result={}
    for line in text.splitlines(keepends=True):
        if not line.endswith('\n'):continue
        match=re.search(r'SBT_LIFT_CALL_(CHOOSE|ACK) (.*)$',line.rstrip('\r\n'))
        if not match:continue
        kind,raw=match.groups();pairs=[part.split('=',1) for part in raw.split(' ')]
        api.require(all(len(p)==2 for p in pairs) and tuple(p[0] for p in pairs)==kinds[kind] and kind not in result,'Malformed or duplicate call diagnostic '+kind)
        row=dict(pairs);api.require(row['player']==player and row['to']==spec['to'] and canonical_uuid(row['nonce']) and row['post'].isdigit() and 0<int(row['post'])<=6000,'Wrong actual call actor/destination/post')
        row['post']=int(row['post'])
        if kind=='ACK':
            c=result.get('CHOOSE');api.require(c is not None and row['nonce']==c['nonce'] and row['post']>=c['post'] and row['service']==SERVICE and row['from']==spec['from'] and row['order']==str(spec['order']),'Uncorrelated or wrong durable call ACK')
            row['order']=spec['order']
        result[kind]=row
    return result


def ack_value(row):return ';'.join(str(row[k]) for k in ('post','player','nonce','service','from','to','order'))


def parse_ack(value,api,index=2):
    spec=journey_spec(index)
    f=(value or '').split(';');api.require(len(f)==7 and f[0].isdigit() and 0<int(f[0])<=6000 and canonical_uuid(f[1]) and canonical_uuid(f[2]) and f[3:]==[SERVICE,spec['from'],spec['to'],str(spec['order'])],'Missing or malformed correlated call ACK')
    return dict(zip(('post','player','nonce','service','from','to','order'),[int(f[0]),*f[1:6],spec['order']]))


class CallMonitor:
    """Host-side test observation only. No live journal read, payload or mutation.
    The ACK comes from the actual successful command-lane ticket; after shutdown
    it must independently match the captured durable queue event."""
    def __init__(self,path,control,token,player,api,index=2):
        self.path,self.control,self.token,self.player,self.api=path,control,token,player,api
        self.started=None;self.report={};self.index=index;self.spec=journey_spec(index)
    def __call__(self):
        a=self.api;read=lambda n:a.read_signal(self.control,n,self.token)
        a.require(a.safe_local_file(self.path,self.path.parent) and self.path.stat().st_size<=8_000_000,'Missing or overbudget live console')
        records=call_records(self.path.read_text(encoding='utf-8',errors='replace'),self.player,a,self.index);self.report=records
        selected=read('menu-selection');published=read('menu-ack')
        if selected is None:
            a.require(published is None,'ACK marker before actual GUI selection');return
        a.require(selected==self.spec['menu'],'Wrong ordinary menu selection marker')
        if self.started is None:self.started=time.monotonic()
        ack=records.get('ACK')
        if ack:
            value=ack_value(ack)
            if published is None:
                temp=self.control/'menu-ack.tmp'
                with temp.open('x',encoding='utf-8') as out:out.write(self.token+'\n'+value+'\n')
                temp.rename(self.control/'menu-ack')
            else:a.require(published==value,'Call ACK marker changed')
        else:a.require(published is None and time.monotonic()-self.started<15,'Actual menu selection has no matching durable call ACK')


def correlate_ack(ack,events,player,api):
    queue=[r for r in events if r['kind']=='lift.ticket.queue.v1' and r['fields'][0]==player]
    api.require(ack['player']==player and len(queue)==1 and queue[0]['fields'][3:7]==[ack['service'],ack['from'],ack['to'],str(ack['order'])] and queue[0]['fields'][9:]==['PLAYER'],'Actual call ACK does not match sole durable player queue receipt')
    return queue[0]['seq']


def signals(folder,index,token,api):
    control=folder/'control';read=lambda name:api.read_signal(control,name,token)
    api.require((control/'request').read_text(encoding='utf-8').splitlines()==[token,str(index),'-' if index==1 else WORLD],'Captured request mismatch')
    api.require(read('test-profile')==PROFILE and read('client-ready')=='READY' and read('world-claimed')==WORLD and read('terminal')=='READY_TO_STOP' and read('client-failure') is None and read('stop-request') is None,'Incomplete or failed positive observer')
    api.require(read('seed-requested')==(WORLD if index==1 else None),'Wrong world creation phase')
    if index==1:
        api.require(read('input-contract')=='SDL_LEFT_1_CALLBACK_ONCE','Native Button input contract not proven');raw=read('seed-player');api.require(raw is not None,'Missing authenticated seed player');player,day=raw.split(';');api.require(canonical_uuid(player) and day.isdigit(),'Invalid seed player/clock');return {'player':player,'day':int(day)}
    spec=journey_spec(index);api.require(read('client-arrival')==spec['arrival'],'Missing actual client arrival')
    expected={'call-ready':'SOURCE_ANCHOR_GROUNDED','call-request':'VANILLA_USE_ITEM_ON','menu-selection':spec['menu']}
    api.require(all(read(k)==v for k,v in expected.items()),'Missing actual call/menu signal')
    body=read('server-arrival');api.require(body is not None and canonical_uuid(body),'Missing exact NPC body identity')
    ack=parse_ack(read('menu-ack'),api,index);out={'body':body,'ack':ack}
    if index==2:
        expected={'seed-installed':'TEST_ONLY_EXACT_1159_CELLS','admin-staged':'TEST_ONLY_BEFORE_COMMISSION','commission-issued':'ORDINARY_ADMIN_COMMAND_ACCEPTED','player-staged':'TEST_ONLY_BEFORE_CALL'}
        api.require(all(read(k)==v for k,v in expected.items()) and read('restart-arrival') is None and read('client-restart-arrival') is None,'Missing actual commissioning or wrong readback phase')
    else:
        api.require(all(read(k) is None for k in ('seed-installed','admin-staged','commission-issued','input-contract')),'Restart repeated a construction stimulus')
        restored=(read('restart-arrival') or '').split(';');staged=(read('player-staged') or '').split(';');client=read('client-restart-arrival')
        api.require(len(restored)==2 and restored[0]==body and restored[1].isdigit() and 100<=int(restored[1])<=600,'Missing exact server restart readback')
        api.require(len(staged)==2 and staged[0]=='TEST_ONLY_AFTER_REJOIN_BEFORE_CALL' and staged[1].isdigit() and int(staged[1])==int(restored[1])+1 and client is not None and client.isdigit() and 0<int(client)<=10000,'Return stimulus preceded readback or missing client readback')
        out.update(restart_post=int(restored[1]),staging_post=int(staged[1]),client_restart_tick=int(client))
    return out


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


def return_physical(folder,player,body,signal,api):
    control=folder/'control';server=read_poses(control/'server-poses.tsv',('player','npc'),api);client=read_poses(control/'client-poses.tsv',('player',),api)['player']
    api.require(server['player'][0][1]==client[0][1]==player and server['npc'][0][1]==body,'Return physical actor identity mismatch')
    def egress(p,y):return p[5] and not p[6] and abs(p[3]-y)<.03 and 40<=p[2]<47 and 16<=p[4]<19
    def corridor(p):return p[5] and not p[6] and math.floor(p[2])==43 and abs(p[3]-75)<=.05 and math.floor(p[4])==15
    last=signal['restart_post'];staged=signal['staging_post'];tick=signal['client_restart_tick'];required=list(range(last-99,last+1))
    p=[v for v in server['player'] if v[0] in required];n=[v for v in server['npc'] if v[0] in required]
    api.require([v[0] for v in p]==[v[0] for v in n]==required and all(egress(v,75) for v in p) and all(corridor(v) for v in n),'Restart lacked 100 consecutive actual upper arrival samples')
    api.require(staged==last+1 and any(v[0]==staged and egress(v,75) for v in server['player']) and any(v[0]==tick and egress(v,75) for v in client),'Return stimulus occurred before qualified readback')
    after=[v for v in server['player'] if v[0]>staged];client_after=[v for v in client if v[0]>tick]
    api.require(len(after)>=20 and all(egress(v,65) for v in after[-20:]) and len(server['npc'])>=20 and all(corridor(v) for v in server['npc'][-20:]) and any(egress(v,65) for v in client_after),'Missing actual final return egress or preserved NPC')
    # Downward cabin lane has offset4 rather than offset0. Collect actual
    # intermediate heights in temporal order with no fabricated client pose.
    in_lane=lambda v:41<=v[2]<43 and 65.5<=v[3]<=74.5 and 5<=v[4]<7 and v[6]
    heights=[]
    for v in after:
        if in_lane(v):
            y=round(v[3]);
            if not heights or heights[-1]!=y:heights.append(y)
    api.require(heights==list(range(74,65,-1)) and any(in_lane(v) for v in client_after),'Missing actual downward carrier samples in lane4')
    return {'restart_grounded_posts':100,'restart_post':last,'staging_post':staged,'client_restart_tick':tick,'body':body,'grounded_lower_exit':True,'npc_onward_preserved':True,'downward_heights':heights,'server_samples':len(server['player']),'client_samples':len(client)}


def landing_receipts(text,player,api,index=2):
    """Independent actual accepted terminal frame evidence. The log cannot
    substitute for the exact journal EXIT or separately sampled physical pose."""
    spec=journey_spec(index);rows=[];seen=set();keys=('post','player','ticket','session','seq','fx','fy','fz','sx','sy','sz','cx','cy','cz')
    for line in text.splitlines():
        match=re.search(r'SBT_PLAYER_LANDING_ACK (.*)$',line)
        if not match:continue
        fields=[v.split('=',1) for v in match.group(1).split(' ')];api.require(all(len(v)==2 for v in fields) and tuple(v[0] for v in fields)==keys,'Malformed terminal contact receipt')
        row=dict(fields);api.require(row['player']==player and row['ticket']==str(spec['order']) and canonical_uuid(row['session']) and row['post'].isdigit() and 0<int(row['post'])<=10000 and row['seq'].isdigit() and int(row['seq'])>0,'Wrong terminal contact identity')
        pose=tuple(float(row[k]) for k in keys[5:]);api.require(all(math.isfinite(v) for v in pose),'Nonfinite terminal contact')
        frame,server,client=pose[:3],pose[3:6],pose[6:];api.require(all(abs(v[1]-spec['y'])<=.001 and 40<=v[0]<47 and 16<=v[2]<19 for v in (frame,server,client)) and math.dist(frame,server)<=.050001 and math.dist(frame,client)<=.050001,'Terminal contact outside exact destination or pose tolerance')
        key=(row['session'],int(row['seq']));api.require(key not in seen and (not rows or row['session']==rows[-1]['session'] and int(row['seq'])>rows[-1]['seq'] and int(row['post'])>=rows[-1]['post']),'Duplicate, reordered or replaced terminal contact session')
        seen.add(key);rows.append({'session':row['session'],'ticket':int(row['ticket']),'seq':int(row['seq']),'post':int(row['post']),'frame':frame,'server':server,'client':client})
    api.require(rows,'No actual accepted terminal contact frame')
    return rows


def commissioned(by,api):
    services=by['lift.service.v1'];api.require(len(services)==1 and services[0]['fields'][:6]==[SERVICE,TOWER,'STANDARD','2','1','400'] and services[0]['fields'][6].split(';')[0]==FROM+',65' and services[0]['fields'][6].split(';')[-1]==TO+',75','Positive service identity/capacity')
    api.require(len(by['lift.layout.v1'])==1 and by['lift.layout.v1'][0]['fields'][0]==SERVICE and len(by['lift.car.create.v1'])==1 and by['lift.car.create.v1'][0]['fields'][:3]==[CAR,SERVICE,FROM],'Positive layout/car identity')
    transfers=by['build.shaft.transfer.v1'];api.require(transfers and all(r['seq']==services[0]['seq'] and r['fields'][1]==SERVICE for r in transfers),'Missing atomic shaft transfer')
    access=by['lift.station.access.v2'];api.require(len(access)==3 and len({r['fields'][1] for r in access})==3 and len({r['seq'] for r in access})==1 and all(r['fields'][0]==SERVICE for r in access) and {FROM,TO}<={r['fields'][1] for r in access},'Missing exact three-stop room-bound access')
    rooms=by['commission.phase.v1'];api.require(len(rooms)==3 and all(r['fields'][1]=='COMMISSIONED' for r in rooms) and max(r['seq'] for r in rooms)<access[0]['seq'],'Missing actual transit commissioning')
    return {'rooms':len(rooms),'stations':len(access),'shaft_transfer_sections':len(transfers),'capacity':2}

def positive_journal(events,player,body,api):
    by=collections.defaultdict(list)
    for row in events:by[row['kind']].append(row)
    commission=commissioned(by,api);access=by['lift.station.access.v2']
    queue=by['lift.ticket.queue.v1'];ticket_fields={NPC:[NPC,'1','0',SERVICE,FROM,TO,'1'],player:[player,'2','0',SERVICE,FROM,TO,'2']}
    def suffix(person):return ['PLAYER'] if person==player else []
    api.require(len(queue)==2 and all(r['fields']==ticket_fields[person]+['WAITING','']+suffix(person) for r,person in zip(queue,(NPC,player))) and access[0]['seq']<queue[0]['seq']<queue[1]['seq'],'Mixed queue order or scope')
    queued={r['fields'][0]:r['seq'] for r in queue}
    api.require(not any(by[k] for k in ('lift.player.cancel.v1','lift.ticket.cancel.v1','lift.ticket.withdraw.v1','lift.leg.cancel.v1','trip.cancel.v1')),'Unexpected cancellation')
    riding={};groups={};phases={};steps=[];motion=[];exits={};offered=set()
    for row in events:
        f=row['fields'];kind=row['kind']
        if kind=='lift.ticket.state.v1':
            api.require(f[0] in ticket_fields and f==ticket_fields[f[0]]+[f[7],CAR]+suffix(f[0]) and row['seq']>queued[f[0]] and f[0] not in exits and (f[7]=='OFFERED' and f[0] not in offered or f[7]=='RIDING' and riding.get(f[0])=='OFFERED'),'Unexpected ticket state identity or transition');riding[f[0]]=f[7]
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
            expected=player if kind=='lift.player.exit.v1' else NPC;api.require(f==ticket_fields[expected][:3]+[TO] and riding.get(expected)=='RIDING' and expected not in exits,'Unexpected terminal rider receipt');exits[expected]=row['seq'];riding.pop(expected)
    expected_motion=[(65,z) for z in range(8,0,-1)]+[(y,0) for y in range(65,75)]+[(75,z) for z in range(8)]
    api.require(offered=={NPC,player} and steps==list(range(65,75)) and motion==expected_motion and set(exits)=={NPC,player},'Missing shared-capacity transit or exact 26 verified carrier steps')
    onward=[r for r in by['person.update.v1'] if r['fields'][0]==NPC and r['fields'][3]==CORRIDOR and r['fields'][7:10]==['1',body,'ACTIVE'] and r['seq']>exits[NPC]]
    api.require(onward and any(r['fields'][:3]==[NPC,'1','1'] and r['seq']>=onward[0]['seq'] for r in by['trip.step.v1']),'Missing actual onward WALK completion')
    return {'shared_carrier_steps':motion,'shared_vertical_steps':steps,'queue_orders':[int(r['fields'][6]) for r in queue],'terminal_sequences':exits,'onward_sequence':onward[0]['seq'],'commissioned_rooms':3,'capacity':2,'shaft_transfer_sections':commission['shaft_transfer_sections']}


def return_journal(events,player,body,api):
    by=collections.defaultdict(list)
    for r in events:by[r['kind']].append(r)
    api.require(not any(r['kind'].startswith(('lift.service.','lift.layout.','lift.car.create','lift.station.access','build.shaft.transfer','commission.phase','trip.start','trip.step','trip.cancel')) for r in events),'Return repeated commissioning or NPC trip')
    api.require(not any(by[k] for k in ('lift.player.cancel.v1','lift.ticket.cancel.v1','lift.ticket.withdraw.v1','lift.leg.cancel.v1','lift.ticket.exit.v1')),'Unexpected return cancellation or NPC exit')
    q=by['lift.ticket.queue.v1'];api.require(len(q)==1 and q[0]['fields']==[player,'3','0',SERVICE,TO,FROM,'3','WAITING','','PLAYER'],'Wrong or repeated return queue receipt')
    states=by['lift.ticket.state.v1'];api.require(len(states)==2 and all(r['fields']==[player,'3','0',SERVICE,TO,FROM,'3',state,CAR,'PLAYER'] for r,state in zip(states,('OFFERED','RIDING'))),'Wrong return boarding state or ticket identity')
    exits=by['lift.player.exit.v1'];api.require(len(exits)==1 and exits[0]['fields']==[player,'3','0',FROM] and q[0]['seq']<states[0]['seq']<states[1]['seq']<exits[0]['seq'],'Missing exact independent return EXIT')
    # All actual return movement groups must be carried by this sole new ticket.
    diag=partial_journal(events,player,api);expected=[(75,z) for z in range(8,4,-1)]+[(y,4) for y in range(75,65,-1)]+[(65,z) for z in range(4,8)]
    motion=diag['verified_motion'];api.require([tuple(map(int,m['position'].split(':')[:2])) for m in motion]==expected and all(m['riders']==[player] and states[1]['seq']<m['sequence']<exits[0]['seq'] for m in motion),'Missing exact 18 downward carrier steps with sole original return rider')
    api.require(not diag['open_ticket_receipts'] and all(phase=='VERIFIED' for phase in diag['group_phase_counts']),'Unresolved return group or custody')
    for r in by['person.update.v1']:
        f=r['fields'];api.require(f[0]==NPC and f[3]==CORRIDOR and f[7:10]==['1',body,'ACTIVE'],'Return changed original NPC body or anchor')
    return {'return_carrier_steps':expected,'queue_order':3,'terminal_sequence':exits[0]['seq'],'npc_body_preserved':body,'physical_group_counts':diag['group_phase_counts']}


def partial_journal(events,player,api):
    """Independent diagnostic facts, never a substitute for the strict oracle.
    Qualify the envelope separately; report custody, not inferred completed rides."""
    by=collections.defaultdict(list)
    for r in events:by[r['kind']].append(r)
    result={'strict_gate':'NOT_AUTHORIZED','commissioning':{'state':'UNQUALIFIED'}}
    try:result['commissioning']={'state':'MATCHED',**commissioned(by,api)}
    except Exception as ex:result['commissioning']['reason']=str(ex)
    tickets={};open_tickets={};attempts={};phases={};motion=[];exit_rows=[]
    for r in events:
        f=r['fields'];kind=r['kind']
        if kind=='lift.ticket.queue.v1':
            key=tuple(f[:3]);api.require(len(f)>=9 and key not in tickets and f[0] in (NPC,player) and f[3]==SERVICE and f[7:9]==['WAITING',''] and f[9:]==(['PLAYER'] if f[0]==player else []),'Unexpected partial queue identity')
            row={'person':f[0],'trip':f[1],'leg':f[2],'service':f[3],'from':f[4],'to':f[5],'order':int(f[6]),'queue_sequence':r['seq'],'state':'WAITING'};tickets[key]=row;open_tickets[key]=row
        elif kind=='lift.ticket.state.v1':
            key=tuple(f[:3]);row=open_tickets.get(key);api.require(row is not None and f[3:7]==[row['service'],row['from'],row['to'],str(row['order'])] and f[8]==CAR,'Unexpected partial ticket state identity')
            row['state']=f[7];row[f[7].lower()+'_sequence']=r['seq']
        elif kind in ('lift.player.exit.v1','lift.ticket.exit.v1'):
            key=tuple(f[:3]);row=open_tickets.get(key);api.require(row is not None and row['state']=='RIDING' and f[3]==row['to'] and (kind=='lift.player.exit.v1')==(f[0]==player),'Unexpected partial exit identity')
            row['state']='EXIT_RECEIPT';row['exit_sequence']=r['seq'];exit_rows.append(row);open_tickets.pop(key)
        elif kind=='cell.group.attempt.v1':
            attempts[f[0]]=f;phases[f[0]]='ATTEMPTED'
        elif kind=='cell.group.phase.v1':
            api.require(f[0] in attempts,'Partial group phase without attempt');phases[f[0]]=f[1];g=attempts[f[0]]
            if g[2]==CAR and re.fullmatch(r'\d+:\d+:iron:iron:glass',g[6]) and f[1]=='VERIFIED':
                motion.append({'sequence':r['seq'],'position':g[6],'riders':sorted(v['person'] for v in open_tickets.values() if v['state']=='RIDING')})
    cancel=[r for r in events if r['kind'] in ('lift.player.cancel.v1','lift.ticket.cancel.v1','lift.ticket.withdraw.v1','lift.leg.cancel.v1','trip.cancel.v1')]
    result.update(tickets=list(tickets.values()),open_ticket_receipts=list(open_tickets.values()),cancellation_events=cancel,custody_summary='REQUIRES_OWNER_REPLAY' if cancel else 'JOURNAL_EVENTS_ONLY',group_phase_counts=dict(collections.Counter(phases.values())),verified_motion=motion,shared_motion_count=sum(set(m['riders'])=={NPC,player} for m in motion))
    npc_exits=[v['exit_sequence'] for v in exit_rows if v['person']==NPC and v['to']==TO]
    onward=[r for r in by['person.update.v1'] if npc_exits and r['seq']>max(npc_exits) and r['fields'][0]==NPC and r['fields'][3]==CORRIDOR and r['fields'][7]=='1' and r['fields'][9]=='ACTIVE' and canonical_uuid(r['fields'][8])]
    result['npc_onward']=[{'sequence':r['seq'],'body':r['fields'][8]} for r in onward if any(t['fields'][:3]==[NPC,'1','1'] and t['seq']>=r['seq'] for t in by['trip.step.v1'])]
    return result


def partial_poses(folder,player,body,api):
    control=folder/'control';server=read_poses(control/'server-poses.tsv',('player','npc'),api);client=read_poses(control/'client-poses.tsv',('player',),api)['player']
    api.require(server['player'][0][1]==client[0][1]==player and body is not None and server['npc'][0][1]==body,'Partial pose actor identity mismatch')
    def egress(rows,y):
        hits=[p for p in rows if p[5] and not p[6] and abs(p[3]-y)<.03 and 40<=p[2]<47 and 16<=p[4]<19]
        return {'count':len(hits),'first':hits[0] if hits else None,'last':hits[-1] if hits else None}
    inside=lambda p:41<=p[2]<43 and 65.5<=p[3]<=74.5 and 1<=p[4]<3
    npc={p[0]:p for p in server['npc'] if inside(p)};shared=[p for p in server['player'] if inside(p) and p[0] in npc and abs(p[3]-npc[p[0]][3])<.05]
    return {'samples':{'server_player':len(server['player']),'server_npc':len(server['npc']),'client_player':len(client)},'final':{'server_player':server['player'][-1],'server_npc':server['npc'][-1],'client_player':client[-1]},'grounded_egress':{str(y):{'server':egress(server['player'],y),'client':egress(client,y)} for y in (65,70,75)},'shared_cabin_samples':len(shared)}


def cadence(folder,journal,api):
    """Quantify actual unit pose changes, not configured speed or wall time.
    Only correlate a role if all expected journal-derived unit steps match in
    chronological order. Rebounds are a separate observation, not a cause claim."""
    server=read_poses(folder/'control/server-poses.tsv',('player','npc'),api)
    results={};motion=journal['verified_motion']
    def axis(a,b):
        if a[0]==b[0] and abs(a[1]-b[1])==1:return 'z+' if b[1]>a[1] else 'z-'
        if a[1]==b[1] and abs(a[0]-b[0])==1:return 'y+' if b[0]>a[0] else 'y-'
        raise ValueError('Non-unit journal motion')
    for role,rows in server.items():
        actor=NPC if role=='npc' else rows[0][1]
        expected=[]
        for ticket in (t for t in journal['tickets'] if t['person']==actor):
            steps=[m for m in motion if actor in m['riders'] and ticket.get('riding_sequence',10**20)<=m['sequence']<ticket.get('exit_sequence',10**20)]
            if not steps:continue
            points=[tuple(map(int,m['position'].split(':')[:2])) for m in steps]
            # Terminal outgoing offset, even if the exit itself was not acknowledged.
            # If no complete outgoing path is present, leave cadence unqualified.
            if points[-1][1]!=7:continue
            points.append((points[-1][0],8));expected.append({'order':ticket['order'],'axes':[axis(a,b) for a,b in zip(points,points[1:])]})
        observed=[]
        for a,b in zip(rows,rows[1:]):
            if b[0]!=a[0]+1 or not all(41<=p[2]<43 and 65<=p[3]<=75 and 1<=p[4]<=11 for p in (a,b)) or (role=='player' and not (a[6] and b[6])):continue
            dx,dy,dz=(b[i]-a[i] for i in (2,3,4))
            if abs(dx)>.001:continue
            if abs(dy)<.001 and abs(abs(dz)-1)<.001:observed.append(('z+' if dz>0 else 'z-',b[0]))
            elif abs(dz)<.001 and abs(abs(dy)-1)<.001:observed.append(('y+' if dy>0 else 'y-',b[0]))
        signature=[a for t in expected for a in t['axes']]
        if not signature or signature!=[a for a,_ in observed]:
            results[role]={'state':'UNQUALIFIED','expected_unit_steps':len(signature),'observed_unit_steps':len(observed)};continue
        rides=[];off=0
        for t in expected:
            segment=observed[off:off+len(t['axes'])];off+=len(segment);spans={}
            for i,(direction,post) in enumerate(segment):
                span=spans.setdefault(direction,{'count':0,'first_post':post,'last_post':post,'interstep_posts':[]});span['count']+=1
                if i and segment[i-1][0]==direction:span['interstep_posts'].append(post-segment[i-1][1])
                span['last_post']=post
            # Same-role actual backward displacement between consecutive outward
            # unit observations. No inference that a particular packet caused it.
            outgoing=spans.get('z+');recoil=[]
            if outgoing:
                for a,b in zip(rows,rows[1:]):
                    if outgoing['first_post']<=a[0]<b[0]<=outgoing['last_post'] and b[0]==a[0]+1 and abs(b[3]-a[3])<.001 and .2<a[4]-b[4]<.999:
                        recoil.append(round(a[4]-b[4],3))
            rides.append({'order':t['order'],'observed_unit_steps':len(segment),'first_to_last_posts':segment[-1][1]-segment[0][1],'axes':spans,'outward_backward_samples':recoil})
        results[role]={'state':'MATCHED_UNIT_SIGNATURE','rides':rides}
    return results


def failed_phase_audit(folder,prior,previous,player,api,loader_check,token=None,profile=None,index=2,prior_body=None):
    result={'disposition':'FAILED_PHASE_DIAGNOSTICS_ONLY','rejoin_authorized':False}
    try:
        if token is not None:
            control=folder/'control';read=lambda name:api.read_signal(control,name,token)
            api.require((control/'request').read_text(encoding='utf-8').splitlines()==[token,str(index),WORLD],'Failed-phase request mismatch')
            api.require(read('test-profile')==profile and read('client-ready')=='READY' and read('world-claimed')==WORLD,'Failed-phase observer identity mismatch')
            result['observer']={'token':token,'profile':profile,'terminal':read('terminal'),'failure':read('client-failure'),'stop_request':read('stop-request')}
        api.require(not list(folder.glob('*.txt')),'Native crash report')
        text=(folder/'latest.log').read_text(encoding='utf-8',errors='replace');result['loader']=loader_check(text);life=api.parse_lifecycle(text)
        path=folder/'foundation-v1.journal';j=api.raw_boundaries(path,all_events=True);bound=verify_boundary(folder,life,j,api,prior)
        api.require(path.read_bytes().startswith(previous.read_bytes()),'Failed-phase journal prefix changed')
        result.update(boundary=bound,lifecycle=life,journal_sha256=j['sha256'],sequence=j['sequence'])
    except Exception as ex:result['envelope_error']=str(ex);return result
    appended=[r for r in j['selected_events'] if r['seq']>prior['seal']]
    try:result['journal']=partial_journal(appended,player,api)
    except Exception as ex:result['journal_error']=str(ex)
    try:
        bodies={r['fields'][8] for r in appended if r['kind']=='person.update.v1' and r['fields'][0]==NPC and r['fields'][7]=='1' and r['fields'][9]=='ACTIVE'}
        if index==3 and prior_body is not None:
            api.require(not bodies or bodies=={prior_body},'Return changed NPC identity');bodies={prior_body}
        api.require(len(bodies)==1 and canonical_uuid(next(iter(bodies))),'No unique actual NPC active body');result['npc_body_journal']=next(iter(bodies));result['poses']=partial_poses(folder,player,result['npc_body_journal'],api)
        if 'journal' in result:
            try:result['cadence']=cadence(folder,result['journal'],api)
            except Exception as ex:result['cadence_error']=str(ex)
    except Exception as ex:result['pose_error']=str(ex)
    return result


def record_failed_phase(e,installed,player,prior,previous,api,index=2,prior_body=None):
    # Never allow diagnostic collection to replace the primary failure or grant rejoin.
    try:
        stage=next(row for row in e.receipt['stages'] if row.get('name')==f'client-{index}')
        result=failed_phase_audit(e.evidence/f'client-{index}',prior,previous,player,api,lambda text:api.verify_ordinary_loader(text,installed,api),stage['token'],PROFILE,index,prior_body)
        if 'boundary' in result:
            path=e.evidence/f'client-{index}/foundation-v1.journal';copy=e.run/('positive-failed-audit.journal' if index==2 else 'positive-failed-return-audit.journal');before=api.sha(path);created=False
            try:
                api.require(not copy.exists(),'Diagnostic audit copy already exists');created=True;shutil.copy2(path,copy)
                body=result.get('npc_body_journal','-')
                e.log_command('positive-failed-replay-audit' if index==2 else 'positive-failed-return-replay-audit',[api.exe(e.jdk,'java'),'-cp',str(e.run/'positive-seed-classes')+os.pathsep+str(installed),'com.simblocktower.testfixture.PositiveMobilityAudit',copy,player,body,result['boundary']['binding'],'--diagnostic'],e.run,120)
                result['owner_replay']='OBSERVED_RESTORED_CUSTODY_ONLY'
            except Exception as ex:result['owner_replay_error']=str(ex)
            finally:
                if created:copy.unlink(missing_ok=True)
            api.require(api.sha(path)==before,'Diagnostic replay changed captured journal')
        e.receipt['positive_mobility'][f'failed_phase{index}_audit']=result;e.save()
    except Exception as ex:
        e.receipt['positive_mobility'][f'failed_phase{index}_audit']={'disposition':'UNQUALIFIED','reason':str(ex),'rejoin_authorized':False};e.save()


def replay_audit(e,installed,path,index,player,body,boundary,api):
    # Never open the actual stopped native save with this host-only tool.
    copy=e.run/('positive-audit-'+str(index)+'.journal');api.require(not copy.exists(),'Audit copy already exists');shutil.copy2(path,copy)
    before=api.sha(path)
    try:e.log_command('positive-replay-audit-'+str(index),[api.exe(e.jdk,'java'),'-cp',str(e.run/'positive-seed-classes')+os.pathsep+str(installed),'com.simblocktower.testfixture.PositiveMobilityAudit',copy,player,body,boundary['binding'],*(['--return-trip'] if index==3 else [])],e.run,120)
    finally:copy.unlink(missing_ok=True)
    api.require(api.sha(path)==before,'Replay audit changed captured journal')
    return 'PASS_SCOPED_EXACT_OWNER_REPLAY'


def initial_receipt():
    return {'scope':'TEST_ONLY_SYNTHETIC_CONSTRUCTION; ordinary commissioning, UI, mixed upward mobility, terminal contact, same-save readback and independent downward return separately required','human_acceptance':'NOT_RUN_NOT_A_PLAYTEST','product_construction':'NOT_RUN_SYNTHETIC_FIXTURE_ONLY'}

def run(e,api):
    e.receipt['positive_mobility']=initial_receipt();e.receipt['native_runs']=[];e.save()
    installed=e.stage_selected_client();prior=None;seed=None;player=None;body=None;previous=None;up_session=None
    for index in (1,2,3):
        api.require(api.sha(installed)==e.receipt['jar']['sha256'],'Product JAR changed')
        if index>1:api.require(api.one_world(e.client)==WORLD,'Wrong sole isolated world')
        try:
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
                row['journal_disposition']=return_journal(appended,player,body,api);row['physical']=return_physical(folder,player,body,sig,api)
            row['call_ack_sequence']=correlate_ack(sig['ack'],appended,player,api)
            api.require(sig['ack']==e.receipt['stages'][-1].get('call_monitor',{}).get('ACK'),'Captured ACK differs from host observation')
            row['landing_receipts']=landing_receipts((e.evidence/f'client-{index}-console.log').read_text(encoding='utf-8',errors='replace'),player,api,index)
            api.require(all(v['post']>sig['ack']['post'] for v in row['landing_receipts']),'Terminal contact precedes actual call ACK')
            if index==2:up_session=row['landing_receipts'][-1]['session']
            else:api.require(row['landing_receipts'][-1]['session']!=up_session,'Return reused earlier carrier session')
            try:row['cadence']=cadence(folder,partial_journal(appended,player,api),api)
            except Exception as ex:row['cadence_error']=str(ex)
            row['owner_replay']=replay_audit(e,installed,path,index,player,body,bound,api)
            e.receipt['native_runs'].append(row);e.save();prior=bound;previous=path
        except Exception:
            if index>1:record_failed_phase(e,installed,player,prior,previous,api,index,body)
            raise
    e.receipt['native']='PASS_SCOPED_BIDIRECTIONAL_POSITIVE_MOBILITY_WITH_SYNTHETIC_CONSTRUCTION';e.receipt['client']='PASS_SCOPED_TWO_ORDINARY_CALLS_AND_GROUNDED_EXITS';e.save();return PASS_STATE
