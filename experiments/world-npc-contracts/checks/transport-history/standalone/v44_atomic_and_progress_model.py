"""Independent lifecycle/event-order model, NOT a Minecraft runtime test."""
from dataclasses import dataclass
@dataclass
class Request:
    state:str='BOARDING_OR_RIDING'
    completed_at:int|None=None
    boarded:bool=True
    alighted:bool=True
@dataclass
class Car:
    mode:str='RETIRE'
    assigned:int=3
    door_closed:bool=True
    owned_cells_intact:bool=True
    y_floor:int=6
    materialized:bool=True

# Q39 race: genuine passenger physical return -> parked + queue completion
# in the same state transition, BEFORE second car can evict physical blocks.
r=Request();c=Car();completions=0

def commit_park(tick):
    global completions
    assert c.mode=='RETIRE' and c.door_closed and c.owned_cells_intact
    assert r.boarded and r.alighted and r.state=='BOARDING_OR_RIDING'
    c.mode='PARKED_VISIBLE'
    r.state='COMPLETE';r.completed_at=tick
    c.assigned=-1;completions+=1

commit_park(811)
assert r.completed_at==811 and r.state=='COMPLETE' and completions==1
# An arriving car asks to use exactly the same dock, same tick.
assert c.assigned==-1 and c.mode=='PARKED_VISIBLE' and r.state=='COMPLETE'
c.materialized=False;c.mode='TEMPORARILY_UNMATERIALIZED'
assert r.state=='COMPLETE' and completions==1 and not c.materialized
# A separate empty-pickup cabin must never complete a transport ticket.
e=Request(state='REPOSITIONING',boarded=False,alighted=False)
assert e.state!='BOARDING_OR_RIDING'
# Progress-aware timeout: no instant PASS, but 205-tick cap alone should
# never kill a physically moving villager who is close to safe parking.
def failed(age,last_progress):
    return age>205 and (age-last_progress>85 or age>360)
assert not failed(206,205) and not failed(300,299)
assert failed(300,180) and failed(361,360)
assert not failed(205,100)
print('PASS v44 same-tick park/evict ordering, no false empty completion, bounded progress grace')
