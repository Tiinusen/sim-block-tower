package com.simblocktower.foundation;

import com.simblocktower.foundation.business.*;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.economy.TreasuryRecord.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.navigation.RouteNetwork.Mode;
import com.simblocktower.foundation.person.*;
import com.simblocktower.foundation.person.PersonRegistry.Depth;
import com.simblocktower.foundation.security.HazardBook;
import com.simblocktower.foundation.security.SecurityIncidents;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import static com.simblocktower.foundation.business.CashTypes.*;

/** Test-only observations and initial scenario setup. After setup, shared drivers choose transitions. */
public final class HeadlessIntegrationSuite {
    private static int checks,groups;
    private static final Set<Mode> WALK=Set.of(Mode.WALK);
    private static final long DAY=24000;
    private static final int TOWERS=5,DAYS=30;
    private static UUID id(long n){return new UUID(905,n);}
    private static UUID extra(long n){return new UUID(908,n);}
    private static TowerId tower(int t){return new TowerId(id(t));}
    private static UUID node(int t,int n){return id(10000+t*100+n);}
    private static UUID commuter(int t){return extra(t);}
    private static final UUID BLOCKED=extra(99);
    private static final UUID SUSPECT=extra(101);
    private static final HazardBook.Key HAZARD=new HazardBook.Key(tower(1),1);
    private static final OfficeCollector.Ports CASH_PORTS=new OfficeCollector.Ports(s->true,(p,n)->true,w->true);
    private static void ok(boolean value,String reason){checks++;if(!value)throw new AssertionError(reason);}
    private static void pass(String reason){groups++;System.out.println("PASS_JVM_HEADLESS "+reason);}
    private static SimulationDriver driver(BusinessEconomySuite.H h,boolean[] blocked){
        return h.r.driver(new SimulationDriver.Ports(s->true,(o,p,d)->RevenueProof.QUALIFIED,(a,n)->false,(p,t)->!blocked[0]||!p.id().equals(BLOCKED)),WALK,64);
    }
    private static void catchUp(SimulationDriver driver,long target){
        long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(20);
        while(true){
            var result=driver.pump(target,DAY);
            if(result.state()==SimulationDriver.State.CAUGHT_UP)return;
            if(result.state()!=SimulationDriver.State.WORKING||System.nanoTime()>deadline)throw new AssertionError("driver failed: "+result);
            Thread.yield();
        }
    }
    private static void setup(BusinessEconomySuite.H h)throws Exception{
        for(int t=1;t<=TOWERS;t++){h.setup(t,4,64);h.lease(t,1,1000,DAY,DAY);}
        for(int t=1;t<=TOWERS;t++){
            final int i=t;
            h.run(()->h.r.people.planCreate(commuter(i),"Commuter "+i,Depth.PERSISTENT,node(i,0)));
            h.run(()->h.r.schedules.planReplace(commuter(i),0,DAY,10,List.of(
                    new ScheduleBook.Window(1000,2000,ScheduleBook.Kind.NEED,node(i,1)),
                    new ScheduleBook.Window(15000,16000,ScheduleBook.Kind.OPTIONAL,node(i,0)))));
        }
        var p=h.run(()->h.r.people.planCreate(BLOCKED,"Blocked",Depth.PERSISTENT,node(1,0)));
        h.run(()->h.r.trips.planStart(p.id(),p.revision(),node(1,2),WALK,64));
        h.run(()->h.r.hazards.planOpen(HAZARD,HazardBook.Kind.BOMB,new CellKey("world",34,65,1),DAY+120,x->true));
        h.run(()->h.r.treasuryAccess.planRegister(tower(1),new CellKey("world",32,65,1),s->true,m->true));
    }
    private static boolean allCollected(BusinessEconomySuite.H h){
        for(int i=1;i<=TOWERS;i++){
            var s=h.source(i,1);var o=h.office(i,1);var p=h.r.people.require(o.holder());
            if(s.local()!=0||s.outstanding()!=0||!p.anchor().equals(o.layout().anchor())||h.r.trips.trip(p.id()).isPresent())return false;
        }return true;
    }
    private static void collect(BusinessEconomySuite.H h,SimulationDriver driver)throws Exception{
        for(int rounds=0;rounds<40;rounds++){
            for(int t=1;t<=TOWERS;t++){
                var key=h.key(t,1);var step=h.run(()->h.r.collector.planStep(key,CASH_PORTS,WALK,64));
                ok(step.state()!=OfficeCollector.State.RECONCILIATION_REQUIRED&&step.state()!=OfficeCollector.State.INACTIVE,"unexpected collector state "+step);
            }
            // Exactly ten model normal Posts, independent of the number of journal pumps or calendar jumps.
            h.tick(10);catchUp(driver,h.now()+1);
            if(allCollected(h))return;
        }throw new AssertionError("bounded collection did not drain");
    }
    private static void oneTheft(BusinessEconomySuite.H h)throws Exception{
        var account=h.r.treasury.account(tower(1)).orElseThrow();
        var req=new TreasuryAccess.Request(extra(100),tower(1),1,SUSPECT,account.revision(),List.of(new Slice(0,1)),new CellKey("world",32,64,0));
        h.run(()->h.r.treasuryAccess.planWithdraw(req,x->true,(r,m,a)->true));
    }
    private record Digest(List<Long> earned,List<Long> balances,List<Long> trips,List<UUID> anchors,long cursor,long alarmAmount,boolean blockedTrip){}
    private static Digest digest(BusinessEconomySuite.H h){
        var earned=new ArrayList<Long>();var balances=new ArrayList<Long>();var trips=new ArrayList<Long>();var anchors=new ArrayList<UUID>();
        for(int t=1;t<=TOWERS;t++){
            earned.add(h.source(t,1).earned());balances.add(h.balance(t));var p=h.r.people.require(commuter(t));trips.add(p.tripSerial());anchors.add(p.anchor());
        }
        return new Digest(earned,balances,trips,anchors,h.now(),h.r.security.active(new SecurityIncidents.Key(tower(1),SUSPECT)).orElseThrow().amount(),h.r.trips.trip(BLOCKED).isPresent());
    }
    private static void closeSession(HeadlessSave save,BusinessEconomySuite.H h)throws Exception{h.lane.stopAccepting();save.closeRoot();}
    private static List<Digest> scenario(Path dir,boolean rotate)throws Exception{
        var daily=new ArrayList<Digest>();boolean[] blocked={true};long initial=System.nanoTime();long before=0,after=0;
        try(var save=new HeadlessSave(dir,extra(500))){
            var h=new BusinessEconomySuite.H(save.openRoot());setup(h);var driver=driver(h,blocked);
            for(int day=1;day<=DAYS;day++){
                catchUp(driver,day*DAY);collect(h,driver);
                for(int t=1;t<=TOWERS;t++){
                    ok(h.source(t,1).earned()==day*1000L&&h.source(t,1).deposited()==day*1000L,"daily rent conservation");
                    ok(h.r.people.require(commuter(t)).tripSerial()==day*2L,"both daily scheduled trips");
                }
                if(day==1){oneTheft(h);catchUp(driver,h.now());ok(h.r.security.active(new SecurityIncidents.Key(tower(1),SUSPECT)).orElseThrow().amount()==1000,"actual theft automatically received");}
                if(day>=2)ok(h.r.hazards.hazard(HAZARD).orElseThrow().phase()==HazardBook.Phase.CONSEQUENCE_PENDING,"deadline pending, not fabricated outcome");
                if(day<=15)ok(h.r.trips.trip(BLOCKED).isPresent(),"blocked old trip retained while other towers progress");
                if(day==15){
                    if(rotate){
                        Digest prior=digest(h);closeSession(save,h);
                        var result=save.rotate();before=result.previousBytes();after=result.activeBytes();
                        h=new BusinessEconomySuite.H(save.openRoot());driver=driver(h,blocked);
                        ok(digest(h).equals(prior),"managed generation cutover exact selected state");
                    }
                    blocked[0]=false;catchUp(driver,h.now());ok(h.r.trips.trip(BLOCKED).isEmpty(),"reconnected older trip drains");
                }
                daily.add(digest(h));
            }
            Digest d=digest(h);ok(h.r.cash.activeLots()==0&&h.r.cash.retainedSources()==TOWERS,"bounded active revenue state");
            ok(d.balances().equals(List.of(29000L,30000L,30000L,30000L,30000L)),"149000 total after one withdrawal");
            ok(d.alarmAmount()==1000&&!d.blockedTrip(),"single alarm and restored trip");
            closeSession(save,h);
            System.out.printf("HEADLESS_RUN rotate=%s days=%d towers=%d rentPeriods=%d commuterTrips=%d activeBytes=%d rotationBefore=%d rotationAfter=%d wallMs=%d%n",rotate,DAYS,TOWERS,DAYS*TOWERS,DAYS*TOWERS*2,Files.size(save.activePath()),before,after,TimeUnit.NANOSECONDS.toMillis(System.nanoTime()-initial));
            return List.copyOf(daily);
        }
    }
    private static void unknownRule()throws Exception{
        try(var h=new BusinessEconomySuite.H(new FoundationSuite.Disk())){
            h.setup(1,4,64);h.run(()->h.r.calendar.planSchedule("unknown-rule",100));var driver=driver(h,new boolean[]{false});
            long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(10);
            SimulationDriver.Result result;
            do{result=driver.pump(1000,DAY);if(System.nanoTime()>deadline)throw new AssertionError("unknown rule deadline");Thread.yield();}while(result.state()==SimulationDriver.State.WORKING);
            ok(result.state()==SimulationDriver.State.HALTED&&result.reason().startsWith("UNREGISTERED_AGENDA_RULE")&&h.now()==100,"unknown rule stops without skipping");
            ok(h.r.calendar.next().orElseThrow().id().equals("unknown-rule"),"unhandled occurrence preserved");
        }pass("unknown agenda rule fail closed");
    }
    public static void main(String[] args)throws Exception{
        Path dir=Files.createTempDirectory("sbt-headless-integration-");
        try{List<Digest> a=scenario(dir.resolve("continuous"),false),b=scenario(dir.resolve("rotated"),true);ok(a.equals(b),"continuous and rotated daily digests match");pass("two 30-day five-tower runs with production agenda/trip/cash drivers, theft, hazard, local block and verified offline cutover");unknownRule();}
        finally{try(var files=Files.walk(dir)){for(var p:files.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}
        System.out.printf("HEADLESS_INTEGRATION_JVM_PASS %d explicit checks / %d groups (plus %d shared fixture assertions)%n",checks,groups,BusinessEconomySuite.fixtureChecks());
    }
}
