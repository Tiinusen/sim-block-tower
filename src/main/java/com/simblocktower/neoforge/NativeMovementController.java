package com.simblocktower.neoforge;

import com.simblocktower.foundation.core.Ids.CellKey;
import com.simblocktower.foundation.navigation.RouteNetwork.Node;
import com.simblocktower.foundation.navigation.RouteNetwork.Mode;
import com.simblocktower.foundation.person.PersonRegistry.Person;
import com.simblocktower.foundation.person.PersonRegistry.BodyState;
import com.simblocktower.foundation.person.TripCoordinator;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.pathfinder.Path;
import java.util.*;

/** Loaded walking candidate. TripCoordinator owns the intent, vanilla owns path search and
 * collision/motion. This class keeps only disposable path grants and retry observations.
 * No teleport, new pathfinder or offscreen permission; lift paths require Fleet tickets. */
public final class NativeMovementController implements TripCoordinator.ArrivalPort, TripCoordinator.RecoveryPort, AutoCloseable {
    /** Installed by the native mixin. Never wake a Villager without the Brain fence. */
    public interface BrainFence {}
    private static final String DIM="minecraft:overworld";
    private static final int MAX_PATH_NODES=160, MAX_PLANS_PER_POST=4, RETRY_POSTS=20, STUCK_POSTS=80;
    private final ServerFoundationRuntime runtime;
    private final NativeStationPresence presence;
    private final ServerLevel level;
    private final Thread owner=Thread.currentThread();
    private final Map<UUID,Grant> grants=new HashMap<>();
    private final Map<UUID,NativeLiftAccess> liftAccess=new HashMap<>();
    void attachLift(UUID service,NativeLiftAccess access){owner();if(closed||liftAccess.size()>=64||liftAccess.putIfAbsent(service,access)!=null)throw new IllegalStateException("lift movement scope already installed/bounded");}
    void detachLift(UUID service,NativeLiftAccess access){owner();liftAccess.remove(service,access);}
    private int playerCursor;
    /** Same existing Post, bounded fair inspection of online players with Fleet tickets. */
    void advancePlayers(List<net.minecraft.server.level.ServerPlayer> players){
        owner();if(!readable()||players.isEmpty())return;int count=Math.min(16,players.size());
        for(int i=0;i<count;i++){playerCursor=Math.floorMod(playerCursor,players.size());var p=players.get(playerCursor++);
            var t=runtime.root.lifts.ticket(p.getUUID()).orElse(null);if(t==null||!t.player())continue;var access=liftAccess.get(t.service());if(access!=null)access.advancePlayer(t);}
    }
    private NativeScaffoldAccess scaffoldAccess;
    void attachScaffold(NativeScaffoldAccess access){owner();if(closed||scaffoldAccess!=null)throw new IllegalStateException("one scaffold access");scaffoldAccess=access;}
    private long planPost=-1;private int plans;private boolean closed;
    private record Goal(UUID person,long trip,int leg,long binding,long epoch,Node origin,Node target,CellKey feet,Mode mode,boolean recovery,NativeLiftAccess.Target lift){}
    private static final class Grant {
        final Goal goal; CellKey waypoint; Path path; boolean aligning; long retryAt,lastProgress; double x,y,z; String status="NEW";
        Grant(Goal goal,long now,Villager v,CellKey waypoint){this.goal=goal;this.waypoint=waypoint;sample(v,now);}
        CellKey destination(){return waypoint==null?goal.feet():waypoint;}
        void sample(Villager v,long now){var b=v.getBoundingBox();x=(b.minX+b.maxX)/2;y=b.minY;z=(b.minZ+b.maxZ)/2;lastProgress=now;}
        void progress(Villager v,long now){var b=v.getBoundingBox();double dx=(b.minX+b.maxX)/2-x,dy=b.minY-y,dz=(b.minZ+b.maxZ)/2-z;if(dx*dx+dy*dy+dz*dz>=.04)sample(v,now);}
    }
    NativeMovementController(ServerFoundationRuntime runtime,NativeStationPresence presence){this.runtime=runtime;this.presence=presence;level=runtime.level();}
    private void owner(){if(Thread.currentThread()!=owner)throw new IllegalStateException("movement owner only");}
    private boolean readable(){return !closed&&presence.movementAvailable()&&runtime.root.healthy()&&!runtime.lane.metrics().inFlight()&&runtime.mobilityCurrent();}
    private static BlockPos pos(CellKey c){return new BlockPos(c.x(),c.y(),c.z());}
    /** A loaded two-block halo around a foot position, including entity-ticking state.
     * Never request a chunk; vanilla search is not a force-load service. */
    private boolean loaded(int x,int y,int z){
        for(int cx=(x-2)>>4;cx<=(x+2)>>4;cx++)for(int cz=(z-2)>>4;cz<=(z+2)>>4;cz++)
            if(level.getChunkSource().getChunkNow(cx,cz)==null||!level.areEntitiesLoaded(ChunkPos.pack(cx,cz))||!level.isPositionEntityTicking(new BlockPos((cx<<4)+8,y,(cz<<4)+8)))return false;
        return level.isPositionEntityTicking(new BlockPos(x,y,z));
    }
    private boolean loaded(Villager v){var b=v.getBoundingBox();return loaded((int)Math.floor((b.minX+b.maxX)/2),(int)Math.floor(b.minY),(int)Math.floor((b.minZ+b.maxZ)/2));}
    private boolean loaded(CellKey c){return DIM.equals(c.dimension())&&loaded(c.x(),c.y(),c.z());}
    private boolean current(Person p,Villager v){return p.body().state()==BodyState.ACTIVE&&runtime.root.people.authorizes(p.id(),v.getUUID(),p.body().generation())&&presence.boundBody(p)==v;}
    private Goal goal(Person p){
        var root=runtime.root;var t=root.trips.trip(p.id()).orElse(null);
        if(t==null)return null;
        if(t.current().mode()==Mode.LIFT){
            var ticket=root.lifts.ticket(p.id()).orElse(null);if(ticket==null)return null;
            var access=liftAccess.get(ticket.service());if(access==null)return null;var target=access.target(p,ticket).orElse(null);if(target==null)return null;
            var station=root.routes.node(target.station()).orElseThrow();return new Goal(p.id(),t.serial(),t.index(),p.body().generation(),root.people.observationEpoch(p.id()),station,station,target.feet(),Mode.LIFT,false,target);
        }
        if(root.lifts.ticket(p.id()).isPresent())return null;
        var origin=root.routes.node(t.current().from()).orElseThrow();var target=root.routes.node(t.current().to()).orElseThrow();
        // A changed non-lift edge may only recover at its recorded safe origin. No new trip,
        // no fabricated arrival, no replan from an inferred position.
        boolean recovery=root.trips.routeChanged(t);
        if(!recovery&&root.trips.action(p.id()).isEmpty())return null;
        if(!runtime.walkCell(p.id(),t.serial(),t.index(),(recovery?origin:target).anchor()))return null;
        return new Goal(p.id(),t.serial(),t.index(),p.body().generation(),root.people.observationEpoch(p.id()),origin,recovery?origin:target,(recovery?origin:target).anchor(),t.current().mode(),recovery,null);
    }
    /** Actual current full-body support and destination fit, independent of path completion. */
    private boolean at(Villager v,CellKey c){return loaded(c)&&loaded(v)&&presence.physicallyAt(v,c)&&level.noCollision(v,v.getBoundingBox());}
    @Override public boolean arrived(TripCoordinator.Action action,Node target){
        owner();if(!readable())return false;var root=runtime.root;var p=root.people.person(action.person()).orElse(null);
        if(p==null||!root.trips.action(p.id()).filter(action::equals).isPresent())return false;
        var g=goal(p);var v=presence.boundBody(p);
        return g!=null&&g.lift()==null&&!g.recovery()&&g.target().equals(target)&&v!=null&&v.getBrain() instanceof BrainFence&&current(p,v)&&v.isNoAi()&&(scaffoldAccess==null||scaffoldAccess.arrivalAllowed(p,v,target))&&at(v,target.anchor());
    }
    @Override public boolean safeAt(Person p,Node anchor){
        owner();if(!readable()||!runtime.anchorCell(anchor.id(),anchor.anchor())||!p.anchor().equals(anchor.id())||!runtime.root.routes.node(anchor.id()).filter(anchor::equals).isPresent()||runtime.root.lifts.ticket(p.id()).filter(t->t.state()!=com.simblocktower.foundation.lift.LiftTypes.TicketState.WAITING).isPresent())return false;
        var v=presence.boundBody(p);return v!=null&&v.getBrain() instanceof BrainFence&&current(p,v)&&v.isNoAi()&&(scaffoldAccess==null||scaffoldAccess.arrivalAllowed(p,v,anchor))&&at(v,anchor.anchor());
    }
    private static void pause(Villager v){v.setNoAi(true);}
    private static void stop(Villager v){v.getNavigation().stop();pause(v);}
    private void status(Villager v,Grant g,String state){if(!state.equals(g.status)){g.status=state;var b=v.getBoundingBox();if(runtime.diagnostic())System.out.println("SBT_MOVEMENT person="+g.goal.person()+" entity="+v.getUUID()+" trip="+g.goal.trip()+" leg="+g.goal.leg()+" binding="+g.goal.binding()+" epoch="+g.goal.epoch()+" target="+g.goal.target().id()+" feet="+g.goal.feet()+" pathTarget="+g.destination()+" lift="+(g.goal.lift()==null?"none":g.goal.lift().kind())+" recovery="+g.goal.recovery()+" status="+state+" post="+runtime.posts()+" box="+b.minX+","+b.minY+","+b.minZ+","+b.maxX+","+b.maxY+","+b.maxZ);}}
    private void waitFor(Villager v,Grant g,long now,String reason){stop(v);g.path=null;g.aligning=false;g.retryAt=now+RETRY_POSTS;status(v,g,reason);}
    /** Interior leg must remain in its registered estate. OUTDOOR may use normal terrain.
     * Lift paths additionally stay within the registered station/door scope. */
    private boolean allowed(Goal g,int x,int y,int z){
        if(!loaded(x,y,z))return false;var key=new CellKey(DIM,x,y,z);
        if(g.lift()!=null){var access=liftAccess.get(g.lift().service());return access!=null&&access.pathCell(g.lift(),key);}
        return runtime.walkCell(g.person(),g.trip(),g.leg(),key)&&(g.mode()==Mode.OUTDOOR||runtime.root.towers.ownerAt(key).filter(g.origin().tower()::equals).isPresent());
    }
    private boolean validPath(Goal g,Path p,CellKey destination){
        if(p==null||!p.canReach()||!p.getTarget().equals(pos(destination))||p.getNodeCount()<1||p.getNodeCount()>MAX_PATH_NODES)return false;
        for(int i=0;i<p.getNodeCount();i++){var n=p.getNode(i);if(!allowed(g,n.x,n.y,n.z))return false;}return true;
    }
    private boolean withinTargetTile(Villager v,CellKey c){var b=v.getBoundingBox();return v.onGround()&&Math.floor((b.minX+b.maxX)/2)==c.x()&&Math.floor((b.minZ+b.maxZ)/2)==c.z()&&Math.abs(b.minY-c.y())<=.05;}
    private boolean clearAlignment(Villager v,CellKey c){var b=v.getBoundingBox();double dx=c.x()+.5-(b.minX+b.maxX)/2,dz=c.z()+.5-(b.minZ+b.maxZ)/2;
        return level.noCollision(v,sweep(v,dx,dz));}
    private static net.minecraft.world.phys.AABB sweep(Villager v,double dx,double dz){var b=v.getBoundingBox();return new net.minecraft.world.phys.AABB(Math.min(b.minX,b.minX+dx),b.minY,Math.min(b.minZ,b.minZ+dz),Math.max(b.maxX,b.maxX+dx),b.maxY,Math.max(b.maxZ,b.maxZ+dz));}
    private boolean liftSweep(Goal g,Villager v,int x,int z){
        if(g.lift()==null)return true;var b=v.getBoundingBox();var access=liftAccess.get(g.lift().service());
        return access!=null&&access.npcMotionClear(g.lift(),v,sweep(v,x+.5-(b.minX+b.maxX)/2,z+.5-(b.minZ+b.maxZ)/2));
    }
    private boolean initialSafe(Goal g,Path p,Villager v){return g.lift()==null||!liftAccess.get(g.lift().service()).sharedCapacity()||nextSafe(g,p,v);}
    private boolean nextSafe(Goal g,Path p,Villager v){int i=p.getNextNodeIndex();if(i<0||i>=p.getNodeCount())return false;var n=p.getNode(i);return allowed(g,n.x,n.y,n.z)&&liftSweep(g,v,n.x,n.z);}
    /** Native entity Pre is a fence on the existing vanilla tick, not an independent movement loop.
     * On pending journal ACK pause without discarding the accepted route; revalidate before wake. */
    void beforeTick(Villager v){
        owner();if(level.getEntity(v.getUUID())!=v)return;
        var id=v.getUUID();var g=grants.get(id);if(scaffoldAccess!=null)scaffoldAccess.pause(v);if(!readable()){pause(v);return;}
        var p=presence.personForBody(v);if(p==null||!(v.getBrain() instanceof BrainFence)||!current(p,v)){forget(v);return;}
        if(scaffoldAccess!=null&&scaffoldAccess.departureHeld(p,v)){stop(v);return;}
        var goal=goal(p);if(goal==null){forget(v);return;}
        if(scaffoldAccess!=null&&scaffoldAccess.handles(p)){
            grants.remove(id);stop(v);scaffoldAccess.step(p,v,goal.recovery());return;
        }
        if(scaffoldAccess!=null&&scaffoldAccess.tracks(id)){stop(v);return;}
        long now=runtime.posts();
        if(g==null||!g.goal.equals(goal)){stop(v);var waypoint=goal.lift()==null?null:liftAccess.get(goal.lift().service()).approach(goal.lift(),v);g=new Grant(goal,now,v,waypoint);grants.put(id,g);}
        var destination=g.destination();
        if(goal.lift()!=null){var b=v.getBoundingBox();var access=liftAccess.get(goal.lift().service());if(access==null||!access.pathCell(goal.lift(),new CellKey(DIM,(int)Math.floor((b.minX+b.maxX)/2),(int)Math.floor(b.minY),(int)Math.floor((b.minZ+b.maxZ)/2)))){waitFor(v,g,now,"WAIT_LIFT_ACCESS_SCOPE");return;}}
        if(at(v,destination)){stop(v);g.path=null;g.aligning=false;if(g.waypoint!=null){status(v,g,"APPROACH_CONFIRMED");g.waypoint=null;g.retryAt=now;g.sample(v,now);}else status(v,g,"AT_TARGET");return;}
        if(!loaded(v)||!loaded(destination)){if(g.path!=null||g.aligning||!g.status.equals("WAIT_LOADED"))waitFor(v,g,now,"WAIT_LOADED");return;}
        // A shared-capacity doorway is a measured, axis-aligned local passage,
        // not an ordinary diagonal vanilla path. Use the same single grant and
        // keep vanilla stopped throughout this segment. Outside the doorway,
        // normal registered station/queue pathfinding remains the only owner.
        if(goal.lift()!=null){var access=liftAccess.get(goal.lift().service());var kind=goal.lift().kind();
            if(access.sharedCapacity()&&(kind==NativeLiftAccess.Kind.BOARD&&g.waypoint==null||(kind==NativeLiftAccess.Kind.EXIT||kind==NativeLiftAccess.Kind.RETURN)&&g.waypoint!=null)){
                stop(v);g.path=null;g.aligning=false;
                boolean moved=access.guidedNpcDoor(goal.lift(),v,destination);
                if(moved)g.progress(v,now);status(v,g,moved?"GUIDED_DOOR":"WAIT_GUIDED_DOOR");return;
            }
        }
        // Vanilla's final waypoint tolerance may leave a body partly outside the arrival cell
        // (v52). Only align within the already reached tile, with actual swept clearance.
        if(now>=g.retryAt&&withinTargetTile(v,destination)&&clearAlignment(v,destination)&&liftSweep(goal,v,destination.x(),destination.z())){
            g.progress(v,now);
            if(!g.aligning){v.getNavigation().stop();g.path=null;g.aligning=true;g.sample(v,now);}
            if(now-g.lastProgress>=STUCK_POSTS){waitFor(v,g,now,"WAIT_ALIGNMENT");return;}
            var c=destination;v.getMoveControl().setWantedPosition(c.x()+.5,c.y(),c.z()+.5,.48);
            v.setNoAi(false);status(v,g,"ALIGNING");return;
        }
        if(g.aligning){waitFor(v,g,now,"WAIT_ALIGNMENT_CLEAR");return;}
        if(g.path!=null){
            g.progress(v,now);
            // Vanilla may independently recompute a path after geometry changes. Do not let an
            // unreviewed route/target become our grant, even if its destination looks plausible.
            if(v.getNavigation().getPath()!=g.path||v.getNavigation().isDone()||!nextSafe(goal,g.path,v)||now-g.lastProgress>=STUCK_POSTS){waitFor(v,g,now,"WAIT_REPLAN");return;}
            v.setNoAi(false);status(v,g,"WALKING");return;
        }
        if(now<g.retryAt||!v.onGround())return;
        if(planPost!=now){planPost=now;plans=0;}if(plans>=MAX_PLANS_PER_POST)return;plans++;
        // v52 travel: actual reachable Path before wake. The mixin suppresses competing Brain
        // behaviors; vanilla PathNavigation/MoveControl and normal physics still tick.
        Path path=v.getNavigation().createPath(pos(destination),0);
        if(!validPath(goal,path,destination)||!initialSafe(goal,path,v)||!v.getNavigation().moveTo(path,.48)){waitFor(v,g,now,"WAIT_NO_PATH");return;}
        g.path=v.getNavigation().getPath();if(!validPath(goal,g.path,destination)){waitFor(v,g,now,"WAIT_NAVIGATION_GRANT");return;}g.sample(v,now);v.setNoAi(false);status(v,g,"WALKING");
    }
    void forget(Villager v){owner();if(grants.remove(v.getUUID())!=null||!v.isNoAi())stop(v);}
    boolean tracks(UUID id){owner();return grants.containsKey(id)||scaffoldAccess!=null&&scaffoldAccess.tracks(id);}
    void departed(UUID id){owner();grants.remove(id);if(scaffoldAccess!=null)scaffoldAccess.departed(id);}
    @Override public void close(){owner();closed=true;for(var id:List.copyOf(grants.keySet()))if(level.getEntity(id) instanceof Villager v)stop(v);grants.clear();liftAccess.clear();}
}
