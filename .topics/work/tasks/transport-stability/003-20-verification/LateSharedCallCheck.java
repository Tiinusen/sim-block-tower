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
public final class LateSharedCallCheck {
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
    private static void rider(BusinessEconomySuite.H h,UUID person,long body)throws Exception{
        var p=h.run(()->h.r.people.planCreate(person,"Fixture",Depth.VISITOR,FROM));var reserved=h.run(()->h.r.people.planReserveBody(person,p.revision(),id(body),BODY));h.run(()->h.r.people.planConfirmBody(person,reserved.body().generation(),reserved.body().entity(),BODY));
        var trip=h.run(()->h.r.trips.planStart(person,h.r.people.require(person).revision(),TO,Set.of(Mode.LIFT),256));h.run(()->h.r.lifts.planQueue(person,trip.serial(),0,SERVICE,ACCESS,PHYSICAL));
    }
    private static Action action(BusinessEconomySuite.H h){return h.r.lifts.action(CAR).orElseThrow();}
    private static void run(BusinessEconomySuite.H h,boolean npcAlreadyRiding)throws Exception{
        for(var s:PLAN.sections())for(var c:s.specs())h.world.blocks.put(c.cell(),c.target());
        var selection=new LiftCallSelection(h.r,CanonicalMobilityScope.select(h.r,h.world).orElseThrow());
        h.run(()->h.r.lifts.planReconcile(action(h),PHYSICAL));rider(h,NPC1,9611);
        h.run(()->h.r.lifts.planDispatch(action(h),ACCESS,PHYSICAL));h.run(()->h.r.lifts.planOpened(action(h),PHYSICAL));h.run(()->h.r.lifts.planExit(action(h),PHYSICAL));
        var first=h.run(()->h.r.lifts.planOffer(action(h),ACCESS,PHYSICAL));
        ok(first.size()==1&&first.getFirst().person().equals(NPC1),"NPC gets first real FIFO offer");
        if(npcAlreadyRiding)h.run(()->h.r.lifts.planBoard(action(h),List.of(NPC1),ACCESS,PHYSICAL));
        var offer=selection.browse(PLAYER,BUTTON.cell(),h.world,AT).orElseThrow();
        ok(floors(offer).equals(List.of(MID,TO)),"actual late menu still lists exact served stops");
        var t=h.run(()->selection.planChoose(offer,TO,h.world,AT,PHYSICAL));
        ok(t.player()&&t.state()==TicketState.WAITING&&t.order()>first.getFirst().order()&&t.to().equals(TO),"actual selected call ACK contains exact destination and later FIFO order");
        ok(h.run(()->Transition.done(h.r.lifts.planCloseIfSettled(action(h)).isEmpty())),"compatible late demand prevents premature close");
        var later=h.run(()->h.r.lifts.planOffer(action(h),ACCESS,PHYSICAL));ok(later.size()==1&&later.getFirst().person().equals(PLAYER),"remaining seat offered to actual late player");
        if(!npcAlreadyRiding)h.run(()->h.r.lifts.planBoard(action(h),List.of(NPC1),ACCESS,PHYSICAL));
        ok(h.run(()->Transition.done(h.r.lifts.planCloseIfSettled(action(h)).isEmpty())),"unresolved player offer prevents close even after NPC boards");
        h.run(()->h.r.lifts.planBoard(action(h),List.of(PLAYER),ACCESS,PHYSICAL));
        ok(h.r.lifts.manifest(CAR).size()==2&&h.r.lifts.manifest(CAR).stream().allMatch(x->x.state()==TicketState.RIDING&&x.to().equals(TO)),"both actual logical riders share exact target without overbooking");
        h.run(()->h.r.lifts.planCloseIfSettled(action(h)).orElseThrow());h.run(()->h.r.lifts.planClosed(action(h),PHYSICAL));h.run(()->h.r.lifts.planDispatch(action(h),ACCESS,PHYSICAL));
        ok(h.r.lifts.car(CAR).orElseThrow().phase()==Phase.MOVING,"normal dispatch moves only after both boarding receipts");
    }
    public static void main(String[] args)throws Exception{
        var dir=Path.of(args[1]);Files.createDirectories(dir);
        for(boolean late:List.of(false,true)){
            var journal=dir.resolve("late-"+late);Files.copy(Path.of(args[0]),journal);
            try(var h=new BusinessEconomySuite.H(new FileJournal(journal))){run(h,late);}
            try(var r=new SimulationRoot(new FileJournal(journal))){ok(r.lifts.manifest(CAR).size()==2&&r.lifts.manifest(CAR).stream().allMatch(t->t.state()==TicketState.RIDING)&&!r.lifts.reconciled(SERVICE),"mixed custody replay is not physical authorization");}
        }
        System.out.println("LATE_SHARED_CALL_CHECKS="+checks);
    }
}
