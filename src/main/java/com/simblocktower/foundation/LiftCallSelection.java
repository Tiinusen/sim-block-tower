package com.simblocktower.foundation;

import com.simblocktower.foundation.core.Ids.CellKey;
import com.simblocktower.foundation.journal.Transition;
import com.simblocktower.foundation.lift.*;
import com.simblocktower.foundation.lift.LiftTypes.*;
import com.simblocktower.foundation.navigation.RouteNetwork.*;
import com.simblocktower.foundation.navigation.RoutePlanner;
import com.simblocktower.foundation.person.PersonRegistry.Person;
import com.simblocktower.foundation.world.WorldCellsPort;
import com.simblocktower.foundation.world.WorldCellsPort.Availability;
import java.util.*;
import java.util.function.Predicate;

/** Ordinary server-owned call selection, no new queue or durable menu state.
 * Source button, membership, commissioned scope and exact route revisions are checked
 * both for presentation and in the eventual Fleet command. Presentation does not reserve a seat. Body evidence remains native. */
public final class LiftCallSelection {
    private final SimulationRoot root;private final CanonicalMobilityScope scope;private final int guidedLimit;
    public record Choice(UUID station,int floor,int height,Leg route){}
    public record Offer(UUID player,UUID service,UUID from,StationCallButton button,long membershipGeneration,List<Choice> choices){
        public Offer{choices=List.copyOf(choices);}
    }
    public LiftCallSelection(SimulationRoot root,CanonicalMobilityScope scope){this.root=Objects.requireNonNull(root);this.scope=Objects.requireNonNull(scope);guidedLimit=PairedPlayerDock.reviewed(scope.service(),scope.layout(),scope.stations().access()).isPresent()?2:1;}
    public boolean member(UUID player){return root.people.externalPlayerIdentity(player)&&root.towers.membership(player).filter(m->m.tower().equals(scope.service().tower())).isPresent();}
    private boolean buttonCurrent(StationCallButton button,WorldCellsPort world){
        var task=root.builds.claimAt(button.cell()).orElse(null);
        if(task==null||!task.tower().equals(scope.service().tower())||!button.target().equals(task.spec().target())||!root.builds.verifiedTaskOwnershipCurrent(task)||root.repairs.damage(button.cell()).isPresent())return false;
        var sample=world.observe(button.cell());return sample.availability()==Availability.ENTITY_TICKING&&button.target().equals(sample.fingerprint())&&world.roomExposureAllowed(List.of(button.cell()));
    }
    private boolean displayReady(UUID player,WorldCellsPort world){
        return scope.current(root,world)&&root.stationAccessCommissioning.currentPlan(scope.service().id(),world).filter(scope.stations()::equals).isPresent()&&member(player);
    }
    private boolean admissionReady(UUID player){
        return root.lifts.reconciled(scope.service().id())&&root.lifts.ticket(player).isEmpty()&&root.lifts.playerDemandCount(scope.service().id())<guidedLimit;
    }
    private Optional<Station> origin(CellKey at){return scope.service().stations().stream().filter(s->StationCallButton.at(scope.service(),scope.layout(),s.node()).cell().equals(at)).findFirst();}
    private List<Choice> choices(UUID from){
        var s=scope.service();var result=new ArrayList<Choice>();var core=root.towers.core(s.tower().value()).orElseThrow();
        List<Edge> edges;try{edges=root.routes.outgoing(from,128);}catch(RoutePlanner.BudgetExceeded ex){return List.of();}var origin=core.placement().origin();int floorStep=core.placement().template().floorStep();
        for(var station:s.stations()){
            if(!root.lifts.playerCallReachable(s.id(),from,station.node()))continue;
            var matching=edges.stream().filter(e->e.enabled()&&e.mode()==Mode.LIFT&&e.to().equals(station.node())).toList();
            if(matching.size()!=1)continue;var edge=matching.getFirst();
            int floor=Math.toIntExact(Math.floorDiv((long)station.height()-origin.y(),floorStep));
            result.add(new Choice(station.node(),floor,station.height(),new Leg(edge.id(),edge.revision())));
        }
        return List.copyOf(result);
    }
    /** Browse only this button's reachable service stops, even while the car is occupied
     * or not yet reconciled. The current station, body and route remain verified. */
    public Optional<Offer> browse(UUID player,CellKey at,WorldCellsPort world,Predicate<UUID> bodyAt){
        var from=origin(at).orElse(null);if(from==null||!displayReady(player,world))return Optional.empty();
        var button=StationCallButton.at(scope.service(),scope.layout(),from.node());
        if(!buttonCurrent(button,world)||!bodyAt.test(from.node()))return Optional.empty();
        var options=choices(from.node());if(options.isEmpty())return Optional.empty();
        return Optional.of(new Offer(player,scope.service().id(),from.node(),button,root.towers.membership(player).orElseThrow().generation(),options));
    }
    /** Admission view, distinct from browsing. Existing guided-player custody and
     * fresh car reconciliation remain necessary before creating another ticket. */
    public Optional<Offer> offer(UUID player,CellKey at,WorldCellsPort world,Predicate<UUID> bodyAt){
        return admissionReady(player)?browse(player,at,world,bodyAt):Optional.empty();
    }
    /** Recheck a specific offered destination; stale route, membership or body fails closed.
     * No client-supplied physical state and no duplicate ticket creation. */
    public Transition<Ticket> planChoose(Offer offered,UUID destination,WorldCellsPort world,Predicate<UUID> bodyAt,LiftFleet.EvidencePort proof){
        var chosen=offered.choices().stream().filter(c->c.station().equals(destination)).findFirst().orElseThrow(()->new IllegalArgumentException("destination not offered"));
        var fresh=offer(offered.player(),offered.button().cell(),world,bodyAt).orElseThrow(()->new IllegalArgumentException("call unavailable"));
        if(!fresh.service().equals(offered.service())||!fresh.from().equals(offered.from())||fresh.membershipGeneration()!=offered.membershipGeneration()||!fresh.choices().contains(chosen))throw new IllegalArgumentException("call selection changed");
        return root.lifts.planPlayerQueue(offered.player(),fresh.service(),fresh.from(),destination,new LiftFleet.AccessPolicy(){
            public boolean allowed(Person person,Service service){return false;}
            public boolean allowedPlayer(UUID player,Service service){return player.equals(fresh.player())&&service.equals(scope.service())&&member(player);}
        },proof);
    }
}
