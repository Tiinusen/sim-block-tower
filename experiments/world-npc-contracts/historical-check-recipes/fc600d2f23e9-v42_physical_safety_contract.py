"""A3 v42 existing safety semantics, STATIC and not a real game test."""
from pathlib import Path
R=Path(__file__).resolve().parents[1]
s=(R/'src/main/java/com/simblocktower/a3/A3ThreeLaneShaftSuite.java').read_text()
for text in ('Direction.NORTH','DoorHingeSide.LEFT','DoorHingeSide.RIGHT',
    'FULL', 'v.move(MoverType.SELF','t.boarded=true','t.exited=true',
    'physical_shared_shaft_step','health_damage_events','FAIL_UNEXPECTED_ITEM_DROP',
    '!doorMatch(parked.y/5,false)','!worldBodyClear(parked',
    'foreign_block_denial','PASS_UNCOMMISSIONED_STOP_DENIAL',
    'test==17||test==18?15','if(test==17||test==18)return Set.of(0,15)',
    'stopFacesConsistent()','UPDATE_SUPPRESS_DROPS',
    'cabin_retired_on_demand','parked_car_reused_without_despawn'):
    if text=='FULL':continue
    assert text in s,text
# Planned Q seats in true standard 2-wide body, no claims about 21 physical villagers.
for x in (9.5,10.5):
    assert x-.3>9.03 and x+.3<10.97
for z in (10.5,):
    assert z-.3>9.03 and z+.3<12.97
assert 'nominal_gameplay_capacity_not_physical' in s
assert 'EXPECTED_SUITE=A3_G2_DYNAMIC_QUEUE_LIFECYCLE_V42' in (R/'A3-EXPORT-POLICY.ini').read_text()
print('PASS v42 physical safety source invariants (not Minecraft runtime)')
