#!/usr/bin/env python3
"""Conservative V58 evidence reader; an individual PASS never hides missing suite or cleanup."""
from pathlib import Path
import json,sys,zipfile
SUITE='A3_G2_MULTISTOP_AND_WORLD_DAMAGE_V58'
EXPECTED={135:4,136:4,137:6,138:6,139:0,140:0,141:0,142:0,143:0,144:2}
def run(path):
 with zipfile.ZipFile(path) as z:
  assert z.testzip() is None, 'corrupt ZIP'
  events=[json.loads(l) for n in z.namelist() if n.endswith('.jsonl') for l in z.read(n).splitlines() if l.strip()]
 rows=[e for e in events if e.get('suite')==SUITE]
 end=[e for e in rows if e.get('event')=='suite_complete']
 ok=len(end)==1
 print('A3 v58 PHYSICAL runtime verification; suite_complete',len(end),'(must be 1)')
 for n,riders in EXPECTED.items():
  key=f'Q{n}_'
  result=[e for e in rows if e.get('event')=='result' and e.get('test','').startswith(key)]
  metric=[e for e in rows if e.get('event')=='stage_metrics' and e.get('case','').startswith(key)]
  clean=[e for e in rows if e.get('event')=='fixture_cleanup' and e.get('test','').startswith(key)]
  if not(len(result)==len(metric)==len(clean)==1):
   print(f'Q{n}: INCOMPLETE result/stage/cleanup={len(result)}/{len(metric)}/{len(clean)}');ok=False;continue
  r,m,c=result[0],metric[0],clean[0]
  nv=lambda k:int(m.get(k,-100))
  ids=(r.get('run_id')==m.get('run_id')==c.get('run_id'))
  body=(riders==0 or nv('boarded')==nv('alighted')==riders and nv('boarding_entry_body_verified')==riders and nv('npc_same_uuid_at_destination')==riders and nv('exit_exact_parking_verifications')==riders)
  clean_ok=c.get('restored')=='true' and c.get('remaining_cells')=='0' and c.get('conflicts')=='0' and c.get('unexpected_item_entities')=='0'
  is_pass=r.get('status')==('PASS_REAL_PHYSICAL_TWO_STOP_SAME_CABIN' if n<=138 else 'PASS_SYNTHETIC_WORLD_DAMAGE_GUARD' if n<=143 else 'PASS_REAL_DYNAMIC_QUEUE_DISPATCH')
  case_ok=ids and body and clean_ok and is_pass
  if 135<=n<=138:
   case_ok &= nv('v58_stops_serviced')==2 and nv('v58_midfloor_sustained_riders')>=2
   case_ok &= nv('v58_real_midfloor_pickups')==(0 if n==135 else 2)
   case_ok &= nv('v58_real_midfloor_exits')==(0 if n==136 else 2)
   if n in (137,138):case_ok &= nv('v58_same_door_window_alight_board')==1
   if n in (135,137,138):case_ok &= nv('v58_real_mixed_occupancy_moving_ticks')>0
  if n==144:case_ok &= nv('v55_two_door_board_real_body_same_tick_ticks')>0 and nv('v55_two_door_exit_real_body_same_tick_ticks')>0
  print(f'Q{n}:', 'PASS' if case_ok else 'FAIL/INCOMPLETE',r.get('status'),'NPC',f'{nv("boarded")}/{nv("alighted")}','clean',clean_ok)
  ok &= case_ok
 print('OVERALL:', '10/10 STRICT PASS' if ok else 'NOT 10/10 PASS')
 print('Player mining and actual repair NPC NOT tested by this automated suite.')
 return 0 if ok else 1
if __name__=='__main__':
 if len(sys.argv)!=2:print('usage: python v58_analysera_evidens.py A3-evidence-export.zip');sys.exit(2)
 sys.exit(run(Path(sys.argv[1])))
