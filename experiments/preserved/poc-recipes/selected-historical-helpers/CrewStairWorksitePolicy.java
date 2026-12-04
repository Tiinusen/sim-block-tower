package com.simblocktower.core;

import com.simblocktower.core.Geometry.Pos;
import com.simblocktower.core.TowerWorld.Tower;
import com.simblocktower.core.ConstructionOrders.Job;
import com.simblocktower.core.ConstructionOrders.Type;

/** Immutable, read-only worksite exclusion for physical stair flights.
 * Workers may travel on a stair through TowerVisitorTraffic, but a static
 * construction worksite must NEVER be anchored in the same Z lane as its
 * rising treads. This prevents a later installed tread from pushing a
 * stationary Builder onto the middle of a five-high diagonal. */
public final class CrewStairWorksitePolicy {
    private CrewStairWorksitePolicy() {}
    public static boolean safe(Tower tower, Job current, Pos feet){
        if(feet.z()!=tower.frontZ()+TransitSystem.CORRIDOR_STAIR_Z)return true;
        for(var link:tower.transitLinks.values())if(link.operating()){
            if(inFlight(tower,link.lowerFloor(),link.x(),feet))return false;
        }
        // A paid-but-unfinished stair has no registered transit link yet.
        // Reserve the protected flight for EVERY crew in the tower, not only
        // its own two builders; Shell builders must not walk into it either.
        for(Job pending:tower.constructionJobs.values())if(pending.type==Type.TRANSIT
            &&!pending.commissioned&&!pending.complete()
            &&pending.transitAnchorX>=tower.minX&&pending.transitAnchorX<=tower.maxX
            &&inFlight(tower,pending.floor,pending.transitAnchorX,feet))return false;
        // Preflight an as-yet unqueued job without making a completed job a
        // permanent invisible reservation of the corridor.
        if(current!=null&&!tower.constructionJobs.containsKey(current.id)
            &&current.type==Type.TRANSIT&&!current.commissioned&&!current.complete()
            &&current.transitAnchorX>=tower.minX&&current.transitAnchorX<=tower.maxX
            &&inFlight(tower,current.floor,current.transitAnchorX,feet))return false;
        return true;
    }
    private static boolean inFlight(Tower tower,int lowerFloor,int anchor,Pos feet){
        if(lowerFloor<Geometry.MIN_BASEMENT_FLOOR||lowerFloor>=tower.maxFloors-1)return false;
        int left;
        try{left=StairwayBlueprint.treadStartX(tower,anchor);}
        catch(IllegalArgumentException invalid){return false;}
        int base=Geometry.floorY(tower.core.y(),lowerFloor);
        // Include the upper landing and one safe standing-height envelope
        // on both connected floors. An otherwise distant corridor is free.
        return feet.x()>=left&&feet.x()<=left+5
            &&feet.y()>=base+1&&feet.y()<=base+Geometry.FLOOR_PITCH+2;
    }
}
