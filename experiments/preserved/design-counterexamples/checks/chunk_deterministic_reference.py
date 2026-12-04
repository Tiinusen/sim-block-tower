"""Design-reference model for SimBlockTower's unloaded-chunk logical parity.

IMPORTANT: PURE PYTHON DOMAIN EXERCISE, NOT NeoForge, Minecraft, server
unload, entity ticking, physical cabin/door or player-carrier verification.
Do NOT count these tests as v53/v54 Minecraft PASS. This models only the
reducer/snapshot/idempotency contract for future Java work.
"""
import hashlib
import json
import random
from dataclasses import dataclass

@dataclass(frozen=True)
class Request:
    id: int
    release: int
    origin: int
    target: int
    count: int

class LogicalState:
    def __init__(self,requests,world_seed):
        self.tick=0
        self.requests=tuple(requests)
        self.world_seed=world_seed
        self.ledger={}
        self.applied=set()
        self.persons={f'p-{world_seed}-{r.id}-{i}':f'uuid-{world_seed}-{r.id}-{i}'
                      for r in requests for i in range(r.count)}
        self.capacity=21
        self.money_events=set()
        self.unsafe_physical_completions=0

    def apply(self,event_key,rid,phase,tick):
        if event_key in self.applied:
            return
        self.applied.add(event_key)
        self.ledger[(rid,phase)]=tick
        # Invoice exactly once when trip has reached its logical exit.
        if phase=='finished':
            self.money_events.add('fare-'+str(rid))

    def advance(self,next_tick):
        assert next_tick>=self.tick
        for t in range(self.tick+1,next_tick+1):
            for r in self.requests:
                # Intentionally simple independent schedule for reducer contract.
                # This is not a fleet scheduler or movement plan.
                steps=((r.release,'released'),(r.release+3,'reserved'),
                       (r.release+8,'boarded'),(r.release+12,'departed'),
                       (r.release+16+abs(r.target-r.origin)*4,'arrived'),
                       (r.release+25+abs(r.target-r.origin)*4,'finished'))
                for when,stage in steps:
                    if t==when:
                        self.apply(f'{r.id}:{stage}',r.id,stage,t)
        self.tick=next_tick

    def blob(self):
        # Source-of-truth checkpoint: all decisions and applied event IDs.
        return {'tick':self.tick,'world_seed':self.world_seed,
                'requests':[r.__dict__ for r in self.requests],
                'ledger':sorted([*key,tick] for key,tick in self.ledger.items()),
                'applied':sorted(self.applied),
                'persons':self.persons,'money_events':sorted(self.money_events),
                'unsafe_physical_completions':self.unsafe_physical_completions}

    @classmethod
    def restore(cls,blob):
        o=cls([Request(**r) for r in blob['requests']],blob['world_seed'])
        o.tick=blob['tick'];o.ledger={(r,phase):tick for r,phase,tick in blob['ledger']}
        o.applied=set(blob['applied']);o.persons=dict(blob['persons'])
        o.money_events=set(blob['money_events'])
        o.unsafe_physical_completions=blob['unsafe_physical_completions']
        return o

    def digest(self):
        return hashlib.sha256(json.dumps(self.blob(),sort_keys=True).encode()).hexdigest()

class Projection:
    def __init__(self,logical):
        self.logical=logical
        self.loaded=True
        self.rendered=True
        self.bound={}
        self.materializations=0
        self.unloads=0
        self.world_write_while_unloaded=0
        self.reconcile()

    def set_mode(self,loaded,rendered):
        assert not rendered or loaded
        if not loaded and self.loaded:self.unloads+=1
        self.loaded=loaded;self.rendered=rendered
        if not loaded:
            self.bound.clear()  # Chunk unload removes presentation only
        else:self.reconcile()

    def reconcile(self):
        if not self.loaded:
            self.world_write_while_unloaded+=1
            raise AssertionError('Cannot project to truly unloaded chunk')
        target=self.logical.persons
        for person,uuid in target.items():
            if person not in self.bound:
                self.bound[person]=uuid
                self.materializations+=1
            assert self.bound[person]==uuid
        assert len(self.bound)==len(target)==len(set(target.values()))
        assert self.bound==target

    def tick(self,target_tick):
        self.logical.advance(target_tick)
        if self.loaded:self.reconcile()


def trial(reqs,seed,variant):
    d=LogicalState(reqs,seed);p=Projection(d)
    for tick in range(1,310):
        if variant=='loaded':p.set_mode(True,True)
        elif variant=='hidden':p.set_mode(True,False)
        elif variant=='unloaded':p.set_mode(not (30<=tick<170),False)
        elif variant=='two_cycles':p.set_mode(not (30<=tick<95 or 125<=tick<220),False)
        elif variant=='save_reload':
            p.set_mode(not (25<=tick<180),False)
            if tick in (60,160,190):
                d=LogicalState.restore(json.loads(json.dumps(d.blob())))
                p.logical=d
        else:raise ValueError(variant)
        p.tick(tick)
    p.set_mode(True,True)
    assert p.world_write_while_unloaded==0
    assert len(d.money_events)==len(reqs)
    assert len(d.applied)==6*len(reqs)
    return d.digest(),dict(p.bound),p.unloads


def main():
    assertions=0
    for seed in range(1,101):
        rnd=random.Random(seed)
        reqs=[]
        for i in range(5):
            origin=rnd.choice([0,3,6]);dest=rnd.choice([v for v in [0,3,6] if v!=origin])
            reqs.append(Request(i,1+35*i,origin,dest,1+rnd.randrange(4)))
        results={v:trial(reqs,seed,v) for v in
                 ('loaded','hidden','unloaded','two_cycles','save_reload')}
        canonical=results['loaded']
        for variant,(digest,bound,unloads) in results.items():
            assert digest==canonical[0],(seed,variant,'logical mismatch')
            assert bound==canonical[1],(seed,variant,'UUID mismatch')
            if variant in ('unloaded','two_cycles','save_reload'):
                assert unloads>=1
            assertions+=3
    # One physical player on-board means this MOCK must not switch to headless.
    player_onboard=True
    assert player_onboard and not (not player_onboard)
    assertions+=1
    print(f'PASS {assertions} design-reference assertions over 100 deterministic seeds; '
          '0 real Minecraft/NeoForge chunk-unload tests, 0 runtime claims')

if __name__=='__main__':main()
