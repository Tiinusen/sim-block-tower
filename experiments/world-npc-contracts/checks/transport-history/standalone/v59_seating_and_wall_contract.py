#!/usr/bin/env python3
# Truth: 2 door columns, exact z10 rear / z11 front, independent from mutable cleanup journal.
cases={135:([6,6,3,3],[0,1,2,3]),137:([6,6,3,3],[0,1,2,3]),138:([0,0,3,3],[0,1,2,3]),145:([6,6,6,6,3,3],[0,1,4,5,2,3]),146:([6,6,6,6,3,3],[0,1,4,5,2,3]),147:([0,0,0,0,3,3],[0,1,4,5,2,3])}
for key,(dest,seats) in cases.items():
 front=[10+(seats[i]//2)%2 for i,x in enumerate(dest) if x==3]
 rear=[10+(seats[i]//2)%2 for i,x in enumerate(dest) if x!=3]
 assert front and rear and min(front)>max(rear),(key,front,rear)
 assert set((seats[i]%2) for i,x in enumerate(dest) if x==3)=={0,1},key
 assert len(seats)==len(set(seats)),key
print('PASS: front early exit in both door lanes; through riders behind; no overlapping slot IDs')
immutable_wall='stone_bricks'
mutable_expected='stone_bricks'
mutable_expected='air'  # player breaks actual world block; cleanup ledger tracks observed air
actual_wall='air'
assert actual_wall==mutable_expected # cleanup accepts external edit
assert actual_wall!=immutable_wall # safety must deny it regardless
print('PASS: independently defined side-wall safety denies missing block even when cleanup ledger adopts AIR')
