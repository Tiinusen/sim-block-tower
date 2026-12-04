"""Verify exact historical source and replay inputs, not semantic or native acceptance."""
from pathlib import Path
import sys
ROOT=Path(__file__).resolve().parents[1]
F=ROOT/'experiments/preserved/frozen-baseline'
sys.path.insert(0,str(F))
from restore import frozen, verify, content, read, sha, safe
frozen()
n=ROOT/'experiments/preserved/adapter-model-fixtures/negative-controls'
verify(n/'source-manifest.json');verify(n/'zi-source-manifest.json')
for row in read(n/'recipe-manifest.json')['records']:content(row)
for d in [ROOT/'experiments/capacity-and-shared-support/checks/zj-independent', ROOT/'experiments/preserved/chunk-boundary-audit/checks/k3r10d-independent']:
    source=verify(d/'tested-source-manifest.json')
    m=read(d/'replay-manifest.json')
    assert read(d/'tested-source-manifest.json')['archive_sha256']==m['tested_source_archive_sha256']
    for row in [*m['raw'],*m['oracles'],*([m['decoder']] if 'decoder' in m else [])]:
        b=safe(ROOT,row['path']).read_bytes()
        assert sha(b)==row['sha256'] and len(b)==row.get('bytes',len(b))
    raw=next(safe(ROOT,row['path']) for row in m['raw'] if row['member']=='SHA256-SOURCE.txt')
    assert {n:h for h,n in (l.split('  ',1) for l in raw.read_text(encoding='utf-8-sig').splitlines())}=={r['member']:r['sha256'] for r in source}
    manifest=raw.parent/'saved-witness/saved-witness-manifest.json'
    assert sha(manifest.read_bytes())==m['saved_witness_manifest_sha256']
    for row in read(manifest):assert sha(safe(ROOT,row['path']).read_bytes())==row['sha256']
fail=ROOT/'experiments/capacity-and-shared-support/evidence/migration-zk-local-replay'
ob=read(fail/'observations.json')
assert sha((ROOT/'experiments/preserved/adapter-model-fixtures/zk-java-inputs.json').read_bytes())==ob['input_manifest_sha256']
assert sha((ROOT/'experiments/preserved/adapter-model-fixtures/source-pool.json').read_bytes())==ob['fixture_pool_sha256']
failed=ob['capacity_runs'][0]
assert failed['exit']!=0 and failed['last_step_rider_count']==20
assert sha((fail/'failed-capacity.tsv').read_bytes())==failed['trace_sha256']
assert sha((fail/'failed-capacity.journal').read_bytes())==failed['journal_sha256']
print('FROZEN_TRANSFER_AND_INDEPENDENT_REPLAY_INPUTS_PASS; source identities only, no native run')
