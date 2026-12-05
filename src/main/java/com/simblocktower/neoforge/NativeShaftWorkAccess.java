package com.simblocktower.neoforge;

import com.simblocktower.foundation.SimulationDriver;
import com.simblocktower.foundation.construction.*;
import com.simblocktower.foundation.core.Ids.CellKey;
import com.simblocktower.foundation.lift.*;
import com.simblocktower.foundation.lift.LiftTypes.Service;
import com.simblocktower.foundation.lift.ShaftSpaceIndex.*;
import com.simblocktower.foundation.navigation.RouteNetwork.Node;
import com.simblocktower.foundation.person.PersonRegistry.Person;
import com.simblocktower.foundation.world.WorldCellsPort;
import com.simblocktower.foundation.world.WorldCellsPort.Availability;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import java.util.*;

/** Explicit loaded, grounded side-wall scope. Not authority for entry/hover inside
 * the shaft, door dismantling or work from an unverified surface. No new state owner. */
public final class NativeShaftWorkAccess implements AutoCloseable {
    public record Site(UUID station,CellKey cell,UUID anchor){public Site{Objects.requireNonNull(station);Objects.requireNonNull(cell);Objects.requireNonNull(anchor);}}
    private final ServerFoundationRuntime rt;
    private final NativeMovementController movement;
    private final Service service;
    private final Layout layout;
    private final Map<CellKey,Site> sites;
    private final NeoForgeCellPort.WatchLease watch;
    private boolean closed;
    NativeShaftWorkAccess(ServerFoundationRuntime rt,NativeStationPresence presence,UUID id,Collection<Site> registered){
        this.rt=rt;movement=presence.movementController();service=rt.root.lifts.service(id).orElseThrow();layout=rt.root.lifts.layout(id).orElseThrow();
        if(!CabinGeometry.matches(service,layout)||registered.isEmpty()||registered.size()>128)throw new IllegalArgumentException("bounded shaft work sites required");
        var index=new HashMap<CellKey,Site>();var cells=new HashSet<CellKey>();
        for(var site:registered){var anchor=rt.root.routes.node(site.anchor()).orElseThrow();validate(site,anchor);
            if(index.putIfAbsent(site.cell(),site)!=null)throw new IllegalArgumentException("duplicate shaft work site");
            cells.addAll(List.of(site.cell(),anchor.anchor(),dy(anchor.anchor(),-1),dy(anchor.anchor(),1)));
            var door=StationDoor.shape(service,layout,site.station(),false);cells.addAll(door.leaves().keySet());cells.addAll(door.supports());
        }
        sites=Map.copyOf(index);watch=rt.port.retainAll(cells);
    }
    private static CellKey dy(CellKey c,int delta){return new CellKey(c.dimension(),c.x(),Math.addExact(c.y(),delta),c.z());}
    private static CellKey upper(CellKey c){return new CellKey(c.dimension(),Math.addExact(c.x(),1),Math.addExact(c.y(),1),Math.addExact(c.z(),1));}
    private boolean sideWall(CellKey c){int across=switch(layout.axis()){case Z_POS,Z_NEG->c.x()-layout.x();case X_POS,X_NEG->c.z()-layout.z();};return across==0||across==layout.width()-1;}
    private void validate(Site site,Node anchor){var c=site.cell();var a=anchor.anchor();int y=service.station(site.station()).height();
        if(!layout.volume(service).contains(c)||!sideWall(c)||c.y()<y-1||c.y()>y+3||layout.volume(service).contains(a)||!anchor.tower().equals(service.tower())||!a.dimension().equals(c.dimension()))throw new IllegalArgumentException("not a fixed side-wall worksite");
        if(Math.abs((long)a.x()-c.x())+Math.abs((long)a.z()-c.z())!=1||a.y()!=y||c.y()<a.y()||c.y()>a.y()+1)throw new IllegalArgumentException("outside adjacent grounded reach");
        if(rt.root.towers.ownerAt(a).filter(service.tower()::equals).isEmpty())throw new IllegalArgumentException("unowned work platform");
    }
    private boolean readable(){return !closed&&rt.root.healthy();}
    private boolean loaded(CellKey c){return readable()&&rt.port.observe(c).availability()==Availability.ENTITY_TICKING&&rt.port.noBlockEntities(List.of(c))&&rt.port.roomExposureAllowed(List.of(c));}
    private boolean fresh(CellKey c,String expected){return loaded(c)&&rt.root.world.activeOperation(c).isEmpty()&&rt.root.world.cellState(c).filter(s->!s.quarantined()&&s.owner().equals(service.tower())&&s.expected().equals(expected)).isPresent()&&expected.equals(rt.port.observe(c).fingerprint());}
    private boolean solid(CellKey c){return rt.root.world.cellState(c).map(s->StationDoor.support(s.expected())&&fresh(c,s.expected())).orElse(false);}
    private boolean platform(Site site){var n=rt.root.routes.node(site.anchor()).orElse(null);if(n==null)return false;var a=n.anchor();return solid(dy(a,-1))&&fresh(a,"air")&&fresh(dy(a,1),"air");}
    private boolean door(Site site){var d=StationDoor.shape(service,layout,site.station(),false);return d.leaves().entrySet().stream().allMatch(e->fresh(e.getKey(),e.getValue()))&&d.supports().stream().allMatch(this::solid);}
    private boolean empty(CellKey c){return loaded(c)&&rt.level().getEntitiesOfClass(Entity.class,new AABB(c.x(),c.y(),c.z(),c.x()+1,c.y()+2,c.z()+1),e->true).isEmpty();}
    private boolean body(Person p,Site site){var n=rt.root.routes.node(site.anchor()).orElse(null);return n!=null&&platform(site)&&rt.root.trips.trip(p.id()).isEmpty()&&rt.root.lifts.ticket(p.id()).isEmpty()&&movement.safeAt(p,n);}
    private boolean clear(Person p,Site s){return body(p,s)&&empty(s.cell());}
    private boolean entry(Person p,WorksiteBook.Mandate m,BuildPlanRegistry.Task task,Site s,SimulationDriver.CrewPorts base){
        return rt.root.worksites.current(m)&&rt.root.worksites.mandate(p.id()).filter(m::equals).isPresent()&&StationDoor.support(task.spec().target())&&base.readiness().current(p,task)&&clear(p,s)&&door(s);
    }
    private boolean permitted(Person p,BuildPlanRegistry.Task task,Site s,SimulationDriver.CrewPorts base){var m=rt.root.worksites.mandate(p.id()).orElse(null);return m!=null&&m.anchor().equals(s.anchor())&&m.cell().equals(s.cell())&&m.section().equals(task.section())&&entry(p,m,task,s,base)&&rt.root.lifts.allowsWrite(task.work().operation(),task.tower(),s.cell());}
    /** Site proof is re-evaluated by the existing crew command path. All ordinary
     * work remains delegated; no default grant for a different protected cell. */
    public SimulationDriver.CrewPorts ports(SimulationDriver.CrewPorts base){
        if(closed||base.world()!=rt.port||base.locations()==null)throw new IllegalArgumentException("existing loaded routed crew ports required");
        var locations=new WorksiteBook.SitePort(){
            public Optional<UUID> candidate(Person p,BuildPlanRegistry.Task t){var s=sites.get(t.spec().cell());return s==null?base.locations().candidate(p,t):platform(s)&&StationDoor.support(t.spec().target())?Optional.of(s.anchor()):Optional.empty();}
            public boolean clear(Person p,WorksiteBook.Mandate m){var s=sites.get(m.cell());return s==null?base.locations().clear(p,m):NativeShaftWorkAccess.this.clear(p,s);}
            public boolean abandon(Person p,WorksiteBook.Mandate m){return base.locations().abandon(p,m);}
            public long workTicks(Person p,BuildPlanRegistry.Task t){return base.locations().workTicks(p,t);}
            public long worked(Person p,WorksiteBook.Mandate m,BuildPlanRegistry.Task t,long after,long through){var s=sites.get(m.cell());return s!=null&&!permitted(p,t,s,base)?0:base.locations().worked(p,m,t,after,through);}
            public Optional<WorksiteBook.ShaftSite> shaftSite(Person p,WorksiteBook.Mandate m,BuildPlanRegistry.Task t){var s=sites.get(m.cell());if(s==null)return base.locations().shaftSite(p,m,t);if(!s.anchor().equals(m.anchor())||!service.tower().equals(m.tower()))return Optional.empty();return Optional.of(new WorksiteBook.ShaftSite(service.id(),s.station(),s.cell(),upper(s.cell()),()->entry(p,m,t,s,base),()->NativeShaftWorkAccess.this.clear(p,s),()->door(s)&&solid(s.cell())));}
        };
        var worksite=new CrewWork.WorksitePort(){
            public boolean safeWorksite(Person p,BuildAssignments.Token token){var s=sites.get(token.cell());return s==null?base.worksite().safeWorksite(p,token):rt.root.builds.task(token.section(),token.cell()).filter(t->permitted(p,t,s,base)).isPresent();}
            public boolean safeFloorReplacement(Person p,BuildAssignments.Token t,ScaffoldSupportRegistry.View v,BuildPlanRegistry.Task floor,WorldCellsPort.Observation o){return !sites.containsKey(t.cell())&&base.worksite().safeFloorReplacement(p,t,v,floor,o);}
        };
        return new SimulationDriver.CrewPorts(rt.port,base.access(),worksite,(p,t)->{var s=sites.get(t.spec().cell());return s==null?base.readiness().current(p,t):permitted(p,t,s,base);},base.builderBudget(),base.candidateBudget(),base.ttl(),locations,base.orders(),base.orderBudget(),base.logicalProof(),base.projectionBudget());
    }
    @Override public void close(){if(!closed){closed=true;watch.close();}}
}
