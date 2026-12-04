package com.simblocktower.foundation;

import com.simblocktower.foundation.business.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.navigation.RouteNetwork.Mode;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import static com.simblocktower.foundation.business.CashTypes.*;

/** Portable real FileJournal tests; no managed directory/atomic rename prerequisite. */
public final class DriverRecoverySuite {
    private static int checks,groups;
    private static final Set<Mode> WALK=Set.of(Mode.WALK);
    private static final OfficeCollector.Ports PORTS=new OfficeCollector.Ports(s->true,(p,n)->true,w->true);
    private static void ok(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
    private static void pass(String why){groups++;System.out.println("PASS_JVM_DRIVER_RECOVERY "+why);}
    private static SimulationDriver driver(BusinessEconomySuite.H h){return h.r.driver(new SimulationDriver.Ports(s->true,(o,p,d)->RevenueProof.QUALIFIED,(a,n)->false,(p,t)->true),WALK,64);}
    private static SimulationDriver.Result untilStable(SimulationDriver d,long target){
        long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(10);
        while(true){var r=d.pump(target,24000);if(r.state()!=SimulationDriver.State.WORKING)return r;if(System.nanoTime()>deadline)throw new AssertionError("driver deadline");Thread.yield();}
    }
    private static void advance(SimulationDriver d,long target){ok(untilStable(d,target).state()==SimulationDriver.State.CAUGHT_UP,"driver catch up");}
    private static OfficeCollector.Result collect(BusinessEconomySuite.H h,int t)throws Exception{var key=h.key(t,1);return h.run(()->h.r.collector.planStep(key,PORTS,WALK,64));}
    private static Lot reachService(BusinessEconomySuite.H h,SimulationDriver d,int t)throws Exception{
        for(int i=0;i<20;i++){
            collect(h,t);advance(d,h.now()+1);
            var l=h.r.cash.lotForSource(h.key(t,1)).orElse(null);
            if(l!=null&&l.phase()==Phase.PROCESSING)return l;
        }throw new AssertionError("service not started");
    }
    private static void serviceRecovery(Path dir)throws Exception{
        Path file=dir.resolve("service");long serial;
        try(var h=new BusinessEconomySuite.H(new FileJournal(file))){
            h.setup(1,4,64);h.lease(1,1,1000,100,1000);var d=driver(h);advance(d,100);
            var l=reachService(h,d,1);serial=l.serial();
            // Advance logical time by a large amount, but do not supply normal server Posts.
            advance(d,10000);ok(collect(h,1).reason().equals("NORMAL_SERVICE_TICKS_PENDING")&&h.balance(1)==0,"calendar jump not normal ticks");
            h.tick(69);ok(collect(h,1).reason().equals("NORMAL_SERVICE_TICKS_PENDING"),"69 ticks insufficient");
        }
        try(var h=new BusinessEconomySuite.H(new FileJournal(file))){
            var d=driver(h);h.tick(1000);
            var blocked=collect(h,1);ok(blocked.state()==OfficeCollector.State.RECONCILIATION_REQUIRED&&h.balance(1)==0,"restart never reuses prior service time");
            var lot=h.lot(serial);h.reject(()->h.r.cash.planRequeue(lot.serial(),lot.revision(),w->false));
            h.run(()->h.r.cash.planRequeue(lot.serial(),lot.revision(),w->true));
            var service=reachService(h,d,1);ok(service.serial()==serial,"same lot, new service window");
            h.tick(69);ok(collect(h,1).state()==OfficeCollector.State.WAITING,"new window requires full duration");
            h.tick(1);ok(collect(h,1).reason().equals("DEPOSITED")&&h.balance(1)==1000,"one deposit after explicit reconciliation");
            ok(h.r.cash.retired(serial),"old serial retired");
        }
        try(var h=new BusinessEconomySuite.H(new FileJournal(file))){ok(h.balance(1)==1000&&h.r.cash.retired(serial),"no duplicate deposit after reopen");}
        pass("service window independent of calendar, restart requires proof, 70 fresh normal ticks, exactly one deposit");
    }
    private static void lostAck(boolean durable)throws Exception{
        var store=new FoundationSuite.Disk();
        try(var h=new BusinessEconomySuite.H(store)){
            h.setup(1,4,64);h.lease(1,1,1000,100,1000);
            h.run(()->h.r.calendar.planAdvance(100,1000,false));ok(h.now()==100,"fixture at due boundary");
            store.ambiguous=durable;store.failOn=store.calls+1;var d=driver(h);
            var failure=untilStable(d,100);ok(failure.state()==SimulationDriver.State.HALTED&&!h.r.healthy(),"lost ACK never reported success");
        }
        store.failOn=-1;
        try(var h=new BusinessEconomySuite.H(store)){
            ok(h.r.cash.source(h.key(1,1)).isPresent()==durable,"only durable period installed on replay");
            var d=driver(h);advance(d,100);ok(h.source(1,1).earned()==1000&&h.source(1,1).nextPeriod()==1,"exactly one period after retry");
        }pass("agenda dispatch lost ACK, durable="+durable+", exactly-once rent after replay");
    }
    private static void fullChest(Path dir)throws Exception{
        try(var h=new BusinessEconomySuite.H(new FileJournal(dir.resolve("full")))){
            h.setup(1,1,1);h.setup(2,4,64);h.lease(1,1,1000,100,1000);h.lease(2,1,1000,100,1000);
            var t=h.office(1,1).layout().tower();h.run(()->h.r.treasury.planInbound(new com.simblocktower.foundation.economy.TreasuryRecord.Receipt(new UUID(999,1),t,com.simblocktower.foundation.economy.TreasuryRecord.Kind.INBOUND,new com.simblocktower.foundation.economy.TreasuryRecord.Coins(1,0),"full fixture"),0));
            var d=driver(h);advance(d,100);var a=reachService(h,d,1);reachService(h,d,2);h.tick(70);
            ok(collect(h,1).state()==OfficeCollector.State.WAITING&&h.r.cash.lot(a.serial()).isPresent(),"full account locally waiting");
            ok(collect(h,2).reason().equals("DEPOSITED")&&h.balance(2)==1000,"other tower settles");
            ok(h.source(1,1).outstanding()==1000&&h.balance(1)==1000,"no lost custody or fabricated credit");
        }pass("blocked cash capacity does not stop another tower");
    }
    public static void main(String[] args)throws Exception{
        Path dir=Files.createTempDirectory("sbt-driver-recovery-");try{serviceRecovery(dir);lostAck(false);lostAck(true);fullChest(dir);}
        finally{try(var files=Files.walk(dir)){for(var p:files.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}
        System.out.printf("DRIVER_RECOVERY_JVM_PASS %d explicit checks / %d groups (plus %d shared fixture assertions)%n",checks,groups,BusinessEconomySuite.fixtureChecks());
    }
}
