"""Independently derive ZJ domain journal state and compare original saved NBT."""
from pathlib import Path
import argparse, collections, gzip, re, sys, uuid, zlib
HERE=Path(__file__).resolve().parent
ROOT=HERE.parents[3]
sys.path[:0]=[str(ROOT/'experiments/preserved/frozen-baseline'),str(HERE.parent)]
from replay_support import prepare, compile_core, replay, checked, read
from region_decoder import NBT, block
def uid(e):return str(uuid.UUID(int=sum((v&0xffffffff)<<(96-32*i) for i,v in enumerate(e['UUID']))))
def require_terminal(report,marker,expected):
    rows=[line for line in report.splitlines() if line.startswith(marker+' ')]
    if len(rows)!=1:raise ValueError(f'{marker}: missing or duplicate terminal report')
    fields=dict(re.findall(r'(\w+)=(\[[^\]]*\]|[^\s]+)',rows[0]))
    for key,value in expected.items():
        if fields.get(key)!=value:raise ValueError(f'{marker}: {key} expected {value}, got {fields.get(key)}')

def run(output):
    checked(read(HERE/'replay-manifest.json')['decoder'])
    output,trace,journal,rows,oracles,witnesses=prepare(HERE,output)
    assert rows[-1][2]=='STOP' and rows[-2][2]=='COMPLETE' and rows[-2][3].startswith('PASS_M12_SHARED_CAPACITY_SCOPED;')
    counts=collections.Counter(r[2] for r in rows)
    assert counts['STEP_DONE']==182 and counts['CAPACITY_BODY']==21 and counts['CAPACITY_READY']==22 and counts['CAPACITY_STEP']==counts['CAPACITY_EXIT']==21
    classes=compile_core(output,[oracles['CapacityJournalAudit.java'],oracles['CapacitySavedAudit.java']])
    cells=output/'derived-cells.tsv';bodies=output/'derived-bodies.tsv'
    journal_report=replay(classes,'CapacityJournalAudit',journal,output/'trace-copy.journal',[trace])
    require_terminal(journal_report,'CAPACITY_JOURNAL_REPLAY_PASS',{'sequence':'318','total_groups':'26','other_pending':'[]'})
    report=replay(classes,'CapacitySavedAudit',journal,output/'save-copy.journal',[cells,bodies])
    require_terminal(report,'CAPACITY_SAVED_REPLAY_PASS',{'sequence':'318','cells':'1673','bodies':'21','groups':'26','verified':'26','writes':'702'})
    assert not any(line.startswith('OTHER_GROUP ') for line in report.splitlines()),'unexpected non-verified group'
    seal=re.search(r' seal=([^\r\n]+)',report).group(1)
    chunks={};entities={};nbt={}
    for row,p,b in witnesses:
        if row.get('type')=='block':
            c=NBT(zlib.decompress(b)).root();k=tuple(row['chunk'])
            assert k not in chunks and (c['xPos'],c['zPos'])==k and c['Status']=='minecraft:full';chunks[k]=c
        elif row.get('type')=='entity':
            c=NBT(zlib.decompress(b)).root();assert tuple(c['Position'])==tuple(row['chunk']) and len(c['Entities'])==row['entity_count']
            for e in c['Entities']:
                u=uid(e);assert u not in entities;entities[u]=e
        else:nbt[p.name]=NBT(gzip.decompress(b)).root()
    assert nbt['world_identity.dat']['data']['binding']==seal
    checked_cells=set()
    for line in cells.read_text().splitlines():
        x,y,z,exp=line.split('\t');x,y,z=map(int,(x,y,z));key=(x,y,z);assert key not in checked_cells;checked_cells.add(key)
        actual=block(chunks[x//16,z//16],x,y,z);assert actual==exp,(key,exp,actual)
    assert len(checked_cells)==1673
    expected={}
    for line in bodies.read_text().splitlines():
        person,body,generation,state=line.split('\t');assert body not in expected;expected[body]=(person,generation,state)
    trace_bodies={};exits={};player=None
    for _,_,kind,detail in rows:
        if kind=='CAPACITY_PLAYER_INITIAL':player=re.search(r'entity=([0-9a-f-]{36});',detail)[1]
        if kind=='CAPACITY_BODY':
            person,generation,body=re.match(r'person=([0-9a-f-]{36}); generation=(\d+); entity=([0-9a-f-]{36});',detail).groups();assert body not in trace_bodies;trace_bodies[body]=(person,generation)
        if kind=='CAPACITY_EXIT':
            match=re.search(r'cell=CellKey\[dimension=minecraft:overworld, x=(-?\d+), y=(-?\d+), z=(-?\d+)\]; entity=([0-9a-f-]{36});',detail)
            assert match and match[4] not in exits;exits[match[4]]=tuple(map(int,match.groups()[:3]))
    assert len(expected)==21 and trace_bodies=={b:v[:2] for b,v in expected.items()} and len(exits)==len(set(exits.values()))==21 and player in exits
    villagers={u:e for u,e in entities.items() if e['id']=='minecraft:villager'}
    assert set(expected)==set(villagers)
    for u,e in villagers.items():
        pos=e['Pos'];assert e.get('OnGround')==1 and not e.get('NoGravity')
        if expected[u][2]=='ARRIVED':
            x,y,z=exits[u];assert x<=pos[0]-.299 and pos[0]+.299<=x+1 and abs(pos[1]-y)<.01 and z<=pos[2]-.299 and pos[2]+.299<=z+1
        else:assert expected[u][2]=='WAITING' and u not in exits and abs(pos[1]+60)<.01
    pe=nbt['player-'+player+'.dat'];assert uid(pe)==player and not pe.get('NoGravity') and abs(pe['Pos'][1]-exits[player][1])<.01
    print('ZJ_INDEPENDENT_JOURNAL_TO_RAW_NBT_PASS 1673 derived cells, 21 original NPCs, 21 distinct traced exits, one overflow, exact save seal; selected original payloads only',flush=True)
if __name__=='__main__':
    p=argparse.ArgumentParser(description=__doc__);p.add_argument('--output',type=Path,required=True);a=p.parse_args();run(a.output)
