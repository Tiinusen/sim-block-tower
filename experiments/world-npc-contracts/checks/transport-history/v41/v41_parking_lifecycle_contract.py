"""A3 v41 static+small deterministic MODEL invariants, NOT Minecraft runtime.

Covers owned docking, retire only on real request from another car,
occupied-car refusal, retained visible world body and reuse without
rematerializing. Actual NeoForge physics must be tested in PK24-PK27.
"""
from pathlib import Path
import re
S=(Path(__file__).resolve().parents[1]/'src/main/java/com/simblocktower/a3/A3ThreeLaneShaftSuite.java').read_text()
assert 'A3_G2_SHARED_3LANE_SHAFT_V41' in S
for event in ['cabin_parked_visible','parked_car_still_visible','parking_eviction_requested',
              'cabin_retired_on_demand','parked_car_reused_without_despawn','parking_eviction_denied']:
    assert event in S,event
for invariant in ['worldBodyClear(parked','doorMatch(parked.y/5,false)',
                  'parked.riders.stream().anyMatch(t->!t.exited)',
                  'arrivalReservations.get(parked.y)','mode(c,Mode.PARKED_VISIBLE',
                  'mode(parked,Mode.FINISHED','PARKED_REUSE_REQUEST_REFUSED']:
    assert invariant in S,invariant
cases=re.findall(r'"(PK2\d_[^\"]+)"',S)
assert len(cases)==4 and len(set(cases))==4
assert 'if(test==24)' in S and 'if(test==25)' in S and 'if(test==26)' in S and 'if(test==27)' in S
assert 'if(test==27&&parkedReuseCount==0' in S
assert 'if(test==26?6:' not in S # do not overwrite the 7-floor branch accidentally

class Car:
    def __init__(self,car_id,floor):
        self.id=car_id;self.floor=floor;self.parked=True;self.blocks=20
        self.empty=True;self.door_closed=True;self.safe=True

class Shaft:
    def __init__(self):
        self.cars={};self.evictions=[];self.reuses=[]
    def park(self,c):self.cars[c.floor]=c
    def request_dock(self,requester,floor):
        occupant=self.cars.get(floor)
        if occupant is None:return 'EMPTY_DOCK_GRANTED'
        if occupant.id==requester.id:return 'REUSE_SAME_CAR'
        if not occupant.empty or not occupant.door_closed or not occupant.safe:
            return 'WAIT_NOT_SAFE_TO_EVICT'
        assert occupant.blocks>0 and occupant.parked
        self.evictions.append((occupant.id,requester.id,floor))
        del self.cars[floor];occupant.blocks=0;occupant.parked=False
        return 'EVICTED_ON_DEMAND'
    def reuse(self,car,target):
        assert self.cars.get(car.floor) is car
        assert car.parked and car.blocks>0 and car.empty and car.door_closed
        old=car.floor;del self.cars[old];car.floor=target
        self.reuses.append((car.id,old,target))
        return car.blocks

checks=0
# PK24: no real request: physically retain an idle car indefinitely.
s=Shaft();a=Car(0,2);s.park(a)
for t in range(1,1001):
    assert s.cars[2] is a and a.blocks==20 and not s.evictions;checks+=1
# PK25: arrival claim from a DIFFERENT car retires only empty & closed.
b=Car(1,1);s.park(b)
assert s.request_dock(a,1)=='EVICTED_ON_DEMAND';checks+=1
assert s.evictions==[(1,0,1)] and b.blocks==0 and a.blocks==20;checks+=1
# Protect full car, unclosed door, foreign body and unsafe world state.
for attr in ('empty','door_closed','safe'):
    x=Car(7,3);setattr(x,attr,False);s.park(x)
    assert s.request_dock(a,3)=='WAIT_NOT_SAFE_TO_EVICT';checks+=1
    assert x.blocks==20 and x.parked;checks+=1
    del s.cars[3]
# PK26: three independent docks stay filled without pressure.
s=Shaft()
for i,floor in enumerate((0,3,6)):s.park(Car(i,floor))
assert len(s.cars)==3 and sum(c.blocks for c in s.cars.values())==60 and not s.evictions;checks+=1
# PK27: same cabin is reused without removal/recreation.
s=Shaft();c=Car(0,2);s.park(c)
assert s.request_dock(c,2)=='REUSE_SAME_CAR';checks+=1
assert s.reuse(c,0)==20 and not s.evictions;checks+=1
s.park(c)
assert s.cars[0] is c and c.blocks==20 and s.reuses==[(0,2,0)];checks+=1
print('PASS v41 parking model+source contract checks:',checks,
      ' (actual world behavior pending Windows evidence)')
