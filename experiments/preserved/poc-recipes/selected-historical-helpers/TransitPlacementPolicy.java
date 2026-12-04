package com.simblocktower.core;

import com.simblocktower.core.TowerWorld.Tower;

/** Exact shared placement and alignment for stairs/escalators and future
 * construction tablets. Pure reads: neither marker nor preview edits blocks. */
public final class TransitPlacementPolicy {
    private TransitPlacementPolicy(){}
    private static boolean overlaps(int l,int r,int a,int b){return l<=b&&r>=a;}
    public static int startX(Tower t,int anchor){
        return Math.max(t.minX,Math.min(anchor-2,t.maxX-5));
    }
    public static boolean valid(Tower t,int lower,int anchor){
        try{verify(t,lower,anchor);return true;}
        catch(IllegalArgumentException|IllegalStateException rejected){return false;}
    }
    /** Corridor flights are prohibited on elevator columns at either of
     * their two floors and across the ground lobby entrance. Room interiors
     * remain allowed nearby, never inside the protected shared corridor. */
    public static void verify(Tower t,int lower,int anchor){
        StairwayBlueprint.plan(t,lower,anchor);
        int a=startX(t,anchor),b=a+5;
        if((lower==0||lower==-1)&&overlaps(a,b,
            t.core.x()-t.entranceHalfWidth,t.core.x()+t.entranceHalfWidth))
            throw new IllegalStateException("Stair flight overlaps the lobby entrance");
        for(var room:t.rooms.values())if(room.kind.isElevator()
            &&(room.floor==lower||room.floor==lower+1)
            &&overlaps(a,b,room.leftX,room.rightX()))
            throw new IllegalStateException("Stair/escalator overlaps an elevator shaft");
        for(var link:t.transitLinks.values())if(link.lowerFloor()==lower
            &&link.x()!=anchor&&overlaps(a,b,startX(t,link.x()),startX(t,link.x())+5))
            throw new IllegalStateException("Another physical stair flight overlaps this one");
        for(var job:t.constructionJobs.values())if(!job.commissioned
            &&job.type==ConstructionOrders.Type.TRANSIT&&job.floor==lower
            &&job.transitAnchorX!=Integer.MIN_VALUE&&job.transitAnchorX!=anchor
            &&overlaps(a,b,startX(t,job.transitAnchorX),startX(t,job.transitAnchorX)+5))
            throw new IllegalStateException("A paid stair/escalator job already occupies the corridor");
    }
    /** Snap near an existing/bought flight on this floor or directly above
     * or below, without hijacking a marker on the other side of the tower. */
    public static int snapX(Tower t,int floor,int aimedX){
        int best=aimedX,range=3;
        for(var link:t.transitLinks.values()){
            if(Math.abs(link.lowerFloor()-floor)>1)continue;
            int d=Math.abs(link.x()-aimedX);if(d<range){best=link.x();range=d;}
        }
        for(var job:t.constructionJobs.values())if(!job.commissioned
            &&job.type==ConstructionOrders.Type.TRANSIT&&job.transitAnchorX!=Integer.MIN_VALUE
            &&Math.abs(job.floor-floor)<=1){
            int d=Math.abs(job.transitAnchorX-aimedX);
            if(d<range){best=job.transitAnchorX;range=d;}
        }
        return best;
    }
}
