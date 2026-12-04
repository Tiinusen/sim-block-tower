"""Build the current scoped native transport candidate; no historical tests included."""
from pathlib import Path
import hashlib,sys,zipfile
HERE=Path(__file__).resolve().parent
K=HERE.parents[1];R=K.parent
out=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else R/'TESTER/SimBlockTower-I0.18zj-M1.2-CAPACITY-WINDOWS.zip'
files={}
def add(name,data):
    if name in files:raise ValueError('duplicate '+name)
    files[name]=data
def tree(base,prefix,pattern='*'):
    for p in sorted(base.rglob(pattern)):
        if p.is_file():add(prefix+p.relative_to(base).as_posix(),p.read_bytes())
for n in ('CONFIGURE-TEST-CLIENT.ps1','PREPARE-K3-MDK.ps1','TEST-CLIENT-OPTIONS.defaults.txt'):
    add(n,(HERE.parent/'launcher-k3'/n).read_bytes())
for n in ('00-START-K3-WINDOWS.bat','CHECK-K3-PACKAGE.ps1','EXPORT-K3-EVIDENCE.ps1','gradle.properties','src/main/templates/META-INF/neoforge.mods.toml','LAS-MIG.md'):
    add(n,(HERE/n).read_bytes())
tree(K/'src/main/java','src/main/java/','*.java')
tree(K/'adapter/src/main/java','src/main/java/','*.java')
tree(K/'adapter/src/transportprobe/java','src/main/java/','*.java')
tree(K/'adapter/src/main/resources','src/main/resources/')
assert not any('/k3/' in n for n in files if n.endswith('.java'))
manifest=''.join(f'{hashlib.sha256(v).hexdigest()}  {n}\n' for n,v in sorted(files.items()))
add('SHA256-SOURCE.txt',manifest.encode())
tree(R/'DOKUMENTATION','DOKUMENTATION/')
out.parent.mkdir(parents=True,exist_ok=True)
with zipfile.ZipFile(out,'w',zipfile.ZIP_DEFLATED,compresslevel=6) as z:
    for n,v in sorted(files.items()):z.writestr(n,v)
with zipfile.ZipFile(out) as z:
    assert z.testzip() is None and len(z.namelist())==len(set(z.namelist()))
    for line in z.read('SHA256-SOURCE.txt').decode().splitlines():
        h,n=line.split('  ',1);assert hashlib.sha256(z.read(n)).hexdigest()==h,n
print('PASS candidate ZIP and source manifest:',out,len(files),'entries',out.stat().st_size,'bytes; runtime NOT_RUN')
