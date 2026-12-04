"""Read-only check of selected historic source recipes; not a native build."""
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

if __name__=='__main__': main()
