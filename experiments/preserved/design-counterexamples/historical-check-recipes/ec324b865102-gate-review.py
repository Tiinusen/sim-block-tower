"""Verify source and raw provenance; no automated inference of full G-U0 acceptance."""
from pathlib import Path
import hashlib,zipfile,collections,sys
r=Path(sys.argv[1]); h=lambda b:hashlib.sha256(b).hexdigest(); k=r/'KALLKOD'
for prefix,manifest in [('KALLKOD','VERIFIERING/SHA256-KALLKOD.txt'),('DOKUMENTATION','SHA256-DOKUMENTATION.txt')]:
 p=r/prefix; rows=[line.split('  ',1) for line in (p/manifest).read_text().splitlines()]; assert len(rows)==len(set(n for _,n in rows));assert all(h((p/n).read_bytes())==d for d,n in rows);print(prefix,len(rows),'manifest hashes verified')
with zipfile.ZipFile(r/'EVIDENS/K3r10c-SOURCE-original.zip') as s,zipfile.ZipFile(r/'EVIDENS/K3r10c-PASS-original.zip') as a:
 assert s.testzip() is a.testzip() is None
 assert s.read('SHA256-SOURCE.txt')==a.read('SHA256-SOURCE.txt'); rows=[l.split('  ',1) for l in s.read('SHA256-SOURCE.txt').decode().splitlines()];assert all(h(s.read(n))==d for d,n in rows);print('K3r10c source hashes',len(rows))
 p='sbt-k3-evidence\\storage-phase1\\'; saved=[l.split('  ',1) for l in a.read(p+'SHA256-SAVED.txt').decode('utf-8-sig').splitlines()];assert all(h(a.read(p+n))==d.lower() for d,n in saved);print('K3r10c saved hashes',len(saved))
 actual=[(n,a.read(n)) for n in a.namelist() if n.endswith('.tsv')];assert len(actual)==1
 trace=[l.split('\t',3) for l in actual[0][1].decode().splitlines()];kinds=collections.Counter(l[2] for l in trace);print('K3r10c STEP',kinds['STEP'],'STEP_DONE',kinds['STEP_DONE'])
 for l in trace:
  if l[2].startswith('AUTH_') or l[2] in ('FINAL_LOGICAL','START','COMPLETE','STOP'):print(l[2],l[3])
 # Compare original physical Java source against the active complete source. Historical
 # stand-alone test included one OfficeProbeLayout test helper in src/main.
 physical={}; changed=[]
 for n in s.namelist():
  if not(n.startswith('src/main/java/') and n.endswith('.java')):continue
  q=next((x for x in (k/n,k/'adapter'/n,k/'adapter'/n.replace('src/main/','src/continuityprobe/'),k/n.replace('src/main/','src/test/')) if x.is_file()),None);assert q is not None,n
  key=q.relative_to(k).as_posix();physical[key]=h(s.read(n));
  if h(q.read_bytes())!=physical[key]:changed.append(key)
 active={p.relative_to(k).as_posix() for b in ('src/main/java','adapter/src/main/java','adapter/src/continuityprobe/java') for p in (k/b).rglob('*.java')};print('Physical Java files',len(physical),'changed',len(changed),'added',len(active-set(physical)))
 for n in sorted(changed):print('CHANGED',n)
 for n in sorted(active-set(physical)):print('NEW',n)
 # This confirms only known call sites, not a proof of all runtime behavior.
 refs=[]
 for b in ('src/main/java','adapter/src/main/java','adapter/src/continuityprobe/java'):
  for pth in (k/b).rglob('*.java'):
   for i,line in enumerate(pth.read_text().splitlines(),1):
    if 'certifyDiagnostic(' in line or 'installDiagnosticProjectedOfficeCommissioning(' in line:refs.append((pth.relative_to(k).as_posix(),i,line.strip()))
 for n,i,line in refs:print('DIAGNOSTIC',n,i,line)
 assert all(n.startswith('adapter/src/continuityprobe/') or 'public Optional<ProjectedCertificate> certifyDiagnostic(' in line or 'public void installDiagnosticProjectedOfficeCommissioning(' in line for n,i,line in refs)
 print('DIAGNOSTIC_ONLY_CALL_SITES confirmed; no product acceptance inferred')
 print('G-U0=OPEN; historical scoped PASS preserved; active native runtime not run')
