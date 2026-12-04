package com.simblocktower.core;

import java.util.*;
import com.simblocktower.core.Geometry.Pos;
import com.simblocktower.core.TowerWorld.Tower;

/** A tightly bounded two-floor staircase clearance. Never clear a whole basement.
 * The Minecraft adapter validates natural materials, chunk bounds and block entities
 * for EACH cell before changing or charging anything.
 */
public final class StairExcavation {
    private StairExcavation() {}
    public record Plan(int lowerFloor,int upperFloor,Set<Pos> clear,Pos landing,Pos marker) {
        public Plan { clear=Set.copyOf(clear); }
    }
    public static Plan plan(Tower tower,int atFloor,boolean up,int x) {
        int lower=up?atFloor:atFloor-1;
        int upper=lower+1;
        if(lower<Geometry.MIN_BASEMENT_FLOOR || upper>=tower.maxFloors)
            throw new IllegalArgumentException("Basement or upper floor outside supported range");
        if(x<tower.minX || x>tower.maxX)
            throw new IllegalArgumentException("Stair outside purchased X land");
        int z=tower.frontZ()+TransitSystem.CORRIDOR_STAIR_Z;
        int lowerBase=tower.core.y()+lower*Geometry.FLOOR_PITCH;
        int upperBase=lowerBase+Geometry.FLOOR_PITCH;
        Set<Pos> clear=new LinkedHashSet<>();
        // Only one X column and the two corridor Z cells can be touched.
        // Clear the narrow vertical passage from lower headroom through upper slab.
        for(int y=lowerBase+1;y<=upperBase;y++){
            // An upward extension starts at a player-placed Stair Block on
            // the LOWER floor. Never erase that control block to open a shaft.
            if(up && y==lowerBase+1)continue;
            clear.add(new Pos(x,y,z));
        }
        // Only the LOWER exit patch in a basement needs tunnelling through earth.
        // 3 blocks tall, one corridor cell behind the staircase.
        if(lower<0)for(int y=lowerBase+1;y<=lowerBase+Geometry.FREE_HEIGHT;y++)
            clear.add(new Pos(x,y,z-1));
        int target=up?upper:lower;
        int targetBase=tower.core.y()+target*Geometry.FLOOR_PITCH;
        Pos landing=new Pos(x,targetBase,z-1);
        Pos marker=new Pos(x,targetBase+1,z);
        return new Plan(lower,upper,clear,landing,marker);
    }
}
