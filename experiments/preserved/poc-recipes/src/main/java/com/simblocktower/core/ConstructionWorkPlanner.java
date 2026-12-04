package com.simblocktower.core;

import com.simblocktower.core.ConstructionOrders.*;
import com.simblocktower.core.Geometry.Pos;
import com.simblocktower.core.RoomTemplate.Material;
import java.util.*;

/** Small pure-core policy for locally coherent construction work.
 * A reservation is a temporary work TARGET, not a saved paid operation.
 * The saved Job.cells / Job.finished remain authoritative across restarts.
 */
public final class ConstructionWorkPlanner {
    private ConstructionWorkPlanner(){}
    /** Do not reorder the safety-sensitive staircase / lift construction recipes. */
    public static int rank(Job job,Cell cell){
        // Stair and lift recipes are still protected by their canonical
        // cells, but they need safe *local* work scheduling as much as rooms.
        // Remove owned shaft/step clearance before surrounding the worker
        // with wall courses. Finish openings before completing the skin.
        if(job.type==Type.TRANSIT)return switch(cell.material()){
            case AIR->0;case FLOOR->1;case STAIR->2;default->3;
        };
        if(job.type==Type.ELEVATOR)return switch(cell.material()){
            case FLOOR->0;case AIR->1;
            case ELEVATOR_GLASS,GLASS,WALL->2;case CEILING->3;
            case ELEVATOR_DOOR,DOOR->5;
            default->4;
        };
        if(cell.material()==Material.FLOOR)return 0;
        if(cell.phase()==Phase.LEFT_WALL||cell.phase()==Phase.RIGHT_WALL
            ||cell.phase()==Phase.FACADES||cell.phase()==Phase.CEILING)return 1;
        return 2;
    }
    /** Two reach cubes of diameter five would overlap. Disjoint targets
     * permit builders to work alongside each other without a conga line.
     */
    public static boolean overlappingReach(Pos a,Pos b){
        return Math.abs((long)a.x()-b.x())<5 &&Math.abs((long)a.y()-b.y())<5
            &&Math.abs((long)a.z()-b.z())<5;
    }
    public static boolean freeOfCrew(Pos candidate,UUID actor,Map<UUID,Pos> reservations){
        for(var e:reservations.entrySet())if(!actor.equals(e.getKey())
            &&overlappingReach(candidate,e.getValue()))return false;
        return true;
    }
    /** Candidate list is the CURRENT earliest workable layer, not the whole
     * build, and is already filtered for supported real geometry. Initial
     * selection and obstruction recovery randomise; a successful operation
     * chooses the nearest next one (prefer same vertical column).
     */
    public static Cell select(List<Cell> choices,Pos from,boolean random,Random rng){
        if(choices.isEmpty())return null;
        if(random)return choices.get(rng.nextInt(choices.size()));
        return choices.stream().min(Comparator.comparingInt((Cell c)->
                c.pos().x()==from.x()&&c.pos().z()==from.z()?0:1)
            .thenComparingLong(c->distance(from,c.pos()))
            .thenComparingInt(c->c.pos().y()).thenComparingInt(c->c.pos().z())
            .thenComparingInt(c->c.pos().x())).orElse(null);
    }
    public static long distance(Pos a,Pos b){
        return Math.abs((long)a.x()-b.x())+Math.abs((long)a.z()-b.z())
            +3*Math.abs((long)a.y()-b.y());
    }
}
