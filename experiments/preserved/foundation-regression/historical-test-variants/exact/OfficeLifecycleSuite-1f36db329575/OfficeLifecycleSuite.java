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
    public static void main(String[] args)throws Exception{Path dir=Files.createTempDirectory("sbt-office-lifecycle");try{activation(dir);closure(dir);}finally{try(var files=Files.walk(dir)){for(var p:files.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}System.out.printf("OFFICE_LIFECYCLE_JVM_PASS %d checks / %d groups%n",checks+BusinessEconomySuite.fixtureChecks(),groups);}
}
