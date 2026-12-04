"""Independent source-linked Minecraft evidence comparison; no runtime simulation."""
from pathlib import Path
from zipfile import ZipFile
import json
R=Path(__file__).resolve().parents[1]
E=R/'D1-BASLINJE/EVIDENS'
def read(p):
 with ZipFile(p) as z:
  assert z.testzip() is None
  rows=[json.loads(l) for n in z.namelist() for l in z.read(n).splitlines() if l]
 return ({r['case'].split('_')[0]:r for r in rows if r.get('event')=='stage_metrics'},
         {r['test'].split('_')[0]:r for r in rows if r.get('event')=='result'},
         [r for r in rows if r.get('event')=='fixture_cleanup'])
a,ra,ca=read(E/'A3-v53-Q118-Q122-PRIMARY-EVIDENCE.zip')
b,rb,cb=read(E/'A3-v53-Q118-Q122-SECOND-VERIFIED-RUN-171701.zip')
fields=['boarded','alighted','real_block_steps','loaded_steps','empty_steps',
 'queue_requests_released','queue_requests_assigned','queue_requests_completed',
 'queue_advance_body_verified','boarding_concurrent_route_ticks',
 'queue_max_wait_ticks','queue_p95_wait_ticks','queue_mean_wait_ticks',
 'health_damage_events','opposing_direction_pending_ticks_diagnostic',
 'opposing_direction_peak_uncompleted_pairs']
assert set(a)==set(b)==set(ra)==set(rb)=={f'Q{k}' for k in range(118,123)}
for key in a:
 assert ra[key]['run_id']!=rb[key]['run_id']
 assert ra[key]['status']==rb[key]['status']=='PASS_REAL_DYNAMIC_QUEUE_DISPATCH'
 for field in fields: assert a[key][field]==b[key][field],(key,field)
assert len(ca)==len(cb)==5
for c in ca+cb:
 assert c['restored']=='true' and c['conflicts']==c['unexpected_item_entities']=='0'
assert sum(int(b[k]['boarded']) for k in b)==56
assert sum(int(b[k]['alighted']) for k in b)==56
assert sum(int(b[k]['queue_requests_completed']) for k in b)==25
assert sum(int(b[k]['real_block_steps']) for k in b)==969
print('PASS: Two independent real v53 Minecraft runs, 5/5 each; 16 metrics identical per case; 10 cleanups. NO CHUNK UNLOAD PROVEN.')
