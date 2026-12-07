"""Reviewed current source identity; independent of immutable migration witnesses.

The declared chain is an expected byte identity, never an acceptance oracle.
Only explicit revision recipes rooted in the original activation maps can move
production expectations. Actual bytes must be checked by the consuming runner.
"""
from pathlib import Path, PurePosixPath
import hashlib, json, os, re

LEDGER = 'scripts/active-source-revisions.json'
BASE = 'experiments/preserved/foundation-regression/'
BASE_HASHES = {'activation-source-map.json':'df9b69daee41cbd83a66d188d5f897a463cb045ec16b3506b232e10b9fde3260',
               'activation-composition-map.json':'b235f61d350141a98c5251d0c29fbf6d2caea595d240af7eb675dd3a41664c75'}
RECOVERY_RECIPE = 'experiments/capacity-and-shared-support/diagnostics/loaded-board-recovery/return-candidate.json'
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


def expected(root):
    root=Path(root).absolute()
    ledger_bytes=read_local(root,LEDGER); ledger=json.loads(ledger_bytes)
    require(set(ledger)=={'format','base','revisions'} and ledger['format']=='sbt-active-source-revisions-v1' and ledger['base']==BASE_HASHES,'Unexpected active source revision root')
    base={}
    for name,h in BASE_HASHES.items():
        raw=read_local(root,BASE+name); require(digest(raw)==h,'Immutable activation map identity mismatch: '+name);base[name]=json.loads(raw)
    rows=base['activation-source-map.json']['members']; additions=base['activation-composition-map.json']['additions']
    result={r['path']:r['active_sha256'] for r in rows}
    require(len(result)==len(rows) and sum(k.startswith('src/main/') for k in result)==119 and sum(k.startswith('src/test/') for k in result)==56,'Unexpected activation map membership')
    require({r['path'] for r in additions}=={'src/main/java/com/simblocktower/neoforge/SimBlockTower.java','src/main/resources/META-INF/neoforge.mods.toml'},'Composition addition boundary')
    for r in additions:
        require(r['path'] not in result,'Duplicate composition source');result[r['path']]=r['sha256']
    require(all(hash_ok(h) for h in result.values()),'Invalid base source digest')
    revisions=[];ids=set()
    require(isinstance(ledger['revisions'],list) and ledger['revisions'],'Missing reviewed active revisions')
    for row in ledger['revisions']:
        require(set(row)=={'id','recipe','sha256','evidence'} and isinstance(row['id'],str) and row['id'] not in ids and row['id'],'Duplicate or invalid revision identity')
        require(row['recipe'].startswith('experiments/') and hash_ok(row['sha256']),'Invalid revision recipe identity')
        raw=read_local(root,row['recipe']);require(digest(raw)==row['sha256'],'Active revision recipe identity mismatch: '+row['id'])
        changes=json.loads(raw)['changes'];require(isinstance(changes,dict) and changes,'Empty active source revision')
        for path,c in changes.items():
            require(path.startswith('src/main/java/') and path.endswith('.java') and path in result,'Revision outside active production Java membership: '+path)
            require(c['before_sha256']==result[path] and hash_ok(c['after_sha256']) and c['after_sha256']!=result[path],'Active revision predecessor/result mismatch: '+path)
            result[path]=c['after_sha256']
        ids.add(row['id']); revisions.append(dict(row))
    return result,{'ledger':LEDGER,'ledger_sha256':digest(ledger_bytes),'revisions':revisions}


def verify_production(root):
    root=Path(root).absolute();members,identity=expected(root)
    production={k:h for k,h in members.items() if k.startswith('src/main/')}
    actual={p.relative_to(root).as_posix() for p in (root/'src/main').rglob('*') if p.is_file()}
    require(actual==set(production),'Production membership mismatch: '+str(sorted(actual^set(production))))
    for name,h in production.items():require(digest(read_local(root,name))==h,'Production source hash mismatch: '+name)
    return production,identity


def exact_recovery_revision(identity):
    """The present two-start profile is qualified against one exact landed revision."""
    revisions=identity.get('revisions',[])
    return len(revisions)==1 and revisions[0]['id']=='loaded-board-recovery' and revisions[0]['recipe']==RECOVERY_RECIPE and revisions[0]['sha256']==RECOVERY_SHA
