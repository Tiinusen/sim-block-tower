"""Reconstruct retained experiment producer classes, not the native runtime.

All scratch paths are supplied by the caller beneath dist/test. A matching
class is evidence of source fidelity, not proof it produced a particular run.
"""
from pathlib import Path
import hashlib
import json
import shutil
import subprocess
import sys

ROOT = Path(__file__).resolve().parents[1]
MANIFEST = ROOT / 'variants/producer-deltas/source-manifest.json'


def digest(data):
    return hashlib.sha256(data).hexdigest()


def verify(output):
    manifest = json.loads(MANIFEST.read_text(encoding='utf-8'))
    resolved = {}
    depths = {}
    visiting = set()
    v69 = json.loads((ROOT/'variants/v69/source-manifest.json').read_text(encoding='utf-8'))
    reconstruction = output/'v69-tree'
    reconstruction.mkdir(parents=True, exist_ok=False)
    shutil.copytree(ROOT/'src/main/java', reconstruction/'src/main/java')
    patch = ROOT/'variants/v69/source.patch'
    assert digest(patch.read_bytes()) == v69['patch_sha256']
    subprocess.run(['git','apply','--no-index','-p2','--whitespace=nowarn',str(patch)],cwd=reconstruction,check=True,timeout=30)
    actual = {p.relative_to(reconstruction).as_posix():digest(p.read_bytes()) for p in (reconstruction/'src/main/java').rglob('*.java')}
    assert actual == v69['source_members'], 'v69 Java tree hash mismatch'

    def materialize(version):
        if version in resolved:
            return resolved[version]
        if version in visiting:
            raise ValueError(f'Cyclic source delta: {version}')
        visiting.add(version)
        spec = manifest[version]
        loc = ROOT/spec['preserved_path']
        member = spec['member']
        depth = 0
        if version == 'v69':
            data = (reconstruction/member).read_bytes()
            depth = 1
        elif loc.suffix == '.java':
            data = loc.read_bytes()
        elif loc.suffix == '.patch':
            if 'base_version' in spec:
                base_version = spec['base_version']
                assert manifest[base_version]['member'] == member
                base = materialize(base_version)
                depth = depths[base_version] + 1
            else:
                base = (ROOT/member).read_bytes()
                depth = 1
            assert depth <= 2, version
            assert digest(base) == spec['base_sha256'], version
            scratch = output/'classes'/version
            scratch.mkdir(parents=True,exist_ok=False)
            target = scratch/Path(member).name
            target.write_bytes(base)
            subprocess.run(['git','apply','--no-index','-p2','--whitespace=nowarn',str(loc)],cwd=scratch,check=True,timeout=30)
            data = target.read_bytes()
        else:
            raise ValueError(f'Unsupported producer material: {loc}')
        assert digest(data) == spec['source_sha256'], version
        resolved[version] = data
        depths[version] = depth
        visiting.remove(version)
        return data

    for version in manifest:
        materialize(version)
    # Pointer consistency across preserved observations and source manifest.
    checked = 0
    for path in (ROOT/'evidence/a3-history').glob('*.json'):
        producer = json.loads(path.read_text(encoding='utf-8')).get('producer',{})
        version = producer.get('manifest_version')
        if version is None:
            continue # exact historical native producer not established
        spec = manifest[version]
        assert producer['source_sha256'] == spec['source_sha256'], path
        assert producer['source_archive_sha256'] == spec['archive_sha256'], path
        assert producer['path'] == spec['preserved_path'], path
        checked += 1
    print(f'PRODUCER_SOURCE_FIDELITY_PASS {len(resolved)} class variants, {len(actual)} v69 Java members, {checked} observation pointers, maximum delta depth {max(depths.values())}; no native execution')


if __name__ == '__main__':
    verify(Path(sys.argv[1]).resolve())
