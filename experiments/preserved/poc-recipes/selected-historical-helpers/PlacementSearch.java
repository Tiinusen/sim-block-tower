package com.simblocktower.core;

import com.simblocktower.core.RoomTemplate.Kind;
import com.simblocktower.core.TowerWorld.Room;
import com.simblocktower.core.TowerWorld.Tower;
import com.simblocktower.core.TowerWorld.Universe;
import java.util.*;

/** Reproducible closest-space resolver. Searching never mutates or pays for land.
 * All owned room reservations (including unfinished paid rooms), the
 * immutable entrance, and competing tower claims are obstructions. Loose
 * Minecraft blocks by themselves are not owned room reservations.
 */
public final class PlacementSearch {
    private PlacementSearch() {}
    public static final int SEARCH_RADIUS=Arrays.stream(Kind.values()).mapToInt(k->k.width).max().orElse(24);
    public enum Verdict { READY, SHELL_REQUIRED, LAND_REQUIRED, NO_SUPPORT, OTHER_TOWER, OCCUPIED }
    public record Plan(Kind kind,int floor,int leftX,Verdict verdict,String reason,int scanned,int extraColumns) {
        public int rightX(){return leftX+kind.width-1;}
        public boolean possible(){return verdict==Verdict.READY||verdict==Verdict.SHELL_REQUIRED||verdict==Verdict.LAND_REQUIRED;}
        public long landCoins(){return Math.multiplyExact(extraColumns,LandPolicy.COINS_PER_COLUMN);}
        public String summary(){return kind+" floor="+floor+(possible()?" X="+leftX+".."+rightX():"")+" "+reason;}
    }
    public static Plan search(Universe u,Tower t,Kind kind,int floor,int markerX,boolean preferRight){
        Objects.requireNonNull(t);Objects.requireNonNull(kind);
        if(floor<(kind.physicalElevator()?Geometry.MIN_BASEMENT_FLOOR:0)||floor>=t.maxFloors)
            return new Plan(kind,floor,markerX,Verdict.NO_SUPPORT,"Floor out of range",0,0);
        // Shaft alignment beats the generic nearest-free-X search, even when
        // the player placed the tool several blocks away from the right row.
        Optional<Plan> aligned=LiftConstruction.aligned(u,t,kind,floor,markerX);
        if(aligned.isPresent())return aligned.get();
        Plan expansionFallback=null;int scans=0;
        // Only horizontal offsets on THIS floor. Search both directions; a
        // Loose physical blocks are not ownership, but reserved and completed
        // room spans and the five-column entrance are hard allocation limits.
        for(int delta=0;delta<=SEARCH_RADIUS;delta++){
            for(int direction : preferRight?new int[]{1,-1}:new int[]{-1,1}){
                int left=direction==1?markerX+delta:markerX-delta-kind.width+1;
                Plan p=inspect(u,t,kind,floor,left,++scans);
                if(p.verdict()==Verdict.READY||p.verdict()==Verdict.SHELL_REQUIRED)return p;
                if(p.verdict()==Verdict.LAND_REQUIRED && expansionFallback==null)expansionFallback=p;
            }
        }
        if(expansionFallback!=null)return expansionFallback;
        // Never report another owned room's X range as the chosen location.
        return new Plan(kind,floor,markerX,Verdict.OCCUPIED,
                "No unoccupied X interval within "+SEARCH_RADIUS+" blocks on this floor; "
                +"move the Room Design Tablet marker or extend the supported tower",scans,0);
    }
    public static Plan inspect(Universe u,Tower t,Kind kind,int floor,int left,int scanned){
        return inspect(u,t,kind,floor,left,scanned,null);
    }
    /** When inspecting an existing marker, its own reserved blueprint is not an obstacle. */
    public static Plan inspect(Universe u,Tower t,Kind kind,int floor,int left,int scanned,UUID exceptRoom){
        return inspect(u,t,kind,floor,left,scanned,exceptRoom,false);
    }
    public static Plan inspect(Universe u,Tower t,Kind kind,int floor,int left,int scanned,UUID exceptRoom,boolean shaftContinuation){
        if(floor<(kind.physicalElevator()?Geometry.MIN_BASEMENT_FLOOR:0)
            ||floor>=t.maxFloors)
            return new Plan(kind,floor,left,Verdict.NO_SUPPORT,"Floor outside allowed construction range",scanned,0);
        if(kind.isElevator()&&!LiftStopRules.permitted(kind,floor)&&!(shaftContinuation&&kind==Kind.ELEVATOR_EXPRESS))
            return new Plan(kind,floor,left,Verdict.NO_SUPPORT,
                "This elevator does not stop on this floor; express stops at lobby and every 15th floor",scanned,0);
        if(!LiftConstruction.shaftSlotAvailable(t,kind,left))
            return new Plan(kind,floor,left,Verdict.OCCUPIED,LiftConstruction.shaftLimitMessage(kind),scanned,0);
        int right;
        try{right=Math.addExact(left,kind.width-1);}catch(ArithmeticException ex){return new Plan(kind,floor,left,Verdict.OCCUPIED,"Coordinate overflow",scanned,0);}
        int extra=Math.max(0,t.minX-left)+Math.max(0,right-t.maxX);
        if((long)t.maxX-t.minX+1+extra>LandPolicy.MAX_TOTAL_COLUMNS)
            return new Plan(kind,floor,left,Verdict.OCCUPIED,"Maximum purchased tower width",scanned,extra);
        if(floor==0 && left<=t.core.x()+t.entranceHalfWidth && right>=t.core.x()-t.entranceHalfWidth)
            return new Plan(kind,floor,left,Verdict.OCCUPIED,"Core entrance occupies these columns",scanned,extra);
        // A paid/reserved BLUEPRINT is already someone else's property.
        // Do not wait until it is ACTIVE: two fast purchases on the same X
        // must be rejected before they can enqueue colliding build jobs.
        for(Room other:t.rooms.values())if(!other.id.equals(exceptRoom)&&other.floor==floor && left<=other.rightX() && right>=other.leftX){
            // The full X span belongs to the first operational room. Even one
            // shared X coordinate is occupied; adjacent rooms use distinct columns.
            return new Plan(kind,floor,left,Verdict.OCCUPIED,
                    "Reserved or built room occupies X="+other.leftX+".."+other.rightX(),scanned,extra);
        }
        if(u!=null && !u.canExpand(t,Math.min(left,t.minX),Math.max(right,t.maxX)))
            return new Plan(kind,floor,left,Verdict.OTHER_TOWER,"Another tower occupies or borders the proposed extension",scanned,extra);
        if(floor>0){
            if(extra>0)return new Plan(kind,floor,left,Verdict.NO_SUPPORT,"An upper floor cannot overhang purchased ground",scanned,extra);
            if(!LiftConstruction.supportedByLift(t,kind,floor,left))
                for(int x=left;x<=right;x++)if(!ShellSystem.registered(t,floor-1,x))
                    return new Plan(kind,floor,left,Verdict.NO_SUPPORT,"Supporting floor shell missing at X="+x,scanned,extra);
        }
        if(extra>0)return new Plan(kind,floor,left,Verdict.LAND_REQUIRED,"Requires explicit paid land expansion: "+extra+" columns / "+(extra*LandPolicy.COINS_PER_COLUMN)+" physical coins",scanned,extra);
        if(floor==Geometry.MIN_BASEMENT_FLOOR&&kind.physicalElevator()){
            if(!LiftConstruction.supportedByLift(t,kind,floor,left))
                return new Plan(kind,floor,left,Verdict.NO_SUPPORT,"Build a lobby elevator on the same X first",scanned,0);
            return new Plan(kind,floor,left,Verdict.READY,"Paid B1 elevator excavation",scanned,0);
        }
        for(int x=left;x<=right;x++)if(!ShellSystem.registered(t,floor,x))
            return new Plan(kind,floor,left,Verdict.SHELL_REQUIRED,"Space valid; build the structural shell on floor "+floor,scanned,0);
        return new Plan(kind,floor,left,Verdict.READY,"Position available within completed shell",scanned,0);
    }
    public static Room reserve(Universe u,Tower t,Plan p){
        if(!p.possible())throw new IllegalStateException(p.reason());
        Plan current=inspect(u,t,p.kind(),p.floor(),p.leftX(),0);
        if(!current.possible())throw new IllegalStateException("Space changed: "+current.reason());
        Room room=new Room(UUID.randomUUID(),p.kind(),p.leftX(),p.floor());
        t.rooms.put(room.id,room);return room;
    }
}
