"""Local falsification checks for the activation runner, not Minecraft or NeoForge evidence."""
import hashlib, json, pathlib, struct, tempfile, unittest, uuid, zipfile, sys
import native_activation as a


def frame(seq, kind, fields):
    def utf(s):
        b=s.encode('ascii'); return struct.pack('>H',len(b))+b
    body=struct.pack('>qI',seq,1)+utf(kind)+struct.pack('>I',len(fields))+b''.join(utf(v) for v in fields)
    return struct.pack('>III',0x53425432,1,len(body))+body+hashlib.sha256(body).digest()


class Checks(unittest.TestCase):
    def setUp(self):
        self.save=str(uuid.uuid4()); self.s1=str(uuid.uuid4()); self.s2=str(uuid.uuid4()); self.digest=hashlib.sha256(b'').hexdigest()
        self.first=frame(1,'save.bind.v1',[self.save])+frame(2,'save.world.open.v1',[self.save,self.s1])+frame(3,'save.world.seal.v1',[self.save,self.s1,'3',self.digest])
        self.second=self.first+frame(4,'save.world.open.v1',[self.save,self.s2])+frame(5,'save.world.seal.v1',[self.save,self.s2,'5',self.digest])
        self.root=a.ROOT/'dist/test'; self.root.mkdir(parents=True,exist_ok=True)
        self.tmp=tempfile.TemporaryDirectory(dir=self.root,prefix='activation-checks-'); self.addCleanup(self.tmp.cleanup); self.p=pathlib.Path(self.tmp.name)
    def journal(self,data):
        p=self.p/'journal'; p.write_bytes(data); return a.raw_boundaries(p)
    def life(self,seq,matched,session,seal):
        return a.parse_lifecycle(f'SBT_ACTIVATION mod_loaded\nSBT_ACTIVATION bound save={self.save} sequence={seq} matched_sequence={matched} matched_session={session}\nSBT_ACTIVATION first_post save={self.save}\nSBT_ACTIVATION seal_ack_and_close save={self.save} sequence={seal} posts=4\n')
    def test_good_restart_and_stale_marker(self):
        one=a.verify_boundary(self.life(2,0,'none',3),self.journal(self.first))
        two=a.verify_boundary(self.life(4,3,self.s1,5),self.journal(self.second),one)
        self.assertEqual(two['session'],self.s2)
        with self.assertRaises(RuntimeError): a.verify_boundary(self.life(4,2,self.s1,5),self.journal(self.second),one)
    def test_corrupt_or_truncated_journal(self):
        for data in (self.first[:-1],self.first[:-1]+bytes([self.first[-1]^1])):
            with self.assertRaises(RuntimeError): self.journal(data)
    def test_duplicate_or_failed_lifecycle(self):
        for text in ('SBT_ACTIVATION mod_loaded\n'*2,'SBT_ACTIVATION stop_failed'):
            with self.assertRaises(RuntimeError): a.parse_lifecycle(text)
    def test_dependency_gate(self):
        f=a.FOUNDATION+'X'; b=a.ADAPTER+'Y'; known=[f,b]
        good=f'{f} -> java.lang.Object java.base\n{b} -> {f} candidate.jar\n'
        self.assertEqual(a.inspect_dependencies(good,known)['checked_classes'],2)
        for bad in (good+f'{f} -> {b} candidate.jar\n',good+f'{b} -> com.simblocktower.foundation.ArchitectureGate not found\n',good.splitlines()[0]):
            with self.assertRaises(RuntimeError): a.inspect_dependencies(bad,known)
    def test_archive_traversal(self):
        p=self.p/'bad.zip'
        with zipfile.ZipFile(p,'w') as z: z.writestr('../escape','bad')
        with self.assertRaises(RuntimeError): a.safe_extract(p,self.p/'dest')
        self.assertFalse((self.p/'escape').exists())
    def test_candidate_members(self): self.assertEqual(len(a.source_members()),121)
    def test_failed_stage_and_evidence(self):
        e=a.Execution('test')
        with self.assertRaises(RuntimeError): e.log_command('negative-exit',[sys.executable,'-c','raise SystemExit(7)'],e.run,10)
        self.assertEqual(e.receipt['stages'][-1]['exit'],7)
        with self.assertRaises(Exception) as err: e.log_command('negative-timeout',[sys.executable,'-c','import time;time.sleep(20)'],e.run,0.2)
        self.assertIsInstance(err.exception,__import__('subprocess').TimeoutExpired)
        e.receipt['state']='SYNTHETIC_NEGATIVE_CONTROL'; result=e.export()
        with zipfile.ZipFile(result) as z:
            self.assertIsNone(z.testzip()); self.assertEqual(json.loads(z.read('receipt.json'))['state'],'SYNTHETIC_NEGATIVE_CONTROL')


    def signal(self,control,name,token,value):
        (control/name).write_text(token+'\n'+value+'\n',encoding='utf-8')
    def fake_client(self,source,*args):
        import subprocess
        child=subprocess.Popen([sys.executable,'-c',source,*map(str,args)],**a.process_group())
        self.addCleanup(lambda: a.terminate_tree(child) if child.poll() is None else None)
        return child
    def test_observer_source_boundary(self):
        members=a.observer_members()
        self.assertEqual(len(members),7)
        self.assertFalse(any('activationtest' in n for n in a.source_members()))
        self.assertIn("runtimeOnly files('../evidence/candidate.jar')",
                      (a.ROOT/'scripts/native-client/build.gradle').read_text())
    def test_client_protocol_two_sessions(self):
        control=self.p/'control'
        token=a.prepare_control(control,1)
        world='New World åäö'
        for name,value in [('client-ready','READY'),('world-claimed',world),('terminal','READY_TO_STOP')]:
            self.signal(control,name,token,value)
        child=self.fake_client('raise SystemExit(0)')
        observed=a.watch_client(child,control,token,startup=2,world_wait=2,run_wait=2,shutdown=2,poll=.01)
        self.assertEqual(observed['world'],world)
        token2=a.prepare_control(control,2,world)
        self.assertNotEqual(token,token2)
        self.assertEqual((control/'request').read_text().splitlines(),[token2,'2',world])
        self.assertTrue((control.with_name('control-phase1')/'terminal').exists())
        self.signal(control,'terminal',token,'READY_TO_STOP')
        with self.assertRaises(RuntimeError): a.read_signal(control,'terminal',token2)
    def test_client_timeout_requests_graceful_stop(self):
        control=self.p/'control'; token=a.prepare_control(control,1)
        child=self.fake_client('''
import pathlib,sys,time
path=pathlib.Path(sys.argv[1])
until=time.monotonic()+3
while time.monotonic()<until:
    if path.exists(): raise SystemExit(0)
    time.sleep(.01)
raise SystemExit(9)
''',control/'stop-request')
        with self.assertRaisesRegex(RuntimeError,'Client deadline exceeded'):
            a.watch_client(child,control,token,startup=.1,grace=2,poll=.01)
        self.assertEqual(child.poll(),0)
        self.assertEqual(a.read_signal(control,'stop-request',token),'TIMEOUT_OR_FAILURE')
        self.assertIsNone(a.read_signal(control,'terminal',token))
    def test_client_exit_zero_before_terminal_rejected(self):
        control=self.p/'control'; token=a.prepare_control(control,1)
        self.signal(control,'client-ready',token,'READY')
        child=self.fake_client('raise SystemExit(0)')
        with self.assertRaisesRegex(RuntimeError,'before qualified terminal'):
            a.watch_client(child,control,token,startup=1,poll=.01)
    def test_wrong_restart_and_failed_observer(self):
        for i in range(2):
            control=self.p/f'control-{i}'; token=a.prepare_control(control,1)
            self.signal(control,'client-ready',token,'READY')
            self.signal(control,'world-claimed',token,'Wrong' if i==0 else 'Expected')
            self.signal(control,'terminal',token,'READY_TO_STOP' if i==0 else 'FAIL')
            child=self.fake_client('raise SystemExit(0)')
            with self.assertRaisesRegex(RuntimeError,'Wrong restart world|Observer reported FAIL'):
                a.watch_client(child,control,token,'Expected',startup=1,poll=.01,grace=.5)
    def test_restart_requires_qualified_prior_markers(self):
        control=self.p/'control'; token=a.prepare_control(control,1)
        self.signal(control,'client-ready',token,'READY')
        self.signal(control,'world-claimed',token,'Expected')
        with self.assertRaises(RuntimeError): a.prepare_control(control,2,'Expected')
        self.signal(control,'terminal',token,'READY_TO_STOP')
        self.signal(control,'stop-request',token,'TIMEOUT_OR_FAILURE')
        with self.assertRaises(RuntimeError): a.prepare_control(control,2,'Expected')
    def test_sole_disposable_world(self):
        client=self.p/'client'; world=client/'saves'/'New World'; world.mkdir(parents=True)
        (world/'level.dat').write_bytes(b'local synthetic marker')
        self.assertEqual(a.one_world(client),'New World')
        (world.parent/'Other').mkdir()
        with self.assertRaises(RuntimeError): a.one_world(client)
    def test_latest_result_atomic_and_replaced(self):
        from unittest.mock import patch
        with patch.object(a,'ROOT',self.p):
            e=a.Execution('test'); e.receipt['state']='BLOCKED_OR_FAILED'; e.receipt['error']='first'
            first=e.export(); latest=self.p/'dist/test/SBT-ACTIVATION-LATEST.zip'
            self.assertEqual(a.sha(first),a.sha(latest))
            e2=a.Execution('test'); e2.receipt['state']='BLOCKED_OR_FAILED'; e2.receipt['error']='second'
            second=e2.export()
            self.assertEqual(a.sha(second),a.sha(latest))
            self.assertNotEqual(a.sha(first),a.sha(latest))
            with zipfile.ZipFile(latest) as z:
                self.assertIsNone(z.testzip())
                self.assertEqual(json.loads(z.read('receipt.json'))['error'],'second')

if __name__=='__main__': unittest.main(verbosity=2)
