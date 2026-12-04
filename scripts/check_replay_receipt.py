"""Check recorded execution applicability, not an execution or a Tiinex validator."""
from pathlib import Path
import argparse, hashlib, json, re, sys
if not __debug__:
    raise SystemExit('Refusing optimized Python: verification requires assertions')
ROOT=Path(__file__).resolve().parents[1]
LEGACY='experiments/preserved/adapter-model-fixtures/negative-controls/observations.json'
REQUIRED={
    'sbt-migration-local-replays-v1': ['experiments/preserved/frozen-baseline/source-manifest.json', 'experiments/preserved/adapter-model-fixtures/source-pool.json', 'experiments/preserved/adapter-model-fixtures/zk-java-inputs.json', 'experiments/preserved/adapter-model-fixtures/negative-controls/source-manifest.json', 'experiments/preserved/adapter-model-fixtures/negative-controls/zi-source-manifest.json', 'experiments/preserved/adapter-model-fixtures/negative-controls/recipe-manifest.json', 'experiments/capacity-and-shared-support/checks/zj-independent/tested-source-manifest.json', 'experiments/capacity-and-shared-support/checks/zj-independent/replay-manifest.json', 'experiments/preserved/chunk-boundary-audit/checks/k3r10d-independent/tested-source-manifest.json', 'experiments/preserved/chunk-boundary-audit/checks/k3r10d-independent/replay-manifest.json', 'experiments/preserved/adapter-model-fixtures/negative-controls/run_controls.py', 'experiments/capacity-and-shared-support/checks/zj-independent/replay.py', 'experiments/preserved/chunk-boundary-audit/checks/k3r10d-independent/replay.py', 'experiments/preserved/frozen-baseline/replay_support.py'],
    'sbt-zj-terminal-replay-v1': ['experiments/capacity-and-shared-support/checks/zj-independent/replay.py', 'experiments/capacity-and-shared-support/checks/zj-independent/tested-source-manifest.json', 'experiments/capacity-and-shared-support/checks/zj-independent/replay-manifest.json', 'experiments/preserved/frozen-baseline/restore.py', 'experiments/preserved/frozen-baseline/replay_support.py', 'scripts/run_experiment.py', 'Makefile']
}
def path_for(rel):
    p=(ROOT/rel).resolve()
    if Path(rel).is_absolute() or '..' in Path(rel).parts or chr(92) in rel or not p.is_relative_to(ROOT):
        raise ValueError(f'unsafe input path: {rel}')
    return p

def manifest_closure():
    """Yield the identities already bound by the exact ZJ manifests."""
    prefix='experiments/capacity-and-shared-support/checks/zj-independent/'
    def load(rel):return json.loads(path_for(rel).read_text(encoding='utf-8'))
    for row in load(prefix+'tested-source-manifest.json')['records']:
        if 'path' in row:
            yield row['path'],row['sha256']
        else:
            import base64
            b=base64.b64decode(row['data'],validate=True)
            if hashlib.sha256(b).hexdigest()!=row['sha256'] or len(b)!=row['bytes']:
                raise ValueError('embedded source identity mismatch: '+row['member'])
    m=load(prefix+'replay-manifest.json')
    for row in [*m['raw'],*m['oracles'],m['decoder']]:
        yield row['path'],row['sha256']
    raw=next(row for row in m['raw'] if row['member']=='SHA256-SOURCE.txt')
    manifest=(Path(raw['path']).parent/'saved-witness/saved-witness-manifest.json').as_posix()
    yield manifest,m['saved_witness_manifest_sha256']
    for row in load(manifest):
        yield row['path'],row['sha256']

def applicability(path):
    try:
        data=json.loads(path.read_text(encoding='utf-8'))
        required=set(REQUIRED[data['format']])
        hashes=data['input_hashes']
        if not isinstance(hashes,dict):
            raise ValueError('input hashes must be an object')
        if not required.issubset(hashes):
            raise ValueError(f"required input hashes missing: {sorted(required-set(hashes))}")
        if not isinstance(data.get('tools'),dict) or not data['tools']:
            raise ValueError('missing runtime identity')
        if not isinstance(data.get('runs'),dict) or not data['runs']:
            raise ValueError('missing execution scope')
        if data['format']=='sbt-zj-terminal-replay-v1':
            run=data['runs'].get('zj-independent')
            if not isinstance(run,dict) or run.get('exit')!=0 or not run.get('command'):
                raise ValueError('missing successful scoped execution receipt')
        mismatches=[]
        def compare(pairs):
            for rel,want in sorted(pairs):
                p=path_for(rel)
                if not re.fullmatch('[0-9a-f]{64}',want):
                    raise ValueError(f'invalid input identity: {rel}')
                if not p.is_file():
                    mismatches.append(f'MISSING {rel}')
                elif hashlib.sha256(p.read_bytes()).hexdigest()!=want:
                    mismatches.append(f'CHANGED {rel}')
        compare(hashes.items())
        # Only trust the member identities inside manifests after their
        # exact recorded parent identities match. Never treat a changed
        # internally consistent manifest as applicable to the old receipt.
        if not mismatches and data['format']=='sbt-zj-terminal-replay-v1':
            compare(manifest_closure())
        if mismatches:
            print('RECEIPT_HISTORICAL_ONLY '+str(path.name))
            for message in mismatches:print(message)
            return 2
        print('RECEIPT_RECORDED_INPUTS_MATCH '+str(path.name))
        if data['format']=='sbt-migration-local-replays-v1':
            print('Legacy receipt binds only its recorded inputs; execution closure is partial.')
        print('Not a new execution, runtime equivalence, or native acceptance. Reduced log hashes identify unavailable complete logs, not independently verified complete logs.')
        return 0
    except (OSError,ValueError,TypeError,KeyError) as e:
        print(f'RECEIPT_INAPPLICABLE {path.name}: {e}',file=sys.stderr)
        return 1
if __name__=='__main__':
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument('--receipt',type=Path,default=ROOT/LEGACY)
    a=p.parse_args()
    raise SystemExit(applicability(a.receipt))
