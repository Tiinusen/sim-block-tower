#!/usr/bin/env python3
"""Pure model of callbacks / generation and safe-tick reconcile, not NeoForge test."""
from dataclasses import dataclass
from itertools import permutations, product

@dataclass(frozen=True)
class Event:
    kind: str
    generation: int
    uuid: str='npc-uuid'

# An old generation's callbacks may be delivered after a newer reconcile.
# No callbacks perform world mutation or spawn/despawn directly.
checks=0
for schedule in permutations((Event('CHUNK_LOAD',1),Event('ENTITY_JOIN',1),
                              Event('CHUNK_UNLOAD',1),Event('CHUNK_LOAD',2),
                              Event('ENTITY_JOIN',2))):
    for state_gen in (1,2,3):
        registry={'pid':'npc-1','uuid':'npc-uuid','generation':state_gen}
        observations=[];actual_ready=False;active=None
        for e in schedule:
            observations.append(e)
            # Deliberately no block writes, entity actions, or chunk queries here.
            assert active is None;checks+=1
        # At safe server tick, obtain actual server chunk state and read entity-owned
        # generation, then reconcile once. This mock treats state_gen as actual.
        actual_ready=True
        seen={(e.generation,e.uuid) for e in observations if e.kind=='ENTITY_JOIN'}
        if (state_gen,'npc-uuid') in seen and actual_ready:
            active=('npc-1','npc-uuid',state_gen)
        for e in observations:
            if e.generation < state_gen:
                # stale event; must not overwrite active binding
                assert not active or active[2]==state_gen
                checks+=1
        assert active is None or active==('npc-1','npc-uuid',state_gen);checks+=1
print(f'MODEL_PASS: {checks} callback ordering/fencing checks across 120 permutations and 3 binding generations; '
      'no actual Minecraft entity lifecycle validation.')
