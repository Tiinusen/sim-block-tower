from pathlib import Path
import sys,zipfile,subprocess,tempfile,shutil,hashlib,os
R=Path(sys.argv[1]).resolve();A=Path(__file__).resolve().parent;K=R/'KALLKOD';selected=set(sys.argv[2:]);(A/'RESULTAT').mkdir(exist_ok=True)
archives=[('I0.18h-LOKAL-VERIFIERING.zip', 'fbd24992d37ada05d4042219e226c450ac1e909b4c8662f7242bfeaaaa8f3ab7'), ('I0.18l-M1.2-LOKAL-VERIFIERING.zip', '8d483acd4cfd0b2fc46ad5c901e0bab7d534207575cee77ed51500ad2a564331'), ('I0.18m-M1.2-LOKAL-VERIFIERING.zip', '0127dcefad5621d515553908a6a5bc2e4a413328f42b97d77cfb1c17695b8603')]
archives.append(('I0.18n-M1.2-LOKAL-VERIFIERING.zip', '7cf4666dbbfc10b0fb2f9ae4f59ed62babb830a312e6c843bf3b99fe652e252a'))
archives.append(('I0.18o-M1.2-LOKAL-VERIFIERING.zip', '076c1887b82c70a0ee74938fa692da80c5e6c15f1163441c17e7de5ad2320771'))
archives.append(('I0.18p-M1.2-LOKAL-VERIFIERING.zip', '36bb6f0d018fd2182ab7ee21847bf41aaef656e8497b36f8616bc7853e7647cf'))
archives.append(('I0.18q-M1.2-LOKAL-VERIFIERING.zip', '6c5cec56521ffde6b37286d8195a6d99ae34dec9fbe8cbc6740933579c6fed1a'))
archives.append(('I0.18s-M1.2-KONTAKT-VERIFIERING.zip', 'c227132d1dda38d5c3cbbf1f462041211e74c2ce6d05f65219141ff82eb53c28'))
archives.append(('I0.18t-M1.2-INTEGRATIONSVERIFIERING.zip', 'e567e89ab1f859ead25c4464a1e14c0fa4c969c7da8efee575ca0d26df64e26a'))
archives.append(('I0.18v-M1.2-VERIFIERING.zip', '32805e8ff8ba3bb668655d38adcca52865c9c5316b0be1371c480e2be281fc12'))
archives.append(('I0.18w-M1.2-VERIFIERING.zip', '9a46dfa2ace000f6690e39a035525b837792c975e7e859d2d61ddf54f2120902'))
archives.append(('I0.18x-M1.2-VERIFIERING.zip', '5a105d5c824f935ae47233df9897c6adbde0bef6ecfbba1be689c7f46eb2abcf'))
archives.append(('I0.18y-M1.2-VERIFIERING.zip', '1f8aa12dcdf4279789b310817db4ececb8c44a314ee3c0c157f23b25ad1c43f1'))
archives.append(('I0.18z-M1.2-VERIFIERING.zip', 'c4dda0624d6b77cc10bda6b5133c7f9282442b067d32c0ea8b5c8c53301dad96'))
archives.append(('I0.18za-M1.2-VERIFIERING.zip', '2c78bec6dceef061d049adff18990b29931bd90671c8c45d1ed5f304a85212e8'))
archives.append(('I0.18zb-M1.2-VERIFIERING.zip', '0981e075f29fe6f94fee50b9c0dce0770b9c2228c36106fe368afea5ff47c9e1'))
archives.append(('I0.18zc-M1.2-VERIFIERING.zip', '529d5bfadc385808832756e4058b0c2852f6883d691db57cc339526cf7eecb0a'))
archives.append(('I0.18zd-M1.2-VERIFIERING.zip', 'a6633ecd4b58c116d257028f7788012ff29888a1a122b5bc89ffe5ee6f92bb8c'))
archives.append(('I0.18ze-M1.2-VERIFIERING.zip', 'e4eb2ed6387de26756b3b719a415c045d98295604e2cce51e29445cfa1d823fb'))
archives.append(('I0.18zf-M1.2-VERIFIERING.zip', '7799bdfda2c9e2f2531d2f561f3a312e964d995804d02b2219c4fab0790edab3'))
archives.append(('I0.18zg-M1.2-VERIFIERING.zip', '43743ae8a0094c29d8282cf8f0e09f7582874b6c82617ca20605185993e4838b'))
archives.append(('I0.18zh-M1.2-VERIFIERING.zip', 'eaa844f1d705aae4e8ca18e17f16953458e86dff55355d64887c102b586c5d34'))
with tempfile.TemporaryDirectory(prefix='sbt-cabin-repro-') as tmp:
 T=Path(tmp);L=T/'LOCAL'
 for i,(name,digest) in enumerate(archives):
  p=R/'EVIDENS'/name;assert hashlib.sha256(p.read_bytes()).hexdigest()==digest
  with zipfile.ZipFile(p) as z:
   if i==0:z.extractall(T)
   else:
    for n in z.namelist():
     if n.startswith('PATCH/') and not n.endswith('/'):
      dest=L/n[6:];dest.parent.mkdir(parents=True,exist_ok=True);dest.write_bytes(z.read(n))
 for p in (A/'PATCH').rglob('*'):
  if p.is_file():
   dest=L/p.relative_to(A/'PATCH');dest.parent.mkdir(parents=True,exist_ok=True);shutil.copyfile(p,dest)
 core=T/'core';ad=T/'adapter';core.mkdir();ad.mkdir()
 def run(cmd):subprocess.run(list(map(str,cmd)),cwd=K,check=True,timeout=180)
 def wanted(n):return not selected or n in selected
 run(['javac','--release','21','-d',core,*sorted((K/'src').rglob('*.java'))])
 paths=[K/n for n in (L/'adapter-sources').read_text().splitlines() if n.startswith('adapter/')]
 paths+=sorted((K/'adapter/src/main/java').rglob('*.java'))+sorted((L/'stubs').rglob('*.java'))+sorted(L.glob('*Audit.java'))
 paths.append(K/'adapter/src/continuityprobe/test/com/simblocktower/foundation/OperationalAuthorityJournalAudit.java')
 run(['javac','--release','21','-cp',core,'-d',ad,*dict.fromkeys(paths),*sorted((K/'adapter/src/transportprobe/java').rglob('*.java'))])
 if wanted('PairPendingNegative'):
  old=A/'NEGATIVE/NativeStationPresence.java';neg=T/'negative-pair';neg.mkdir();run(['javac','--release','21','-cp',str(core)+os.pathsep+str(ad),'-d',neg,old,A/'NEGATIVE/PersonRegistry.java'])
  rejected=subprocess.run(['java','-cp',str(neg)+os.pathsep+str(core)+os.pathsep+str(ad),'com.simblocktower.k3.NativeSharedCapacityAudit'],cwd=K,text=True,capture_output=True,timeout=120)
  assert rejected.returncode!=0 and 'journal unavailable or commit pending' in rejected.stderr and 'NativeStationPresence.confirmedPairBody' in rejected.stderr,(rejected.returncode,rejected.stderr[-3000:])
  (A/'RESULTAT/pair-before.log').write_text(rejected.stdout+rejected.stderr);print('PAIR_PUSH_NEGATIVE_REPRODUCED original ZH callback',flush=True)
 if wanted('TransportClientBootstrapAudit'):
  old=A/'NEGATIVE/TransportInputStress.java';assert hashlib.sha256(old.read_bytes()).hexdigest()=='8bb9b26d21eb6e2a0974827723d006e67fe22f803c6d7c3782634c08cc4de559'
  neg=T/'negative';neg.mkdir();run(['javac','--release','21','-cp',str(core)+os.pathsep+str(ad),'-d',neg,old])
  rejected=subprocess.run(['java','-cp',str(neg)+os.pathsep+str(core)+os.pathsep+str(ad),'com.simblocktower.transportprobe.TransportClientBootstrapAudit','true'],cwd=K,text=True,capture_output=True,timeout=30)
  assert rejected.returncode!=0 and 'first frame did not traverse configured client endpoint; transport=null capacity=null' in rejected.stderr,(rejected.returncode,rejected.stdout,rejected.stderr)
  (A/'RESULTAT/bootstrap-before.log').write_text(rejected.stdout+rejected.stderr)
  print('CLIENT_BOOTSTRAP_NEGATIVE_REPRODUCED original ZG default launcher mode',flush=True)
  for switches,expected in [([],True),(['-Dsbt.test.transport=true'],True),(['-Dsbt.test.transport=false'],False),(['-Dsbt.test.transport=false','-Dsbt.test.capacity=true'],True)]:
   run(['java',*switches,'-cp',str(core)+os.pathsep+str(ad),'com.simblocktower.transportprobe.TransportClientBootstrapAudit',str(expected).lower()])
 if wanted('CapacityCompositionAudit'):run(['java','-cp',str(core)+os.pathsep+str(ad),'com.simblocktower.transportprobe.CapacityCompositionAudit',A/'RESULTAT/capacity-model-trace.tsv'])
 if wanted('CapacityCompositionAudit') or wanted('CapacityJournalAudit'):
  run(['javac','--release','21','-cp',core,'-d',core,A/'CapacityJournalAudit.java'])
  run(['java','-cp',core,'CapacityJournalAudit',A/'RESULTAT/capacity-model-trace.tsv.journal',A/'RESULTAT/capacity-model-trace.tsv'])
 if wanted('TransportIntegrationAudit'):run(['java','-Dsbt.test.transport=true','-cp',str(core)+os.pathsep+str(ad),'com.simblocktower.transportprobe.TransportIntegrationAudit',A/'RESULTAT/model-trace.tsv'])
 if wanted('ScaffoldIntegrationAudit'):run(['java','-Dsbt.test.transport=false','-cp',str(core)+os.pathsep+str(ad),'com.simblocktower.transportprobe.TransportIntegrationAudit',A/'RESULTAT/scaffold-model-trace.tsv'])
 if wanted('PlayerCarrierClientAudit'):run(['java','-cp',str(core)+os.pathsep+str(ad),'com.simblocktower.neoforge.PlayerCarrierClientAudit'])
 if wanted('NativePlayerCarrierAudit'):run(['java','-cp',str(core)+os.pathsep+str(ad),'com.simblocktower.k3.NativePlayerCarrierAudit',A/'RESULTAT/player-carrier.journal'])
 if wanted('NativeDockLifecycleAudit'):run(['java','-cp',str(core)+os.pathsep+str(ad),'com.simblocktower.k3.NativeDockLifecycleAudit',A/'RESULTAT/dock-lifecycle.journal'])
 for name in ['NativeCabinReadbackAudit','NativeLiftAccessAudit','NativeScaffoldAccessAudit','NativeFloorHandoffAudit','NativeVerticalScaffoldAudit','NativeShaftWorkAudit','NativeSharedCapacityAudit','NativeStationPresenceAudit','NativeInitialBodyAudit','NativeWalkingAudit']:
  if wanted(name):
   output=A/'RESULTAT'/(name+'.journal');output.unlink(missing_ok=True) # only regenerated model journal, never raw native evidence
   run(['java','-cp',str(core)+os.pathsep+str(ad),'com.simblocktower.k3.'+name,output])
 if wanted('LiftFleetScopeAudit'):run(['java','-cp',str(core)+os.pathsep+str(ad),'com.simblocktower.foundation.LiftFleetScopeAudit'])
 if wanted('DemandDwell'):run(['java','-cp',core,'com.simblocktower.foundation.LiftFleetSuite','demand-dwell'])
 if wanted('AsyncFoundationSuite'):run(['java','-cp',core,'com.simblocktower.foundation.AsyncFoundationSuite'])
 if wanted('PhysicalRounds'):run(['java','-cp',core,'com.simblocktower.foundation.SharedShaftSuite','physical-rounds'])
 if wanted('ManagedStationWork'):run(['java','-cp',core,'com.simblocktower.foundation.SharedShaftSuite','managed-work'])
 if wanted('LegacyStationWork'):run(['java','-cp',core,'com.simblocktower.foundation.SharedShaftSuite','legacy-work'])
 for name in ['WorksiteSuite','ConstructionSuite','AutonomousCrewSuite','LiftAutomationSuite','RuntimePostSuite','PersonTravelSuite','TransportRecoverySuite','HeadlessIntegrationSuite','HeadlessSaveSuite','CalendarTimelineSuite','ArchitectureGate','SourceMetrics']:
  if wanted(name):run(['java','-cp',core,'com.simblocktower.foundation.'+name])
