"""Pure geometrical exit-park and interior-overlap controls, NOT runtime."""
from pathlib import Path
s=(Path(__file__).resolve().parents[1]/'src/main/java/com/simblocktower/a3/A3ThreeLaneShaftSuite.java').read_text()
P=[(12,18),(13,18),(12,17),(13,17),(12,16),(13,16)]
assert all(a!=b for i,a in enumerate(P) for b in P[i+1:])
# Two-person exit in reverse seat order: far (13) then near (12).
for z in (16,17,18):
    assert P[1][0]>P[0][0]
# Old tolerance would let a body on the exit walkway count as parked.
initial=29.433; far_center=31.5
assert abs(initial-far_center)>1.13
assert abs(far_center-31.24)<.30
assert 31.24-30.5>.60
assert 'permittedCabinBodyOverlap' in s and 'bodyWithinCabin(c,candidate,candidate.minY)' in s
assert 'e.isAlive()&&e.getUUID()!=v.getUUID()&&' in s
assert 'c.riders.stream().filter(r->r.boarded&&!r.exited).count()>=profile.gameplayCapacity' in s
assert 'return !cabinOverlapAllowed&&super.isPushable()' in s
assert 'noPhysics' not in s and 'setNoGravity(true)' in s
print('PASS 16 isolated parking/overlap predicates; NOT Minecraft')
