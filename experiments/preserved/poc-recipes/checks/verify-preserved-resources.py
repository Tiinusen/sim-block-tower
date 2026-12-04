"""Verify historical resource bytes and deduplicated regression transcripts, not runtime registration."""
from pathlib import Path
import hashlib
import json

ROOT = Path(__file__).resolve().parents[4]
def read(path):
    return json.loads(path.read_text(encoding='utf-8'))
def sha(data):
    return hashlib.sha256(data).hexdigest()

def main():
    manifests = [('poc/source-manifest.json', ROOT), ('devkit/source-manifest.json', ROOT), ('devkit/visual-metadata-manifest.json', ROOT/'assets')]
    seen = set()
    for name, base in manifests:
        for row in read(ROOT/'assets'/name):
            p = base/row['path']; data = p.read_bytes()
            assert sha(data) == row['sha256'], p
            if p.suffix == '.json': read(p)
            if p.suffix == '.ogg': assert data.startswith(b'OggS'), p
            seen.add(p)
    dev = ROOT/'assets/devkit/simblocktower'; poc = ROOT/'assets/poc/simblocktower'
    for name in ('reception_bell','reception_phone','reception_monitor','reception_printer'):
        for kind in ('models/block','models/item','items','blockstates'):
            read(dev/kind/(name+'.json'))
        model = read(dev/'models/block'/(name+'.json'))
        assert 1 <= len(model['elements']) <= 20, name
        for element in model['elements']:
            assert all(0 <= v <= 16 for v in element['from']+element['to']), name
        for ref in model.get('textures',{}).values():
            if ref.startswith('simblocktower:block/'):
                assert (dev/'textures/block'/(ref.rsplit('/',1)[1]+'.png')).is_file(), ref
        for lang in ('sv_se','en_us'):
            assert 'block.simblocktower.'+name in read(poc/'lang'/(lang+'.json'))
    for name in ('tower_coin_1000','tower_coin_100000'):
        for kind in ('models/item','items'): read(poc/kind/(name+'.json'))
    for name in ('tower_coin','tower_coin_10','tower_coin_100','tower_coin_10000','tower_coin_1000000'):
        for base in (dev,poc):
            for kind in ('models/item','items'): assert not (base/kind/(name+'.json')).exists(), name
    for config in read(poc/'sounds.json').values():
        for sound in config.get('sounds',[]):
            name = (sound if isinstance(sound,str) else sound['name']).removeprefix('simblocktower:')
            assert (poc/'sounds'/(name+'.ogg')).read_bytes().startswith(b'OggS'), name
    reports = {}; total = 0
    for p in (ROOT/'experiments/preserved').glob('*/evidence/regression-transcripts.json'):
        d = read(p)
        for report in d['reports']:
            data = ''.join(d['lines'][i] for i in report['line_ids']).encode('utf-8')
            assert len(data) == report['bytes'] and sha(data) == report['sha256'], report['source']
            assert report['sha256'] not in reports
            reports[report['sha256']] = len(data); total += len(report['line_ids'])
    assert reports
    print(f'PASS {len(seen)} historical resource files; 4 prop geometry/translation checks; {len(reports)} byte-exact regression transcripts, {total} rows, {sum(reports.values())} reconstructed bytes; NO_RUNTIME_REGISTRATION_PROOF')
if __name__ == '__main__': main()
