package com.simblocktower.foundation;

import com.simblocktower.foundation.core.Ids.CellKey;
import com.simblocktower.foundation.journal.Transition;
import com.simblocktower.foundation.navigation.RouteNetwork.Leg;
import com.simblocktower.foundation.lift.InitialShaftGeometry;
import com.simblocktower.foundation.lift.LiftTypes.*;
import com.simblocktower.foundation.lift.ShaftSpaceIndex.Layout;
import com.simblocktower.foundation.world.*;
import java.util.*;
import java.util.function.Supplier;

/** Select an already owner-backed first ordinary transport scope. No initialization,
 * automatic Start, new room/service, physical proof or journal command. */
public record CanonicalMobilityScope(Service service,UUID car,Layout layout,
                                    StationAccessCommissioning.ObservationPlan stations,Set<CellKey> transferred){
    public CanonicalMobilityScope{Objects.requireNonNull(service);Objects.requireNonNull(car);Objects.requireNonNull(layout);Objects.requireNonNull(stations);transferred=Set.copyOf(transferred);}
    public static Optional<CanonicalMobilityScope> select(SimulationRoot root,WorldCellsPort world){
        if(!root.towers.state().started()||root.calendar.state().isEmpty()||root.towers.activeCount()!=1)return Optional.empty();
        var c=root.lifts.soleCar().orElse(null);if(c==null)return Optional.empty();
        var s=root.lifts.service(c.service()).orElseThrow();var l=root.lifts.layout(s.id()).orElse(null);
        if(!root.towers.activeTowers().getFirst().tower().equals(s.tower())||l==null||s.profile()!=Profile.STANDARD||!l.dimension().equals("minecraft:overworld")||s.capacity()>21)return Optional.empty();
        return root.stationAccessCommissioning.reviewedPlan(s.id(),world).flatMap(p->owned(root,s,c,l,p));
    }
    private static Optional<CanonicalMobilityScope> owned(SimulationRoot root,Service s,Car car,Layout l,StationAccessCommissioning.ObservationPlan p){
        Set<CellKey> exact;try{exact=InitialShaftGeometry.exclusive(s,l);}catch(IllegalArgumentException ex){return Optional.empty();}
        var actual=root.builds.shaftTransferCells();
        if(!actual.keySet().equals(exact)||actual.values().stream().anyMatch(id->!id.equals(s.id())))return Optional.empty();
        // Bounded first native scope, no room observation mistaken for shaft ownership.
        if(p.cells().size()>4096||p.cells().stream().anyMatch(exact::contains))return Optional.empty();
        return Optional.of(new CanonicalMobilityScope(s,car.id(),l,p,exact));
    }
    public boolean current(SimulationRoot root,WorldCellsPort world){return select(root,world).filter(this::equals).isPresent();}
    public boolean walkAllows(Leg leg,CellKey cell){
        for(var stop:stations.access().stops()){
            if(stop.onward().equals(leg))return stop.walk().contains(cell)&&!stop.queue().contains(cell);
            if(stop.entry().equals(leg))return stations.rooms().stream().filter(r->r.section().id().equals(stop.room().section())).anyMatch(r->r.walks().getOrDefault(leg.edge(),List.of()).contains(cell));
        }
        return false;
    }
    public boolean anchorAllows(UUID node,CellKey cell){return stations.rooms().stream().flatMap(r->r.nodes().stream()).anyMatch(n->n.id().equals(node)&&n.anchor().equals(cell))&&stations.access().stops().stream().anyMatch(s->s.walk().contains(cell));}
    public boolean owns(CellGroup g){return g.subject().equals(car)&&g.tower().equals(service.tower())&&transferred.containsAll(g.keys());}

    /** One synchronous owner-thread permission window for an exact currently
     * derived Fleet group. All physical checks and durable effects remain gateway/port owned. */
    public static final class Effects {
        private final Thread owner=Thread.currentThread();private final SimulationRoot root;private final CanonicalMobilityScope scope;
        private CellGroup armed;
        public Effects(SimulationRoot root,CanonicalMobilityScope scope){this.root=Objects.requireNonNull(root);this.scope=Objects.requireNonNull(scope);}
        private void owner(){if(Thread.currentThread()!=owner)throw new IllegalStateException("mobility effect owner only");}
        public boolean permits(MutationIntent i){
            owner();var g=armed;if(g==null||!i.id().equals(g.id())||!i.tower().equals(g.tower()))return false;
            return g.cells().stream().filter(CellGroup.Delta::changes).anyMatch(d->i.cell().equals(d.key())&&i.expectedRevision()==d.revision()&&i.before().equals(d.before())&&i.after().equals(d.after()));
        }
        public Transition<WorldMutationGateway.Result> execute(CellGroup g,boolean recovery,WorldCellsPort world,Supplier<Transition<WorldMutationGateway.Result>> command){
            owner();if(armed!=null)throw new IllegalStateException("nested mobility effect");
            if(!scope.owns(g)||!scope.current(root,world)||!root.fleetProjectionCurrent(g,recovery))return Transition.done(new WorldMutationGateway.Result(WorldMutationGateway.Code.PENDING,"ORDINARY_EFFECT_SCOPE_WAIT"));
            armed=g;try{return command.get();}finally{armed=null;}
        }
    }
}
