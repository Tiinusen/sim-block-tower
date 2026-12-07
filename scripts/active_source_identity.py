"""Reviewed current source identity; independent of immutable migration witnesses.

The declared chain is an expected byte identity, never an acceptance oracle.
Only explicit revision recipes rooted in the original activation maps can move
production expectations. Canonical recipes declare exact additions separately
from replacements; the immutable base maps and historical recipes stay intact.
Actual bytes must be checked by the consuming runner.
"""
from pathlib import Path, PurePosixPath
import hashlib, json, os, re

LEDGER = 'scripts/active-source-revisions.json'
BASE = 'experiments/preserved/foundation-regression/'
BASE_HASHES = {'activation-source-map.json':'df9b69daee41cbd83a66d188d5f897a463cb045ec16b3506b232e10b9fde3260',
               'activation-composition-map.json':'b235f61d350141a98c5251d0c29fbf6d2caea595d240af7eb675dd3a41664c75'}
RECOVERY_RECIPE = 'experiments/capacity-and-shared-support/diagnostics/loaded-board-recovery/return-candidate.json'
CANONICAL_RECIPE_PREFIX = 'scripts/source-revisions/'
CANONICAL_FORMAT = 'sbt-canonical-source-revision-v1'
RECOVERY_SHA = 'adc744f29d38c340d0d6be9053de261e49cdfafe697f8b1b2a5c08d0adf9b004'


def require(ok, msg):
    if not ok: raise RuntimeError(msg)


def digest(raw): return hashlib.sha256(raw).hexdigest()


def read_local(root, name):
    p=PurePosixPath(name)
    require(not p.is_absolute() and p.parts and '..' not in p.parts and '\\' not in name and ':' not in name,'Unsafe identity path: '+name)
    target=root.joinpath(*p.parts)
    for child in (target,*target.parents):
        if child==root: break
        require(not child.is_symlink() and not (os.name=='nt' and child.exists() and getattr(child.lstat(),'st_file_attributes',0)&0x400),'Redirected identity path: '+name)
    require(target.is_file() and target.resolve().is_relative_to(root.resolve()),'Missing identity file: '+name)
    return target.read_bytes()


def hash_ok(value): return isinstance(value,str) and re.fullmatch('[0-9a-f]{64}',value) is not None


def unique_json(raw):
    def pairs(items):
        result={}
        for k,v in items:
            require(k not in result,'Duplicate identity JSON key: '+k)
            result[k]=v
        return result
    return json.loads(raw,object_pairs_hook=pairs)


def base_members(root):
    """Immutable activation membership, never extended by current revisions."""
    root=Path(root).absolute()
    base={}
    for name,h in BASE_HASHES.items():
        raw=read_local(root,BASE+name); require(digest(raw)==h,'Immutable activation map identity mismatch: '+name);base[name]=unique_json(raw)
    rows=base['activation-source-map.json']['members']; additions=base['activation-composition-map.json']['additions']
    result={r['path']:r['active_sha256'] for r in rows}
    require(len(result)==len(rows) and sum(k.startswith('src/main/') for k in result)==119 and sum(k.startswith('src/test/') for k in result)==56,'Unexpected activation map membership')
    require({r['path'] for r in additions}=={'src/main/java/com/simblocktower/neoforge/SimBlockTower.java','src/main/resources/META-INF/neoforge.mods.toml'},'Composition addition boundary')
    for r in additions:
        require(r['path'] not in result,'Duplicate composition source');result[r['path']]=r['sha256']
    require(all(hash_ok(h) for h in result.values()),'Invalid base source digest')
    return result


def production_map_digest(members):
    """Stable identity of every production path and byte digest, excluding tests."""
    production={p:h for p,h in members.items() if p.startswith('src/main/')}
    return digest(json.dumps(production,sort_keys=True,separators=(',',':'),ensure_ascii=True).encode('ascii'))


def canonical_path(path):
    """Narrow currently supported native build surface, not arbitrary archive entries.

    New resources are restricted to product assets/data. Changes to existing
    root resources require an explicit future review of their loader contracts.
    No removals or test-source edits in this production identity mechanism.
    """
    java=r'src/main/java/com/simblocktower/(?:foundation|neoforge)/(?:[A-Za-z_][A-Za-z0-9_]*/)*[A-Za-z_][A-Za-z0-9_]*\.java'
    resource=r'src/main/resources/(?:assets|data)/simblocktower/(?:[a-z0-9_-]+/)*[a-z0-9_-]+\.(?:json|png|ogg|mcmeta|nbt|snbt|txt)'
    if not isinstance(path,str) or not (re.fullmatch(java,path) or re.fullmatch(resource,path)): return False
    return not any(re.fullmatch(r'(?i:con|prn|aux|nul|com[1-9]|lpt[1-9])',part.split('.',1)[0]) for part in path.split('/'))


def apply_canonical(result, spec):
    require(isinstance(spec,dict) and set(spec)=={'format','predecessor_production_sha256','changes','additions'} and spec['format']==CANONICAL_FORMAT,'Unexpected canonical source revision format')
    require(spec['predecessor_production_sha256']==production_map_digest(result),'Canonical predecessor production map differs')
    changes,additions=spec['changes'],spec['additions']
    require(isinstance(changes,dict) and isinstance(additions,dict) and (changes or additions),'Empty or invalid canonical source revision')
    require(not set(changes)&set(additions),'Overlapping canonical change/addition')
    occupied={p.casefold() for p in result}
    spellings={str(parent).casefold():str(parent) for p in result for parent in PurePosixPath(p).parents}
    for path,c in changes.items():
        require(canonical_path(path) and path in result,'Canonical change outside supported existing production: '+path)
        require(isinstance(c,dict) and set(c)=={'before_sha256','after_sha256'} and c['before_sha256']==result[path] and hash_ok(c['after_sha256']) and c['after_sha256']!=result[path],'Canonical revision predecessor/result mismatch: '+path)
        result[path]=c['after_sha256']
    for path,h in additions.items():
        require(canonical_path(path) and path.casefold() not in occupied and hash_ok(h),'Invalid canonical production addition: '+path)
        # Windows and archive paths must not acquire file/directory conflicts.
        folded=path.casefold()
        require(not any(folded.startswith(p+'/') or p.startswith(folded+'/') for p in occupied),'Canonical production path collision: '+path)
        for parent in PurePosixPath(path).parents:
            name=str(parent); key=name.casefold()
            require(spellings.get(key,name)==name,'Canonical production directory spelling conflict: '+path)
            spellings[key]=name
        occupied.add(folded);result[path]=h


def expected(root):
    root=Path(root).absolute()
    ledger_bytes=read_local(root,LEDGER); ledger=unique_json(ledger_bytes)
    require(set(ledger)=={'format','base','revisions'} and ledger['format']=='sbt-active-source-revisions-v1' and ledger['base']==BASE_HASHES,'Unexpected active source revision root')
    result=base_members(root)
    revisions=[];ids=set()
    require(isinstance(ledger['revisions'],list) and ledger['revisions'],'Missing reviewed active revisions')
    for row in ledger['revisions']:
        require(set(row)=={'id','recipe','sha256','evidence'} and isinstance(row['id'],str) and row['id'] not in ids and row['id'],'Duplicate or invalid revision identity')
        recipe=row['recipe']
        require(isinstance(recipe,str) and hash_ok(row['sha256']),'Invalid revision recipe identity')
        canonical=re.fullmatch(re.escape(CANONICAL_RECIPE_PREFIX)+r'[a-z0-9][a-z0-9-]*\.json',recipe) is not None
        legacy=not revisions and recipe==RECOVERY_RECIPE and row['id']=='loaded-board-recovery' and row['sha256']==RECOVERY_SHA
        require((canonical and revisions) or legacy,'Invalid revision recipe identity: expected exact recovery then canonical revisions')
        raw=read_local(root,recipe);require(digest(raw)==row['sha256'],'Active revision recipe identity mismatch: '+row['id'])
        spec=unique_json(raw)
        if canonical:
            reference=row['evidence']
            require(isinstance(reference,str) and re.fullmatch(r'\.topics/(?:[A-Za-z0-9_.-]+/)*[A-Za-z0-9_.-]+\.trace\.md',reference) and '..' not in PurePosixPath(reference).parts and '.' not in reference.split('/'),'Missing or unsafe canonical revision evidence reference')
            # The reference is declarative; actual semantic review belongs to Forge/Tiinex.
            apply_canonical(result,spec)
        else:
            require(set(spec)=={'scope','changes'},'Unexpected legacy recipe format')
            changes=spec['changes'];require(isinstance(changes,dict) and changes,'Empty active source revision')
            for path,c in changes.items():
                require(path.startswith('src/main/java/') and path.endswith('.java') and path in result,'Revision outside active production Java membership: '+path)
                require(c['before_sha256']==result[path] and hash_ok(c['after_sha256']) and c['after_sha256']!=result[path],'Active revision predecessor/result mismatch: '+path)
                result[path]=c['after_sha256']
        ids.add(row['id']); revisions.append(dict(row))
    return result,{'ledger':LEDGER,'ledger_sha256':digest(ledger_bytes),'revisions':revisions}


def verify_production(root):
    root=Path(root).absolute();members,identity=expected(root)
    production={k:h for k,h in members.items() if k.startswith('src/main/')}
    source=root/'src/main'
    for parent in (root,root/'src',source):
        require(parent.is_dir() and not parent.is_symlink() and not (os.name=='nt' and getattr(parent.lstat(),'st_file_attributes',0)&0x400),'Redirected or missing production root')
    actual=set()
    for p in source.rglob('*'):
        require(not p.is_symlink() and not (os.name=='nt' and getattr(p.lstat(),'st_file_attributes',0)&0x400),'Redirected production member: '+str(p))
        require(p.is_file() or p.is_dir(),'Unsupported production member: '+str(p))
        if p.is_file(): actual.add(p.relative_to(root).as_posix())
    require(actual==set(production),'Production membership mismatch: '+str(sorted(actual^set(production))))
    for name,h in production.items():require(digest(read_local(root,name))==h,'Production source hash mismatch: '+name)
    return production,identity


def exact_recovery_revision(identity):
    """The present two-start profile is qualified against one exact landed revision."""
    revisions=identity.get('revisions',[])
    return len(revisions)==1 and revisions[0]['id']=='loaded-board-recovery' and revisions[0]['recipe']==RECOVERY_RECIPE and revisions[0]['sha256']==RECOVERY_SHA
