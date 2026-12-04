#!/usr/bin/env python3
"""D1/G-U0 DESIGN COUNTERMODEL. No Minecraft or NeoForge calls.

Shows that: (i) physical-first safely preserves world ownership but does NOT
preserve new-room revenue on same ticks, (ii) preexisting commissions continue
headless, (iii) naive virtual commissioned on an unverified cell may later
conflict with world state. All results are scoped to this small state model.
"""
from dataclasses import dataclass, field
from copy import deepcopy

checks = 0

def check(test, cond):
    global checks
    assert cond, test
    checks += 1

@dataclass
class Cell:
    key: str
    actual: str = 'air'
    owner: str = 'Tower-A'
    generation: int = 1
    world_writes: int = 0

@dataclass
class Work:
    task_id: str
    plan_rev: int
    desired: dict
    logical_progress: int = 0
    pending: set = field(default_factory=set)
    receipts: set = field(default_factory=set)
    commissioned: bool = False
    phase: str = 'PLANNED'
    credited_occurrences: set = field(default_factory=set)

    def advance_work(self, tick):
        if tick == 30:
            self.logical_progress = 100
            self.pending = {f'{self.task_id}:{k}:rev{self.plan_rev}' for k in self.desired}
            self.phase = 'PENDING_PHYSICAL'

    def commission_if_ready(self):
        if self.logical_progress == 100 and len(self.receipts) == len(self.desired):
            self.commissioned = True
            self.phase = 'ROOM_COMMISSIONED'

    def accrue_revenue(self, tick):
        if tick in (40, 50, 60, 70) and self.commissioned:
            self.credited_occurrences.add(f'{self.task_id}:rent:{tick}')


def reconcile(work, cells, readiness):
    for key, after in work.desired.items():
        op = f'{work.task_id}:{key}:rev{work.plan_rev}'
        if key not in readiness:
            continue
        cell = cells[key]
        if cell.actual not in ('air', after):
            work.phase = 'CONFLICT'; return 'CONFLICT_FOREIGN_BLOCK'
        if op in work.receipts:
            continue
        if cell.actual == 'air':
            cell.actual = after
            cell.world_writes += 1
        work.receipts.add(op)
        work.pending.discard(op)
    work.commission_if_ready()
    return work.phase


def drive(start_loaded, load_at=80, foreign=False):
    work = Work('room-7', 1, {'chunk-1/cell-A':'stone','chunk-2/cell-B':'glass'})
    cells = {k:Cell(k) for k in work.desired}
    for tick in range(1,81):
        work.advance_work(tick)
        if work.logical_progress == 100:
            ready = set(cells) if start_loaded or tick>=load_at else set()
            if foreign and tick==70:
                cells['chunk-1/cell-A'].actual = 'obsidian'
            if ready and not work.commissioned and work.phase!='CONFLICT':
                reconcile(work,cells,ready)
        work.accrue_revenue(tick)
    return work,cells

loaded,loaded_cells = drive(True)
headless,headless_cells = drive(False)
check('same logical progress',loaded.logical_progress==headless.logical_progress==100)
check('same stable task + revision',loaded.task_id==headless.task_id and loaded.plan_rev==headless.plan_rev)
check('loaded commissioned',loaded.commissioned)
check('headless commissioned after safe rejoin',headless.commissioned)
check('physical convergence after rejoin',[(k,c.actual) for k,c in loaded_cells.items()]==[(k,c.actual) for k,c in headless_cells.items()])
check('one write per cell',all(c.world_writes==1 for c in headless_cells.values()))
check('loaded and unloaded revenue NOT equal during absence',len(loaded.credited_occurrences)==4 and len(headless.credited_occurrences)==0)
print('COUNTEREXAMPLE_G-U0: identical logical work progress & final physical blocks, but 4 vs 0 revenue occurrences while unchunked; construction parity is NOT full economic parity.')

# Already commissioned rooms should operate regardless of chunk observation.
existing_loaded = Work('old-room',1,{})
existing_unloaded= Work('old-room',1,{})
for w in (existing_loaded,existing_unloaded):w.commissioned=True
for tick in range(40,71,10):
    existing_loaded.accrue_revenue(tick)
    existing_unloaded.accrue_revenue(tick)
check('preexisting rooms offscreen keep identical revenue',existing_loaded.credited_occurrences==existing_unloaded.credited_occurrences)

# Simulated naive alternative: commission based on cached planned state, then
# a foreign physical block is encountered on rejoin. Earlier revenue cannot be
# justified by a later block readback without an explicit compensation policy.
virtual=Work('virtual-room',1,{'chunk-1/cell-A':'stone'})
virtual.advance_work(30)
virtual.commissioned=True  # intentionally UNVERIFIED virtual shortcut
for tick in (40,50,60):virtual.accrue_revenue(tick)
world={'chunk-1/cell-A':Cell('chunk-1/cell-A',actual='obsidian')}
result=reconcile(virtual,world,set(world))
check('foreign edit remains intact',world['chunk-1/cell-A'].actual=='obsidian')
check('unverified virtual commission had already accrued revenue',result=='CONFLICT_FOREIGN_BLOCK' and len(virtual.credited_occurrences)==3)
print('COUNTEREXAMPLE_G-U0_VIRTUAL: proposed virtual commissioning yields 3 revenue events despite conflicting real block on rejoin; requires explicit authority, detection and compensation policy, not automatic PASS.')

# A partially ready multichunk room can complete only after every cell is verified.
partial=Work('partial-room',1,{'chunk-1/cell-A':'stone','chunk-2/cell-B':'glass'})
partial.advance_work(30)
cell_map={k:Cell(k) for k in partial.desired}
reconcile(partial,cell_map,{'chunk-1/cell-A'})
check('partial shaft/room not falsely commissioned',partial.phase=='PENDING_PHYSICAL' and not partial.commissioned and len(partial.receipts)==1)
reconcile(partial,cell_map,set(cell_map))
check('all verified rooms can commission',partial.commissioned and len(partial.receipts)==2)
old_writes=sum(c.world_writes for c in cell_map.values())
reconcile(partial,cell_map,set(cell_map))
check('rejoin replay idempotent',sum(c.world_writes for c in cell_map.values())==old_writes)

# Restart from a waiting snapshot does not invent a physical receipt.
waiting=Work('waiting-room',2,{'chunk-1/cell-A':'stone'})
waiting.advance_work(30)
restored=deepcopy(waiting)
check('restore keeps pending and no receipt',restored.pending==waiting.pending and len(restored.receipts)==0 and not restored.commissioned)

# A later plan must fence any earlier pending world op.
new_plan=Work('new-room',3,{'chunk-1/cell-A':'glass'})
check('expected plan revision changes operation key',next(iter(new_plan.desired)) in waiting.desired and f'{waiting.task_id}:chunk-1/cell-A:rev2'!=f'{new_plan.task_id}:chunk-1/cell-A:rev3')

# Independent tower is unaffected by locally pending construction.
other_tower=Work('already-running-tower-B',1,{})
other_tower.commissioned=True
for tick in range(40,71,10):other_tower.accrue_revenue(tick)
check('other tower works despite Tower A pending',len(other_tower.credited_occurrences)==4 and not waiting.commissioned)

print(f'DESIGN_MODEL_PASS: {checks} limited invariants; MC_UNCHUNK_TEST=NOT_RUN; no new full D1 gameplay rule selected.')
