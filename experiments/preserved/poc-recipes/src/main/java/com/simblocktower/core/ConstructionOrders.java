package com.simblocktower.core;

import com.simblocktower.core.Geometry.Pos;
import com.simblocktower.core.RoomTemplate.Material;
import com.simblocktower.core.TowerWorld.Tower;
import java.util.*;

/** Permanent, already paid orders. This is NOT a second blueprint generator:
 * each job snapshots the cells from ShellPlacement, ShellSystem or RoomTemplate.
 * The worker is only a physical executor of those same canonical materials.
 * A removed blueprint item never cancels a paid order.
 */
public final class ConstructionOrders {
    private ConstructionOrders() {}
    /** Debug history of finished jobs retained in addition to real treasury
     * journal entries. The full block-cell snapshot is unnecessary once every
     * builder has physically exited, and keeping it forever eventually made
     * v21 snapshots exceed the 2,048-job decoder limit. */
    public static final int RECENT_COMPLETED_JOBS=64;
    public static final int MAX_SAVED_JOBS=2048;
    /** Retire only commissioned orders with NO living/tracked crew members.
     * Incomplete paid orders, or workers still walking back to the lobby, are
     * never affected. The first (oldest) eligible entries are retired first. */
    public static int pruneRetired(Tower tower,int recent){
        if(recent<0)throw new IllegalArgumentException("recent");
        // Slots are intentionally reused, so a later crew may occupy the
        // same numeric slot as a historical receipt. Only the NEWEST job for
        // a slot can still own those workers; older receipts can be retired.
        Map<Integer,UUID> newestOwner=new HashMap<>();
        for(Job job:tower.constructionJobs.values())if(job.crewSlot>=0)
            newestOwner.put(job.crewSlot,job.id);
        ArrayList<UUID> safe=new ArrayList<>();
        for(Job job:tower.constructionJobs.values()){
            if(!job.commissioned||job.crewSlot<0)continue;
            int base=Math.multiplyExact(job.crewSlot,3);
            boolean currentOwner=job.id.equals(newestOwner.get(job.crewSlot));
            if(currentOwner&&(tower.constructionWorkers.containsKey(base)
                ||tower.constructionWorkers.containsKey(base+1)
                ||tower.constructionWorkers.containsKey(base+2)))continue;
            safe.add(job.id);
        }
        int retire=Math.max(0,safe.size()-recent);
        for(int i=0;i<retire;i++)tower.constructionJobs.remove(safe.get(i));
        return retire;
    }
    public enum Type { SHELL, ROOM, TRANSIT, ELEVATOR }
    public enum Phase { LEFT_WALL, RIGHT_WALL, FACADES, FLOOR, ROOM_FINISH, CEILING, TRANSIT }
    public record Cell(Pos pos, Material material, Phase phase) {}
    public static final class Job {
        public final UUID id;
        public final Type type;
        public final UUID roomId; // null for a Shell / transit order
        public final int floor;
        public final long paid;
        /** Real elevator type, independent of the marker's future position. */
        public RoomTemplate.Kind liftKind;
        /** Transit connection identity is committed only after the full real
         * staircase exists; the user has paid but it is not routable early. */
        public int transitAnchorX=Integer.MIN_VALUE;
        public boolean transitEscalator,transitUp;
        public final List<Cell> cells;
        public final Set<Pos> finished=new LinkedHashSet<>();
        public final Set<Pos> paused=new LinkedHashSet<>();
        public boolean commissioned;
        /** Stable one-to-one construction crew identity, independent of the
         * number of other jobs. Reassigned only if a *physical* actor dies. */
        public int crewSlot=-1;
        public Job(UUID id,Type type,UUID roomId,int floor,long paid,List<Cell> cells){
            this.id=Objects.requireNonNull(id);this.type=Objects.requireNonNull(type);
            this.roomId=roomId;this.floor=floor;this.paid=paid;
            if(cells.isEmpty()||cells.size()>16384||paid<0)throw new IllegalArgumentException("invalid construction job");
            this.cells=List.copyOf(cells);
        }
        public int remaining(){return cells.size()-finished.size();}
        public boolean complete(){return remaining()==0;}
    }
    /** Record only a genuinely complete, PAID side-wall order. A small wall
     * repair or a single block never constitutes proof of ownership. This is
     * durable even when the original 64-receipt history gets pruned. */
    public static boolean recordCompletedWall(Tower t,Job job){
        if(job.type!=Type.SHELL||!job.commissioned)return false;
        HashMap<Integer,Integer> counts=new HashMap<>();
        for(Cell c:job.cells){
            Pos p=c.pos();int base=Geometry.floorY(t.core.y(),job.floor);
            if(c.material()==Material.WALL&&p.y()>base&&p.y()<=base+3
                &&p.z()>t.frontZ()&&p.z()<t.frontZ()+Geometry.DEPTH-1)
                counts.merge(p.x(),1,Integer::sum);
        }
        boolean changed=false;
        for(var entry:counts.entrySet())if(entry.getValue()>=35){
            changed|=t.paidWallColumns.computeIfAbsent(job.floor,k->new TreeSet<>())
                .add(entry.getKey());
        }
        return changed;
    }
    /** Exactly one owner per physical position even when the player buys the
     * next Shell component before the previous builder reaches its last cell.
     */
    public static Job enqueue(Tower tower,Type type,UUID roomId,int floor,long paid,Map<Pos,Material> plan){
        if(plan.isEmpty())throw new IllegalArgumentException("Nothing is left to construct");
        if(floor<Geometry.MIN_BASEMENT_FLOOR||floor>=tower.maxFloors)throw new IllegalArgumentException("floor");
        ArrayList<Cell> cells=new ArrayList<>();
        Map<Pos,Material> occupied=unfinished(tower);
        Set<Pos> protectedHatches=ConstructionCellAuthority.protectedHatches(tower);
        for(var e:plan.entrySet()){
            Pos at=e.getKey();Material value=e.getValue();
            if(value==Material.FREE||value==Material.ELEVATOR_CAR
                ||(value==Material.AIR&&type!=Type.ELEVATOR&&type!=Type.TRANSIT))continue;
            if(!tower.contains(at))throw new IllegalArgumentException("work outside purchased land: "+at);
            // An elevator's intentional AIR hatch outranks the earlier
            // shell slab; the two PAID orders remain independently durable.
            // The reverse order simply omits the future roof tile.
            if(type==Type.SHELL&&(value==Material.FLOOR||value==Material.CEILING)
                &&protectedHatches.contains(at))continue;
            Material previous=occupied.get(at);
            if(previous!=null&&!ConstructionCellAuthority.mayShare(
                tower,type,roomId,at,value,previous))
                throw new IllegalStateException("Already reserved by another paid order at "+at);
            cells.add(new Cell(at,value,phase(tower,type,roomId,floor,at,value)));
        }
        if(cells.isEmpty())throw new IllegalArgumentException("No installable block cells");
        // Preserve atomic validation: invalid/empty plans must never mutate the
        // tower, even through a supposedly harmless historical cleanup.
        if(tower.constructionJobs.size()>=RECENT_COMPLETED_JOBS)
            pruneRetired(tower,RECENT_COMPLETED_JOBS);
        if(tower.constructionJobs.size()>=MAX_SAVED_JOBS)
            throw new IllegalStateException("Too many active construction orders; let crews finish before ordering more");
        cells.sort(Comparator.comparing((Cell c)->c.phase().ordinal())
            .thenComparingInt(c->c.pos().y()).thenComparingInt(c->c.pos().z())
            .thenComparingInt(c->c.pos().x()));
        Job order=new Job(UUID.randomUUID(),type,roomId,floor,paid,cells);
        // Finished jobs retain their receipts, but release their staff slot
        // once the real worker has walked out. Reuse those numeric slots so
        // a long-running tower never hits a lifetime 2048-order limit.
        BitSet occupiedSlots=new BitSet();
        for(Job previous:tower.constructionJobs.values())
            if(!previous.commissioned&&previous.crewSlot>=0)occupiedSlots.set(previous.crewSlot);
        for(Integer stillWorking:tower.constructionWorkers.keySet())
            if(stillWorking>=0)occupiedSlots.set(stillWorking/3);
        order.crewSlot=occupiedSlots.nextClearBit(0);
        if(order.crewSlot>=2048)throw new IllegalStateException("Too many simultaneous construction teams");
        tower.constructionJobs.put(order.id,order);return order;
    }
    /** Build layer is owned by the cell's canonical material and the paid
     * floor, not floorAt(Y+4): the upper roof slab belongs to the floor BELOW
     * it. Confusing these made builders try to stand on an unbuilt upper deck.
     */
    public static Phase phase(Tower t,Type type,UUID roomId,int paidFloor,Pos at,Material material){
        if(type==Type.TRANSIT)return Phase.TRANSIT;
        int base=Geometry.floorY(t.core.y(),paidFloor);
        int baseAt=Geometry.floorY(t.core.y(),Geometry.floorAt(t.core.y(),at.y()));
        TowerWorld.Room room=roomId==null?null:t.rooms.get(roomId);
        if(material==Material.CEILING||material==Material.ENTRANCE_BEAM)return Phase.CEILING;
        if(material==Material.FLOOR)return Phase.FLOOR;
        // Connected elevator slab cutouts are finished only after all side
        // walls; an intentional AIR opening is never an ordinary shell floor.
        if(material==Material.AIR)return Phase.ROOM_FINISH;
        if(room!=null){
            int levelBase=type==Type.ELEVATOR?baseAt:base;
            if(at.y()>levelBase&&at.y()<levelBase+4){
                if(at.x()==room.leftX)return Phase.LEFT_WALL;
                if(at.x()==room.rightX())return Phase.RIGHT_WALL;
                if(at.z()==t.frontZ()||at.z()==t.frontZ()+Geometry.REAR_WALL_Z)
                    return Phase.FACADES;
            }
        }
        if(material==Material.GLASS||material==Material.ENTRANCE_POST||material==Material.ELEVATOR_GLASS)
            return Phase.FACADES;
        if(type==Type.ROOM||type==Type.ELEVATOR)return Phase.ROOM_FINISH;
        if(at.x()==t.minX)return Phase.LEFT_WALL;
        if(at.x()==t.maxX)return Phase.RIGHT_WALL;
        return Phase.FACADES;
    }
    /** Purchase UI-only predictive view of ALREADY PAID Shell sections. It
     * allows a player to commission facades, floors, and roofs while builders
     * are still placing the side walls. It MUST NOT be used by certification,
     * occupancy, maintenance or transit: those require physical blocks.
     * A foreign physical block always wins over the pending plan.
     */
    public static TowerWorld.WorldView plannedShell(Tower tower,TowerWorld.WorldView physical){
        Map<Pos,Material> planned=new HashMap<>();
        Set<Pos> protectedHatches=ConstructionCellAuthority.protectedHatches(tower);
        for(Job job:tower.constructionJobs.values())if(job.type==Type.SHELL&&!job.commissioned)
            for(Cell cell:job.cells)if(!job.finished.contains(cell.pos())
                &&!ConstructionCellAuthority.superseded(tower,job,cell,protectedHatches))
                planned.put(cell.pos(),cell.material());
        return new TowerWorld.WorldView(){
            @Override public Material read(Pos p){
                Material real=physical.read(p),expected=planned.get(p);
                return expected!=null&&(real==Material.AIR||real==Material.FREE)?expected:real;
            }
            @Override public boolean canPlace(Pos p,Material m){return physical.canPlace(p,m);}
            @Override public void put(Pos p,Material m){physical.put(p,m);}
            @Override public boolean canReplaceShell(Pos p,Material a,Material b){return physical.canReplaceShell(p,a,b);}
            @Override public boolean approvedOpenElevatorDoor(Pos p){return physical.approvedOpenElevatorDoor(p);}
            @Override public boolean approvedMovingElevatorSurface(Pos p,Material actual){return physical.approvedMovingElevatorSurface(p,actual);}
        };
    }
    /** Consistent projection and construction priority: room tasks never
     * claim a cell from an already paid shell task; no charge is repeated on reload.
     */
    public static Map<Pos,Material> unfinished(Tower tower){
        Map<Pos,Material> remaining=new LinkedHashMap<>();
        Set<Pos> protectedHatches=ConstructionCellAuthority.protectedHatches(tower);
        // Newer approved hatch cuts win over older roof intentions.
        for(Job job:tower.constructionJobs.values())if(!job.commissioned)
            for(Cell cell:job.cells)if(!job.finished.contains(cell.pos())
                &&!ConstructionCellAuthority.superseded(tower,job,cell,protectedHatches))
                remaining.put(cell.pos(),cell.material());
        return remaining;
    }
}
