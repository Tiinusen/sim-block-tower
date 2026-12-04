#!/usr/bin/env python3
"""Pure architectural falsification model, NOT Minecraft proof.

The simulated domain timeline must be identical regardless of visual/chunk mode.
Physical boundary effects are versioned, no chunk writes without safe full load,
and a stale saved NPC body must not become a second active body after rejoin.
No real NeoForge/BlockEntity, network, physics or gameplay balancing here.
"""
from dataclasses import dataclass, field
from itertools import product
import hashlib, json, random

@dataclass
class Person:
    pid: str
    uuid: str
    trip: str
    state: str='HOME'
    generation: int=1

@dataclass
class Domain:
    persons: dict
    tick: int=0
    occurrence: set=field(default_factory=set)
    ledger: dict=field(default_factory=dict)
    pending_world: dict=field(default_factory=dict)
    def advance(self, t):
        assert t>=self.tick
        while self.tick < t:
            self.tick+=1
            now=self.tick
            for p in self.persons.values():
                # Deliberately simplified, stable domain decisions; NOT a lift dispatcher.
                for due,state in ((8,'QUEUED'),(14,'BOARDING'),(20,'IN_TRANSIT'),(34,'ALIGHTING'),(42,'ARRIVED')):
                    key=f'{p.trip}:{state}'
                    if now==due and key not in self.occurrence:
                        self.occurrence.add(key)
                        p.state=state
                # Service is a separate decision, not a deposit or vanilla Inventory receipt.
                due=55
                key=f'{p.trip}:SERVICE_DUE'
                if now==due and key not in self.occurrence:
                    self.occurrence.add(key)
                    self.ledger[key]=17
            if now==22:
                for x in (10,11,12):
                    self.pending_world.setdefault(f'block:{x}',{'revision':1, 'phase':'PENDING_PHYSICAL', 'effect_id':f'build:{x}'})
    def digest(self):
        obj={'tick':self.tick,'persons':sorted((p.pid,p.uuid,p.trip,p.state) for p in self.persons.values()),
             'occurrence':sorted(self.occurrence),'ledger':sorted(self.ledger.items()),
             'pending':sorted((k,v['revision'],v['phase'],v['effect_id']) for k,v in self.pending_world.items())}
        return hashlib.sha256(json.dumps(obj,sort_keys=True).encode()).hexdigest()

@dataclass(frozen=True)
class BodyRecord:
    pid: str
    uuid: str
    generation: int
    chunk: int

class PhysicalAdapter:
    def __init__(self,domain):
        self.domain=domain
        self.chunk_loaded={1:True,2:True}
        self.observer={1:True,2:True}
        self.visible_active={}  # keyed by PersonId, NOT by old chunk coordinate
        self.dormant=[]
        self.rejected_stale=0
        self.bad_writes=0
        self.receipt_ids=set()
        self.materializations=0
        for p in domain.persons.values():
            self.visible_active[p.pid]=BodyRecord(p.pid,p.uuid,p.generation,1)
    def unload(self,chunk):
        self.chunk_loaded[chunk]=False
        self.observer[chunk]=False
        for pid,old in list(self.visible_active.items()):
            if old.chunk==chunk:
                self.dormant.append(old)
                del self.visible_active[pid]
    def set_mode(self,chunk,loaded,visible):
        if not loaded and self.chunk_loaded[chunk]:self.unload(chunk)
        elif loaded:self.chunk_loaded[chunk]=True
        self.observer[chunk]=visible if loaded else False
    def reconcile_person(self,pid,target_chunk):
        p=self.domain.persons[pid]
        if not self.chunk_loaded[target_chunk]:return 'WAIT_UNLOADED'
        current=self.visible_active.get(pid)
        if current is not None:
            assert current.uuid==p.uuid and current.generation==p.generation
            return 'ALREADY_BOUND'
        # In a real mod, old same-UUID bodies must be checked against chunk-backed
        # NBT before any replacement; model rejects stale generation records.
        p.generation+=1
        self.visible_active[pid]=BodyRecord(pid,p.uuid,p.generation,target_chunk)
        self.materializations+=1
        return 'BOUND_ONE'
    def present_stale(self,rec):
        p=self.domain.persons[rec.pid]
        if rec.generation < p.generation:
            self.rejected_stale+=1
            return 'QUARANTINED_STALE_BODY'
        if rec.pid in self.visible_active:
            self.rejected_stale+=1
            return 'REJECTED_DUPLICATE_BODY'
        self.visible_active[rec.pid]=rec
        return 'RESTORED'
    def physical_block_write(self,effect,chunk):
        if not self.chunk_loaded[chunk]:return 'PENDING_UNLOADED'
        if self.observer[chunk] and not self.chunk_loaded[chunk]:raise AssertionError('impossible')
        if effect['effect_id'] in self.receipt_ids:return 'ALREADY_RECEIPTED'
        self.receipt_ids.add(effect['effect_id'])
        return 'RECEIPTED'
    def cabin_projection(self,required_chunks,players_present=False):
        if not all(self.chunk_loaded[c] for c in required_chunks):
            return 'SAFE_HOLD_PARTIAL_LOADED' if any(self.chunk_loaded[c] for c in required_chunks) or players_present else 'HEADLESS_DOMAIN_ONLY'
        return 'MATERIALIZE_AFTER_SAFETY_READBACK'
    def assert_safe(self):
        assert len(set(self.visible_active))==len(self.visible_active)
        assert len({body.uuid for body in self.visible_active.values()})==len(self.visible_active)
        for pid,b in self.visible_active.items():
            assert b.pid==pid and b.uuid==self.domain.persons[pid].uuid

checks=0
seeds=120
for seed in range(seeds):
    ids=[(f'person-{seed}-{i}',f'villager-uuid-{seed}-{i}',f'trip-{seed}-{i}') for i in range(4)]
    traces={}
    for mode in ('rendered','not_rendered','unloaded','two_unloads'):
        d=Domain({pid:Person(pid,uuid,trip) for pid,uuid,trip in ids})
        a=PhysicalAdapter(d)
        for tick in range(1,81):
            if mode=='not_rendered':a.set_mode(1,True,False)
            if mode=='unloaded':
                if tick==11:a.unload(1)
                if tick==65:a.set_mode(1,True,True)
            if mode=='two_unloads':
                if tick==9:a.unload(1)
                if tick==27:a.set_mode(1,True,False)
                if tick==36:a.unload(1)
                if tick==69:a.set_mode(1,True,True)
            d.advance(tick)
            if tick in (23,24,49) and mode in ('unloaded','two_unloads') and not a.chunk_loaded[1]:
                for eff in d.pending_world.values():
                    assert a.physical_block_write(eff,1)=='PENDING_UNLOADED';checks+=1
            if tick in (65,70,79) and a.chunk_loaded[1]:
                for pid,_,_ in ids:a.reconcile_person(pid,1)
            a.assert_safe();checks+=1
        # Old bodies may reappear when the previously unloaded chunk is loaded.
        # Their stale binding must not revive a second active PersonId/UUID.
        for b in a.dormant:
            a.present_stale(b);a.assert_safe();checks+=1
        traces[mode]=d.digest()
        assert len(d.ledger)==4 and len(d.occurrence)==24 and len(d.pending_world)==3
        checks+=1
    assert len(set(traces.values()))==1,(seed,traces)
    checks+=1

# Partial shaft: no half-cabin writes and no headless dismissal while visible.
d=Domain({'p':Person('p','u','trip')});a=PhysicalAdapter(d)
a.unload(2)
assert a.cabin_projection((1,2))=='SAFE_HOLD_PARTIAL_LOADED';checks+=1
a.unload(1)
assert a.cabin_projection((1,2))=='HEADLESS_DOMAIN_ONLY';checks+=1
assert a.cabin_projection((1,2),players_present=True)=='SAFE_HOLD_PARTIAL_LOADED';checks+=1
a.set_mode(1,True,False);a.set_mode(2,True,False)
assert a.cabin_projection((1,2))=='MATERIALIZE_AFTER_SAFETY_READBACK';checks+=1

# A written state must not be confused with a proposed physical intent.
effect={'effect_id':'unique-42'}
a.unload(1)
assert a.physical_block_write(effect,1)=='PENDING_UNLOADED';checks+=1
assert 'unique-42' not in a.receipt_ids;checks+=1
a.set_mode(1,True,True)
assert a.physical_block_write(effect,1)=='RECEIPTED';checks+=1
assert a.physical_block_write(effect,1)=='ALREADY_RECEIPTED';checks+=1

# One tower's local blocked physical step cannot block the other tower's logical service.
x=Domain({'A':Person('A','a','ta'),'B':Person('B','b','tb')});x.advance(70)
assert len(x.ledger)==2 and len(x.pending_world)==3;checks+=1

print(f'MODEL_PASS: {checks} safety/parity assertions, {seeds} deterministic seeds, 4 visibility patterns; '
      'real Minecraft unload=NOT_RUN, physical entity binding and headless cabin integration=NOT_RUN')
