"""Build and inspect the ordinary NeoForge candidate; run one selected test or manual client.
Strict verification is independent of scoped development actions; Play saves remain outside disposable output.
"""
from pathlib import Path, PurePosixPath
import argparse, datetime as dt, gzip, hashlib, io, json, os, re, shutil, struct
import subprocess, sys, time, uuid, zipfile, signal, codecs, stat, importlib
from contextlib import contextmanager
import active_source_identity as current_source

ROOT = Path(__file__).resolve().parents[1]
RUNNER_FORMAT = 'sbt-native-activation-client-v16'
# Standard Gradle user home is reused, as in the verified historical MDK runs.
# Old project-owned cache is preserved but not used or repaired by this candidate.
CACHE_POLICY = 'standard-gradle-home'
CACHE_OWNER = 'SimBlockTower native tool/dependency cache v1\n'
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
WRAPPER_FILES = ('gradlew', 'gradlew.bat', 'gradle/wrapper/gradle-wrapper.jar', 'gradle/wrapper/gradle-wrapper.properties')
WRAPPER_SHA256 = {
    'gradlew': 'fb68debc1b1acf8ec55dc0d5e5495e1dedd0bd6b61f304bee61613eeb2bd9b92',
    'gradlew.bat': 'fedad02c18e266ec094995a5751b7fe1eb6e74f66bf75db64fae2e50eb22c234',
    'gradle/wrapper/gradle-wrapper.jar': '423cb469ccc0ecc31f0e4e1c309976198ccb734cdcbb7029d4bda0f18f57e8d9',
    'gradle/wrapper/gradle-wrapper.properties': 'ae9287ed83e55d3a7e1fc1475faaf03fe6cb6e216a976d64852b1c4312ae3559',
}
BUILD_FILES = WRAPPER_FILES + ('build.gradle', 'settings.gradle', 'gradle.properties', 'scripts/native_activation.py', 'scripts/ActivationDependencies.java', 'scripts/run_active_foundation.py', 'Makefile', '.vscode/tasks.json', 'scripts/activation_checks.py', 'scripts/operator-keybindings.json', '.vscode/settings.json', 'scripts/clean.py', 'scripts/active_source_identity.py', current_source.LEDGER)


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



@contextmanager
def run_lock():
    """One host process owns the disposable output. Never delete the lock inode.
    OS locks release when the process exits, including abnormal exit.
    """
    state=directory(ROOT/'.tiinex')
    path=state/'native-activation.lock'
    require(not redirect(path), 'Refusing redirected activation lock')
    with path.open('a+b') as handle:
        handle.seek(0)
        try:
            if os.name=='nt':
                import msvcrt
                msvcrt.locking(handle.fileno(),msvcrt.LK_NBLCK,1)
            else:
                import fcntl
                fcntl.flock(handle.fileno(),fcntl.LOCK_EX | fcntl.LOCK_NB)
        except OSError as exc:
            raise RuntimeError('Build/Test/Clean already active (or lock unavailable); dist has not been touched') from exc
        try:
            yield
        finally:
            handle.seek(0)
            if os.name=='nt': msvcrt.locking(handle.fileno(),msvcrt.LK_UNLCK,1)
            else: fcntl.flock(handle.fileno(),fcntl.LOCK_UN)


def cleanup_io_path(path):
    """Use extended Windows spelling for the whole traversal, even for short roots."""
    p=Path(path)
    if os.name!='nt': return p
    require(p.is_absolute() and '..' not in p.parts,'Unsafe cleanup path')
    value=str(p)
    if value.startswith('\\\\?\\'): return p
    if value.startswith('\\\\'): return Path('\\\\?\\UNC\\'+value[2:])
    return Path('\\\\?\\'+value)


def remove_disposable(path, attempts=5):
    """Never traverse an explicitly redirected output; retry transient host failures."""
    physical=cleanup_io_path(path)
    for attempt in range(attempts):
        require(not redirect(physical),f'Refusing redirected disposable output: {path}')
        try:
            if physical.is_dir(): shutil.rmtree(physical)
            elif physical.exists(): physical.unlink()
            require(not physical.exists() and not redirect(physical),f'Cleanup incomplete: {path}')
            return
        except FileNotFoundError:
            if not physical.exists() and not redirect(physical): return
            if attempt==attempts-1: raise
        except OSError:
            if attempt==attempts-1: raise
        print(f'Cleanup retry {attempt+1}/{attempts-1}: {path.name}',flush=True)
        time.sleep(.5*(attempt+1))


def guard_legacy_play_saves(out):
    """Stop before cleanup if a formerly disposable manual save may contain user data."""
    def checked(path):
        require(not redirect(path),f'Refusing redirected legacy Play path: {path}')
        require(not path.exists() or path.is_dir(),f'Invalid legacy Play path: {path}')
        return path.is_dir()
    main=out/'main'
    if not checked(main): return
    roots=[main/'client',main/'run']
    activation=main/'activation'
    if checked(activation):
        for run in activation.iterdir():
            if checked(run): roots.append(run/'client')
    for client in roots:
        if checked(client):
            saves=client/'saves'
            require(not checked(saves) or not any(saves.iterdir()),
                    f'Legacy Play saves preserved; move them out of dist before retrying: {saves}')


def ordinary_play_client():
    """Separate checkout-bound save storage, never included in the disposable dist."""
    checkout=ROOT.resolve(); root=checkout.with_name(checkout.name+'.sbt-play')
    require(not redirect(root),f'Refusing redirected Play storage: {root}')
    owner=root/'owner.json'; expected={'format':'sbt-ordinary-play-storage-v1','checkout':str(checkout)}
    if not root.exists():
        root.mkdir()
        with owner.open('x',encoding='utf-8') as f: json.dump(expected,f)
    require(root.is_dir() and safe_local_file(owner,root) and read_json(owner)==expected,
            f'Unowned or mismatched Play storage; not touched: {root}')
    client=directory(root/'client')
    for name in ('saves','logs','mods','crash-reports'):
        path=client/name
        require(not redirect(path) and (not path.exists() or path.is_dir()),f'Unsafe Play path: {path}')
    require(not (client/'mods').exists() or not any((client/'mods').iterdir()),'Extra mods in ordinary Play storage')
    for name in ('sbt-activation-control','sbt-activation-control-phase1','k3-session.token'):
        path=client/name
        require(not path.exists() and not redirect(path),f'Test state in ordinary Play storage: {path}')
    options=client/'options.txt'
    require(not options.exists() and not redirect(options) or safe_local_file(options,client),'Unsafe Play options')
    return client


def prepare_play_logs(client,run_id):
    """Do not let a previous loader log satisfy this launch's startup oracle."""
    logs=directory(client/'logs')
    for name in ('latest.log','debug.log'):
        path=logs/name
        if path.exists() or redirect(path):
            require(safe_local_file(path,client),f'Unsafe Play log: {path}')
            archived=logs/(run_id+'-previous-'+name)
            require(not archived.exists() and not redirect(archived),'Play log rotation collision')
            path.rename(archived)
    return play_crashes(client)


def play_crashes(client):
    root=client/'crash-reports'
    require(not redirect(root),'Unsafe Play crash directory')
    return {p.name:(p.stat().st_mtime_ns,p.stat().st_size) for p in root.glob('*.txt') if safe_local_file(p,client)}


def new_play_crashes(client,previous):
    return [name for name,version in play_crashes(client).items() if previous.get(name)!=version]


def clean_output():
    require(sys.version_info >= (3,9), 'Python 3.9+ required for safe cleanup')
    # Reject a configured Gradle user home inside the repository before deleting anything.
    standard_gradle_home(os.environ)
    out=ROOT/'dist'
    require(not redirect(out), 'Refusing redirected dist; no output removed')
    if not out.exists():
        print('Fresh output: no previous dist.',flush=True)
        return
    require(out.is_dir(), 'Refusing non-directory dist')
    guard_legacy_play_saves(out)
    # Only the exact validated cache may survive. Do not silently adopt a legacy cache.
    cache=out/'cache'
    if cache.exists() or redirect(cache): validate_cache(cache)
    print('Cleaning disposable output in dist; preserving only owned legacy dist/cache (unused).',flush=True)
    for path in sorted(out.iterdir(),key=lambda p:p.name):
        if path.name=='cache': continue
        remove_disposable(path)
    require(all(p.name=='cache' for p in out.iterdir()), 'dist cleanup incomplete; refusing to run')
    print('Fresh output: previous builds/tests/evidence removed.',flush=True)


class LiveLog:
    """Read a live on-disk child log; raw bytes remain the evidence source."""
    def __init__(self,path):
        self.path=path; self.offset=0
        self.decoder=codecs.getincrementaldecoder('utf-8')(errors='replace')
    def drain(self,final=False):
        with self.path.open('rb') as f:
            f.seek(self.offset)
            remaining=max(0,os.fstat(f.fileno()).st_size-self.offset)
            while remaining:
                data=f.read(min(65536,remaining))
                if not data: break
                self.offset+=len(data); remaining-=len(data)
                text=self.decoder.decode(data)
                if text: print(text,end='',flush=True)
                if not final: break
        if final:
            text=self.decoder.decode(b'',final=True)
            if text: print(text,end='',flush=True)


def wait_visible(proc,name,timeout,log,heartbeat=10,poll=.25):
    started=time.monotonic(); deadline=started+timeout; next_beat=started+heartbeat
    while True:
        log.drain()
        code=proc.poll(); now=time.monotonic()
        if code is not None:
            log.drain(final=True)
            return code
        if now>=deadline: raise subprocess.TimeoutExpired(name,timeout)
        if now>=next_beat:
            print(f'[{name}] running: {now-started:.0f}s elapsed / {timeout}s limit',flush=True)
            next_beat=now+heartbeat
        time.sleep(min(poll,max(0,deadline-now)))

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
        print('Checking JDK:',home,flush=True)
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


def windows_io_path(path):
    """Use the Windows extended absolute path spelling for long local file IO."""
    p=Path(path)
    if os.name!='nt' or len(str(p))<248: return p
    value=str(p)
    require(p.is_absolute() and '..' not in p.parts,'Unsafe long Windows path')
    if value.startswith('\\\\?\\'): return p
    if value.startswith('\\\\'): return Path('\\\\?\\UNC\\'+value[2:])
    return Path('\\\\?\\'+value)


def ordinary_path(path):
    """Normalize Win32 extended prefix for lexical comparisons and receipts."""
    value=str(path)
    if os.name=='nt':
        if value.startswith('\\\\?\\UNC\\'): value='\\\\'+value[8:]
        elif value.startswith('\\\\?\\'): value=value[4:]
    return Path(value)


def validate_cache(root):
    require(not redirect(root) and root.is_dir(),'Refusing redirected or non-directory tool cache')
    owner=root/'owner.txt'
    require(safe_local_file(owner,root) and owner.read_text(encoding='utf-8')==CACHE_OWNER,
            'Invalid or missing dist cache ownership marker')
    return root


def standard_gradle_home(env):
    """Reuse the host's ordinary Gradle home. The runner must never delete it."""
    configured=env.get('GRADLE_USER_HOME')
    raw=Path(configured) if configured else Path.home()/'.gradle'
    require(raw.is_absolute(), 'GRADLE_USER_HOME must be absolute')
    home=raw.resolve()
    project=ROOT.resolve()
    require(home != project and not home.is_relative_to(project),
            'Ordinary Gradle home must be outside the project and disposable dist')
    require(not home.exists() or home.is_dir(), 'Gradle user home is not a directory')
    return home


def stage_wrapper(stage, identities):
    """Stock Gradle wrapper, exact source bytes staged with each project."""
    for name in WRAPPER_FILES:
        src=ROOT/name; dest=stage/name
        require(safe_local_file(src,ROOT), 'Wrapper source missing or redirected: '+name)
        require(identities[name]==WRAPPER_SHA256[name] and sha(src)==identities[name],
                'Wrapper source identity changed: '+name)
        directory(dest.parent)
        shutil.copy2(src,dest)
        require(sha(dest)==identities[name], 'Staged wrapper identity mismatch: '+name)
    launcher=stage/('gradlew.bat' if os.name=='nt' else 'gradlew')
    if os.name!='nt': launcher.chmod(0o755)
    return launcher


def classpath_artifact(name, roots):
    """Qualify exact Gradle-reported JAR, with distinct failure reasons."""
    raw=Path(name)
    length=len(str(raw))
    label=f'{name} (path length {length})'
    require(raw.is_absolute() and '..' not in raw.parts,'Classpath not absolute or contains traversal: '+label)
    require(raw.suffix.lower()=='.jar','Classpath non-JAR suffix: '+label)
    ordinary=ordinary_path(raw)
    roots={key:ordinary_path(value.resolve(strict=True)) for key,value in roots.items()}
    require(any(ordinary.is_relative_to(root) for root in roots.values()),'Classpath outside allowed roots: '+label)
    try:
        resolved=ordinary_path(windows_io_path(raw).resolve(strict=True))
        physical=windows_io_path(resolved)
        info=physical.stat()
    except OSError as exc:
        raise RuntimeError(f'Classpath inaccessible or missing: {label}; {type(exc).__name__}: {exc}') from exc
    matches=[(key,root) for key,root in roots.items() if resolved.is_relative_to(root)]
    require(len(matches)==1,'Classpath resolved outside allowed roots or ambiguous: '+label)
    require(stat.S_ISREG(info.st_mode),'Classpath not a regular file: '+label)
    key,root=matches[0]
    try:
        require(zipfile.is_zipfile(physical),'Classpath not a ZIP/JAR: '+label)
        digest=sha(physical)
    except OSError as exc:
        raise RuntimeError(f'Classpath read failed: {label}; {type(exc).__name__}: {exc}') from exc
    return {'root':key,'path':str(resolved.relative_to(root)),'sha256':digest,
            'bytes':info.st_size,'path_length':length}


def source_members():
    expected,_=current_source.verify_production(ROOT)
    return expected


# Explicit test-only candidate. The original source_members gate is always
# required before this delta is considered. No caller-supplied path or digest.
CANDIDATE_RECIPES = {
    'boarding-opportunity': ('experiments/capacity-and-shared-support/diagnostics/boarding-opportunity/candidate.json',
                             'e63c20037fb1d8db747f406aa311db171c96aacfcef7b12a232d0990131e238c'),
    'loaded-board-recovery': ('experiments/capacity-and-shared-support/diagnostics/loaded-board-recovery/return-candidate.json',
                              'adc744f29d38c340d0d6be9053de261e49cdfafe697f8b1b2a5c08d0adf9b004'),
    'mobility-response': ('experiments/capacity-and-shared-support/diagnostics/mobility-response/candidate.json',
                          'b972c8de8afb1892ed9a4f4472bd38cae483943bc027b35cc2bde8306ee48a7a')
}
# These hashes bind the entire historical input membership, not only the four
# touched files. No old experiment silently follows a new canonical revision.
CANDIDATE_BASE_MAPS = {
    'boarding-opportunity':'2f13925343d4693bb22a05a2465aa9655383489481405ead42d34e9f6e9d0d5a',
    'loaded-board-recovery':'2f13925343d4693bb22a05a2465aa9655383489481405ead42d34e9f6e9d0d5a',
    'mobility-response':'b0f32b224d8648a54046d28a59d2f02f436bce5d6c35fadaa2338676e6200b6a'
}
CANDIDATE_SCENARIOS = {'boarding-opportunity': frozenset(('capacity-control','capacity-held')),
                       'loaded-board-recovery': frozenset(('loaded-board-recovery',)),
                       'mobility-response': frozenset(('mobility-playtest',))}


def candidate_source_plan(candidate, baseline):
    require(candidate in CANDIDATE_RECIPES,'Unknown source candidate')
    name,digest=CANDIDATE_RECIPES[candidate]
    recipe=ROOT/name
    require(safe_local_file(recipe,ROOT),'Unsafe candidate recipe')
    raw=recipe.read_bytes()
    require(hashlib.sha256(raw).hexdigest()==digest,'Candidate recipe identity mismatch')
    spec=json.loads(raw)
    changes=spec['changes']
    scopes={'boarding-opportunity':'disposable experimental candidate; not active production',
            'loaded-board-recovery':'Experimental loaded stationary BOARD rejoin layered over exact native-held boarding-opportunity candidate; no canonical changes.',
            'mobility-response':'Disposable combined mobility response candidate, exact Major 006 active sources; not canonical or native-accepted.'}
    require(spec['scope']==scopes[candidate] and len(changes)==4,'Unexpected candidate scope')
    require(all(p.startswith('src/main/') for p in baseline) and current_source.production_map_digest(baseline)==CANDIDATE_BASE_MAPS[candidate], 'Candidate baseline differs: complete historical production map')
    expected=dict(baseline); overrides={}; delta={}
    for path,change in sorted(changes.items()):
        require(path in baseline and path.startswith('src/main/java/') and path.endswith('.java'),
                'Candidate outside existing Java source membership')
        src=ROOT/path
        require(safe_local_file(src,ROOT/'src/main') and baseline[path]==change['before_sha256'],
                'Candidate baseline differs: '+path)
        before=src.read_bytes()
        require(hashlib.sha256(before).hexdigest()==baseline[path],'Candidate baseline bytes changed: '+path)
        text=before.decode('utf-8')
        for old,new in change['replacements']:
            require(text.count(old)==1,'Candidate replacement not unique: '+path)
            text=text.replace(old,new,1)
        result=text.encode('utf-8')
        after=hashlib.sha256(result).hexdigest()
        require(after==change['after_sha256'] and after!=baseline[path],'Candidate result identity differs: '+path)
        expected[path]=after; overrides[path]=result
        delta[path]={'before_sha256':baseline[path],'after_sha256':after}
    return expected,overrides,{'id':candidate,'recipe':name,'recipe_sha256':digest,
                             'scope':'DISPOSABLE_TEST_ONLY_NOT_ACTIVE_PRODUCT','changes':delta}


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


def raw_boundaries(path, event_kinds=(), *, all_events=False):
    # A NEW disposable smoke save cannot have a checkpoint. Verify every frame hash and ordinal.
    raw=path.read_bytes(); stream=io.BytesIO(raw); sequence=0; events=[]; selected=[]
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
            if all_events or kind in event_kinds:
                selected.append({'seq':seq,'kind':kind,'fields':[v.decode('ascii') for v in fields]})
        require(b.tell()==len(body),'Extra journal event bytes')
    require(sequence>0,'Empty journal')
    result={'sha256':sha(path),'sequence':sequence,'events':events}
    if all_events or event_kinds: result['selected_events']=selected
    return result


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



def verify_ordinary_loader(text,installed,api):
    # Existing real-loader log grammar; no guessing from staged files or observer presence.
    lists=re.findall(r'Mod List:\s*Name Version \(Mod Id\)\s*\n((?:[ \t]+[^\r\n]+\r?\n)+)',text)
    api.require(len(lists)==1,'Expected one actual loader mod list')
    mods=re.findall(r'\(([a-z][a-z0-9_]+)\)\s*$',lists[0],re.M)
    api.require(len(mods)==len(set(mods)) and set(mods)=={'minecraft','neoforge','simblocktower','sbtactivationtest'},'Unexpected ordinary-gate mods: '+str(mods))
    paths=re.findall(r'^\s*- simblocktower \(jar\(([^\r\n]+)\)\)\s*$',text,re.M)
    norm=lambda p:os.path.normcase(str(p).replace('\\','/'))
    api.require(len(paths)==1 and norm(paths[0])==norm(installed),'Ordinary gate did not load inspected product JAR')
    return {'mods':sorted(mods),'loaded_jar':paths[0],'sha256':api.sha(installed)}


def verify_empty_world(journal,index,api):
    """The only allowed durable work is binding, scheduler boot and native seals.
    Count every event; a denied command must not create product state."""
    expected=['save.bind.v1','save.world.open.v1','job.boot.v1','save.world.seal.v1']
    if index==2: expected+=['save.world.open.v1','job.boot.v1','save.world.seal.v1']
    events=journal['selected_events']
    api.require([e['kind'] for e in events]==expected and [e['seq'] for e in events]==list(range(1,len(expected)+1)) and journal['sequence']==len(expected),'Unexpected product or multi-event journal in empty world')
    api.require([e['fields'] for e in events if e['kind']=='job.boot.v1']==[[str(i)] for i in range(1,index+1)],'Unexpected scheduler boot identity')

# Only the selected profile is imported/executed. A new scenario must register a
# fixed module and own its specific source tree and oracle. No arbitrary path or
# all-scenarios fallback is accepted.
SCENARIO_SELECTION = 'scripts/selected-native-test.json'
SCENARIO_REGISTRY = {'lifecycle-smoke': 'native_scenarios.lifecycle_smoke',
                     'ordinary-mobility-gate': 'native_scenarios.lifecycle_smoke',
                     'positive-mobility': 'native_scenarios.positive_mobility',
                     'mobility-diagnostics': 'native_scenarios.mobility_diagnostics',
                     'transport-integration': 'native_scenarios.mobility_diagnostics',
                     'scaffold-only': 'native_scenarios.mobility_diagnostics',
                     'capacity-control': 'native_scenarios.mobility_diagnostics',
                     'capacity-held': 'native_scenarios.mobility_diagnostics',
                     'loaded-board-recovery': 'native_scenarios.mobility_diagnostics',
                     'mobility-playtest': 'native_scenarios.mobility_diagnostics'}
MANUAL_ROOT = 'scripts/native-manual'
MANUAL_FILES = ('build.gradle', 'settings.gradle', 'CLIENT-OPTIONS.defaults.txt')


def load_scenario(explicit=None):
    config=ROOT/SCENARIO_SELECTION
    require(safe_local_file(config,ROOT/'scripts'),'Missing or unsafe selected native test')
    raw=config.read_bytes()
    try: selection=json.loads(raw)
    except (ValueError,UnicodeError) as exc: raise RuntimeError('Invalid native test selection JSON') from exc
    require(isinstance(selection,dict) and set(selection)=={'scenario'} and
            isinstance(selection['scenario'],str) and selection['scenario'] in SCENARIO_REGISTRY,
            'Invalid or unknown configured native scenario')
    selected=selection['scenario'] if explicit is None else explicit
    require(isinstance(selected,str) and selected in SCENARIO_REGISTRY,
            'Unknown native scenario: '+str(selected))
    name=SCENARIO_REGISTRY[selected]
    module_path=ROOT/'scripts'/(name.replace('.','/')+'.py')
    require(safe_local_file(module_path,ROOT/'scripts'),'Missing or unsafe native scenario module')
    digest=sha(module_path)
    module=importlib.import_module(name)
    require(Path(module.__file__).resolve()==module_path.resolve() and
            sha(module_path)==digest and selected in getattr(module,'SCENARIO_IDS',(module.SCENARIO_ID,)) and callable(module.run) and
            isinstance(module.PASS_STATE,str) and 'PASS' in module.PASS_STATE,
            'Native scenario module identity or contract mismatch')
    info={'id':selected,'configured':selection['scenario'],
          'explicit_override':explicit is not None,'selection_sha256':hashlib.sha256(raw).hexdigest(),
          'module':module_path.relative_to(ROOT).as_posix(),'module_sha256':digest}
    return module,info


def profile_members(root,files):
    base=ROOT/root
    expected={f'{root}/{n}' for n in files}
    actual={x.relative_to(ROOT).as_posix() for x in base.rglob('*') if x.is_file()}
    require(actual==expected, 'Client profile source membership mismatch: '+str(sorted(actual ^ expected)))
    result={}
    for name in sorted(expected):
        path=ROOT/name
        require(safe_local_file(path,base), 'Unsafe client profile source: '+name)
        result[name]=sha(path)
    return result


def observer_members(scenario=None):
    if scenario is None: scenario=load_scenario()[0]
    return profile_members(scenario.OBSERVER_ROOT,scenario.OBSERVER_FILES)


def manual_members():
    return profile_members(MANUAL_ROOT,MANUAL_FILES)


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


def client_options(defaults):
    lines=[line for line in defaults.splitlines() if line.strip() and not line.startswith('#')]
    require(lines and all(':' in line and '\\n' not in line for line in lines), 'Invalid isolated client options')
    return '\n'.join(lines)+'\n'


def ordinary_gate_options(defaults):
    # Retain the configured display mode; only the automatic Test pause policy differs.
    overrides={'pauseOnLostFocus':'false'}
    lines=defaults.splitlines()
    require(len({line.split(':',1)[0] for line in lines})==len(lines),'Duplicate isolated option')
    result=[line for line in lines if line.split(':',1)[0] not in overrides]
    return '\n'.join(result+[key+':'+value for key,value in overrides.items()])+'\n'


def marker_payload(raw):
    return gzip.decompress(raw) if raw.startswith(b'\x1f\x8b') else raw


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


def prepare_control(control,index,expected_world=None,*,positive=False):
    require(index in ((1,2,3) if positive else (1,2)),'Unknown test phase')
    require(not redirect(control),'Redirected control directory')
    if index==1:
        require(expected_world is None and not control.exists(),'Unexpected existing client session')
    else:
        require(valid_world_name(expected_world),'Invalid restart target')
        require(safe_local_file(control/'request',control),'Prior session request missing')
        lines=(control/'request').read_text(encoding='utf-8').splitlines()
        require(len(lines)==3 and lines[1:]==[str(index-1),'-' if index==2 else expected_world] and str(uuid.UUID(lines[0]))==lines[0],'Prior request invalid')
        token=lines[0]
        require(read_signal(control,'client-ready',token)=='READY'
                and read_signal(control,'world-claimed',token)==expected_world
                and read_signal(control,'terminal',token)=='READY_TO_STOP'
                and read_signal(control,'stop-request',token) is None,'Prior session markers do not authorize restart')
        archive=control.with_name(control.name+'-phase'+str(index-1))
        require(not archive.exists() and not redirect(archive),'Prior marker archive already exists')
        control.rename(archive)
    control.mkdir()
    token=str(uuid.uuid4())
    (control/'request').write_text(f'{token}\n{index}\n{expected_world if index>1 else "-"}\n',encoding='utf-8')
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


def watch_client(proc,control,token,expected_world=None,*,startup=1200,world_wait=300,run_wait=120,shutdown=90,grace=60,poll=0.5,log=None,heartbeat=10,probe=None):
    """Wait for independently bounded client, world, observer and shutdown stages.
    Timeout requests ordinary Minecraft.stop; a forced termination is never PASS.
    """
    state='client startup'
    deadline=time.monotonic()+startup
    world=None; timings={}; started=time.monotonic(); next_beat=started+heartbeat
    try:
        while True:
            # Read process state first, then the final on-disk markers if it has exited.
            if log is not None: log.drain()
            code=proc.poll()
            ready=read_signal(control,'client-ready',token)
            claim=read_signal(control,'world-claimed',token)
            terminal=read_signal(control,'terminal',token)
            failure=read_signal(control,'client-failure',token)
            require(failure is None,'Client observer failed: '+str(failure))
            if ready is not None: require(ready=='READY','Unexpected client-ready status')
            if claim is not None:
                require(valid_world_name(claim),'Invalid claimed world')
                require(expected_world is None or claim==expected_world,'Wrong restart world')
                require(world is None or world==claim,'World claim changed')
                world=claim
            if probe is not None and world is not None:probe()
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
                if log is not None: log.drain(final=True)
                require(code==0,'Client/Gradle nonzero exit: '+str(code))
                require(state=='ordinary client shutdown' and ready=='READY' and claim==world
                        and terminal=='READY_TO_STOP','Client exited before qualified terminal')
                require(read_signal(control,'stop-request',token) is None,'Failure stop requested')
                timings['exit_s']=round(time.monotonic()-started,3)
                return {'world':world,'timings':timings,'terminal':terminal}
            now=time.monotonic()
            require(now<deadline,'Client deadline exceeded: '+state)
            if now>=next_beat:
                print(f'[client: {state}] {now-started:.0f}s elapsed; stage deadline in {max(0,deadline-now):.0f}s',flush=True)
                next_beat=now+heartbeat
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


def foundation_disposition(data, exit_code, mode, windows):
    """The full regression is a strict, separate gate; no failure exemptions."""
    results=data.get('results', [])
    comp=data.get('compile', [])
    require(len(comp)==2 and all(r.get('exit')==0 for r in comp), 'Foundation compilation incomplete')
    require(len(results)==54 and len({r.get('suite') for r in results})==54 and data.get('negative_control',{}).get('passed') is True, 'Foundation verification incomplete')
    require(exit_code==0 and all(r.get('exit')==0 for r in results), 'Foundation regression failed')
    return 'PASS_54_OF_54'


class Execution:
    def __init__(self, mode="build"):
        require(mode in ("build", "test", "manual"), "Unknown activation mode")
        self.mode=mode
        self.candidate_id=None
        self.source_overrides={}
        # Do not let a Windows cmd metacharacter in a checkout influence invocation of Gradle.bat.
        require(os.name!='nt' or not re.search(r'[%!&|<>^()\r\n]',str(ROOT)),'Use a short ordinary path, e.g. C:\\sbt\\activation')
        for p in (ROOT/'dist',ROOT/'dist'/('test' if mode=='test' else 'main'),ROOT/'dist'/('test' if mode=='test' else 'main')/'activation'):
            directory(p)
        self.run_id=dt.datetime.now(dt.timezone.utc).strftime('%Y%m%dT%H%M%SZ')+'-'+uuid.uuid4().hex[:8]
        self.run=ROOT/'dist'/('test' if mode=='test' else 'main')/'activation'/self.run_id[-8:]; self.run.mkdir()
        self.evidence=self.run/'evidence'; self.evidence.mkdir()
        self.env=clean_env()
        self.receipt={'run_id':self.run_id,'format':RUNNER_FORMAT,'runner_sha256':sha(Path(__file__)),'cache_policy':CACHE_POLICY,'mode':mode,'minecraft':MC,'neoforge':NEO,'gradle':GRADLE,'moddevgradle':PLUGIN,'gradle_zip_sha256':GRADLE_SHA,'state':'INCOMPLETE','build':'NOT_RUN','native':'NOT_RUN','client':'NOT_RUN','foundation_disposition':'NOT_RUN','stages':[]}
        self.save()
    def save(self): write_json(self.evidence/'receipt.json',self.receipt)
    def log_command(self,name,command,cwd,timeout,observe_nonzero=False):
        command=list(map(str,command)); row={'name':name,'command':command,'cwd':str(cwd),'exit':None,'state':'RUNNING'}
        self.receipt['stages'].append(row); self.save()
        print(f'Stage: {name} (limit {timeout}s)',flush=True)
        started=time.monotonic()
        try:
            path=self.evidence/(name+'.log')
            with path.open('wb') as out:
                proc=subprocess.Popen(host_command(command),cwd=cwd,env=self.env,stdout=out,stderr=subprocess.STDOUT, **process_group())
                live=LiveLog(path)
                try: code=wait_visible(proc,name,timeout,live)
                except BaseException:
                    if proc.poll() is None: terminate_tree(proc)
                    live.drain(final=True)
                    raise
            row['exit']=code; row['state']='EXITED'; row['elapsed_s']=round(time.monotonic()-started,3); self.save()
            print(f'Stage finished: {name}, exit {code}, {row["elapsed_s"]:.1f}s',flush=True)
            require(code==0 or observe_nonzero,f'{name} failed, exit {code}')
            return code
        except BaseException as e:
            row['state']='FAILED'; row['error']=str(e); row['elapsed_s']=round(time.monotonic()-started,3); self.save(); raise
    def preflight(self):
        print('Stage: preflight - source identities and JDK 25',flush=True)
        baseline=source_members()
        self.receipt['inputs']=baseline
        declared,identity=current_source.expected(ROOT)
        require(baseline=={p:h for p,h in declared.items() if p.startswith('src/main/')},'Current source revision changed during preflight')
        self.receipt['active_source_identity']=identity
        if self.mode=='test' and not hasattr(self,'scenario'): self.scenario,self.scenario_identity=load_scenario()
        if self.mode=='test' and self.scenario_identity['id']=='mobility-playtest':
            require(self.candidate_id=='mobility-response','Playtest requires its exact source candidate')
        if self.candidate_id is not None:
            require(self.mode=='test' and self.scenario_identity['id'] in CANDIDATE_SCENARIOS[self.candidate_id],
                    'Candidate requires explicit focused capacity Test')
            expected,self.source_overrides,identity=candidate_source_plan(self.candidate_id,baseline)
            self.receipt['inputs']=expected
            self.receipt['source_candidate']=identity
        self.receipt['build_inputs']={p:sha(ROOT/p) for p in BUILD_FILES}
        require(all(self.receipt['build_inputs'][p]==h for p,h in WRAPPER_SHA256.items()),'Stock Gradle wrapper identity mismatch')
        if self.mode=='test':
            if not hasattr(self,'scenario'): self.scenario,self.scenario_identity=load_scenario()
            require(sha(ROOT/SCENARIO_SELECTION)==self.scenario_identity['selection_sha256'] and
                    sha(ROOT/self.scenario_identity['module'])==self.scenario_identity['module_sha256'],
                    'Selected native scenario changed before preflight')
            self.receipt['selected_scenario']=self.scenario_identity
            self.receipt['observer_inputs']=observer_members(self.scenario)
            if self.scenario_identity['id']=='ordinary-mobility-gate': self.receipt['manual_inputs']=manual_members()
        elif self.mode=='manual':
            self.receipt['manual_inputs']=manual_members()
        self.receipt['jdk_candidates']=[]
        self.jdk=choose_jdk(self.env,self.receipt['jdk_candidates']); self.receipt['jdk']=str(self.jdk)
        self.env['JAVA_HOME']=str(self.jdk); self.env['PATH']=str(self.jdk/'bin')+os.pathsep+self.env.get('PATH','')
        tmp=directory(self.run/'tmp'); self.env['TEMP']=self.env['TMP']=self.env['TMPDIR']=str(tmp)
        self.save()
    def prepare_verification(self):
        if self.mode=='build':
            self.foundation_output=ROOT/'dist/test'/('active-foundation-'+self.run_id)
            exit_code=self.log_command('foundation',[sys.executable,'-B',ROOT/'scripts/run_active_foundation.py','--output',self.foundation_output],ROOT,1200,observe_nonzero=True)
            source_receipt=self.foundation_output/'receipt.json'
            shutil.copy2(source_receipt,self.evidence/'foundation-receipt.json')
            self.receipt['foundation_disposition']=foundation_disposition(read_json(source_receipt),exit_code,self.mode,os.name=='nt'); self.save()
            self.log_command('preserved-witnesses',[sys.executable,'-B',ROOT/'scripts/run_experiment.py','preserved-witnesses'],ROOT,600)
            self.log_command('frozen-transfer',[sys.executable,'-B',ROOT/'scripts/check_frozen_transfer.py'],ROOT,180)
            self.gate_classes=self.foundation_output/'test-classes'
        else:
            # This is a scoped native smoke, not a way to turn failed JVM tests green.
            disposition='NOT_RUN_SCOPED_NATIVE_ONLY' if self.mode=='test' else 'NOT_RUN_MANUAL_DEVELOPMENT'
            self.receipt['foundation_disposition']=disposition
            self.receipt['preservation_checks']=disposition
            self.save()
            print('Scoped development action: full Foundation regression and historical replay NOT RUN; explicit strict verification unchanged.',flush=True)
            gate='src/test/java/com/simblocktower/foundation/ArchitectureGate.java'
            mapped={r['path']:r['active_sha256'] for r in read_json(MAP/'activation-source-map.json')['members']}
            require(safe_local_file(ROOT/gate,ROOT/'src/test') and sha(ROOT/gate)==mapped[gate],'ArchitectureGate source identity mismatch')
            self.receipt['native_gate_source']={'path':gate,'sha256':mapped[gate]}; self.save()
            self.gate_classes=directory(self.run/'architecture-gate-classes')
            empty=directory(self.run/'architecture-empty-classpath')
            self.log_command('compile-native-architecture-gate',[exe(self.jdk,'javac'),'--release','21','-encoding','UTF-8','-proc:none','-classpath',empty,'-d',self.gate_classes,ROOT/gate],ROOT,60)
        print('Foundation disposition:',self.receipt['foundation_disposition'],flush=True)

    def materialize_source(self,path,dest):
        # Both ordinary JAR and diagnostic composition must consume the exact
        # same immutable source plan, never the old base for one side.
        expected=self.receipt['inputs'][path]
        src=ROOT/path
        require(safe_local_file(src,ROOT/'src/main'),'Unsafe staged source: '+path)
        if path in self.source_overrides:
            before=self.receipt['source_candidate']['changes'][path]['before_sha256']
            require(sha(src)==before,'Canonical source changed since candidate preflight: '+path)
            raw=self.source_overrides[path]
        else:
            raw=src.read_bytes()
        require(hashlib.sha256(raw).hexdigest()==expected,'Stage source differs from verified input: '+path)
        directory(dest.parent);require(not dest.exists() and not redirect(dest),'Stage source already exists')
        dest.write_bytes(raw)
        require(sha(dest)==expected,'Stage source write differs: '+path)

    def build(self):
        self.prepare_verification()
        self.stage=self.run/'project'; self.stage.mkdir()
        for path in self.receipt['inputs']:
            self.materialize_source(path,self.stage/path)
        for path in ('settings.gradle','build.gradle','gradle.properties'):
            shutil.copy2(ROOT/path,self.stage/path)
        # Reuse the same standard Gradle user home as the historical MDK recipe.
        # Only Gradle itself manages the shared cache. Never try to repair/delete it.
        self.gradle_home=standard_gradle_home(self.env)
        self.env['GRADLE_USER_HOME']=str(self.gradle_home)
        self.receipt['tool_cache']={'policy':CACHE_POLICY,
                                    'gradle_home':str(self.gradle_home),
                                    'legacy_dist_cache_unused':(ROOT/'dist/cache').is_dir(),
                                    'shared_cache_mutation_by_runner':False}
        self.gradle=stage_wrapper(self.stage,self.receipt['build_inputs'])
        self.save()
        print(f'Gradle Wrapper {GRADLE}; ordinary Gradle user home: {self.gradle_home}',flush=True)
        if self.receipt['tool_cache']['legacy_dist_cache_unused']:
            print('Legacy dist/cache is preserved, not used.',flush=True)
        common=('--no-daemon','--no-build-cache','--console=plain','--project-cache-dir','dist/main/project-cache','-Porg.gradle.java.installations.fromEnv=JAVA_HOME')
        self.log_command('gradle-version',[self.gradle,*common,'--version'],self.stage,90)
        require(f'Gradle {GRADLE}' in (self.evidence/'gradle-version.log').read_text(encoding='utf-8',errors='replace'),'Gradle version mismatch')
        self.log_command('gradle-build',[self.gradle,*common,'--stacktrace','jar','activationClasspath'],self.stage,1800)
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
            # Only actual dependency storage and the staged project's build outputs
            # are valid roots, including when a qualified user cache is selected.
            self.receipt['compile_artifacts'].append(classpath_artifact(
                name,{'gradle-cache':self.gradle_home/'caches','project-build':out}))
        self.save()
        self.log_command('compiled-dependencies',[exe(self.jdk,'java'),ROOT/'scripts/ActivationDependencies.java',self.jar,cp],self.stage,180)
        self.receipt['compiled_dependency_gate']=inspect_dependencies((self.evidence/'compiled-dependencies.log').read_text(encoding='utf-8',errors='replace'),self.receipt['jar']['classes'])
        # Run original layer DAG over actual native build's Foundation class subset, not prior JVM output.
        compiled=self.run/'native-foundation-classes'; compiled.mkdir()
        with zipfile.ZipFile(self.jar) as z:
            for n in z.namelist():
                if n.startswith('com/simblocktower/foundation/') and n.endswith('.class'):
                    p=compiled/n; p.parent.mkdir(parents=True,exist_ok=True); p.write_bytes(z.read(n))
        tests=self.gate_classes
        self.log_command('native-foundation-dag',[exe(self.jdk,'java'),'-cp',str(compiled)+os.pathsep+str(tests),'com.simblocktower.foundation.ArchitectureGate',self.stage/'src/main/java',compiled],self.stage,180)
        self.receipt['build']='PASS_COMPILE_AND_INSPECTION'; self.save()
        if self.mode in ('build','manual'):
            mods=directory(ROOT/'dist/main/mod'); dest=mods/self.jar.name
            require(not redirect(dest), 'Redirected product output')
            temp=mods/(self.jar.name+'.'+self.run_id+'.tmp')
            shutil.copy2(self.jar,temp); require(sha(temp)==self.receipt['jar']['sha256'],'Product export mismatch')
            temp.replace(dest)
            self.product_jar=dest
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

    def boot_client(self,index,expected_world=None,*,ordinary_gate=False,positive=False):
        control=self.client/'sbt-activation-control'
        require(not positive or (not ordinary_gate and self.scenario_identity['id']=='positive-mobility'),'Wrong positive boot scope')
        token=prepare_control(control,index,expected_world,positive=True) if positive else prepare_control(control,index,expected_world)
        if positive:
            with (control/'test-profile').open('x',encoding='utf-8') as f: f.write(token+'\n'+self.scenario.PROFILE+'\n')
        if ordinary_gate:
            with (control/'test-profile').open('x',encoding='utf-8') as f: f.write(token+'\nORDINARY_MOBILITY_GATE_V1\n')
        path=self.evidence/f'client-{index}-console.log'
        command=list(map(str,[self.client_gradle,'--no-daemon','--no-build-cache','--console=plain','--project-cache-dir',
                      'dist/test/project-cache','-Porg.gradle.java.installations.fromEnv=JAVA_HOME',
                      '--stacktrace','runClient']))
        row={'name':f'client-{index}','command':command,'cwd':str(self.client_project),
             'token':token,'expected_world':expected_world,'exit':None,'state':'RUNNING'}
        self.receipt['stages'].append(row); self.save()
        print('Stage:',row['name'],flush=True)
        if index==1:
            if ordinary_gate or positive: print('Automatic fresh Creative Superflat seed. No operator input required.',flush=True)
            else: print('Historical manual seed: create ONE new Creative Superflat world. Any name. Then leave the game focused; it will close automatically.',flush=True)
        else:
            print('Automatic restart of the same verified save. No operator input needed.',flush=True)
        monitor=self.scenario.CallMonitor(path,control,token,self.receipt['positive_mobility']['synthetic_seed']['player'],sys.modules[__name__],index) if positive and index>1 else None
        try:
            with path.open('wb') as out:
                proc=subprocess.Popen(host_command(command),cwd=self.client_project,env=self.env,
                                      stdout=out,stderr=subprocess.STDOUT, **process_group())
                try:
                    row.update(watch_client(proc,control,token,expected_world,log=LiveLog(path),probe=monitor,**({"run_wait":420} if positive else {})))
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
        finally:
            if monitor is not None:row['call_monitor']=monitor.report
            self.save()

    def stage_selected_client(self):
        require(self.receipt.get('build')=='PASS_COMPILE_AND_INSPECTION','Native run requires prior successful build')
        self.receipt['native']='STARTED'; self.receipt['client']='STARTED'; self.save()
        self.client=directory(self.run/'client')
        require(not list(self.client.iterdir()),'Client directory not empty')
        self.client_project=directory(self.run/'client-project')
        for name,digest in self.receipt['observer_inputs'].items():
            src=ROOT/name; dest=self.client_project/src.relative_to(ROOT/self.scenario.OBSERVER_ROOT)
            directory(dest.parent); shutil.copy2(src,dest)
            require(sha(dest)==digest,'Staged observer input changed')
        shutil.copy2(ROOT/'gradle.properties',self.client_project/'gradle.properties')
        self.client_gradle=stage_wrapper(self.client_project,self.receipt['build_inputs'])
        # A separate development project with only the test observer's sources. The product
        # is a single runtimeOnly file dependency: the already inspected exact JAR.
        installed=self.evidence/'candidate.jar'
        require(sha(installed)==self.receipt['jar']['sha256'],'Candidate jar mismatch')
        options=self.client_project/self.scenario.OPTIONS_FILE
        defaults=client_options(options.read_text(encoding='utf-8'))
        if self.scenario_identity['id'] in ('ordinary-mobility-gate','positive-mobility'): defaults=ordinary_gate_options(defaults)
        (self.client/'options.txt').write_text(defaults,encoding='utf-8')
        shutil.copy2(self.client/'options.txt',self.evidence/'client-options.txt')
        # No client preparation reuses a prior game directory or normal .minecraft options.
        self.log_command('observer-build',[self.client_gradle,'--no-daemon','--no-build-cache','--console=plain',
                         '--project-cache-dir','dist/test/project-cache',
                         '-Porg.gradle.java.installations.fromEnv=JAVA_HOME','--stacktrace','classes','downloadAssets'],
                         self.client_project,1800)
        return installed

    def smoke(self):
        require(sha(ROOT/self.scenario_identity['module'])==self.scenario_identity['module_sha256'],
                'Selected native scenario module changed before execution')
        return self.scenario.run(self,sys.modules[__name__])

    def stage_manual_project(self,project,game,jar,mode):
        """The identical product-only launcher for ordinary B and isolated V preparation.
        The V probe never launches it or accesses persistent Play storage."""
        require(mode in ('main','test'),'Unknown launcher preparation scope')
        require(self.receipt.get('build')=='PASS_COMPILE_AND_INSPECTION','Manual launcher requires inspected build')
        require(sha(jar)==self.receipt['jar']['sha256'],'Manual product JAR mismatch')
        directory(project); require(not any(project.iterdir()),'Manual launcher project not empty')
        for name,digest in self.receipt['manual_inputs'].items():
            src=ROOT/name; dest=project/src.relative_to(ROOT/MANUAL_ROOT)
            directory(dest.parent); shutil.copy2(src,dest)
            require(sha(dest)==digest,'Staged manual launcher input changed')
        shutil.copy2(ROOT/'gradle.properties',project/'gradle.properties')
        gradle=stage_wrapper(project,self.receipt['build_inputs'])
        installed=directory(project/'product')/'simblocktower.jar'
        shutil.copy2(jar,installed)
        require(sha(installed)==self.receipt['jar']['sha256'],'Staged manual product JAR mismatch')
        common=('--no-daemon','--no-build-cache','--console=plain','--project-cache-dir',
                'dist/'+mode+'/project-cache','-Porg.gradle.java.installations.fromEnv=JAVA_HOME','--stacktrace',
                '-PsbtPlayDirectory='+str(game))
        return installed,gradle,common

    def prepare_ordinary_launcher_gate(self,jar):
        require(self.mode=='test' and self.scenario_identity['id']=='ordinary-mobility-gate','Wrong ordinary launcher gate scope')
        game=directory(self.run/'play-launcher-probe/client');project=self.run/'play-launcher-probe/project'
        installed,gradle,common=self.stage_manual_project(project,game,jar,'test')
        self.log_command('ordinary-play-launcher-prepare-only',[gradle,*common,'prepareClientRun'],project,1800)
        require(sha(installed)==sha(jar)==self.receipt['jar']['sha256'],'Launcher probe JAR changed')
        saves=game/'saves';control=game/'sbt-activation-control'
        require(not redirect(saves) and (not saves.exists() or saves.is_dir() and not any(saves.iterdir())) and not control.exists() and not redirect(control),'Preparation unexpectedly created gameplay/test state')
        self.receipt['ordinary_gate']['play_launcher_preparation']='PASS_SCOPED_CONFIG_PREPARE_ONLY'
        self.save()

    def manual(self):
        require(self.receipt.get('build')=='PASS_COMPILE_AND_INSPECTION','Manual run requires inspected build')
        require(sha(self.product_jar)==self.receipt['jar']['sha256'],'Manual product JAR mismatch')
        self.client=ordinary_play_client()
        self.receipt['manual_save_directory']=str(self.client)
        self.client_project=self.run/'client-project'
        installed,self.client_gradle,common=self.stage_manual_project(self.client_project,self.client,self.product_jar,'main')
        self.receipt['manual_jar']={'path':str(installed.relative_to(ROOT)), 'sha256':sha(installed)}
        options=self.client_project/'CLIENT-OPTIONS.defaults.txt'
        if not (self.client/'options.txt').exists():
            with (self.client/'options.txt').open('x',encoding='utf-8') as f: f.write(client_options(options.read_text(encoding='utf-8')))
        self.log_command('manual-client-prepare',[self.client_gradle,*common,'prepareClientRun'],self.client_project,1800)
        previous_crashes=prepare_play_logs(self.client,self.run_id)
        self.receipt['client']='MANUAL_STARTED'; self.save()
        print('Manual production client: play freely and close Minecraft normally when done. No automatic exit or restart. Save storage: '+str(self.client),flush=True)
        path=self.evidence/'manual-client-console.log'
        command=list(map(str,[self.client_gradle,*common,'runClient']))
        row={'name':'manual-client','command':command,'cwd':str(self.client_project),'exit':None,'state':'RUNNING'}
        self.receipt['stages'].append(row); self.save()
        try:
            with path.open('wb') as out:
                proc=subprocess.Popen(host_command(command),cwd=self.client_project,env=self.env,
                                      stdout=out,stderr=subprocess.STDOUT, **process_group())
                try:
                    row.update(watch_manual(proc,self.client/'logs/latest.log',installed,LiveLog(path)))
                    row['exit']=proc.returncode; row['state']='EXITED'
                except BaseException:
                    row['exit']=proc.poll()
                    if proc.poll() is None: terminate_tree(proc)
                    raise
            require(sha(installed)==self.receipt['jar']['sha256'] and
                    sha(self.product_jar)==self.receipt['jar']['sha256'],'Manual candidate changed during play')
            require(not new_play_crashes(self.client,previous_crashes),'New crash report during ordinary Play')
            log=self.client/'logs/latest.log'
            require(safe_local_file(log,self.client),'Ordinary Play loader log missing or unsafe after exit')
            # Initial loader provenance was already observed by watch_manual. Do not
            # require startup lines to survive ordinary log rotation in a long play session.
            with log.open(encoding='utf-8',errors='replace') as lines:
                require(not any(re.search(r'SBT_ACTIVATION (?:bind_failed|post_failed|stop_failed)',line) for line in lines),'Ordinary runtime explicitly reported failure')
            self.receipt['client']='MANUAL_CLOSED_NORMALLY'
            self.receipt['native']='MANUAL_OBSERVATION_ONLY'
        except BaseException as exc:
            row['state']='FAILED'; row['error']=str(exc)
            self.receipt['client']='FAILED_OR_INCOMPLETE'
            raise
        finally:
            # Successful Play has only ordinary local logs/save. Failure collection is explicit.
            if self.receipt.get('client')!='MANUAL_CLOSED_NORMALLY':
                for name in ('latest.log','debug.log'):
                    src=self.client/'logs'/name
                    if safe_local_file(src,self.client): shutil.copy2(src,self.evidence/('manual-'+name))
                for name in new_play_crashes(self.client,previous_crashes):
                    shutil.copy2(self.client/'crash-reports'/name,self.evidence/('manual-crash-'+name))
            self.save()

    def export(self):
        # Copy regression receipt if the reached Foundation step failed partway through.
        if any(s['name']=='foundation' for s in self.receipt['stages']):
            p=self.foundation_output/'receipt.json'
            if p.is_file() and not (self.evidence/'foundation-receipt.json').exists(): shutil.copy2(p,self.evidence/'foundation-receipt.json')
        self.save()
        output=self.run/f'SBT-ACTIVATION-RESULT-{self.run_id}.zip'
        pending=output.with_suffix('.zip.partial')
        require(not output.exists() and not pending.exists() and not redirect(output) and not redirect(pending),
                'Unsafe per-run evidence destination')
        try:
            with zipfile.ZipFile(pending,'x',zipfile.ZIP_DEFLATED) as z:
                for p in sorted(self.evidence.rglob('*')):
                    if p.is_file(): z.write(p,p.relative_to(self.evidence).as_posix())
            with zipfile.ZipFile(pending) as z:
                require(z.testzip() is None and 'receipt.json' in z.namelist(),'Evidence ZIP verification failed')
            pending.replace(output)
        except BaseException:
            pending.unlink(missing_ok=True)
            raise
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
        elif self.mode=='manual':
            latest=ROOT/'dist/main/SBT-MANUAL-LATEST.zip'
            temp=latest.with_name('SBT-MANUAL-LATEST-'+self.run_id+'.tmp')
            try:
                require(not redirect(latest) and not temp.exists() and not redirect(temp),'Unsafe manual result destination')
                shutil.copy2(output,temp); require(sha(temp)==sha(output),'Manual evidence copy mismatch')
                temp.replace(latest)
                print('\nRETURN THIS FILE (also on failure):\n'+str(latest),flush=True)
            except Exception as exc:
                print('Latest manual copy failed; original verified result remains: '+str(exc),flush=True)
                print('\nRETURN THIS FILE (also on failure):\n'+str(output),flush=True)
        else:
            print('\nRETURN THIS FILE (also on failure):\n'+str(output),flush=True)
        return output


def manual_observation(text,installed):
    """Observe loader provenance and actual window creation; not a gameplay oracle."""
    if 'SBT_ACTIVATION mod_loaded' not in text or 'Created window using SDL video driver:' not in text:
        return None
    lists=re.findall(r'Mod List:\s*Name Version \(Mod Id\)\s*\n((?:[ \t]+[^\r\n]+\r?\n)+)',text)
    require(len(lists)==1,'Expected one actual loader mod list')
    mods=re.findall(r'\(([a-z][a-z0-9_]+)\)\s*$',lists[0],re.M)
    require(len(mods)==len(set(mods)) and set(mods)=={'minecraft','neoforge','simblocktower'},
            'Unexpected manual-client mods: '+str(mods))
    matches=re.findall(r'^\s*- simblocktower \(jar\(([^\r\n]+)\)\)\s*$',text,re.M)
    require(len(matches)==1,'Expected one loaded product JAR')
    normalize=lambda p: os.path.normcase(str(p).replace('\\','/'))
    require(normalize(matches[0])==normalize(installed),'Manual client loaded a different product JAR')
    require(text.count('SBT_ACTIVATION mod_loaded')==1,'Duplicate product mod load')
    return {'mods':sorted(mods),'loaded_jar':matches[0],'window_created':True}


def watch_manual(proc,game_log,installed,log,startup=600,poll=.25,heartbeat=10):
    started=time.monotonic(); deadline=started+startup; next_beat=started+heartbeat
    ready=None; ready_time=None
    while True:
        log.drain()
        code=proc.poll(); now=time.monotonic()
        if ready is None and game_log.is_file() and not redirect(game_log):
            ready=manual_observation(game_log.read_text(encoding='utf-8',errors='replace'),installed)
            if ready is not None:
                ready_time=now-started
                print('Product-only Minecraft window observed; manual play has no time limit.',flush=True)
        if code is not None:
            log.drain(final=True)
            require(code==0,f'Manual Client/Gradle nonzero exit: {code}')
            require(ready is not None,'Client exited before qualified product window')
            require(manual_observation(game_log.read_text(encoding='utf-8',errors='replace'),installed)==ready,
                    'Manual client startup identity changed')
            return {'startup_observation':ready,'startup_s':round(ready_time,3),
                    'elapsed_s':round(now-started,3),'manual_gameplay_verified':False}
        if ready is None:
            if now>=deadline: raise subprocess.TimeoutExpired('manual-client startup',startup)
            if now>=next_beat:
                print(f'[manual-client startup] {now-started:.0f}s / {startup}s limit',flush=True)
                next_beat=now+heartbeat
        time.sleep(poll)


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


def execute_fresh(mode,preflight_only=False,scenario_id=None,candidate_id=None):
    # Hold the lock through cleanup, build/client execution and evidence export.
    with run_lock():
        selected=load_scenario(scenario_id) if mode=='test' else None
        require(mode=='test' or scenario_id is None,'Scenario selection only valid for Test')
        if selected and selected[1].get('id')=='mobility-playtest':
            require(scenario_id=='mobility-playtest' and candidate_id=='mobility-response','Playtest requires its exact explicit source candidate')
        if candidate_id is not None:
            require(mode=='test' and scenario_id in CANDIDATE_SCENARIOS[candidate_id] and selected is not None,
                    'Candidate requires its exact explicit focused Test')

            # Reject bad selection and recipe before removing old output.
            candidate_source_plan(candidate_id,source_members())
        if selected and selected[1].get('id')=='loaded-board-recovery' and candidate_id is None:
            _,identity=current_source.verify_production(ROOT)
            require(current_source.exact_recovery_revision(identity),'Recovery profile requires exact qualified current revision')
        clean_output()
        e=Execution(mode); status=1
        e.candidate_id=candidate_id
        if selected:
            e.scenario,e.scenario_identity=selected
            if e.scenario_identity['id']=='ordinary-mobility-gate':
                e.receipt['ordinary_gate']=e.scenario.initial_gate_receipt()
            elif e.scenario_identity['id']=='positive-mobility':
                e.receipt['positive_mobility']=e.scenario.initial_receipt()
            print('Selected native scenario:',e.scenario_identity['id'],flush=True)
        print(f'Run {e.run_id}: {mode}; disposable output {e.run}',flush=True)
        try:
            e.preflight()
            if preflight_only: e.receipt['state']='PREFLIGHT_ONLY'; status=0
            else:
                e.build()
                if mode=='test':
                    outcome=e.smoke()
                    require(outcome==e.scenario.PASS_STATE,'Selected scenario did not provide its declared pass outcome')
                    e.receipt['state']=outcome
                elif mode=='manual':
                    e.manual()
                    e.receipt['state']='MANUAL_CLIENT_CLOSED_FOUNDATION_NOT_RUN'
                else: e.receipt['state']='BUILD_ONLY_NATIVE_NOT_RUN'
                status=0
                if mode=='test': print('Selected native scenario outcome:',e.receipt['state'],'; full Foundation NOT RUN.',flush=True)
        except BaseException as exc:
            e.receipt['state']='BLOCKED_OR_FAILED'; e.receipt['error']=f'{type(exc).__name__}: {exc}'
            if e.receipt['native']=='STARTED': e.receipt['native']='FAILED_OR_INCOMPLETE'
            if e.receipt['client']=='STARTED': e.receipt['client']='FAILED_OR_INCOMPLETE'
            print(e.receipt['error'],flush=True)
        finally:
            try:
                if mode=='manual' and e.receipt.get('state')=='MANUAL_CLIENT_CLOSED_FOUNDATION_NOT_RUN':
                    e.save()
                    print('Ordinary Play closed normally; save retained, no evidence archive.',flush=True)
                else: e.export()
            except BaseException as exc:
                status=1
                print(f'New evidence ZIP export failed: {type(exc).__name__}: {exc}',flush=True)
                print('Raw diagnostics from this run: '+str(e.evidence),flush=True)
        return status


def main():
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument('--mode',choices=('build','test','manual'),default='build',help='Strict verification, selected native Test, or ordinary manual client')
    p.add_argument('--scenario',help='Override configured native scenario for this Test only')
    p.add_argument('--candidate',choices=tuple(CANDIDATE_RECIPES),help='Explicit disposable source delta (matching focused Test only)')
    p.add_argument('--preflight-only',action='store_true',help='Diagnostic local toolchain/input check; never build or download')
    p.add_argument('--expect-runner',help='Reject mismatched VS Code task/runner versions before cleanup')
    a=p.parse_args()
    print(f'SBT runner: {RUNNER_FORMAT} | SHA-256 {sha(Path(__file__))}',flush=True)
    if a.expect_runner and a.expect_runner!=RUNNER_FORMAT:
        print(f'Runner identity mismatch: task expects {a.expect_runner}; no output removed.',flush=True)
        return 1
    require(__debug__,'Optimized Python forbidden for verification')
    try: return execute_fresh(a.mode,a.preflight_only,a.scenario,a.candidate)
    except (OSError,RuntimeError,KeyboardInterrupt) as exc:
        print(f'No fresh execution could be initialized: {type(exc).__name__}: {exc}',flush=True)
        print('Do not return a previous result ZIP; this attempt produced no qualified fresh result.',flush=True)
        return 1

if __name__=='__main__': raise SystemExit(main())
