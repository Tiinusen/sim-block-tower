import sys, pathlib, shutil, subprocess, json, zipfile, uuid
from types import SimpleNamespace
sys.path.insert(0,'/tmp/forge-next/ws/scripts')
import native_activation as a
from native_scenarios import positive_mobility as p
root=pathlib.Path('/tmp/forge-next/positive-host-control-local');root.mkdir();client=root/'client';evidence=root/'evidence';first=evidence/'client-1';world=client/'saves'/p.WORLD;run=root/'run';run.mkdir();first.mkdir(parents=True)
with zipfile.ZipFile('/mnt/data/SBT-ACTIVATION-LATEST(1).zip') as z:
 for rel in ('foundation-v1.journal','level.dat','native-marker/'+p.MARKER.as_posix()):
  target=first/rel;target.parent.mkdir(parents=True,exist_ok=True);target.write_bytes(z.read('client-1/'+rel))
for src,dst in ((first/'foundation-v1.journal',world/'simblocktower/foundation-v1.journal'),(first/'level.dat',world/'level.dat'),(first/'native-marker'/p.MARKER,world/p.MARKER)):
 dst.parent.mkdir(parents=True,exist_ok=True);shutil.copy2(src,dst)
control=first/'control';control.mkdir();token=str(uuid.uuid4());(control/'request').write_text(token+'\n1\n-\n')
for k,v in {'test-profile':p.PROFILE,'client-ready':'READY','world-claimed':p.WORLD,'terminal':'READY_TO_STOP','seed-requested':p.WORLD,'seed-player':'00000000-0000-0000-0000-00000000abcd;220'}.items():(control/k).write_text(token+'\n'+v+'\n')
project=pathlib.Path('/tmp/forge-next/ws/scripts/native-positive');jar=root/'foundation-local-only.jar';subprocess.run(['jar','--create','--file',str(jar),'-C','/tmp/forge-next/ws/dist/test/active-foundation-ordinary-call-final/foundation-classes','.'],check=True)
def log(name,cmd,cwd,timeout):
 result=subprocess.run([str(x) for x in cmd],cwd=cwd,timeout=timeout,stdout=subprocess.PIPE,stderr=subprocess.STDOUT);(root/(name+'.txt')).write_bytes(result.stdout);print(name,result.returncode,result.stdout.decode(errors='replace'),flush=True);result.check_returncode()
e=SimpleNamespace(client=client,evidence=evidence,run=run,client_project=project,jdk=pathlib.Path('/usr/lib/jvm/java-21-openjdk-amd64'),receipt={'observer_inputs':{p.OBSERVER_ROOT+'/'+n:a.sha(project/n) for n in p.OBSERVER_FILES},'native_runs':[{'token':token}]},log_command=log)
prior,_=p.marker_parts(first/'native-marker'/p.MARKER,a);before={str(x.relative_to(first)):a.sha(x) for x in first.rglob('*') if x.is_file()};result=p.install_seed(e,jar,first,prior,a);assert before=={str(x.relative_to(first)):a.sha(x) for x in first.rglob('*') if x.is_file()};assert a.sha(world/'simblocktower/foundation-v1.journal')==result['journal_sha256'];print('HOST_INSTALL_PASS synthetic player/control, actual native input, local Foundation classes only',flush=True)
(root/'install-receipt.json').write_text(json.dumps({'boundary':'HOST_ONLY_SYNTHETIC_CONTROL_AND_LOCAL_FOUNDATION_CLASSES; original native input unmodified; no Minecraft','source_input_hashes':before,'fixture':result,'installed_marker_sha256':a.sha(world/p.MARKER),'local_class_jar_sha256':a.sha(jar)},indent=2)+'\n')
try:p.replay_audit(e,jar,world/'simblocktower/foundation-v1.journal',2,result['player'],'00000000-0000-0000-0000-00000000dcba',result,a)
except subprocess.CalledProcessError:
 assert 'exact single Fleet service/layout' in (root/'positive-replay-audit-2.txt').read_text();assert a.sha(world/'simblocktower/foundation-v1.journal')==result['journal_sha256'];print('HOST_REPLAY_NEGATIVE_PASS seed not commissioned',flush=True)
else:raise AssertionError('uncommissioned seed passed replay audit')
