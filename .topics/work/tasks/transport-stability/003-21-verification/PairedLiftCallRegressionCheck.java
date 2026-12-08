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

/** Reuse the complete paid-construction checkpoint made by the prior focused
 * harness in the same verification run. Synthetic body and world input only. */
public final class PairedLiftCallRegressionCheck {
    private static UUID id(long n){return new UUID(2031,n);}
    private static final TowerId TOWER=new TowerId(id(1));
    private static final UUID PLAYER=id(2),OTHER=id(800),OUTSIDER=id(801),NPC=id(802),SERVICE=id(4);
    private static final String ARGS=SERVICE+" 40 0 Z_POS 65 70 75 2 1 100";
    private static final InitialMobilityPlan PLAN=InitialMobilityPlan.parse(TOWER,ARGS);
    private static final UUID FROM=PLAN.rooms().getFirst().station().id(),MID=PLAN.rooms().get(1).station().id(),TO=PLAN.rooms().getLast().station().id();
    private static final StationCallButton BUTTON=StationCallButton.at(PLAN.shaft().service(),PLAN.shaft().layout(),FROM);
    private static final Predicate<UUID> AT=FROM::equals;
    private static final EvidencePort PHYSICAL=(check,a,s,c,affected,custody)->Proof.PHYSICAL;
    private static final EvidencePort DENIED=(check,a,s,c,affected,custody)->Proof.DENIED;
    private static final EvidencePort OFFSCREEN=(check,a,s,c,affected,custody)->Proof.OFFSCREEN;
    private static final AccessPolicy ACCESS=new AccessPolicy(){public boolean allowed(Person p,Service s){return true;}public boolean allowedPlayer(UUID p,Service s){return true;}};
    private static final BodyPort BODY=new BodyPort(){public boolean uniqueBodyAt(Person p,UUID e,long g,Node n){return true;}public boolean uniqueCurrentBody(Person p,UUID e,long g){return true;}public boolean safeToUnbind(Person p){return true;}public boolean safeToSpawn(Person p,Node a){return true;}};
    private static int checks;
    private static void ok(boolean b,String why){if(!b)throw new AssertionError(why);checks++;System.out.println("PASS "+why);}
    private static void geometry(){
        var old=InitialMobilityPlan.parse(TOWER,ARGS+" legacy");
        ok(old.cells().equals(PLAN.cells())&&old.shaft().service().equals(PLAN.shaft().service()),"legacy declaration preserves prior footprint and service identity");
        for(var axis:Axis.values()){
            var p=InitialMobilityPlan.derive(TOWER,SERVICE,40,0,axis,List.of(65,70,75),2,1,100);var g=InitialShaftGeometry.derive(p.shaft());
            var buttons=p.shaft().service().stations().stream().map(s->StationCallButton.at(p.shaft().service(),p.shaft().layout(),s.node())).toList();
            ok(buttons.stream().map(StationCallButton::cell).distinct().count()==3&&buttons.stream().allMatch(b->b.target().equals(g.exact().get(b.cell()))&&!g.exclusive().contains(b.cell())),"one exact fixed call control per station "+axis);
            ok(buttons.stream().allMatch(b->p.shaftSections().stream().filter(s->s.kind()==com.simblocktower.foundation.construction.BuildPlanRegistry.Kind.TRANSIT).anyMatch(s->s.specs().stream().anyMatch(x->x.cell().equals(b.cell())&&x.target().equals(b.target())))),"call controls included in paid static construction "+axis);
        }
        ok("stone".equals(InitialShaftGeometry.derive(old.shaft()).exact().get(BUTTON.cell())),"legacy geometry is not silently rewritten");
        ok(BUTTON.target().equals("lift-call-south")&&BUTTON.cell().equals(new CellKey("minecraft:overworld",43,66,12)),"positive axis wall panel beside door and anchor");
    }
    private static void world(BusinessEconomySuite.H h){for(var s:PLAN.sections())for(var c:s.specs())h.world.blocks.put(c.cell(),c.target());}
    private static void reconcile(BusinessEconomySuite.H h)throws Exception{
        var a=h.r.lifts.action(PLAN.shaft().car()).orElseThrow();ok(h.run(()->h.r.lifts.planReconcile(a,PHYSICAL)).outcome()==Outcome.PROGRESSED,"synthetic current car proof, not a restored positive grant");
    }
    private static LiftCallSelection.Offer offer(LiftCallSelection selection,BusinessEconomySuite.H h){return selection.offer(PLAYER,BUTTON.cell(),h.world,AT).orElseThrow();}
    private static void denied(BusinessEconomySuite.H h,LiftCallSelection selection,LiftCallSelection.Offer offer,UUID to,Predicate<UUID> at,EvidencePort proof,String why)throws Exception{
        long seq=h.r.sequence();h.reject(()->selection.planChoose(offer,to,h.world,at,proof));ok(h.r.sequence()==seq&&h.r.lifts.ticket(PLAYER).isEmpty(),why);
    }
    private static void negatives(BusinessEconomySuite.H h,LiftCallSelection selection)throws Exception{
        ok(selection.offer(PLAYER,BUTTON.cell(),h.world,AT).isEmpty(),"logical restored scope cannot expose menu before car rejoin");reconcile(h);
        var choices=offer(selection,h);ok(choices.choices().stream().map(LiftCallSelection.Choice::station).toList().equals(List.of(MID,TO)),"only other commissioned available floors offered in order");
        ok(choices.choices().stream().map(LiftCallSelection.Choice::floor).toList().equals(List.of(1,2)),"floor labels derived from actual tower geometry");
        ok(selection.offer(OUTSIDER,BUTTON.cell(),h.world,AT).isEmpty(),"outsider denied scoped member admission");
        ok(selection.offer(PLAYER,BUTTON.cell(),h.world,x->false).isEmpty(),"body must be at actual anchor");
        ok(selection.offer(PLAYER,new CellKey(BUTTON.cell().dimension(),BUTTON.cell().x()+1,BUTTON.cell().y(),BUTTON.cell().z()),h.world,AT).isEmpty(),"lookalike unregistered button not recognized");
        denied(h,selection,choices,FROM,AT,PHYSICAL,"forged same-floor destination rejected");
        denied(h,selection,choices,UUID.randomUUID(),AT,PHYSICAL,"forged unoffered destination rejected");
        denied(h,selection,choices,TO,x->false,PHYSICAL,"walked-away actor refused at command planning");
        denied(h,selection,choices,TO,AT,DENIED,"menu never substitutes for native Fleet queue proof");
        denied(h,selection,choices,TO,AT,OFFSCREEN,"player admission cannot use offscreen proof");
        h.world.unloaded.add(BUTTON.cell());denied(h,selection,choices,TO,AT,PHYSICAL,"button unload after display refuses selection");h.world.unloaded.clear();
        h.world.blocks.put(BUTTON.cell(),"stone");denied(h,selection,choices,TO,AT,PHYSICAL,"destroyed/replaced button refuses selection");h.world.blocks.put(BUTTON.cell(),BUTTON.target());
        var foot=PLAN.rooms().getLast().station().anchor();h.world.blocks.put(foot,"stone");denied(h,selection,choices,TO,AT,PHYSICAL,"changed destination room fails closed");h.world.blocks.put(foot,"air");
        var edge=choices.choices().getLast().route();var old=h.r.routes.current(edge).orElseThrow();h.run(()->h.r.routes.planChange(old.id(),old.revision(),old.duration(),false));
        ok(offer(selection,h).choices().stream().map(LiftCallSelection.Choice::station).toList().equals(List.of(MID)),"disabled route excluded from displayed choices");
        denied(h,selection,choices,TO,AT,PHYSICAL,"disabled route invalidates old offered selection");var off=h.r.routes.edge(old.id()).orElseThrow();h.run(()->h.r.routes.planChange(off.id(),off.revision(),old.duration(),true));
        denied(h,selection,choices,TO,AT,PHYSICAL,"re-enabled route revision cannot resurrect old menu");
        var fresh=offer(selection,h);h.run(()->h.r.lifts.planHealth(SERVICE,TO,0,LiftHealth.Condition.DOCK_UNSAFE,"fixture fault",(a,b,c)->true));reconcile(h);
        ok(offer(selection,h).choices().stream().map(LiftCallSelection.Choice::station).toList().equals(List.of(MID)),"unsafe destination omitted from menu");denied(h,selection,fresh,TO,AT,PHYSICAL,"destination fault refuses offered selection");
        var health=h.r.lifts.health(SERVICE,TO);h.run(()->h.r.lifts.planHealth(SERVICE,TO,health.revision(),LiftHealth.Condition.READY,"fixture inspected",(a,b,c)->true));reconcile(h);
        var actor=new Actor(OTHER,false);var generation=h.run(()->h.r.towers.planApply(actor,TOWER));h.run(()->h.r.towers.planAccept(new Actor(PLAYER,false),OTHER,TOWER,generation));
        var other=selection.offer(OTHER,BUTTON.cell(),h.world,AT).orElseThrow();h.run(()->h.r.towers.planExpel(new Actor(PLAYER,false),OTHER,other.membershipGeneration()));
        long seq=h.r.sequence();h.reject(()->selection.planChoose(other,TO,h.world,AT,PHYSICAL));ok(h.r.sequence()==seq&&h.r.lifts.ticket(OTHER).isEmpty(),"revoked member menu refused");
        var next=h.run(()->h.r.towers.planApply(actor,TOWER));h.run(()->h.r.towers.planAccept(new Actor(PLAYER,false),OTHER,TOWER,next));seq=h.r.sequence();h.reject(()->selection.planChoose(other,TO,h.world,AT,PHYSICAL));ok(h.r.sequence()==seq&&h.r.lifts.ticket(OTHER).isEmpty(),"rejoining member gets new generation, old selection remains stale");
    }
    private static Ticket shared(BusinessEconomySuite.H h,LiftCallSelection selection)throws Exception{
        var person=h.run(()->h.r.people.planCreate(NPC,"Fixture rider",Depth.VISITOR,FROM));var reserved=h.run(()->h.r.people.planReserveBody(NPC,person.revision(),id(803),BODY));h.run(()->h.r.people.planConfirmBody(NPC,reserved.body().generation(),reserved.body().entity(),BODY));
        var trip=h.run(()->h.r.trips.planStart(NPC,h.r.people.require(NPC).revision(),TO,Set.of(Mode.LIFT),256));var npc=h.run(()->h.r.lifts.planQueue(NPC,trip.serial(),0,SERVICE,ACCESS,PHYSICAL));
        var menu=offer(selection,h);var other=selection.offer(OTHER,BUTTON.cell(),h.world,AT).orElseThrow();var ticket=h.run(()->selection.planChoose(menu,TO,h.world,AT,PHYSICAL));
        ok(ticket.player()&&ticket.from().equals(FROM)&&ticket.to().equals(TO)&&h.r.people.person(PLAYER).isEmpty()&&h.r.trips.trip(PLAYER).isEmpty(),"real Fleet player ticket, no synthetic NPC/trip");
        ok(h.r.lifts.queueHead(SERVICE,FROM,Direction.UP,10).equals(List.of(npc,ticket)),"same FIFO with older NPC ahead");
        long seq=h.r.sequence();h.reject(()->selection.planChoose(menu,TO,h.world,AT,PHYSICAL));ok(h.r.sequence()==seq,"duplicate guided-player choice refused");var second=h.run(()->selection.planChoose(other,TO,h.world,AT,PHYSICAL));ok(second.order()>ticket.order()&&second.state()==TicketState.WAITING&&h.r.lifts.playerDemandCount(SERVICE)==2,"qualified second guided-player choice joins FIFO without reserving cabin capacity");
        ok(h.run(()->h.r.lifts.planDispatch(h.r.lifts.action(PLAN.shaft().car()).orElseThrow(),ACCESS,PHYSICAL)).outcome()==Outcome.PROGRESSED,"same dispatch path for mixed queue");
        ok(h.r.lifts.car(PLAN.shaft().car()).orElseThrow().phase()==Phase.OPENING,"actual Fleet opening transition, not physical door proof");return ticket;
    }
    public static void main(String[] args)throws Exception{
        geometry();var input=Path.of(args[0]);var dir=Path.of(args[1]);Files.createDirectories(dir);var journal=dir.resolve("journal");Files.copy(input,journal);Ticket ticket;
        try(var h=new BusinessEconomySuite.H(new FileJournal(journal))){world(h);var scope=CanonicalMobilityScope.select(h.r,h.world).orElseThrow();var selection=new LiftCallSelection(h.r,scope);negatives(h,selection);ticket=shared(h,selection);}
        var checkpoint=dir.resolve("checkpoint");try(var r=new SimulationRoot(new FileJournal(journal))){ok(r.lifts.ticket(PLAYER).orElseThrow().equals(ticket)&&!r.lifts.reconciled(SERVICE),"journal replay preserves original player demand, not menu or physical authority");r.exportCheckpoint(checkpoint);}
        try(var r=new SimulationRoot(new FileJournal(checkpoint))){ok(r.lifts.ticket(PLAYER).orElseThrow().equals(ticket)&&r.lifts.queueHead(SERVICE,FROM,Direction.UP,10).size()==3&&!r.lifts.reconciled(SERVICE),"checkpoint keeps shared FIFO and rejects invented reconciliation");}
        System.out.println("PAIRED_LIFT_CALL_REGRESSION_CHECKS="+checks);
    }
}
