"""Read-only retrospective evidence audit for the actual K3r2 run.
Does NOT reclassify the probe's terminal result or grant any operational authority.
Usage: python review_k3r2.py K3-evidence.zip original-K3r2-WINDOWS.zip
Run K3JournalAudit separately on the journal from the same raw export.
"""
import sys, zipfile, re, hashlib
from datetime import datetime

def require(value, reason):
    if not value:
        raise ValueError(reason)

def review(raw, candidate):
    with zipfile.ZipFile(raw) as z, zipfile.ZipFile(candidate) as c:
        require(z.testzip() is None and c.testzip() is None, 'CRC')
        manifest = z.read('SHA256-SOURCE.txt').decode('utf-8-sig').splitlines()
        require(manifest == c.read('SHA256-SOURCE.txt').decode('utf-8-sig').splitlines(), 'wrong source manifest')
        for entry in manifest:
            digest, path = entry.split('  ',1)
            require(hashlib.sha256(c.read(path)).hexdigest()==digest, 'source hash '+path)
        names=[n for n in z.namelist() if n.endswith('.tsv')]
        require(len(names)==1,'one run log')
        rows=[l.split('\t',3) for l in z.read(names[0]).decode('utf-8-sig').splitlines()]
        require(all(len(r)==4 for r in rows),'row format')
        token=z.read('k3-session.token').decode().strip()
        require(token==z.read('k3-session.claimed').decode().strip() and all(r[1]==token for r in rows),'session identity')
        times=[datetime.fromisoformat(r[0].replace('Z','+00:00')) for r in rows]
        require(times==sorted(times),'log chronology')
        def one(kind, prefix):
            hits=[r[3] for r in rows if r[2]==kind and r[3].startswith(prefix)]
            require(len(hits)==1,'expected one '+kind+' '+prefix)
            return hits[0]
        terminal=one('COMPLETE','INCOMPLETE_K3_DIAGNOSTIC;')
        require('G-U0=NOT_PASSED' in terminal and 'delayedFalsifier=false' in terminal and 'scriptedPreFence=false' in terminal,'terminal qualifiers')
        require(one('STOP','journal drained')=='journal drained','normal stop')
        require(z.read('k3-auto-exit.ready').decode().splitlines()==[token,'INCOMPLETE_K3_DIAGNOSTIC'],'terminal marker')
        require('BUILD SUCCESSFUL' in z.read('k3-build.log').decode() and 'BUILD_EXIT=0' in z.read('k3-launcher.log').decode(),'actual build')
        require('INCOMPLETE_OR_FAIL' in z.read('k3-export-result.log').decode('utf-8-sig'),'export result')
        for case, initial, actual, mutations in [('GRAVITY','air','sand',1),('FLUID','air','water',1),('PISTON','air','stone_bricks',2),('EXPLOSION','oak_planks','air',1)]:
            require(one('CASE',case+';')==case+'; PASS; PASS_OBSERVED_PATH; exact LevelChunk witness=true',case)
            outcome=one('CASE_ROW',case+'; Outcome[')
            require('initial=Block{minecraft:'+initial+'}' in outcome and 'actual=Block{minecraft:'+actual+'}' in outcome,case+' actual state')
            require(f'after=Mark[started={mutations}, finished={mutations}, tainted=false]' in outcome,case+' mutation counts')
            print(case,'PASS_OBSERVED_PATH',mutations,'paired storage writes')
        require(one('CASE','DEFERRED_VANILLA_TICK;').startswith('DEFERRED_VANILLA_TICK; FAIL;'),'retain original FAIL')
        prefix='DEFERRED_VANILLA_TICK; '
        a=one('CASE_ROW',prefix+'A actual delayed tick queued;')
        b=one('CASE_ROW',prefix+'B same delayed tick queued;')
        reference=one('CASE_ROW',prefix+'B actual sand at target;')
        first=one('CASE_ROW',prefix+'A first raw rejoin state=')
        last=one('CASE_ROW',prefix+'A actual delayed sand after return;')
        require('target initial air; delay=600;' in a and 'Mark[started=0, finished=0, tainted=false]' in a,'A input')
        require('A target epoch=Mark[started=0, finished=0, tainted=false]' in reference,'unchanged epoch')
        require('Block{minecraft:air}' in first and 'verdict=INCOMPLETE' in last,'first vs final observation')
        def integer(s,key):return int(re.search(r'\b'+key+r'=(\d+)',s).group(1))
        at,bt=integer(a,'post'),integer(b,'post'); elapsed=integer(reference,'elapsed'); absent=integer(reference,'absentPosts'); rejoin=integer(first,'post'); final=integer(last,'post')
        require(elapsed>=600 and absent>=80 and bt+elapsed-at>=600 and bt+elapsed<rejoin<final,'delayed counterexample chronology')
        trace=[r[3] for r in rows if r[2]=='CASE_ROW' and r[3].startswith(prefix+'Row[')]
        expected=[(1,415,'ACTUAL_ABSENCE'),(2,415,'UNLOAD'),(3,1056,'LOAD'),(4,1669,'BEGIN'),(5,1669,'END'),(6,1670,'READBACK')]
        require([(integer(s,'ordinal'),integer(s,'post'),re.search(r'kind=(\w+)',s).group(1)) for s in trace]==expected,'exact observed trace')
        require('before=Block{minecraft:air}, after=Block{minecraft:sand}' in trace[4] and 'after=Block{minecraft:sand}' in trace[5],'witness actual write')
        print(f'DELAYED_COUNTEREXAMPLE_OBSERVED: A queued {at}, B queued {bt}, B sand after {elapsed} posts, A absent {absent} posts with unchanged epoch, A first rejoin air {rejoin}, later sand {final}. Original case FAIL unchanged; same-Post ACTUAL_ABSENCE precedes UNLOAD, contradicting trace oracle assumption.')
        pair=one('PAIRED_STRICT','A=');require('due=1000; A-earned=0; A-pending=1000; B-earned=1000;' in pair and 'NOT_PARITY' in pair,'strict outcome')
        require('absentPosts=92;' in one('REJOIN','UNCHANGED_NO_WRITE_OBSERVED;'),'ordinary rejoin')
        require(one('PREFENCE','NOT_RUN:').startswith('NOT_RUN: no safe raw entity-ticking window'),'preserve NOT_RUN')
        require('zero product writes' in one('FOREIGN_PRESERVED','both original office IDs active'),'foreign preservation')
        print(f'RAW_REVIEW_CONSISTENT {len(rows)} rows; {len(manifest)} source hashes; original terminal INCOMPLETE_K3_DIAGNOSTIC; G-U0 NOT_PASSED. Journal audit separate. No runtime authority.')

if __name__=='__main__':
    review(*sys.argv[1:])
