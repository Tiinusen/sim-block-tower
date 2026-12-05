package com.simblocktower.foundation;

import com.simblocktower.foundation.business.*;
import com.simblocktower.foundation.business.HotelBook.*;
import com.simblocktower.foundation.business.HotelVip.*;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.navigation.RouteNetwork.Mode;
import java.nio.file.*;
import java.util.*;

public final class HotelVipSuite {
    static final UUID ROOM=new UUID(920,4),SUITE=new UUID(920,5),ENTRY=new UUID(905,99901),CLEANER=new UUID(920,3);
    static final TowerId T=new TowerId(new UUID(905,1));
    static final Set<Mode> WALK=Set.of(Mode.WALK);
    static final ReceptionBook.Qualification Q=s->true;
    private static int checks,groups;
    static final class Policy {
        boolean enabled=true,departure=true,unpaid=false;int limit=1;
        Terms terms=new Terms("fixture-not-balance",100,100);
        Optional<Set<Concern>> evidence=Optional.of(Set.of());
        DemandPorts demand(){return new DemandPorts((r,n)->enabled&&r.layout().room().equals(SUITE)&&r.stayGeneration()<limit?Optional.of(new Offer(ENTRY,"VIP fixture",terms)):Optional.empty(),(p,n)->true,p->departure,v->evidence);}
        Ports hotel(){return new Ports((p,n)->true,(r,n)->true,(r,n)->true,(r,p)->true,(r,t)->true,r->Optional.of(CLEANER),r->unpaid,r->false);}
    }
    static SimulationDriver driver(BusinessEconomySuite.H h,Policy p,SimulationDriver.ProgressionPorts progression){return h.r.driver(new SimulationDriver.Ports(Q,(a,b,c)->CashTypes.RevenueProof.UNKNOWN,(a,b)->false,(a,b)->true,null,0,null,0,(a,b)->true,null,0,p.hotel(),1,null,null,new SimulationDriver.HotelDemandPorts(p.demand(),1),progression),WALK,128);}
    static void pump(SimulationDriver d,long target){long limit=System.nanoTime()+java.util.concurrent.TimeUnit.SECONDS.toNanos(10);for(;;){var r=d.pump(target,10000);if(r.state()==SimulationDriver.State.CAUGHT_UP)return;if(r.state()!=SimulationDriver.State.WORKING||System.nanoTime()>limit)throw new AssertionError("VIP driver "+r);Thread.yield();}}
    static void rounds(BusinessEconomySuite.H h,SimulationDriver d,int n){for(int i=0;i<n;i++)pump(d,h.now()+1);}
    static void setup(BusinessEconomySuite.H h)throws Exception{HotelSuite.setup(h);HotelDemandSuite.entry(h,true,true);}
    private static void ok(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
    private static void pass(String why){groups++;System.out.println("PASS_JVM_HOTEL_VIP "+why);}
    private static void lifecycle(Path dir)throws Exception{
        var f=dir.resolve("vip" );var cp=dir.resolve("vip-cp");var p=new Policy();p.departure=false;UUID person;
        try(var h=new BusinessEconomySuite.H(new FileJournal(f))){
            setup(h);var invalid=new DemandPorts((r,n)->Optional.of(new Offer(ENTRY,"invalid VIP",p.terms)),(a,b)->true,a->true,v->Optional.of(Set.of()));
            ok(!h.run(()->h.r.hotels.planIntake(ROOM,Q,invalid,WALK,128)).progressed(),"single is not suite");
            var d=driver(h,p,null);rounds(h,d,60);var active=h.r.hotels.activeVip(T).orElseThrow();person=active.person();
            ok(active.outcome()==StayOutcome.COMPLETED&&active.checkedInAt()>=active.admittedAt()&&active.endedAt()>active.checkedInAt(),"durable milestones");
            ok(!h.r.hotels.positiveVip(T)&&h.r.hotels.latestVip(T).isEmpty()&&!h.r.people.retired(person),"no positive before verified departure");
        }
        try(var r=new SimulationRoot(new FileJournal(f))){r.exportCheckpoint(cp);}
        try(var h=new BusinessEconomySuite.H(new FileJournal(cp))){
            ok(h.r.hotels.activeVip(T).orElseThrow().person().equals(person),"active visit restored");
            p.departure=true;var d=driver(h,p,null);rounds(h,d,20);
            var report=h.r.hotels.latestVip(T).orElseThrow();ok(report.result()==Result.POSITIVE&&report.reasons().isEmpty()&&h.r.people.retired(person),"positive only after actual departure");
            p.limit=2;p.evidence=Optional.of(Set.of(Concern.PARKING));rounds(h,d,60);
            ok(h.r.hotels.latestVip(T).orElseThrow().result()==Result.NEGATIVE&&!h.r.hotels.positiveVip(T),"new negative report supersedes positive");
            p.limit=3;p.evidence=Optional.empty();rounds(h,d,60);
            ok(h.r.hotels.latestVip(T).orElseThrow().result()==Result.UNVERIFIED,"missing evidence not success");
            p.limit=4;p.evidence=Optional.of(Set.of());p.terms=new Terms("short-fixture",1,1);rounds(h,d,60);
            ok(h.r.hotels.latestVip(T).orElseThrow().result()==Result.NEGATIVE&&h.r.hotels.latestVip(T).orElseThrow().reasons().stream().anyMatch(x->x.endsWith("INTERVAL_EXCEEDED")),"elapsed interval measured not invented");
            p.limit=5;p.unpaid=true;p.terms=new Terms("fixture-not-balance",100,100);rounds(h,d,60);
            ok(h.r.hotels.latestVip(T).orElseThrow().result()==Result.NEGATIVE&&h.r.hotels.latestVip(T).orElseThrow().reasons().contains("STAY_NOT_COMPLETED"),"abandonment never positive");
        }
        try(var h=new BusinessEconomySuite.H(new FileJournal(cp))){ok(h.r.hotels.latestVip(T).orElseThrow().result()==Result.NEGATIVE&&h.r.hotels.activeVip(T).isEmpty(),"suffix replay evaluation");}
        pass("suite-only, active checkpoint, real departure, positive/negative/unknown evidence, interval and abandonment, suffix replay");
    }
    private static void ack(boolean durable)throws Exception{
        var disk=new FoundationSuite.Disk();var p=new Policy();p.departure=false;UUID person;
        try(var h=new BusinessEconomySuite.H(disk)){
            setup(h);var d=driver(h,p,null);rounds(h,d,60);person=h.r.hotels.activeVip(T).orElseThrow().person();p.departure=true;
            disk.ambiguous=durable;disk.failOn=disk.calls+1;var t=h.lane.submit(()->h.r.hotels.planExternalDeparture(SUITE,p.demand(),WALK,128)).orElseThrow();h.waitFor(t);
            ok(t.state()==AsyncCommandLane.State.UNKNOWN&&!h.r.healthy(),"unknown VIP retirement ACK");
        }
        try(var h=new BusinessEconomySuite.H(disk)){
            ok(h.r.people.retired(person)==durable&&h.r.hotels.positiveVip(T)==durable&&h.r.hotels.activeVip(T).isPresent()!=durable,"report, external release, retirement atomic");
            var d=driver(h,p,null);rounds(h,d,10);ok(h.r.people.retired(person)&&h.r.hotels.positiveVip(T)&&h.r.people.admittedThrough()==1,"exact recovery after ACK");
        }
        pass("VIP report lost ACK durable="+durable);
    }
    private static void predecessor(Path dir)throws Exception{
        var f=dir.resolve("predecessor");Files.copy(Path.of("VERIFIERING/compatibility/i14b-hotel-progression-checkpoint.bin"),f);
        var rules=java.util.stream.IntStream.rangeClosed(2,5).mapToObj(n->new com.simblocktower.foundation.progression.ProgressionBook.Rule(n,1,Set.of(),"legacy-fixture")).toList();
        try(var h=new BusinessEconomySuite.H(new FileJournal(f))){
            var legacy=h.r.hotels.room(SUITE).orElseThrow();ok(legacy.phase()==Phase.RESERVED&&h.r.hotels.externalCount()==0&&h.r.hotels.activeVip(T).isEmpty(),"legacy guest not recast as VIP or external demand");
            ok(h.r.progression.state(T).stars()==2,"legacy star preserved");h.r.progression.installProfile(rules);
            ok(h.run(()->h.r.progression.planAdvance(T,1,rules.get(1),t->Optional.of(new com.simblocktower.foundation.progression.ProgressionBook.Facts(10,Set.of(),OptionalInt.empty(),false)))),"legacy profile binds on next normal award");
            var p=new Policy();p.enabled=false;var d=driver(h,p,null);rounds(h,d,60);
            ok(h.r.hotels.room(SUITE).orElseThrow().phase()==Phase.CLEAN&&h.r.hotels.latestVip(T).isEmpty(),"legacy normal guest finishes without false VIP report");
        }
        try(var h=new BusinessEconomySuite.H(new FileJournal(f))){ok(h.r.progression.state(T).stars()==3&&h.r.hotels.room(SUITE).orElseThrow().phase()==Phase.CLEAN,"new suffix replays over predecessor checkpoint");}
        pass("actual I0.14b checkpoint: legacy reservation and earned star, normal completion and binding, suffix replay");
    }
    public static void main(String[] args)throws Exception{var dir=Files.createTempDirectory("sbt-vip-");try{lifecycle(dir);ack(false);ack(true);predecessor(dir);}finally{try(var files=Files.walk(dir)){for(var f:files.sorted(Comparator.reverseOrder()).toList())Files.delete(f);}}System.out.printf("HOTEL_VIP_JVM_PASS %d checks / %d groups%n",checks+BusinessEconomySuite.fixtureChecks(),groups);}
}
