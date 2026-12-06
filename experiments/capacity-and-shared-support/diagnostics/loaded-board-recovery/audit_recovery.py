"""Read-only exact journal audit for the bounded loaded BOARD model witness."""
import struct,hashlib,json,sys
from pathlib import Path
def frames(path):
    data=Path(path).read_bytes();offset=0;rows=[]
    while offset<len(data):
        magic,version,length=struct.unpack_from(">III",data,offset)
        assert magic==0x53425432 and version==1
        body=data[offset+12:offset+12+length]
        assert hashlib.sha256(body).digest()==data[offset+12+length:offset+44+length]
        seq,n=struct.unpack_from(">qi",body);pos=12;events=[]
        assert seq==len(rows)+1
        def utf():
            nonlocal pos
            size=struct.unpack_from(">H",body,pos)[0];pos+=2
            val=body[pos:pos+size].decode("utf-8");pos+=size;return val
        for _ in range(n):
            key=utf();num=struct.unpack_from(">i",body,pos)[0];pos+=4
            events.append((key,[utf() for _ in range(num)]))
        assert pos==len(body)
        rows.append((seq,events));offset+=44+length
    assert offset==len(data)
    return rows
def audit(path):
    rows=frames(path)
    es=[(seq,key,val) for seq,events in rows for key,val in events]
    seals=[(s,v) for s,k,v in es if k=="save.world.seal.v1"]
    opens=[(s,v) for s,k,v in es if k=="save.world.open.v1"]
    boots=[(s,v) for s,k,v in es if k=="job.boot.v1"]
    assert len(seals)==len(opens)==len(boots)==2
    assert seals[0][0]+1==opens[1][0] and opens[1][0]+1==boots[1][0]
    assert opens[0][1][0]==opens[1][1][0]==seals[0][1][0]==seals[1][1][0]
    assert opens[0][1][1]!=opens[1][1][1]
    assert seals[0][1][1]==opens[0][1][1] and seals[1][1][1]==opens[1][1][1]
    assert seals[-1][0]==len(rows)
    split=seals[0][0]
    ts={}
    for s,k,v in es:
        if s<split and k in ("lift.ticket.queue.v1","lift.ticket.state.v1"):ts[v[0]]=v
    before=ts.copy()
    assert len(before)==22 and sorted(int(v[6]) for v in before.values())==list(range(1,23))
    offered={p for p,v in before.items() if v[7]=="OFFERED"};riders={p for p,v in before.items() if v[7]=="RIDING"}
    assert len(offered)==20 and len(riders)==1 and next(v for v in before.values() if v[6]=="22")[7]=="WAITING"
    assert not any(s>split and k in ("person.create.v1","person.update.v1","lift.ticket.queue.v1","trip.start.v1") for s,k,v in es)
    returns={}
    for s,k,v in es:
        if s>split and k=="lift.ticket.state.v1":
            old=before[v[0]]
            assert old[:7]==v[:7] and v[7]=="WAITING" and v[8]==""
            assert v[0] in offered and v[0] not in returns
            ts[v[0]]=v;returns[v[0]]=s
    assert set(returns)==offered and all(ts[p]==before[p] for p in set(before)-offered)
    cars=[(s,v) for s,k,v in es if k=="lift.car.step.v1"]
    old_car=next(v for s,v in reversed(cars) if s<split)
    assert old_car[5]=="BOARD"
    closing=next((s,v) for s,v in cars if s>split and v[5]=="CLOSING")
    moving=next((s,v) for s,v in cars if s>split and v[5]=="MOVING")
    assert max(returns.values())<closing[0]<moving[0]
    door=next((s,v) for s,k,v in es if s>closing[0] and k=="cell.group.attempt.v1" and v[2]==old_car[0] and v[3]==closing[1][6] and v[6]=="station-door-v1")
    door_verified=next(s for s,k,v in es if s>door[0] and k=="cell.group.phase.v1" and v[:2]==[door[1][0],"VERIFIED"])
    assert closing[0]<door[0]<door_verified<moving[0]
    motion=next((s,v) for s,k,v in es if s>moving[0] and k=="cell.group.attempt.v1" and v[2]==old_car[0] and v[3]==moving[1][6])
    motion_verified=next(s for s,k,v in es if s>motion[0] and k=="cell.group.phase.v1" and v[:2]==[motion[1][0],"VERIFIED"])
    return {"frames":len(rows),"seal":split,"reopen":opens[1][0],"boot":boots[1][0],"original_offers":20,"original_riding":1,"returned_orders":sorted(int(before[p][6]) for p in returns),"overflow_order":22,"last_return":max(returns.values()),"closing":closing[0],"verified_close":door_verified,"moving":moving[0],"verified_first_motion":motion_verified,"same_person_and_ticket_identities":True,"no_new_person_or_ticket_events_after_reopen":True,"scope":"model only"}
if __name__=="__main__":
    print(json.dumps(audit(sys.argv[1]),indent=2))
