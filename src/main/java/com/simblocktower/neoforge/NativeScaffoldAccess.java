package com.simblocktower.neoforge;

import com.simblocktower.foundation.SimulationDriver;
import com.simblocktower.foundation.construction.*;
import com.simblocktower.foundation.construction.ScaffoldSupportRegistry.*;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.AsyncCommandLane;
import com.simblocktower.foundation.journal.Transition;
import com.simblocktower.foundation.navigation.RouteNetwork.*;
import com.simblocktower.foundation.person.PersonRegistry.Person;
import com.simblocktower.foundation.world.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import java.util.*;

/** Explicit loaded, registered horizontal or vertical worksite crossing. A3 v29: real shared JIT
 * support blocks, bounded Entity.move and no removal under actual bodies. TripCoordinator
 * owns the route, ScaffoldSupportRegistry owns all leases and Gateway owns all writes.
 * No general flying, no shaft access, no implicit floor replacement or offscreen proof.
 * Floor handoff is an explicit adjacent, grounded CrewWork candidate using the existing fence. */
public final class NativeScaffoldAccess {
    /** Column is optional; when present it is the column foot at the origin height. */
    public record Span(UUID edge,CellKey column) {
        public Span(UUID edge){this(edge,null);}
        public Span{Objects.requireNonNull(edge);}
    }
    private record Route(Edge edge,Node from,Node to,List<CellKey> feet,boolean vertical){
        CellKey support(CellKey f){return vertical&&!f.equals(feet.getFirst())&&!f.equals(feet.getLast())?f:below(f);}
        List<CellKey> supports(){return feet.subList(1,feet.size()-1).stream().map(this::support).toList();}
    }
    private final ServerFoundationRuntime rt;private final NativeStationPresence presence;private final BlockState palette;
    private final Map<UUID,Route> routes;private final Map<CellKey,TowerId> supports;private final Set<CellKey> verticalSupports;
    private final NeoForgeCellPort.WatchLease watch;
    private final Set<UUID> hovering=new HashSet<>(); // disposable gravity fence, never a support lease
    private final Map<UUID,Route> completed=new HashMap<>(); // only prevents departing a safe anchor before lease cleanup
    private final Map<UUID,String> lastStatus=new HashMap<>();
    private final Map<UUID,AsyncCommandLane.Ticket<Boolean>> pendingNeeds=new HashMap<>();
    private final Thread owner=Thread.currentThread();private boolean closed;
    NativeScaffoldAccess(ServerFoundationRuntime rt,NativeStationPresence presence,BlockState support,Collection<Span> spans){
        this.rt=rt;this.presence=presence;this.palette=Objects.requireNonNull(support);var movement=presence.movementController();
        if(spans.isEmpty()||spans.size()>32)throw new IllegalArgumentException("scaffold span budget");
        var r=new HashMap<UUID,Route>();var cells=new HashSet<CellKey>();var s=new HashMap<CellKey,TowerId>();
        var vertical=new HashSet<CellKey>();
        for(var span:spans){var edge=rt.root.routes.edge(span.edge()).orElseThrow();var a=rt.root.routes.node(edge.from()).orElseThrow();var b=rt.root.routes.node(edge.to()).orElseThrow();var x=a.anchor();var y=b.anchor();
            if(edge.mode()!=Mode.WALK||!edge.enabled()||!a.tower().equals(b.tower())||!x.dimension().equals("minecraft:overworld")||!x.dimension().equals(y.dimension()))throw new IllegalArgumentException("worksite span required");
            var route=new Route(edge,a,b,span.column()==null?horizontal(x,y):column(x,y,span.column()),span.column()!=null);
            for(var f:route.feet())for(var c:route.vertical()?List.of(below(f),f,above(f),above(above(f))):List.of(below(f),f,above(f))){if(rt.root.towers.ownerAt(c).filter(a.tower()::equals).isEmpty()||!rt.root.lifts.allowsOrdinaryWrite(c))throw new IllegalArgumentException("span outside worksite/shaft exclusion");cells.add(c);}
            for(var base:route.supports()){
                var old=s.putIfAbsent(base,a.tower());if(old!=null&&(!old.equals(a.tower())||vertical.contains(base)!=route.vertical()))throw new IllegalArgumentException("incompatible shared support");
                if(route.vertical())vertical.add(base);
            }
            if(r.putIfAbsent(edge.id(),route)!=null)throw new IllegalArgumentException("duplicate span");
        }
        routes=Map.copyOf(r);supports=Map.copyOf(s);verticalSupports=Set.copyOf(vertical);watch=rt.port.retainAll(cells);
        try{rt.port.installScaffold(support,this::mutationAllowed,this::ownVerticalBody);movement.attachScaffold(this);}catch(RuntimeException e){watch.close();throw e;}
    }
    private static List<CellKey> horizontal(CellKey x,CellKey y){
        long dx=(long)y.x()-x.x(),dz=(long)y.z()-x.z(),len=Math.abs(dx)+Math.abs(dz);
        if(x.y()!=y.y()||dx!=0&&dz!=0||len<2||len>16)throw new IllegalArgumentException("straight worksite span required");
        var feet=new ArrayList<CellKey>();for(int i=0;i<=len;i++)feet.add(new CellKey(x.dimension(),x.x()+i*(int)Long.signum(dx),x.y(),x.z()+i*(int)Long.signum(dz)));return List.copyOf(feet);
    }
    private static List<CellKey> column(CellKey x,CellKey y,CellKey c){
        long dy=(long)y.y()-x.y();
        if(!c.dimension().equals(x.dimension())||c.y()!=x.y()||dy==0||Math.abs(dy)>16||horizontalDistance(x,c)!=1||horizontalDistance(y,c)!=1)throw new IllegalArgumentException("registered adjacent vertical column required");
        var feet=new ArrayList<CellKey>();feet.add(x);for(int i=0;i<=Math.abs(dy);i++)feet.add(new CellKey(c.dimension(),c.x(),c.y()+i*(int)Long.signum(dy),c.z()));feet.add(y);return List.copyOf(feet);
    }
    private static long horizontalDistance(CellKey a,CellKey b){return Math.abs((long)a.x()-b.x())+Math.abs((long)a.z()-b.z());}
    private void owner(){if(Thread.currentThread()!=owner)throw new IllegalStateException("scaffold owner only");}
    private static CellKey below(CellKey c){return new CellKey(c.dimension(),c.x(),c.y()-1,c.z());}
    private static CellKey above(CellKey c){return new CellKey(c.dimension(),c.x(),c.y()+1,c.z());}
    private static BlockPos pos(CellKey c){return new BlockPos(c.x(),c.y(),c.z());}
    private boolean loaded(CellKey c){return rt.port.observe(c).availability()==WorldCellsPort.Availability.ENTITY_TICKING&&rt.level().areEntitiesLoaded(ChunkPos.pack(c.x()>>4,c.z()>>4))&&rt.level().isPositionEntityTicking(pos(c));}
    private boolean solid(CellKey c){return loaded(c)&&Set.of("stone","iron","obsidian").contains(rt.port.observe(c).fingerprint());}
    private boolean clearFeet(CellKey f){return loaded(f)&&loaded(above(f))&&"air".equals(rt.port.observe(f).fingerprint())&&"air".equals(rt.port.observe(above(f)).fingerprint())&&rt.port.noBlockEntities(List.of(f,above(f),below(f)));}
    private boolean owned(CellKey c,TowerId tower){return rt.root.towers.ownerAt(c).filter(tower::equals).isPresent()&&rt.root.lifts.allowsOrdinaryWrite(c);}
    private Route route(Person p){return rt.root.trips.trip(p.id()).map(t->routes.get(t.current().edge())).orElse(null);}
    boolean handles(Person p){owner();return !closed&&route(p)!=null;}
    boolean tracks(UUID entity){owner();return hovering.contains(entity);}
    boolean arrivalAllowed(Person p,Villager v,Node n){owner();var r=route(p);return !hovering.contains(v.getUUID())&&(r==null||(!retreating(p,r)||n.id().equals(r.from().id()))&&solid(below(n.anchor()))&&clearFeet(n.anchor()));}
    private boolean uses(Route r,CellKey base){return r!=null&&r.supports().contains(base);}
    boolean departureHeld(Person p,Villager v){
        owner();var prior=completed.get(v.getUUID());if(prior==null)return false;var next=route(p);
        if(prior.supports().stream().anyMatch(c->!uses(next,c)&&rt.root.scaffolds.activeAt(c).filter(s->s.users().containsKey(p.id())).isPresent()))return true;
        if(next==null||!next.equals(prior))completed.remove(v.getUUID());return false;
    }
    private boolean worksiteTravel(Person p,Route r){return rt.root.worksites.mandate(p.id()).filter(m->m.tower().equals(r.from().tower())).isPresent()&&rt.root.lifts.ticket(p.id()).isEmpty();}
    private boolean builder(Person p,Route r){return worksiteTravel(p,r)&&rt.root.people.isBuilder(p.id(),r.from().tower())&&rt.root.worksites.mandate(p.id()).filter(rt.root.worksites::current).isPresent();}
    private boolean retreating(Person p,Route r){return rt.root.trips.trip(p.id()).filter(rt.root.trips::routeChanged).isPresent()||!builder(p,r);}
    private boolean paletteSafe(CellKey c){return loaded(c)&&palette.getCollisionShape(rt.level(),pos(c)).isEmpty();}
    private boolean bound(Person p,Villager v){return v!=null&&presence.boundBody(p)==v&&rt.root.people.authorizes(p.id(),v.getUUID(),p.body().generation());}
    private static double x(AABB b){return (b.minX+b.maxX)/2;}
    private static double z(AABB b){return (b.minZ+b.maxZ)/2;}
    private static boolean centered(AABB b,CellKey f){return b.minX>=f.x()&&b.maxX<=f.x()+1&&b.minZ>=f.z()&&b.maxZ<=f.z()+1&&Math.abs(b.minY-f.y())<=.05;}
    private static AABB volume(CellKey c){return new AABB(c.x()-.02,c.y()-.02,c.z()-.02,c.x()+1.02,c.y()+2.02,c.z()+1.02);}
    private boolean empty(CellKey c,UUID except){return loaded(c)&&rt.level().getEntitiesOfClass(Entity.class,volume(c),e->except==null||!except.equals(e.getUUID())).isEmpty();}
    private boolean bodyClear(CellKey c,Villager v){var a=volume(c);var b=v.getBoundingBox();return b.maxX<=a.minX||b.minX>=a.maxX||b.maxY<=a.minY||b.minY>=a.maxY||b.maxZ<=a.minZ||b.minZ>=a.maxZ;}
    private boolean supportCurrent(CellKey base,UUID builder,TowerId tower){
        var v=rt.root.scaffolds.activeAt(base).orElse(null);
        return v!=null&&v.spec().tower().equals(tower)&&v.spec().support().equals("scaffold")&&(v.state()==State.SUPPORTED||v.state()==State.HANDOFF)&&v.users().containsKey(builder)&&paletteSafe(base)&&"scaffold".equals(rt.port.observe(base).fingerprint())&&rt.root.world.cellState(base).filter(c->!c.quarantined()&&c.owner().equals(tower)&&c.expected().equals("scaffold")).isPresent()&&(v.state()==State.HANDOFF||rt.root.world.activeOperation(base).isEmpty());
    }
    private boolean needs(Spec spec,UUID id){
        if(closed||!spec.support().equals("scaffold")||!spec.air().equals("air")||!Objects.equals(supports.get(spec.cell()),spec.tower())||!owned(spec.cell(),spec.tower())||!paletteSafe(spec.cell()))return false;
        var p=rt.root.people.person(id).orElse(null);if(p==null)return false;var r=route(p);var v=presence.boundBody(p);
        if(r==null||!builder(p,r)||!bound(p,v)||!uses(r,spec.cell()))return false;
        var b=v.getBoundingBox();if(r.vertical())return Math.abs(b.minY-spec.cell().y())+Math.abs(x(b)-spec.cell().x()-.5)+Math.abs(z(b)-spec.cell().z()-.5)<=1.65;
        return Math.abs(b.minY-(spec.cell().y()+1))<=.08&&Math.abs(x(b)-spec.cell().x()-.5)+Math.abs(z(b)-spec.cell().z()-.5)<=1.35;
    }
    private boolean clear(Spec spec,Optional<UUID> builder){
        if(closed||!Objects.equals(supports.get(spec.cell()),spec.tower())||!loaded(spec.cell()))return false;
        if(builder.isEmpty())return empty(spec.cell(),null);
        var p=rt.root.people.person(builder.get()).orElse(null);if(p==null)return false;var v=presence.boundBody(p);
        if(!bound(p,v))return false;
        var r=route(p);if(uses(r,spec.cell())){
            // v31.1: compare full WORLD AABB with the actual world cell. A returning
            // builder relinquishes only the supports wholly behind it, never future return cells.
            if(!retreating(p,r)||!worksiteTravel(p,r)||!bodyClear(spec.cell(),v))return false;
            if(r.vertical()){
                double along=progress(r,v.getBoundingBox());int i=r.feet().indexOf(spec.cell());
                var needed=new ArrayList<CellKey>();return along>=0&&i>0&&along<i&&verticalSweep(p,r,v,v.getBoundingBox(),needed)&&needed.isEmpty();
            }
            var a=r.from().anchor();var end=r.to().anchor();var b=v.getBoundingBox();var c=spec.cell();
            if(!r.feet().stream().map(NativeScaffoldAccess::below).anyMatch(c::equals)||Math.abs(b.minY-a.y())>.05)return false;
            boolean past=a.x()!=end.x()?a.x()<end.x()?b.maxX<c.x()-.02:b.minX>c.x()+1.02:a.z()<end.z()?b.maxZ<c.z()-.02:b.minZ>c.z()+1.02;
            return past&&standingSupported(p,r,v);
        }
        if(hovering.contains(v.getUUID()))return false;
        // Require an actual solid, collision-clear endpoint (not just absence in the cell).
        var node=rt.root.routes.node(p.anchor()).orElse(null);
        return node!=null&&solid(below(node.anchor()))&&presence.physicallyAt(v,node.anchor())&&rt.level().noCollision(v,v.getBoundingBox())&&bodyClear(spec.cell(),v);
    }
    private static boolean floorMaterial(String value){return Set.of("stone","iron","obsidian").contains(value);}
    private boolean floorGeometry(View support,BuildPlanRegistry.Task task,WorldCellsPort.Observation observation){
        var c=support.spec().cell();
        return !closed&&task.spec().cell().equals(c)&&task.tower().equals(support.spec().tower())
            &&task.state()==BuildPlanRegistry.State.PENDING&&floorMaterial(task.spec().target())
            &&!verticalSupports.contains(c)&&Objects.equals(supports.get(c),task.tower())&&owned(c,task.tower())&&paletteSafe(c)&&clearFeet(above(c))
            &&(support.state()==State.SUPPORTED||support.state()==State.HANDOFF)
            &&observation.equals(rt.port.observe(c))&&observation.availability()==WorldCellsPort.Availability.ENTITY_TICKING
            &&(support.spec().support().equals(observation.fingerprint())&&empty(c,null)
                ||support.state()==State.HANDOFF&&task.spec().target().equals(observation.fingerprint()));
    }
    private boolean floorWorker(Person p,BuildPlanRegistry.Task task){
        var m=rt.root.worksites.mandate(p.id()).orElse(null);if(m==null||!m.cell().equals(task.spec().cell())||!m.section().equals(task.section())||!m.tower().equals(task.tower())||!rt.root.worksites.permitsLease(p.id(),task.section(),m.cell()))return false;
        var n=rt.root.routes.node(m.anchor()).orElse(null);var c=m.cell();if(n==null||!n.tower().equals(m.tower())||!n.anchor().dimension().equals(c.dimension()))return false;
        var a=n.anchor();var v=presence.boundBody(p);
        return a.y()==c.y()+1&&Math.abs((long)a.x()-c.x())+Math.abs((long)a.z()-c.z())==1
            &&bound(p,v)&&!hovering.contains(v.getUUID())&&solid(below(a))&&clearFeet(a)
            &&rt.root.lifts.ticket(p.id()).isEmpty()&&presence.movementController().safeAt(p,n);
    }
    /** Only an already assigned grounded adjacent builder may use the existing floor executor.
     * This port is deliberately not general worksite reach/vertical work authority. */
    public CrewWork.WorksitePort floorWorksite(){owner();return new CrewWork.WorksitePort(){
        public boolean safeWorksite(Person p,BuildAssignments.Token token){
            var t=rt.root.builds.task(token.section(),token.cell()).orElse(null);
            return t!=null&&token.builder().equals(p.id())&&rt.root.buildAssignments.valid(token)&&rt.root.scaffolds.activeAt(token.cell()).isPresent()&&floorWorker(p,t);
        }
        public boolean safeFloorReplacement(Person p,BuildAssignments.Token token,View support,BuildPlanRegistry.Task task,WorldCellsPort.Observation observation){
            return safeWorksite(p,token)&&task.section().equals(token.section())&&task.spec().cell().equals(token.cell())&&floorGeometry(support,task,observation);
        }
    };}
    /** Candidate preference only when real work can start, not merely because a plan exists. */
    private boolean preferFloor(Spec spec,BuildPlanRegistry.Task task){
        var m=rt.root.worksites.mandateAt(spec.cell()).orElse(null);if(m==null)return false;
        var p=rt.root.people.person(m.builder()).orElse(null);var support=rt.root.scaffolds.activeAt(spec.cell()).orElse(null);
        return p!=null&&support!=null&&floorWorker(p,task)&&floorGeometry(support,task,rt.port.observe(spec.cell()));
    }
    public CellWorkDriver.AccessPort floorAccess(){owner();return this::access;}
    private CellWorkDriver.Access access(CellWorkDriver.Work work,WorldCellsPort.Observation observation){
        var v=rt.root.scaffolds.activeAt(work.cell()).orElse(null);
        if(work.source()==CellWorkDriver.Source.SCAFFOLD_FLOOR_HANDOFF){
            var task=rt.root.builds.claimAt(work.cell()).orElse(null);
            return v!=null&&task!=null&&work.tower().equals(task.tower())&&work.target().equals(task.spec().target())&&floorGeometry(v,task,observation)?CellWorkDriver.Access.ALLOW:CellWorkDriver.Access.DENY;
        }
        if(v==null||!v.spec().id().equals(work.project())||!v.spec().tower().equals(work.tower())||!owned(work.cell(),work.tower())||!loaded(work.cell())||!rt.port.noBlockEntities(List.of(work.cell())))return CellWorkDriver.Access.DENY;
        boolean allow=switch(work.source()){
            case SCAFFOLD -> paletteSafe(work.cell())&&work.target().equals("scaffold")&&v.state()==State.REQUESTED&&(v.users().keySet().stream().anyMatch(id->needs(v.spec(),id))||"scaffold".equals(observation.fingerprint()));
            case SCAFFOLD_RETIREMENT -> work.target().equals("air")&&v.state()==State.RETIRING&&v.users().isEmpty()&&clear(v.spec(),Optional.empty());
            default -> false;
        };return allow?CellWorkDriver.Access.ALLOW:CellWorkDriver.Access.DENY;
    }
    /** Only the current, bound, leased builder may overlap its own noncolliding
     * vertical support creation. This grants no removal, replacement or shaft write. */
    private boolean ownVerticalBody(MutationIntent i,Entity body){
        if(!verticalSupports.contains(i.cell())||!i.before().equals("air")||!i.after().equals("scaffold"))return false;
        var support=rt.root.scaffolds.activeAt(i.cell()).orElse(null);
        return support!=null&&support.state()==State.REQUESTED&&support.users().keySet().stream().anyMatch(id->{
            var p=rt.root.people.person(id).orElse(null);return p!=null&&body==presence.boundBody(p)&&needs(support.spec(),id);
        });
    }
    private boolean mutationAllowed(MutationIntent i){
        if(closed)return false;var v=rt.root.scaffolds.activeAt(i.cell()).orElse(null);if(v==null)return false;
        var source=i.after().equals("scaffold")&&i.before().equals("air")?CellWorkDriver.Source.SCAFFOLD:i.before().equals("scaffold")&&i.after().equals("air")?CellWorkDriver.Source.SCAFFOLD_RETIREMENT:null;
        if(source==null)return rt.root.scaffolds.permitsFloorWrite(i)&&empty(i.cell(),null)&&rt.root.builds.claimAt(i.cell()).filter(t->floorGeometry(v,t,rt.port.observe(i.cell()))).isPresent();var work=new CellWorkDriver.Work(source,v.spec().id(),v.spec().tower(),v.spec().cell(),i.after());
        return i.tower().equals(work.tower())&&work.operation().equals(i.id())&&access(work,rt.port.observe(i.cell()))==CellWorkDriver.Access.ALLOW
            &&(!verticalSupports.contains(i.cell())||rt.level().getEntitiesOfClass(Entity.class,volume(i.cell()),e->!ownVerticalBody(i,e)).isEmpty());
    }
    public SimulationDriver.ScaffoldPorts ports(int budget){owner();return new SimulationDriver.ScaffoldPorts(new ScaffoldLifecycle.Ports(rt.port,this::access,this::needs,this::clear,this::preferFloor),budget);}
    private boolean standingSupported(Person p,Route r,Villager v){
        var b=v.getBoundingBox();if(!rt.level().noCollision(v,b))return false;
        for(int xx=(int)Math.floor(b.minX);xx<Math.ceil(b.maxX);xx++)for(int zz=(int)Math.floor(b.minZ);zz<Math.ceil(b.maxZ);zz++){
            var f=new CellKey(r.from().anchor().dimension(),xx,r.from().anchor().y(),zz);var base=below(f);
            if(!r.feet().contains(f)||!clearFeet(f)||!owned(base,r.from().tower())||!solid(base)&&!supportCurrent(base,p.id(),r.from().tower()))return false;
        }
        return true;
    }
    /** Entity Pre may see a queued driver command on every tick. Submit once to the
     * existing bounded FIFO, then revalidate current need at actual planning time. */
    private void request(Person p,Route r,CellKey base){
        pendingNeeds.values().removeIf(t->t.state()!=AsyncCommandLane.State.QUEUED&&t.state()!=AsyncCommandLane.State.PERSISTING);
        if(pendingNeeds.containsKey(p.id())||pendingNeeds.size()>=128||!owned(base,r.from().tower())||!loaded(base))return;
        if(!canRequest(p.id(),r,base))return;
        rt.lane.submit(()->planNeed(p.id(),r,base)).ifPresent(t->pendingNeeds.put(p.id(),t));
    }
    private boolean canRequest(UUID builder,Route r,CellKey base){
        var existing=rt.root.scaffolds.activeAt(base).orElse(null);
        if(existing!=null)return !existing.users().containsKey(builder)&&(existing.state()==State.REQUESTED||existing.state()==State.SUPPORTED)&&needs(existing.spec(),builder);
        return "air".equals(rt.port.observe(base).fingerprint())&&rt.root.builds.claimAt(base).filter(t->t.state()==BuildPlanRegistry.State.VERIFIED).isEmpty()
            &&rt.root.world.activeOperation(base).isEmpty()&&!rt.root.resources.fenced(base)&&rt.root.preparation.readyAt(base)&&rt.root.floors.containsHeight(r.from().tower(),base.y())
            &&needs(new Spec(UUID.randomUUID(),r.from().tower(),base,"air","scaffold"),builder);
    }
    private Transition<Boolean> planNeed(UUID builder,Route r,CellKey base){
        if(closed||!canRequest(builder,r,base))return Transition.done(false);
        var existing=rt.root.scaffolds.activeAt(base).orElse(null);
        var t=existing==null?rt.root.scaffolds.planRequest(new Spec(UUID.randomUUID(),r.from().tower(),base,"air","scaffold"),builder,this::needs)
            :rt.root.scaffolds.planJoin(existing.spec().id(),existing.revision(),builder,this::needs);
        return new Transition<>(t.events(),true,t.afterInstall());
    }
    private void log(Person p,Villager v,String state,CellKey c){
        String status=state+"/"+c;if(lastStatus.size()>=256&&!lastStatus.containsKey(v.getUUID()))lastStatus.clear();
        if(!status.equals(lastStatus.put(v.getUUID(),status))){var b=v.getBoundingBox();var t=rt.root.trips.trip(p.id()).orElseThrow();
            var support=rt.root.scaffolds.activeAt(c).map(s->s.spec().id().toString()).orElse("none");
            System.out.println("SBT_SCAFFOLD person="+p.id()+" entity="+v.getUUID()+" binding="+p.body().generation()+" trip="+t.serial()+" leg="+t.index()+" edge="+t.current().edge()+" state="+state+" cell="+c+" support="+support+" box="+b.minX+","+b.minY+","+b.minZ+","+b.maxX+","+b.maxY+","+b.maxZ+" post="+rt.posts());
        }
    }
    /** Same native NoAI contact contract as initial body and carrier steps. A horizontal
     * Entity.move can clear onGround; never release hover or acknowledge arrival until
     * the original body's actual downward collision with the verified endpoint. */
    private boolean land(Villager v,CellKey target){
        var b=v.getBoundingBox();
        if(!centered(b,target)||Math.abs(b.minY-target.y())>.001||!solid(below(target))||!clearFeet(target)
            ||!empty(below(target),v.getUUID())||!rt.level().noCollision(v,b))return false;
        if(!v.onGround())v.move(MoverType.SELF,new Vec3(0,-.01,0));
        if(!v.onGround()||Math.abs(v.getBoundingBox().minY-b.minY)>.001||!centered(v.getBoundingBox(),target))return false;
        v.resetFallDistance();return true;
    }
    private static double px(CellKey c){return c.x()+.5;}
    private static double pz(CellKey c){return c.z()+.5;}
    /** Project only a genuinely observed, near-center pose onto the registered unit segments. */
    private static double progress(Route r,AABB b){
        for(int i=0;i<r.feet().size()-1;i++){
            var a=r.feet().get(i);var n=r.feet().get(i+1);double dx=px(n)-px(a),dy=n.y()-a.y(),dz=pz(n)-pz(a);
            double t=(x(b)-px(a))*dx+(b.minY-a.y())*dy+(z(b)-pz(a))*dz;
            if(t>=-.001&&t<=1.001&&Math.abs(x(b)-px(a)-dx*t)<.025&&Math.abs(b.minY-a.y()-dy*t)<.025&&Math.abs(z(b)-pz(a)-dz*t)<.025)return i+Math.max(0,Math.min(1,t));
        }
        return -1;
    }
    private boolean observedPassable(CellKey c,TowerId tower){
        var view=rt.root.scaffolds.activeAt(c).orElse(null);
        return view!=null&&view.spec().tower().equals(tower)&&view.state()==State.SUPPORTED&&paletteSafe(c)&&"scaffold".equals(rt.port.observe(c).fingerprint())&&rt.root.world.cellState(c).filter(v->!v.quarantined()&&v.expected().equals("scaffold")&&v.owner().equals(tower)).isPresent();
    }
    private boolean verticalSweep(Person p,Route r,Villager v,AABB sweep,List<CellKey> needed){
        var dim=r.from().anchor().dimension();var tower=r.from().tower();
        for(int xx=(int)Math.floor(sweep.minX);xx<Math.ceil(sweep.maxX);xx++)for(int zz=(int)Math.floor(sweep.minZ);zz<Math.ceil(sweep.maxZ);zz++){
            // Every intersected foot position must have either a grounded endpoint or a leased column support.
            for(int yy=(int)Math.floor(sweep.minY+.00001);yy<=Math.floor(Math.max(sweep.minY,sweep.maxY-(v.getBoundingBox().maxY-v.getBoundingBox().minY))+.00001);yy++){
                var f=new CellKey(dim,xx,yy,zz);if(!r.feet().contains(f))return false;
                var support=r.support(f);if(r.supports().contains(support)){
                    if(!supportCurrent(support,p.id(),tower))needed.add(support);
                }else if(!solid(support))return false;
            }
            for(int yy=(int)Math.floor(sweep.minY+.00001);yy<Math.ceil(sweep.maxY-.00001);yy++){
                var c=new CellKey(dim,xx,yy,zz);
                if(!owned(c,tower)||!loaded(c)||!rt.port.noBlockEntities(List.of(c)))return false;
                if(!"air".equals(rt.port.observe(c).fingerprint())&&!observedPassable(c,tower))return false;
            }
        }
        return rt.level().noCollision(v,sweep)&&rt.level().getEntitiesOfClass(Entity.class,sweep,e->e!=v).isEmpty();
    }
    /** Vanilla arrival may be anywhere inside the origin tile, not its center.
     * Align only on the already observed grounded platform before entering the column. */
    private void centerOrigin(Person p,Route r,Villager v){
        var a=r.feet().getFirst();var b=v.getBoundingBox();if(!centered(b,a)||!land(v,a))return;
        double dx=px(a)-x(b),dz=pz(a)-z(b),len=Math.hypot(dx,dz);if(len<.001)return;
        double scale=Math.min(1,.105/len);dx*=scale;dz*=scale;
        var sweep=new AABB(Math.min(b.minX,b.minX+dx),b.minY,Math.min(b.minZ,b.minZ+dz),Math.max(b.maxX,b.maxX+dx),b.maxY,Math.max(b.maxZ,b.maxZ+dz));
        if(!centered(sweep,a)||!rt.level().noCollision(v,sweep)||!rt.level().getEntitiesOfClass(Entity.class,sweep,e->e!=v).isEmpty())return;
        v.move(MoverType.SELF,new Vec3(dx,0,dz));land(v,a);log(p,v,"ALIGN_VERTICAL_ORIGIN",a);
    }
    private void verticalStep(Person p,Route r,Villager v,boolean recovery){
        var b=v.getBoundingBox();double along=progress(r,b);
        if(!hovering.contains(v.getUUID())&&centered(b,r.feet().getFirst())&&(Math.abs(x(b)-px(r.feet().getFirst()))>.001||Math.abs(z(b)-pz(r.feet().getFirst()))>.001)){centerOrigin(p,r,v);return;}
        if(along<0||!hovering.contains(v.getUUID())&&!v.onGround())return;
        int i=recovery?(int)Math.ceil(along-.00001)-1:(int)Math.floor(along+.00001)+1;
        if(i<0||i>=r.feet().size())return;var next=r.feet().get(i);
        double dx=px(next)-x(b),dy=next.y()-b.minY,dz=pz(next)-z(b),len=Math.sqrt(dx*dx+dy*dy+dz*dz);
        if(len<.00001)return;double scale=Math.min(1,.105/len);dx*=scale;dy*=scale;dz*=scale;
        var sweep=new AABB(Math.min(b.minX,b.minX+dx),Math.min(b.minY,b.minY+dy),Math.min(b.minZ,b.minZ+dz),Math.max(b.maxX,b.maxX+dx),Math.max(b.maxY,b.maxY+dy),Math.max(b.maxZ,b.maxZ+dz));
        var needed=new ArrayList<CellKey>();if(!verticalSweep(p,r,v,sweep,needed)){log(p,v,"WAIT_VERTICAL_CLEAR",next);return;}
        if(!needed.isEmpty()){if(builder(p,r))request(p,r,needed.getFirst());log(p,v,"WAIT_VERTICAL_SUPPORT",needed.getFirst());return;}
        hovering.add(v.getUUID());v.setNoGravity(true);v.setDeltaMovement(0,0,0);v.move(MoverType.SELF,new Vec3(dx,dy,dz));
        log(p,v,progress(r,v.getBoundingBox())>=0?"VERTICAL_STEP":"WAIT_UNEXPECTED_MOTION",next);
    }
    void step(Person p,Villager v,boolean recovery){
        owner();var r=route(p);if(closed||r==null||!worksiteTravel(p,r)||!bound(p,v))return;
        recovery=recovery||retreating(p,r);if(hovering.contains(v.getUUID()))v.setDeltaMovement(0,0,0);
        var b=v.getBoundingBox();var feet=r.feet();var origin=feet.getFirst();var target=recovery?origin:feet.getLast();
        if(centered(b,target)&&solid(below(target))&&clearFeet(target)&&(!r.vertical()||Math.abs(b.minY-target.y())<.001&&Math.abs(x(b)-px(target))<.001&&Math.abs(z(b)-pz(target))<.001)){
            if(hovering.contains(v.getUUID())&&!land(v,target)){log(p,v,"WAIT_ENDPOINT_CONTACT",target);return;}
            if(hovering.remove(v.getUUID())){v.setNoGravity(false);v.setDeltaMovement(0,0,0);completed.put(v.getUUID(),r);}log(p,v,"SAFE_ENDPOINT",target);return;
        }
        if(r.vertical()){verticalStep(p,r,v,recovery);return;}
        if(Math.abs(b.minY-origin.y())>.05||!rt.level().noCollision(v,b)||!hovering.contains(v.getUUID())&&(!v.onGround()||!standingSupported(p,r,v)))return;
        double dx=target.x()+.5-x(b),dz=target.z()+.5-z(b),length=Math.hypot(dx,dz);if(length<.001)return;
        double step=Math.min(.105,length),sx=dx*step/length,sz=dz*step/length;
        var sweep=new AABB(Math.min(b.minX,b.minX+sx),b.minY,Math.min(b.minZ,b.minZ+sz),Math.max(b.maxX,b.maxX+sx),b.maxY,Math.max(b.maxZ,b.maxZ+sz));
        var needed=new ArrayList<CellKey>();for(int xx=(int)Math.floor(sweep.minX);xx<Math.ceil(sweep.maxX);xx++)for(int zz=(int)Math.floor(sweep.minZ);zz<Math.ceil(sweep.maxZ);zz++){
            var f=new CellKey(origin.dimension(),xx,origin.y(),zz);if(!feet.contains(f)||!owned(f,r.from().tower())||!clearFeet(f)||!empty(below(f),v.getUUID())){log(p,v,"WAIT_CLEAR",f);return;}
            var base=below(f);if(!solid(base)&&!supportCurrent(base,p.id(),r.from().tower()))needed.add(base);
        }
        if(!needed.isEmpty()){if(builder(p,r))for(var base:needed)if(supports.containsKey(base)&&!base.equals(below(origin))&&!base.equals(below(feet.getLast()))){request(p,r,base);break;}log(p,v,"WAIT_SUPPORT",needed.getFirst());return;}
        if(!rt.level().noCollision(v,sweep)||!rt.level().getEntitiesOfClass(Entity.class,sweep,e->!e.getUUID().equals(v.getUUID())).isEmpty())return;
        // A3 v29 controlled movement: no teleport/noClip. Gravity is held only over a
        // fully observed support route and handed back at an actual solid endpoint.
        hovering.add(v.getUUID());v.setNoGravity(true);v.setDeltaMovement(0,0,0);v.move(MoverType.SELF,new Vec3(sx,0,sz));
        var after=v.getBoundingBox();boolean within=after.minX>=sweep.minX-.001&&after.maxX<=sweep.maxX+.001&&after.minZ>=sweep.minZ-.001&&after.maxZ<=sweep.maxZ+.001&&Math.abs(after.minY-b.minY)<.05;
        log(p,v,!within?"WAIT_UNEXPECTED_MOTION":Math.hypot(x(after)-x(b),z(after)-z(b))>.001?"MOVING":"WAIT_COLLISION",target);
    }
    void pause(Villager v){owner();if(hovering.contains(v.getUUID()))v.setDeltaMovement(0,0,0);}
    void departed(UUID id){owner();hovering.remove(id);completed.remove(id);lastStatus.remove(id);}
    void close(){owner();closed=true;watch.close();lastStatus.clear();hovering.clear();completed.clear();pendingNeeds.clear();}
}
