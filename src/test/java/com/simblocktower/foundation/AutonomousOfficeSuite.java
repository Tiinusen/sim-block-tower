package com.simblocktower.foundation;

import com.simblocktower.foundation.business.*;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.economy.TreasuryRecord.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.navigation.RouteNetwork.Mode;
import com.simblocktower.foundation.tower.TowerRegistry.Actor;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import static com.simblocktower.foundation.business.CashTypes.*;

/** No test-selected collection source or cash phase during autonomous progress. Fault observations are fixtures. */
public final class AutonomousOfficeSuite {
    private static int checks,groups;
    private static final Set<Mode> WALK=Set.of(Mode.WALK);
    private static final int TOWERS=5;
    private static UUID id(long n){return new UUID(905,n);}
    private static TowerId tower(int t){return new TowerId(id(t));}
    private static Actor member(int t){return new Actor(id(100+t),false);}
    private static void ok(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
    private static void pass(String why){groups++;System.out.println("PASS_JVM_AUTONOMOUS_OFFICE "+why);}
    private static final class Perturbations {
        final Set<TowerId> noTravel=new HashSet<>(),noCustody=new HashSet<>(),noPresence=new HashSet<>();
        SimulationDriver driver(BusinessEconomySuite.H h,int budget){
            return h.r.driver(new SimulationDriver.Ports(s->true,(o,p,d)->RevenueProof.QUALIFIED,(a,n)->false,(p,t)->!noTravel.contains(p.job().tower())),WALK,64,
                    new OfficeCollector.Ports(s->true,(p,n)->!noPresence.contains(p.job().tower()),w->!noCustody.contains(w.lot().tower())),budget);
        }
    }
    private static void sweep(BusinessEconomySuite.H h,SimulationDriver d,long target){
        long end=System.nanoTime()+TimeUnit.SECONDS.toNanos(15);
        for(;;){var r=d.pump(target,24000);if(r.state()==SimulationDriver.State.CAUGHT_UP)return;
            if(r.state()!=SimulationDriver.State.WORKING||System.nanoTime()>end)throw new AssertionError("driver failure: "+r);Thread.yield();}
    }
    private static void round(BusinessEconomySuite.H h,SimulationDriver d){h.tick(10);sweep(h,d,h.now()+1);}
    private static void rounds(BusinessEconomySuite.H h,SimulationDriver d,int n){for(int i=0;i<n;i++)round(h,d);}
    private static void until(BusinessEconomySuite.H h,SimulationDriver d,java.util.function.BooleanSupplier condition,int limit,String why){
        for(int i=0;i<limit;i++){if(condition.getAsBoolean())return;round(h,d);}ok(condition.getAsBoolean(),why);
    }
    private static boolean drained(BusinessEconomySuite.H h,int t){var o=h.office(t,1);var p=h.r.people.require(o.holder());var s=h.source(t,1);return s.local()==0&&s.outstanding()==0&&p.anchor().equals(o.layout().anchor())&&h.r.trips.trip(p.id()).isEmpty();}
    private static void setup(BusinessEconomySuite.H h)throws Exception{
        for(int t=1;t<=TOWERS;t++){h.setup(t,t==1?1:4,t==1?1:64);h.lease(t,1,1000,100,10000);}
        var t=tower(1);h.run(()->h.r.treasury.planInbound(new Receipt(id(9701),t,Kind.INBOUND,new Coins(1,0),"full fixture"),0));
        h.run(()->h.r.treasuryAccess.planRegister(t,new CellKey("world",32,65,1),s->true,m->true));
    }
    private static void conserve(BusinessEconomySuite.H h,int t,long expected){var s=h.source(t,1);ok(s.earned()==expected&&s.local()+s.deposited()+s.released()+s.outstanding()==expected,"source conservation "+t);}
    private static void faults(Path dir)throws Exception{
        Path file=dir.resolve("auto-office"),cp=dir.resolve("auto-office-cp");var fault=new Perturbations();long heldSerial;SourceKey disabled;
        try(var h=new BusinessEconomySuite.H(new FileJournal(file))){
            setup(h);ok(h.r.offices.activeCount()==5,"active index");
            fault.noTravel.add(tower(2));fault.noCustody.add(tower(3));fault.noPresence.add(tower(5));
            var d=fault.driver(h,1);sweep(h,d,100);rounds(h,d,120);
            for(int t=1;t<=TOWERS;t++)conserve(h,t,1000);
            ok(h.balance(1)==1000&&h.source(1,1).outstanding()==1000,"full treasury holds real lot");
            ok(h.balance(2)==0&&h.r.trips.trip(h.office(2,1).holder()).isPresent(),"blocked travel no deposit");
            ok(h.balance(3)==0&&h.r.cash.lotForSource(h.key(3,1)).orElseThrow().phase()==Phase.ASSIGNED,"denied pickup remains assigned");
            ok(h.balance(4)==1000&&drained(h,4),"healthy tower complete despite 3 local blockers");
            ok(h.balance(5)==0&&h.source(5,1).local()==1000,"absent participant no allocation");
            var l=h.r.cash.lotForSource(h.key(1,1)).orElseThrow();heldSerial=l.serial();
            ok(l.phase()==Phase.PROCESSING,"full treasury processing retained");
            h.r.cash.invalidateService(tower(1));rounds(h,d,20);
            ok(d.collectionMetrics().reconciliation()>0&&h.r.cash.lot(heldSerial).isPresent(),"invalidated service visible as reconciliation");
            // Disable healthy Office while idle; it must leave the derived selection index immediately.
            var o=h.office(4,1);disabled=h.key(4,1);h.run(()->h.r.offices.planDisable(o.layout().room(),o.revision(),member(4)));
            ok(h.r.offices.activeCount()==4,"disabled office removed");
            for(int i=0;i<12;i++){round(h,d);ok(!d.lastCollection().orElseThrow().source().equals(disabled),"disabled source not selected");}
            ok(d.collectionMetrics().waiting()>0&&d.collectionMetrics().progressed()>0,"bounded metrics distinguish wait/progress");
        }
        try(var r=new SimulationRoot(new FileJournal(file))){ok(r.offices.activeCount()==4&&r.cash.lot(heldSerial).isPresent(),"index and blocked lot restored");r.exportCheckpoint(cp);}
        try(var h=new BusinessEconomySuite.H(new FileJournal(cp))){
            var d=fault.driver(h,1);rounds(h,d,20);ok(h.balance(1)==1000&&h.source(1,1).outstanding()==1000,"restart no implicit transfer");
            var account=h.r.treasury.account(tower(1)).orElseThrow();var req=new TreasuryAccess.Request(id(9702),tower(1),1,member(1).player(),account.revision(),List.of(new Slice(0,1)),new CellKey("world",32,65,1));
            h.run(()->h.r.treasuryAccess.planWithdraw(req,m->true,(r,m,a)->true));
            h.run(()->h.r.treasuryAccess.planWithdraw(req,m->false,(r,m,a)->false));ok(h.balance(1)==0,"withdrawal retry no duplicate");
            rounds(h,d,20);ok(h.balance(1)==0,"free space alone cannot clear invalidated service");
            var held=h.r.cash.lot(heldSerial).orElseThrow();h.reject(()->h.r.cash.planRequeue(held.serial(),held.revision(),w->false));h.run(()->h.r.cash.planRequeue(held.serial(),held.revision(),w->true));
            fault.noTravel.clear();fault.noCustody.clear();fault.noPresence.clear();
            until(h,d,()->drained(h,1)&&drained(h,2)&&drained(h,3)&&drained(h,5),200,"all remaining active offices drain");
            for(int t=1;t<=TOWERS;t++){conserve(h,t,1000);ok(h.balance(t)==1000,"one deposit each");}
            ok(h.r.cash.activeLots()==0&&h.r.cash.retired(heldSerial),"no outstanding or resurrected lot");
            System.out.printf("AUTO_OFFICE_RECOVERY attempts=%d progressed=%d waiting=%d reconciliation=%d%n",d.collectionMetrics().attempts(),d.collectionMetrics().progressed(),d.collectionMetrics().waiting(),d.collectionMetrics().reconciliation());
        }
        try(var r=new SimulationRoot(new FileJournal(cp))){ok(r.offices.activeCount()==4&&r.cash.activeLots()==0&&r.cash.retired(heldSerial),"checkpoint suffix closure");}
        pass("budget=1 autonomous selection; full account, blocked trip, denied custody, absent presence, service invalidation, disabled lease, checkpoint and local recovery");
    }
    private static void sameTick(Path dir)throws Exception{
        try(var h=new BusinessEconomySuite.H(new FileJournal(dir.resolve("sweep")))){
            for(int t=1;t<=5;t++){h.setup(t,4,64);h.lease(t,1,1000,100,10000);}
            var d=new Perturbations().driver(h,2);long now=h.now();
            Set<SourceKey> selected=new HashSet<>();for(int i=0;i<5;i++){
                long before=d.collectionMetrics().attempts();sweep(h,d,now);ok(d.collectionMetrics().attempts()-before==2,"strict two candidates per stationary sweep");selected.add(d.lastCollection().orElseThrow().source());
            }
            ok(selected.size()==5,"round-robin across stationary sweeps");ok(h.now()==now&&h.r.cash.activeLots()==0,"no elapsed time or fabricated revenue from pumping");
        }
        pass("bounded same-tick fairness, all five offices observed, no fake normal time or cash");
    }
    public static void main(String[] args)throws Exception{
        Path dir=Files.createTempDirectory("sbt-auto-office-");try{faults(dir);sameTick(dir);}finally{try(var files=Files.walk(dir)){for(var p:files.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}
        System.out.printf("AUTONOMOUS_OFFICE_JVM_PASS %d explicit checks / %d groups (plus %d shared fixture assertions)%n",checks,groups,BusinessEconomySuite.fixtureChecks());
    }
}
