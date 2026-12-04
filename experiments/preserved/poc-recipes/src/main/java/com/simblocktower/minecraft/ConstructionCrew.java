package com.simblocktower.minecraft;

import com.simblocktower.core.*;
import com.simblocktower.core.ConstructionOrders.*;
import com.simblocktower.core.Geometry.Pos;
import com.simblocktower.core.RoomTemplate.Kind;
import com.simblocktower.core.RoomTemplate.Material;
import com.simblocktower.core.TowerWorld.*;
import com.simblocktower.core.TransitSystem.Node;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;

/** Physical job execution. The plan and payment live in the Tower snapshot;
 * workers are replaceable, never authoritative, and never teleport between
 * floors. No worker invents shell, room or elevator geometry.
 */
final class ConstructionCrew {
    private static final String TAG="sbt.crew.v1.";
    private static final int[][] CARDINAL_DIRECTIONS={{1,0},{-1,0},{0,1},{0,-1}};
    private final Map<UUID,Integer> workCursors=new HashMap<>();
    private final Map<UUID,Navigation> navigation=new HashMap<>();
    private int roundRobin;
    /** Ephemeral leases, never saved in place of the paid Job.finished ledger. */
    private record WorkTarget(UUID jobId,int index) {}
    private record FailedTarget(Pos pos,long retryAt) {}
    private final Map<UUID,WorkTarget> workTargets=new HashMap<>();
    /** An O(1) footprint lookup for unfinished SOLID cells of each paid job;
     * essential when an Express expansion carries thousands of cells. */
    private record PendingFootprint(int completeCount,Set<Pos> standingForbidden,Set<Pos> removals) {}
    private final Map<UUID,PendingFootprint> futureFeet=new HashMap<>();
    /** Proactive 3-second collision-box recovery; not the 60-second job stall fallback. */
    private final BuilderWorksiteGuard worksiteGuard=new BuilderWorksiteGuard();
    private final Map<UUID,FailedTarget> recentFailures=new HashMap<>();
    private final Map<UUID,Long> idleSince=new HashMap<>();
    private final Map<UUID,Long> blockedSince=new HashMap<>();
    private final Map<UUID,Long> lastRescue=new HashMap<>();
    private final Map<TeamKey,UUID> remoteRecovery=new HashMap<>();
    private final Map<UUID,Long> lastWork=new HashMap<>();
    private final Map<UUID,Long> firstObserved=new HashMap<>();
    /** Runtime-only per-job clock: time travelling NEVER accrues stall time. */
    private final Map<UUID,CrewRecoveryClock> recoveryClocks=new HashMap<>();
    /** A nudge is a real multi-tick walk to a supported corridor cell at
     * least TWO blocks away, not the old one-tick 0.18-block tremor. */
    private record RecoveryWalk(UUID jobId,BlockPos start,BlockPos goal,long issuedAt) {}
    private final Map<UUID,RecoveryWalk> recoveryWalks=new HashMap<>();
    private final Map<UUID,Vec3> seenPosition=new HashMap<>();
    private final Map<UUID,Long> lastMoved=new HashMap<>();
    /** A 2-pixel back-and-forth tremor is not meaningful route progress.
     * Only a two-block shift or a completed storey transfer refreshes the
     * worker's navigation deadline. The job recovery clock is independent. */
    private final Map<UUID,Vec3> routeProgressAnchor=new HashMap<>();
    private final Map<UUID,Long> routeProgressAt=new HashMap<>();
    private record VerticalTrip(int fromFloor,int destination,long started) {}
    private final Map<UUID,VerticalTrip> verticalTrips=new HashMap<>();
    private final Map<UUID,Long> nextRemoteTry=new HashMap<>();
    private final Map<UUID,Pos> lastCompleted=new HashMap<>();
    private record TeamKey(UUID towerId,int crewSlot) {}
    private final Map<TeamKey,Long> rallySince=new HashMap<>();
    private final Set<TeamKey> rallyReleased=new HashSet<>();
    /** Volatile worksite closure schedule; pending cells stay in paid Job.cells. */
    private final Map<UUID,Set<Pos>> deferredClosures=new HashMap<>();
    private final Map<TeamKey,Long> evacuationStarted=new HashMap<>();
    private final Map<TeamKey,Long> assemblyStarted=new HashMap<>();
    private final Set<TeamKey> assembled=new HashSet<>();
    private record Navigation(BlockPos target,List<BlockPos> path) {}
    interface Mutation {void run(Runnable operation);}
    interface Complete {void jobDone(Tower tower,Job job,ServerLevel level);}
    interface MovingSurface {boolean moving(Tower tower,Pos location,Material actual);}
    private static String tag(Tower t,int slot){return TAG+t.id+"."+slot;}
    static boolean isWorker(Entity e){return e!=null&&e.entityTags().stream().anyMatch(tag->tag.startsWith(TAG));}
    static void workerDied(Map<UUID,Tower> towers,UUID actor){
        for(Tower tower:towers.values())tower.constructionWorkers.entrySet().removeIf(e->e.getValue().equals(actor));
    }
    void reset(){workCursors.clear();navigation.clear();workTargets.clear();
        recentFailures.clear();idleSince.clear();blockedSince.clear();lastRescue.clear();futureFeet.clear();
        remoteRecovery.clear();lastWork.clear();firstObserved.clear();recoveryClocks.clear();recoveryWalks.clear();seenPosition.clear();lastMoved.clear();routeProgressAnchor.clear();routeProgressAt.clear();verticalTrips.clear();
        worksiteGuard.reset();
        nextRemoteTry.clear();lastCompleted.clear();rallySince.clear();rallyReleased.clear();
        deferredClosures.clear();evacuationStarted.clear();assemblyStarted.clear();assembled.clear();roundRobin=0;}
    /** One persisted worker identity per paid order.  The crew slot belongs
     * to the order, never to a shared worker pool. This eliminates a single
     * slow shell job starving the next facade or room order. */
    static final int MAX_CREWS=2048;
    static final int BUILDERS_PER_ORDER=3; // persisted crew-slot stride, not roster size
    static int membersFor(Job job){return job.type==Type.TRANSIT||job.type==Type.ELEVATOR?2:3;}
    static int workerSlot(Job job,int member){
        if(member<0||member>=membersFor(job))throw new IllegalArgumentException("builder member");
        return Math.addExact(Math.multiplyExact(job.crewSlot,BUILDERS_PER_ORDER),member);
    }
    private static Map<Integer,Job> pendingBySlot(Tower tower){
        Map<Integer,Job> result=new LinkedHashMap<>();
        for(Job job:tower.constructionJobs.values())if(!job.commissioned&&!job.complete()){
            if(job.crewSlot<0||job.crewSlot>=MAX_CREWS)continue;
            for(int member=0;member<membersFor(job);member++)result.put(workerSlot(job,member),job);
        }
        return result;
    }
    private static boolean inTower(Tower t,BlockPos p){
        return p.getX()>=t.minX&&p.getX()<=t.maxX
            &&p.getZ()>=t.frontZ()-1&&p.getZ()<=t.frontZ()+Geometry.DEPTH;
    }
    private static List<BlockPos> entries(Tower t,Job job,int slot){
        // Closest entrance to the actual pending work, rather than a random
        // spawn in the unfinished room. Outer rows are part of prepared land.
        int z=job.cells.getFirst().pos().z();
        ArrayList<BlockPos> list=new ArrayList<>();
        for(int endZ:new int[]{t.frontZ()-1,t.frontZ()+Geometry.DEPTH})
            for(int dx:new int[]{0,1,-1})
                list.add(new BlockPos(t.core.x()+dx,t.core.y()+1,endZ));
        // Vary spawn point and approach: same entrance, distinct starting tiles.
        int member=Math.floorMod(slot,BUILDERS_PER_ORDER);
        list.sort(Comparator.comparingInt((BlockPos at)->Math.abs(at.getZ()-z))
            .thenComparingInt(at->Math.floorMod(at.getX()-t.core.x()-member,3)));
        return list;
    }
    private static Villager spawn(ServerLevel level,Tower tower,int slot,Job job){
        for(BlockPos at:entries(tower,job,slot)){
            if(!ReceptionServices.prepareExteriorLanding(level,tower,at)
                ||!GuidedWalk.supported(level,at))continue;
            // Don't make three new workers occupy the same physical spawn cell.
            if(!level.getEntitiesOfClass(Entity.class,new AABB(at.getX(),at.getY(),at.getZ(),
                at.getX()+1,at.getY()+2,at.getZ()+1),Entity::isAlive).isEmpty())continue;
            Villager v=new Villager(EntityTypes.VILLAGER,level);
            v.setPos(at.getX()+.5,at.getY(),at.getZ()+.5);
            v.setNoAi(true);v.setPersistenceRequired();v.setCustomNameVisible(true);
            v.setCustomName(Component.literal("Builder "+(slot+1)));
            v.addTag(tag(tower,slot));
            if(!level.addFreshEntity(v))return null;
            tower.constructionWorkers.put(slot,v.getUUID());return v;
        }
        return null;
    }
    private static boolean withinReach(Villager actor,BlockPos site){
        // Arrival means the BODY is centered enough for a safe future-cell
        // test, not merely that the actor's feet entered this BlockPos.
        return actor.distanceToSqr(site.getX()+.5,site.getY(),site.getZ()+.5)<.12*.12;
    }
    /** Roof can be three blocks above the head-level floor, and the final
     * staircase tread is at Y+5.  Horizontal reach is a bounded 5x5 area;
     * actual worker placement uses a real supported standing block. */
    static int workFloor(Tower tower,Job job,Cell cell){
        if(job.type==Type.TRANSIT&&cell.material()==Material.STAIR)return job.floor;
        int y=cell.pos().y();
        int floor=Geometry.floorAt(tower.core.y(),y);
        if((cell.phase()==Phase.CEILING||cell.material()==Material.AIR)
            &&y>tower.core.y()&&Math.floorMod(y-tower.core.y(),Geometry.FLOOR_PITCH)==0)
            return floor-1;
        return floor;
    }
    /** A new upper-floor deck can be built while standing ON the previous
     * floor's existing roof block. Requiring Y+1 support on the unbuilt deck
     * deadlocked floor construction even with a valid stair/elevator route. */
    static int workingFeetY(Tower tower,Job job,Cell cell){
        int floor=workFloor(tower,job,cell);
        if(cell.material()==Material.FLOOR&&floor>0
            &&cell.pos().y()==Geometry.floorY(tower.core.y(),floor))return cell.pos().y();
        return Geometry.floorY(tower.core.y(),floor)+1;
    }
    private List<BlockPos> stands(ServerLevel level,Tower tower,Job job,Cell cell){
        Pos target=cell.pos();
        int y=workingFeetY(tower,job,cell);
        ArrayList<BlockPos> sites=new ArrayList<>();
        if(Math.abs(target.y()-y)>4)return sites;
        for(int dx=-2;dx<=2;dx++)for(int dz=-2;dz<=2;dz++){
            BlockPos at=new BlockPos(target.x()+dx,y,target.z()+dz);
            if(inTower(tower,at)&&CrewStairWorksitePolicy.safe(tower,job,new Pos(at.getX(),at.getY(),at.getZ()))
                &&!futureSolidOverlapsWorker(job,at)
                &&GuidedWalk.supportedForRoute(level,at))sites.add(at);
        }
        return sites;
    }
    /** A worksite is not safe if the same paid order is going to build a
     * full block into the worker's legs or head. Floor tiles UNDER the feet
     * are allowed; treads/ceiling demolition are handled by their own rules. */
    private boolean futureSolidOverlapsWorker(Job job,BlockPos feet){
        if(job==null)return false;
        PendingFootprint index=futureFeet.get(job.id);
        if(index==null||index.completeCount()!=job.finished.size()){
            index=new PendingFootprint(job.finished.size(),
                WorksiteObstructionPolicy.unfinishedSolidCells(job),
                WorksiteObstructionPolicy.unfinishedRemovals(job));
            futureFeet.put(job.id,index);
        }
        return WorksiteObstructionPolicy.overlaps(index.standingForbidden(),
            feet.getX()+.5,feet.getY(),feet.getZ()+.5)
            ||WorksiteObstructionPolicy.overFutureHole(index.removals(),
                feet.getX()+.5,feet.getY(),feet.getZ()+.5);
    }
    /** Actual 2D BFS through collision-free loaded floor cells, including
     * workshop interiors and the whole corridor. One search chooses the
     * NEAREST reachable worksite of the 5x5 work radius. The old code tried
     * many individual lobby-only searches and got stuck behind room glazing.
     * Do not treat closed solid doors, walls or lift shafts as walkable. */
    private static List<BlockPos> routeToSite(ServerLevel level,Tower t,BlockPos start,List<BlockPos> sites){
        return routeToSite(level,t,null,start,sites);
    }
    private static List<BlockPos> routeToSite(ServerLevel level,Tower t,Job job,BlockPos start,List<BlockPos> sites){
        return TowerLocalRouting.walk(level,t,start,sites,
            at->job==null||CrewStairWorksitePolicy.safe(t,job,
                new Pos(at.getX(),at.getY(),at.getZ())));
    }
    /** For a narrow unfinished lift, building from the nearest safe corridor
     * is preferable to sealing the workers INSIDE its door. The worker remains
     * physically at a supported corridor site; only the already-paid shaft
     * cell is installed from that scaffold position. One floor above/below
     * is permitted; no general distance build and no player displacement. */
    private boolean nearLiftScaffold(ServerLevel level,Tower tower,Job job,Cell cell,Villager actor){
        if(job.type!=Type.ELEVATOR)return false;
        BlockPos feet=actor.blockPosition();
        int workerFloor=Geometry.floorAt(tower.core.y(),feet.getY());
        if(Math.abs(workerFloor-workFloor(tower,job,cell))>1)return false;
        if(feet.getZ()!=tower.frontZ()+14&&feet.getZ()!=tower.frontZ()+15)return false;
        if(Math.abs(feet.getX()-cell.pos().x())>6)return false;
        return GuidedWalk.supportedForRoute(level,feet)
            &&CrewStairWorksitePolicy.safe(tower,job,new Pos(feet.getX(),feet.getY(),feet.getZ()))
            &&level.getBlockState(feet).isAir()&&level.getBlockState(feet.above()).isAir();
    }
    /** An operating stair landing is a better destination than the target
     * wall X on an unfinished upper floor, which may not yet have a certified
     * corridor. The ordinary local walking phase handles the last X leg. */
    private static int travelArrivalX(Tower tower,int floor,int workX){
        int best=workX,distance=Integer.MAX_VALUE;
        for(var link:tower.transitLinks.values()){
            if(!link.operating()||(link.lowerFloor()!=floor&&link.upperFloor()!=floor))continue;
            try{
                StairwayBlueprint.Plan p=StairwayBlueprint.plan(tower,link.lowerFloor(),link.x());
                int x=floor==link.lowerFloor()?p.lowerLanding().x():p.upperLanding().x();
                int d=Math.abs(x-workX);
                if(d<distance){best=x;distance=d;}
            }catch(IllegalArgumentException bad){/* damaged old link, skip */}
        }
        if(distance!=Integer.MAX_VALUE)return best;
        for(Room room:tower.rooms.values())if(room.floor==floor&&room.kind==Kind.ELEVATOR_SERVICE
            &&(room.status==Status.ACTIVE||room.everActive)){
            int x=room.leftX+room.kind.width/2,d=Math.abs(x-workX);
            if(d<distance){best=x;distance=d;}
        }
        return best;
    }
    /** The unfinished upper station cannot be a destination: no physical
     * elevator services a floor before its shaft, doors and hall exist. Work
     * from the nearest REAL corridor floor below instead, but never grant a
     * remote teleport or silently make the nonexistent floor reachable.
     * The existing 1-floor scaffold reach enforces the construction limit. */
    static int liftStagingFloor(ServerLevel level,Tower t,Job job,Cell cell){
        int desired=workFloor(t,job,cell);
        if(job.type!=Type.ELEVATOR||desired<=Geometry.MIN_BASEMENT_FLOOR)return desired;
        // A commissioned, operating transit stop on the target floor is an
        // actual destination only when it has an accessible corridor tile.
        if(hasLiftWorkCorridor(level,t,desired,cell.pos().x())
            &&hasVerticalLanding(t,desired))return desired;
        // Express skips FOURTEEN passenger stops. Its constructors must
        // stage from the highest ACTUALLY reachable hall below the shaft
        // work, not request a nonexistent cabin station at F1..F14.
        // Regular lifts retain the immediate-floor scaffold restriction.
        int first=desired-1;
        int last=ExpressShaftConstructionPolicy.tallExpress(job)?0:first;
        for(int below=first;below>=last;below--)
            if(hasLiftWorkCorridor(level,t,below,cell.pos().x())
                &&(below==0||hasVerticalLanding(t,below)))return below;
        return desired;
    }
    private static boolean hasVerticalLanding(Tower t,int floor){
        return t.transitLinks.values().stream().anyMatch(link->link.operating()
            &&(link.lowerFloor()==floor||link.upperFloor()==floor))
            ||t.rooms.values().stream().anyMatch(room->room.kind.fleetElevator()
                &&room.floor==floor&&room.status==Status.ACTIVE&&room.everActive);
    }
    private static boolean hasLiftWorkCorridor(ServerLevel level,Tower t,int floor,int x){
        if(floor<Geometry.MIN_BASEMENT_FLOOR||floor>=t.maxFloors)return false;
        int y=Geometry.floorY(t.core.y(),floor)+1;
        for(int dx=0;dx<=6;dx++)for(int atX:new int[]{x-dx,x+dx}){
            if(atX<t.minX||atX>t.maxX)continue;
            for(int dz:new int[]{Geometry.CORRIDOR_START_Z,Geometry.CORRIDOR_END_Z}){
                BlockPos feet=new BlockPos(atX,y,t.frontZ()+dz);
                if(GuidedWalk.supportedForRoute(level,feet)
                    &&level.getBlockState(feet).isAir()
                    &&level.getBlockState(feet.above()).isAir())return true;
            }
        }
        return false;
    }
    private boolean approach(ServerLevel level,Tower t,Villager actor,Job job,Cell cell){
        List<BlockPos> sites=stands(level,t,job,cell);
        if(sites.isEmpty())return false;
        for(BlockPos site:sites)if(withinReach(actor,site))return true;
        UUID id=actor.getUUID();BlockPos at=actor.blockPosition();
        Navigation last=navigation.get(id);
        List<BlockPos> route;
        if(last!=null&&last.target().equals(MinecraftWorldView.bp(cell.pos()))
            &&last.path().contains(at)&&GuidedWalk.supported(level,last.path().getLast())){
            route=last.path().subList(last.path().indexOf(at),last.path().size());
        }else{
            route=routeToSite(level,t,job,at,sites);
            if(route.isEmpty()){navigation.remove(id);return false;}
            navigation.put(id,new Navigation(MinecraftWorldView.bp(cell.pos()),route));
        }
        boolean moved=walkRoute(level,actor,route,route.getLast());
        if(!moved)navigation.remove(id);
        return moved;
    }
    private static boolean walkRoute(ServerLevel level,Villager actor,List<BlockPos> route,BlockPos goal){
        return GuidedWalk.followRoute(level,actor,route,.19);
    }
    /** A Builder inside a partly assembled shaft must not block the NEXT
     * paid block forever. Only known builders of this tower may be moved,
     * to a fully collision-checked corridor site on the SAME floor. No player,
     * visitor, lift passenger, foreign entity or unknown NPC is displaced.
     * Fail closed if the safe corridor is not built or is occupied. */
    private boolean relocateLiftCrewBlockers(ServerLevel level,Tower tower,Job job,BlockPos block){
        AABB target=new AABB(block.getX(),block.getY(),block.getZ(),
            block.getX()+1,block.getY()+1,block.getZ()+1);
        List<Entity> blocked=level.getEntitiesOfClass(Entity.class,target,Entity::isAlive);
        if(blocked.isEmpty())return true;
        if(blocked.stream().anyMatch(e->!(e instanceof Villager)
            ||!tower.constructionWorkers.containsValue(e.getUUID())))return false;
        Map<Entity,Vec3> originals=new LinkedHashMap<>();
        for(Entity moving:blocked){
            boolean found=false;
            int y=moving.blockPosition().getY();
            for(int delta=0;delta<=Math.min(20,tower.maxX-tower.minX)&&!found;delta++)
                for(int x:new int[]{block.getX()-delta,block.getX()+delta}){
                    if(x<tower.minX||x>tower.maxX||found)continue;
                    for(int dz:new int[]{Geometry.CORRIDOR_START_Z,Geometry.CORRIDOR_END_Z}){
                        BlockPos feet=new BlockPos(x,y,tower.frontZ()+dz);
                        if(!GuidedWalk.supportedForRoute(level,feet)
                            ||!CrewStairWorksitePolicy.safe(tower,job,new Pos(x,y,feet.getZ()))
                            ||futureSolidOverlapsWorker(job,feet))continue;
                        AABB body=new AABB(x+.2,y+.001,feet.getZ()+.2,
                            x+.8,y+1.95,feet.getZ()+.8);
                        if(!level.noBlockCollision(moving,body)
                            ||!level.getEntitiesOfClass(Entity.class,body,
                                e->e.isAlive()&&e!=moving).isEmpty())continue;
                        originals.put(moving,moving.position());
                        moving.teleportTo(x+.5,y,feet.getZ()+.5);
                        release(moving.getUUID());verticalTrips.remove(moving.getUUID());
                        blockedSince.remove(moving.getUUID());
                        found=true;break;
                    }
                }
            if(!found){
                for(var original:originals.entrySet())original.getKey().teleportTo(
                    original.getValue().x,original.getValue().y,original.getValue().z);
                return false;
            }
        }
        return true;
    }
    /** A paid static build is permitted to move an obstructing human/villager
     * only into a checked nearby safe cell. This is a LOCAL obstruction rescue,
     * not the crew's route planner; shaft and cabin operations stay stricter.
     * New FLOOR blocks lift someone standing IN that exact cell by one Y.
     * Foreign mobs, unloaded sites, moving lifts and unsafe destinations wait.
     */
    private boolean clearActors(ServerLevel level,Tower tower,Job job,Cell cell,Villager builder,BlockPos block){
        var hull=new AABB(block.getX(),block.getY(),block.getZ(),
            block.getX()+1,block.getY()+1,block.getZ()+1);
        List<Entity> blockers=level.getEntitiesOfClass(Entity.class,hull,Entity::isAlive);
        if(blockers.isEmpty())return true;
        if(cell.material()==Material.AIR)return false;
        if(job.type==Type.ELEVATOR)return relocateLiftCrewBlockers(level,tower,job,block);
        if(blockers.stream().anyMatch(a->!(a instanceof Villager)&&!(a instanceof ServerPlayer)))return false;
        Map<Entity,Vec3> originals=new LinkedHashMap<>();
        for(Entity actor:blockers){
            boolean moved=false;
            if(cell.material()==Material.FLOOR){
                BlockPos up=actor.blockPosition().above();
                if(level.hasChunkAt(up)
                    &&(!isWorker(actor)||CrewStairWorksitePolicy.safe(tower,job,new Pos(up.getX(),up.getY(),up.getZ())))
                    &&GuidedWalk.free(level,up)&&GuidedWalk.free(level,up.above())
                    &&level.getEntitiesOfClass(Entity.class,new AABB(up.getX(),up.getY(),up.getZ(),
                        up.getX()+1,up.getY()+2,up.getZ()+1),e->e.isAlive()&&e!=actor).isEmpty()){
                    originals.put(actor,actor.position());
                    actor.teleportTo(actor.getX(),actor.getY()+1,actor.getZ());moved=true;
                }
            }
            if(!moved){
                BlockPos from=actor.blockPosition();
                int[][] offsets={{1,0},{-1,0},{0,1},{0,-1},{2,0},{-2,0},{0,2},{0,-2}};
                for(int[] step:offsets){
                    BlockPos candidate=new BlockPos(from.getX()+step[0],from.getY(),from.getZ()+step[1]);
                    if(!inTower(tower,candidate)||!GuidedWalk.supported(level,candidate))continue;
                    if(isWorker(actor)&&(!CrewStairWorksitePolicy.safe(tower,job,
                        new Pos(candidate.getX(),candidate.getY(),candidate.getZ()))
                        ||futureSolidOverlapsWorker(job,candidate)))continue;
                    var target=new AABB(candidate.getX(),candidate.getY(),candidate.getZ(),
                        candidate.getX()+1,candidate.getY()+2,candidate.getZ()+1);
                    if(!level.getEntitiesOfClass(Entity.class,target,e->e.isAlive()&&e!=actor).isEmpty())continue;
                    if(!level.noBlockCollision(actor,new AABB(candidate.getX()+.201,candidate.getY()+.001,
                        candidate.getZ()+.201,candidate.getX()+.799,candidate.getY()+1.95,
                        candidate.getZ()+.799)))continue;
                    originals.put(actor,actor.position());
                    actor.teleportTo(candidate.getX()+.5,candidate.getY(),candidate.getZ()+.5);
                    if(isWorker(actor)){release(actor.getUUID());verticalTrips.remove(actor.getUUID());}
                    moved=true;break;
                }
            }
            if(!moved){
                for(var previous:originals.entrySet())previous.getKey().teleportTo(
                    previous.getValue().x,previous.getValue().y,previous.getValue().z);
                return false;
            }
        }
        return true;
    }
    /** Physical completion, not only a count of historical successful puts.
     * This catches a door half removed by neighbor updates or a worksite
     * changed while another Builder was finishing the same paid order. */
    private static void commissionIfComplete(Tower tower,Job job,ServerLevel level,
                                             MinecraftWorldView world,Complete completed){
        if(!job.complete()||job.commissioned)return;
        int reopened=ConstructionCompletionAudit.reopenMismatches(job,cell->
            level.hasChunkAt(MinecraftWorldView.bp(cell.pos()))
            &&(ConstructionCellAuthority.superseded(tower,job,cell)
                ||ConstructionCompletionAudit.physicallyMatches(tower,cell,world))
            &&!(job.type==Type.TRANSIT&&(
                level.getBlockState(MinecraftWorldView.bp(cell.pos())).is(SimBlockTowerMod.STAIR_MARKER.get())
                ||level.getBlockState(MinecraftWorldView.bp(cell.pos())).is(SimBlockTowerMod.ESCALATOR_MARKER.get()))));
        if(reopened>0)return; // same paid order, no new purchase or worker team
        job.commissioned=true;
        // Record before the completion callback persists the authoritative
        // snapshot. A failed callback rolls back both commissioned and the
        // newly claimed wall; the queued order remains payable exactly once.
        Set<Integer> prior=new HashSet<>(tower.paidWallColumns.getOrDefault(job.floor,Set.of()));
        ConstructionOrders.recordCompletedWall(tower,job);
        try{completed.jobDone(tower,job,level);}catch(RuntimeException failed){
            job.commissioned=false;
            if(prior.isEmpty())tower.paidWallColumns.remove(job.floor);
            else tower.paidWallColumns.put(job.floor,new TreeSet<>(prior));
            throw failed;
        }
    }
    /** True if the work step was physically executed. False means this item
     * remains paid and projected, and is retried after the worksite is cleared.
     */
    private boolean install(ServerLevel level,Tower tower,Job job,Cell cell,
                                   Villager worker,Mutation mutation,Complete completed,MovingSurface motor){
        return install(level,tower,job,cell,worker,mutation,completed,motor,false);
    }
    /** Remote mode is only authorized after *all* crew members stall. It
     * bypasses proximity, never geometry, ownership, support or protection. */
    private boolean install(ServerLevel level,Tower tower,Job job,Cell cell,
                                   Villager worker,Mutation mutation,Complete completed,
                                   MovingSurface motor,boolean remote){
        BlockPos block=MinecraftWorldView.bp(cell.pos());
        if(!level.hasChunkAt(block)||!level.isInWorldBounds(block))return false;
        // The exact model is canonical; no arbitrary room/corridor materials.
        MinecraftWorldView world=new MinecraftWorldView(level,tower.core.y(),tower.frontZ(),tower);
        Material found=world.read(cell.pos());
        // Paid lift excavation takes precedence over a previously ordered
        // roof slab. Finish its bookkeeping WITHOUT writing the wrong block;
        // closeout audit uses the same authority so it cannot resurrect it.
        if(ConstructionCellAuthority.superseded(tower,job,cell)){
            job.finished.add(cell.pos());
            commissionIfComplete(tower,job,level,world,completed);
            return true;
        }
        // Existing moving cabin skins are not generic construction cells,
        // even if a matching stone/glass happens to be underneath the worker.
        // This applies to every job type, not just elevator hatch demolition.
        if(motor.moving(tower,cell.pos(),found))return false;
        // A temporary Stair/Escalator controller visually reads as a stair,
        // but it is NOT a constructed stone tread. Never mark work complete
        // based only on that legacy marker material mapping.
        if(found==cell.material()&&!(job.type==Type.TRANSIT
            &&(level.getBlockState(block).is(SimBlockTowerMod.STAIR_MARKER.get())
                ||level.getBlockState(block).is(SimBlockTowerMod.ESCALATOR_MARKER.get())))){
            job.finished.add(cell.pos());
            commissionIfComplete(tower,job,level,world,completed);
            return true;
        }
        if(level.getBlockEntity(block)!=null||!level.getFluidState(block).isEmpty())return false;
        // ALL newly placed solids, including lift skins, stair treads and
        // remote operations, need a real face-adjacent block. A diagonal or
        // paid/ghost projection never counts as a physical anchor.
        if(!structurallySupported(level,job,cell))return false;
        // Every paired iron shaft door is the LAST item in an elevator job.
        // This is stronger than merely checking whether one individual door
        // happens to seal the route NOW: builders may still have pending work
        // inside, and a complete doorway would trap them on the next course.
        // The deferred closeout below runs only when the living crew is out.
        if(job.type==Type.ELEVATOR&&cell.material()==Material.ELEVATOR_DOOR
            &&job.cells.stream().anyMatch(c->!job.finished.contains(c.pos())
                &&c.material()!=Material.ELEVATOR_DOOR)){
            deferredClosures.computeIfAbsent(job.id,k->new LinkedHashSet<>()).add(cell.pos());
            return false;
        }
        // A new solid is postponed if it removes a currently usable corridor
        // exit for any member of the SAME crew. Never move NPCs out of an
        // enclosed shaft merely to allow a placement through their bodies.
        if(wouldSealCrewExit(level,tower,job,cell)){
            deferredClosures.computeIfAbsent(job.id,k->new LinkedHashSet<>()).add(cell.pos());
            return false;
        }
        boolean hatch=cell.material()==Material.AIR&&job.type==Type.ELEVATOR;
        // Never excavate the shaft cap while somebody is STANDING ON IT.
        // The existing block-intersection check looks at Y of the cap,
        // whereas a standing actor's collision body begins at cap Y+1.
        if(hatch){
            AABB aboveCap=new AABB(block.getX(),block.getY()+1,block.getZ(),
                block.getX()+1,block.getY()+3,block.getZ()+1);
            if(!level.getEntitiesOfClass(Entity.class,aboveCap,Entity::isAlive).isEmpty())return false;
        }
        boolean transit=job.type==Type.TRANSIT;
        StairwayBlueprint.Plan steps=null;
        if(transit){
            if(job.transitAnchorX==Integer.MIN_VALUE)return false;
            try{steps=StairwayBlueprint.plan(tower,job.floor,job.transitAnchorX);}
            catch(IllegalArgumentException invalid){return false;}
            boolean clearance=steps.clearance().contains(cell.pos());
            boolean tread=StairwayBlueprint.isStairCell(steps,cell.pos());
            boolean landing=cell.pos().equals(steps.upperLanding())||cell.pos().equals(steps.lowerLanding());
            boolean riser=steps.supports().contains(cell.pos());
            // Every destructive stair operation is backed by the canonical
            // corridor flight, not a general right to remove player's blocks.
            if(!clearance&&!tread&&!landing&&!riser)return false;
        }
        boolean safeHatch=hatch&&tower.rooms.values().stream().anyMatch(room->
            room.kind.isElevator()&&LiftConstruction.hatch(tower,room,cell.pos())
            &&cell.pos().x()>=room.leftX&&cell.pos().x()<=room.rightX());
        if(hatch){
            if(!safeHatch||motor.moving(tower,cell.pos(),found)||tower.playerPlacedPositions.contains(cell.pos()))return false;
            if(!level.getBlockState(block).is(Blocks.SMOOTH_STONE)
                &&!level.getBlockState(block).is(Blocks.QUARTZ_BLOCK))return false;
        }else if(transit){
            boolean ownController=(level.getBlockState(block).is(SimBlockTowerMod.STAIR_MARKER.get())
                    ||level.getBlockState(block).is(SimBlockTowerMod.ESCALATOR_MARKER.get()))
                &&cell.pos().x()==job.transitAnchorX
                &&cell.pos().z()==tower.frontZ()+TransitSystem.CORRIDOR_STAIR_Z
                &&(cell.pos().y()==Geometry.floorY(tower.core.y(),job.floor)+1
                    ||cell.pos().y()==Geometry.floorY(tower.core.y(),job.floor+1)+1);
            if((tower.playerPlacedPositions.contains(cell.pos())&&!ownController)
                ||motor.moving(tower,cell.pos(),found))return false;
            boolean cap=level.getBlockState(block).is(Blocks.SMOOTH_STONE)
                ||level.getBlockState(block).is(Blocks.QUARTZ_BLOCK);
            boolean natural=job.floor<0&&naturalStairFill(level,block);
            if(cell.material()==Material.AIR){
                if(!steps.clearance().contains(cell.pos())||(!cap&&!natural))return false;
            }else if(cell.material()==Material.STAIR){
                if(!StairwayBlueprint.isStairCell(steps,cell.pos())
                    &&!level.getBlockState(block).isAir())return false;
                if(!level.getBlockState(block).isAir()&&!cap&&!natural&&!ownController)return false;
            }else if(cell.material()==Material.FLOOR){
                if(!level.getBlockState(block).isAir()&&!natural&&!ownController)return false;
            }else return false;
        }else if(!world.canPlace(cell.pos(),cell.material())
            &&!world.canReplaceShell(cell.pos(),found,cell.material()))return false;
        int floor=workFloor(tower,job,cell);
        if(!remote&&!transit&&Geometry.floorAt(tower.core.y(),worker.blockPosition().getY())!=floor)return false;
        // Require physical proximity to a reachable worksite, not line-of-sight
        // hacks across a wall or a remote builder spawned on an upper floor.
        if(!remote){
            boolean near=false;
            for(BlockPos stand:stands(level,tower,job,cell))if(withinReach(worker,stand)){near=true;break;}
            if(!near||!clearActors(level,tower,job,cell,worker,block))return false;
        }else{
            // Remote rescue may NEVER displace someone from another floor.
            // The exception is a worker who is physically in the same nearby
            // shaft while this worker stands safely on its corridor scaffold.
            // Actual remote work from far away never moves entities.
            if(job.type==Type.ELEVATOR&&nearLiftScaffold(level,tower,job,cell,worker)){
                if(!relocateLiftCrewBlockers(level,tower,job,block))return false;
            }else{
                AABB occupied=new AABB(block.getX(),block.getY(),block.getZ(),
                    block.getX()+1,block.getY()+1,block.getZ()+1);
                if(!level.getEntitiesOfClass(Entity.class,occupied,Entity::isAlive).isEmpty())return false;
            }
        }
        final StairwayBlueprint.Plan flight=steps;
        mutation.run(()->{
            if(transit){
                if(cell.material()==Material.STAIR){
                    // Keep the exact actual stair orientation from the approved
                    // five-step plan, never the default north-facing variant.
                    var stair=flight.steps().stream().filter(st->st.block().equals(cell.pos())).findFirst().orElseThrow();
                    Direction facing=switch(stair.uphill()){
                        case EAST->Direction.EAST;case WEST->Direction.WEST;case NORTH->Direction.NORTH;
                    };
                    level.setBlock(block,Blocks.STONE_STAIRS.defaultBlockState()
                        .setValue(BlockStateProperties.HORIZONTAL_FACING,facing),3);
                }else world.put(cell.pos(),cell.material());
            }else world.put(cell.pos(),cell.material());
        });
        tower.changed(cell.pos());
        if(transit)tower.playerPlacedPositions.remove(cell.pos());
        job.finished.add(cell.pos());
        Set<Pos> held=deferredClosures.get(job.id);
        if(held!=null){held.remove(cell.pos());if(held.isEmpty())deferredClosures.remove(job.id);}
        commissionIfComplete(tower,job,level,world,completed);
        return true;
    }
    private static boolean naturalStairFill(ServerLevel level,BlockPos p){
        var b=level.getBlockState(p);
        return b.is(Blocks.DIRT)||b.is(Blocks.GRASS_BLOCK)||b.is(Blocks.STONE)
            ||b.is(Blocks.DEEPSLATE)||b.is(Blocks.TUFF)||b.is(Blocks.ANDESITE)
            ||b.is(Blocks.DIORITE)||b.is(Blocks.GRANITE)||b.is(Blocks.GRAVEL)
            ||b.is(Blocks.CLAY)||b.is(Blocks.SAND);
    }
    /** A real physical block is required directly on one of the six faces.
     * Never regard a diagonal, ghost blueprint, fluid or decoration as a
     * connection. Same invariant for Shell, rooms, stairs and lift shafts.
     * AIR is excavation, not the placement of a floating block.
     */
    static boolean structurallySupported(ServerLevel level,Job job,Cell cell){
        BlockPos at=MinecraftWorldView.bp(cell.pos());
        if(!level.isInWorldBounds(at)||!level.hasChunkAt(at))return false;
        if(cell.material()==Material.AIR)return true;
        // Canonical diagonal stair treads are the ONLY exception to six-face
        // physical support. install() validates the exact paid flight cells.
        if(job.type==Type.TRANSIT&&cell.material()==Material.STAIR
            &&job.transitAnchorX!=Integer.MIN_VALUE&&job.cells.contains(cell))return true;
        // Replacement is also placement: the existing target block itself
        // must not count as its own support. Only a DIFFERENT adjacent cell
        // can make a new solid legal, including any remote replacement.
        for(Direction face:Direction.values()){
            BlockPos adjacent=at.relative(face);
            if(level.isInWorldBounds(adjacent)&&level.hasChunkAt(adjacent)
                &&level.getFluidState(adjacent).isEmpty()
                &&!level.getBlockState(adjacent).getCollisionShape(level,adjacent).isEmpty())return true;
        }
        return false;
    }
    /** Ask whether placing this paid cell would remove the LAST physically
     * traversable 2-high route from a worksite to the same-floor corridor.
     * No world mutation and no marker/ghost bypass occur during the probe.
     * Check all currently loaded team members on the affected Y plane. */
    static boolean wouldSealCrewExit(ServerLevel level,Tower t,Job job,Cell cell){
        if(cell.material()==Material.AIR)return false;
        BlockPos placed=MinecraftWorldView.bp(cell.pos());
        for(int m=0;m<membersFor(job);m++){
            UUID id=t.constructionWorkers.get(workerSlot(job,m));
            Entity e=id==null?null:level.getEntity(id);
            if(!(e instanceof Villager v)||!v.isAlive())continue;
            BlockPos feet=v.blockPosition();
            if(placed.getY()!=feet.getY()&&placed.getY()!=feet.getY()+1)continue;
            // Don't stall unrelated jobs if a worker was already trapped.
            if(hasCorridorPath(level,t,feet,null)
                &&!hasCorridorPath(level,t,feet,placed))return true;
        }
        return false;
    }
    private static boolean hasCorridorPath(ServerLevel level,Tower t,BlockPos feet,BlockPos blocked){
        if(!inTower(t,feet))return false;
        Deque<BlockPos> q=new ArrayDeque<>();Set<BlockPos> seen=new HashSet<>();
        q.add(feet);seen.add(feet);
        for(int explored=0;!q.isEmpty()&&explored<1600;explored++){
            BlockPos at=q.removeFirst();
            if(at.getZ()>=t.frontZ()+14&&at.getZ()<=t.frontZ()+15
                &&at.getX()>=t.minX&&at.getX()<=t.maxX
                &&(blocked==null||!at.equals(blocked)&&!at.above().equals(blocked)))return true;
            for(int[] d:CARDINAL_DIRECTIONS){
                BlockPos n=at.offset(d[0],0,d[1]);
                if(!inTower(t,n)||!seen.add(n)
                    ||blocked!=null&&(n.equals(blocked)||n.above().equals(blocked))
                    ||!GuidedWalk.supportedForRoute(level,n))continue;
                q.addLast(n);
            }
        }
        return false;
    }
    private boolean finalClosuresOnly(Job job){
        Set<Pos> deferred=deferredClosures.get(job.id);
        if(deferred==null||deferred.isEmpty())return false;
        for(Cell c:job.cells)if(!job.finished.contains(c.pos())&&!deferred.contains(c.pos()))return false;
        return true;
    }
    /** The last two doorway blocks are auto-finished only once the FULL
     * living crew is out, on supported corridor tiles. Unloaded colleagues
     * veto commit; late game state changes simply leave paid cells pending. */
    private void finishClosures(ServerLevel level,Tower t,Job job,Villager actor,
                                long tick,Mutation mutation,Complete completed,MovingSurface motor){
        TeamKey team=new TeamKey(t.id,job.crewSlot);
        long since=evacuationStarted.computeIfAbsent(team,k->tick);
        boolean crewOut=true;
        for(int m=0;m<membersFor(job);m++){
            UUID id=t.constructionWorkers.get(workerSlot(job,m));
            Entity entity=id==null?null:level.getEntity(id);
            if(!(entity instanceof Villager member)||!member.isAlive()){crewOut=false;continue;}
            BlockPos at=member.blockPosition();
            boolean safe=at.getZ()>=t.frontZ()+14&&at.getZ()<=t.frontZ()+15
                &&CrewStairWorksitePolicy.safe(t,job,new Pos(at.getX(),at.getY(),at.getZ()))
                &&GuidedWalk.supportedForRoute(level,at)
                &&job.cells.stream().noneMatch(c->!job.finished.contains(c.pos())
                    &&member.getX()+.3>c.pos().x()&&member.getX()-.3<c.pos().x()+1
                    &&member.getZ()+.3>c.pos().z()&&member.getZ()-.3<c.pos().z()+1
                    &&member.getY()+1.95>c.pos().y()&&member.getY()<c.pos().y()+1);
            if(safe)continue;
            crewOut=false;
            if(!member.getUUID().equals(actor.getUUID()))continue;
            ArrayList<BlockPos> hall=new ArrayList<>();
            for(int x=t.minX;x<=t.maxX;x++)for(int dz:new int[]{14,15}){
                BlockPos p=new BlockPos(x,at.getY(),t.frontZ()+dz);
                if(GuidedWalk.supportedForRoute(level,p)
                    &&CrewStairWorksitePolicy.safe(t,job,new Pos(p.getX(),p.getY(),p.getZ())))hall.add(p);
            }
            List<BlockPos> route=routeToSite(level,t,at,hall);
            if(route.size()>1)GuidedWalk.followRoute(level,member,route,.19);
            else if(route.size()==1){
                BlockPos center=route.getFirst();
                GuidedWalk.step(level,member,center.getX()+.5,center.getY(),center.getZ()+.5,.19);
            }else if(job.id.equals(remoteRecovery.get(team)))
                corridorRescue(level,t,job,member,tick);
        }
        if(!crewOut)return;
        // Ordinary install() still checks block entities, money-independent
        // canonical geometry, collision, support, ownership and live shafts.
        for(Cell cell:job.cells){
            if(job.finished.contains(cell.pos())||!deferredClosures.getOrDefault(job.id,Set.of()).contains(cell.pos()))continue;
            if(install(level,t,job,cell,actor,mutation,completed,motor,true)){
                constructionProgress(job,tick);evacuationStarted.remove(team);
            }
            return;
        }
    }
    private void release(UUID worker){workTargets.remove(worker);navigation.remove(worker);}
    private void failed(UUID worker,Cell cell,long tick){
        recentFailures.put(worker,new FailedTarget(cell.pos(),tick+80));release(worker);
    }
    private static Pos actorPosition(Villager actor){
        BlockPos at=actor.blockPosition();return new Pos(at.getX(),at.getY(),at.getZ());
    }
    /** One reservation per active member of this paid crew. An idle builder
     * does not steal a neighbor's 5x5x5 reach cube. */
    private Map<UUID,Pos> crewReservations(Job job,UUID self){
        Map<UUID,Pos> result=new HashMap<>();
        for(var e:workTargets.entrySet())if(!e.getKey().equals(self)
            &&e.getValue().jobId().equals(job.id)){
            int index=e.getValue().index();
            if(index>=0&&index<job.cells.size()&&!job.finished.contains(job.cells.get(index).pos()))
                result.put(e.getKey(),job.cells.get(index).pos());
        }
        return result;
    }
    /** Allocated on completion, obstruction, or first arrival only. Target is
     * stable on ordinary ticks, so BFS and walking do not continuously reset.
     */
    private Cell chooseWork(ServerLevel level,Tower tower,Job job,Villager actor,long tick,boolean nearest){
        UUID worker=actor.getUUID();Map<UUID,Pos> reserved=crewReservations(job,worker);
        FailedTarget failed=recentFailures.get(worker);
        int priority=Integer.MAX_VALUE;ArrayList<Cell> options=new ArrayList<>();
        Set<Pos> deferred=deferredClosures.getOrDefault(job.id,Set.of());
        int activeExpress=ExpressShaftConstructionPolicy.tallExpress(job)
            ?ExpressShaftConstructionPolicy.activeFloor(job,tower.core.y(),deferred):Integer.MIN_VALUE;
        for(Cell cell:job.cells){
            if(job.finished.contains(cell.pos())||deferred.contains(cell.pos())
                ||(activeExpress!=Integer.MIN_VALUE
                    &&ExpressShaftConstructionPolicy.sliceFloor(tower.core.y(),cell)!=activeExpress)
                ||!structurallySupported(level,job,cell)
                ||!ConstructionWorkPlanner.freeOfCrew(cell.pos(),worker,reserved)
                ||failed!=null&&tick<failed.retryAt()&&cell.pos().equals(failed.pos()))continue;
            int rank=ConstructionWorkPlanner.rank(job,cell);
            // An elevator spanning several storeys must be built bottom-up:
            // don't strand its builders at an upper target before a physical
            // journey to that storey exists. All cells in one 5-high pitch
            // share the same floor bucket, including a ceiling at Y+4.
            if(job.type==Type.ELEVATOR){
                int lowest=job.cells.stream().mapToInt(c->c.pos().y()).min().orElse(cell.pos().y());
                rank+=10*Math.floorDiv(cell.pos().y()-lowest,Geometry.FLOOR_PITCH);
            }
            if(rank<priority){priority=rank;options.clear();}
            if(rank==priority)options.add(cell);
        }
        Pos origin=nearest?lastCompleted.getOrDefault(worker,actorPosition(actor)):actorPosition(actor);
        Cell chosen=ConstructionWorkPlanner.select(options,origin,!nearest,
            new Random(Objects.hash(job.id,worker,tick)));
        if(chosen!=null){
            // Do not use a shared global cursor: members own different targets.
            workTargets.put(worker,new WorkTarget(job.id,job.cells.indexOf(chosen)));
            idleSince.remove(worker);
        }
        return chosen;
    }
    private void waitAwayFromWork(ServerLevel level,Tower t,Villager worker,long tick){
        long since=idleSince.computeIfAbsent(worker.getUUID(),unused->tick);
        if(tick-since<100||tick%2!=0)return;
        int feet=worker.blockPosition().getY();
        ArrayList<BlockPos> alternatives=new ArrayList<>();
        for(int z:new int[]{t.frontZ()+14,t.frontZ()+15})for(int dx:new int[]{-2,2,-1,1,0}){
            BlockPos p=new BlockPos(t.core.x()+dx,feet,z);
            if(GuidedWalk.supportedForRoute(level,p)
                &&CrewStairWorksitePolicy.safe(t,null,new Pos(p.getX(),p.getY(),p.getZ())))alternatives.add(p);
        }
        List<BlockPos> route=routeToSite(level,t,worker.blockPosition(),alternatives);
        if(route.size()>1)GuidedWalk.followRoute(level,worker,route,.17);
    }
    private void observeWork(Job job,Villager actor,long tick){
        UUID id=actor.getUUID();
        firstObserved.putIfAbsent(job.id,tick);
        Vec3 before=seenPosition.put(id,actor.position());
        if(before==null||before.distanceToSqr(actor.position())>.0025)
            lastMoved.put(id,tick);
        Vec3 anchor=routeProgressAnchor.putIfAbsent(id,actor.position());
        if(anchor==null){routeProgressAt.put(id,tick);return;}
        double dx=anchor.x-actor.getX(),dz=anchor.z-actor.getZ();
        if(dx*dx+dz*dz>=4.0||Math.abs(anchor.y-actor.getY())>=.9){
            routeProgressAnchor.put(id,actor.position());routeProgressAt.put(id,tick);
        }
    }
    /** A job first starts its recovery clock only at a true worksite, not
     * when it was purchased, spawned or assigned a lift route. */
    private void armAtWorksite(Job job,long tick){
        recoveryClocks.computeIfAbsent(job.id,unused->new CrewRecoveryClock()).startAtWorksite(tick);
    }
    private void constructionProgress(Job job,long tick){
        lastWork.put(job.id,tick);
        recoveryClocks.computeIfAbsent(job.id,unused->new CrewRecoveryClock()).blockPlaced(tick);
        if(!ExpressShaftConstructionPolicy.tallExpress(job)||job.complete())
            remoteRecovery.entrySet().removeIf(e->e.getValue().equals(job.id));
        recoveryWalks.entrySet().removeIf(e->e.getValue().jobId().equals(job.id));
    }
    /** Recovery is not eligible while ANY teammate is travelling, changing
     * floors, riding a cabin, unloading, or has not reached the same floor. */
    private boolean allWorkersAtWorkFloor(ServerLevel level,Tower tower,Job job,TowerVisitorTraffic traffic){
        Integer sharedFloor=null;
        for(int member=0;member<membersFor(job);member++){
            UUID id=tower.constructionWorkers.get(workerSlot(job,member));
            if(id==null)return false;
            Entity e=level.getEntity(id);
            if(!(e instanceof Villager actor)||!actor.isAlive()
                ||!level.hasChunkAt(actor.blockPosition())
                ||verticalTrips.containsKey(id)||traffic.workerAssigned(id)
                ||traffic.workerOnTransport(id))return false;
            int floor=Geometry.floorAt(tower.core.y(),actor.blockPosition().getY());
            if(sharedFloor==null)sharedFloor=floor;
            else if(sharedFloor!=floor)return false;
        }
        return true;
    }
    /** When one Builder is standing at the WORKSITE while another is stuck
     * requesting an impossible floor, refusing recovery forever is worse than
     * a last-resort action. The clock is already armed by reaching the site;
     * this exception requires 30 seconds of no real horizontal progress,
     * never a cabin ride or moving stairway. Travelling crews remain paused. */
    private boolean strandedAfterWorkStarted(ServerLevel level,Tower tower,Job job,
                                             TowerVisitorTraffic traffic,long tick){
        CrewRecoveryClock clock=recoveryClocks.get(job.id);
        if(clock==null||!clock.started())return false;
        boolean staged=false,stalled=false;
        for(int m=0;m<membersFor(job);m++){
            UUID id=tower.constructionWorkers.get(workerSlot(job,m));
            if(id==null)return false;
            Entity entity=level.getEntity(id);
            if(!(entity instanceof Villager v)||!v.isAlive()||!level.hasChunkAt(v.blockPosition())
                ||traffic.workerOnTransport(id))return false;
            BlockPos at=v.blockPosition();
            int floor=Geometry.floorAt(tower.core.y(),at.getY());
            // The intended staging floor is per worker's own paid cell,
            // not merely any floor with a service-hall tile. Otherwise a
            // stranded colleague at F0 is wrongly classified as ready while
            // another worker is already building on F1.
            int expected=job.floor;
            WorkTarget target=workTargets.get(id);
            if(target!=null&&target.jobId().equals(job.id)
                &&target.index()>=0&&target.index()<job.cells.size())
                expected=liftStagingFloor(level,tower,job,job.cells.get(target.index()));
            boolean atOwnWorksite=floor==expected
                &&(job.type!=Type.ELEVATOR
                    ||hasLiftWorkCorridor(level,tower,floor,at.getX()));
            if(atOwnWorksite)staged=true;
            boolean travelling=traffic.workerAssigned(id)||verticalTrips.containsKey(id);
            if((travelling||!atOwnWorksite)
                &&tick-routeProgressAt.getOrDefault(id,tick)>=600)stalled=true;
        }
        return staged&&stalled;
    }
    /** Destination of a soft move is >= 2 BLOCKS away on a cardinal axis
     * and has an unobstructed, supported corridor path. No teleport, blocks
     * placed, entities pushed, or new paid cells are introduced. */
    private void nudgeCrewToCorridor(ServerLevel level,Tower tower,Job job,long tick){
        Set<BlockPos> reserved=new HashSet<>();
        for(int member=0;member<membersFor(job);member++){
            UUID id=tower.constructionWorkers.get(workerSlot(job,member));
            Entity entity=id==null?null:level.getEntity(id);
            if(!(entity instanceof Villager actor)||!actor.isAlive())continue;
            BlockPos here=actor.blockPosition();
            List<BlockPos> candidates=new ArrayList<>();
            int y=here.getY();
            for(int dx=0;dx<=8;dx++)for(int x:new int[]{here.getX()-dx,here.getX()+dx}){
                if(x<tower.minX||x>tower.maxX)continue;
                for(int z:new int[]{tower.frontZ()+Geometry.CORRIDOR_START_Z,
                    tower.frontZ()+Geometry.CORRIDOR_END_Z}){
                    // One cardinal axis must carry the ENTIRE movement;
                    // diagonal short-cuts do not count as a two-block nudge.
                    if(!RecoveryNudgePolicy.cardinalDisplacement(
                        here.getX(),here.getZ(),x,z))continue;
                    BlockPos hall=new BlockPos(x,y,z);
                    if(reserved.contains(hall)||!GuidedWalk.supportedForRoute(level,hall)
                        ||futureSolidOverlapsWorker(job,hall)
                        ||!CrewStairWorksitePolicy.safe(tower,job,new Pos(x,y,z)))continue;
                    AABB body=new AABB(x+.2,y+.01,z+.2,x+.8,y+1.95,z+.8);
                    if(!level.noBlockCollision(actor,body)
                        ||!level.getEntitiesOfClass(Entity.class,body,
                            e->e.isAlive()&&e!=actor).isEmpty())continue;
                    candidates.add(hall);
                }
            }
            List<BlockPos> route=routeToSite(level,tower,job,here,candidates);
            if(route.size()<=2)continue; // a real journey, never one jitter tick
            BlockPos destination=route.getLast();
            reserved.add(destination);
            release(id); // do not let old task steering override the soft move
            recoveryWalks.put(id,new RecoveryWalk(job.id,here,destination,tick));
        }
    }
    /** Continue the nudge on EVERY local builder tick, not merely on the
     * single tick when the recovery clock fired. Give it up to ten seconds,
     * then await the next nudge / last resort under the same work clock. */
    private boolean followRecoveryWalk(ServerLevel level,Tower tower,Job job,Villager actor,long tick){
        UUID id=actor.getUUID();RecoveryWalk walk=recoveryWalks.get(id);
        if(walk==null)return false;
        if(!walk.jobId().equals(job.id)||tick-walk.issuedAt()>200
            ||actor.blockPosition().getY()!=walk.start().getY()){
            recoveryWalks.remove(id);return false;
        }
        BlockPos goal=walk.goal();
        if(actor.distanceToSqr(goal.getX()+.5,goal.getY(),goal.getZ()+.5)<.15*.15){
            recoveryWalks.remove(id);release(id);return false;
        }
        if(!GuidedWalk.supportedForRoute(level,goal)
            ||futureSolidOverlapsWorker(job,goal)){
            recoveryWalks.remove(id);return false;
        }
        List<BlockPos> route=routeToSite(level,tower,job,actor.blockPosition(),List.of(goal));
        if(route.isEmpty()){
            // Another Builder may temporarily cross the hallway. Do not
            // let task steering immediately drive us back into the wall.
            return true;
        }
        GuidedWalk.followRoute(level,actor,route,.19);
        return true;
    }
    /** One active job, one clock: never count the crew's travel time. Two
     * 15/30-s multi-block nudges precede the 60-s last-resort threshold for
     * the pre-existing collision-checked corridor rescue / remote fallback. */
    private void activateRemote(ServerLevel level,Tower tower,Job job,long tick,TowerVisitorTraffic traffic){
        if(job.complete()||job.commissioned)return;
        TeamKey key=new TeamKey(tower.id,job.crewSlot);
        if(remoteRecovery.containsKey(key))return;
        CrewRecoveryClock clock=recoveryClocks.get(job.id);
        if(clock==null||!clock.started())return;
        CrewRecoveryClock.Step step=clock.advance(tick,
            allWorkersAtWorkFloor(level,tower,job,traffic)
                ||strandedAfterWorkStarted(level,tower,job,traffic,tick));
        if(step==CrewRecoveryClock.Step.NUDGE){
            nudgeCrewToCorridor(level,tower,job,tick);return;
        }
        if(step!=CrewRecoveryClock.Step.LAST_RESORT)return;
        if(remoteRecovery.putIfAbsent(key,job.id)!=null)return;
        recoveryWalks.entrySet().removeIf(e->e.getValue().jobId().equals(job.id));
        for(int member=0;member<membersFor(job);member++){
            UUID id=tower.constructionWorkers.get(workerSlot(job,member));
            if(id!=null){release(id);blockedSince.remove(id);}
        }
    }
    /** Prefer genuine walking to the hallway. Once the entire crew has
     * deadlocked, permit ONE safe rescue teleport, never into a block, an
     * unloaded chunk, another entity, or a future piece of the paid job. */
    private boolean corridorRescue(ServerLevel level,Tower t,Job job,Villager actor,long tick){
        BlockPos here=actor.blockPosition();UUID id=actor.getUUID();
        if(!level.hasChunkAt(here))return false;
        if(here.getZ()>=t.frontZ()+14&&here.getZ()<=t.frontZ()+15
            &&here.getX()>=t.minX&&here.getX()<=t.maxX
            &&GuidedWalk.supported(level,here)
            &&level.noBlockCollision(actor,new AABB(actor.getX()-.299,actor.getY()+.001,actor.getZ()-.299,
                actor.getX()+.299,actor.getY()+1.95,actor.getZ()+.299))
            &&CrewStairWorksitePolicy.safe(t,job,new Pos(here.getX(),here.getY(),here.getZ()))
            &&!futureSolidOverlapsWorker(job,here))
            return true;
        LinkedHashSet<Integer> elevations=new LinkedHashSet<>();
        elevations.add(here.getY());elevations.add(t.core.y()+1);
        for(int f=0;f<t.maxFloors;f++)elevations.add(Geometry.floorY(t.core.y(),f)+1);
        BlockPos best=null;
        for(int y:elevations){
            for(int dx=0;dx<=Math.min(24,t.maxX-t.minX);dx++){
                for(int x:new int[]{here.getX()-dx,here.getX()+dx}){
                    if(x<t.minX||x>t.maxX)continue;
                    for(int z:new int[]{t.frontZ()+15,t.frontZ()+14}){
                        BlockPos p=new BlockPos(x,y,z);
                        if(!GuidedWalk.supported(level,p)
                            ||!CrewStairWorksitePolicy.safe(t,job,new Pos(x,y,z))
                            ||futureSolidOverlapsWorker(job,p))continue;
                        AABB body=new AABB(x+.201,y+.001,z+.201,x+.799,y+1.95,z+.799);
                        if(!level.noBlockCollision(actor,body)
                            ||!level.getEntitiesOfClass(Entity.class,body,e->e.isAlive()&&e!=actor).isEmpty())continue;
                        best=p;break;
                    }
                    if(best!=null)break;
                }
                if(best!=null)break;
            }
            if(best!=null)break;
        }
        if(best==null)return false;
        List<BlockPos> route=here.getY()==best.getY()?routeToSite(level,t,here,List.of(best)):List.of();
        if(route.size()>1){
            GuidedWalk.followRoute(level,actor,route,.19);
            return false;
        }
        if(tick-lastRescue.getOrDefault(id,-10000L)<80)return false;
        actor.teleportTo(best.getX()+.5,best.getY(),best.getZ()+.5);
        navigation.remove(id);lastRescue.put(id,tick);return true;
    }
    /** Remote execution still uses the SAME paid Cell and install guards.
     * Strictly bounded to one mutation per worker/pass; if all remaining
     * targets lack physical 6-face anchors, the job waits unfinished. */
    private void tickRemote(ServerLevel level,Tower tower,Job job,Villager actor,
                            long tick,Mutation mutation,Complete completed,MovingSurface motor){
        if(!corridorRescue(level,tower,job,actor,tick))return;
        if(tick<nextRemoteTry.getOrDefault(job.id,0L))return;
        ArrayList<Cell> eligible=new ArrayList<>();int minRank=Integer.MAX_VALUE;
        Set<Pos> deferred=deferredClosures.getOrDefault(job.id,Set.of());
        int activeExpress=ExpressShaftConstructionPolicy.tallExpress(job)
            ?ExpressShaftConstructionPolicy.activeFloor(job,tower.core.y(),deferred):Integer.MIN_VALUE;
        for(Cell cell:job.cells){
            if(job.finished.contains(cell.pos())||deferred.contains(cell.pos())
                ||(activeExpress!=Integer.MIN_VALUE
                    &&ExpressShaftConstructionPolicy.sliceFloor(tower.core.y(),cell)!=activeExpress)
                ||!structurallySupported(level,job,cell))continue;
            int rank=ConstructionWorkPlanner.rank(job,cell);
            if(rank<minRank){eligible.clear();minRank=rank;}
            if(rank==minRank)eligible.add(cell);
        }
        eligible.sort(Comparator.comparingLong((Cell c)->ConstructionWorkPlanner.distance(
            lastCompleted.getOrDefault(actor.getUUID(),actorPosition(actor)),c.pos())));
        for(Cell cell:eligible){
            if(install(level,tower,job,cell,actor,mutation,completed,motor,true)){
                constructionProgress(job,tick);lastCompleted.put(actor.getUUID(),cell.pos());
                nextRemoteTry.remove(job.id);return;
            }
        }
        // Retry periodically: a player may clear a blockage or finish an
        // adjacent support, but never spin expensive searches every tick.
        nextRemoteTry.put(job.id,tick+40);
    }
    /** Two-person transit crews rendezvous on the room/shaft corridor side
     * BEFORE picking the first cell. All movement uses the real walking
     * solver, and an inaccessible entry cannot suspend a paid order forever. */
    private boolean gatherAtSite(ServerLevel level,Tower t,Job job,Villager actor,long tick){
        if(job.type!=Type.TRANSIT&&job.type!=Type.ELEVATOR)return true;
        TeamKey key=new TeamKey(t.id,job.crewSlot);
        if(assembled.contains(key))return true;
        long since=assemblyStarted.computeIfAbsent(key,k->tick);
        int anchor=job.type==Type.TRANSIT?job.transitAnchorX:
            job.cells.stream().mapToInt(c->c.pos().x()).min().orElse(t.core.x());
        anchor=Math.max(t.minX,Math.min(t.maxX,anchor));
        ArrayList<BlockPos> sites=new ArrayList<>();
        for(int dx:new int[]{0,1,-1,2,-2})for(int z:new int[]{14,15}){
            int x=anchor+dx;
            if(x<t.minX||x>t.maxX)continue;
            BlockPos p=new BlockPos(x,t.core.y()+1,t.frontZ()+z);
            if(GuidedWalk.supportedForRoute(level,p)
                &&CrewStairWorksitePolicy.safe(t,job,new Pos(p.getX(),p.getY(),p.getZ())))sites.add(p);
        }
        boolean ready=!sites.isEmpty();
        for(int m=0;m<membersFor(job);m++){
            UUID id=t.constructionWorkers.get(workerSlot(job,m));
            Entity ent=id==null?null:level.getEntity(id);
            if(!(ent instanceof Villager v)||!v.isAlive()){ready=false;continue;}
            boolean atSite=sites.stream().anyMatch(s->v.distanceToSqr(s.getX()+.5,s.getY(),s.getZ()+.5)<2.0);
            if(atSite)continue;
            ready=false;
            if(!v.getUUID().equals(actor.getUUID()))continue;
            List<BlockPos> route=routeToSite(level,t,job,v.blockPosition(),sites);
            if(route.size()>1)GuidedWalk.followRoute(level,v,route,.19);
            else if(route.size()==1){BlockPos p=route.getFirst();
                GuidedWalk.step(level,v,p.getX()+.5,p.getY(),p.getZ()+.5,.19);}
        }
        if(ready||tick-since>360){
            assembled.add(key);assemblyStarted.remove(key);return true;
        }
        return false;
    }
    private void tickSmart(ServerLevel level,Tower tower,Job job,Villager actor,
                           long tick,Mutation mutation,Complete completed,MovingSurface motor,
                           TowerVisitorTraffic traffic){
        UUID id=actor.getUUID();
        TeamKey team=new TeamKey(tower.id,job.crewSlot);
        if(GuidedWalk.continueTerrainStep(level,actor,.19))return;
        if(!gatherAtSite(level,tower,job,actor,tick))return;
        // Even closeout or unsafe-worksite branches must keep the same
        // active-work clock. Vertical travel never counts toward recovery.
        activateRemote(level,tower,job,tick,traffic);
        if(recoveryWalks.containsKey(id))return;
        // Never use an unfinished stair tread as a stationary worksite, even
        // if the crew's previous navigation was valid before a step appeared.
        BlockPos feet=actor.blockPosition();
        if(!CrewStairWorksitePolicy.safe(tower,job,new Pos(feet.getX(),feet.getY(),feet.getZ()))){
            // The z14 walkway is safe, but do not shove the trapped worker
            // into a teammate already occupying the same half-block.
            ArrayList<BlockPos> exits=new ArrayList<>();
            for(int dx:new int[]{0,1,-1,2,-2}){
                int x=feet.getX()+dx;
                if(x<tower.minX||x>tower.maxX)continue;
                BlockPos hall=new BlockPos(x,feet.getY(),tower.frontZ()+Geometry.CORRIDOR_START_Z);
                if(!GuidedWalk.supportedForRoute(level,hall)
                    ||!GuidedWalk.free(level,hall)||!GuidedWalk.free(level,hall.above()))continue;
                AABB space=new AABB(x+.15,hall.getY(),hall.getZ()+.15,
                    x+.85,hall.getY()+1.95,hall.getZ()+.85);
                if(!level.getEntitiesOfClass(Entity.class,space,
                    e->e.isAlive()&&e!=actor).isEmpty())continue;
                exits.add(hall);
            }
            if(!exits.isEmpty()){
                List<BlockPos> exit=routeToSite(level,tower,job,feet,exits);
                if(exit.size()>1)walkRoute(level,actor,exit,exit.getLast());
                else if(feet.getZ()!=tower.frontZ()+Geometry.CORRIDOR_START_Z){
                    BlockPos hall=exits.getFirst();
                    GuidedWalk.step(level,actor,hall.getX()+.5,hall.getY(),hall.getZ()+.5,.19);
                }
            }
            navigation.remove(id);
            return;
        }
        if(finalClosuresOnly(job)){
            finishClosures(level,tower,job,actor,tick,mutation,completed,motor);return;
        }
        if(job.id.equals(remoteRecovery.get(team))){
            tickRemote(level,tower,job,actor,tick,mutation,completed,motor);return;
        }
        WorkTarget current=workTargets.get(id);
        Cell cell=null;
        if(current!=null&&current.jobId().equals(job.id)&&current.index()>=0
            &&current.index()<job.cells.size()){
            Cell existing=job.cells.get(current.index());
            if(!job.finished.contains(existing.pos())&&structurallySupported(level,job,existing)
                &&ConstructionWorkPlanner.freeOfCrew(existing.pos(),id,crewReservations(job,id)))cell=existing;
            else release(id);
        }else release(id);
        if(cell==null){
            // After successful work, prefer the nearest task. First work and
            // blocked/reassigned work choose a varied, non-overlapping site.
            boolean nearest=recentFailures.get(id)==null&&workCursors.containsKey(id);
            cell=chooseWork(level,tower,job,actor,tick,nearest);
        }
        if(cell==null){
            if(!job.finished.isEmpty())armAtWorksite(job,tick);
            if(finalClosuresOnly(job)){
                finishClosures(level,tower,job,actor,tick,mutation,completed,motor);return;
            }
            blockedSince.putIfAbsent(id,tick);
            activateRemote(level,tower,job,tick,traffic);
            if(job.id.equals(remoteRecovery.get(team))){
                tickRemote(level,tower,job,actor,tick,mutation,completed,motor);return;
            }
            waitAwayFromWork(level,tower,actor,tick);return;
        }
        BlockPos at=MinecraftWorldView.bp(cell.pos());
        // Shaft-specific safe scaffold, never the default for ordinary rooms.
        // Installed blocks still pass six-face support, ownership, door and
        // crew-exit checks in install(). It cannot push an entity out of a shaft.
        if(nearLiftScaffold(level,tower,job,cell,actor)
            &&install(level,tower,job,cell,actor,mutation,completed,motor,true)){
            constructionProgress(job,tick);blockedSince.remove(id);lastCompleted.put(id,cell.pos());
            release(id);recentFailures.remove(id);workCursors.put(id,1);
            return;
        }
        int destination=liftStagingFloor(level,tower,job,cell);
        int currentFloor=Geometry.floorAt(tower.core.y(),actor.blockPosition().getY());
        if(currentFloor!=destination){
            VerticalTrip prior=verticalTrips.get(id);
            if(prior==null||prior.destination()!=destination||prior.fromFloor()!=currentFloor)
                verticalTrips.put(id,new VerticalTrip(currentFloor,destination,tick));
            if(tick%20==0)traffic.assignWorker(tower,actor,new Node(destination,
                Math.max(tower.minX,Math.min(tower.maxX,travelArrivalX(tower,destination,cell.pos().x())))));
            return;
        }
        verticalTrips.remove(id); // Physically reached the requested floor.
        // Reaching the requested working FLOOR and starting the first local
        // construction attempt arms the clock. Travel to that floor never
        // contributes to the timeout; walking within the working floor does.
        armAtWorksite(job,tick);
        if(install(level,tower,job,cell,actor,mutation,completed,motor)){
            constructionProgress(job,tick);
            blockedSince.remove(id);
            lastCompleted.put(id,cell.pos());
            release(id);recentFailures.remove(id);
            workCursors.put(id,1); // one successful step: next selection by proximity
        }else if(deferredClosures.getOrDefault(job.id,Set.of()).contains(cell.pos())){
            release(id); // Do When Finished, not a failed/unpaid work item.
        }else if(!level.getBlockState(at).isAir()&&cell.material()!=Material.AIR){
            // A player block or another operation won the location. Requeue;
            // the paid cell remains unfinished and is retried after cooldown.
            failed(id,cell,tick);blockedSince.putIfAbsent(id,tick);
        }else if(!approach(level,tower,actor,job,cell)){
            failed(id,cell,tick);blockedSince.putIfAbsent(id,tick);
        }else blockedSince.remove(id);
        activateRemote(level,tower,job,tick,traffic);
    }
    /** The actual server tick delegates vertical trips to the existing queue,
     * stairs and elevator fleet. Only the local 17Z walking leg is new.
     */
    void tick(ServerLevel level,Map<UUID,Tower> towers,TowerVisitorTraffic traffic,
              long tick,Mutation mutation,Complete completed,MovingSurface motor){
        // Cross-tower cleanup must use the full set. Clearing per tower
        // erased another tower's recovery timestamps and stalled their crews.
        Set<UUID> allWorkers=new HashSet<>(),allPendingJobs=new HashSet<>();
        for(Tower loadedTower:towers.values()){
            allWorkers.addAll(loadedTower.constructionWorkers.values());
            for(Job pending:loadedTower.constructionJobs.values())
                if(!pending.commissioned)allPendingJobs.add(pending.id);
        }
        workTargets.keySet().retainAll(allWorkers);
        lastCompleted.keySet().retainAll(allWorkers);
        seenPosition.keySet().retainAll(allWorkers);
        lastMoved.keySet().retainAll(allWorkers);
        blockedSince.keySet().retainAll(allWorkers);
        lastRescue.keySet().retainAll(allWorkers);
        lastWork.keySet().retainAll(allPendingJobs);
        worksiteGuard.retain(allWorkers,allPendingJobs);
        firstObserved.keySet().retainAll(allPendingJobs);
        recoveryClocks.keySet().retainAll(allPendingJobs);
        futureFeet.keySet().retainAll(allPendingJobs);
        recoveryWalks.entrySet().removeIf(e->!allWorkers.contains(e.getKey())
            ||!allPendingJobs.contains(e.getValue().jobId()));
        nextRemoteTry.keySet().retainAll(allPendingJobs);
        deferredClosures.keySet().retainAll(allPendingJobs);
        for(Tower tower:towers.values()){
            // Shed heavy block-by-block receipts only AFTER the last team member
            // has departed; monetary audit entries remain in Economy.journal.
            if(tower.constructionJobs.size()>ConstructionOrders.RECENT_COMPLETED_JOBS*2)
                ConstructionOrders.pruneRetired(tower,ConstructionOrders.RECENT_COMPLETED_JOBS);
            if(!tower.receptionCommissioned&&!ReceptionLayout.complete(level,tower))continue;
            for(Job pending:tower.constructionJobs.values())if(pending.complete()&&!pending.commissioned){
                pending.commissioned=true;
                try{completed.jobDone(tower,pending,level);}catch(RuntimeException failed){pending.commissioned=false;throw failed;}
            }
            Map<Integer,Job> assignments=pendingBySlot(tower);
            // Read-only snapshot shared by every Builder on this tower. Even
            // workers whose own order has completed must clear other crews'
            // unfinished paid work; never inspect only their former job.
            List<Job> pendingHazards=tower.constructionJobs.values().stream()
                .filter(j->!j.commissioned&&!j.complete()).toList();
            // Every order has a permanent slot, even if it is the same type
            // as another paid order. Existing staff returning home are kept.
            TreeSet<Integer> active=new TreeSet<>(assignments.keySet());
            active.addAll(tower.constructionWorkers.keySet());
            Set<Integer> liveCrews=new HashSet<>();
            for(int workerSlot:active)liveCrews.add(workerSlot/BUILDERS_PER_ORDER);
            rallySince.keySet().removeIf(k->k.towerId().equals(tower.id)
                &&!liveCrews.contains(k.crewSlot()));
            rallyReleased.removeIf(k->k.towerId().equals(tower.id)
                &&!liveCrews.contains(k.crewSlot()));
            evacuationStarted.keySet().removeIf(k->k.towerId().equals(tower.id)
                &&!liveCrews.contains(k.crewSlot()));
            assemblyStarted.keySet().removeIf(k->k.towerId().equals(tower.id)
                &&!liveCrews.contains(k.crewSlot()));
            assembled.removeIf(k->k.towerId().equals(tower.id)
                &&!liveCrews.contains(k.crewSlot()));
            remoteRecovery.entrySet().removeIf(e->e.getKey().towerId().equals(tower.id)
                &&(!liveCrews.contains(e.getKey().crewSlot())
                    ||tower.constructionJobs.values().stream().noneMatch(job->
                        job.crewSlot==e.getKey().crewSlot()&&job.id.equals(e.getValue())&&!job.commissioned)));
            if(active.isEmpty()){
                rallySince.keySet().removeIf(k->k.towerId().equals(tower.id));
                rallyReleased.removeIf(k->k.towerId().equals(tower.id));
                continue;
            }
            ArrayList<Integer> work=new ArrayList<>(active);
            // Bounded server work per tick; rotate fairly across large towers.
            int budget=Math.min(24,work.size()),spawned=0;
            int start=Math.floorMod(roundRobin++,work.size());
            for(int iteration=0;iteration<budget;iteration++){
                int slot=work.get((start+iteration)%work.size());
                Job job=assignments.get(slot);UUID existing=tower.constructionWorkers.get(slot);
                if(existing==null){
                    if(job!=null&&tick%10==0&&spawned++<3){
                        Villager worker=spawn(level,tower,slot,job);
                        if(worker!=null){
                            worker.setCustomName(Component.literal("Builder "+(job.crewSlot+1)+"/"+(slot%BUILDERS_PER_ORDER+1)));

                        }
                    }
                    continue;
                }
                Entity entity=level.getEntity(existing);
                // An unloaded entity is not dead: never duplicate it.
                if(!(entity instanceof Villager actor)||!actor.isAlive())continue;
                if(job!=null)observeWork(job,actor,tick);
                // A completed crew on its way home is still a physical
                // obstruction to other paid jobs. This guard owns only tower
                // Builders and keeps every crew's work authorization intact.
                if(worksiteGuard.update(level,tower,job,pendingHazards,actor,tick,traffic,()->{
                    release(existing);verticalTrips.remove(existing);
                    recoveryWalks.remove(existing);blockedSince.remove(existing);
                }))continue;
                if(traffic.workerAssigned(existing)){
                    // Distinguish physical floor travel from an unproductive
                    // route request. A stationary worker must not hold a
                    // cross-floor task forever while everyone else builds.
                    // NEVER detach anyone actively on a stair or in a cabin.
                    if(job!=null)activateRemote(level,tower,job,tick,traffic);
                    boolean remote=job!=null&&job.id.equals(remoteRecovery.get(new TeamKey(tower.id,job.crewSlot)));
                    VerticalTrip trip=verticalTrips.get(existing);
                    // Stationary: retry after 30 s without work and 8 s
                    // without movement. Oscillating on one floor forever is
                    // also a deadlock, but allow up to 80 s for a long hall.
                    boolean stalled=trip!=null&&!traffic.workerOnTransport(existing)
                        &&(tick-trip.started()>=1600
                            ||tick-trip.started()>=600
                                &&tick-lastMoved.getOrDefault(existing,tick)>=160);
                    if(!remote&&!stalled)continue;
                    if(!traffic.abandonWorker(existing))continue;
                    if(stalled&&!remote){
                        WorkTarget target=workTargets.get(existing);
                        if(target!=null&&target.jobId().equals(job.id)
                            &&target.index()>=0&&target.index()<job.cells.size())
                            failed(existing,job.cells.get(target.index()),tick);
                        // A failed vertical route is not a completed order.
                        // Replan later, possibly on this worker's current floor.
                        verticalTrips.remove(existing);
                        actor.setCustomName(Component.literal("Builder "+(job.crewSlot+1)+"/"+(slot%BUILDERS_PER_ORDER+1)));
                    }
                }
                if(job==null){
                    recoveryWalks.remove(existing);
                    verticalTrips.remove(existing);
                    returnHome(level,tower,slot,actor,traffic,mutation,tick);
                    if(!actor.isAlive()){release(existing);workCursors.remove(existing);recentFailures.remove(existing);idleSince.remove(existing);}
                    continue;
                }
                if((tick+slot)%2!=0)continue;
                // A soft recovery is an actual multi-block JOURNEY. Let it
                // finish before an allocator steers the worker into the same
                // blocked position on the very next server tick.
                if(followRecoveryWalk(level,tower,job,actor,tick))continue;
                // All paid job types use one allocator, physical placement
                // validator and crew-wide deadlock policy. The historic
                // phase cursor was unreachable and is intentionally removed.
                if(!workTargets.containsKey(existing)&&!recentFailures.containsKey(existing)
                    &&workCursors.getOrDefault(existing,0)!=1)workCursors.remove(existing);
                tickSmart(level,tower,job,actor,tick,mutation,completed,motor,traffic);
                continue;
            }
        }
    }
    private boolean rallyReadyOrFailed(ServerLevel level,Tower tower,int slot,Villager worker,long tick){
        TeamKey team=new TeamKey(tower.id,slot/BUILDERS_PER_ORDER);
        if(rallyReleased.contains(team))return true;
        ArrayList<Map.Entry<Integer,UUID>> companions=new ArrayList<>();
        for(var e:tower.constructionWorkers.entrySet())if(e.getKey()/BUILDERS_PER_ORDER==team.crewSlot())
            companions.add(e);
        if(companions.size()<2){rallySince.remove(team);return true;}
        long started=rallySince.computeIfAbsent(team,unused->tick);
        if(tick-started>800){
            rallyReleased.add(team);return true; // no eternal crew deadlock
        }
        boolean gathered=true;
        for(var e:companions){
            Entity entity=level.getEntity(e.getValue());
            if(!(entity instanceof Villager member)||!member.isAlive()){
                // An unloaded member is not dead. Give it a bounded chance to
                // reappear, then let visible colleagues leave without killing it.
                gathered=false;continue;
            }
            int offset=Math.floorMod(e.getKey(),BUILDERS_PER_ORDER)-1;
            BlockPos stand=new BlockPos(tower.core.x()+offset,tower.core.y()+1,tower.frontZ()+14);
            if(!GuidedWalk.supportedForRoute(level,stand)){
                stand=new BlockPos(tower.core.x()+offset,tower.core.y()+1,tower.frontZ()+15);
            }
            if(!CrewStairWorksitePolicy.safe(tower,null,
                new Pos(stand.getX(),stand.getY(),stand.getZ())))continue;
            if(member.distanceToSqr(stand.getX()+.5,stand.getY(),stand.getZ()+.5)>.8){
                gathered=false;
                if(member.getUUID().equals(worker.getUUID())&&GuidedWalk.supportedForRoute(level,stand)){
                    List<BlockPos> route=routeToSite(level,tower,worker.blockPosition(),List.of(stand));
                    if(!route.isEmpty())walkRoute(level,worker,route,stand);
                }
            }
        }
        if(gathered){rallyReleased.add(team);return true;}
        return false;
    }
    private void returnHome(ServerLevel level,Tower tower,int slot,Villager worker,
                                   TowerVisitorTraffic traffic,Mutation mutation,long tick){
        // A paid job may commission during an explicit one-block climb/drop.
        // Finish or cancel that physical step before selecting the home route;
        // otherwise the worker keeps no-gravity while the exit planner steers
        // it from the middle of an unfinished ascent.
        if(GuidedWalk.continueTerrainStep(level,worker,.19))return;
        BlockPos feet=worker.blockPosition();
        if(Geometry.floorAt(tower.core.y(),feet.getY())!=0){
            if(!traffic.workerAssigned(worker.getUUID()))traffic.assignWorker(tower,worker,new Node(0,tower.core.x()));
            return;
        }
        // Only once the commissioned crew has gathered in the same corridor
        // do they start the return walk. Never wait forever for an unloaded,
        // dead or blocked member. A lone survivor walks home normally.
        if(!rallyReadyOrFailed(level,tower,slot,worker,tick))return;
        ArrayList<BlockPos> exits=new ArrayList<>();
        for(int z:new int[]{tower.frontZ()-1,tower.frontZ()+Geometry.DEPTH})
            for(int dx:new int[]{0,-1,1}){
                BlockPos candidate=new BlockPos(tower.core.x()+dx,tower.core.y()+1,z);
                if(GuidedWalk.supported(level,candidate))exits.add(candidate);
            }
        // Choose the physically shortest REACHABLE exit, not the nearest Z
        // coordinate. A worker may be on the far side of a glass partition.
        List<BlockPos> route=routeToSite(level,tower,feet,exits);
        if(route.isEmpty())return;
        BlockPos chosen=route.getLast();
        if(withinReach(worker,chosen)){
            worker.discard();tower.constructionWorkers.remove(slot);return;
        }
        walkRoute(level,worker,route,chosen);
    }
}
