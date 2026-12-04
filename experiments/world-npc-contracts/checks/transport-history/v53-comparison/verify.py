"""Check the retained exact v53 comparison fields without opening historical ZIPs.
Original verifier compared two native runs; extend the same oracle to the third.
This is an offline evidence check, not a new native execution or chunk proof.
"""
from pathlib import Path
import json

ROOT = Path(__file__).resolve().parents[3]
FIELDS = ['boarded', 'alighted', 'real_block_steps', 'loaded_steps', 'empty_steps', 'queue_requests_released', 'queue_requests_assigned', 'queue_requests_completed', 'queue_advance_body_verified', 'boarding_concurrent_route_ticks', 'queue_max_wait_ticks', 'queue_p95_wait_ticks', 'queue_mean_wait_ticks', 'health_damage_events', 'opposing_direction_pending_ticks_diagnostic', 'opposing_direction_peak_uncompleted_pairs']
CASES = {f"Q{k}" for k in range(118, 123)}

def read(n):
    report = json.loads((ROOT/'evidence/a3-history'/f'v53-run{n}.json').read_text())
    metrics, results, cleanup = {}, {}, {}
    for run in report['runs']:
        for event in run['observations']:
            kind = event['event']
            if kind not in ('stage_metrics','result','fixture_cleanup'):
                continue
            key = event.get('case',event.get('test')).split('_')[0]
            assert 0 < event['source_row'] <= run['rows']
            if kind == 'stage_metrics':
                assert key not in metrics
                metrics[key] = tuple(event[k] for k in FIELDS)
            elif kind == 'result':
                assert key not in results and event['status']=='PASS_REAL_DYNAMIC_QUEUE_DISPATCH'
                results[key] = run['run_id']
            else:
                assert key not in cleanup
                cleanup[key] = tuple(event[k] for k in ('restored','conflicts','unexpected_item_entities'))
    assert set(metrics)==set(results)==set(cleanup)==CASES
    assert all(v==('true','0','0') for v in cleanup.values())
    sums = {k:sum(int(m[FIELDS.index(k)]) for m in metrics.values()) for k in ('boarded','alighted','queue_requests_completed','real_block_steps')}
    assert sums=={'boarded':56,'alighted':56,'queue_requests_completed':25,'real_block_steps':969}
    return report['source_archive']['sha256'],report['producer']['source_sha256'],metrics,results

def main():
    runs=[read(n) for n in (1,2,3)]
    assert len({r[0] for r in runs})==3 and len({r[1] for r in runs})==1
    assert runs[0][2]==runs[1][2]==runs[2][2]
    assert len({v for r in runs for v in r[3].values()})==15
    print('V53_RETAINED_COMPARISON_PASS 3 distinct native historical runs, 15 cases, 16 equal metrics per case, 15 cleanups; NO CHUNK UNLOAD PROOF')

if __name__ == '__main__':
    main()
