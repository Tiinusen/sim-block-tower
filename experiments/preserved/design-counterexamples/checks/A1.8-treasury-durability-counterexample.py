#!/usr/bin/env python3
"""A1.8 DESIGN ANALYSIS, not a Minecraft/NeoForge test or production code.

Models a 1-coin withdrawal across independent authoritative record (R),
BlockEntity (B), player inventory (P), write-ahead-fence (W), and outbox (O).
Every surface can persist its old or new generation independently.

Shows why local (Record+BE) equality cannot safely imply that unknown
external inventories were unchanged after a crash. Then tests a fail-closed
policy *conditional on* a truly durable write-ahead fence preceding physical
transfer. It never asserts that Minecraft supplies such durability.
"""
from itertools import product

states = list(product((0, 1), repeat=5)) # R,B,P,W,O old/new generations
# Old treasury=3, player=0; after withdrawal treasury=2, player=1.
# No per-item duplicates until physical state old/new cross-save.
unsafe_naive = []
indistinguishable = []
feasible_under_durable_wal = []
class_counts = {'READY_OLD': 0, 'READY_NEW': 0, 'PENDING_ALERT': 0, 'HOLD_RECONCILIATION': 0}
for R, B, P, W, O in states:
    chest_coins = 3 - B
    player_coins = P
    physical_total = chest_coins + player_coins
    assert physical_total in (2,3,4)
    # Flawed local-only policy: BE and Record match so release the treasury.
    naive_open = R == B and W == R
    if naive_open and physical_total > 3:
        unsafe_naive.append((R,B,P,W,O))
    # Distinguishable? Local treasury sees only R,B,W,O, never every player file.
    if (R,B,W,O) == (0,0,0,0) and P == 1:
        indistinguishable.append((R,B,P,W,O))
    # Strong WAL precondition: no changed ANY durable effect before W=1.
    # This assumption REQUIRES a proven durable fence, not merely setDirty().
    if (R or B or P or O) and not W:
        continue
    feasible_under_durable_wal.append((R,B,P,W,O))
    if (R,B,P,W,O) == (0,0,0,0,0):
        decision='READY_OLD'
    elif (R,B,P,W,O)==(1,1,1,1,1):
        decision='READY_NEW'
    elif (R,B,P,W,O)==(1,1,1,1,0):
        # Real withdrawal committed; alarm outbox still needs idempotent delivery.
        decision='PENDING_ALERT'
    else:
        decision='HOLD_RECONCILIATION'
    class_counts[decision]+=1
    if decision in ('READY_NEW','PENDING_ALERT'):
        assert physical_total == 3 and R==B==P==W==1
    elif decision == 'READY_OLD':
        assert physical_total==3 and R==B==P==W==O==0
    else:
        # A held treasury is NOT permission to spend old BE stacks or mint.
        pass
assert unsafe_naive, 'Expected to find an unsafe local-only protocol'
assert indistinguishable, 'Expected lost-intent/new-player counterexample'
assert len(states)==32
assert sum(class_counts.values())==len(feasible_under_durable_wal)
print('COUNTEREXAMPLE local-only release: R=old B=old P=new W=old O=old;',
      'treasury appears unchanged while player has +1, physical total=4')
print('NECESSARY_PRECONDITION: true durable WAL fence before external player transfer;',
      'Minecraft setDirty()/normal Save&Quit do NOT establish this by themselves')
print('DESIGN_MODEL_PASS: all',len(states),'independent five-surface save combinations inspected;')
print('under STRONG UNVERIFIED durable-WAL assumption:',len(feasible_under_durable_wal),
      'possible states, fail-closed statuses=',class_counts)
print('NO_RUNTIME_PASS; NO_PROOF_OF_ATOMIC_DISK_COMMIT; counterexample remains open until adapter proof.')
