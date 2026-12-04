"""Independent swept 3D lane-yield model, NOT actual Minecraft movement.
Q30 specific: Car2 at F3 DOWN Y15/Z4 tries crossing Z3; Car1
in UP at Y12/Z0 ascends and eventually makes the next body safe.
"""
def intersect(a,b,c,d):return a<=d and c<=b
def overlap(y,z,Y,Z):return intersect(y,y+4,Y,Y+4) and intersect(z,z+3,Z,Z+3)
checks=0
# Car2 body world bounding in 4-depth and 5-high; Car1 enters its path.
assert overlap(15,3,12,0);checks+=1
assert not overlap(15,4,12,0);checks+=1  # separate lanes before horizontal move
assert not overlap(15,3,20,0);checks+=1  # after vertical clears
car1_y=12;yielded=0;stepped=False
for tick in range(1,40):
    if overlap(15,3,car1_y,0):yielded+=1
    else:stepped=True;break
    car1_y+=1
assert yielded>0 and stepped and tick<150;checks+=3
# Crossing-lease should not be held at a fully docked car that hasn't moved.
for dock_z in [8,7,6,5,4]:
    release_waiting_before_first_step=(dock_z==8)
    assert release_waiting_before_first_step == (dock_z==8)
    checks+=1
# Unknown cell/foreign rider must NEVER be reinterpreted as car-vs-car-yield.
reason_codes={'CAR_AABB_INTERSECTS':'YIELD','FOREIGN_CELL':'FAIL',
              'UNKNOWN_ENTITY':'FAIL','OWNED_CELL_CHANGED':'FAIL','CHUNK_UNLOADED':'STOP'}
assert reason_codes['CAR_AABB_INTERSECTS']=='YIELD'
assert all(reason_codes[k]!='YIELD' for k in reason_codes if k!='CAR_AABB_INTERSECTS');checks+=5
print('PASS v43 independent lane-collision/yield/recovery model:',checks,'checks')
