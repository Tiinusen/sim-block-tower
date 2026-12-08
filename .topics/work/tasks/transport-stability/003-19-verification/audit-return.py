"""Independent, read-only recheck of actual returned mixed-gate failure, not a PASS oracle.
Usage: python audit-return.py <predecessor carrier> <returned ZIP> <workspace>
The predecessor carrier is expected to have been qualified by Tiinex already.
"""
import collections, hashlib, io, json, pathlib, re, sys, tempfile, zipfile
P,Z,W=map(pathlib.Path,sys.argv[1:]);sys.path.insert(0,str(W/'scripts'))
import native_activation as a
from native_scenarios import positive_mobility as p
sha=lambda b:hashlib.sha256(b).hexdigest()
with zipfile.ZipFile(P) as c: raw=c.read('001-3-sim-block-tower.workspace.zip')
with zipfile.ZipFile(io.BytesIO(raw)) as predecessor,zipfile.ZipFile(Z) as z,tempfile.TemporaryDirectory() as d:
 root=pathlib.Path(d); names=z.namelist();assert len(names)==len(set(names));assert all(not pathlib.PurePosixPath(n).is_absolute() and '..' not in pathlib.PurePosixPath(n).parts and '\\' not in n for n in names)
 z.extractall(root);r=json.loads((root/'receipt.json').read_text());result={'return_sha256':a.sha(Z),'predecessor_archive_sha256':sha(raw),'run':r['run_id'],'input_counts':{}}
 for key in ('inputs','build_inputs','observer_inputs'):
  assert all(sha(predecessor.read(n))==v for n,v in r[key].items());result['input_counts'][key]=len(r[key])
 assert r['runner_sha256']==sha(predecessor.read('scripts/native_activation.py'))
 sel=r['selected_scenario'];assert sel['id']=='positive-mobility' and sha(predecessor.read(sel['module']))==sel['module_sha256'] and sha(predecessor.read('scripts/selected-native-test.json'))==sel['selection_sha256']
 assert r['jar']['sha256']==a.sha(root/'candidate.jar');assert r['build']=='PASS_COMPILE_AND_INSPECTION';assert all(s['exit']==0 for s in r['stages']) and len(r['stages'])==10
 result['jar_sha256']=r['jar']['sha256'];result['stages']=[{'name':s['name'],'exit':s['exit']} for s in r['stages']];result['overall']=r['state'];result['error']=r['error'];result['boots']=[]
 for i in (1,2):
  f=root/f'client-{i}';text=(f/'latest.log').read_text();life=a.parse_lifecycle(text);j=a.raw_boundaries(f/'foundation-v1.journal',all_events=True);token=(f/'control/request').read_text().splitlines()[0];sig=p.signals(f,i,token,a)
  paths=re.findall(r'^\s*- simblocktower \(jar\(([^\r\n]+)\)\)\s*$',text,re.M);assert paths==[r['native_runs'][0]['loader']['loaded_jar']]
  lists=re.findall(r'Mod List:\s*Name Version \(Mod Id\)\s*\n((?:[ \t]+[^\r\n]+\r?\n)+)',text);assert len(lists)==1 and sorted(re.findall(r'\(([a-z][a-z0-9_]+)\)\s*$',lists[0],re.M))==r['native_runs'][0]['loader']['mods']
  if i==1:
   a.verify_empty_world(j,1,a);m=p.verify_boundary(f,life,j,a);player=sig['player'];seed=p.verify_seed(root/'positive-fixture',f/'foundation-v1.journal',player,m,a);assert seed==r['positive_mobility']['synthetic_seed'];assert r['native_runs'][0]['journal_sha256']==j['sha256'];result['seed']=seed
  else:
   assert (f/'foundation-v1.journal').read_bytes().startswith((root/'positive-fixture/seed.journal').read_bytes());m=p.verify_boundary(f,life,j,a,seed);body=sig['body']
  result['boots'].append({'lifecycle':life,'boundary':m,'journal_sha256':j['sha256'],'signals':sig,'loader_path':paths[0]})
 ev=[v for v in j['selected_events'] if v['seq']>seed['seal']]; by=collections.defaultdict(list)
 for e in ev:by[e['kind']].append(e)
 result['events']={k:by[k] for k in ('commission.phase.v1','lift.service.v1','build.shaft.transfer.v1','lift.station.access.v2','lift.ticket.queue.v1','lift.ticket.state.v1','lift.ticket.exit.v1','lift.player.exit.v1','trip.step.v1','person.update.v1')}
 groups=by['cell.group.attempt.v1'];phases=by['cell.group.phase.v1'];assert len(groups)==len(phases)==98 and {v['fields'][0] for v in groups}=={v['fields'][0] for v in phases} and all(v['fields'][1]=='VERIFIED' for v in phases);result['verified_physical_groups']=98
 assert len(by['lift.ticket.queue.v1'])==3 and len(by['lift.player.exit.v1'])==2 and len(by['lift.ticket.exit.v1'])==1
 for name,call,expected in [('strict_journal',lambda:p.positive_journal(ev,player,body,a),'Mixed queue order or scope'),('strict_physical',lambda:p.physical(f,2,player,body,a),'No actual mixed-cabin vertical motion or client armed observation')]:
  try:call();raise AssertionError('Expected strict gate failure')
  except RuntimeError as e:assert str(e)==expected;result[name]={'state':'REJECTED','reason':str(e)}
 server=p.read_poses(f/'control/server-poses.tsv',('player','npc'),a);client=p.read_poses(f/'control/client-poses.tsv',('player',),a)['player'];assert server['player'][0][1]==client[0][1]==player and server['npc'][0][1]==body
 result['poses']={'server_player_samples':len(server['player']),'server_npc_samples':len(server['npc']),'client_player_samples':len(client),'server_player_final':server['player'][-1],'server_npc_final':server['npc'][-1],'client_player_final':client[-1]}
 for y in (70,75):
  for role,rows in [('server',server['player']),('client',client)]:
   hits=[v for v in rows if abs(v[3]-y)<.03 and v[5] and not v[6] and 40<=v[2]<47 and 16<=v[4]<19];assert hits;result['poses'][f'{role}_grounded_egress_y{y}']={'count':len(hits),'first':hits[0],'last':hits[-1]}
 result['third_boot']='NOT_RUN';print(json.dumps(result,indent=2))
