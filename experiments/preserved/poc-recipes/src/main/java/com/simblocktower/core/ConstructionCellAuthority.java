package com.simblocktower.core;

import com.simblocktower.core.ConstructionOrders.*;
import com.simblocktower.core.Geometry.Pos;
import com.simblocktower.core.RoomTemplate.Material;
import com.simblocktower.core.TowerWorld.*;
import java.util.*;

/** One authority for paid, overlapping construction intentions. A shaft cut
 * has precedence over an earlier/later shell roof ONLY at a canonical lift
 * hatch. This is computed from durable paid jobs, not volatile crew state:
 * save/reload and a failed payment do not leave orphaned reservations. */
public final class ConstructionCellAuthority {
    private ConstructionCellAuthority(){}
    private static boolean shellSlab(Material material){
        return material==Material.CEILING||material==Material.FLOOR;
    }
    /** No general override for foreign glass, doors, walls or player blocks. */
    public static boolean validPaidLiftCut(Tower tower,Job lift,Pos position){
        if(lift.type!=Type.ELEVATOR)return false;
        boolean plannedCut=false;
        for(Cell c:lift.cells)if(c.pos().equals(position)&&c.material()==Material.AIR){
            plannedCut=true;break;
        }
        if(!plannedCut)return false;
        Room room=lift.roomId==null?null:tower.rooms.get(lift.roomId);
        if(room!=null&&room.kind.isElevator()&&LiftConstruction.hatch(tower,room,position))return true;
        // Long, multi-floor purchases use ONE paid order for several room
        // identities. All endpoint rooms must be reserved before payment,
        // and exactly those canonical room hatch coordinates are eligible.
        return tower.rooms.values().stream().anyMatch(r->r.kind.fleetElevator()
            &&LiftConstruction.hatch(tower,r,position));
    }
    /** Compute the authoritative protected hatch footprint ONCE per batch.
     * Walking each long (up to 2,595-cell) Express job for every old roof
     * cell would otherwise be quadratic in the number of paid jobs' cells. */
    public static Set<Pos> protectedHatches(Tower tower){
        HashSet<Pos> owned=new HashSet<>();
        for(Job lift:tower.constructionJobs.values())if(lift.type==Type.ELEVATOR){
            Room own=lift.roomId==null?null:tower.rooms.get(lift.roomId);
            for(Cell c:lift.cells)if(c.material()==Material.AIR){
                Pos at=c.pos();
                if(own!=null&&own.kind.isElevator()&&LiftConstruction.hatch(tower,own,at)){
                    owned.add(at);continue;
                }
                for(Room room:tower.rooms.values())if(room.kind.fleetElevator()
                    &&LiftConstruction.hatch(tower,room,at)){
                    owned.add(at);break;
                }
            }
        }
        for(Room room:tower.rooms.values())if(LiftRoomContext.established(room)){
            int y=Geometry.floorY(tower.core.y(),room.floor);
            for(int dir:new int[]{-1,1}){
                int adjacent=room.floor+dir;
                // A physical cabin's moving floor/roof owns terminal caps
                // even when its neighboring stop has not been bought yet.
                boolean linked=room.kind.physicalElevator()
                    ||tower.rooms.values().stream().anyMatch(other->
                        LiftRoomContext.established(other)&&other.floor==adjacent
                        &&other.kind==room.kind&&other.leftX==room.leftX);
                if(!linked)continue;
                int py=y+(dir<0?0:4);
                for(int x=room.leftX;x<=room.rightX();x++)
                    for(int z=tower.frontZ();z<tower.frontZ()+Geometry.DEPTH;z++){
                        Pos at=new Pos(x,py,z);
                        if(LiftConstruction.hatch(tower,room,at))owned.add(at);
                    }
            }
        }
        return owned;
    }
    public static boolean superseded(Tower tower,Job shell,Cell cell,Set<Pos> protectedCells){
        return shell.type==Type.SHELL&&shellSlab(cell.material())
            &&protectedCells.contains(cell.pos());
    }
    /** A paid lift cuts a matching slab even if its other team is still
     * constructing, or if the lift has since commissioned but its workers
     * are going home. No shell crew may restore this slot on closeout. */
    public static boolean superseded(Tower tower,Job shell,Cell cell){
        return superseded(tower,shell,cell,protectedHatches(tower));
    }
    /** Only an approved elevator excavation may share a previously paid
     * ceiling/floor cell. Never grant precedence to an arbitrary AIR job. */
    public static boolean mayShare(Tower tower,Type incoming,UUID roomId,
                                   Pos position,Material desired,Material reserved){
        if(incoming==Type.ELEVATOR&&desired==Material.AIR&&shellSlab(reserved)){
            Room room=roomId==null?null:tower.rooms.get(roomId);
            return room!=null&&room.kind.isElevator()
                &&LiftConstruction.hatch(tower,room,position)
                ||tower.rooms.values().stream().anyMatch(r->r.kind.fleetElevator()
                    &&LiftConstruction.hatch(tower,r,position));
        }
        if(incoming==Type.SHELL&&shellSlab(desired)&&reserved==Material.AIR){
            for(Job job:tower.constructionJobs.values())
                if(validPaidLiftCut(tower,job,position))return true;
        }
        return false;
    }
    /** Validate ALL cutouts before the payment is debited. This combines an
     * elevator's physical block-removal plan with its paid but unbuilt slab
     * cuts, without allowing an unrelated existing job to be swallowed. */
    public static LinkedHashMap<Pos,Material> liftTasks(Tower tower,
                 Map<Pos,Material> planned,Collection<Pos> cutouts){
        LinkedHashMap<Pos,Material> result=new LinkedHashMap<>(planned);
        Map<Pos,Material> reserved=ConstructionOrders.unfinished(tower);
        for(Pos at:cutouts){
            Material earlier=reserved.get(at);
            if(earlier!=null&&earlier!=Material.AIR
                &&!mayShare(tower,Type.ELEVATOR,null,at,Material.AIR,earlier))
                throw new IllegalStateException("Already paid work protects elevator hatch "+at);
            if(earlier!=Material.AIR)result.put(at,Material.AIR);
        }
        return result;
    }
    /** The roof job must omit a position already reserved as an OPEN hatch.
     * It cannot claim it again, but the rest of the paid roof still proceeds. */
    public static boolean omitNewShellSlab(Tower t,Pos p,Material material){
        return shellSlab(material)&&protectedHatches(t).contains(p);
    }
}
