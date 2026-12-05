package com.simblocktower.foundation;

import com.simblocktower.foundation.business.*;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.navigation.RouteNetwork.Mode;
import com.simblocktower.foundation.person.PersonRegistry.Depth;
import com.simblocktower.foundation.tower.TowerRegistry.Actor;
import java.nio.file.*;
import java.util.*;
import static com.simblocktower.foundation.business.CashTypes.*;

/** Production driver and real journal; physical observations are explicit fixtures. */
public final class OfficeLifecycleSuite {
    private static int checks,groups;
    private static UUID id(long n){return new UUID(905,n);}
    private static Actor member(int t){return new Actor(id(100+t),false);}
    private static UUID manager(int t){return id(30000+t*100+1);}
    private static UUID node(int t,int n){return id(10000+t*100+n);}
    private static final Set<Mode> WALK=Set.of(Mode.WALK);
    private static void ok(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
    private static void pass(String why){groups++;System.out.println("PASS_JVM_OFFICE_LIFECYCLE "+why);}
    static class Faults {
        final Set<UUID> noPresence=new HashSet<>(),noKeys=new HashSet<>();
        final Set<TowerId> noTransfer=new HashSet<>();
        SimulationDriver driver(BusinessEconomySuite.H h){
            return h.r.driver(new SimulationDriver.Ports(s->true,(o,p,d)->RevenueProof.QUALIFIED,(a,n)->false,(p,t)->true),WALK,64,new OfficeCollector.Ports(s->true,(p,n)->!noPresence.contains(p.id()),w->w.kind()!=ProofKind.NO_TRANSFER||!noTransfer.contains(w.lot().tower()),(k,o,a,b)->!noKeys.contains(a)),1);
        }
    }
    static void sweep(BusinessEconomySuite.H h,SimulationDriver d,long target){long end=System.nanoTime()+15_000_000_000L;for(;;){var r=d.pump(target,24000);if(r.state()==SimulationDriver.State.CAUGHT_UP)return;if(r.state()!=SimulationDriver.State.WORKING||System.nanoTime()>end)throw new AssertionError("driver failure: "+r);Thread.yield();}}
    static void rounds(BusinessEconomySuite.H h,SimulationDriver d,int n){for(int i=0;i<n;i++){h.tick(10);sweep(h,d,h.now()+1);}}
    static void admit(BusinessEconomySuite.H h,int t)throws Exception{
        h.registerRoom(t,1);var o=h.office(t,1);var loan=h.run(()->h.r.offices.planCheckout(o.layout().room(),o.revision(),member(t),s->true,(p,n)->true,(k,a,b,c)->true));
        h.run(()->h.r.people.planCreate(manager(t),"Manager",Depth.VISITOR,node(t,0)));
        h.run(()->h.r.offices.planAccept(o.layout().room(),loan.revision(),loan.keyGeneration(),member(t),manager(t),new OfficeBook.Terms(1000,100,1000,"fixture"),s->true,(a,b,c)->true,(k,a,b,c)->true));
    }
    static void activation(Path dir)throws Exception{
        try(var h=new BusinessEconomySuite.H(new FileJournal(dir.resolve("activation")))){
            for(int t=1;t<=2;t++){h.setup(t,4,64);admit(h,t);}
            var f=new Faults();f.noPresence.add(manager(1));var d=f.driver(h);rounds(h,d,10);
            ok(h.office(1,1).phase()==OfficeBook.Phase.MOVING_IN&&h.r.offices.pendingCount()==1,"presence denied, pending retained");
            ok(h.office(2,1).phase()==OfficeBook.Phase.ACTIVE,"independent office active");
            ok(h.r.calendar.series(OfficeBook.rentSeries(h.office(1,1).layout().room())).isEmpty(),"no agenda before activation");
            f.noPresence.clear();rounds(h,d,5);ok(h.r.offices.pendingCount()==0&&h.r.offices.activeCount()==2,"both activate through driver");
            ok(d.officeLeaseMetrics().progressed()>=4,"both trips and activations");
        }pass("two accepted offices, budget one, denied presence, no rent before activation, other tower progresses");
    }
    static void closure(Path dir)throws Exception{
        Path file=dir.resolve("closure"),cp=dir.resolve("checkpoint");var f=new Faults();long first,second;var t1=new TowerId(id(1));var t2=new TowerId(id(2));
        try(var h=new BusinessEconomySuite.H(new FileJournal(file))){
            for(int t=1;t<=2;t++){h.setup(t,4,64);h.lease(t,1,1000,10,1000);}h.advance(10);
            var s=h.source(1,1);first=h.run(()->h.r.cash.planAssignLot(s.key(),s.revision(),(p,n)->true)).serial();second=h.pickup(2,1).serial();
            for(int t=1;t<=2;t++){var o=h.office(t,1);final int a=t;h.run(()->h.r.offices.planDisable(o.layout().room(),o.revision(),member(a)));}
            f.noTransfer.add(t1);f.noKeys.add(manager(2));var d=f.driver(h);
            for(int i=0;i<20&&h.lot(second).phase()!=Phase.PROCESSING;i++)rounds(h,d,1);
            ok(h.lot(first).phase()==Phase.ASSIGNED&&h.lot(second).phase()==Phase.PROCESSING,"unconfirmed assignment cannot block other tower cash");
            ok(h.r.offices.pendingCount()==2,"keys retained while custody active");
        }
        try(var r=new SimulationRoot(new FileJournal(file))){r.exportCheckpoint(cp);}
        try(var h=new BusinessEconomySuite.H(new FileJournal(cp))){
            f.noTransfer.add(t2);var d=f.driver(h);rounds(h,d,12);ok(h.lot(second).phase()==Phase.PROCESSING&&h.balance(2)==0,"restart needs proof to requeue");
            f.noTransfer.remove(t2);rounds(h,d,30);ok(h.balance(2)==1000&&h.r.cash.retired(second),"closed source deposits existing custody once");
            ok(h.office(2,1).phase()==OfficeBook.Phase.RETURN_PENDING,"denied key return holds lease");
            f.noKeys.clear();f.noTransfer.clear();rounds(h,d,20);
            ok(h.r.cash.activeLots()==0&&h.r.cash.retired(first),"untransferred lot released to local");
            ok(h.office(1,1).phase()==OfficeBook.Phase.DISABLED&&h.office(2,1).phase()==OfficeBook.Phase.DISABLED,"keys returned by driver");
            ok(h.balance(1)==0&&h.balance(2)==1000,"no duplicate or unproven deposit");
            var key1=new SourceKey(h.office(1,1).layout().room(),h.office(1,1).keyGeneration());var key2=new SourceKey(h.office(2,1).layout().room(),h.office(2,1).keyGeneration());
            sweep(h,d,2010);ok(h.r.cash.source(key1).orElseThrow().local()==1000&&h.r.cash.source(key1).orElseThrow().earned()==1000&&h.r.cash.source(key2).orElseThrow().earned()==1000,"no new revenue from closed lease; original local retained");
        }pass("closed assigned and carried lots, denied NO_TRANSFER, checkpoint service requeue, exact deposit, key return, no post-closure revenue");
    }
    private static final ReceptionBook.Qualification Q=s->true;
    private static final ReceptionBook.Presence P=(p,n)->true;
    private static final OfficeBook.AcceptanceProof ACCEPT=(o,p,t)->true;
    private static final OfficeBook.KeyActionProof PROOF=(a,w)->true;
    private static final com.simblocktower.foundation.person.PersonRegistry.BodyPort BODY=new com.simblocktower.foundation.person.PersonRegistry.BodyPort(){
        public boolean safeToSpawn(com.simblocktower.foundation.person.PersonRegistry.Person p,com.simblocktower.foundation.navigation.RouteNetwork.Node n){return true;}
        public boolean safeToUnbind(com.simblocktower.foundation.person.PersonRegistry.Person p){return false;}
        public boolean uniqueBodyAt(com.simblocktower.foundation.person.PersonRegistry.Person p,UUID e,long g,com.simblocktower.foundation.navigation.RouteNetwork.Node n){return true;}
        public boolean uniqueCurrentBody(com.simblocktower.foundation.person.PersonRegistry.Person p,UUID e,long g){return true;}
    };
    private static OfficeBook.KeyAction checkout(OfficeBook.Office o,Actor actor,int slot){return new OfficeBook.KeyAction(o.layout().room(),o.revision(),o.keyGeneration()+1,OfficeBook.Transfer.CHECKOUT,actor.player(),actor.player(),null,null,new OfficeBook.KeySlot(actor.player(),0,slot));}
    private static void preparedKeys(Path dir)throws Exception{
        Path file=dir.resolve("prepared-key"),cp=dir.resolve("prepared-key-cp");OfficeBook.KeyAction checkout,second;UUID applicant=manager(1),entity=id(99101);long gen;
        try(var h=new BusinessEconomySuite.H(new FileJournal(file))){
            h.setup(1,4,64);h.setup(2,4,64);h.registerRoom(1,1);h.registerRoom(1,2);h.registerRoom(2,1);h.r.offices.enablePreparedKeyActions();var o=h.office(1,1);checkout=checkout(o,member(1),4);second=checkout(h.office(2,1),member(2),5);
            h.reject(()->h.r.offices.planCheckout(o.layout().room(),o.revision(),member(1),Q,P,(k,a,b,c)->true));
            h.reject(()->h.r.offices.planPrepareKeyAction(checkout,Q,P,ACCEPT,(a,w)->false));ok(h.r.offices.keyAction(o.layout().room()).isEmpty(),"no intent without BEFORE proof");
            h.run(()->h.r.offices.planPrepareKeyAction(checkout,Q,P,ACCEPT,PROOF));long seq=h.r.sequence();
            h.run(()->h.r.offices.planPrepareKeyAction(checkout,Q,P,ACCEPT,(a,w)->false));ok(h.r.sequence()==seq&&h.office(1,1).equals(o),"idempotent prepare not key effect");
            // Deliberately submit a forged office transition directly, bypassing normal planners.
            var l=o.layout();var forged=Event.of("office.update.v1",l.room(),l.tower().value(),l.section(),l.anchor(),OfficeBook.Phase.LOANED,1,1,member(1).player(),0,0,0,"",0,-1);
            h.reject(()->Transition.of(false,forged));ok(h.r.sequence()==seq,"frame validator rejects legacy bypass of prepared key");
            var forgedEnd=Event.of("office.key.complete.v1",checkout.room(),checkout.revision(),checkout.generation(),checkout.transfer(),checkout.actor(),checkout.recipient(),0,0,0,"","",checkout.to().entity()+":0:"+checkout.to().slot());
            h.reject(()->Transition.of(false,forgedEnd));ok(h.r.sequence()==seq,"completion cannot retire intent without normal domain transition");
            h.reject(()->h.r.offices.planPrepareKeyAction(checkout(o,member(1),6),Q,P,ACCEPT,PROOF));
            h.reject(()->h.r.offices.planPrepareKeyAction(checkout(h.office(1,2),member(1),4),Q,P,ACCEPT,PROOF));
            var otherSlot=checkout(h.office(1,2),member(1),6);h.run(()->h.r.offices.planPrepareKeyAction(otherSlot,Q,P,ACCEPT,PROOF));h.run(()->h.r.offices.planCompleteKeyAction(otherSlot,Q,P,ACCEPT,PROOF));
            ok(h.r.offices.keyActionReady(checkout,Q,P,ACCEPT,PROOF)&&!h.r.offices.keyActionReady(checkout,Q,P,ACCEPT,(a,w)->false),"fresh BEFORE recheck");ok(!h.r.offices.keyActionReady(checkout,Q,(p,n)->false,ACCEPT,PROOF),"staff presence still required after prepare");
            h.reject(()->h.r.offices.planCompleteKeyAction(checkout,Q,P,ACCEPT,(a,w)->false));h.reject(()->h.r.offices.planCancelKeyAction(checkout,(a,w)->false));
            h.run(()->h.r.offices.planPrepareKeyAction(second,Q,P,ACCEPT,PROOF));h.run(()->h.r.offices.planCompleteKeyAction(second,Q,P,ACCEPT,PROOF));ok(h.office(2,1).phase()==OfficeBook.Phase.LOANED&&h.office(1,1).phase()==OfficeBook.Phase.AVAILABLE,"independent tower checkout");
            var p=h.run(()->h.r.people.planCreate(applicant,"Prepared manager",Depth.VISITOR,node(1,0)));var reserved=h.run(()->h.r.people.planReserveBody(p.id(),p.revision(),entity,BODY));gen=reserved.body().generation();h.run(()->h.r.people.planConfirmBody(p.id(),gen,entity,BODY));
        }
        try(var r=new SimulationRoot(new FileJournal(file))){ok(r.offices.keyAction(checkout.room()).orElseThrow().equals(checkout),"exact intent survives journal reopen");r.exportCheckpoint(cp);}
        try(var h=new BusinessEconomySuite.H(new FileJournal(cp))){
            var o=h.office(1,1);ok(h.r.offices.keyAction(o.layout().room()).orElseThrow().equals(checkout),"exact intent checkpoint");h.reject(()->h.r.offices.planCheckout(o.layout().room(),o.revision(),member(1),Q,P,(k,a,b,c)->true));
            var loan=h.run(()->h.r.offices.planCompleteKeyAction(checkout,Q,P,ACCEPT,PROOF));ok(loan.phase()==OfficeBook.Phase.LOANED&&h.r.offices.keyAction(checkout.room()).isEmpty(),"checkout completed once");h.reject(()->h.r.offices.planCompleteKeyAction(checkout,Q,P,ACCEPT,PROOF));
            h.r.offices.enablePreparedKeyActions();var terms=new OfficeBook.Terms(1000,100,1000,"prepared-fixture");var handover=new OfficeBook.KeyAction(loan.layout().room(),loan.revision(),loan.keyGeneration(),OfficeBook.Transfer.HANDOVER,member(1).player(),applicant,terms,checkout.to(),new OfficeBook.KeySlot(entity,gen,0));
            h.reject(()->h.r.offices.planPrepareKeyAction(handover,Q,P,ACCEPT,PROOF)); // body authorization is session-local
            h.run(()->h.r.people.planConfirmBody(applicant,gen,entity,BODY));h.run(()->h.r.offices.planPrepareKeyAction(handover,Q,P,ACCEPT,PROOF));
            var secondLoan=h.office(1,2);var sameApplicant=new OfficeBook.KeyAction(secondLoan.layout().room(),secondLoan.revision(),secondLoan.keyGeneration(),OfficeBook.Transfer.HANDOVER,member(1).player(),applicant,terms,new OfficeBook.KeySlot(member(1).player(),0,6),new OfficeBook.KeySlot(entity,gen,1));
            h.reject(()->h.r.offices.planPrepareKeyAction(sameApplicant,Q,P,ACCEPT,PROOF));h.r.people.invalidateBodyObservation(applicant);
            ok(!h.r.offices.keyActionReady(handover,Q,P,ACCEPT,PROOF),"stale native body invalidates key preflight");h.reject(()->h.r.offices.planCompleteKeyAction(handover,Q,P,ACCEPT,PROOF));
            h.run(()->h.r.people.planConfirmBody(applicant,gen,entity,BODY));var moving=h.run(()->h.r.offices.planCompleteKeyAction(handover,Q,P,ACCEPT,PROOF));ok(moving.phase()==OfficeBook.Phase.MOVING_IN&&moving.holder().equals(applicant)&&h.r.people.require(applicant).job().role().equals("MANAGER")&&h.r.offices.keyAction(handover.room()).isEmpty(),"employment and key change atomic, no fabricated arrival");
            var loan2=h.office(2,1);var back=new OfficeBook.KeyAction(loan2.layout().room(),loan2.revision(),loan2.keyGeneration(),OfficeBook.Transfer.RETURN,member(2).player(),null,null,second.to(),null);
            h.run(()->h.r.offices.planPrepareKeyAction(back,Q,P,ACCEPT,PROOF));h.run(()->h.r.offices.planCompleteKeyAction(back,Q,P,ACCEPT,PROOF));ok(h.office(2,1).phase()==OfficeBook.Phase.AVAILABLE,"prepared player return");
            var pending=checkout(h.office(2,1),member(2),7);h.run(()->h.r.offices.planPrepareKeyAction(pending,Q,P,ACCEPT,PROOF));h.run(()->h.r.offices.planDisable(pending.room(),pending.revision(),member(2)));
            ok(!h.r.offices.keyActionReady(pending,Q,P,ACCEPT,PROOF),"disable invalidates effect admission");h.reject(()->h.r.offices.planCompleteKeyAction(pending,Q,P,ACCEPT,PROOF));h.reject(()->h.r.offices.planCancelKeyAction(pending,(a,w)->false));ok(h.r.offices.keyAction(pending.room()).isPresent(),"uncertain effect retained");h.run(()->h.r.offices.planCancelKeyAction(pending,(a,w)->w==OfficeBook.KeyObservation.NO_EFFECT));ok(h.r.offices.keyAction(pending.room()).isEmpty(),"only original no-effect proof cancels");
        }
        try(var r=new SimulationRoot(new FileJournal(cp))){ok(r.offices.office(checkout.room()).orElseThrow().phase()==OfficeBook.Phase.MOVING_IN&&r.offices.keyAction(checkout.room()).isEmpty(),"checkpoint suffix replays exact completion");}
        pass("prepared key checkout/handover/return: exact endpoints, no effect before ACK, stale body/revision, independent tower, cancellation, journal/checkpoint; physical proof fixtures only");
    }
    private static void separateCustomer(Path dir)throws Exception{
        Path file=dir.resolve("distinct-customer"),cp=dir.resolve("distinct-customer-cp");var tower=new TowerId(id(1));UUID entity=id(99201),app=manager(1);ReceptionBook.Layout layout;
        try(var h=new BusinessEconomySuite.H(new FileJournal(file))){
            h.setup(1,4,64,true);h.registerRoom(1,1);layout=h.r.reception.layout(tower).orElseThrow();ok(layout.distinctRentalApplicant()&&layout.rentalHandover().equals(node(1,8))&&layout.nodes().size()==7,"separate rental staff and customer declaration");
            ok(h.r.commissioning.view(layout.section()).orElseThrow().intent().reception().equals(layout),"commission receipt includes seventh node");
            var o=h.office(1,1);h.r.offices.enablePreparedKeyActions();var checkout=checkout(o,member(1),4);h.run(()->h.r.offices.planPrepareKeyAction(checkout,Q,P,ACCEPT,PROOF));var loan=h.run(()->h.r.offices.planCompleteKeyAction(checkout,Q,P,ACCEPT,PROOF));
            var p=h.run(()->h.r.people.planCreate(app,"Distinct customer",Depth.VISITOR,layout.rentalHandover()));var reserved=h.run(()->h.r.people.planReserveBody(app,p.revision(),entity,BODY));h.run(()->h.r.people.planConfirmBody(app,reserved.body().generation(),entity,BODY));
            var terms=new OfficeBook.Terms(1000,100,1000,"distinct-customer");var action=new OfficeBook.KeyAction(loan.layout().room(),loan.revision(),loan.keyGeneration(),OfficeBook.Transfer.HANDOVER,member(1).player(),app,terms,checkout.to(),new OfficeBook.KeySlot(entity,reserved.body().generation(),0));
            h.reject(()->h.r.offices.planPrepareKeyAction(action,Q,(person,n)->!person.id().equals(app),ACCEPT,PROOF));
            h.reject(()->h.r.offices.planPrepareKeyAction(action,Q,(person,n)->person.id().equals(app),ACCEPT,PROOF));
            h.run(()->h.r.offices.planPrepareKeyAction(action,Q,P,ACCEPT,PROOF));ok(!h.r.offices.keyActionReady(action,Q,(person,n)->!person.id().equals(app),ACCEPT,PROOF),"pre-effect rechecks distinct customer");
            ok(!h.r.offices.keyActionCanComplete(action,Q,(person,n)->person.id().equals(app),ACCEPT,PROOF),"post-effect rechecks distinct staff");
            h.reject(()->h.r.offices.planCompleteKeyAction(action,Q,(person,n)->!person.id().equals(app),ACCEPT,PROOF));
            var result=h.run(()->h.r.offices.planCompleteKeyAction(action,Q,P,ACCEPT,PROOF));ok(result.phase()==OfficeBook.Phase.MOVING_IN&&h.r.calendar.series(OfficeBook.rentSeries(action.room())).isEmpty(),"distinct handover does not create arrival or rent");
        }
        try(var r=new SimulationRoot(new FileJournal(file))){ok(r.reception.layout(tower).orElseThrow().equals(layout),"v2 journal replay");r.exportCheckpoint(cp);}
        try(var r=new SimulationRoot(new FileJournal(cp))){ok(r.reception.layout(tower).orElseThrow().equals(layout)&&r.commissioning.view(layout.section()).orElseThrow().intent().reception().equals(layout),"v2 checkpoint replay");}
        pass("separate customer and staff anchor, seven-node commissioning, exact presence at each phase, v2 journal/checkpoint");
    }
    public static void main(String[] args)throws Exception{Path dir=Files.createTempDirectory("sbt-office-lifecycle");try{activation(dir);closure(dir);preparedKeys(dir);separateCustomer(dir);}finally{try(var files=Files.walk(dir)){for(var p:files.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}System.out.printf("OFFICE_LIFECYCLE_JVM_PASS %d checks / %d groups%n",checks+BusinessEconomySuite.fixtureChecks(),groups);}
}
