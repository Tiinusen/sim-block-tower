"""Standalone geometry regression: independent of Minecraft/NeoForge and test class.
This checks the integration rule that world feet Y must be anchorY+3+carLocalY+1,
not 3+carLocalY+1. Run with `python VERIFIERING/world_coordinate_contract.py`.
It is a static contract, not a claim that real passengers completed a trip.
"""
def cabin_contains(anchor_y, local_car_y, world_feet_y, x, z, local_z=8):
    return (9.03 < x-.3 and x+.3 < 10.97
        and 1+local_z+.03 < z-.3 and z+.3 < 4+local_z-.03
        and abs(world_feet_y - (anchor_y+3+local_car_y+1)) < .34)

def test():
    checks=0
    for anchor in (-100,-64,-60,-1,0,1,64,180,251):
        for car_y in (0,5,10,15,30):
            for x in (9.5,10.5):
                y=anchor+3+car_y+1
                assert cabin_contains(anchor,car_y,y,x,10.5), (anchor,car_y,x)
                assert not cabin_contains(anchor,car_y,y+1,x,10.5)
                assert not cabin_contains(anchor,car_y,y-1,x,10.5)
                assert not cabin_contains(anchor,car_y,y,x,13.5)  # station/door outside car
                checks+=4
    assert not cabin_contains(-60,0,4,9.5,10.5), "v36.2 faulty local-Y comparison must fail"
    print(f"PASS: {checks+1} anchor/car/body assertions; no Minecraft runtime implied")

if __name__=='__main__': test()
