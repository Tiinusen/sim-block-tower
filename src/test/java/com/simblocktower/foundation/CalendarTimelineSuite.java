package com.simblocktower.foundation;

import com.simblocktower.foundation.calendar.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.scheduler.OccurrenceRegistry;
import com.simblocktower.foundation.tower.TowerRegistry;
import com.simblocktower.foundation.tower.TowerGeometry.*;
import com.simblocktower.foundation.core.Ids.CellKey;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

public final class CalendarTimelineSuite {
    private static int checks,groups;
    private static UUID id(long n){return new UUID(43,n);}
    private static final TowerRegistry.Actor HOST=new TowerRegistry.Actor(id(1),true);
    private static void ok(boolean b,String msg){checks++;if(!b)throw new AssertionError(msg);}
    private static void pass(String s){groups++;System.out.println("PASS_JVM_CALENDAR "+s);}
    private static void drain(AsyncCommandLane lane)throws Exception{long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(10);while(!lane.idle()){if(System.nanoTime()>deadline)throw new AssertionError("async deadline");lane.pump();Thread.sleep(1);}}
    private static <T>T run(AsyncCommandLane lane,Supplier<Transition<T>> cmd)throws Exception{var t=lane.submit(cmd).orElseThrow();drain(lane);ok(t.state()==AsyncCommandLane.State.SUCCEEDED,"command: "+t.reason());return t.value();}
    private static void reject(AsyncCommandLane lane,Supplier<Transition<?>> cmd)throws Exception{var t=lane.submit(cmd::get).orElseThrow();drain(lane);ok(t.state()==AsyncCommandLane.State.REJECTED,"rejected: "+t.reason());}
    private static final long ANCHOR=123456;
    private static void agenda(Path dir)throws Exception{
        Path path=dir.resolve("calendar"),checkpoint=dir.resolve("calendar-compact");
        var key=new OccurrenceRegistry.Key("fixture-rule","fixture-tower","first-period");
        try(var r=new SimulationRoot(new FileJournal(path))){
            var lane=r.enableRuntime(16);reject(lane,()->r.calendar.planSchedule("a",1));
            run(lane,()->r.towers.planStart(HOST,ANCHOR));
            ok(r.calendar.state().orElseThrow().anchor().display(ANCHOR).equals(GameCalendar.START),"actual observed anchor");
            run(lane,()->r.towers.planStart(HOST,ANCHOR+7));ok(r.calendar.state().orElseThrow().anchor().vanillaTickAtStart()==ANCHOR,"duplicate start no anchor reset");
            run(lane,()->r.calendar.planSchedule("b",1000));run(lane,()->r.calendar.planSchedule("a",1000));run(lane,()->r.calendar.planSchedule("c",2500));
            ok(run(lane,()->r.calendar.planAdvance(ANCHOR+9000,300,true))==0,"critical barrier");
            for(int n=1;n<=3;n++){final long expected=n*300;ok(run(lane,()->r.calendar.planAdvance(ANCHOR+9000,300,false))==expected,"bounded catch up");}
            ok(run(lane,()->r.calendar.planAdvance(ANCHOR+9000,300,false))==1000,"first due boundary");
            long seq=r.sequence();ok(run(lane,()->r.calendar.planAdvance(ANCHOR+9000,9000,false))==1000&&r.sequence()==seq,"cannot skip due");
            reject(lane,()->r.calendar.planComplete("b",0,OptionalLong.empty(),List.of(),"wrong order"));
            reject(lane,()->r.calendar.planComplete("a",0,OptionalLong.of(1000),List.of(),"non forward"));
            reject(lane,()->r.calendar.planComplete("a",0,OptionalLong.of(2000),List.of(),""));
            run(lane,()->{
                var effect=r.occurrences.planApplyOnce(new OccurrenceRegistry.Applied(key,"fixture-confirmed"),List.of());
                if(!effect.value())throw new AssertionError("unexpected replay");
                return r.calendar.planComplete("a",0,OptionalLong.of(2000),effect.events(),null);
            });
            ok(r.occurrences.contains(key)&&r.calendar.series("a").orElseThrow().generation()==1,"effect and advance installed together");
            run(lane,()->r.calendar.planComplete("b",0,OptionalLong.empty(),List.of(),"fixture no event"));
            ok(r.calendar.series("b").orElseThrow().lastOutcome().equals("NO_EFFECT:fixture no event"),"explicit no effect reason retained");
            reject(lane,()->r.calendar.planComplete("a",0,OptionalLong.of(3000),List.of(),"stale"));
            ok(run(lane,()->r.calendar.planAdvance(ANCHOR-6000,300,false))==1000,"backwards observation never rewinds cursor");
            reject(lane,()->r.calendar.planSchedule("late",999));
            ok(run(lane,()->r.calendar.planAdvance(ANCHOR+8000,5000,false))==2000,"next occurrence barrier");
            lane.stopAccepting();
        }
        try(var r=new SimulationRoot(new FileJournal(path))){ok(r.calendar.state().orElseThrow().cursor()==2000&&r.occurrences.contains(key),"real file restore");r.exportCheckpoint(checkpoint);}
        try(var r=new SimulationRoot(new FileJournal(checkpoint))){
            var lane=r.enableRuntime(8);ok(r.calendar.next().orElseThrow().id().equals("a"),"due index rebuilt");
            reject(lane,()->r.calendar.planSchedule("b",2001));run(lane,()->r.calendar.planComplete("a",1,OptionalLong.empty(),List.of(),"done"));
            ok(run(lane,()->r.calendar.planAdvance(ANCHOR+8000,5000,false))==2500,"checkpoint suffix");lane.stopAccepting();
        }
        try(var r=new SimulationRoot(new FileJournal(checkpoint))){ok(r.calendar.next().orElseThrow().id().equals("c")&&r.calendar.series("a").orElseThrow().due().isEmpty(),"suffix replay");}
        pass("actual Start anchor, chronological due ordering, bounded catchup, critical barrier, backwards time, atomic effect and checkpoint replay");
    }
    private static void autostart()throws Exception{
        for(boolean toggleLast:List.of(false,true)){
            var d=new FoundationSuite.Disk();try(var r=new SimulationRoot(d)){
                r.towers.issue(HOST,id(2),id(3));var lane=r.enableRuntime(8);var p=new Placement(new CellKey("world",0,70,0),Facing.NORTH,new Template(11,18,5,10),new HeightLimits(-64,320));
                if(!toggleLast)run(lane,()->r.towers.planAutostart(HOST,true,50));
                run(lane,()->r.towers.planPlace(new TowerRegistry.Actor(id(3),false),id(2),0,"tower",p,80));
                if(toggleLast)run(lane,()->r.towers.planAutostart(HOST,true,90));
                ok(r.calendar.state().orElseThrow().anchor().vanillaTickAtStart()==(toggleLast?90:80),"autostart actual observation");
                var frame=d.frames.getLast().events();ok(frame.stream().anyMatch(e->e.kind().equals("tower.start.v1"))&&frame.stream().anyMatch(e->e.kind().equals("calendar.anchor.v1")),"atomic anchor/start");lane.stopAccepting();
            }
            try(var r=new SimulationRoot(d)){ok(r.towers.state().started()&&r.calendar.state().isPresent(),"reopen both");}
        }
        pass("both Autostart paths anchor in same frame");
    }
    private static void fault()throws Exception{
        var d=new FoundationSuite.Disk();var key=new OccurrenceRegistry.Key("fixture","tower","1");
        try(var r=new SimulationRoot(d)){
            r.towers.start(HOST);var lane=r.enableRuntime(8);run(lane,()->r.calendar.planSchedule("s",0));d.failOn=d.calls+1;
            var t=lane.submit(()->r.calendar.planComplete("s",0,OptionalLong.of(1000),r.occurrences.planApplyOnce(new OccurrenceRegistry.Applied(key,"fixture"),List.of()).events(),null)).orElseThrow();drain(lane);
            ok(t.state()==AsyncCommandLane.State.UNKNOWN&&!r.healthy(),"failed append does not publish period");lane.stopAccepting();
        }
        try(var r=new SimulationRoot(d)){ok(!r.occurrences.contains(key)&&r.calendar.next().orElseThrow().generation()==0,"failed effect and due both restored");}
        pass("failure before occurrence commit preserves due event");
    }
    private static void legacy(Path dir)throws Exception{
        Path copy=dir.resolve("legacy-i03a");Files.copy(Path.of("VERIFIERING/compatibility/i03a-started-checkpoint.bin"),copy);
        try(var r=new SimulationRoot(new FileJournal(copy))){
            ok(r.towers.state().started()&&r.towers.activeTowers().size()==1,"old tower survives");
            ok(r.calendar.state().isEmpty(),"old Start must not invent anchor");
            var lane=r.enableRuntime(8);reject(lane,()->r.calendar.planAdvance(5000,100,false));
            run(lane,()->r.towers.planStart(HOST,5000));ok(r.calendar.state().isEmpty(),"duplicate Start cannot silently migrate old time");lane.stopAccepting();
        }
        pass("original I0.3a started checkpoint opens; clock requires explicit migration");
    }
    private static void isolatedDispatch()throws Exception{
        var d=new FoundationSuite.Disk();
        try(var r=new SimulationRoot(d)){
            r.towers.start(HOST);var lane=r.enableRuntime(16);
            run(lane,()->r.calendar.planSchedule("a-unloaded-work",100));
            run(lane,()->r.calendar.planSchedule("b-independent",101));
            ok(run(lane,()->r.calendar.planAdvance(1000,1000,false))==100,"dispatch at first due");
            var job=new com.simblocktower.foundation.scheduler.DurableScheduler.Job(
                    com.simblocktower.foundation.scheduler.DurableScheduler.managedId(1),FoundationSuite.tower(1),100000,"waiting-world-materialization");
            run(lane,()->r.calendar.planComplete("a-unloaded-work",0,OptionalLong.empty(),r.scheduler.planScheduleManagedBatch(List.of(job)).events(),null));
            ok(r.scheduler.entry(job.id()).orElseThrow().state()==com.simblocktower.foundation.scheduler.DurableScheduler.State.READY,"pending world job not falsely ACKED");
            ok(run(lane,()->r.calendar.planAdvance(1000,1000,false))==101,"other due event advances despite pending world work");
            run(lane,()->r.calendar.planComplete("b-independent",0,OptionalLong.empty(),List.of(),"fixture independent decision"));
            ok(run(lane,()->r.calendar.planAdvance(1000,1000,false))==1000,"logical clock advances without physical receipt");
            ok(r.scheduler.entry(job.id()).orElseThrow().due()==100000,"pending job retained");lane.stopAccepting();
        }
        try(var r=new SimulationRoot(d)){ok(r.calendar.state().orElseThrow().cursor()==1000&&r.scheduler.retainedEntries()==1,"separate clock and pending work survive restart");}
        pass("durable dispatch of pending physical work permits unrelated calendar progress");
    }
    public static void main(String[] args)throws Exception{Path dir=Files.createTempDirectory("sbt-calendar-");try{agenda(dir);autostart();fault();legacy(dir);isolatedDispatch();}finally{try(var paths=Files.walk(dir)){for(var p:paths.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(p);}}System.out.printf("CALENDAR_TIMELINE_JVM_PASS %d checks / %d groups%n",checks,groups);}
}
