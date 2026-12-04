"""Recheck source schedules against exact preserved failed-run release rows, offline."""
from pathlib import Path
import hashlib
import json
import re
import subprocess
import sys

HERE = Path(__file__).resolve().parent
EXPERIMENT = HERE.parents[2]


def digest(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def materialize(spec, target):
    dest = target / spec['member']
    dest.parent.mkdir(parents=True, exist_ok=True)
    if 'patch' in spec:
        base = EXPERIMENT / spec['base']
        assert digest(base) == spec['base_sha256'], base
        # Patch names are a/before/<basename>, b/after/<basename>.
        dest.write_bytes(base.read_bytes())
        subprocess.run(['git', 'apply', '--no-index', '-p2', '--whitespace=nowarn',
                        str(EXPERIMENT / spec['patch'])], cwd=dest.parent, check=True, timeout=30)
    else:
        dest.write_bytes((EXPERIMENT / spec['path']).read_bytes())
    assert digest(dest) == spec['sha256'], dest
    return dest.read_text(encoding='utf-8')


def main(output):
    profiles = json.loads((HERE / 'witnesses.json').read_text(encoding='utf-8'))
    expected = {
        'v51': ('A3_G2_BODY_CLEARANCE_EXIT_ORDER_V51', 111, 115, [(111,109),(112,108),(113,104),(114,100)]),
        'v52': ('A3_G2_EXIT_SLOT_EGRESS_AISLE_V52', 115, 118, [(115,111),(116,112),(117,114)]),
    }
    count = 0
    for version, (suite, first, total, pairs) in expected.items():
        profile = profiles[version]
        code, client, policy = [materialize(item, output / version) for item in profile['inputs']]
        assert f'SUITE="{suite}"' in code and suite in client and f'EXPECTED_SUITE={suite}' in policy
        assert f'private static final int FIRST_CASE={first};' in code
        casehdr = code[code.index('static final String[] CASES='):code.index('static final int UP=')]
        ids = re.findall(r'"((?:TL|PX|PK|Q)\d+_[^"]+)"', casehdr)
        assert len(ids) == total and [x.split('_')[0] for x in ids[first:]] == [f'Q{x}' for x, _ in pairs]
        assert 'Arrays.copyOfRange(CASES,FIRST_CASE,CASES.length)' in code
        plan = code[code.index('private void seedDynamicQueue()'):code.index('private boolean releaseQueueRequest(')]
        assert [(c['new_case'], c['old_case']) for c in profile['cases']] == pairs
        for case in profile['cases']:
            new, old = case['new_case'], case['old_case']
            key = '114,117' if new == 117 else str(new)
            match = re.search(r'case ' + key + r'\s*->\s*(?:\{(.*?)\}|(addRequest\(.*?\));)', plan, re.S)
            assert match, new
            scheduled = [tuple(map(int, x)) for x in re.findall(r'addRequest\((\d+),(\d+),(\d+),(\d+)\)', match.group(1) or match.group(2))]
            result = case['result']['event']
            assert result['event'] == 'result' and result['test'].startswith(f'Q{old}_')
            assert not result['status'].startswith('PASS')
            if version == 'v52':
                assert result['status'] == 'CONTROLLED_ROUTE_ENTITY_CONGESTION'
            releases = case['releases']
            assert all(x['event']['event'] == 'queue_ticket_released' for x in releases)
            rows = [x['source_row'] for x in releases]
            assert rows == sorted(set(rows)) and all(0 < r <= case['source_rows'] for r in rows)
            observed = [tuple(int(x['event'][k]) for k in ('tick','floor','destination','riders')) for x in releases]
            assert scheduled == observed, (new, scheduled, observed)
            count += len(observed)
        if version == 'v51':
            assert all(x in code for x in ('case 111 -> queueAssigned==1','case 113 -> queueAssigned==7','case 114 -> queueAssigned==8'))
        else:
            assert 'case 115 -> queueAssigned==1&&boarded==6&&exited==6' not in code
            assert all(x in code for x in ('case 111,115 -> queueAssigned==1&&boarded==6&&exited==6','case 114,117 -> queueAssigned==8&&boarded==10&&exited==10','case 116 -> queueAssigned==2&&boarded==6&&exited==6'))
    assert count == 29
    print('FROZEN_RELEASE_REPLAY_PASS 7 schedules, 29 exact release rows; offline source and retained observation check only')


if __name__ == '__main__':
    main(Path(sys.argv[1]).resolve())
