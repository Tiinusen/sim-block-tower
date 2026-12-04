package com.simblocktower.foundation;

import com.simblocktower.foundation.business.CashTypes;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.navigation.RouteNetwork.Mode;
import com.simblocktower.foundation.progression.ProgressionBook.*;
import com.simblocktower.foundation.tower.TowerRegistry.Actor;
import java.nio.file.*;
import java.util.*;

public final class ProgressionDriverSuite {
    private static int checks,groups;
    private static final TowerId A=new TowerId(new UUID(905,1)),B=new TowerId(new UUID(905,2));
    private static final Actor HOST=new Actor(new UUID(0,1),true);
    private static final String VERSION="driver-fixture-not-balance";
    private static void ok(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
    private static void pass(String why){groups++;System.out.println("PASS_JVM_PROGRESSION_DRIVER "+why);}
    private static List<Rule> profile(long first){return List.of(new Rule(2,first,Set.of(),VERSION),new Rule(3,2,Set.of(Requirement.SECURITY),VERSION),new Rule(4,3,Set.of(Requirement.POSITIVE_VIP,Requirement.MEDICAL),VERSION),new Rule(5,4,Set.of(Requirement.METRO,Requirement.RECYCLING),VERSION));}
    private static final class Policy {
        final Map<TowerId,Facts> facts=new HashMap<>();final Set<TowerId> finalEvent=new HashSet<>();final List<Long> observed=new ArrayList<>();
        Ports ports(BusinessEconomySuite.H h){return new Ports(t->{observed.add(h.now());return Optional.ofNullable(facts.get(t));},(t,f,r)->finalEvent.contains(t));}
    }
    private static Facts facts(int floor,Requirement... req){return new Facts(1000,Set.of(req),OptionalInt.of(floor),true);}
    private static SimulationDriver driver(BusinessEconomySuite.H h,Policy p){return h.r.driver(new SimulationDriver.Ports(s->true,(a,b,c)->CashTypes.RevenueProof.UNKNOWN,(a,b)->false,(a,b)->true,null,0,null,0,null,null,0,null,0,null,null,null,new SimulationDriver.ProgressionPorts(p.ports(h),1)),Set.of(Mode.WALK),128);}
    private static void pump(SimulationDriver d,long target){long limit=System.nanoTime()+java.util.concurrent.TimeUnit.SECONDS.toNanos(10);for(;;){var r=d.pump(target,10000);if(r.state()==SimulationDriver.State.CAUGHT_UP)return;if(r.state()!=SimulationDriver.State.WORKING||System.nanoTime()>limit)throw new AssertionError("progression driver "+r);Thread.yield();}}
    private static void rounds(SimulationDriver d,long tick,int n){for(int i=0;i<n;i++)pump(d,tick);}
    private static void flow(Path dir)throws Exception{
        var file=dir.resolve("progression-driver");var cp=dir.resolve("progression-driver-cp");var p=new Policy();
        try(var h=new BusinessEconomySuite.H(new FileJournal(file))){
            HotelVipSuite.setup(h);h.setup(2,4,64);var vip=new HotelVipSuite.Policy();vip.enabled=false;var d=HotelVipSuite.driver(h,vip,new SimulationDriver.ProgressionPorts(p.ports(h),1));p.facts.put(A,facts(49,Requirement.values()));p.facts.put(B,facts(49));
            rounds(d,0,2);ok(h.r.progression.state(A).stars()==1&&p.observed.isEmpty(),"no profile no facts call and no award");
            h.r.progression.installProfile(profile(1));p.facts.remove(B);pump(d,300);
            ok(p.observed.stream().allMatch(n->n==300),"current observations never backdated during catch-up");
            rounds(d,300,7);ok(h.r.progression.state(A).stars()==3&&h.r.progression.state(B).stars()==1,"forged positive VIP fact cannot award; missing facts isolate");
            vip.enabled=true;HotelVipSuite.rounds(h,d,80);long now=h.now();ok(h.r.hotels.positiveVip(A)&&h.r.progression.state(A).stars()==5,"actual VIP report unblocks progression");
            p.facts.put(B,facts(49));rounds(d,now,4);
            ok(h.r.progression.state(B).stars()==2&&h.r.progression.state(A).stars()==5&&!h.r.progression.state(A).prestige(),"missing operating evidence and population gate");
            var missing=h.run(()->h.r.progression.planStep(B,p.ports(h)));ok(missing.missing().equals(List.of("SECURITY")),"explain real missing requirement");
            h.run(()->h.r.progression.planPrestigePopulation(HOST,0,500));rounds(d,now,4);
            ok(!h.r.progression.state(A).prestige(),"admin population setting is not a prestige button");
            p.finalEvent.add(A);p.facts.put(A,facts(48,Requirement.values()));rounds(d,now,4);
            ok(!h.r.progression.state(A).prestige(),"wrong top height blocks despite event");
            p.facts.put(A,facts(49,Requirement.values()));rounds(d,now,4);
            ok(h.r.progression.state(A).prestige()&&d.progressionMetrics().awards()==6,"normal five awards plus second tower star, no duplicate awards");
            ok(h.r.progression.state(A).revision()==5&&h.r.progression.state(B).revision()==1,"exact revisions");
        }
        try(var r=new SimulationRoot(new FileJournal(file))){r.exportCheckpoint(cp);}
        try(var h=new BusinessEconomySuite.H(new FileJournal(cp))){
            boolean rejected=false;try{h.r.progression.installProfile(profile(999));}catch(IllegalArgumentException ex){rejected=true;}ok(rejected,"same version changed thresholds rejected after restart");
            h.r.progression.installProfile(profile(1));var d=driver(h,p);p.facts.put(B,facts(49,Requirement.SECURITY,Requirement.MEDICAL));rounds(d,h.now(),6);
            ok(h.r.progression.state(B).stars()==3&&h.r.progression.state(A).prestige(),"reopen retains earned prestige, missing VIP explains next step");
            ok(h.run(()->h.r.progression.planStep(B,p.ports(h))).missing().equals(List.of("POSITIVE_VIP")),"VIP not substituted by medical");
        }
        pass("budgeted current progression, profile binding, two towers, missing facts, no backdated awards, true top and event, checkpoint");
    }
    private static void lostAck(boolean durable)throws Exception{
        var disk=new FoundationSuite.Disk();var p=new Policy();p.facts.put(A,facts(49,Requirement.values()));
        try(var h=new BusinessEconomySuite.H(disk)){
            h.setup(1,4,64);h.r.progression.installProfile(profile(1));disk.ambiguous=durable;disk.failOn=disk.calls+1;
            var t=h.lane.submit(()->h.r.progression.planStep(A,p.ports(h))).orElseThrow();h.waitFor(t);ok(t.state()==AsyncCommandLane.State.UNKNOWN&&!h.r.healthy(),"unknown award ACK");
        }
        try(var h=new BusinessEconomySuite.H(disk)){
            ok(h.r.progression.state(A).stars()==(durable?2:1),"atomic profile and first award");
            boolean rejected=false;try{h.r.progression.installProfile(profile(999));}catch(IllegalArgumentException ex){rejected=true;}ok(rejected==durable,"binding exists iff award durable");
            if(rejected)h.r.progression.installProfile(profile(1));
            var d=driver(h,p);rounds(d,0,8);ok(h.r.progression.state(A).stars()==3&&h.r.progression.state(A).revision()==2,"sequential exact normal awards after reopen");
        }
        pass("first award/profile binding lost ACK durable="+durable);
    }
    public static void main(String[] args)throws Exception{var dir=Files.createTempDirectory("sbt-progression-driver-");try{flow(dir);lostAck(false);lostAck(true);}finally{try(var files=Files.walk(dir)){for(var f:files.sorted(Comparator.reverseOrder()).toList())Files.delete(f);}}System.out.printf("PROGRESSION_DRIVER_JVM_PASS %d checks / %d groups%n",checks+BusinessEconomySuite.fixtureChecks(),groups);}
}
