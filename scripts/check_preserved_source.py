"""Read-only check of selected historic source recipes; not a native build."""

if not __debug__:
    raise SystemExit('Refusing optimized Python: verification requires assertions')
from pathlib import Path
import hashlib
import json
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parents[1]
def sha(data): return hashlib.sha256(data).hexdigest()

def main():
    manifests = [
        ROOT/'experiments/preserved/native-launcher-recipes/source-manifest.json',
        ROOT/'experiments/world-npc-contracts/checks/transport-history/v53-comparison/source-manifest.json',
        *sorted((ROOT/'experiments').rglob('historical-local-models/source-manifest.json')),
    ]
    n = patches = 0
    sources = set()
    for manifest in manifests:
        for record in json.loads(manifest.read_text()):
            path = (ROOT/record['path']).resolve()
            assert path.is_relative_to(ROOT) and sha(path.read_bytes())==record['sha256'], path
            expected = record.get('source_sha256',record['sha256'])
            if record.get('representation')=='verified git patch':
                base = (ROOT/record['base_path']).resolve()
                assert base.is_relative_to(ROOT) and sha(base.read_bytes())==record['base_sha256']
                with tempfile.TemporaryDirectory() as td:
                    target = Path(td)/Path(record['member']).name
                    target.write_bytes(base.read_bytes())
                    subprocess.run(['git','apply','--no-index','-p2','--whitespace=nowarn',str(path)],cwd=td,check=True,timeout=20)
                    content=target.read_bytes()
                patches+=1
            else:
                content=path.read_bytes()
            assert sha(content)==expected and len(content)==record['bytes'], record
            sources.add(expected)
            n+=1
    assert n>0 and 0<=patches<=n and len(sources)==n
    print(f'PRESERVED_SOURCE_FIDELITY_PASS {n} exact historical source identities, {patches} reconstructed deltas; no native build or replay')

def check_test_variants():
    n = patches = 0
    sources = set()
    for manifest in sorted((ROOT/'experiments').rglob('historical-test-variants/source-manifest.json')):
        data = json.loads(manifest.read_text())
        assert data['format']=='sbt-historical-test-variants-v1'
        for record in data['records']:
            path = (ROOT/record['path']).resolve()
            assert path.is_relative_to(ROOT)
            if record['representation']=='verified git patch':
                assert sha(path.read_bytes())==record['patch_sha256'], path
                base = (ROOT/record['base_path']).resolve()
                assert base.is_relative_to(ROOT) and sha(base.read_bytes())==record['base_sha256']
                with tempfile.TemporaryDirectory() as td:
                    target = Path(td)/Path(record['member']).name
                    target.write_bytes(base.read_bytes())
                    subprocess.run(['git','apply','--no-index','-p1','--whitespace=nowarn',str(path)],cwd=td,check=True,timeout=20)
                    content = target.read_bytes()
                patches += 1
            else:
                content = path.read_bytes()
            expected = record['sha256']
            assert sha(content)==expected and len(content)==record['bytes'], record
            assert expected not in sources
            sources.add(expected)
            n += 1
    assert n==314 and patches==171
    print(f'HISTORICAL_TEST_VARIANTS_PASS {n} exact source identities, {patches} direct deltas; no standalone/native build claim')

def check_historical_metadata():
    import base64
    root=ROOT/'experiments/preserved'
    profile=root/'native-launcher-recipes/historical-profiles'
    counts={}
    for path in [root/'poc-recipes/selected-historical-helpers/source-manifest.json', ROOT/'assets/poc/historical-dialogs/source-manifest.json',profile/'selected-check-manifest.json',profile/'config-pool.json',profile/'other-config-pool.json',profile/'run-control-pool.json',root/'historical-test-logs/evidence/short-report-pool.json',root/'chunk-boundary-audit/evidence/historical-level-metadata.json']:
        data=json.loads(path.read_text());seen=set()
        lines=[base64.b64decode(x,validate=True) for x in data.get('lines',[])]
        for r in data['records']:
            if 'line_ids' in r:
                content=b''.join(lines[n] for n in r['line_ids'])
            elif 'base64' in r:
                content=base64.b64decode(r['base64'],validate=True)
            else:
                p=(ROOT/r['path']).resolve();assert p.is_relative_to(ROOT)
                content=p.read_bytes()
                if r.get('representation')=='verified direct patch':
                    assert sha(content)==r['patch_sha256']
                    base=(ROOT/r['base_path']).resolve();assert base.is_relative_to(ROOT) and sha(base.read_bytes())==r['base_sha256']
                    with tempfile.TemporaryDirectory() as td:
                        target=Path(td)/base.name;target.write_bytes(base.read_bytes())
                        subprocess.run(['git','apply','--no-index','-p1','--whitespace=nowarn',str(p)],cwd=td,check=True,timeout=20)
                        content=target.read_bytes()
            assert sha(content)==r['sha256'] and len(content)==r['bytes'],r
            assert r['sha256'] not in seen;seen.add(r['sha256'])
        counts[str(path.relative_to(ROOT))]=len(seen)
    assert sorted(counts.values())==sorted([34,84,67,79,7,74,178,20]),counts
    print(f'HISTORICAL_METADATA_PASS {sum(counts.values())} source records across eight manifests; exact byte reconstruction, not runtime acceptance')

if __name__=='__main__':
    main()
    check_test_variants()
    check_historical_metadata()
