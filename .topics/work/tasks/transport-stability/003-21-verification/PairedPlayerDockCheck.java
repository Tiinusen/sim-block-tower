package com.simblocktower.foundation;

import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.lift.*;
import com.simblocktower.foundation.lift.LiftFleet.*;
import com.simblocktower.foundation.lift.LiftTypes.*;
import com.simblocktower.foundation.lift.ShaftSpaceIndex.*;
import com.simblocktower.foundation.navigation.RouteNetwork.Leg;
import com.simblocktower.foundation.person.PersonRegistry.Person;
import com.simblocktower.foundation.tower.TowerRegistry.Actor;
import java.nio.file.*;
import java.util.*;

/** Geometry and actual Fleet/menu command tests. Bodies and cell readback in
 * this harness are synthetic; no simultaneous native client claim. */
public final class PairedPlayerDockCheck {
    private static UUID id(long n){return new UUID(2031,n);}
    private static final TowerId TOWER=new TowerId(id(1));
    private static final UUID PLAYER=id(2),SERVICE=id(4),SECOND=id(9801),THIRD=id(9802);
    private static final InitialMobilityPlan PLAN=InitialMobilityPlan.parse(TOWER,SERVICE+" 40 0 Z_POS 65 70 75 2 1 100");
    private static final UUID FROM=PLAN.rooms().getFirst().station().id(),MID=PLAN.rooms().get(1).station().id(),TO=PLAN.rooms().getLast().station().id(),CAR=PLAN.shaft().car();
    private static final EvidencePort PHYSICAL=(check,a,s,c,affected,custody)->Proof.PHYSICAL;
    private static final EvidencePort DENIED=(check,a,s,c,affected,custody)->Proof.DENIED;
    private static final AccessPolicy ACCESS=new AccessPolicy(){public boolean allowed(Person p,Service s){return true;}public boolean allowedPlayer(UUID p,Service s){return true;}};
    private static int checks;
    private static void ok(boolean b,String why){if(!b)throw new AssertionError(why);checks++;System.out.println("PASS "+why);}
    private static StationAccessProfile profile(InitialMobilityPlan p){
        var stops=p.rooms().stream().map(r->new StationAccessProfile.Stop(r.station().id(),r.queue(),r.egress(),r.through(),r.walk(),new Leg(r.entry().id(),1),new Leg(r.onward().id(),1),new StationAccessProfile.RoomBinding(r.section().id(),r.room(),"0".repeat(64),1))).toList();
        return new StationAccessProfile(p.shaft().service().id(),p.shaft().palette(),stops);
    }
    private static StationAccessProfile change(StationAccessProfile p,StationAccessProfile.Stop first){var stops=new ArrayList<>(p.stops());stops.set(0,first);return new StationAccessProfile(p.service(),p.palette(),stops);}
    private static StationAccessProfile.Stop stop(StationAccessProfile.Stop s,List<CellKey> queue,List<CellKey> egress,Set<CellKey> through){return new StationAccessProfile.Stop(s.station(),queue,egress,through,s.walk(),s.entry(),s.onward(),s.room());}
    private static Ticket offered(UUID person,UUID car,UUID service,UUID from,UUID to,long order){return new Ticket(person,order,0,service,from,to,order,TicketState.OFFERED,car,PassengerKind.PLAYER);}
    private static void geometry(){
        for(var axis:Axis.values()){
            var p=InitialMobilityPlan.derive(TOWER,SERVICE,40,0,axis,List.of(65,70,75),2,1,100);var s=p.shaft().service();var l=p.shaft().layout();var access=profile(p);var dock=PairedPlayerDock.reviewed(s,l,access).orElseThrow();
            for(var st:s.stations()){
                var cols=dock.columns(st.node());var a=cols.getFirst();var b=cols.getLast();var scope=new HashSet<>(a.path());scope.retainAll(b.path());
                ok(scope.isEmpty()&&a.path().size()==8&&b.path().size()==8&&a.index()==1&&b.index()==2,"distinct eight-cell full routes "+axis+" y="+st.height());
                ok(CabinGeometry.dockFeet(s,l,st.node(),true).containsAll(List.of(a.seat(),b.seat()))&&access.stops().stream().filter(x->x.station().equals(st.node())).findFirst().orElseThrow().egress().containsAll(List.of(a.landing(),b.landing())),"both rear seats and terminal landings registered "+axis+" y="+st.height());
                ok(dock.at(st.node(),List.of(a.seat(),CabinGeometry.doorApproach(l,a.seat(),true))).orElseThrow().equals(a)&&dock.at(st.node(),List.of(a.seat(),b.seat())).isEmpty()&&dock.at(st.node(),List.of()).isEmpty(),"full footprint must remain in one column "+axis+" y="+st.height());
            }
            var cols=dock.columns(FROM);var a=cols.getFirst();var b=cols.getLast();var st=access.stops().getFirst();
            var egress=new ArrayList<>(st.egress());egress.remove(b.landing());ok(PairedPlayerDock.reviewed(s,l,change(access,stop(st,st.queue(),egress,st.through()))).isEmpty(),"missing distinct landing denies paired mode "+axis);
            var through=new HashSet<>(st.through());through.remove(CabinGeometry.doorApproach(l,b.seat(),false));ok(PairedPlayerDock.reviewed(s,l,change(access,stop(st,st.queue(),st.egress(),through))).isEmpty(),"missing through tile denies paired mode "+axis);
            ok(PairedPlayerDock.reviewed(s,l,change(access,stop(st,List.of(st.queue().getFirst()),st.egress(),st.through()))).isEmpty(),"single queue tile denies paired mode "+axis);
            var car=new Car(CAR,SERVICE,FROM,null,Direction.UP,Phase.BOARD,10,100);var x=offered(PLAYER,CAR,SERVICE,FROM,MID,1);var y=offered(SECOND,CAR,SERVICE,FROM,TO,2);
            var assigned=dock.assign(car,List.of(y,x),Map.of(),(t,col)->true).orElseThrow();ok(assigned.get(PLAYER).equals(a)&&assigned.get(SECOND).equals(b),"original FIFO rear seats distinct even with reversed input "+axis);
            var kept=dock.assign(car,List.of(x.withState(TicketState.RIDING),y),Map.of(PLAYER,b),(t,col)->true).orElseThrow();ok(kept.get(PLAYER).equals(b)&&kept.get(SECOND).equals(a),"observed retained seat in second column cannot be reassigned "+axis);
            ok(dock.assign(car,List.of(x.withState(TicketState.RIDING),y),Map.of(),(t,col)->true).isEmpty(),"unobserved retained rider cannot be assigned a new seat "+axis);
            var entering=dock.assign(car,List.of(x,y),Map.of(PLAYER,b),(t,col)->true).orElseThrow();ok(entering.get(PLAYER).equals(b)&&entering.get(SECOND).equals(a),"partially entering offered body retains its observed column "+axis);
            ok(dock.assign(car,List.of(x,offered(SECOND,CAR,SERVICE,MID,TO,2)),Map.of(SECOND,b),(t,col)->true).isEmpty(),"wrong-origin observed offer still rejected "+axis);
            var alight=new Car(CAR,SERVICE,FROM,null,Direction.UP,Phase.ALIGHT,11,100);ok(!PairedPlayerDock.pair(alight,List.of(x,y))&&dock.assign(alight,List.of(x,y),Map.of(),(t,col)->true).isEmpty(),"ALIGHT cannot assign or recover new offers "+axis);
            ok(dock.assign(car,List.of(x,y),Map.of(PLAYER,a,SECOND,a),(t,col)->true).isEmpty(),"same-column occupation denied "+axis);
            ok(dock.assign(car,List.of(x,y),Map.of(THIRD,a),(t,col)->true).isEmpty(),"foreign observed identity denied "+axis);
            ok(dock.assign(car,List.of(x.withState(TicketState.RIDING),y),Map.of(PLAYER,a),(t,col)->false).isEmpty(),"obstructed second column denies pair instead of sharing occupied lane "+axis);
            ok(dock.assign(car,List.of(x,x),Map.of(),(t,col)->true).isEmpty(),"duplicate original ticket denied "+axis);
            ok(dock.assign(car,List.of(x,offered(SECOND,CAR,SERVICE,MID,TO,2)),Map.of(),(t,col)->true).isEmpty(),"wrong offer origin denied "+axis);
        }
        var access=profile(PLAN);var s=PLAN.shaft().service();var l=PLAN.shaft().layout();
        for(int n:List.of(1,3,4,21)){var other=new Service(SERVICE,TOWER,Profile.STANDARD,n,1,100,s.stations());ok(PairedPlayerDock.reviewed(other,l,access).isEmpty(),"unsupported capacity keeps original one-player policy "+n);}
        var unbound=new StationAccessProfile(SERVICE,access.palette(),access.stops().stream().map(x->new StationAccessProfile.Stop(x.station(),x.queue(),x.egress(),x.through(),x.walk(),x.entry(),x.onward())).toList());
        ok(PairedPlayerDock.reviewed(s,l,unbound).isEmpty(),"legacy unbound geometry never enables pair");
        ok(PairedPlayerDock.reviewed(s,l,new StationAccessProfile(THIRD,access.palette(),access.stops())).isEmpty(),"wrong service profile denied");
        var reversed=new StationAccessProfile(SERVICE,access.palette(),access.stops().reversed());ok(PairedPlayerDock.reviewed(s,l,reversed).isEmpty(),"stop identity/order mismatch denied");
        var dock=PairedPlayerDock.reviewed(s,l,access).orElseThrow();ok(dock.at(TO,List.of(new CellKey(l.dimension(),40,75,15),new CellKey(l.dimension(),40,75,16))).isEmpty(),"actual old exterior exit footprint is not falsely assigned a paired column");
    }
    private static Action action(BusinessEconomySuite.H h){return h.r.lifts.action(CAR).orElseThrow();}
    private static void member(BusinessEconomySuite.H h,UUID player)throws Exception{var g=h.run(()->h.r.towers.planApply(new Actor(player,false),TOWER));h.run(()->h.r.towers.planAccept(new Actor(PLAYER,false),player,TOWER,g));}
    private static void world(BusinessEconomySuite.H h){for(var s:PLAN.sections())for(var c:s.specs())h.world.blocks.put(c.cell(),c.target());}
    private static LiftCallSelection.Offer browse(BusinessEconomySuite.H h,LiftCallSelection selection,UUID player,UUID from){var button=StationCallButton.at(PLAN.shaft().service(),PLAN.shaft().layout(),from);return selection.browse(player,button.cell(),h.world,from::equals).orElseThrow();}
    private static Ticket choose(BusinessEconomySuite.H h,LiftCallSelection selection,UUID player,UUID from,UUID to)throws Exception{var menu=browse(h,selection,player,from);return h.run(()->selection.planChoose(menu,to,h.world,from::equals,PHYSICAL));}
    private static void arrival(BusinessEconomySuite.H h,UUID stop)throws Exception{var car=h.r.lifts.car(CAR).orElseThrow();ok(car.phase()==Phase.MOVING&&car.target().equals(stop),"actual logical dispatch selects ordered destination "+stop);h.advance(car.due());h.run(()->h.r.lifts.planArrive(action(h),PHYSICAL));h.run(()->h.r.lifts.planOpened(action(h),PHYSICAL));}
    private static void run(Path input,Path dir,boolean together)throws Exception{
        var journal=dir.resolve("pair-"+together);Files.copy(input,journal);Ticket first,second;
        try(var h=new BusinessEconomySuite.H(new FileJournal(journal))){
            world(h);var r=h.r;var scope=CanonicalMobilityScope.select(r,h.world).orElseThrow();ok(PairedPlayerDock.reviewed(scope.service(),scope.layout(),scope.stations().access()).isPresent(),"actual complete paid-owner profile qualifies exact paired geometry");
            var selection=new LiftCallSelection(r,scope);member(h,SECOND);member(h,THIRD);h.run(()->r.lifts.planReconcile(action(h),PHYSICAL));
            var fromMenu=browse(h,selection,PLAYER,FROM);var secondMenu=browse(h,selection,SECOND,FROM);
            first=h.run(()->selection.planChoose(fromMenu,together?TO:MID,h.world,FROM::equals,PHYSICAL));
            long seq=r.sequence();h.reject(()->selection.planChoose(secondMenu,TO,h.world,FROM::equals,DENIED));ok(r.sequence()==seq&&r.lifts.ticket(SECOND).isEmpty(),"second player still requires independent fresh admission proof");
            second=h.run(()->selection.planChoose(secondMenu,TO,h.world,FROM::equals,PHYSICAL));
            ok(first.order()<second.order()&&first.player()&&second.player()&&r.lifts.queueHead(SERVICE,FROM,Direction.UP,10).equals(List.of(first,second))&&r.lifts.playerDemandCount(SERVICE)==2,"two distinct real identities and FIFO tickets, no created NPC or trip");
            var third=browse(h,selection,THIRD,FROM);seq=r.sequence();h.reject(()->selection.planChoose(third,TO,h.world,FROM::equals,PHYSICAL));h.reject(()->selection.planChoose(fromMenu,MID,h.world,FROM::equals,PHYSICAL));ok(r.sequence()==seq&&r.lifts.ticket(THIRD).isEmpty()&&third.choices().size()==2,"third member can browse but cannot overrun bounded admission, duplicate denied");
            h.run(()->r.lifts.planDispatch(action(h),ACCESS,PHYSICAL));h.run(()->r.lifts.planOpened(action(h),PHYSICAL));h.run(()->r.lifts.planExit(action(h),PHYSICAL));
            ok(h.run(()->r.lifts.planOffer(action(h),ACCESS,PHYSICAL)).equals(List.of(first.offerTo(CAR),second.offerTo(CAR))),"two FIFO offers occupy actual rated capacity, no duplicate ticket");
            h.run(()->r.lifts.planBoard(action(h),List.of(PLAYER),ACCESS,PHYSICAL));ok(h.run(()->Transition.done(r.lifts.planCloseIfSettled(action(h)).isEmpty())),"first boarding cannot close around unresolved second offer");
            ok(h.run(()->r.lifts.planBoard(action(h),List.of(SECOND),ACCESS,DENIED)).outcome()==Outcome.BLOCKED,"second independent board proof required");
            h.run(()->r.lifts.planBoard(action(h),List.of(SECOND),ACCESS,PHYSICAL));ok(r.lifts.manifest(CAR).size()==2&&r.lifts.manifest(CAR).stream().allMatch(t->t.state()==TicketState.RIDING),"both exact tickets in same logical manifest under synthetic physical proof");
            h.run(()->r.lifts.planCloseIfSettled(action(h)).orElseThrow());h.run(()->r.lifts.planClosed(action(h),PHYSICAL));h.run(()->r.lifts.planDispatch(action(h),ACCESS,PHYSICAL));arrival(h,together?TO:MID);
            var selective=(EvidencePort)(check,a,s,c,affected,custody)->check==Check.EXIT&&affected.size()==1&&affected.getFirst().person().equals(PLAYER)?Proof.PHYSICAL:Proof.DENIED;
            ok(h.run(()->r.lifts.planExit(action(h),selective)).reason().equals(together?"ALIGHT_PARTIAL":"ALIGHT_COMPLETE"),"only separately proven first exit accepted");
            ok(r.lifts.ticket(PLAYER).isEmpty()&&r.lifts.ticket(SECOND).orElseThrow().equals(second.offerTo(CAR).withState(TicketState.RIDING))&&r.lifts.playerDemandCount(SERVICE)==1,"first exit cannot retire second original custody");
            var next=choose(h,selection,THIRD,FROM,TO);ok(next.state()==TicketState.WAITING&&r.lifts.playerDemandCount(SERVICE)==2&&r.lifts.manifest(CAR).size()==1,"freed demand slot accepts waiting caller without displacing retained rider");
            if(!together){h.run(()->r.lifts.planCloseIfSettled(action(h)).orElseThrow());h.run(()->r.lifts.planClosed(action(h),PHYSICAL));h.run(()->r.lifts.planDispatch(action(h),ACCESS,PHYSICAL));arrival(h,TO);}
            ok(r.lifts.car(CAR).orElseThrow().phase()==Phase.ALIGHT&&r.lifts.ticket(SECOND).orElseThrow().order()==second.order(),"original second passenger still custodial at destination before close");
        }
        try(var h=new BusinessEconomySuite.H(new FileJournal(journal))){var r=h.r;ok(!r.lifts.reconciledCar(CAR)&&r.lifts.manifest(CAR).equals(List.of(second.offerTo(CAR).withState(TicketState.RIDING)))&&r.lifts.ticket(THIRD).orElseThrow().state()==TicketState.WAITING,"independent remaining rider and queued demand replay unarmed");
            var a=action(h);ok(h.run(()->r.lifts.planExit(a,PHYSICAL)).outcome()==Outcome.STALE,"replay cannot infer second exit");
            h.run(()->r.lifts.planReconcile(a,PHYSICAL));ok(h.run(()->r.lifts.planExit(a,PHYSICAL)).reason().equals("ALIGHT_COMPLETE")&&r.lifts.ticket(SECOND).isEmpty()&&r.lifts.ticket(THIRD).isPresent(),"separate post-rejoin synthetic proof terminates only second ticket");
        }
    }
    public static void main(String[] args)throws Exception{geometry();var dir=Path.of(args[1]);Files.createDirectories(dir);run(Path.of(args[0]),dir,true);run(Path.of(args[0]),dir,false);System.out.println("PAIRED_PLAYER_DOCK_CHECKS="+checks+"; NATIVE_TWO_CLIENTS_NOT_RUN");}
}
