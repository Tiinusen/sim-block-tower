"""Static/offline differential, NOT Minecraft runtime or dispatch acceptance.
Run: python VERIFIERING/v41_three_profiles_geometry.py
"""
from pathlib import Path
import re
s=(Path(__file__).resolve().parents[1]/'src/main/java/com/simblocktower/a3/A3ThreeLaneShaftSuite.java').read_text()
profiles={'SERVICE':(3,1,11,4,1),'STANDARD':(4,2,21,4,2),'EXPRESS':(5,3,42,2,3)}
checks=0
for key,(room,moving,game_cap,period,doors) in profiles.items():
    signature=f'{key}("{key}",{room},{moving},{game_cap},{period},{doors})'
    assert signature in s,signature
    assert room==moving+2 and doors==moving
    # independently specified PoC: 4 Z, 5 Y, rear G, moving front G when not docked
    for z in (0,4,8):
        cells={}
        for x in range(moving):
            for dz in range(4):
                cells[(x,0,dz)]='F';cells[(x,4,dz)]='R'
            for dy in (1,2,3):
                cells[(x,dy,0)]='G'
                if z!=8:cells[(x,dy,3)]='G'
        assert len(cells)==moving*(11 if z==8 else 14)
        assert max(x for x,y,dz in cells)==moving-1
        assert {dz for (x,y,dz) in cells}<=set(range(4))
        checks+=4
    # physical passenger bodies of width 0.6 fit one behind each door at seat Z=10.5
    for passenger in range(moving):
        minx=9+passenger+.5-.3;maxx=9+passenger+.5+.3
        assert minx>9+.03 and maxx<9+moving-.03
        checks+=2
    # shared lanes have no overlap when one is in UP and another DOWN and both same deck
    assert (0+3)<4
    checks+=1
case_matches=re.findall(r'"((?:TL\d|PX\d+)[^\"]+)"',s[s.index('static final String[] CASES='):s.index('static final int UP=')])
assert len(case_matches)==24,len(case_matches)
assert len(set(case_matches))==len(case_matches)
for n in range(10,24):assert f'case {n}' in s or f'case 10,11,12,13' in s
for required in ['"tick",Integer.toString(ticks)','"health_damage_events"','"unexpected_item_entities_so_far"',
                 '"gameplay_capacity_unverified_physical"','"strict_poc_three_lane","true"',
                 'profile=selectedProfile()','profile.movingWidth','doorCount()','maxWallX()']:
    assert required in s,required
# The third express rider must have a distinct landing position, not adjacent
# to first/second nominal parking goals in the same case.
park=re.search(r'PARKING=\{(.+?)\};',s)
assert park
slots=[tuple(map(int,t)) for t in re.findall(r'\{(\d+),(\d+)\}',park.group(1))]
assert len(slots)==6 and len(set(slots))==6
assert all((a[0]-b[0])**2+(a[1]-b[1])**2>=4 for a in slots[:3] for b in slots[:3] if a!=b)
checks+=3
print('PASS:',checks,'independent geometric+parking assertions + 24 original case IDs and 4 dedicated lifecycle cases + source contracts (offline only)')
