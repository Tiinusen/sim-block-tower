"""Build/inspect one ordinary NeoForge candidate; selected Test observes two client boots.
Test observer is a separate staged project; no existing saves or global installs.
"""
from pathlib import Path, PurePosixPath
import argparse, datetime as dt, gzip, hashlib, io, json, os, re, shutil, struct
import subprocess, sys, time, urllib.request, uuid, zipfile, signal

ROOT = Path(__file__).resolve().parents[1]
GRADLE = '9.2.1'
GRADLE_SHA = '72f44c9f8ebcb1af43838f45ee5c4aa9c5444898b3468ab3f4af7b6076c5bc3f'
NEO = '26.3.0.103'
MC = '26.3'
PLUGIN = '2.0.149'
GRADLE_URL = f'https://services.gradle.org/distributions/gradle-{GRADLE}-bin.zip'
FOUNDATION = 'com.simblocktower.foundation.'
ADAPTER = 'com.simblocktower.neoforge.'
EXT = ('java.', 'net.minecraft.', 'net.neoforged.', 'com.mojang.', 'org.slf4j.', 'org.spongepowered.asm.mixin.')
MAP = ROOT/'experiments/preserved/foundation-regression'
BUILD_FILES = ('build.gradle', 'settings.gradle', 'gradle.properties', 'scripts/native_activation.py', 'scripts/ActivationDependencies.java', 'scripts/run_active_foundation.py', 'Makefile', '.vscode/tasks.json', 'scripts/activation_checks.py', 'scripts/operator-keybindings.json', '.vscode/settings.json')


def require(ok, message):
    if not ok: raise RuntimeError(message)


def sha(path):
    h = hashlib.sha256()
    with path.open('rb') as f:
        for chunk in iter(lambda: f.read(1024*1024), b''): h.update(chunk)
    return h.hexdigest()


def write_json(path, data):
    path.write_text(json.dumps(data, indent=2, ensure_ascii=True)+'\n', encoding='utf-8')


def read_json(path): return json.loads(path.read_text(encoding='utf-8'))


def redirect(path):
    # Python <3.12 does not expose is_junction; Windows reparse points include junctions.
    if path.is_symlink(): return True
    if os.name == 'nt' and path.exists():
        import stat
        return bool(getattr(path.lstat(), 'st_file_attributes', 0) & stat.FILE_ATTRIBUTE_REPARSE_POINT)
    return False


def directory(path):
    require(not redirect(path), f'Refusing redirected path: {path}')
    path.mkdir(exist_ok=True, parents=True)
    require(path.is_dir(), f'Not a directory: {path}')
    return path


def clean_env():
    env = dict(os.environ)
    for key in ('JAVA_TOOL_OPTIONS', '_JAVA_OPTIONS', 'JDK_JAVA_OPTIONS', 'JDK_JAVAC_OPTIONS', 'CLASSPATH', 'GRADLE_OPTS', 'JAVA_OPTS', 'GRADLE_RO_DEP_CACHE'):
        env.pop(key, None)
    env['CLASSPATH'] = ''
    return env


def jdk_candidates():
    # Explicit override first; do not silently substitute it if wrong.
    if os.environ.get('SBT_JDK25_HOME'):
        yield Path(os.environ['SBT_JDK25_HOME']); return
    if os.environ.get('JAVA_HOME'): yield Path(os.environ['JAVA_HOME'])
    javac = shutil.which('javac')
    if javac: yield Path(javac).resolve().parent.parent
    if os.name == 'nt':
        for base in (os.environ.get('ProgramFiles'), os.environ.get('ProgramW6432'), os.environ.get('LOCALAPPDATA')):
            if not base: continue
            for vendor in ('Java', 'Eclipse Adoptium', 'Microsoft', 'Amazon Corretto', 'Zulu', 'BellSoft', 'Programs/Eclipse Adoptium', 'Programs/Java'):
                p = Path(base)/vendor
                if p.is_dir():
                    for d in sorted(p.iterdir(), reverse=True):
                        if d.is_dir(): yield d
    else:
        for p in (Path('/usr/lib/jvm'), Path('/opt/java')):
            if p.is_dir(): yield from sorted(p.iterdir(), reverse=True)


def exe(home, name): return home/'bin'/(name + ('.exe' if os.name == 'nt' else ''))


def choose_jdk(env, observations):
    seen = set()
    for home in jdk_candidates():
        home = home.resolve()
        if home in seen: continue
        seen.add(home)
        if not all(exe(home, n).is_file() for n in ('java', 'javac', 'jdeps')): continue
        row = {'home': str(home)}; observations.append(row)
        try:
            for name in ('java','javac','jdeps'):
                r = subprocess.run([str(exe(home,name)), '-version' if name != 'jdeps' else '--version'], env=env, capture_output=True, text=True, encoding='utf-8', errors='replace', timeout=20)
                row[name] = {'exit':r.returncode,'version':(r.stdout+r.stderr).strip()}
            if (all(row[n]['exit']==0 for n in ('java','javac','jdeps')) and
                re.search(r'version "25(?:[.\-+"]|$)',row['java']['version']) and
                re.match(r'javac 25(?:[.\-+\s]|$)',row['javac']['version']) and
                re.match(r'25(?:[.\-+\s]|$)',row['jdeps']['version'])):
                return home
        except (OSError,subprocess.TimeoutExpired) as e: row['error']=str(e)
    raise RuntimeError('No actual JDK 25 found. Set SBT_JDK25_HOME to the existing JDK 25 directory (not bin); no system changes were made.')


def download(url, target, digest):
    require(re.fullmatch(r'[0-9a-f]{64}',digest), 'Invalid expected SHA-256')
    if target.exists():
        require(not redirect(target) and sha(target)==digest, f'Existing download hash mismatch: {target.name}')
        return
    print('Download',target.name,flush=True)
    tmp=target.with_suffix(target.suffix+'.partial')
    require(not tmp.exists(),f'Existing partial download: {tmp.name}')
    try:
        with urllib.request.urlopen(url,timeout=60) as response, tmp.open('xb') as f:
            deadline=time.monotonic()+1200
            while True:
                data=response.read(1024*1024)
                if not data: break
                require(time.monotonic()<deadline,'Download deadline exceeded')
                f.write(data)
        require(sha(tmp)==digest, f'Download SHA-256 mismatch: {target.name}')
        tmp.rename(target)
    except BaseException:
        # Preserve partial file as diagnostic in disposable output, not a usable artifact.
        raise


def safe_extract(archive, target):
    with zipfile.ZipFile(archive) as z:
        for info in z.infolist():
            p=PurePosixPath(info.filename)
            require(not p.is_absolute() and p.parts and '..' not in p.parts and '\\' not in info.filename and ':' not in info.filename, 'Unsafe archive member')
            require((info.external_attr >> 16) & 0o170000 != 0o120000,'Archive symlink forbidden')
        z.extractall(target)


def source_members():
    base=read_json(MAP/'activation-source-map.json')['members']
    additions=read_json(MAP/'activation-composition-map.json')['additions']
    expected={r['path']:r['active_sha256'] for r in base if r['path'].startswith('src/main/')}
    require(len(expected)==119,'Unexpected frozen production membership')
    require({r['path'] for r in additions}=={'src/main/java/com/simblocktower/neoforge/SimBlockTower.java','src/main/resources/META-INF/neoforge.mods.toml'},'Composition addition boundary')
    for r in additions: expected[r['path']]=r['sha256']
    actual={p.relative_to(ROOT).as_posix() for p in (ROOT/'src/main').rglob('*') if p.is_file()}
    require(actual==set(expected),f'Production membership mismatch: {sorted(actual ^ set(expected))}')
    for name,digest in expected.items():
        p=ROOT/name
        require(not redirect(p) and p.resolve().is_relative_to(ROOT/'src/main') and sha(p)==digest,f'Production source hash mismatch: {name}')
    return expected


def inspect_jar(jar, expected):
    sources={p.removeprefix('src/main/java/').removesuffix('.java').replace('/','.') for p in expected if p.endswith('.java')}
    resources={p.removeprefix('src/main/resources/'):h for p,h in expected.items() if p.startswith('src/main/resources/')}
    with zipfile.ZipFile(jar) as z:
        names=[i.filename for i in z.infolist() if not i.is_dir()]
        require(len(names)==len(set(names)), 'Duplicate jar entries')
        classes={n.removesuffix('.class').replace('/','.') for n in names if n.endswith('.class')}
        top={c.split('$',1)[0] for c in classes}
        require(top==sources, f'Jar classes differ from production source: {sorted(top ^ sources)}')
        require(set(names)=={c.replace('.','/')+'.class' for c in classes}|set(resources)|{'META-INF/MANIFEST.MF'},'Unexpected non-class jar member')
        for path,h in resources.items(): require(hashlib.sha256(z.read(path)).hexdigest()==h,f'Resource differs: {path}')
        for cls in classes:
            raw=z.read(cls.replace('.','/')+'.class')
            require(raw[:4]==b'\xca\xfe\xba\xbe' and int.from_bytes(raw[6:8],'big')==69,f'Not Java 25 class: {cls}')
        cfg=json.loads(z.read('sbt-native-movement.mixins.json'))
        require(cfg['required'] is True and cfg['client']==['CarrierInputAccessor'] and set(cfg['mixins'])=={'ManagedVillagerBrainMixin','ManagedVillagerPushMixin'},'Unexpected mixin side boundary')
        require(all(cfg['package']+'.'+m in classes for m in cfg['mixins']+cfg['client']),'Missing mixin class')
    return {'top_level_count':len(top),'class_count':len(classes),'classes':sorted(classes),'resources':resources,'sha256':sha(jar)}


def inspect_dependencies(text, classes):
    known=set(classes); seen=set(); edges=set(); count=0
    for line in text.splitlines():
        tokens=line.strip().split()
        if len(tokens)<3 or tokens[1]!='->': continue
        source,target=tokens[:3:2]
        if source not in known:
            # Jdeps archive summary has an archive filename rather than a Java class name.
            if source.endswith('.jar'): continue
            if source.startswith('com.simblocktower.'): raise RuntimeError(f'Unregistered compiled source: {source}')
            continue
        seen.add(source); count+=1
        require('not found' not in line,f'Unresolved dependency: {line}')
        if target.startswith('com.simblocktower.'):
            require(target in known,f'Unknown product/test dependency: {source} -> {target}')
        if source.startswith(FOUNDATION):
            require(target.startswith('java.') or target.startswith(FOUNDATION) and target in known,f'Forbidden Foundation dependency: {source} -> {target}')
        else:
            require(source.startswith(ADAPTER),f'Unexpected adapter/composition class: {source}')
            require(target in known or target.startswith(EXT),f'Unqualified adapter dependency: {source} -> {target}')
        edges.add((source,target))
    require(seen==known,f'Incomplete compiled coverage: {len(seen)}/{len(known)}; missing {sorted(known-seen)}')
    return {'checked_classes':len(seen),'rows':count,'unique_edges':len(edges)}


def raw_boundaries(path):
    # A NEW disposable smoke save cannot have a checkpoint. Verify every frame hash and ordinal.
    raw=path.read_bytes(); stream=io.BytesIO(raw); sequence=0; events=[]
    def take(n):
        data=stream.read(n); require(len(data)==n,'Truncated journal'); return data
    while stream.tell()<len(raw):
        magic,version,length=struct.unpack('>III',take(12))
        require(magic==0x53425432 and version==1 and 1<=length<=4*1024*1024,'Unexpected journal frame in fresh smoke')
        body=take(length); require(hashlib.sha256(body).digest()==take(32),'Journal frame digest mismatch')
        b=io.BytesIO(body)
        def field(n):
            val=b.read(n); require(len(val)==n,'Truncated journal event'); return val
        def utf(): return field(struct.unpack('>H',field(2))[0])
        seq,n=struct.unpack('>qI',field(12)); sequence+=1
        require(seq==sequence and 1<=n<=1024,'Journal sequence/event count mismatch')
        for _ in range(n):
            kind=utf().decode('ascii'); nf=struct.unpack('>I',field(4))[0]; require(nf<=64,'Journal field count')
            fields=[utf() for _ in range(nf)]
            if kind in ('save.bind.v1','save.world.open.v1','save.world.seal.v1'):
                require(n==1,'Save boundary must be isolated transaction')
                events.append({'seq':seq,'kind':kind,'fields':[v.decode('ascii') for v in fields]})
        require(b.tell()==len(body),'Extra journal event bytes')
    require(sequence>0,'Empty journal')
    return {'sha256':sha(path),'sequence':sequence,'events':events}


def parse_lifecycle(text):
    require(not re.search(r'SBT_ACTIVATION (?:bind_failed|post_failed|stop_failed)',text),'Runtime explicitly reported failure')
    bound=re.findall(r'SBT_ACTIVATION bound save=([0-9a-f-]+) sequence=(\d+) matched_sequence=(\d+) matched_session=([0-9a-f-]+|none)',text)
    post=re.findall(r'SBT_ACTIVATION first_post save=([0-9a-f-]+)',text)
    seal=re.findall(r'SBT_ACTIVATION seal_ack_and_close save=([0-9a-f-]+) sequence=(\d+) posts=(\d+)',text)
    require(text.count('SBT_ACTIVATION mod_loaded')==1 and len(bound)==len(post)==len(seal)==1,'Expected one load/bind/Post/seal per process')
    save,start,matched,session=bound[0]; end_save,end,posts=seal[0]
    require(str(uuid.UUID(save))==save==post[0]==end_save and int(end)>int(start) and int(posts)>0,'Lifecycle identity/order mismatch')
    return {'save':save,'start':int(start),'matched':int(matched),'matched_session':session,'seal':int(end),'posts':int(posts)}


def verify_boundary(life, journal, prior=None):
    events=journal['events']; expected=['save.bind.v1','save.world.open.v1','save.world.seal.v1']+(['save.world.open.v1','save.world.seal.v1'] if prior else [])
    require([e['kind'] for e in events]==expected,'Unexpected number/order of save boundary transactions')
    binding,opening,sealing=events[0],events[-2],events[-1]; save=life['save']
    require(binding['fields']==[save] and len(opening['fields'])==2 and opening['fields'][0]==save,'Journal bind/open mismatch')
    session=opening['fields'][1]; uuid.UUID(session)
    digest=hashlib.sha256(b'').hexdigest()
    require(sealing['fields']==[save,session,str(life['seal']),digest] and sealing['seq']==journal['sequence']==life['seal'],'Raw journal final seal mismatch')
    require(opening['seq']<=life['start']<sealing['seq'],'Raw open/start order mismatch')
    if prior:
        require(save==prior['save'] and life['matched']==prior['seal'] and life['matched_session']==prior['session'] and session!=prior['session'],'Native restart did not read back the prior seal')
        require(events[-3]['fields']==[save,prior['session'],str(prior['seal']),digest],'Prior seal changed')
    else: require(life['matched']==0 and life['matched_session']=='none','Fresh save unexpectedly matched previous seal')
    return {**life,'session':session,'digest':digest}



OBSERVER_ROOT = 'scripts/native-client'
OBSERVER_FILES = (
    'build.gradle','settings.gradle','TEST-CLIENT-OPTIONS.defaults.txt',
    'src/main/resources/META-INF/neoforge.mods.toml',
    'src/main/java/com/simblocktower/activationtest/ActivationSignals.java',
    'src/main/java/com/simblocktower/activationtest/ActivationTest.java',
    'src/main/java/com/simblocktower/activationtest/ActivationClient.java',
)


def observer_members():
    base=ROOT/OBSERVER_ROOT
    expected={f'{OBSERVER_ROOT}/{n}' for n in OBSERVER_FILES}
    actual={x.relative_to(ROOT).as_posix() for x in base.rglob('*') if x.is_file()}
    require(actual==expected, 'Observer source membership mismatch: '+str(sorted(actual ^ expected)))
    result={}
    for name in sorted(expected):
        path=ROOT/name
        require(safe_local_file(path,base), 'Unsafe observer source: '+name)
        result[name]=sha(path)
    return result


def safe_local_file(path,root):
    if not path.is_file() or not path.is_relative_to(root): return False
    current=path
    while True:
        if redirect(current): return False
        if current==root: break
        current=current.parent
    return path.resolve().is_relative_to(root.resolve())


def valid_world_name(name):
    return bool(name and name not in ('.','..') and not re.search(r'[/\\:\r\n\x00]',name))


def one_world(client):
    saves=client/'saves'
    require(saves.is_dir() and not redirect(saves),'No isolated saves directory')
    worlds=[x for x in saves.iterdir() if x.is_dir()]
    require(len(worlds)==1 and not redirect(worlds[0]),'Exactly one unredirected disposable save required')
    name=worlds[0].name
    require(valid_world_name(name),'Invalid save folder')
    require(safe_local_file(worlds[0]/'level.dat',worlds[0]),'Save level.dat missing or unsafe')
    return name


def read_signal(control,name,token):
    require(not redirect(control),'Redirected control directory')
    path=control/name
    if not path.exists():
        require(not redirect(path),'Redirected control marker')
        return None
    require(safe_local_file(path,control) and path.stat().st_size<=8192,'Unsafe control marker: '+name)
    lines=path.read_text(encoding='utf-8').splitlines()
    require(len(lines)==2 and lines[0]==token,'Malformed/stale control marker: '+name)
    return lines[1]


def prepare_control(control,index,expected_world=None):
    require(index in (1,2),'Unknown test phase')
    require(not redirect(control),'Redirected control directory')
    if index==1:
        require(expected_world is None and not control.exists(),'Unexpected existing client session')
    else:
        require(valid_world_name(expected_world),'Invalid restart target')
        require(safe_local_file(control/'request',control),'Prior session request missing')
        lines=(control/'request').read_text(encoding='utf-8').splitlines()
        require(len(lines)==3 and lines[1:]==['1','-'] and str(uuid.UUID(lines[0]))==lines[0],'Prior request invalid')
        token=lines[0]
        require(read_signal(control,'client-ready',token)=='READY'
                and read_signal(control,'world-claimed',token)==expected_world
                and read_signal(control,'terminal',token)=='READY_TO_STOP'
                and read_signal(control,'stop-request',token) is None,'Prior session markers do not authorize restart')
        archive=control.with_name(control.name+'-phase1')
        require(not archive.exists() and not redirect(archive),'Prior marker archive already exists')
        control.rename(archive)
    control.mkdir()
    token=str(uuid.uuid4())
    (control/'request').write_text(f'{token}\n{index}\n{expected_world if index==2 else "-"}\n',encoding='utf-8')
    return token


def request_stop(control,token):
    # Publish only a scoped graceful-stop request. Never fabricate a terminal outcome.
    path=control/'stop-request'
    if path.exists():
        require(read_signal(control,'stop-request',token)=='TIMEOUT_OR_FAILURE','Invalid stop request')
        return
    require(not redirect(control) and not redirect(path),'Unsafe stop request')
    temp=control/'stop-request.tmp'
    with temp.open('x',encoding='utf-8') as out: out.write(token+'\nTIMEOUT_OR_FAILURE\n')
    temp.rename(path)


def watch_client(proc,control,token,expected_world=None,*,startup=1200,world_wait=300,run_wait=120,shutdown=90,grace=60,poll=0.5):
    """Wait for independently bounded client, world, observer and shutdown stages.
    Timeout requests ordinary Minecraft.stop; a forced termination is never PASS.
    """
    state='client startup'
    deadline=time.monotonic()+startup
    world=None; timings={}; started=time.monotonic()
    try:
        while True:
            # Read process state first, then the final on-disk markers if it has exited.
            code=proc.poll()
            ready=read_signal(control,'client-ready',token)
            claim=read_signal(control,'world-claimed',token)
            terminal=read_signal(control,'terminal',token)
            if ready is not None: require(ready=='READY','Unexpected client-ready status')
            if claim is not None:
                require(valid_world_name(claim),'Invalid claimed world')
                require(expected_world is None or claim==expected_world,'Wrong restart world')
                require(world is None or world==claim,'World claim changed')
                world=claim
            if terminal is not None: require(terminal=='READY_TO_STOP','Observer reported '+terminal)
            if state=='client startup' and ready=='READY':
                timings['client_ready_s']=round(time.monotonic()-started,3)
                state='world creation/rejoin'; deadline=time.monotonic()+world_wait
                print('Client ready. Waiting for the isolated world.',flush=True)
            if state=='world creation/rejoin' and world is not None:
                timings['world_claimed_s']=round(time.monotonic()-started,3)
                state='observer completion'; deadline=time.monotonic()+run_wait
                print('World claimed. Waiting for automatic observer completion.',flush=True)
            if state=='observer completion' and terminal=='READY_TO_STOP':
                timings['terminal_s']=round(time.monotonic()-started,3)
                state='ordinary client shutdown'; deadline=time.monotonic()+shutdown
                print('Observer complete; waiting for normal game shutdown and journal seal.',flush=True)
            if code is not None:
                require(code==0,'Client/Gradle nonzero exit: '+str(code))
                require(state=='ordinary client shutdown' and ready=='READY' and claim==world
                        and terminal=='READY_TO_STOP','Client exited before qualified terminal')
                require(read_signal(control,'stop-request',token) is None,'Failure stop requested')
                timings['exit_s']=round(time.monotonic()-started,3)
                return {'world':world,'timings':timings,'terminal':terminal}
            require(time.monotonic()<deadline,'Client deadline exceeded: '+state)
            time.sleep(poll)
    except BaseException:
        if proc.poll() is None:
            try:
                request_stop(control,token)
                print('Test incomplete; requested ordinary client shutdown.',flush=True)
                proc.wait(timeout=grace)
            except BaseException:
                if proc.poll() is None: terminate_tree(proc)
        raise


def host_command(command):
    if os.name=='nt' and command[0].lower().endswith('.bat'):
        require(not any(re.search(r'[%!&|<>^()\r\n]',v) for v in command),'Unsafe batch argument')
        return 'cmd.exe /d /s /c "'+subprocess.list2cmdline(command)+'"'
    return command


class Execution:
    def __init__(self, mode="build"):
        require(mode in ("build", "test"), "Unknown activation mode")
        self.mode=mode
        # Do not let a Windows cmd metacharacter in a checkout influence invocation of Gradle.bat.
        require(os.name!='nt' or not re.search(r'[%!&|<>^()\r\n]',str(ROOT)),'Use a short ordinary path, e.g. C:\\sbt\\activation')
        for p in (ROOT/'dist',ROOT/'dist'/('test' if mode=='test' else 'main'),ROOT/'dist'/('test' if mode=='test' else 'main')/'activation'):
            directory(p)
        self.run_id=dt.datetime.now(dt.timezone.utc).strftime('%Y%m%dT%H%M%SZ')+'-'+uuid.uuid4().hex[:8]
        self.run=ROOT/'dist'/('test' if mode=='test' else 'main')/'activation'/self.run_id; self.run.mkdir()
        self.evidence=self.run/'evidence'; self.evidence.mkdir()
        self.env=clean_env()
        self.receipt={'run_id':self.run_id,'format':'sbt-native-activation-client-v2','mode':mode,'minecraft':MC,'neoforge':NEO,'gradle':GRADLE,'moddevgradle':PLUGIN,'gradle_zip_sha256':GRADLE_SHA,'state':'INCOMPLETE','native':'NOT_RUN','client':'NOT_RUN','stages':[]}
        self.save()
    def save(self): write_json(self.evidence/'receipt.json',self.receipt)
    def log_command(self,name,command,cwd,timeout):
        command=list(map(str,command)); row={'name':name,'command':command,'cwd':str(cwd),'exit':None,'state':'RUNNING'}
        self.receipt['stages'].append(row); self.save()
        print('Stage:',name,flush=True)
        try:
            with (self.evidence/(name+'.log')).open('wb') as out:
                proc=subprocess.Popen(host_command(command),cwd=cwd,env=self.env,stdout=out,stderr=subprocess.STDOUT, **process_group())
                try: code=proc.wait(timeout=timeout)
                except BaseException:
                    terminate_tree(proc); raise
            row['exit']=code; row['state']='EXITED'; self.save()
            require(code==0,f'{name} failed, exit {code}')
        except BaseException as e:
            row['state']='FAILED'; row['error']=str(e); self.save(); raise
    def preflight(self):
        self.receipt['inputs']=source_members()
        self.receipt['build_inputs']={p:sha(ROOT/p) for p in BUILD_FILES}
        if self.mode=='test': self.receipt['observer_inputs']=observer_members()
        self.receipt['jdk_candidates']=[]
        self.jdk=choose_jdk(self.env,self.receipt['jdk_candidates']); self.receipt['jdk']=str(self.jdk)
        self.env['JAVA_HOME']=str(self.jdk); self.env['PATH']=str(self.jdk/'bin')+os.pathsep+self.env.get('PATH','')
        self.env['GRADLE_USER_HOME']=str(directory(self.run/'gradle-user-home'))
        tmp=directory(self.run/'tmp'); self.env['TEMP']=self.env['TMP']=self.env['TMPDIR']=str(tmp)
        self.save()
    def build(self):
        self.foundation_output=ROOT/'dist/test'/('active-foundation-'+self.run_id)
        self.log_command('foundation',[sys.executable,'-B',ROOT/'scripts/run_active_foundation.py','--output',self.foundation_output],ROOT,1200)
        source_receipt=self.foundation_output/'receipt.json'
        shutil.copy2(source_receipt,self.evidence/'foundation-receipt.json')
        data=read_json(source_receipt)
        require(len(data['results'])==54 and all(r['exit']==0 for r in data['results']) and data['negative_control']['passed'],'Foundation verification incomplete')
        self.log_command('preserved-witnesses',[sys.executable,'-B',ROOT/'scripts/run_experiment.py','preserved-witnesses'],ROOT,600)
        self.log_command('frozen-transfer',[sys.executable,'-B',ROOT/'scripts/check_frozen_transfer.py'],ROOT,180)
        self.stage=self.run/'project'; self.stage.mkdir()
        for path,digest in self.receipt['inputs'].items():
            dest=self.stage/path; dest.parent.mkdir(parents=True,exist_ok=True); shutil.copy2(ROOT/path,dest)
            require(sha(dest)==digest,'Stage source differs from verified input')
        for path in ('settings.gradle','build.gradle','gradle.properties'):
            shutil.copy2(ROOT/path,self.stage/path)
        archive=self.run/f'gradle-{GRADLE}-bin.zip'; download(GRADLE_URL,archive,GRADLE_SHA)
        tool=self.run/'tool'; tool.mkdir(); safe_extract(archive,tool)
        gradle=tool/f'gradle-{GRADLE}'/'bin'/('gradle.bat' if os.name=='nt' else 'gradle'); self.gradle=gradle
        require(gradle.is_file(),'Verified distribution has no Gradle launcher')
        if os.name!='nt': gradle.chmod(0o755)
        # All args are controlled and cwd is isolated. cmd.exe /d avoids AutoRun scripts.
        def g(*args):
            return [gradle,*args]
        common=('--no-daemon','--console=plain','--project-cache-dir','dist/main/project-cache','-Porg.gradle.java.installations.fromEnv=JAVA_HOME')
        self.log_command('gradle-version',g(*common,'--version'),self.stage,90)
        require(f'Gradle {GRADLE}' in (self.evidence/'gradle-version.log').read_text(encoding='utf-8',errors='replace'),'Gradle version mismatch')
        self.log_command('gradle-build',g(*common,'--stacktrace','clean','jar','activationClasspath'),self.stage,1800)
        out=self.stage/'dist/main/build'; jars=list((out/'libs').glob('*.jar'))
        require(len(jars)==1,'Expected exactly one production jar')
        self.jar=jars[0]
        self.receipt['jar']=inspect_jar(self.jar,self.receipt['inputs']); self.save()
        if self.mode=='test': shutil.copy2(self.jar,self.evidence/'candidate.jar')
        cp=out/'activation-classpath.txt'; shutil.copy2(out/'activation-dependencies.txt',self.evidence/'dependency-graph.txt')
        paths=cp.read_text(encoding='utf-8').splitlines()
        require(paths and len(paths)==len(set(paths)),'Empty/duplicate compile classpath')
        self.receipt['compile_artifacts']=[]
        for name in paths:
            p=Path(name).resolve(); require(p.is_file() and p.suffix=='.jar' and p.is_relative_to(self.run),'Classpath escape or non-jar input: '+name)
            self.receipt['compile_artifacts'].append({'path':str(p.relative_to(self.run)),'sha256':sha(p),'bytes':p.stat().st_size})
        self.save()
        self.log_command('compiled-dependencies',[exe(self.jdk,'java'),ROOT/'scripts/ActivationDependencies.java',self.jar,cp],self.stage,180)
        self.receipt['compiled_dependency_gate']=inspect_dependencies((self.evidence/'compiled-dependencies.log').read_text(encoding='utf-8',errors='replace'),self.receipt['jar']['classes'])
        # Run original layer DAG over actual native build's Foundation class subset, not prior JVM output.
        compiled=self.run/'native-foundation-classes'; compiled.mkdir()
        with zipfile.ZipFile(self.jar) as z:
            for n in z.namelist():
                if n.startswith('com/simblocktower/foundation/') and n.endswith('.class'):
                    p=compiled/n; p.parent.mkdir(parents=True,exist_ok=True); p.write_bytes(z.read(n))
        tests=self.foundation_output/'test-classes'
        self.log_command('native-foundation-dag',[exe(self.jdk,'java'),'-cp',str(compiled)+os.pathsep+str(tests),'com.simblocktower.foundation.ArchitectureGate',self.stage/'src/main/java',compiled],self.stage,180)
        self.receipt['build']='PASS_COMPILE_AND_INSPECTION'; self.save()
        if self.mode=='build':
            mods=directory(ROOT/'dist/main/mod'); dest=mods/self.jar.name
            require(not redirect(dest), 'Redirected product output')
            temp=mods/(self.jar.name+'.'+self.run_id+'.tmp')
            shutil.copy2(self.jar,temp); require(sha(temp)==self.receipt['jar']['sha256'],'Product export mismatch')
            temp.replace(dest)
            self.receipt['product_output']=str(dest.relative_to(ROOT)); self.save()
            print('Ordinary mod JAR:',dest,flush=True)
    def client_snapshot(self,index):
        folder=directory(self.evidence/f'client-{index}')
        if self.client.is_dir():
            for name in ('logs/latest.log','logs/debug.log'):
                path=self.client/name
                if path.is_file() and not redirect(path): shutil.copy2(path,folder/path.name)
            crashes=self.client/'crash-reports'
            if crashes.is_dir() and not redirect(crashes):
                for item in crashes.glob('*.txt'):
                    if item.is_file() and not redirect(item): shutil.copy2(item,folder/item.name)
            control=self.client/'sbt-activation-control'
            if control.is_dir() and not redirect(control):
                dest=directory(folder/'control')
                for item in control.iterdir():
                    if item.is_file() and not redirect(item): shutil.copy2(item,dest/item.name)
            saves=self.client/'saves'
            if saves.is_dir() and not redirect(saves):
                worlds=[x for x in saves.iterdir() if x.is_dir() and not redirect(x)]
                # Never export arbitrary existing worlds or follow redirected descendants.
                if len(worlds)==1:
                    world=worlds[0]
                    for name in ('simblocktower/foundation-v1.journal','level.dat'):
                        path=world/name
                        if safe_local_file(path,world): shutil.copy2(path,folder/path.name)
                    for marker in world.rglob('*world_identity*'):
                        if safe_local_file(marker,world):
                            dest=folder/'native-marker'/marker.relative_to(world)
                            directory(dest.parent); shutil.copy2(marker,dest)
        return folder

    def boot_client(self,index,expected_world=None):
        control=self.client/'sbt-activation-control'
        token=prepare_control(control,index,expected_world)
        path=self.evidence/f'client-{index}-console.log'
        command=list(map(str,[self.gradle,'--no-daemon','--console=plain','--project-cache-dir',
                      'dist/test/project-cache','-Porg.gradle.java.installations.fromEnv=JAVA_HOME',
                      '--stacktrace','runClient']))
        row={'name':f'client-{index}','command':command,'cwd':str(self.client_project),
             'token':token,'expected_world':expected_world,'exit':None,'state':'RUNNING'}
        self.receipt['stages'].append(row); self.save()
        print('Stage:',row['name'],flush=True)
        if index==1:
            print('When Minecraft opens: create ONE new Creative Superflat world. Any name. Then leave the game focused; it will close automatically.',flush=True)
        else:
            print('Automatic restart of the same verified save. No operator input needed.',flush=True)
        try:
            with path.open('wb') as out:
                proc=subprocess.Popen(host_command(command),cwd=self.client_project,env=self.env,
                                      stdout=out,stderr=subprocess.STDOUT, **process_group())
                try:
                    row.update(watch_client(proc,control,token,expected_world))
                    row['exit']=proc.returncode
                    row['state']='EXITED'
                except BaseException:
                    row['exit']=proc.poll()
                    if proc.poll() is None: terminate_tree(proc)
                    raise
            folder=self.client_snapshot(index)
            # One source of lifecycle log lines; console and latest.log may contain duplicates.
            log=folder/'latest.log'
            text=(log if log.is_file() else path).read_text(encoding='utf-8',errors='replace')
            return parse_lifecycle(text),row['world']
        except BaseException as e:
            row['state']='FAILED'; row['error']=str(e)
            try: self.client_snapshot(index)
            except Exception as capture_error: row['snapshot_error']=str(capture_error)
            raise
        finally: self.save()

    def smoke(self):
        require(self.receipt.get('build')=='PASS_COMPILE_AND_INSPECTION','Native run requires prior successful build')
        self.receipt['native']='STARTED'; self.receipt['client']='STARTED'; self.save()
        self.client=directory(self.run/'client')
        require(not list(self.client.iterdir()),'Client directory not empty')
        self.client_project=directory(self.run/'client-project')
        for name,digest in self.receipt['observer_inputs'].items():
            src=ROOT/name; dest=self.client_project/src.relative_to(ROOT/'scripts/native-client')
            directory(dest.parent); shutil.copy2(src,dest)
            require(sha(dest)==digest,'Staged observer input changed')
        shutil.copy2(ROOT/'gradle.properties',self.client_project/'gradle.properties')
        # A separate development project with only the test observer's sources. The product
        # is a single runtimeOnly file dependency: the already inspected exact JAR.
        installed=self.evidence/'candidate.jar'
        require(sha(installed)==self.receipt['jar']['sha256'],'Candidate jar mismatch')
        options=self.client_project/'TEST-CLIENT-OPTIONS.defaults.txt'
        lines=[l for l in options.read_text(encoding='utf-8').splitlines() if l.strip() and not l.startswith('#')]
        (self.client/'options.txt').write_text('\\n'.join(lines)+'\\n',encoding='utf-8')
        shutil.copy2(self.client/'options.txt',self.evidence/'client-options.txt')
        # No client preparation reuses a prior game directory or normal .minecraft options.
        self.log_command('observer-build',[self.gradle,'--no-daemon','--console=plain',
                         '--project-cache-dir','dist/test/project-cache',
                         '-Porg.gradle.java.installations.fromEnv=JAVA_HOME','--stacktrace','classes'],
                         self.client_project,1800)
        prior=None; world_name=None; self.receipt['native_runs']=[]
        for index in (1,2):
            require(sha(installed)==self.receipt['jar']['sha256'],'Product jar changed between boots')
            if index==1:
                saves=self.client/'saves'
                require(not redirect(saves) and (not saves.exists() or saves.is_dir() and not list(saves.iterdir())),
                        'Unexpected previous save')
            else:
                require(one_world(self.client)==world_name,'Restart save changed')
            life,observed_world=self.boot_client(index,world_name)
            require(one_world(self.client)==observed_world,'World claim differs from actual sole save')
            require(world_name is None or observed_world==world_name,'Restart opened a different save')
            world_name=observed_world
            require(sha(installed)==self.receipt['jar']['sha256'],'Product jar changed during boot')
            folder=self.evidence/f'client-{index}'
            journal_path=folder/'foundation-v1.journal'; j=raw_boundaries(journal_path)
            verified=verify_boundary(life,j,prior)
            if prior: require(journal_path.read_bytes().startswith((self.evidence/'client-1/foundation-v1.journal').read_bytes()),'Prior journal bytes were rewritten')
            marker_files=list((folder/'native-marker').rglob('*.dat'))
            require(len(marker_files)==1,'Expected exactly one saved native identity marker')
            raw=marker_files[0].read_bytes(); raw=gzip.decompress(raw) if raw[:2]==b'\\x1f\\x8b' else raw
            binding=f"{verified['save']};{verified['session']};{verified['seal']};{verified['digest']}".encode('ascii')
            require(raw.count(binding)==1 and b'binding' in raw,'Native marker did not contain exact sealed identity')
            require((folder/'level.dat').is_file(),'Native world level data missing')
            self.receipt['native_runs'].append({'world_folder':world_name,'lifecycle':verified,'journal':j,
                'marker_sha256':sha(marker_files[0]),'level_dat_sha256':sha(folder/'level.dat')})
            self.save(); prior=verified
            # Authorize second boot only after all first-stage terminal/raw/save checks pass.
        self.receipt['native']='PASS_SCOPED_INTEGRATED_TWO_BOOTS'
        self.receipt['client']='PASS_SCOPED_TWO_BOOTS'; self.save()

    def export(self):
        # Copy regression receipt if the reached Foundation step failed partway through.
        if any(s['name']=='foundation' for s in self.receipt['stages']):
            p=self.foundation_output/'receipt.json'
            if p.is_file() and not (self.evidence/'foundation-receipt.json').exists(): shutil.copy2(p,self.evidence/'foundation-receipt.json')
        self.save()
        output=self.run/f'SBT-ACTIVATION-RESULT-{self.run_id}.zip'
        with zipfile.ZipFile(output,'x',zipfile.ZIP_DEFLATED) as z:
            for p in sorted(self.evidence.rglob('*')):
                if p.is_file(): z.write(p,p.relative_to(self.evidence).as_posix())
        with zipfile.ZipFile(output) as z: require(z.testzip() is None and 'receipt.json' in z.namelist(),'Evidence ZIP verification failed')
        # Latest is a verified byte-identical copy; every run retains its own original.
        if self.mode=='test' and self.receipt['state']!='SYNTHETIC_NEGATIVE_CONTROL':
            latest=ROOT/'dist/test/SBT-ACTIVATION-LATEST.zip'
            temp=latest.with_name('SBT-ACTIVATION-LATEST-'+self.run_id+'.tmp')
            try:
                require(not redirect(latest),'Redirected latest result path')
                require(not temp.exists() and not redirect(temp),'Unsafe latest temporary output')
                shutil.copy2(output,temp)
                require(sha(temp)==sha(output),'Latest evidence copy mismatch')
                temp.replace(latest)
                print('\nRETURN THIS FILE (also on failure):\n'+str(latest),flush=True)
            except Exception as exc:
                print('Latest copy failed; original verified result remains: '+str(exc),flush=True)
                print('\nRETURN THIS FILE (also on failure):\n'+str(output),flush=True)
        else:
            print('\nRETURN THIS FILE (also on failure):\n'+str(output),flush=True)
        return output


def process_group():
    return {'creationflags':subprocess.CREATE_NEW_PROCESS_GROUP} if os.name=='nt' else {'start_new_session':True}


def terminate_tree(proc):
    if os.name=='nt':
        # Windows taskkill /T includes Gradle/Java children, not just their cmd wrapper.
        try: subprocess.run(['taskkill','/PID',str(proc.pid),'/T','/F'],stdout=subprocess.DEVNULL,stderr=subprocess.DEVNULL,timeout=15)
        except (OSError,subprocess.TimeoutExpired): pass
    else:
        try: os.killpg(proc.pid,signal.SIGKILL)
        except ProcessLookupError: pass
    if proc.poll() is None: proc.kill()
    proc.wait(timeout=15)


def main():
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument('--mode',choices=('build','test'),default='build',help='Build ordinary product or run selected isolated native verification')
    p.add_argument('--preflight-only',action='store_true',help='Diagnostic local toolchain/input check; never build or download')
    a=p.parse_args()
    require(__debug__,'Optimized Python forbidden for verification')
    e=Execution(a.mode); status=1
    try:
        e.preflight()
        if a.preflight_only: e.receipt['state']='PREFLIGHT_ONLY'; status=0
        else:
            e.build()
            if a.mode=='test': e.smoke()
            e.receipt['state']='COMPLETE_SCOPED' if a.mode=='test' else 'BUILD_ONLY_NATIVE_NOT_RUN'; status=0
    except BaseException as exc:
        e.receipt['state']='BLOCKED_OR_FAILED'; e.receipt['error']=f'{type(exc).__name__}: {exc}'
        if e.receipt['native']=='STARTED': e.receipt['native']='FAILED_OR_INCOMPLETE'
        if e.receipt['client']=='STARTED': e.receipt['client']='FAILED_OR_INCOMPLETE'
        print(e.receipt['error'],flush=True)
    finally:
        try: e.export()
        except BaseException as exc:
            status=1
            print(f'New evidence ZIP export failed: {type(exc).__name__}: {exc}',flush=True)
            print('Do not return an older LATEST ZIP. Raw diagnostics from this run: '+str(e.evidence),flush=True)
    return status

if __name__=='__main__': raise SystemExit(main())
