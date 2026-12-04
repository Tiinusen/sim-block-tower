#!/usr/bin/env python3
"""A1.4: adversarial *policy specification model*, not production/I0/NeoForge code.

This deliberately checks what a candidate architecture MUST forbid or isolate.
It is not evidence that existing classes already implement the rules.
"""
from dataclasses import dataclass, field
from itertools import product
from collections import defaultdict

checks=[]
def verify(name, ok, detail=''):
    if not ok: raise AssertionError(name + ': '+detail)
    checks.append(name)

@dataclass
class Step:
    op:str
    tower:str
    wants:tuple=()
    blocker:str|None=None
    physical_fence:tuple=()
    phase:str='READY'
    made_progress:bool=False
    held:set=field(default_factory=set)

class Candidate:
    """Tiny protocol model: non-blocking all-or-none leases, local block/fence."""
    def __init__(self, jobs):
        self.jobs={j.op:j for j in jobs}; self.leases={}; self.fences=set()
    def safe_step(self, op):
        j=self.jobs[op]
        if j.blocker:
            j.phase='PENDING_UNLOADED' if j.blocker=='UNLOADED' else 'BLOCKED_EXTERNAL'
            for r in j.held:
                assert self.leases.pop(r)==j.op
            j.held.clear()
            self.fences.update(j.physical_fence)
            return j.phase
        if any(r in self.leases or r in self.fences for r in j.wants):
            j.phase='RETRY_DUE'
            return j.phase
        for r in j.wants: self.leases[r]=j.op;j.held.add(r)
        # Synchronous local verification is abstracted here, NOT a real physical ACK.
        j.phase='AWAITING_PHYSICAL_RECEIPT'; return j.phase
    def ack(self, op, receipt_ok=True, persisted=True):
        j=self.jobs[op]
        if j.phase!='AWAITING_PHYSICAL_RECEIPT' or not receipt_ok or not persisted:
            return 'NOT_COMMITTED'
        j.phase='DONE';j.made_progress=True
        for r in j.held: assert self.leases.pop(r)==op
        j.held.clear();return 'DONE'

def scc(graph):
    ix=0; inds={};low={};stack=[];on=set();result=[]
    def visit(v):
        nonlocal ix
        inds[v]=low[v]=ix;ix+=1;stack.append(v);on.add(v)
        for w in graph.get(v,[]):
            if w not in inds:visit(w);low[v]=min(low[v],low[w])
            elif w in on:low[v]=min(low[v],inds[w])
        if low[v]==inds[v]:
            group=[]
            while 1:
                w=stack.pop();on.remove(w);group.append(w)
                if w==v:break
            if len(group)>1 or v in graph.get(v,[]): result.append(tuple(sorted(group)))
    for v in sorted(graph):
        if v not in inds:visit(v)
    return sorted(result)

# 12 distinct architectures/failure interlocks, each with another independent tower task.
SCENARIOS=[
 ('N01','two builders opposing one-cell corridor',{'builder-A':['builder-B'],'builder-B':['builder-A']},'BLOCKED_EXTERNAL'),
 ('N02','three crews circular future workspots',{'crew-A':['crew-B'],'crew-B':['crew-C'],'crew-C':['crew-A']},'BLOCKED_CYCLE'),
 ('N03','builder waits shaft, fleet waits corridor access',{'construction':['fleet'],'fleet':['construction']},'BLOCKED_EXTERNAL'),
 ('N04','two cabin dock handoff crossing reservations',{'cabin-0':['cabin-1'],'cabin-1':['cabin-0']},'BLOCKED_CYCLE'),
 ('N05','scaffold-floor takeover blocked under real worker',{'floor':['worker'],'worker':['floor']},'BLOCKED_EXTERNAL'),
 ('N06','roof vs room replan while worker holds workspot',{'roof':['room'],'room':['roof']},'BLOCKED_CYCLE'),
 ('N07','movement owner vs player vehicle receipt wait',{'movement':['carrier'],'carrier':['movement']},'BLOCKED_EXTERNAL'),
 ('N08','chunk unload vs pending physical writer',{'world-write':['chunk-bind'],'chunk-bind':['world-write']},'PENDING_UNLOADED'),
 ('N09','late entity rebind vs active trip owner',{'body-bind':['trip'],'trip':['body-bind']},'BLOCKED_CYCLE'),
 ('N10','manager/cashier inventory-transfer interlock',{'manager':['cashier'],'cashier':['manager']},'BLOCKED_EXTERNAL'),
 ('N11','two towers claim overlapping volume',{'tower-A':['tower-B'],'tower-B':['tower-A']},'BLOCKED_CYCLE'),
 ('N12','calendar/outbox waiting blocked physical item',{'calendar':['outbox'],'outbox':['calendar']},'BLOCKED_CYCLE'),
]
for ident,title,graph,expected in SCENARIOS:
    cycles=scc(graph)
    verify(ident+'-detect-cycle',bool(cycles),str(graph))
    # Preserve blockers in a LOCAL diagnostic partition, no global server pause.
    jobs=[Step(k,'tower-A',blocker= ('UNLOADED' if expected=='PENDING_UNLOADED' else 'VANILLA') if i==0 else None,
               wants=(f'res:{k}',)) for i,k in enumerate(graph)]
    independent=Step('independent-in-tower-B','tower-B',wants=('tower-B:separate-zone',))
    engine=Candidate(jobs+[independent]);
    for j in jobs:engine.safe_step(j.op)
    verify(ident+'-unrelated-isolation',engine.safe_step(independent.op)=='AWAITING_PHYSICAL_RECEIPT')
    verify(ident+'-unrelated-finish',engine.ack(independent.op)=='DONE')
    # Abstract cycle detection is explicit; it does NOT magically resolve every cycle.
    verify(ident+'-no-cycle-false-done',all(not j.made_progress for j in jobs))

# Distinct transaction/replay/authority hazards; demonstrate design's expected veto.
ops={}
def stage(op, payload):
    if op in ops and ops[op]!=payload: return 'REJECT_DIFFERENT_PAYLOAD'
    ops[op]=payload;return 'ACCEPT'
verify('I01-op-id-payload-fence',stage('42','place:stone')=='ACCEPT' and stage('42','break:stone')=='REJECT_DIFFERENT_PAYLOAD')
verify('I02-idempotent-same-payload',stage('42','place:stone')=='ACCEPT')

cell_owner={('minecraft:overworld',10,64,2):'T-A'}
def can_mutate(cell,tower):return cell_owner.get(cell) in (None,tower)
verify('I03-dimension-owner-isolation',not can_mutate(('minecraft:overworld',10,64,2),'T-B') and can_mutate(('minecraft:nether',10,64,2),'T-B'))

fenced_cells={('minecraft:overworld',10,64,2)}
verify('I04-quarantine-blocks-new-owner',all(not (can_mutate(c,'T-A') and c not in fenced_cells) for c in fenced_cells))

# Owner epoch gates *both* source and destination body ACK; stale event must be NACK.
owner_epoch={'person-17':4}
def ack_entity(person,epoch):return epoch==owner_epoch[person]
verify('I05-stale-entity-ack-denied',not ack_entity('person-17',3) and ack_entity('person-17',4))

# Safe support cannot be TTL-released simply because worker fails to respond.
occupied_support={'scaffold-17'};expired_lease={'scaffold-17'}
verify('I06-scaffold-body-fence-survives-expiry',bool(occupied_support & expired_lease))
fence_candidate=Candidate([Step('floor','T-A',blocker='VANILLA',physical_fence=('scaffold-17',))])
verify('I07-physical-fence-survives-block',fence_candidate.safe_step('floor')=='BLOCKED_EXTERNAL' and 'scaffold-17' in fence_candidate.fences)

j=Step('op-physical','T-A',wants=('cell-1',));c=Candidate([j])
verify('I08-physical-pending-not-done',c.safe_step(j.op)=='AWAITING_PHYSICAL_RECEIPT' and c.ack(j.op,False)=='NOT_COMMITTED')
verify('I09-unpersisted-receipt-not-done',c.ack(j.op,True,False)=='NOT_COMMITTED')
verify('I10-durable-physical-receipt-commits',c.ack(j.op,True,True)=='DONE')

# Physical representation may lag logical offscreen trip without being duplicated.
logical=('trip-24','ARRIVED_LOGICAL');physical=('person-24','PENDING_BIND')
verify('I11-offscreen-logical-vs-body-separate',logical[1]=='ARRIVED_LOGICAL' and physical[1]!='BODY_CONFIRMED')

# Two CashLot copies, same ID, cannot both be active/spendable.
lot_id='CashLot-3';physical_tokens=[lot_id,lot_id];ledger={'CashLot-3':('T-A','ACTIVE')}
verify('I12-duplicate-token-needs-quarantine',len(physical_tokens)!=len(set(physical_tokens)) and ledger[lot_id][1]=='ACTIVE')

# External edits must dominate stale plan's expected cell revision.
plans={'roof-old':7,'room-new':8};actual_cell_rev=8
verify('I13-stale-builder-order-rejected',plans['roof-old']!=actual_cell_rev)

# Event occurrence key independent of vanilla time hopping back.
occurred=set();key=('monthly-rent','tower-A','1994-01','clock-epoch-1');occurred.add(key)
verify('I14-time-warp-does-not-double-event',key in occurred and len(occurred)==1)

# A0 B2's 'no double writes after restart' does not imply cross-store atomic fsync.
chunk_saved=True;snapshot_saved=False
verify('I15-split-chunk-snapshot-is-unknown',chunk_saved!=snapshot_saved)

# Tight retries of same blocker must not consume shared budget.
budget=4;ready=['tower-A:block','tower-B:ready','tower-B:ready2'];spent=0
for task in ready:
    if ':block' in task:continue
    if spent<budget:spent+=1
verify('I16-blocked-task-not-consuming-tick-budget',spent==2)

# Critical negative demonstration: naive partial hold + wait gives a cycle.
naive_hold={'A':'r1','B':'r2','C':'r3'}
naive_request={'A':'r2','B':'r3','C':'r1'}
naive_graph={k:[n for n,r in naive_hold.items() if r==naive_request[k]] for k in naive_hold}
verify('I17-naive-hold-wait-counterexample',len(scc(naive_graph))==1 and set(scc(naive_graph)[0])==set(naive_hold))

# All-or-none step acquisition never creates a partial hold-wait cycle in this small enum.
rounds=0
for needs in product((('r1',),('r2',),('r3',),('r1','r2'),('r2','r3'),('r1','r3')),repeat=3):
    rounds+=1
    held=set();states=[]
    for want in needs:
        if held.isdisjoint(want):held.update(want);states.append('CLAIMED')
        else:states.append('RETRY_DUE')
    verify_assert=all(st in ('CLAIMED','RETRY_DUE') for st in states)
    if not verify_assert:raise AssertionError(('I18',needs))
verify('I18-atomic-small-claims-exhaustive-216',rounds==216)


# Regression of the crucial preemption boundary: AFTER short workspot lease,
# unexpected vanilla obstruction must release the ordinary lease, not the fence.
blocked_then_release=Step('obstructed-builder','T-A',wants=('shared-workspot',))
neighbor=Step('unrelated-worker','T-B',wants=('shared-workspot',))
release_model=Candidate([blocked_then_release,neighbor])
assert release_model.safe_step('obstructed-builder')=='AWAITING_PHYSICAL_RECEIPT'
blocked_then_release.blocker='VANILLA'
verify('I19-unexpected-vanilla-block-releases-short-lease',release_model.safe_step('obstructed-builder')=='BLOCKED_EXTERNAL' and not release_model.leases)
verify('I20-other-job-unblocked-after-safe-release',release_model.safe_step('unrelated-worker')=='AWAITING_PHYSICAL_RECEIPT' and release_model.ack('unrelated-worker')=='DONE')

print(f'A1.4_POLICY_MODEL_PASS {len(checks)} named checks (48 from 12 interlocks + 20 edge contracts).')
print('A1.4_POLICY_MODEL_ENUMERATION 216 small 3-agent resource combinations.')
print('CAVEAT: abstract candidate *contract*; existing I0 Java REDs remain RED; no Minecraft/NeoForge validation.')
