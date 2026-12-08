package com.simblocktower.foundation;

import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.lift.*;
import com.simblocktower.foundation.lift.LiftFleet.*;
import com.simblocktower.foundation.lift.LiftTypes.*;
import com.simblocktower.foundation.lift.ShaftSpaceIndex.*;
import com.simblocktower.foundation.navigation.RouteNetwork.*;
import com.simblocktower.foundation.person.PersonRegistry.*;
import com.simblocktower.foundation.tower.TowerRegistry.Actor;
import java.nio.file.*;
import java.util.*;
import java.util.function.Predicate;

/** Actual Foundation and journal owner commands, synthetic physical/body proof.
 * This test never claims native collision, menu delivery or shared physical ride. */
public final class PairedOccupiedCallRegressionCheck {
    private static UUID id(long n){return new UUID(2031,n);}
    private static final TowerId TOWER=new TowerId(id(1));
    private static final UUID PLAYER=id(2),SERVICE=id(4),OTHER=id(9600),NPC1=id(9601),NPC2=id(9602);
    private static final InitialMobilityPlan PLAN=InitialMobilityPlan.parse(TOWER,SERVICE+" 40 0 Z_POS 65 70 75 2 1 100");
    private static final UUID FROM=PLAN.rooms().getFirst().station().id(),MID=PLAN.rooms().get(1).station().id(),TO=PLAN.rooms().getLast().station().id(),CAR=PLAN.shaft().car();
    private static final StationCallButton BUTTON=StationCallButton.at(PLAN.shaft().service(),PLAN.shaft().layout(),FROM);
    private static final Predicate<UUID> AT=FROM::equals;
    private static final EvidencePort PHYSICAL=(check,a,s,c,affected,custody)->Proof.PHYSICAL;
    private static final AccessPolicy ACCESS=new AccessPolicy(){public boolean allowed(Person p,Service s){return true;}public boolean allowedPlayer(UUID p,Service s){return true;}};
    private static final BodyPort BODY=new BodyPort(){public boolean uniqueBodyAt(Person p,UUID e,long g,Node n){return true;}public boolean uniqueCurrentBody(Person p,UUID e,long g){return true;}public boolean safeToUnbind(Person p){return true;}public boolean safeToSpawn(Person p,Node a){return true;}};
    private static int checks;
    private static void ok(boolean b,String why){if(!b)throw new AssertionError(why);checks++;System.out.println("PASS "+why);}
    private static List<UUID> floors(LiftCallSelection.Offer o){return o.choices().stream().map(LiftCallSelection.Choice::station).toList();}
    private static void geometry(){
        for(var axis:Axis.values()){
            var p=InitialMobilityPlan.derive(TOWER,SERVICE,40,0,axis,List.of(65,70,75),2,1,100);var r=p.rooms().getFirst();var a=r.station().anchor();var button=StationCallButton.at(p.shaft().service(),p.shaft().layout(),r.station().id());
            var b=new StationCallButton.Standing(a.x()+.2,a.y(),a.z()+.2,a.x()+.8,a.y()+1.8,a.z()+.8);
            ok(button.standingScope(b,r.walk()).equals(Set.of(a)),"actual centered footprint in reviewed walk "+axis);
        }
        var r=PLAN.rooms().getFirst();var walk=r.walk();var b=new StationCallButton.Standing(42.630066,65,13.064241,43.230066,66.8,13.664241);
        var expected=Set.of(new CellKey("minecraft:overworld",42,65,13),new CellKey("minecraft:overworld",43,65,13));
        ok(BUTTON.standingScope(b,walk).equals(expected),"observed displaced pose spans two reviewed floor tiles, not one exact anchor");
        var missing=new HashSet<>(walk);missing.remove(expected.iterator().next());ok(BUTTON.standingScope(b,missing).isEmpty(),"both tiles must be in approved walk");
        ok(BUTTON.standingScope(new StationCallButton.Standing(43.2,70,13.2,43.8,71.8,13.8),walk).isEmpty(),"different floor rejected");
        ok(BUTTON.standingScope(new StationCallButton.Standing(43.2,65.01,13.2,43.8,66.8,13.8),walk).isEmpty(),"unsupported feet plane rejected");
        ok(BUTTON.standingScope(new StationCallButton.Standing(43.2,65,18.2,43.8,66.8,18.8),walk).isEmpty(),"far end of same room not in nearby call area");
        ok(BUTTON.standingScope(new StationCallButton.Standing(Double.NaN,65,13.2,43.8,66.8,13.8),walk).isEmpty(),"invalid bounds rejected");
        ok(BUTTON.standingScope(new StationCallButton.Standing(42.1,65,13.2,43.8,66.8,13.8),walk).isEmpty(),"oversized body rejected");
        ok(BUTTON.standingScope(new StationCallButton.Standing(43.2,65,12.8,43.8,66.8,13.4),walk).isEmpty(),"outside registered walk footprint rejected");
    }
    private static LiftCallSelection.Offer browse(BusinessEconomySuite.H h,LiftCallSelection selection){return selection.browse(PLAYER,BUTTON.cell(),h.world,AT).orElseThrow();}
    private static void deferred(BusinessEconomySuite.H h,LiftCallSelection selection)throws Exception{
        long before=h.r.sequence();
        var durable=h.lane.submit(()->h.r.towers.planApply(new Actor(OTHER,false),TOWER)).orElseThrow();h.lane.pump();
        ok(durable.state()==AsyncCommandLane.State.PERSISTING&&h.lane.metrics().inFlight(),"actual journal append in flight");
        boolean denied=false;try{browse(h,selection);}catch(IllegalStateException ex){denied=true;}ok(denied,"direct uncommitted root read remains forbidden");
        var request=h.lane.submit(()->Transition.done(selection.browse(PLAYER,BUTTON.cell(),h.world,AT))).orElseThrow();
        ok(request.state()==AsyncCommandLane.State.QUEUED,"presentation can wait on existing FIFO without accessing pending projection");h.waitFor(request);
        ok(durable.state()==AsyncCommandLane.State.SUCCEEDED&&request.state()==AsyncCommandLane.State.SUCCEEDED&&floors(request.value().orElseThrow()).equals(List.of(MID,TO)),"after ACK actual read-only request returns only reachable service stops");
        ok(h.r.sequence()==before+1&&h.r.lifts.ticket(PLAYER).isEmpty(),"menu creates no journal event or ticket");
        h.run(()->h.r.towers.planAccept(new Actor(PLAYER,false),OTHER,TOWER,durable.value()));
    }
    private static void rider(BusinessEconomySuite.H h,UUID person,long body)throws Exception{
        var p=h.run(()->h.r.people.planCreate(person,"Fixture",Depth.VISITOR,FROM));var reserved=h.run(()->h.r.people.planReserveBody(person,p.revision(),id(body),BODY));h.run(()->h.r.people.planConfirmBody(person,reserved.body().generation(),reserved.body().entity(),BODY));
        var trip=h.run(()->h.r.trips.planStart(person,h.r.people.require(person).revision(),TO,Set.of(Mode.LIFT),256));h.run(()->h.r.lifts.planQueue(person,trip.serial(),0,SERVICE,ACCESS,PHYSICAL));
    }
    private static Action action(BusinessEconomySuite.H h){return h.r.lifts.action(CAR).orElseThrow();}
    private static void fullCar(BusinessEconomySuite.H h)throws Exception{
        h.run(()->h.r.lifts.planReconcile(action(h),PHYSICAL));rider(h,NPC1,9611);rider(h,NPC2,9612);
        h.run(()->h.r.lifts.planDispatch(action(h),ACCESS,PHYSICAL));h.run(()->h.r.lifts.planOpened(action(h),PHYSICAL));h.run(()->h.r.lifts.planExit(action(h),PHYSICAL));
        ok(h.run(()->h.r.lifts.planOffer(action(h),ACCESS,PHYSICAL)).size()==2,"both existing FIFO NPCs offered all capacity");
        h.run(()->h.r.lifts.planBoard(action(h),List.of(NPC1,NPC2),ACCESS,PHYSICAL));h.run(()->h.r.lifts.planClose(action(h)));h.run(()->h.r.lifts.planClosed(action(h),PHYSICAL));h.run(()->h.r.lifts.planDispatch(action(h),ACCESS,PHYSICAL));
        ok(h.r.lifts.car(CAR).orElseThrow().phase()==Phase.MOVING&&h.r.lifts.manifest(CAR).size()==2&&h.r.lifts.manifest(CAR).stream().allMatch(t->t.state()==TicketState.RIDING),"fully occupied moving car (synthetic physical proof)");
    }
    private static void run(BusinessEconomySuite.H h)throws Exception{
        for(var s:PLAN.sections())for(var c:s.specs())h.world.blocks.put(c.cell(),c.target());
        var selection=new LiftCallSelection(h.r,CanonicalMobilityScope.select(h.r,h.world).orElseThrow());
        var restored=browse(h,selection);ok(floors(restored).equals(List.of(MID,TO))&&!h.r.lifts.reconciled(SERVICE),"display reachable floors before live car reconcile without claiming admission");
        ok(selection.offer(PLAYER,BUTTON.cell(),h.world,AT).isEmpty(),"admission still requires fresh reconciliation");h.reject(()->selection.planChoose(restored,TO,h.world,AT,PHYSICAL));
        // The tower has another actual registered floor and a logical LIFT-mode
        // connection to it, but this particular service has no stop there.
        var unrelated=new Node(id(9700),TOWER,new CellKey("minecraft:overworld",50,80,1),NodeKind.INTERIOR);
        ok(h.run(()->h.r.floors.planRegister(TOWER,3))&&h.r.floors.range(TOWER).highest()==3,"tower owns additional registered floor beyond this service");
        h.run(()->h.r.routes.planNode(unrelated));h.run(()->h.r.routes.planEdge(new Edge(id(9701),FROM,unrelated.id(),Mode.LIFT,10,1,true)));
        var exact=browse(h,selection);ok(floors(exact).equals(List.of(MID,TO))&&exact.choices().stream().map(LiftCallSelection.Choice::floor).toList().equals(List.of(1,2)),"even a registered extra floor with LIFT topology is not offered without a stop of THIS service");
        deferred(h,selection);fullCar(h);
        var menu=browse(h,selection);ok(floors(menu).equals(List.of(MID,TO)),"full moving car still lists exact served destination floors");
        ok(selection.browse(PLAYER,BUTTON.cell(),h.world,s->false).isEmpty(),"outside actual call area still denied");
        var ticket=h.run(()->selection.planChoose(menu,TO,h.world,AT,PHYSICAL));
        ok(ticket.state()==TicketState.WAITING&&ticket.car()==null&&ticket.player(),"new player enters shared waiting queue despite no free cabin seat");
        ok(h.r.lifts.manifest(CAR).size()==2&&h.r.lifts.queueHead(SERVICE,FROM,Direction.UP,10).equals(List.of(ticket)),"no overbooking or displacement of current riders");
        ok(floors(browse(h,selection)).equals(List.of(MID,TO)),"existing demand does not hide destinations");
        var other=selection.browse(OTHER,BUTTON.cell(),h.world,AT).orElseThrow();ok(floors(other).equals(List.of(MID,TO)),"second member can view service stops while car full");
        long seq=h.r.sequence();h.reject(()->selection.planChoose(menu,TO,h.world,AT,PHYSICAL));ok(h.r.sequence()==seq,"browsing never bypasses duplicate custody gate");var second=h.run(()->selection.planChoose(other,TO,h.world,AT,PHYSICAL));ok(second.order()>ticket.order()&&h.r.lifts.queueHead(SERVICE,FROM,Direction.UP,10).equals(List.of(ticket,second))&&h.r.lifts.manifest(CAR).size()==2,"second player queues behind first without displacing full NPC manifest");
        var disabled=menu.choices().getFirst().route();var edge=h.r.routes.current(disabled).orElseThrow();h.run(()->h.r.routes.planChange(edge.id(),edge.revision(),edge.duration(),false));
        ok(floors(browse(h,selection)).equals(List.of(TO)),"disabled route excluded even while car is occupied");
        h.world.blocks.put(BUTTON.cell(),"stone");ok(selection.browse(PLAYER,BUTTON.cell(),h.world,AT).isEmpty(),"destroyed button not silently accepted");
    }
    public static void main(String[] args)throws Exception{
        geometry();var input=Path.of(args[0]);var dir=Path.of(args[1]);Files.createDirectories(dir);var journal=dir.resolve("journal");Files.copy(input,journal);
        try(var h=new BusinessEconomySuite.H(new FileJournal(journal))){run(h);}
        try(var r=new SimulationRoot(new FileJournal(journal))){ok(r.lifts.manifest(CAR).size()==2&&r.lifts.ticket(PLAYER).orElseThrow().state()==TicketState.WAITING&&r.lifts.ticket(OTHER).orElseThrow().state()==TicketState.WAITING&&!r.lifts.reconciled(SERVICE),"replay preserves shared capacity and waiting demand, never physical authorization");}
        System.out.println("PAIRED_OCCUPIED_CALL_REGRESSION_CHECKS="+checks);
    }
}
