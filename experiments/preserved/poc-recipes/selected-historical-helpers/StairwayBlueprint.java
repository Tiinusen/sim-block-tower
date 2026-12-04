package com.simblocktower.core;

import java.util.*;
import com.simblocktower.core.Geometry.Pos;
import com.simblocktower.core.TowerWorld.Tower;

/** A genuine two-lane switchback staircase, within the existing z14-z15 corridor.
 * Five successive rises of one full block cross the existing five-block floor pitch.
 * Physical steps—not a teleport—join a lower and an upper floor.
 * Geometry depends only on (tower, lower floor, x), so it survives restart without
 * changing any binary save format or the existing transit-link identity.
 */
public final class StairwayBlueprint {
    private StairwayBlueprint() {}
    public enum Facing { EAST, WEST, NORTH }
    public record Step(Pos block, Facing uphill) {}
    public record Plan(int lowerFloor,int upperFloor,int markerX,
                       List<Step> steps,Pos lowerLanding,Pos upperLanding,Set<Pos> clearance,
                       Set<Pos> supports) {
        public Plan {
            steps=List.copyOf(steps);
            clearance=Set.copyOf(clearance);
            supports=Set.copyOf(supports);
        }
    }
    /** One straight, 1-Z-wide diagonal on EVERY floor; facing never flips
     * when a connection is ordered from above instead of below. Five stairs
     * rise five full levels in Minecraft because the first stair's front half
     * is at base+1.5 and its back half reaches the upper slab at base+6.
     * A sixth X position is needed for the upper landing.
     */
    /** Shared read-only X origin for both the canonical flight model and
     * lightweight worksite checks. Avoid reconstructing full stair geometry
     * for each node of a Builder's path search. */
    public static int treadStartX(Tower t,int markerX){
        if(markerX<t.minX||markerX>t.maxX)
            throw new IllegalArgumentException("Stair anchor is outside purchased land");
        if(t.maxX-t.minX+1<6)
            throw new IllegalArgumentException("Straight stairs need six purchased X columns");
        return Math.max(t.minX,Math.min(markerX-2,t.maxX-5));
    }
    public static Plan plan(Tower t,int lowerFloor,int markerX){
        if(lowerFloor<Geometry.MIN_BASEMENT_FLOOR || lowerFloor+1>=t.maxFloors)
            throw new IllegalArgumentException("Unsupported adjacent floors");
        int start=treadStartX(t,markerX);
        int base=t.core.y()+lowerFloor*Geometry.FLOOR_PITCH;
        int z=t.frontZ()+TransitSystem.CORRIDOR_STAIR_Z;
        List<Step> steps=new ArrayList<>();
        Set<Pos> clear=new LinkedHashSet<>();
        Set<Pos> supports=new LinkedHashSet<>();
        for(int i=0;i<5;i++){
            Pos stair=new Pos(start+i,base+i+1,z);
            steps.add(new Step(stair,Facing.EAST));
            // Open stair treads intentionally have NO masonry risers.
            // Only the canonical five stair cells may bypass the usual
            // six-face rule. This supports opposite-going overlapping flights.
            // Clear 3 cells above every tread. This starts the lower roof
            // opening at the FIRST stair, not just as the head hits the roof.
            for(int dy=1;dy<=3;dy++)clear.add(stair.plus(0,dy,0));
        }
        // The lower landing is on the room-side walking row (z14).
        // The raised flight occupies glass-side corridor row z15.
        Pos lowerLanding=new Pos(start,base,z-1);
        Pos upperLanding=new Pos(start+5,base+Geometry.FLOOR_PITCH,z);
        for(Pos landing:List.of(lowerLanding,upperLanding))
            for(int dy=1;dy<=3;dy++)clear.add(landing.plus(0,dy,0));
        return new Plan(lowerFloor,lowerFloor+1,markerX,steps,lowerLanding,upperLanding,clear,supports);
    }
    public static boolean isStairCell(Plan p,Pos at){
        return p.steps().stream().anyMatch(s->s.block().equals(at));
    }
    public static boolean mustStayOpen(Plan p,Pos at){
        return p.clearance().contains(at);
    }
}
