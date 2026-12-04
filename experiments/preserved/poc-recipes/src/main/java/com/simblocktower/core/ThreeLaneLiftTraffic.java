package com.simblocktower.core;

import com.simblocktower.core.RoomTemplate.Kind;
import java.util.*;

/** Server-side, world-independent collision and lane reservation interlock.
 *
 * This is the verified fleet CORE. It must be paired with a NeoForge adapter
 * that updates real blocks and riders before enabling multiple cabin purchases.
 * No fake arrival, midair reversing or up/down movement in the dock lane.
 */
public final class ThreeLaneLiftTraffic {
    private ThreeLaneLiftTraffic() {}
    public enum Lane { UP, DOWN, DOCK }
    public enum Result { ALLOW, WAIT, INVALID }
    public static final int UP_Z=0, DOWN_Z=4, DOCK_Z=8;
    public static int z(Lane lane){return switch(lane){case UP->UP_Z;case DOWN->DOWN_Z;case DOCK->DOCK_Z;};}
    public record Pose(int deckY,int zOffset){
        public Pose{if(zOffset<UP_Z||zOffset>DOCK_Z)throw new IllegalArgumentException("outside three lanes");}
    }
    private record Cell(int x,int y,int z) {}
    public static final class Registry {
        private final LiftCabinProfile profile;
        private final int limit;
        private final NavigableSet<Integer> docks;
        private boolean halted;
        private final LinkedHashMap<UUID,Pose> active=new LinkedHashMap<>();
        private final LinkedHashSet<UUID> dormant=new LinkedHashSet<>();
        private final Set<UUID> departing=new LinkedHashSet<>();
        private final Map<UUID,Integer> arriving=new HashMap<>();
        private UUID crossingOwner;
        private int crossingTarget;
        /** Real commissioned stopping decks, in world Y coordinates. Gaps
         * are supported (Express), but every deck must share one floor grid.
         * The fleet budget uses commissioned stops or Express physical span, max 8.
         * Disabled stops belong in this set until their physical shaft is
         * removed; disabling service must not delete purchased cars. */
        public Registry(Kind kind,Collection<Integer> serviceDecks){
            profile=LiftCabinProfile.of(kind);
            if(profile.movingSideGlass())throw new IllegalArgumentException("legacy pilot cannot enter three-lane registry");
            docks=Collections.unmodifiableNavigableSet(new TreeSet<>(serviceDecks));
            if(docks.isEmpty())throw new IllegalArgumentException("no commissioned decks");
            int phase=Math.floorMod(docks.first(),Geometry.FLOOR_PITCH);
            if(docks.stream().anyMatch(y->Math.floorMod(y,Geometry.FLOOR_PITCH)!=phase))
                throw new IllegalArgumentException("inconsistent floor grid");
            limit=Math.min(profile.maxCars(),LiftConstruction.fleetMaxCars(kind,docks.size(),(docks.last()-docks.first())/Geometry.FLOOR_PITCH+1));
        }
        /** Production-facing factory requires logical floors (not guessed
         * deck Ys), so Express cannot accidentally commission floor 1..14. */
        public static Registry forShaft(Kind kind,int lobbyY,Collection<Integer> commissionedFloors){
            List<Integer> deckYs=new ArrayList<>();
            for(int floor:commissionedFloors){
                if(!LiftStopRules.permitted(kind,floor))throw new IllegalArgumentException("invalid stop: "+floor);
                deckYs.add(Geometry.floorY(lobbyY,floor));
            }
            return new Registry(kind,deckYs);
        }
        public boolean halted(){return halted;}
        public void halt(){halted=true;}
        private boolean inRange(Pose p){return p.deckY()>=docks.first()&&p.deckY()<=docks.last();}
        private boolean lane(int z){return z==UP_Z||z==DOWN_Z||z==DOCK_Z;}
        private boolean aligned(Pose p){return docks.contains(p.deckY());}
        private boolean sameRow(Pose a,Pose b){
            return Math.abs((long)a.deckY()-b.deckY())<profile.height();
        }
        public boolean commissioned(int deckY){return docks.contains(deckY);}
        public int limit(){return limit;}
        public int total(){return active.size()+dormant.size();}
        public Map<UUID,Pose> active(){return Collections.unmodifiableMap(active);}
        public Set<UUID> dormant(){return Collections.unmodifiableSet(dormant);}
        private Set<Cell> hull(Pose pose){
            HashSet<Cell> used=new HashSet<>();
            for(var e:PhysicalCabinEnvelope.shape(profile,pose.zOffset()).entrySet()){
                var c=e.getKey();used.add(new Cell(c.dx(),pose.deckY()+c.dy(),pose.zOffset()+c.dz()));
            }
            // Include the FREE passenger volume. Block-only comparison could
            // allow one car's glass into another car's occupied interior.
            for(int x=0;x<profile.movingFloorWidth();x++)for(int y=0;y<profile.height();y++)
                for(int z=pose.zOffset();z<pose.zOffset()+profile.depth();z++)
                    used.add(new Cell(x,pose.deckY()+y,z));
            return used;
        }
        private boolean overlap(Pose a,Pose b){
            var aCells=hull(a);
            for(Cell cell:hull(b))if(aCells.contains(cell))return true;
            return false;
        }
        public boolean overlaps(Pose a,Pose b){return overlap(a,b);}
        private boolean occupied(UUID except,Pose candidate){
            for(var e:active.entrySet())if(!e.getKey().equals(except)&&overlap(candidate,e.getValue()))return true;
            return false;
        }
        public boolean registerExisting(UUID id,Pose pose){
            if(halted||id==null||pose==null||!inRange(pose)||!lane(pose.zOffset())
                ||pose.zOffset()==DOCK_Z&&!aligned(pose)||total()>=limit||active.containsKey(id)
                ||dormant.contains(id)||occupied(id,pose))return false;
            if(crossingOwner!=null||!arriving.isEmpty())return false; // imports cannot invalidate a reservation
            for(Pose other:active.values())if(sameRow(pose,other)
                &&(pose.zOffset()==DOCK_Z||other.zOffset()==DOCK_Z))return false;
            active.put(id,pose);return true;
        }
        public boolean purchaseDormant(UUID id){
            if(halted||id==null||total()>=limit||active.containsKey(id)||dormant.contains(id))return false;
            dormant.add(id);return true;
        }
        /** A dormant EMPTY car can appear instantly only in an actually
         * unoccupied dock, where the NeoForge adapter still must validate all
         * materials and entity AABBs before committing world blocks. */
        public boolean canMaterialize(UUID id,Pose pose){
            if(halted||!dormant.contains(id)||pose==null||pose.zOffset()!=DOCK_Z
                ||!aligned(pose)||occupied(id,pose))return false;
            for(Pose p:active.values())if(sameRow(p,pose))return false;
            if(arriving.containsValue(pose.deckY()))return false;
            return true;
        }
        public boolean materialize(UUID id,Pose dock){
            if(!canMaterialize(id,dock))return false;
            dormant.remove(id);active.put(id,dock);return true;
        }
        public boolean retire(UUID id,boolean empty,boolean doorsClosed){
            var pose=active.get(id);
            if(halted||pose==null||pose.zOffset()!=DOCK_Z||!empty||!doorsClosed
                ||departing.contains(id)||Objects.equals(crossingOwner,id))return false;
            active.remove(id);dormant.add(id);return true;
        }
        /** Reserves a docked car's exit PRIOR to its first horizontal step.
         * Cars already in the crossing row have right of way to clear it. */
        public boolean departing(UUID id,boolean departingNow){
            var dock=active.get(id);
            if(halted||dock==null||Objects.equals(crossingOwner,id))return false;
            if(departingNow){
                if(dock.zOffset()!=DOCK_Z)return false;
                for(var e:active.entrySet())if(!e.getKey().equals(id)){
                    var p=e.getValue();
                    if((p.zOffset()==UP_Z||p.zOffset()==DOWN_Z)
                        &&p.deckY()<=dock.deckY()+4&&p.deckY()+4>=dock.deckY())return false;
                }
                departing.add(id);
            }else departing.remove(id);
            return true;
        }
        /** Claim a landing BEFORE entering its five-high row. Only a car
         * within one floor pitch and moving toward the stop can claim it.
         * Opposite-direction contenders therefore cannot both enter the row
         * intending to dock. Through traffic may still pass unclaimed rows. */
        public boolean reserveArrival(UUID id,int deckY){
            Pose p=active.get(id);
            if(halted||p==null||!docks.contains(deckY)||Objects.equals(crossingOwner,id)
                ||p.zOffset()!=UP_Z&&p.zOffset()!=DOWN_Z)return false;
            Integer previous=arriving.get(id);
            if(previous!=null)return previous==deckY;
            long delta=(long)deckY-p.deckY();
            if(Math.abs(delta)>Geometry.FLOOR_PITCH
                ||p.zOffset()==UP_Z&&delta<0||p.zOffset()==DOWN_Z&&delta>0)return false;
            Pose row=new Pose(deckY,DOCK_Z);
            if(arriving.containsValue(deckY))return false;
            for(var e:active.entrySet())if(!e.getKey().equals(id)&&sameRow(e.getValue(),row))return false;
            arriving.put(id,deckY);return true;
        }
        public boolean cancelArrival(UUID id){
            if(halted||Objects.equals(crossingOwner,id))return false;
            return arriving.remove(id)!=null;
        }
        /** Exclusive full-width horizontal reservation. A crossover must
         * check every intermediate Z footprint, not just its next block. */
        public boolean beginCrossing(UUID id,int goalZ){
            var p=active.get(id);
            if(halted||p==null||!aligned(p)||!lane(goalZ)||!lane(p.zOffset())
                ||p.zOffset()==goalZ||crossingOwner!=null)return false;
            // No direct UP/DOWN crossover; a reversal requires a completed dock.
            if(p.zOffset()!=DOCK_Z&&goalZ!=DOCK_Z)return false;
            if(p.zOffset()==DOCK_Z&&(!departing.contains(id)
                ||!departing.iterator().next().equals(id)))return false;
            if(goalZ==DOCK_Z&&!departing.isEmpty())return false;
            if(goalZ==DOCK_Z&&!Objects.equals(arriving.get(id),p.deckY()))return false;
            for(int z=Math.min(p.zOffset(),goalZ);z<=Math.max(p.zOffset(),goalZ);z++)
                if(occupied(id,new Pose(p.deckY(),z)))return false;
            crossingOwner=id;crossingTarget=goalZ;return true;
        }
        public boolean finishCrossing(UUID id){
            var p=active.get(id);
            if(halted||!Objects.equals(crossingOwner,id)||p==null||p.zOffset()!=crossingTarget)return false;
            crossingOwner=null;departing.remove(id);arriving.remove(id);return true;
        }
        public UUID crossingOwner(){return crossingOwner;}
        public Result checkStep(UUID id,Pose next){
            Pose from=active.get(id);
            if(halted||from==null||next==null||!inRange(next))return Result.INVALID;
            long dy=(long)next.deckY()-from.deckY(),dz=(long)next.zOffset()-from.zOffset();
            if(Math.abs(dy)+Math.abs(dz)!=1)return Result.INVALID;
            if(dy!=0){
                if(Objects.equals(crossingOwner,id))return Result.INVALID;
                if(from.zOffset()==UP_Z&&dy!=1||from.zOffset()==DOWN_Z&&dy!=-1
                    ||from.zOffset()!=UP_Z&&from.zOffset()!=DOWN_Z)return Result.INVALID;
                Integer landing=arriving.get(id);
                if(landing!=null&&(from.zOffset()==UP_Z&&next.deckY()>landing
                    ||from.zOffset()==DOWN_Z&&next.deckY()<landing))return Result.INVALID;
                for(var e:arriving.entrySet())if(!e.getKey().equals(id)){
                    Pose row=new Pose(e.getValue(),DOCK_Z);
                    if(sameRow(next,row)&&!sameRow(from,row))return Result.WAIT;
                }
                // A materialized dock owns its row. Do not let a new arrival
                // enter it while boarding/departing. Traffic already inside
                // an overlapping row can clear it, rather than freeze there.
                for(var e:active.entrySet())if(!e.getKey().equals(id)){
                    Pose p=e.getValue();
                    boolean reserved=p.zOffset()==DOCK_Z||Objects.equals(crossingOwner,e.getKey())
                        ||departing.contains(e.getKey());
                    if(reserved&&sameRow(next,p)&&!sameRow(from,p))return Result.WAIT;
                }
            }else{
                // Horizontal travel MUST hold a complete, immutable sweep
                // reservation, and can only advance toward its endpoint.
                if(!Objects.equals(crossingOwner,id))return Result.INVALID;
                if(Integer.signum(crossingTarget-from.zOffset())!=dz)return Result.INVALID;
            }
            if(occupied(id,next))return Result.WAIT;
            return Result.ALLOW;
        }
        /** Commit only AFTER successful physical one-block transaction. */
        public boolean commit(UUID id,Pose from,Pose next){
            if(!Objects.equals(active.get(id),from)||checkStep(id,next)!=Result.ALLOW)return false;
            active.put(id,next);return true;
        }
        /** Server-thread transaction bridge: registry advances only after a
         * verified physical step. Critical rollback failures latch the shaft. */
        public FleetBlockTransaction.Result movePhysical(FleetBlockTransaction.World world,int x,int z,
                UUID id,Pose next,Set<UUID> riders){
            Pose old=active.get(id);
            Result check=checkStep(id,next);
            if(check!=Result.ALLOW)return FleetBlockTransaction.Result.failure("traffic "+check);
            var result=FleetBlockTransaction.move(world,profile,x,z,old,next,riders);
            if(result.critical())halt();
            if(result.moved()&&!commit(id,old,next)){
                halt();return FleetBlockTransaction.Result.failure("CRITICAL: physical step committed but registry did not; halt whole shaft");
            }
            return result;
        }
        public boolean step(UUID id,Pose next){
            Pose old=active.get(id);return old!=null&&commit(id,old,next);
        }
        public boolean unregister(UUID id){
            // Removing an active pose silently would make its blocks appear
            // unowned and release a possibly occupied corridor. Retire first.
            if(halted||active.containsKey(id))return false;
            return dormant.remove(id);
        }
    }
}
