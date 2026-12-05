package com.simblocktower.foundation;

import com.simblocktower.foundation.business.CashTypes.RevenueProof;
import com.simblocktower.foundation.journal.FileJournal;
import com.simblocktower.foundation.navigation.RouteNetwork.Mode;
import com.simblocktower.foundation.person.PersonRegistry.Depth;
import com.simblocktower.foundation.person.ScheduleBook;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;

/** A bounded scale workload on actual production agenda/trip reducers and disk, not a TPS benchmark. */
public final class HeadlessScaleSuite {
    private static int checks;
    private static final long DAY=24000;
    private static final int TOWERS=5,PER_TOWER=200,DAYS=3;
    private static UUID node(int tower,int n){return new UUID(905,10000+tower*100+n);}
    private static UUID person(int tower,int n){return new UUID(911,tower*1000+n);}
    private static void ok(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
    private static void catchUp(SimulationDriver driver,long target){
        long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(60);
        while(true){var result=driver.pump(target,DAY);if(result.state()==SimulationDriver.State.CAUGHT_UP)return;
            if(result.state()!=SimulationDriver.State.WORKING||System.nanoTime()>deadline)throw new AssertionError("scale deadline/result: "+result);Thread.yield();}
    }
    private static void verify(SimulationRoot root,int day){
        for(int t=1;t<=TOWERS;t++)for(int n=0;n<PER_TOWER;n++){
            UUID p=person(t,n);var record=root.people.require(p);
            ok(record.tripSerial()==day*2L&&record.anchor().equals(node(t,0))&&root.trips.trip(p).isEmpty(),"schedule completed at expected anchor, day "+day);
            var schedule=root.schedules.schedule(p).orElseThrow();ok(schedule.agendaGeneration()==day*2L,"exact recurrence count");
        }
    }
    private static void run(Path dir)throws Exception{
        Path file=dir.resolve("scale.journal"),cp=dir.resolve("scale.checkpoint");long start=System.nanoTime(),base;
        try(var h=new BusinessEconomySuite.H(new FileJournal(file))){
            for(int t=1;t<=TOWERS;t++)h.setup(t,4,64);
            for(int t=1;t<=TOWERS;t++)for(int n=0;n<PER_TOWER;n++){
                final int i=t,j=n;UUID p=person(t,n);
                h.run(()->h.r.people.planCreate(p,"scale person "+i+"/"+j,Depth.PERSISTENT,node(i,0)));
                h.run(()->h.r.schedules.planReplace(p,0,DAY,10,List.of(new ScheduleBook.Window(1000,2000,ScheduleBook.Kind.NEED,node(i,1)),new ScheduleBook.Window(15000,16000,ScheduleBook.Kind.OPTIONAL,node(i,0)))));
            }
            var driver=h.r.driver(new SimulationDriver.Ports(s->false,(o,p,d)->RevenueProof.UNKNOWN,(a,n)->false,(p,t)->true),Set.of(Mode.WALK),64);
            long begin=System.nanoTime();for(int day=1;day<=DAYS;day++){catchUp(driver,day*DAY);verify(h.r,day);}
            var m=driver.metrics();ok(m.agenda()==6000&&m.tripAttempts()==6000&&m.tripArrivals()==6000&&m.tripBlocked()==0,"exact driver totals");
            ok(h.now()==DAYS*DAY,"full logical time");base=h.r.sequence();
            System.out.printf("HEADLESS_SCALE towers=%d people=%d days=%d wakeups=%d completedTrips=%d logicalTicks=%d journalFrames=%d runMs=%d fileBytes=%d%n",TOWERS,TOWERS*PER_TOWER,DAYS,m.agenda(),m.tripArrivals(),h.now(),base,TimeUnit.NANOSECONDS.toMillis(System.nanoTime()-begin),Files.size(file));
        }
        try(var r=new SimulationRoot(new FileJournal(file))){verify(r,DAYS);r.exportCheckpoint(cp);ok(r.sequence()==base+1,"normal boot sequence");}
        try(var r=new SimulationRoot(new FileJournal(cp))){verify(r,DAYS);ok(r.calendar.state().orElseThrow().cursor()==DAYS*DAY,"checkpoint cursor");}
        System.out.printf("HEADLESS_SCALE checkpointBytes=%d totalWallMs=%d%n",Files.size(cp),TimeUnit.NANOSECONDS.toMillis(System.nanoTime()-start));
    }
    public static void main(String[] args)throws Exception{Path dir=Files.createTempDirectory("sbt-headless-scale-");try{run(dir);}finally{try(var files=Files.walk(dir)){for(var p:files.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}System.out.printf("HEADLESS_SCALE_JVM_PASS %d explicit checks / 1 group (plus %d shared fixture assertions)%n",checks,BusinessEconomySuite.fixtureChecks());}
}
