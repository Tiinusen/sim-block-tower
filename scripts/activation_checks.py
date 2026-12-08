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
    def test_wrapper_staging_exact_and_checksum(self):
        from unittest.mock import patch
        root=self.p/'project'; root.mkdir()
        original=a.ROOT
        ids={}
        for name in a.WRAPPER_FILES:
            dest=root/name; dest.parent.mkdir(parents=True,exist_ok=True)
            dest.write_bytes((original/name).read_bytes()); ids[name]=a.sha(dest)
        stage=self.p/'staged'; stage.mkdir()
        with patch.object(a,'ROOT',root):
            launch=a.stage_wrapper(stage,ids)
            self.assertTrue(launch.is_file())
            self.assertEqual({name:a.sha(stage/name) for name in a.WRAPPER_FILES},ids)
            props=(stage/'gradle/wrapper/gradle-wrapper.properties').read_text()
            self.assertIn('distributionSha256Sum='+a.GRADLE_SHA,props)
            self.assertIn('gradle-'+a.GRADLE+'-bin.zip',props)
            (root/'gradlew').write_text('tampered')
            with self.assertRaisesRegex(RuntimeError,'Wrapper source identity changed'):
                a.stage_wrapper(self.p/'another',ids)

    def test_full_foundation_gate_is_strict(self):
        import copy
        err='Exception in thread "main" java.nio.file.AccessDeniedException: directory\n' + '\n'.join([
            'sun.nio.fs.WindowsFileSystemProvider.newFileChannel', 'java.nio.channels.FileChannel.open',
            'com.simblocktower.foundation.HeadlessSave.forceDirectory(HeadlessSave.java:101)',
            'com.simblocktower.foundation.HeadlessSave.initialize(HeadlessSave.java:53)'])
        results=[{'suite':a.FOUNDATION+str(i),'exit':0,'err':''} for i in range(52)]
        results += [{'suite':a.FOUNDATION+n,'exit':1,'err':err} for n in ('HeadlessIntegrationSuite','HeadlessSaveSuite')]
        d={'results':results,'compile':[{'exit':0},{'exit':0}],'negative_control':{'passed':True}}
        for mode,windows in [('test',True),('build',True),('test',False)]:
            with self.assertRaises(RuntimeError): a.foundation_disposition(d,1,mode,windows)
        for change in ('extra_failure','wrong_error','compile','negative','missing','timeout'):
            bad=copy.deepcopy(d)
            if change=='extra_failure': bad['results'][0]['exit']=1
            if change=='wrong_error': bad['results'][-1]['err']='other error'
            if change=='compile': bad['compile'][0]['exit']=1
            if change=='negative': bad['negative_control']['passed']=False
            if change=='missing': bad['results'].pop()
            if change=='timeout': bad['results'][-1]['exit']=None
            with self.assertRaises(RuntimeError): a.foundation_disposition(bad,1,'test',True)
        for r in d['results']: r['exit']=0
        self.assertEqual(a.foundation_disposition(d,0,'build',True),'PASS_54_OF_54')

    def test_selected_scope_does_not_run_foundation(self):
        from unittest.mock import patch
        with patch.object(a.Execution,'log_command',return_value=0) as call:
            e=a.Execution('test'); e.jdk=self.p
            e.prepare_verification()
            self.assertEqual(e.receipt['foundation_disposition'],'NOT_RUN_SCOPED_NATIVE_ONLY')
            self.assertEqual(e.receipt['preservation_checks'],'NOT_RUN_SCOPED_NATIVE_ONLY')
            self.assertEqual([x.args[0] for x in call.call_args_list],['compile-native-architecture-gate'])
            self.assertEqual(e.gate_classes,e.run/'architecture-gate-classes')
        with patch.object(a.Execution,'log_command',side_effect=RuntimeError('synthetic gate failure')) as call:
            e=a.Execution('build'); e.jdk=self.p
            with self.assertRaisesRegex(RuntimeError,'synthetic gate failure'): e.prepare_verification()
            self.assertEqual(call.call_args.args[0],'foundation')
            self.assertEqual(e.receipt['foundation_disposition'],'NOT_RUN')

    def test_fresh_output_and_exclusive_lock(self):
        from unittest.mock import patch
        import subprocess
        with patch.object(a,'ROOT',self.p):
            (self.p/'src').mkdir(); keep=self.p/'src'/'keep'; keep.write_text('source')
            old=self.p/'dist'/'test'/'SBT-ACTIVATION-LATEST.zip'; old.parent.mkdir(parents=True); old.write_bytes(b'old')
            with a.run_lock():
                # Actual second OS process uses the same lock, not a mock.
                code='import sys,pathlib; sys.path.insert(0,sys.argv[1]); import native_activation as a; a.ROOT=pathlib.Path(sys.argv[2]); exec("with a.run_lock(): a.clean_output()")'
                child=subprocess.run([sys.executable,'-B','-c',code,str(pathlib.Path(a.__file__).parent),str(self.p)],capture_output=True,timeout=10)
                self.assertNotEqual(child.returncode,0)
                self.assertIn(b'dist has not been touched',child.stderr)
                self.assertTrue(old.exists())
                a.clean_output()
                self.assertEqual(list((self.p/'dist').iterdir()),[])
                self.assertEqual(keep.read_text(),'source')
            with a.run_lock(): a.clean_output()

    def test_cleanup_refuses_redirect_and_file(self):
        from unittest.mock import patch
        with patch.object(a,'ROOT',self.p):
            target=self.p/'keep'; target.mkdir(); (target/'witness').write_text('keep')
            out=self.p/'dist'; out.write_text('not a directory')
            with self.assertRaisesRegex(RuntimeError,'non-directory'): a.clean_output()
            out.unlink()
            try: out.symlink_to(target,target_is_directory=True)
            except OSError: self.skipTest('Host cannot create test symlink')
            with self.assertRaisesRegex(RuntimeError,'redirected'): a.clean_output()
            self.assertEqual((target/'witness').read_text(),'keep')

    def test_live_output_and_silent_heartbeat(self):
        import contextlib, io, subprocess
        path=self.p/'live.log'; output=io.StringIO()
        with path.open('wb') as log, contextlib.redirect_stdout(output):
            proc=subprocess.Popen([sys.executable,'-u','-c','import time;print("early marker");time.sleep(.35);print("final marker")'],stdout=log,stderr=subprocess.STDOUT,**a.process_group())
            try: self.assertEqual(a.wait_visible(proc,'live-probe',2,a.LiveLog(path),heartbeat=.08,poll=.02),0)
            finally:
                if proc.poll() is None: a.terminate_tree(proc)
        seen=output.getvalue()
        self.assertIn('early marker',seen); self.assertIn('[live-probe] running:',seen); self.assertIn('final marker',seen)
        self.assertLess(seen.index('early marker'),seen.index('final marker'))
        self.assertEqual(path.read_text().splitlines(),['early marker','final marker'])

    def test_fresh_preflight_failure_replaces_stale_latest(self):
        from unittest.mock import patch
        with patch.object(a,'ROOT',self.p), patch.object(a,'load_scenario',return_value=(None,{'id':'fixture'})), patch.object(a.Execution,'preflight',side_effect=RuntimeError('synthetic preflight blocked')):
            latest=self.p/'dist/test/SBT-ACTIVATION-LATEST.zip'; latest.parent.mkdir(parents=True); latest.write_bytes(b'stale')
            self.assertEqual(a.execute_fresh('test'),1)
            with zipfile.ZipFile(latest) as z:
                self.assertIsNone(z.testzip()); data=json.loads(z.read('receipt.json'))
                self.assertEqual(data['state'],'BLOCKED_OR_FAILED')
                self.assertIn('synthetic preflight blocked',data['error'])
                self.assertEqual(data['foundation_disposition'],'NOT_RUN')

    def test_client_options_and_compressed_marker(self):
        import gzip
        defaults=(a.ROOT/'scripts/native-client/TEST-CLIENT-OPTIONS.defaults.txt').read_text()
        text=a.client_options(defaults)
        self.assertIn('fullscreen:true\n',text)
        self.assertIn('narrator:0\n',text)
        self.assertNotIn('\\n',text)
        self.assertTrue(all(':' in line for line in text.splitlines()))
        raw=b'fixture binding'
        self.assertEqual(a.marker_payload(gzip.compress(raw)),raw)
        self.assertEqual(a.marker_payload(raw),raw)
        with self.assertRaises((OSError, EOFError)): a.marker_payload(b'\x1f\x8b')

    def test_classpath_roots_and_diagnostics(self):
        cache=self.p/'toolchain'/'g'/'caches'; cache.mkdir(parents=True)
        project=self.p/'project'/'build'; project.mkdir(parents=True)
        outside=self.p/'outside'; outside.mkdir()
        roots={'gradle-cache':cache,'project-build':project}
        jars=[]
        for target in (cache/'one.jar',project/'two.jar',outside/'escape.jar'):
            with zipfile.ZipFile(target,'w') as z: z.writestr('fixture.txt','synthetic')
            jars.append(target)
        for key,path in zip(roots,jars):
            data=a.classpath_artifact(str(path),roots)
            self.assertEqual(data['root'],key)
            self.assertEqual(data['path'],path.name)
            self.assertEqual(data['sha256'],a.sha(path))
        with self.assertRaisesRegex(RuntimeError,'outside allowed roots'): a.classpath_artifact(str(jars[2]),roots)
        with self.assertRaisesRegex(RuntimeError,'inaccessible or missing'): a.classpath_artifact(str(cache/'absent.jar'),roots)
        with self.assertRaisesRegex(RuntimeError,'non-JAR suffix'): a.classpath_artifact(str(cache/'file.txt'),roots)
        bad=cache/'bad.jar'; bad.write_bytes(b'not a jar')
        with self.assertRaisesRegex(RuntimeError,'not a ZIP/JAR'): a.classpath_artifact(str(bad),roots)
        folder=cache/'folder.jar'; folder.mkdir()
        with self.assertRaisesRegex(RuntimeError,'not a regular file'): a.classpath_artifact(str(folder),roots)
        link=cache/'redirect.jar'
        try: link.symlink_to(jars[2])
        except OSError: return
        with self.assertRaisesRegex(RuntimeError,'resolved outside allowed roots'): a.classpath_artifact(str(link),roots)

    def test_long_classpath_artifact(self):
        root=self.p/'cache'; root.mkdir()
        folder=root/('a'*70)/('b'*70)/('c'*70)
        a.windows_io_path(folder).mkdir(parents=True)
        p=folder/'artifact.jar'
        with zipfile.ZipFile(a.windows_io_path(p),'w') as z: z.writestr('data','long path fixture')
        self.assertGreater(len(str(p)),260)
        record=a.classpath_artifact(str(p),{'gradle-cache':root})
        self.assertEqual(record['sha256'],a.sha(a.windows_io_path(p)))
        self.assertGreater(record['path_length'],260)

    def make_legacy_cache(self,project):
        cache=project/'dist/cache'; cache.mkdir(parents=True)
        (cache/'owner.txt').write_text(a.CACHE_OWNER)
        home=cache/'g'; home.mkdir()
        return cache,home

    def test_standard_home_and_output_boundary(self):
        from unittest.mock import patch
        project=self.p/'project'; project.mkdir()
        external=self.p/'user-home'/'gradle'; external.mkdir(parents=True)
        witness=external/'cache-witness'; witness.write_bytes(b'cached')
        with patch.object(a,'ROOT',project):
            self.assertEqual(a.CACHE_POLICY,'standard-gradle-home')
            cache,legacy=self.make_legacy_cache(project)
            marker=legacy/'old-dependency'; marker.write_bytes(b'legacy')
            self.assertEqual(a.standard_gradle_home({'GRADLE_USER_HOME':str(external)}),external.resolve())
            for name in ('main/mod/old.jar','test/SBT-ACTIVATION-LATEST.zip',
                         'test/compiled/old.class','test/client/saves/world/level.dat','unknown.log'):
                p=project/'dist'/name; p.parent.mkdir(parents=True,exist_ok=True); p.write_bytes(b'old')
            with a.run_lock(): a.clean_output()
            self.assertEqual(list((project/'dist').iterdir()),[cache])
            self.assertEqual(witness.read_bytes(),b'cached')
            self.assertEqual(marker.read_bytes(),b'legacy')
            with self.assertRaisesRegex(RuntimeError,'outside the project'):
                a.standard_gradle_home({'GRADLE_USER_HOME':str(legacy)})
            with self.assertRaisesRegex(RuntimeError,'must be absolute'):
                a.standard_gradle_home({'GRADLE_USER_HOME':'relative'})
            with patch.object(pathlib.Path,'home',return_value=self.p/'user-home'):
                self.assertEqual(a.standard_gradle_home({}),self.p/'user-home'/'.gradle')

    def test_cleanup_refuses_configured_user_home_before_removal(self):
        from unittest.mock import patch
        project=self.p/'project'; project.mkdir()
        old=project/'dist/test/SBT-ACTIVATION-LATEST.zip'
        old.parent.mkdir(parents=True); old.write_bytes(b'keep')
        with patch.object(a,'ROOT',project), patch.dict(a.os.environ,{'GRADLE_USER_HOME':str(old.parent)}):
            with self.assertRaisesRegex(RuntimeError,'outside the project'):
                a.clean_output()
            self.assertEqual(old.read_bytes(),b'keep')

    def test_cleanup_refuses_unowned_cache(self):
        from unittest.mock import patch
        with patch.object(a,'ROOT',self.p):
            cache=self.p/'dist/cache'; cache.mkdir(parents=True)
            p=cache/'unowned'; p.write_bytes(b'keep')
            with self.assertRaisesRegex(RuntimeError,'ownership marker'):
                a.clean_output()
            self.assertEqual(p.read_bytes(),b'keep')

    def test_cleanup_retries_then_fails_closed(self):
        from unittest.mock import patch
        with patch.object(a,'ROOT',self.p):
            cache,home=self.make_legacy_cache(self.p)
            old=self.p/'dist/test'; old.mkdir()
            (old/'old.zip').write_bytes(b'old')
            real_rmtree=a.shutil.rmtree
            attempts=[]
            def transient(path):
                attempts.append(path)
                if len(attempts)==1: raise OSError(145,'simulated nonempty directory')
                return real_rmtree(path)
            with patch.object(a.shutil,'rmtree',side_effect=transient), patch.object(a.time,'sleep'):
                a.clean_output()
            self.assertEqual(len(attempts),2)
            self.assertEqual(list((self.p/'dist').iterdir()),[cache])
            old.mkdir()
            with patch.object(a.shutil,'rmtree',side_effect=OSError(145,'still busy')) as remove, \
                 patch.object(a.time,'sleep'), patch.object(a,'load_scenario',return_value=(None,{})), patch.object(a,'Execution') as execution:
                with self.assertRaises(OSError): a.execute_fresh('test')
                self.assertEqual(remove.call_count,5)
                execution.assert_not_called()
            self.assertTrue(old.exists())

    def test_cleanup_deep_legacy_tree(self):
        from unittest.mock import patch
        with patch.object(a,'ROOT',self.p):
            cache,home=self.make_legacy_cache(self.p)
            old=self.p/'dist/test/activation'/('a'*70)/('b'*70)/('c'*70)/('d'*70)
            a.cleanup_io_path(old).mkdir(parents=True)
            f=old/'dependency.jar'
            a.cleanup_io_path(f).write_bytes(b'legacy')
            self.assertGreater(len(str(f)),260)
            a.clean_output()
            self.assertEqual(list((self.p/'dist').iterdir()),[cache])

    def test_stale_task_refuses_execution(self):
        from unittest.mock import patch
        with patch.object(sys,'argv',['native_activation','--mode','test','--expect-runner','wrong']), \
             patch.object(a,'execute_fresh') as run:
            self.assertEqual(a.main(),1)
            run.assert_not_called()


    def test_standard_cache_never_repaired_by_runner(self):
        from unittest.mock import patch
        project=self.p/'project'; project.mkdir()
        external=self.p/'gradle-home'; external.mkdir()
        corrupt=external/'caches/9.2.1/transforms/0f4e31ccbd961e2ad76ed498d2b6bf0c/workspace'
        corrupt.mkdir(parents=True); witness=corrupt/'results.bin'; witness.write_bytes(b'keep')
        message=f"The contents of the immutable workspace '{corrupt}' have been modified."
        with patch.object(a,'ROOT',project):
            e=a.Execution('test'); e.gradle_home=a.standard_gradle_home({'GRADLE_USER_HOME':str(external)})
            cmd=[sys.executable,'-c','import sys;print(sys.argv[1]);sys.exit(1)',message]
            with self.assertRaisesRegex(RuntimeError,'gradle-build failed'):
                e.log_command('gradle-build',cmd,e.run,10)
            self.assertEqual(witness.read_bytes(),b'keep')
            self.assertEqual(len(e.receipt['stages']),1)
            self.assertIn(message,(e.evidence/'gradle-build.log').read_text())
            self.assertNotIn('cache_recovery',e.receipt)

    def test_candidate_members(self): self.assertEqual(a.source_members(),{p:h for p,h in a.current_source.expected(a.ROOT)[0].items() if p.startswith("src/main/")})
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
        members=a.observer_members(a.load_scenario("lifecycle-smoke")[0])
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
    def test_interrupted_export_does_not_publish_partial_zip(self):
        from unittest.mock import patch
        with patch.object(a,'ROOT',self.p):
            e=a.Execution('test'); e.receipt['state']='BLOCKED_OR_FAILED'
            with patch.object(zipfile.ZipFile,'write',side_effect=KeyboardInterrupt):
                with self.assertRaises(KeyboardInterrupt): e.export()
            self.assertFalse(list(e.run.glob('SBT-ACTIVATION-RESULT-*.zip')))
            self.assertFalse(list(e.run.glob('*.partial')))
            self.assertFalse((self.p/'dist/test/SBT-ACTIVATION-LATEST.zip').exists())
            self.assertTrue((e.evidence/'receipt.json').is_file())
            path=e.export()
            with zipfile.ZipFile(path) as result:self.assertIsNone(result.testzip())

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


    def manual_log(self,jar,extra='',window=True):
        return ('[main/INFO] Mod List:\n\t\tName Version (Mod Id)\n\n'
                '\t\tMinecraft 26.3 (minecraft)\n\t\tNeoForge 26.3.0.103 (neoforge)\n'
                '\t\tSimBlockTower 0.0.1-activation (simblocktower)\n'+extra+
                '[main/INFO] Building game content classloader:\n - simblocktower (jar('+
                str(jar).replace('\\','/')+'))\n[main/INFO] SBT_ACTIVATION mod_loaded\n'+
                ('[Render thread/INFO] Created window using SDL video driver: windows\n' if window else ''))

    def test_selected_profile_identity_and_exact_scope(self):
        module,identity=a.load_scenario("lifecycle-smoke")
        self.assertEqual(identity['id'],'lifecycle-smoke')
        self.assertEqual(identity['module_sha256'],a.sha(a.ROOT/identity['module']))
        self.assertEqual(identity['selection_sha256'],a.sha(a.ROOT/a.SCENARIO_SELECTION))
        self.assertEqual(len(a.observer_members(module)),7)
        self.assertEqual(module.PASS_STATE,'NATIVE_SMOKE_PASS_FOUNDATION_NOT_RUN')
        self.assertEqual(a.load_scenario('lifecycle-smoke')[1]['explicit_override'],True)
        with self.assertRaisesRegex(RuntimeError,'Unknown native scenario'):
            a.load_scenario('../unknown')

    def test_bad_selection_leaves_previous_output(self):
        from unittest.mock import patch
        project=self.p/'project'; project.mkdir()
        (project/'scripts').mkdir()
        old=project/'dist/test/previous.zip'; old.parent.mkdir(parents=True)
        old.write_bytes(b'old')
        selected=project/a.SCENARIO_SELECTION
        with patch.object(a,'ROOT',project):
            for bad in (b'{',b'{"scenario":"all"}',b'{"scenario":"lifecycle-smoke","extra":true}'):
                selected.write_bytes(bad)
                with patch.object(a,'clean_output') as clean:
                    with self.assertRaisesRegex(RuntimeError,'Invalid'):
                        a.execute_fresh('test')
                    clean.assert_not_called()
                self.assertEqual(old.read_bytes(),b'old')

    def test_only_selected_module_loaded_and_dispatched(self):
        from unittest.mock import patch, Mock
        import types
        project=self.p/'fixture'; (project/'scripts/native_scenarios').mkdir(parents=True)
        (project/a.SCENARIO_SELECTION).write_text('{"scenario":"second"}')
        for key in ('first','second'):
            (project/'scripts/native_scenarios'/f'{key}.py').write_text('# fixture')
        fn=Mock(return_value='SECOND_PASS')
        selected=types.SimpleNamespace(__file__=str(project/'scripts/native_scenarios/second.py'),
                                      SCENARIO_ID='second',PASS_STATE='SECOND_PASS',run=fn)
        with patch.object(a,'ROOT',project), patch.object(a,'SCENARIO_REGISTRY',
             {'first':'native_scenarios.first','second':'native_scenarios.second'}), \
             patch.object(a.importlib,'import_module',return_value=selected) as load:
            module,identity=a.load_scenario()
            load.assert_called_once_with('native_scenarios.second')
            e=a.Execution('test'); e.scenario=module; e.scenario_identity=identity
            self.assertEqual(e.smoke(),'SECOND_PASS')
            fn.assert_called_once()
            self.assertIs(fn.call_args.args[0],e)

    def test_manual_profile_has_no_test_mod(self):
        manual=a.manual_members()
        self.assertEqual(len(manual),3)
        self.assertFalse(any('native-client/' in path or '.java' in path for path in manual))
        build=(a.ROOT/a.MANUAL_ROOT/'build.gradle').read_text()
        self.assertIn("runtimeOnly files('product/simblocktower.jar')",build)
        self.assertNotIn('sbtactivationtest',build)
        self.assertNotIn('sourceSet',build)
        self.assertNotIn('quickPlay',build)
        self.assertEqual(a.client_options((a.ROOT/a.MANUAL_ROOT/'CLIENT-OPTIONS.defaults.txt').read_text()),
                         a.client_options((a.ROOT/'scripts/native-client/TEST-CLIENT-OPTIONS.defaults.txt').read_text()))

    def test_manual_observation_rejects_extra_mod_wrong_jar_and_early_window(self):
        jar=self.p/'candidate.jar'
        good=self.manual_log(jar)
        self.assertEqual(a.manual_observation(good,jar)['mods'],['minecraft','neoforge','simblocktower'])
        self.assertIsNone(a.manual_observation(self.manual_log(jar,window=False),jar))
        with self.assertRaisesRegex(RuntimeError,'Unexpected manual-client mods'):
            a.manual_observation(self.manual_log(jar,'\t\tObserver 1 (sbtactivationtest)\n'),jar)
        with self.assertRaisesRegex(RuntimeError,'different product JAR'):
            a.manual_observation(good,self.p/'other.jar')
        with self.assertRaisesRegex(RuntimeError,'Duplicate product mod load'):
            a.manual_observation(good+'SBT_ACTIVATION mod_loaded\n',jar)

    def test_manual_unbounded_after_window_and_early_exit(self):
        jar=self.p/'candidate.jar'; game=self.p/'game.log'; game.write_text(self.manual_log(jar))
        path=self.p/'console'; path.write_text('')
        child=self.fake_client('import time;time.sleep(.4)')
        result=a.watch_manual(child,game,jar,a.LiveLog(path),startup=.12,poll=.01)
        self.assertGreater(result['elapsed_s'],.12)
        self.assertFalse(result['manual_gameplay_verified'])
        game.unlink()
        child=self.fake_client('raise SystemExit(0)')
        with self.assertRaisesRegex(RuntimeError,'before qualified product window'):
            a.watch_manual(child,game,jar,a.LiveLog(path),startup=2,poll=.01)
        child=self.fake_client('import time;time.sleep(20)')
        with self.assertRaises(__import__('subprocess').TimeoutExpired):
            a.watch_manual(child,game,jar,a.LiveLog(path),startup=.1,poll=.01)
        a.terminate_tree(child)

    def test_manual_stages_only_exact_product_and_launcher(self):
        from unittest.mock import patch, Mock
        e=a.Execution('manual')
        jar=self.p/'product.jar'; jar.write_bytes(b'isolated product fixture')
        e.product_jar=jar
        e.receipt.update(build='PASS_COMPILE_AND_INSPECTION',jar={'sha256':a.sha(jar)},
                         manual_inputs=a.manual_members(),build_inputs=dict(a.WRAPPER_SHA256))
        child=Mock(returncode=0); child.poll.return_value=0
        play=self.p/'play';play.mkdir()
        def watch(proc,log,installed,live):
            log.write_text(self.manual_log(installed));return {'startup_s':0.1,'elapsed_s':0.2}
        with patch.object(a,'ordinary_play_client',return_value=play), \
             patch.object(e,'log_command') as command, \
             patch.object(a.subprocess,'Popen',return_value=child) as launch, \
             patch.object(a,'watch_manual',side_effect=watch):
            e.manual()
        installed=e.client_project/'product/simblocktower.jar'
        self.assertEqual(installed.read_bytes(),jar.read_bytes())
        self.assertFalse((e.client_project/'src').exists())
        self.assertFalse((e.client/'sbt-activation-control').exists())
        self.assertFalse((e.client/'saves').exists())
        self.assertFalse((e.client/'mods').exists())
        self.assertEqual(command.call_args.args[1][-1],'prepareClientRun')
        self.assertIn('-PsbtPlayDirectory='+str(play),command.call_args.args[1])
        self.assertIn('-PsbtPlayDirectory='+str(play),launch.call_args.args[0])
        self.assertFalse((e.evidence/'client-options.txt').exists())
        self.assertEqual(launch.call_args.args[0][-1],'runClient')
        self.assertEqual(e.receipt['native'],'MANUAL_OBSERVATION_ONLY')
        self.assertEqual(e.receipt['client'],'MANUAL_CLOSED_NORMALLY')
        self.assertNotIn('observer_inputs',e.receipt)

    def test_manual_failed_exit_collects_new_crash_not_old_and_keeps_world(self):
        from unittest.mock import patch, Mock
        e=a.Execution('manual');jar=self.p/'product.jar';jar.write_bytes(b'isolated product fixture');e.product_jar=jar
        e.receipt.update(build='PASS_COMPILE_AND_INSPECTION',jar={'sha256':a.sha(jar)},manual_inputs=a.manual_members(),build_inputs=dict(a.WRAPPER_SHA256))
        play=self.p/'play';world=play/'saves/one/level.dat';world.parent.mkdir(parents=True);world.write_bytes(b'ordinary world')
        options=play/'options.txt';options.write_text('fullscreen:false\n');crashes=play/'crash-reports';crashes.mkdir();(crashes/'old.txt').write_text('old')
        child=Mock(returncode=0);child.poll.return_value=0
        def watch(proc,log,installed,live):
            log.write_text(self.manual_log(installed));(crashes/'new.txt').write_text('new crash');return {'startup_s':.1,'elapsed_s':.2}
        with patch.object(a,'ordinary_play_client',return_value=play),patch.object(e,'log_command'),patch.object(a.subprocess,'Popen',return_value=child),patch.object(a,'watch_manual',side_effect=watch):
            with self.assertRaisesRegex(RuntimeError,'New crash report'):e.manual()
        self.assertEqual(e.receipt['client'],'FAILED_OR_INCOMPLETE');self.assertEqual((e.evidence/'manual-crash-new.txt').read_text(),'new crash')
        self.assertFalse((e.evidence/'manual-crash-old.txt').exists());self.assertEqual(world.read_bytes(),b'ordinary world');self.assertEqual(options.read_text(),'fullscreen:false\n')
        self.assertFalse(any('level.dat'==p.name for p in e.evidence.rglob('*')))

    def test_manual_export_and_no_test_selection(self):
        from unittest.mock import patch
        with patch.object(a,'ROOT',self.p):
            e=a.Execution('manual'); e.receipt['state']='BLOCKED_OR_FAILED'
            original=e.export(); latest=self.p/'dist/main/SBT-MANUAL-LATEST.zip'
            self.assertEqual(a.sha(original),a.sha(latest))
            with zipfile.ZipFile(latest) as result:
                self.assertEqual(json.loads(result.read('receipt.json'))['mode'],'manual')
            self.assertFalse((self.p/'dist/test').exists())
            with patch.object(a,'clean_output'),patch.object(a,'load_scenario') as load,\
                 patch.object(a,'Execution') as execution:
                f=execution.return_value; f.receipt={'state':'INCOMPLETE'}
                f.run_id='test'; f.run=self.p
                self.assertEqual(a.execute_fresh('manual'),0)
                load.assert_not_called()
                f.manual.assert_called_once()
                f.smoke.assert_not_called()
                f.export.assert_not_called()
                f.save.assert_called_once()
                f.receipt.update(native='NOT_RUN',client='NOT_RUN')
                f.manual.side_effect=RuntimeError('synthetic manual launch failure')
                self.assertEqual(a.execute_fresh('manual'),1)
                f.export.assert_called_once()

    def test_legacy_play_guard_before_any_cleanup(self):
        from unittest.mock import patch
        project=self.p/'project'; old=project/'dist/main/activation/abcd1234/client/saves/world/level.dat'
        old.parent.mkdir(parents=True);old.write_bytes(b'old save')
        other=project/'dist/test/previous.zip';other.parent.mkdir(parents=True);other.write_bytes(b'old test')
        with patch.object(a,'ROOT',project):
            with self.assertRaisesRegex(RuntimeError,'Legacy Play saves preserved'): a.clean_output()
            self.assertEqual(old.read_bytes(),b'old save');self.assertEqual(other.read_bytes(),b'old test')
            old.rename(self.p/'preserved-level.dat');old.parent.rmdir()
            a.clean_output();self.assertFalse(other.exists())

    def test_persistent_play_is_checkout_bound_and_survives_test_cleanup(self):
        from unittest.mock import patch
        project=self.p/'checkout';project.mkdir()
        with patch.object(a,'ROOT',project):
            client=a.ordinary_play_client();self.assertEqual(client,project.with_name('checkout.sbt-play')/'client')
            world=client/'saves/one/level.dat';world.parent.mkdir(parents=True);world.write_bytes(b'ordinary world')
            options=client/'options.txt';options.write_text('fullscreen:false\n')
            logs=client/'logs';logs.mkdir();(logs/'latest.log').write_text('prior loader')
            self.assertEqual(a.prepare_play_logs(client,'run1'),{})
            self.assertFalse((logs/'latest.log').exists());self.assertEqual((logs/'run1-previous-latest.log').read_text(),'prior loader')
            a.directory(project/'dist/test');a.clean_output()
            self.assertEqual(a.ordinary_play_client(),client);self.assertEqual(world.read_bytes(),b'ordinary world');self.assertEqual(options.read_text(),'fullscreen:false\n')
            (client/'mods').mkdir();(client/'mods/extra.jar').write_bytes(b'extra')
            with self.assertRaisesRegex(RuntimeError,'Extra mods'): a.ordinary_play_client()
            (client/'mods/extra.jar').unlink();(client/'sbt-activation-control').mkdir()
            with self.assertRaisesRegex(RuntimeError,'Test state'): a.ordinary_play_client()
            (client/'sbt-activation-control').rmdir();(client.parent/'owner.json').write_text('{}')
            with self.assertRaisesRegex(RuntimeError,'Unowned or mismatched'): a.ordinary_play_client()
            self.assertEqual(world.read_bytes(),b'ordinary world')
        second=self.p/'different';second.mkdir()
        with patch.object(a,'ROOT',second): self.assertNotEqual(a.ordinary_play_client(),client)

    def test_gate_options_and_failure_marker(self):
        defaults=a.ordinary_gate_options('fullscreen:true\npauseOnLostFocus:true\nfoo:bar\n')
        self.assertEqual(defaults,'fullscreen:true\nfoo:bar\npauseOnLostFocus:false\n')
        configured=a.client_options((a.ROOT/'scripts/native-client/TEST-CLIENT-OPTIONS.defaults.txt').read_text())
        self.assertIn('fullscreen:true\n',a.ordinary_gate_options(configured))
        self.assertIn('fullscreen:false\n',a.ordinary_gate_options('fullscreen:false\n'))
        with self.assertRaisesRegex(RuntimeError,'Duplicate'): a.ordinary_gate_options('fullscreen:true\nfullscreen:false\n')
        control=self.p/'control';token=a.prepare_control(control,1)
        self.signal(control,'client-ready',token,'READY');self.signal(control,'world-claimed',token,'World')
        self.signal(control,'terminal',token,'READY_TO_STOP');self.signal(control,'client-failure',token,'Synthetic')
        child=self.fake_client('raise SystemExit(0)')
        with self.assertRaisesRegex(RuntimeError,'Client observer failed'):a.watch_client(child,control,token,startup=1,poll=.01)

    def gate_journals(self):
        first=frame(1,'save.bind.v1',[self.save])+frame(2,'save.world.open.v1',[self.save,self.s1])+frame(3,'job.boot.v1',['1'])+frame(4,'save.world.seal.v1',[self.save,self.s1,'4',self.digest])
        second=first+frame(5,'save.world.open.v1',[self.save,self.s2])+frame(6,'job.boot.v1',['2'])+frame(7,'save.world.seal.v1',[self.save,self.s2,'7',self.digest])
        return first,second

    def test_empty_gate_rejects_unexpected_durable_product_state(self):
        from native_scenarios import lifecycle_smoke as g
        first,second=self.gate_journals();p=self.p/'gate.journal'
        for index,raw in enumerate((first,second),1):
            p.write_bytes(raw);g.verify_empty_world(a.raw_boundaries(p,all_events=True),index,a)
        p.write_bytes(first+frame(5,'tower.start.v1',[]))
        with self.assertRaisesRegex(RuntimeError,'Unexpected product'):g.verify_empty_world(a.raw_boundaries(p,all_events=True),1,a)
        p.write_bytes(first.replace(b'job.boot.v1',b'job.bad_.v1'))
        with self.assertRaisesRegex(RuntimeError,'digest mismatch'):a.raw_boundaries(p,all_events=True)

    def test_ordinary_gate_complete_and_discriminating_first_boot(self):
        from native_scenarios import lifecycle_smoke as g
        from unittest.mock import Mock
        from types import SimpleNamespace
        first,second=self.gate_journals()
        for fault in (None,'missing_command','wrong_jar','extra_mod','stale_token','failure','unexpected_journal','bad_marker','crash','second_token_reused'):
            with self.subTest(fault=fault):
                root=self.p/(fault or 'complete');root.mkdir();client=root/'client';client.mkdir();evidence=root/'evidence';evidence.mkdir()
                jar=evidence/'candidate.jar';jar.write_bytes(b'product fixture')
                e=SimpleNamespace(client=client,evidence=evidence,scenario_identity={'id':'ordinary-mobility-gate'},
                                  receipt={'jar':{'sha256':a.sha(jar)},'stages':[]},save=Mock(),stage_selected_client=Mock(return_value=jar),prepare_ordinary_launcher_gate=Mock())
                tokens=[str(uuid.uuid4()),str(uuid.uuid4())]
                def boot(index,expected_world,ordinary_gate=False):
                    self.assertTrue(ordinary_gate);self.assertEqual(expected_world,None if index==1 else g.GATE_WORLD)
                    world=client/'saves'/g.GATE_WORLD;world.mkdir(parents=True,exist_ok=True);(world/'level.dat').write_bytes(b'world')
                    folder=evidence/f'client-{index}';folder.mkdir();control=folder/'control';control.mkdir()
                    token=tokens[0] if index==2 and fault=='second_token_reused' else tokens[index-1]
                    e.receipt['stages'].append({'token':token})
                    (control/'request').write_text(f'{token}\n{index}\n'+('-' if index==1 else g.GATE_WORLD)+'\n')
                    signals={'test-profile':'ORDINARY_MOBILITY_GATE_V1','client-ready':'READY','world-claimed':g.GATE_WORLD,'terminal':'READY_TO_STOP','command-negative':g.COMMAND_RESULT,'client-input':g.INPUT_RESULT}
                    if index==1: signals['seed-requested']=g.GATE_WORLD
                    if fault=='missing_command':signals.pop('command-negative')
                    if fault=='failure':signals['client-failure']='Synthetic'
                    for key,value in signals.items(): self.signal(control,key,str(uuid.uuid4()) if fault=='stale_token' and key=='client-input' else token,value)
                    life=self.life(3 if index==1 else 6,0 if index==1 else 4,'none' if index==1 else self.s1,4 if index==1 else 7)
                    journal=first if index==1 else second
                    if fault=='unexpected_journal': journal+=frame(5,'tower.start.v1',[])
                    (folder/'foundation-v1.journal').write_bytes(journal);(folder/'level.dat').write_bytes(b'world')
                    marker=folder/'native-marker'/'world_identity.dat';marker.parent.mkdir()
                    binding=f"{self.save};{self.s1 if index==1 else self.s2};{4 if index==1 else 7};{self.digest}".encode()
                    marker.write_bytes(b'binding'+(b'wrong' if fault=='bad_marker' else binding))
                    log=self.manual_log(jar if fault!='wrong_jar' else root/'other.jar','\t\tActivation observer 1 (sbtactivationtest)\n'+('\t\tExtra 1 (extra)\n' if fault=='extra_mod' else ''))
                    (folder/'latest.log').write_text(log)
                    if fault=='crash':(folder/'crash.txt').write_text('Synthetic crash report')
                    return life,g.GATE_WORLD
                e.boot_client=Mock(side_effect=boot)
                if fault is None:
                    self.assertEqual(g.run(e,a),g.PASS_STATE);self.assertEqual(e.boot_client.call_count,2)
                    e.prepare_ordinary_launcher_gate.assert_called_once_with(jar)
                    self.assertEqual(e.receipt['native'],'PASS_SCOPED_ORDINARY_NEGATIVE_TWO_BOOTS')
                    self.assertEqual(e.receipt['ordinary_gate']['positive_paid_commissioning'],'NOT_RUN_NO_LEGITIMATE_PREPARED_INPUT')
                    self.assertEqual(e.receipt['ordinary_gate']['human_acceptance'],'NOT_RUN_NOT_A_PLAYTEST')
                else:
                    with self.assertRaises(RuntimeError):g.run(e,a)
                    self.assertEqual(e.boot_client.call_count,2 if fault=='second_token_reused' else 1)
                    self.assertNotIn('native',e.receipt)
                    e.prepare_ordinary_launcher_gate.assert_not_called()

    def test_gate_prepares_identical_product_only_launcher_without_play(self):
        from unittest.mock import patch
        from native_scenarios import lifecycle_smoke as g
        e=a.Execution('test');e.scenario_identity={'id':'ordinary-mobility-gate'}
        jar=e.evidence/'candidate.jar';jar.write_bytes(b'product fixture')
        e.receipt.update(build='PASS_COMPILE_AND_INSPECTION',jar={'sha256':a.sha(jar)},manual_inputs=a.manual_members(),build_inputs=dict(a.WRAPPER_SHA256),ordinary_gate=g.initial_gate_receipt())
        with patch.object(a,'ordinary_play_client') as persistent,patch.object(a.subprocess,'Popen') as launch,patch.object(e,'log_command') as command:
            e.prepare_ordinary_launcher_gate(jar)
        persistent.assert_not_called();launch.assert_not_called()
        stage,args,project,limit=command.call_args.args
        self.assertEqual(stage,'ordinary-play-launcher-prepare-only');self.assertEqual(args[-1],'prepareClientRun')
        game=e.run/'play-launcher-probe/client';self.assertIn('-PsbtPlayDirectory='+str(game),args)
        self.assertEqual((project/'product/simblocktower.jar').read_bytes(),jar.read_bytes());self.assertFalse((project/'src').exists())
        self.assertEqual(e.receipt['ordinary_gate']['play_launcher_preparation'],'PASS_SCOPED_CONFIG_PREPARE_ONLY')

    def test_selected_mobility_batch_and_unchanged_lifecycle(self):
        selected,info=a.load_scenario()
        self.assertEqual(info['id'],'positive-mobility')
        self.assertEqual(len(a.observer_members(selected)),10)
        gate,identity=a.load_scenario('ordinary-mobility-gate')
        self.assertEqual(identity['id'],'ordinary-mobility-gate')
        self.assertEqual(len(a.observer_members(gate)),7)
        module,identity=a.load_scenario('transport-integration')
        self.assertEqual(module.plan_for(identity['id']),('transport',))
        self.assertEqual(a.load_scenario('scaffold-only')[0].plan_for('scaffold-only'),('scaffold',))
        self.assertEqual(a.load_scenario('mobility-diagnostics')[0].plan_for('mobility-diagnostics'),('seed',*module.ARMS))
        self.assertEqual(module.ARMS,('capacity-control','capacity-held','transport','scaffold'))
        self.assertEqual(len(a.observer_members(module)),14)
        self.assertEqual(len(a.observer_members(a.load_scenario('lifecycle-smoke')[0])),7)
        self.assertEqual(a.source_members(),{p:h for p,h in a.current_source.expected(a.ROOT)[0].items() if p.startswith("src/main/")})

    def test_focused_diagnostic_fresh_world_no_restart(self):
        from native_scenarios import mobility_diagnostics as m
        from unittest.mock import patch, Mock
        import types
        e=types.SimpleNamespace(save=Mock(),run=self.p,evidence=self.p)
        direct=self.p/'direct';direct.mkdir()
        token=m.prepare_arm_control(direct,None,a)
        self.assertEqual((direct/'sbt-activation-control/request').read_text().splitlines(),[token,'1','-'])
        row={'state':'COLLECTED','name':'transport'}
        with patch.object(m,'run_boot',return_value=(row,direct,self.p)) as boot,patch.object(m,'classify_arm') as classify:
            m.collect_arms(e,a,self.p,'wrapper',m.plan_for('transport-integration'),None)
            boot.assert_called_once_with(e,a,self.p,'wrapper','transport',None,None)
            classify.assert_called_once_with(row,self.p,a)

    def test_incomplete_boot_stops_remaining_plan(self):
        from native_scenarios import mobility_diagnostics as m
        from unittest.mock import patch, Mock
        import types
        e=types.SimpleNamespace(save=Mock(),run=self.p,evidence=self.p)
        client=self.p/'seed-client'; seed=client/'saves/World';seed.mkdir(parents=True)
        (seed/'level.dat').write_bytes(b'seed')
        rows=[({'state':'COLLECTED','world':'World'},client,self.p),
              ({'state':'FAILED_OR_INCOMPLETE','name':'capacity-control'},self.p,self.p)]
        with patch.object(m,'run_boot',side_effect=rows) as boot,patch.object(m,'classify_arm') as classify:
            with self.assertRaisesRegex(RuntimeError,'no further client starts'):
                m.collect_arms(e,a,self.p,'wrapper',m.plan_for('mobility-diagnostics'),None)
            self.assertEqual(boot.call_count,2)
            self.assertEqual(boot.call_args.args[-2:],('World',seed))
            classify.assert_not_called()

    def test_diagnostic_seed_and_independent_control(self):
        from native_scenarios import mobility_diagnostics as m
        source=self.p/'seed';source.mkdir()
        (source/'level.dat').write_bytes(b'seed')
        (source/'region').mkdir();(source/'region/r.0.0.mca').write_bytes(b'region')
        client=self.p/'clone';client.mkdir()
        m.copy_tree(source,client/'saves'/'World',a)
        self.assertEqual((client/'saves/World/region/r.0.0.mca').read_bytes(),b'region')
        token=m.prepare_arm_control(client,'World',a)
        self.assertEqual((client/'sbt-activation-control/request').read_text().splitlines(),[token,'2','World'])
        self.assertEqual((client/'k3-session.token').read_text().strip(),token)
        with self.assertRaises(RuntimeError):m.prepare_arm_control(client,'World',a)
        (source/'simblocktower').mkdir()
        with self.assertRaises(RuntimeError):m.copy_tree(source,self.p/'bad',a)
        self.assertFalse((self.p/'bad').exists())

    def test_diagnostic_requires_exact_product_classes(self):
        from native_scenarios import mobility_diagnostics as m
        entry='com/simblocktower/neoforge/SimBlockTower.class'
        cls='com/simblocktower/foundation/Owner.class'
        prod=self.p/'p.jar';diag=self.p/'d.jar'
        with zipfile.ZipFile(prod,'w') as z:
            z.writestr(entry,b'entry');z.writestr(cls,b'owner');z.writestr('resource',b'v')
        def write(value):
            with zipfile.ZipFile(diag,'w') as z:
                z.writestr(cls,value);z.writestr('resource',b'v')
                z.writestr('com/simblocktower/transportprobe/Observer.class',b'test')
        write(b'owner')
        self.assertEqual(m.verify_composition_classes(prod,diag,a)['matching_product_classes'],1)
        write(b'changed')
        with self.assertRaisesRegex(RuntimeError,'compiled production classes differ'):
            m.verify_composition_classes(prod,diag,a)


    def test_diagnostic_dev_output_and_loader_scope(self):
        from native_scenarios import mobility_diagnostics as m
        proj=self.p/'project'; folder=self.p/'logs';folder.mkdir()
        cls='com/simblocktower/foundation/Owner.class'
        path=proj/'dist/test/build/classes/java/main'/cls
        path.parent.mkdir(parents=True);path.write_bytes(b'owner')
        jar=self.p/'diag.jar'
        with zipfile.ZipFile(jar,'w') as z:z.writestr(cls,b'owner')
        good=('[main/INFO] Mod List:\n\t\tName Version (Mod Id)\n\n'
              '\t\tMinecraft 26.3 (minecraft)\n\t\tNeoForge 26.3.0.103 (neoforge)\n'
              '\t\tProbe 1 (sbtk3probe)\n[main/INFO] done\n')
        log=folder/'latest.log';log.write_text(good)
        self.assertEqual(m.verify_loaded_output(proj,jar,folder,a)['mods'],['minecraft','neoforge','sbtk3probe'])
        log.write_text(good.replace('(sbtk3probe)','(simblocktower)'))
        with self.assertRaisesRegex(RuntimeError,'Unexpected diagnostic loaded mods'):
            m.verify_loaded_output(proj,jar,folder,a)
        log.write_text(good);path.write_bytes(b'changed')
        with self.assertRaisesRegex(RuntimeError,'class bytes changed'):
            m.verify_loaded_output(proj,jar,folder,a)

    def historical_fixture(self, recovered=False):
        """Reconstruct pinned experiment inputs, not the evolving product tree."""
        import shutil
        from unittest.mock import patch
        original=a.ROOT;current=a.current_source
        historical={p:h for p,h in current.base_members(original).items() if p.startswith('src/main/')}
        historic=self.p/('historical-recovered' if recovered else 'historical');historic.mkdir()
        frozen={r['member'].removeprefix('adapter/'):r for r in json.loads((original/'experiments/preserved/frozen-baseline/source-manifest.json').read_text())['records']}
        for path,h in historical.items():
            composition=original/current.BASE/'activation-composition'/path
            src=composition if composition.is_file() else original/frozen[path]['path']
            dst=historic/path;dst.parent.mkdir(parents=True,exist_ok=True);shutil.copyfile(src,dst)
            self.assertEqual(a.sha(dst),h)
        for recipe,_ in a.CANDIDATE_RECIPES.values():
            dst=historic/recipe;dst.parent.mkdir(parents=True,exist_ok=True);shutil.copyfile(original/recipe,dst)
        if recovered:
            with patch.object(a,'ROOT',historic):
                historical,overrides,_=a.candidate_source_plan('loaded-board-recovery',historical)
            for path,raw in overrides.items(): (historic/path).write_bytes(raw)
            self.assertEqual(current.production_map_digest(historical),a.CANDIDATE_BASE_MAPS['mobility-response'])
        return historic,historical

    def test_explicit_candidate_exact_source_plan_and_dual_stage(self):
        from unittest.mock import patch
        baseline=a.source_members();historic,historical=self.historical_fixture()
        with patch.object(a,'ROOT',historic):
            expected,overrides,identity=a.candidate_source_plan('boarding-opportunity',historical)
            self.assertEqual(len(expected),121)
            self.assertEqual(set(overrides),set(identity['changes']))
            self.assertEqual(len(overrides),4)
            self.assertEqual({k for k in historical if historical[k]!=expected[k]},set(overrides))
            e=a.Execution('test');e.source_overrides=overrides
            e.receipt['source_candidate']=identity;e.receipt['inputs']=expected
            first=historic/'ordinary';second=historic/'diagnostic'
            for path in expected:
                e.materialize_source(path,first/path)
                e.materialize_source(path,second/path)
                self.assertEqual(a.sha(first/path),expected[path])
                self.assertEqual((first/path).read_bytes(),(second/path).read_bytes())
            with self.assertRaisesRegex(RuntimeError,'already exists'):
                e.materialize_source(next(iter(expected)),first/next(iter(expected)))
        self.assertEqual(a.source_members(),baseline)
        with self.assertRaisesRegex(RuntimeError,'Candidate baseline differs'):
            a.candidate_source_plan('boarding-opportunity',baseline)

    def test_current_source_dual_stage_and_drift_guards(self):
        import shutil
        current=a.current_source; baseline,identity=current.verify_production(a.ROOT)
        self.assertEqual(baseline,a.source_members())
        e=a.Execution('test');e.receipt['inputs']=baseline
        first=self.p/'ordinary';second=self.p/'diagnostic'
        for path,h in baseline.items():
            e.materialize_source(path,first/path);e.materialize_source(path,second/path)
            self.assertEqual(a.sha(first/path),h)
            self.assertEqual((first/path).read_bytes(),(second/path).read_bytes())
        root=self.identity_fixture()
        self.assertEqual(current.verify_production(root)[0],baseline)
        path=root/next(iter(json.loads((root/current.RECOVERY_RECIPE).read_text())['changes']));raw=path.read_bytes()
        path.write_bytes(raw+b'\n')
        with self.assertRaisesRegex(RuntimeError,'Production source hash mismatch'):current.verify_production(root)
        path.write_bytes(raw)
        extra=root/'src/main/extra.txt';extra.write_text('undeclared')
        with self.assertRaisesRegex(RuntimeError,'Production membership mismatch'):current.verify_production(root)
        extra.unlink()
        recipe=root/current.RECOVERY_RECIPE;original=recipe.read_bytes();recipe.write_bytes(original+b'\n')
        with self.assertRaisesRegex(RuntimeError,'Active revision recipe identity mismatch'):current.expected(root)
        recipe.write_bytes(original)
        ledger=root/current.LEDGER;original=ledger.read_bytes();data=json.loads(original)
        data['revisions'].append(dict(data['revisions'][0]));ledger.write_text(json.dumps(data))
        with self.assertRaisesRegex(RuntimeError,'Duplicate or invalid revision identity'):current.expected(root)
        data=json.loads(original);data['revisions'][0]['id']='different';ledger.write_text(json.dumps(data))
        with self.assertRaisesRegex(RuntimeError,'Invalid revision recipe identity'):current.expected(root)
        ledger.write_bytes(original)
        base=root/current.BASE/'activation-source-map.json';original=base.read_bytes();base.write_bytes(original+b'\n')
        with self.assertRaisesRegex(RuntimeError,'Immutable activation map identity mismatch'):current.expected(root)
        base.write_bytes(original)
        self.assertEqual(current.verify_production(root)[0],baseline)

    def identity_fixture(self):
        """Disposable exact current inputs, never a new active product or native fixture."""
        import shutil
        current=a.current_source
        root=self.p/'identity-workspace'; root.mkdir()
        _,identity=current.verify_production(a.ROOT)
        names=[current.LEDGER,*[current.BASE+n for n in current.BASE_HASHES],*[r['recipe'] for r in identity['revisions']]]
        for name in names:
            dst=root/name;dst.parent.mkdir(parents=True,exist_ok=True);shutil.copyfile(a.ROOT/name,dst)
        shutil.copytree(a.ROOT/'src',root/'src')
        return root

    def append_identity_recipe(self,root,spec,revision='identity-control'):
        current=a.current_source;name=current.CANONICAL_RECIPE_PREFIX+revision+'.json'
        path=root/name;path.parent.mkdir(parents=True,exist_ok=True);path.write_bytes(json.dumps(spec).encode())
        ledger=root/current.LEDGER;data=json.loads(ledger.read_bytes())
        data['revisions'].append({'id':revision,'recipe':name,'sha256':a.sha(path),'evidence':'.topics/identity-control.trace.md'})
        ledger.write_bytes(json.dumps(data).encode())
        return path

    def test_canonical_identity_addition_replacement_and_consumers(self):
        from unittest.mock import patch
        from run_active_foundation import active_inputs
        current=a.current_source; root=self.identity_fixture();before,old=current.verify_production(root)
        entry='src/main/java/com/simblocktower/neoforge/SimBlockTower.java'
        adapter='src/main/java/com/simblocktower/neoforge/IdentityControl.java'
        resource='src/main/resources/assets/simblocktower/lang/zz_identity_control.json'
        for name,raw in ((adapter,b'package com.simblocktower.neoforge; final class IdentityControl {}\n'),(resource,b'{}\n')):
            path=root/name;path.parent.mkdir(parents=True,exist_ok=True);path.write_bytes(raw)
        (root/entry).write_bytes((root/entry).read_bytes()+b'\n// identity control\n')
        spec={'format':current.CANONICAL_FORMAT,'predecessor_production_sha256':current.production_map_digest(before),
              'changes':{entry:{'before_sha256':before[entry],'after_sha256':a.sha(root/entry)}},
              'additions':{p:a.sha(root/p) for p in (adapter,resource)}}
        self.append_identity_recipe(root,spec)
        expected,identity=current.verify_production(root)
        self.assertEqual(len(expected),len(before)+2)
        self.assertEqual({p for p in before if before[p]!=expected[p]},{entry})
        self.assertEqual(set(expected)-set(before),{adapter,resource})
        self.assertFalse(current.exact_recovery_revision(identity))
        # The strict Foundation runner shares this exact manifest, not the frozen file count.
        frozen=json.loads((a.ROOT/'experiments/preserved/frozen-baseline/source-manifest.json').read_text())['records']
        _,_,prod,test,adapters,resources,checked=active_inputs(root,{r['member'] for r in frozen})
        self.assertEqual(len(prod)+len(adapters)+len(resources),len(expected))
        self.assertEqual(len(test),56);self.assertEqual(checked,identity)
        # Both source staging and JAR membership receive the extended set; no actual native compilation.
        with patch.object(a,'ROOT',root):
            execution=a.Execution('test');execution.receipt['inputs']=expected
            for name,digest in expected.items():
                for side in ('ordinary','second-stage'):
                    dst=root/side/name;execution.materialize_source(name,dst);self.assertEqual(a.sha(dst),digest)
        with self.assertRaisesRegex(RuntimeError,'Candidate baseline differs'):
            a.candidate_source_plan('mobility-response',expected)
        # Class-file headers are synthetic and prove only the Python structural gate.
        jar=root/'structural.jar';header=b'\xca\xfe\xba\xbe\x00\x00\x00E'
        def make_jar(omit=None,extra=None):
            with zipfile.ZipFile(jar,'w') as z:
                z.writestr('META-INF/MANIFEST.MF',b'Manifest-Version: 1.0\n')
                for name in expected:
                    if name==omit:continue
                    if name.startswith('src/main/java/'):
                        z.writestr(name.removeprefix('src/main/java/').removesuffix('.java')+'.class',header)
                    else:z.writestr(name.removeprefix('src/main/resources/'),(root/name).read_bytes())
                if extra:z.writestr(extra,header)
        make_jar();receipt=a.inspect_jar(jar,expected)
        self.assertIn('com.simblocktower.neoforge.IdentityControl',receipt['classes'])
        self.assertIn('assets/simblocktower/lang/zz_identity_control.json',receipt['resources'])
        make_jar(omit=adapter)
        with self.assertRaisesRegex(RuntimeError,'Jar classes differ'):a.inspect_jar(jar,expected)
        make_jar(extra='com/simblocktower/neoforge/Undeclared.class')
        with self.assertRaisesRegex(RuntimeError,'Jar classes differ'):a.inspect_jar(jar,expected)
        make_jar(omit=resource)
        with self.assertRaisesRegex(RuntimeError,'Unexpected non-class jar member'):a.inspect_jar(jar,expected)
        # A subsequent revision can update a previously added file with exact predecessor bytes.
        (root/resource).write_bytes(b'{"key":"value"}\n')
        follow={'format':current.CANONICAL_FORMAT,'predecessor_production_sha256':current.production_map_digest(expected),
                'changes':{resource:{'before_sha256':expected[resource],'after_sha256':a.sha(root/resource)}},'additions':{}}
        self.append_identity_recipe(root,follow,'second-control');updated,_=current.verify_production(root)
        self.assertEqual(updated[resource],a.sha(root/resource));self.assertEqual(set(updated),set(expected))
        (root/resource).write_bytes(b'wrong')
        with self.assertRaisesRegex(RuntimeError,'Production source hash mismatch'):current.verify_production(root)
        (root/resource).unlink()
        with self.assertRaisesRegex(RuntimeError,'Production membership mismatch'):current.verify_production(root)

    def test_canonical_identity_rejects_bad_deltas(self):
        import copy
        current=a.current_source;root=self.identity_fixture();before,_=current.verify_production(root)
        new='src/main/java/com/simblocktower/neoforge/IdentityControl.java'
        good={'format':current.CANONICAL_FORMAT,'predecessor_production_sha256':current.production_map_digest(before),
              'changes':{},'additions':{new:'a'*64}}
        ledger=root/current.LEDGER; original=ledger.read_bytes()
        def reject(spec,reason):
            ledger.write_bytes(original);self.append_identity_recipe(root,spec)
            with self.assertRaisesRegex(RuntimeError,reason):current.expected(root)
        bad=copy.deepcopy(good);bad['predecessor_production_sha256']='b'*64;reject(bad,'predecessor production map differs')
        bad=copy.deepcopy(good);bad['changes'][new]={'before_sha256':'b'*64,'after_sha256':'a'*64};reject(bad,'Overlapping')
        bad=copy.deepcopy(good);bad['changes']={'src/main/java/com/simblocktower/neoforge/SimBlockTower.java':{'before_sha256':'b'*64,'after_sha256':'a'*64}};reject(bad,'predecessor/result mismatch')
        bad=copy.deepcopy(good);bad['changes']={new:{'before_sha256':'b'*64,'after_sha256':'a'*64}};bad['additions']={};reject(bad,'outside supported existing')
        bad=copy.deepcopy(good);bad['removals']=[new];reject(bad,'revision format')
        for path in ('src/main/java/com/simblocktower/neoforge/../IdentityControl.java',
                     'src/main/java/com/simblocktower/neoforge/simblocktower.java',
                     'src/main/java/com/simblocktower/neoforge/CON.java',
                     'src/main/java/com/simblocktower/transportprobe/Observer.java',
                     'src/main/resources/META-INF/MANIFEST.MF','src/main/resources/undeclared.json',
                     'src/main/resources/assets/simblocktower/wrong.class',
                     'src/test/java/com/simblocktower/foundation/IdentityControl.java'):
            bad=copy.deepcopy(good);bad['additions']={path:'a'*64};reject(bad,'Invalid canonical production addition')
        bad=copy.deepcopy(good);bad['additions']={'src/main/java/com/simblocktower/foundation/LIFT/IdentityControl.java':'a'*64};reject(bad,'directory spelling conflict')
        ledger.write_bytes(original);recipe=self.append_identity_recipe(root,good)
        # Tiinex ordinary allocation uses .trace.md; schema review is external.
        declared=json.loads(ledger.read_bytes())
        for invalid in ('../outside.trace.md','.topics/../outside.trace.md','.topics/not-a-trace.md'):
            data=copy.deepcopy(declared);data['revisions'][-1]['evidence']=invalid;ledger.write_text(json.dumps(data))
            with self.assertRaisesRegex(RuntimeError,'Missing or unsafe canonical revision evidence reference'):current.expected(root)
        ledger.write_text(json.dumps(declared))
        # A declared file absent from disk does not qualify as a production member.
        with self.assertRaisesRegex(RuntimeError,'Production membership mismatch'):current.verify_production(root)
        # Duplicated JSON keys cannot silently overwrite a reviewed declaration.
        raw=recipe.read_text();recipe.write_text(raw[:-1]+', "changes": {}}')
        data=json.loads(ledger.read_bytes());data['revisions'][-1]['sha256']=a.sha(recipe);ledger.write_bytes(json.dumps(data).encode())
        with self.assertRaisesRegex(RuntimeError,'Duplicate identity JSON key'):current.expected(root)
        ledger.write_bytes(original);data=json.loads(original)
        legacy=dict(data['revisions'][0]);legacy['id']='not-adopted';data['revisions'].append(legacy);ledger.write_bytes(json.dumps(data).encode())
        with self.assertRaisesRegex(RuntimeError,'Invalid revision recipe identity'):current.expected(root)

    def test_historical_candidate_cannot_follow_unrelated_source_change(self):
        from unittest.mock import patch
        historic,baseline=self.historical_fixture(recovered=True)
        with patch.object(a,'ROOT',historic):
            expected,_,_=a.candidate_source_plan('mobility-response',baseline)
        self.assertEqual(set(expected),set(baseline))
        changed=dict(baseline);changed['src/main/java/com/simblocktower/neoforge/SimBlockTower.java']='f'*64
        with self.assertRaisesRegex(RuntimeError,'complete historical production map'):
            a.candidate_source_plan('mobility-response',changed)
        changed=dict(baseline);changed['src/main/resources/assets/simblocktower/lang/zz_identity_control.json']='f'*64
        with self.assertRaisesRegex(RuntimeError,'complete historical production map'):
            a.candidate_source_plan('mobility-response',changed)

    def test_candidate_bad_recipe_or_baseline_rejected(self):
        from unittest.mock import patch
        baseline=a.source_members()
        recipe,digest=a.CANDIDATE_RECIPES['boarding-opportunity']
        source=(a.ROOT/recipe).read_bytes()
        bad=self.p/'recipe.json';bad.write_bytes(source+b'\n')
        rel=bad.relative_to(a.ROOT).as_posix()
        with patch.object(a,'CANDIDATE_RECIPES',{'boarding-opportunity':(rel,digest)}):
            with self.assertRaisesRegex(RuntimeError,'recipe identity mismatch'):
                a.candidate_source_plan('boarding-opportunity',baseline)
        changed=dict(baseline)
        changed[next(iter(json.loads(source)['changes']))]='0'*64
        with self.assertRaisesRegex(RuntimeError,'baseline differs'):
            a.candidate_source_plan('boarding-opportunity',changed)

    def test_candidate_requires_explicit_scope_before_cleanup(self):
        from unittest.mock import patch
        with patch.object(a,'clean_output') as clean:
            for mode,scenario in [('manual',None),('build',None),('test',None),('test','mobility-diagnostics'),('test','transport-integration')]:
                with self.assertRaisesRegex(RuntimeError,'Candidate requires its exact explicit focused Test'):
                    a.execute_fresh(mode,scenario_id=scenario,candidate_id='boarding-opportunity')
            clean.assert_not_called()
        for arm in ('capacity-control','capacity-held'):
            module,identity=a.load_scenario(arm)
            self.assertEqual(identity['id'],arm)
            self.assertEqual(module.plan_for(arm),(arm,))

    def test_keybinding_restores_ordinary_selected_current_source(self):
        tasks=json.loads((a.ROOT/'.vscode/tasks.json').read_text())['tasks']
        test=next(t for t in tasks if t['label']=='Run selected test')
        manual=next(t for t in tasks if t['label']=='Build main mod')
        self.assertEqual(test['args'],['-B','scripts/native_activation.py','--mode','test','--expect-runner',a.RUNNER_FORMAT])
        self.assertNotIn('--candidate',manual['args'])
        self.assertEqual(a.load_scenario()[1]['id'],'positive-mobility')

    def test_recovery_candidate_source_and_scope(self):
        from unittest.mock import patch
        baseline,active=a.current_source.verify_production(a.ROOT)
        historic,recovered=self.historical_fixture(recovered=True)
        spec=json.loads((a.ROOT/a.current_source.RECOVERY_RECIPE).read_text())['changes']
        self.assertEqual(len(spec),4)
        self.assertTrue(all(recovered[k]==v['after_sha256'] for k,v in spec.items()))
        with self.assertRaisesRegex(RuntimeError,'Candidate baseline differs'):
            a.candidate_source_plan('loaded-board-recovery',baseline)
        module,identity=a.load_scenario('loaded-board-recovery')
        self.assertEqual(module.plan_for('loaded-board-recovery'),('capacity-recovery-checkpoint','capacity-recovery-resume'))
        with patch.object(a,'clean_output') as clean:
            for mode,scenario in [('manual',None),('build',None),('test',None),('test','capacity-held'),('test','transport-integration')]:
                with self.assertRaisesRegex(RuntimeError,'Candidate requires its exact explicit focused Test'):
                    a.execute_fresh(mode,scenario_id=scenario,candidate_id='loaded-board-recovery')
            with self.assertRaisesRegex(RuntimeError,'Candidate baseline differs'):
                a.execute_fresh('test',scenario_id='loaded-board-recovery',candidate_id='loaded-board-recovery')
            with patch.object(a.current_source,'exact_recovery_revision',return_value=False):
                with self.assertRaisesRegex(RuntimeError,'Recovery profile requires exact qualified current revision'):
                    a.execute_fresh('test',scenario_id='loaded-board-recovery')
            clean.assert_not_called()
        # Actual current profile either reaches cleanup or rejects a later revision.
        exact=a.current_source.exact_recovery_revision(active)
        with patch.object(a,'clean_output',side_effect=RuntimeError('test stop before cleanup')) as clean:
            with self.assertRaisesRegex(RuntimeError,'test stop before cleanup' if exact else 'Recovery profile requires exact qualified current revision'):
                a.execute_fresh('test',scenario_id='loaded-board-recovery')
            self.assertEqual(clean.call_count,1 if exact else 0)

    def test_grounded_capacity_evidence_must_be_real_later_ready(self):
        from native_scenarios import mobility_diagnostics as m
        import copy
        base='entity='+self.s1+'; aabb=0,0,0,1,1,1; ground='
        rows=[['0','token','DIAG_GROUNDED_SETUP',base+'false; gravityFence=false; wasFlying=true; flying=false; ticket=none'],
              ['1','token','CAPACITY_PLAYER_INITIAL',base+'false; gravityFence=false'],
              ['2','token','DIAG_GROUNDED_READY',base+'true; gravityFence=false; flying=false; ticket=none']]
        result=m.grounded_capacity_witness(rows,a)
        self.assertTrue(result['was_flying'])
        self.assertTrue(result['actual_ground_ready'])
        for bad in (rows[:-1], [rows[2],rows[0],rows[1]],rows+[rows[2]]):
            with self.assertRaises(RuntimeError):m.grounded_capacity_witness(bad,a)
        for old,new in (('ground=true','ground=false'),('flying=false','flying=true'),(self.s1,self.s2),('ticket=none','ticket=1')):
            bad=copy.deepcopy(rows);bad[2][3]=bad[2][3].replace(old,new)
            with self.assertRaises(RuntimeError):m.grounded_capacity_witness(bad,a)

    def test_candidate_must_pass_original_oracle_and_actual_intervention(self):
        from native_scenarios import mobility_diagnostics as m
        import copy
        row={'name':'capacity-held','state':'COLLECTED','question_disposition':'SCOPED_PROBE_PASS',
             'independent_oracle_exit':0,'grounded_setup':{'actual_ground_ready':True},'boarding':{'requested_posts':120,'order13_gate_samples':120,
                 'order13_pending_samples':119,'order13_distinct_poses_while_gate':1,'timed_out':False}}
        m.require_candidate_success(('capacity-held',),row,a)
        bad=copy.deepcopy(row);bad.pop('grounded_setup')
        with self.assertRaisesRegex(RuntimeError,'grounded player precondition'):m.require_candidate_success(('capacity-held',),bad,a)
        for key,value in [('question_disposition','UNDERFILL_OBSERVED'),('independent_oracle_exit',1),('state','FAILED_OR_INCOMPLETE')]:
            bad=copy.deepcopy(row);bad[key]=value
            with self.assertRaises(RuntimeError):m.require_candidate_success(('capacity-held',),bad,a)
        for key,value in [('order13_gate_samples',119),('order13_pending_samples',0),('timed_out',True),('order13_distinct_poses_while_gate',2)]:
            bad=copy.deepcopy(row);bad['boarding'][key]=value
            with self.assertRaisesRegex(RuntimeError,'intervention not established'):
                m.require_candidate_success(('capacity-held',),bad,a)

    def test_interactive_explicit_recipe_and_unchanged_default(self):
        from unittest.mock import patch
        module,identity=a.load_scenario('mobility-playtest')
        self.assertEqual(module.plan_for(identity['id']),('seed','capacity-held','mobility-playtest'))
        historic,baseline=self.historical_fixture(recovered=True)
        with patch.object(a,'ROOT',historic):
            expected,overrides,recipe=a.candidate_source_plan('mobility-response',baseline)
        self.assertEqual(len(overrides),4);self.assertEqual(len(expected),len(baseline))
        self.assertEqual(recipe['id'],'mobility-response')
        with patch.object(a,'clean_output') as clean:
            for scenario,candidate in [('mobility-playtest',None),('mobility-playtest','loaded-board-recovery'),('transport-integration','mobility-response'),(None,'mobility-response')]:
                with self.assertRaises(RuntimeError):a.execute_fresh('test',scenario_id=scenario,candidate_id=candidate)
            clean.assert_not_called()
        task=next(t for t in json.loads((a.ROOT/'.vscode/tasks.json').read_text())['tasks'] if t['label']=='Historical mobility diagnostic (candidate)')
        self.assertEqual(task['args'][-4:],['--scenario','mobility-playtest','--candidate','mobility-response'])
        tasks=json.loads((a.ROOT/'.vscode/tasks.json').read_text())['tasks']
        self.assertEqual([t['label'] for t in tasks if t.get('group',{}).get('kind')=='build' and t['group'].get('isDefault')],['Build main mod'])
        self.assertEqual([t['label'] for t in tasks if t.get('group',{}).get('kind')=='test' and t['group'].get('isDefault')],['Run selected test'])
        manual=next(t for t in tasks if t['label']=='Build main mod')
        self.assertEqual(manual['args'],['-B','scripts/native_activation.py','--mode','manual','--expect-runner',a.RUNNER_FORMAT])
        self.assertTrue(manual['group']['isDefault'])
        bindings=json.loads((a.ROOT/'scripts/operator-keybindings.json').read_text())
        self.assertEqual({b['key']:b['command'] for b in bindings},{'ctrl+shift+b':'workbench.action.tasks.build','ctrl+shift+v':'workbench.action.tasks.test'})
        self.assertEqual(a.load_scenario()[1]['id'],'positive-mobility')

    def test_interactive_gate_blocks_third_boot_on_failed_capacity(self):
        from native_scenarios import mobility_diagnostics as m
        from unittest.mock import patch, Mock
        import types
        e=types.SimpleNamespace(save=Mock(),run=self.p,evidence=self.p)
        client=self.p/'seed-client';seed=client/'saves/World';seed.mkdir(parents=True)
        (seed/'level.dat').write_bytes(b'seed')
        rows=[({'state':'COLLECTED','world':'World'},client,self.p),
              ({'state':'COLLECTED','name':'capacity-held','question_disposition':'SCOPED_PROBE_FAIL_OR_TIMEOUT'},self.p,self.p)]
        with patch.object(m,'run_boot',side_effect=rows) as boot,patch.object(m,'classify_arm'):
            with self.assertRaisesRegex(RuntimeError,'Candidate capacity oracle did not pass'):
                m.collect_arms(e,a,self.p,'wrapper',m.plan_for('mobility-playtest'),None)
            self.assertEqual(boot.call_count,2)

    def test_positive_three_boot_control_fail_closed(self):
        from native_scenarios import positive_mobility as p
        control=self.p/'control';tokens=[]
        for index in (1,2,3):
            token=a.prepare_control(control,index,None if index==1 else p.WORLD,positive=True);tokens.append(token)
            self.assertEqual((control/'request').read_text().splitlines(),[token,str(index),'-' if index==1 else p.WORLD])
            for k,v in [('client-ready','READY'),('world-claimed',p.WORLD),('terminal','READY_TO_STOP')]:self.signal(control,k,token,v)
            if index==2:
                with self.assertRaises(RuntimeError):a.prepare_control(control,3,p.WORLD)
                self.signal(control,'stop-request',token,'TIMEOUT_OR_FAILURE')
                with self.assertRaises(RuntimeError):a.prepare_control(control,3,p.WORLD,positive=True)
                (control/'stop-request').unlink()
        self.assertEqual(len(set(tokens)),3)
        self.assertTrue((control.with_name('control-phase1')/'terminal').exists())
        self.assertTrue((control.with_name('control-phase2')/'terminal').exists())
        with self.assertRaises(RuntimeError):a.prepare_control(control,4,p.WORLD,positive=True)

    def test_positive_exact_native_marker_schema(self):
        import gzip
        from native_scenarios import positive_mobility as p
        path=self.p/'marker.dat';scope='1'*64+':1='+'2'*64;digest=hashlib.sha256((scope+'\n').encode()).hexdigest()
        fields=[self.save,self.s1,'42',digest,scope]
        def write(values,extra=b''):
            value=';'.join(values).encode();path.write_bytes(gzip.compress(p.PREFIX+struct.pack('>H',len(value))+value+p.SUFFIX+struct.pack('>i',5023)+b'\x00'+extra))
        write(fields);parsed,tail=p.marker_parts(path,a);self.assertEqual(parsed['seal'],42);self.assertEqual(parsed['scopes'],[scope]);self.assertEqual(tail,p.SUFFIX+struct.pack('>i',5023)+b'\x00')
        for fault in ([*fields,scope],[*fields[:3],self.digest,scope],[*fields[:2],'0',*fields[3:]]):
            write(fault)
            with self.assertRaises(RuntimeError):p.marker_parts(path,a)
        write(fields,b'junk')
        with self.assertRaises(RuntimeError):p.marker_parts(path,a)

    def positive_events(self,player,body):
        # Synthetic rows for the host oracle only. Not a real native journal or a
        # substitute for the independent exact Foundation replay.
        from native_scenarios import positive_mobility as p
        rows=[];middle=str(uuid.uuid4());roomids=[str(uuid.uuid4()) for _ in range(3)]
        def event(k,f,seq=None):rows.append({'seq':seq if seq is not None else len(rows)+10,'kind':k,'fields':list(map(str,f))})
        for room in roomids:event('commission.phase.v1',[room,'COMMISSIONED'])
        event('lift.service.v1',[p.SERVICE,p.TOWER,'STANDARD',2,1,400,p.FROM+',65;'+middle+',70;'+p.TO+',75'])
        seq=rows[-1]['seq'];event('lift.layout.v1',[p.SERVICE],seq);event('lift.car.create.v1',[p.CAR,p.SERVICE,p.FROM],seq);event('build.shaft.transfer.v1',[str(uuid.uuid4()),p.SERVICE],seq)
        seq+=1
        for station in (p.FROM,middle,p.TO):event('lift.station.access.v2',[p.SERVICE,station],seq)
        def ticket(person,order,state):return [person,str(order),'0',p.SERVICE,p.FROM,p.TO,str(order),state,'' if state=='WAITING' else p.CAR]+(['PLAYER'] if person==player else [])
        for person,order in ((p.NPC,1),(player,2)):event('lift.ticket.queue.v1',ticket(person,order,'WAITING'));event('lift.ticket.state.v1',ticket(person,order,'OFFERED'));event('lift.ticket.state.v1',ticket(person,order,'RIDING'))
        for y,z in [(65,z) for z in range(8,0,-1)]+[(y,0) for y in range(65,75)]+[(75,z) for z in range(8)]:
            op=str(uuid.uuid4());event('cell.group.attempt.v1',[op,p.TOWER,p.CAR,'1',self.s1,'1',f'{y}:{z}:iron:iron:glass','ATTEMPTED','ATTEMPT_DURABLE','synthetic']);event('cell.group.phase.v1',[op,'VERIFIED','GROUP_PHYSICAL_READBACK_CONFIRMED'])
        event('lift.ticket.exit.v1',[p.NPC,1,0,p.TO]);event('lift.player.exit.v1',[player,2,0,p.TO]);event('person.update.v1',[p.NPC,'Fixture rider','VISITOR',p.CORRIDOR,'UNEMPLOYED','','','1',body,'ACTIVE','2','1','0']);event('trip.step.v1',[p.NPC,1,1,0]);return rows

    def test_positive_journal_oracle_discriminates_shared_steps_and_exit(self):
        from native_scenarios import positive_mobility as p
        import copy
        player,body=str(uuid.uuid4()),str(uuid.uuid4());events=self.positive_events(player,body);result=p.positive_journal(events,player,body,a)
        self.assertEqual(len(result['shared_carrier_steps']),26);self.assertEqual(result['shared_vertical_steps'],list(range(65,75)))
        for fault in ('missing_motion','no_player_board','wrong_route','quarantine','no_exit','no_walk','wrong_body','duplicate_service','wrong_offset','wrong_ticket','wrong_exit_ticket','duplicate_board'):
            with self.subTest(fault=fault):
                rows=copy.deepcopy(events)
                if fault=='missing_motion':rows.pop(next(i for i,r in enumerate(rows) if r['kind']=='cell.group.phase.v1'))
                elif fault=='no_player_board':rows=[r for r in rows if not (r['kind']=='lift.ticket.state.v1' and r['fields'][0]==player and r['fields'][7]=='RIDING')]
                elif fault=='wrong_route':next(r for r in rows if r['kind']=='lift.ticket.queue.v1')['fields'][5]=p.FROM
                elif fault=='quarantine':next(r for r in rows if r['kind']=='cell.group.phase.v1')['fields'][1]='QUARANTINED'
                elif fault=='no_exit':rows=[r for r in rows if r['kind']!='lift.player.exit.v1']
                elif fault=='no_walk':rows=[r for r in rows if r['kind']!='trip.step.v1']
                elif fault=='wrong_body':next(r for r in rows if r['kind']=='person.update.v1')['fields'][8]=str(uuid.uuid4())
                elif fault=='duplicate_service':rows.append(next(r for r in rows if r['kind']=='lift.service.v1'))
                elif fault=='wrong_offset':next(r for r in rows if r['kind']=='cell.group.attempt.v1')['fields'][6]='65:0:iron:iron:glass'
                elif fault=='wrong_ticket':next(r for r in rows if r['kind']=='lift.ticket.state.v1' and r['fields'][0]==player)['fields'][1]='99'
                elif fault=='wrong_exit_ticket':next(r for r in rows if r['kind']=='lift.player.exit.v1')['fields'][1]='99'
                elif fault=='duplicate_board':
                    i=next(i for i,r in enumerate(rows) if r['kind']=='lift.ticket.state.v1' and r['fields'][7]=='RIDING');rows.insert(i+1,copy.deepcopy(rows[i]))
                with self.assertRaises(RuntimeError):p.positive_journal(rows,player,body,a)
        rows=copy.deepcopy(events);i=next(i for i,r in enumerate(rows) if r['kind']=='cell.group.attempt.v1');attempt=copy.deepcopy(rows[i]);rows[i+1:i+1]=[{'seq':attempt['seq'],'kind':'cell.group.phase.v1','fields':[attempt['fields'][0],'PREPARED','GROUP_LATE_WAIT_NO_WRITE']},attempt]
        self.assertEqual(p.positive_journal(rows,player,body,a)['shared_vertical_steps'],list(range(65,75)))

    def test_positive_pose_oracle_requires_simultaneous_real_motion_and_ground(self):
        from native_scenarios import positive_mobility as p
        folder=self.p/'client-2';control=folder/'control';control.mkdir(parents=True);player,body=str(uuid.uuid4()),str(uuid.uuid4())
        def pose(t,role,id,x,y,z,ground,gravity):return '\t'.join(map(str,(t,role,id,x,y,z,ground,gravity)))+'\n'
        def write(fault=None):
            server=[];client=[]
            for t,y in enumerate(range(66,75),1):
                server.append(pose(t,'player',player,41.5,y,1.5,'false','true'));server.append(pose(t,'npc',body,42.5,y if fault!='separate' else 65,2.5,'true','false'));client.append(pose(t,'player',player,41.5,y,1.5,'false','false' if fault=='no_arm' else 'true'))
            for t in range(10,130):
                server.append(pose(t,'player',player,43.5,75,16.5,'false' if fault=='server_air' else 'true','false'));server.append(pose(t,'npc',body if fault!='identity' else player,43.5,75,15.5,'true','false'));client.append(pose(t,'player',player,43.5,75,16.5,'true','true' if fault=='client_gravity' else 'false'))
            (control/'server-poses.tsv').write_text(''.join(server));(control/'client-poses.tsv').write_text(''.join(client))
        write();self.assertEqual(p.physical(folder,2,player,body,a)['shared_cabin_observations'],9)
        for fault in ('separate','no_arm','server_air','client_gravity','identity'):
            write(fault)
            with self.assertRaises(RuntimeError):p.physical(folder,2,player,body,a)

    def test_positive_exact_call_callback_and_ack(self):
        from native_scenarios import positive_mobility as p
        player,nonce=str(uuid.uuid4()),str(uuid.uuid4());prefix='[Server thread/INFO] [STDOUT/]: '
        choose=prefix+f'SBT_LIFT_CALL_CHOOSE post=177 player={player} nonce={nonce} to={p.TO}\n'
        ack=prefix+f'SBT_LIFT_CALL_ACK post=181 player={player} nonce={nonce} service={p.SERVICE} from={p.FROM} to={p.TO} order=2\n'
        rows=p.call_records(choose+ack,player,a);self.assertEqual(rows['ACK'],p.parse_ack(p.ack_value(rows['ACK']),a));self.assertEqual(p.call_records(choose+ack[:-1],player,a),{'CHOOSE':rows['CHOOSE']})
        for fault in (ack,choose+choose+ack,choose+ack+ack,choose.replace(p.TO,p.FROM)+ack,choose+ack.replace(nonce,str(uuid.uuid4())),choose+ack.replace('order=2','order=3'),choose+ack.replace('post=181','post=176'),choose+ack.replace(player,str(uuid.uuid4())),choose+ack.replace(p.FROM,p.TO)):
            with self.assertRaises(RuntimeError):p.call_records(fault,player,a)
        events=self.positive_events(player,str(uuid.uuid4()));self.assertEqual(p.correlate_ack(rows['ACK'],events,player,a),next(r['seq'] for r in events if r['kind']=='lift.ticket.queue.v1' and r['fields'][0]==player))
        for fault in ('missing','duplicate','wrong_target','wrong_order'):
            import copy
            bad=copy.deepcopy(events);q=next(r for r in bad if r['kind']=='lift.ticket.queue.v1' and r['fields'][0]==player)
            if fault=='missing':bad.remove(q)
            elif fault=='duplicate':bad.append(q)
            elif fault=='wrong_target':q['fields'][5]=p.FROM
            else:q['fields'][6]='3'
            with self.assertRaises(RuntimeError):p.correlate_ack(rows['ACK'],bad,player,a)

    def test_positive_live_call_monitor_requires_real_correlated_ack(self):
        from native_scenarios import positive_mobility as p
        from unittest.mock import patch
        control=self.p/'control';control.mkdir();token=str(uuid.uuid4());player,nonce=str(uuid.uuid4()),str(uuid.uuid4());log=self.p/'console';log.write_text('')
        choose=f'SBT_LIFT_CALL_CHOOSE post=177 player={player} nonce={nonce} to={p.TO}\n';ack=f'SBT_LIFT_CALL_ACK post=180 player={player} nonce={nonce} service={p.SERVICE} from={p.FROM} to={p.TO} order=2\n'
        m=p.CallMonitor(log,control,token,player,a);m();self.assertIsNone(a.read_signal(control,'menu-ack',token));log.write_text(choose+ack);m();self.assertIsNone(a.read_signal(control,'menu-ack',token))
        (control/'menu-selection').write_text(token+'\n'+p.MENU_SELECTION+'\n');log.write_text(choose+ack[:-1]);m();self.assertIsNone(a.read_signal(control,'menu-ack',token));log.write_text(choose+ack);m();m();self.assertEqual(a.read_signal(control,'menu-ack',token),p.ack_value(m.report['ACK']))
        (control/'menu-ack').unlink();log.write_text(choose);m=p.CallMonitor(log,control,token,player,a)
        with patch.object(p.time,'monotonic',return_value=100):m()
        with patch.object(p.time,'monotonic',return_value=116):
            with self.assertRaisesRegex(RuntimeError,'no matching durable call ACK'):m()
        self.assertIsNone(a.read_signal(control,'menu-ack',token));log.write_text(choose+ack.replace('order=2','order=3'))
        with self.assertRaises(RuntimeError):m()
        self.assertIsNone(a.read_signal(control,'menu-ack',token))

    def test_positive_partial_audit_keeps_open_custody_and_not_authorized(self):
        from native_scenarios import positive_mobility as p
        player,body=str(uuid.uuid4()),str(uuid.uuid4());rows=self.positive_events(player,body)
        rows=[r for r in rows if r['kind']!='lift.player.exit.v1']
        result=p.partial_journal(rows,player,a);self.assertEqual(result['strict_gate'],'NOT_AUTHORIZED');self.assertEqual(result['commissioning']['state'],'MATCHED');self.assertEqual(result['shared_motion_count'],26);self.assertEqual(result['open_ticket_receipts'][0]['state'],'RIDING');self.assertEqual(result['npc_onward'][0]['body'],body)
        with self.assertRaises(RuntimeError):p.positive_journal(rows,player,body,a)
        # No envelope means no assertion of a successful journal or physical observation.
        out=p.failed_phase_audit(self.p,{},self.p/'missing',player,a,lambda text:{});self.assertFalse(out['rejoin_authorized']);self.assertIn('envelope_error',out);self.assertNotIn('journal',out)

    def test_positive_failed_owner_replay_independent_of_pose_evidence(self):
        from native_scenarios import positive_mobility as p
        from types import SimpleNamespace
        from unittest.mock import patch,Mock
        folder=self.p/'client-2';folder.mkdir();path=folder/'foundation-v1.journal';path.write_bytes(b'captured')
        copy=self.p/'positive-failed-audit.journal';player,body=str(uuid.uuid4()),str(uuid.uuid4())
        e=SimpleNamespace(evidence=self.p,run=self.p,jdk=self.p,receipt={'stages':[{'name':'client-2','token':'test'}],'positive_mobility':{}},save=Mock(),log_command=Mock())
        for mode in ('known','unknown','existing','unqualified'):
            with self.subTest(mode=mode):
                e.log_command.reset_mock();result={'rejoin_authorized':False,'pose_error':'missing pose'}
                if mode!='unqualified':result['boundary']={'binding':'exact-seal'}
                if mode=='known':result['npc_body_journal']=body
                if mode=='existing':copy.write_bytes(b'unrelated')
                with patch.object(p,'failed_phase_audit',return_value=result),patch.object(a,'exe',return_value='java'):
                    p.record_failed_phase(e,self.p/'candidate.jar',player,{},self.p/'previous',a)
                report=e.receipt['positive_mobility']['failed_phase2_audit'];self.assertFalse(report['rejoin_authorized']);self.assertEqual(path.read_bytes(),b'captured')
                if mode in ('known','unknown'):
                    self.assertEqual(e.log_command.call_count,1);self.assertEqual(e.log_command.call_args.args[1][-4:],[player,body if mode=='known' else '-','exact-seal','--diagnostic']);self.assertEqual(report['owner_replay'],'OBSERVED_RESTORED_CUSTODY_ONLY');self.assertFalse(copy.exists())
                else:
                    e.log_command.assert_not_called();self.assertNotIn('owner_replay',report)
                    if mode=='existing':self.assertEqual(copy.read_bytes(),b'unrelated');copy.unlink()

    def test_positive_return_call_ack_uses_distinct_route_and_order(self):
        from native_scenarios import positive_mobility as p
        player,nonce=str(uuid.uuid4()),str(uuid.uuid4());choose=f'SBT_LIFT_CALL_CHOOSE post=200 player={player} nonce={nonce} to={p.FROM}\n';ack=f'SBT_LIFT_CALL_ACK post=202 player={player} nonce={nonce} service={p.SERVICE} from={p.TO} to={p.FROM} order=3\n'
        rows=p.call_records(choose+ack,player,a,3);self.assertEqual(rows['ACK'],p.parse_ack(p.ack_value(rows['ACK']),a,3))
        for fault in (choose+ack.replace('order=3','order=2'),choose+ack.replace(p.TO,p.FROM),choose+ack.replace('post=202','post=199')):
            with self.assertRaises(RuntimeError):p.call_records(fault,player,a,3)
        with self.assertRaises(RuntimeError):p.call_records(choose+ack,player,a,2)
        control=self.p/'return-control';control.mkdir();token=str(uuid.uuid4());log=self.p/'return-console';log.write_text(choose+ack);m=p.CallMonitor(log,control,token,player,a,3);m();self.assertIsNone(a.read_signal(control,'menu-ack',token));self.signal(control,'menu-selection',token,p.RETURN_SELECTION);m();self.assertEqual(a.read_signal(control,'menu-ack',token),p.ack_value(rows['ACK']))

    def test_positive_landing_receipts_require_actual_same_contact_identity(self):
        from native_scenarios import positive_mobility as p
        player,session=str(uuid.uuid4()),str(uuid.uuid4())
        def line(order,y,seq=71,post=300):return f'[Server thread/INFO] SBT_PLAYER_LANDING_ACK post={post} player={player} ticket={order} session={session} seq={seq} fx=41.5 fy={y} fz=16.5 sx=41.5 sy={y} sz=16.5 cx=41.52 cy={y} cz=16.5\n'
        upper=line(2,75);lower=line(3,65);self.assertEqual(p.landing_receipts(upper,player,a,2)[0]['session'],session);self.assertEqual(p.landing_receipts(lower,player,a,3)[0]['ticket'],3)
        self.assertEqual(len(p.landing_receipts(upper+line(2,75,72,303),player,a,2)),2)
        for fault in ('',upper+upper,upper.replace('ticket=2','ticket=3'),upper.replace('cy=75','cy=75.02'),upper.replace('cx=41.52','cx=41.7'),upper.replace('sx=41.5','sx=NaN'),upper.replace('fz=16.5','fz=15.5'),upper.replace(player,str(uuid.uuid4())),upper+line(2,75,70,303),upper+line(2,75,72,303).replace(session,str(uuid.uuid4()))):
            with self.assertRaises(RuntimeError):p.landing_receipts(fault,player,a,2)
        with self.assertRaises(RuntimeError):p.landing_receipts(lower,player,a,2)

    def return_events(self,player):
        from native_scenarios import positive_mobility as p
        rows=[]
        def event(k,f):rows.append({'seq':len(rows)+8000,'kind':k,'fields':list(map(str,f))})
        def ticket(state):return [player,3,0,p.SERVICE,p.TO,p.FROM,3,state,'' if state=='WAITING' else p.CAR,'PLAYER']
        event('lift.ticket.queue.v1',ticket('WAITING'));event('lift.ticket.state.v1',ticket('OFFERED'));event('lift.ticket.state.v1',ticket('RIDING'))
        for y,z in [(75,z) for z in range(8,4,-1)]+[(y,4) for y in range(75,65,-1)]+[(65,z) for z in range(4,8)]:
            op=str(uuid.uuid4());event('cell.group.attempt.v1',[op,p.TOWER,p.CAR,'1',self.s1,'1',f'{y}:{z}:iron:iron:glass','ATTEMPTED','ATTEMPT_DURABLE','synthetic']);event('cell.group.phase.v1',[op,'VERIFIED','GROUP_PHYSICAL_READBACK_CONFIRMED'])
        event('lift.player.exit.v1',[player,3,0,p.FROM]);return rows

    def test_positive_return_journal_distinguishes_downward_motion_and_new_ticket(self):
        from native_scenarios import positive_mobility as p
        import copy
        player,body=str(uuid.uuid4()),str(uuid.uuid4());events=self.return_events(player);result=p.return_journal(events,player,body,a);self.assertEqual(len(result['return_carrier_steps']),18);self.assertEqual(result['queue_order'],3)
        for fault in ('missing_step','wrong_lane','wrong_ticket','missing_board','missing_exit','wrong_exit','repeated_service','npc_trip','extra_attempt','quarantine'):
            with self.subTest(fault=fault):
                rows=copy.deepcopy(events)
                if fault=='missing_step':rows.pop(next(i for i,r in enumerate(rows) if r['kind']=='cell.group.phase.v1'))
                elif fault=='wrong_lane':next(r for r in rows if r['kind']=='cell.group.attempt.v1')['fields'][6]='75:0:iron:iron:glass'
                elif fault=='wrong_ticket':rows[1]['fields'][1]='2'
                elif fault=='missing_board':rows.pop(2)
                elif fault=='missing_exit':rows.pop()
                elif fault=='wrong_exit':rows[-1]['fields'][3]=p.TO
                elif fault=='repeated_service':rows.append({'seq':9999,'kind':'lift.service.v1','fields':[p.SERVICE]})
                elif fault=='npc_trip':rows.append({'seq':9999,'kind':'trip.start.v1','fields':[p.NPC]})
                elif fault=='extra_attempt':rows.append({'seq':9999,'kind':'cell.group.attempt.v1','fields':[str(uuid.uuid4()),p.TOWER,p.CAR,'1',self.s1,'1','65:7:iron:iron:glass','ATTEMPTED','ATTEMPT_DURABLE','synthetic']})
                elif fault=='quarantine':next(r for r in rows if r['kind']=='cell.group.phase.v1')['fields'][1]='QUARANTINED'
                with self.assertRaises(RuntimeError):p.return_journal(rows,player,body,a)

    def test_positive_return_readback_must_precede_new_call_and_real_motion(self):
        from native_scenarios import positive_mobility as p
        folder=self.p/'client-3';control=folder/'control';control.mkdir(parents=True);player,body=str(uuid.uuid4()),str(uuid.uuid4());signal={'restart_post':100,'staging_post':101,'client_restart_tick':5}
        def pose(t,role,id,x,y,z,ground,gravity):return '\t'.join(map(str,(t,role,id,x,y,z,ground,gravity)))+'\n'
        def write(fault=None):
            server=[];client=[]
            for t in range(1,102):
                if not(fault=='missing_readback' and t==55):server.append(pose(t,'player',player,41.5,75,16.5,'false' if fault=='air_readback' and t==55 else 'true','false'))
                server.append(pose(t,'npc',body,43.5,75,15.5,'true','false'));client.append(pose(t,'player',player,41.5,75,16.5,'false' if fault=='client_readback' and t==5 else 'true','false'))
            for t,y in enumerate(range(74,65,-1),102):
                server.append(pose(t,'player',player,41.5,y,5.5 if fault!='wrong_lane' else 1.5,'false','true'));server.append(pose(t,'npc',body,43.5,75,15.5,'true','false'));client.append(pose(t,'player',player,41.5,y,5.5,'false','false' if fault=='no_client_arm' else 'true'))
            for t in range(111,241):
                server.append(pose(t,'player',player,41.5,65,16.5,'true','false'));server.append(pose(t,'npc',body,43.5,75 if fault!='npc_moved' else 65,15.5,'true','false'));client.append(pose(t,'player',player,41.5,65,16.5,'false' if fault=='client_air' else 'true','false'))
            (control/'server-poses.tsv').write_text(''.join(server));(control/'client-poses.tsv').write_text(''.join(client))
        write();self.assertEqual(p.return_physical(folder,player,body,signal,a)['downward_heights'],list(range(74,65,-1)))
        for fault in ('missing_readback','air_readback','client_readback','wrong_lane','no_client_arm','npc_moved','client_air'):
            write(fault)
            with self.assertRaises(RuntimeError):p.return_physical(folder,player,body,signal,a)
        write()
        with self.assertRaises(RuntimeError):p.return_physical(folder,player,body,{**signal,'staging_post':99},a)

    def test_positive_return_signals_bind_readback_before_staging(self):
        from native_scenarios import positive_mobility as p
        folder=self.p/'client-3';control=folder/'control';control.mkdir(parents=True);token,player,body,nonce=(str(uuid.uuid4()) for _ in range(4));(control/'request').write_text(token+'\n3\n'+p.WORLD+'\n')
        fields={'test-profile':p.PROFILE,'client-ready':'READY','world-claimed':p.WORLD,'terminal':'READY_TO_STOP','client-arrival':'LOWER_EGRESS_GROUNDED','server-arrival':body,'restart-arrival':body+';100','client-restart-arrival':'5','player-staged':'TEST_ONLY_AFTER_REJOIN_BEFORE_CALL;101','call-ready':'SOURCE_ANCHOR_GROUNDED','call-request':'VANILLA_USE_ITEM_ON','menu-selection':p.RETURN_SELECTION,'menu-ack':f'202;{player};{nonce};{p.SERVICE};{p.TO};{p.FROM};3'}
        for k,v in fields.items():self.signal(control,k,token,v)
        self.assertEqual(p.signals(folder,3,token,a)['staging_post'],101)
        for key,value in [('player-staged','TEST_ONLY_AFTER_REJOIN_BEFORE_CALL;99'),('restart-arrival',str(uuid.uuid4())+';100'),('menu-selection',p.MENU_SELECTION),('client-arrival','UPPER_EGRESS_GROUNDED'),('seed-installed','TEST_ONLY_EXACT_1159_CELLS')]:
            self.signal(control,key,token,value)
            with self.assertRaises(RuntimeError):p.signals(folder,3,token,a)
            if key in fields:self.signal(control,key,token,fields[key])
            else:(control/key).unlink()

    def test_positive_orchestration_never_rejoins_failed_motion_or_replay(self):
        from native_scenarios import positive_mobility as p
        from types import SimpleNamespace
        from unittest.mock import patch,Mock
        for fault in (None,'seed','boot','signals','motion','physical','ack','landing','replay','return_motion','return_physical','return_landing','return_session','return_replay','return_early_landing'):
            with self.subTest(fault=fault):
                root=self.p/(fault or 'complete');root.mkdir();client=root/'client';evidence=root/'evidence';evidence.mkdir();world=client/'saves'/p.WORLD;world.mkdir(parents=True);(world/'level.dat').write_bytes(b'world')
                jar=evidence/'candidate.jar';jar.write_bytes(b'jar');e=SimpleNamespace(client=client,evidence=evidence,receipt={'jar':{'sha256':a.sha(jar)},'stages':[]},save=Mock(),stage_selected_client=Mock(return_value=jar))
                player,body=str(uuid.uuid4()),str(uuid.uuid4());data=b'';ack={'player':player,'post':20};up_session=str(uuid.uuid4());down_session=str(uuid.uuid4())
                def boot(index,expected_world,positive=False):
                    nonlocal data
                    self.assertTrue(positive);self.assertEqual(expected_world,None if index==1 else p.WORLD)
                    folder=evidence/f'client-{index}';folder.mkdir();(folder/'latest.log').write_text('synthetic');(evidence/f'client-{index}-console.log').write_text('synthetic');data+=bytes([index]);(folder/'foundation-v1.journal').write_bytes(data);e.receipt['stages'].append({'token':str(uuid.uuid4()),'call_monitor':{'ACK':ack}})
                    if index==2 and fault=='boot':raise RuntimeError('boot fault')
                    return {'seal':index},p.WORLD
                e.boot_client=Mock(side_effect=boot)
                def seed(*args):
                    if fault=='seed':raise RuntimeError('seed fault')
                    folder=evidence/'positive-fixture';folder.mkdir();(folder/'seed.journal').write_bytes(data);return {'seal':1}
                def verify(sig):
                    if fault==sig:raise RuntimeError(sig+' fault')
                    return {'verified':sig}
                def fake_signals(folder,index,*args):
                    if index==2 and fault=='signals':raise RuntimeError('signals fault')
                    return {'player':player,'day':1} if index==1 else {'body':body,'ack':ack}
                def landing(text,player,api,index):
                    verify('landing' if index==2 else 'return_landing');return [{'session':up_session if index==2 or fault=='return_session' else down_session,'post':10 if index==3 and fault=='return_early_landing' else 30}]
                with patch.object(p,'signals',side_effect=fake_signals),patch.object(a,'verify_ordinary_loader',return_value={}),patch.object(a,'raw_boundaries',side_effect=lambda path,**kw:{'sha256':a.sha(path),'sequence':len(path.read_bytes()),'selected_events':[]}),patch.object(a,'verify_empty_world'),patch.object(p,'verify_boundary',side_effect=lambda folder,life,*args:life),patch.object(p,'install_seed',side_effect=seed),patch.object(p,'positive_journal',side_effect=lambda *args:verify('motion')),patch.object(p,'physical',side_effect=lambda *args:verify('physical')),patch.object(p,'return_journal',side_effect=lambda *args:verify('return_motion')),patch.object(p,'return_physical',side_effect=lambda *args:verify('return_physical')),patch.object(p,'landing_receipts',side_effect=landing),patch.object(p,'replay_audit',side_effect=lambda *args:verify('replay' if args[3]==2 else 'return_replay')),patch.object(p,'correlate_ack',side_effect=lambda *args:verify('ack')),patch.object(p,'record_failed_phase') as diagnostic:
                    if fault is None:self.assertEqual(p.run(e,a),p.PASS_STATE);self.assertEqual(e.boot_client.call_count,3)
                    else:
                        with self.assertRaises(RuntimeError):p.run(e,a)
                        self.assertEqual(e.boot_client.call_count,1 if fault=='seed' else 3 if fault.startswith('return_') else 2);self.assertNotIn('native',e.receipt);self.assertEqual(diagnostic.call_count,0 if fault=='seed' else 1)
                        if fault.startswith('return_'):self.assertEqual(len(e.receipt['native_runs']),2)

if __name__=='__main__': unittest.main(verbosity=2)
