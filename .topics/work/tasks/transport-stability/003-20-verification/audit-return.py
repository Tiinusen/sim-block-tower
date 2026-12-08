import sys,pathlib,json,hashlib,zipfile,io,re
# Usage: python audit-return.py WORKSPACE EXTRACTED_ORIGINAL_RETURN PREDECESSOR_CARRIER ORIGINAL_RETURN_ZIP
# Extract the original ZIP safely to a fresh directory first; keep all original member names.
w,root,prev,return_zip=map(pathlib.Path,sys.argv[1:]);sys.path.insert(0,str(w/'scripts'));import native_activation as a;from native_scenarios import positive_mobility as p
r=json.loads((root/'receipt.json').read_text());sha=lambda b:hashlib.sha256(b).hexdigest()
raw=zipfile.ZipFile(prev).read('001-3-sim-block-tower.workspace.zip');z=zipfile.ZipFile(io.BytesIO(raw));assert sha(raw)=='2633e0164595a69ca0df8bcd582ed64fb7b6dbb9ea21781bd6185518e276df20';counts={}
for key in ('inputs','build_inputs','observer_inputs'):
 assert all(sha(z.read(n))==v for n,v in r[key].items());counts[key]=len(r[key])
assert r['runner_sha256']==sha(z.read('scripts/native_activation.py'));sel=r['selected_scenario'];assert sel['module_sha256']==sha(z.read(sel['module'])) and sel['selection_sha256']==sha(z.read('scripts/selected-native-test.json'));assert r['jar']['sha256']==a.sha(root/'candidate.jar') and r['build']=='PASS_COMPILE_AND_INSPECTION'
first=root/'client-1';life=a.parse_lifecycle((first/'latest.log').read_text());j=a.raw_boundaries(first/'foundation-v1.journal',all_events=True);a.verify_empty_world(j,1,a);m=p.verify_boundary(first,life,j,a);player=(first/'control/seed-player').read_text().splitlines()[1].split(';')[0];seed=p.verify_seed(root/'positive-fixture',first/'foundation-v1.journal',player,m,a);assert seed==r['positive_mobility']['synthetic_seed']
def loader(text):
 paths=re.findall(r'^\s*- simblocktower \(jar\(([^\r\n]+)\)\)\s*$',text,re.M);assert paths==[r['native_runs'][0]['loader']['loaded_jar']];lists=re.findall(r'Mod List:\s*Name Version \(Mod Id\)\s*\n((?:[ \t]+[^\r\n]+\r?\n)+)',text);assert len(lists)==1 and sorted(re.findall(r'\(([a-z][a-z0-9_]+)\)\s*$',lists[0],re.M))==r['native_runs'][0]['loader']['mods'];return r['native_runs'][0]['loader']
assert loader((first/'latest.log').read_text())==r['native_runs'][0]['loader'];report=p.failed_phase_audit(root/'client-2',seed,root/'positive-fixture/seed.journal',player,a,loader,r['stages'][next(i for i,s in enumerate(r['stages']) if s['name']=='client-2')]['token'],'POSITIVE_MOBILITY_V1');assert not any(k.endswith('_error') for k in report),report
report.update(return_sha256=a.sha(return_zip),input_counts=counts,run=r['run_id'],overall=r['state'],error=r['error'],synthetic_seed=seed,first_boundary=m,third_boot='NOT_RUN',player=player,actual_marker=(root/'client-2/control/menu-selection').read_text().splitlines()[1]);print(json.dumps(report,indent=2))
