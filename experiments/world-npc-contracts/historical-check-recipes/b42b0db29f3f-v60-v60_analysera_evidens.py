#!/usr/bin/env python3
import sys,zipfile,json,collections
p=sys.argv[1] if len(sys.argv)>1 else 'A3-evidence-export.zip'
allrows=[]
with zipfile.ZipFile(p) as z:
 assert z.testzip() is None
 for name in z.namelist():
  if name.endswith('.jsonl'):
   allrows += [json.loads(line) for line in z.read(name).decode().splitlines() if line.strip()]
res=[x for x in allrows if x.get('event')=='result']
print('Results',len(res),'PASS',sum(x['status'].startswith('PASS') for x in res))
for row in sorted(res,key=lambda x:int(x['test'].split('_')[0][1:])):
 q=int(row['test'].split('_')[0][1:]); print(q,row['status'])
 metrics=next((x for x in allrows if x.get('event')=='stage_metrics' and x.get('case')==row['test']),None)
 if metrics:print('    boarded',metrics['boarded'],'alighted',metrics['alighted'],'actual_midfloor',metrics.get('v58_real_midfloor_exits'),'stops',metrics.get('v58_stops_serviced'))
print('Cleanup',sum(x.get('event')=='fixture_cleanup' and x.get('restored')=='true' and x.get('unexpected_item_entities')=='0' for x in allrows))
suite=[x for x in allrows if x.get('event')=='suite_complete'];print('Suite complete',len(suite))
if suite:print('Suite outcome',suite[0]['outcomes'])
