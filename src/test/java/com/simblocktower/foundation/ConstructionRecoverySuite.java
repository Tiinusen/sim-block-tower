package com.simblocktower.foundation;

import com.simblocktower.foundation.business.CashTypes.RevenueProof;
import com.simblocktower.foundation.construction.*;
import com.simblocktower.foundation.construction.BuildPlanRegistry.*;
import com.simblocktower.foundation.construction.CellWorkDriver.*;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.navigation.RouteNetwork.*;
import com.simblocktower.foundation.person.PersonRegistry.*;
import com.simblocktower.foundation.world.*;
import com.simblocktower.foundation.world.WorldMutationGateway.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;

/** No-write baseline reconciliation and a fresh attempt ID. World observations remain fixtures. */
public final class ConstructionRecoverySuite {
    private static int checks,groups;
    private static UUID id(long n){return new UUID(905,n);}
    private static TowerId tower(){return new TowerId(id(1));}
    private static UUID node(int n){return id(10100+n);}
    private static UUID section(){return id(1800000);}
    private static UUID builder(){return id(1800001);}
    private static CellKey cell(int n){return new CellKey("world",32+n,65,1);}
    private static final AccessPort ALLOW=(w,o)->Access.ALLOW;
    private static final AccessPort RESTORED=new AccessPort(){public Access check(Work w,WorldCellsPort.Observation o){return Access.ALLOW;}public boolean restored(Work w,WorldCellsPort.Observation o){return true;}};
    private static final BodyPort BODY=new BodyPort(){public boolean uniqueBodyAt(Person p,UUID e,long g,Node a){return true;}public boolean uniqueCurrentBody(Person p,UUID e,long g){return true;}public boolean safeToUnbind(Person p){return true;}public boolean safeToSpawn(Person p,Node a){return true;}};
    private static void ok(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
    private static void pass(String why){groups++;System.out.println("PASS_JVM_CONSTRUCTION_RECOVERY "+why);}
    private static Task task(BusinessEconomySuite.H h){return h.r.builds.task(section(),cell(1)).orElseThrow();}
    private static BuildAssignments.Token token(BusinessEconomySuite.H h){return h.r.buildAssignments.assign(builder(),tower(),section(),cell(1),1000).orElseThrow();}
    private static Step step(BusinessEconomySuite.H h,BuildAssignments.Token t,AccessPort access)throws Exception{return h.run(()->h.r.buildExecutor.planStep(t,h.world,access));}
    private static void setup(BusinessEconomySuite.H h)throws Exception{
        h.setup(1,4,64);h.run(()->h.r.builds.planRegister(new Section(section(),tower(),Kind.ROOM,Policy.STRICT,List.of(new Spec(cell(1),"stone",List.of())))));
    }
    private static void quarantine(BusinessEconomySuite.H h,BuildAssignments.Token t,boolean ambiguousWrite)throws Exception{
        step(h,t,ALLOW);step(h,t,ALLOW);ok(h.r.world.operation(task(h).work().operation()).orElseThrow().phase()==Phase.PREPARED,"prepared before recovery");
        if(ambiguousWrite){step(h,t,ALLOW);h.world.throwAfterWrite=true;step(h,t,ALLOW);h.world.throwAfterWrite=false;}
        else{h.world.blocks.put(cell(1),"foreign");step(h,t,ALLOW);}
        ok(h.r.world.operation(task(h).work().operation()).orElseThrow().phase()==Phase.QUARANTINED&&h.r.world.cellState(cell(1)).orElseThrow().quarantined(),"terminal attempt quarantined");
    }
    private static void restored(Path dir,boolean ambiguousWrite)throws Exception{
        Path file=dir.resolve("build-"+ambiguousWrite),cp=dir.resolve("build-cp-"+ambiguousWrite);Map<CellKey,String> blocks;OperationId oldId,newId;
        try(var h=new BusinessEconomySuite.H(new FileJournal(file))){
            setup(h);var t=token(h);oldId=task(h).work().operation();quarantine(h,t,ambiguousWrite);int writes=h.world.writes;
            step(h,t,RESTORED);ok(h.r.world.cellState(cell(1)).orElseThrow().quarantined()&&h.world.writes==writes&&task(h).attempt()==0,"foreign or ambiguous target never adopted as old receipt");
            h.world.blocks.put(cell(1),"air");step(h,t,ALLOW);ok(h.r.world.cellState(cell(1)).orElseThrow().quarantined(),"normal ALLOW cannot reconcile");
            var invalidated=new AccessPort(){public Access check(Work w,WorldCellsPort.Observation o){return Access.ALLOW;}public boolean restored(Work w,WorldCellsPort.Observation o){h.world.generation++;return true;}};
            step(h,t,invalidated);ok(h.r.world.cellState(cell(1)).orElseThrow().quarantined(),"changed observation epoch denies recovery");
            h.world.unloaded.add(cell(1));step(h,t,RESTORED);ok(h.r.world.cellState(cell(1)).orElseThrow().quarantined(),"unloaded is not restored");h.world.unloaded.clear();
            step(h,t,RESTORED);ok(!h.r.world.cellState(cell(1)).orElseThrow().quarantined()&&task(h).attempt()==0&&h.world.writes==writes,"restored baseline reconciled without write");
            step(h,t,ALLOW);ok(task(h).attempt()==0,"terminal retry needs explicit proof too");
            step(h,t,RESTORED);newId=task(h).work().operation();ok(task(h).attempt()==1&&!oldId.equals(newId)&&h.r.world.operation(newId).isEmpty()&&h.world.writes==writes,"new generation admitted, not written");
            ok(h.r.world.operation(oldId).orElseThrow().phase()==Phase.QUARANTINED,"old terminal receipt preserved");blocks=new HashMap<>(h.world.blocks);
        }
        try(var r=new SimulationRoot(new FileJournal(file))){ok(r.builds.task(section(),cell(1)).orElseThrow().work().operation().equals(newId),"attempt suffix replay");r.exportCheckpoint(cp);}
        try(var h=new BusinessEconomySuite.H(new FileJournal(cp))){
            h.world.blocks.putAll(blocks);ok(task(h).attempt()==1&&task(h).work().operation().equals(newId),"attempt survives checkpoint");var t=token(h);
            for(int i=0;i<8&&task(h).state()==State.PENDING;i++)step(h,t,ALLOW);
            ok(task(h).state()==State.VERIFIED&&h.world.writes==1&&h.r.world.operation(newId).orElseThrow().phase()==Phase.VERIFIED,"exactly one new write and fresh confirmation");
            ok(h.r.world.operation(oldId).orElseThrow().phase()==Phase.QUARANTINED,"old attempt remains terminal after completion");
        }pass("restored baseline and fresh operation, ambiguous prior write="+ambiguousWrite+", deny foreign/unloaded/stale proof, replay and checkpoint");
    }
    private static void fault(boolean durable)throws Exception{
        var disk=new FoundationSuite.Disk();OperationId old;
        try(var h=new BusinessEconomySuite.H(disk)){setup(h);var t=token(h);old=task(h).work().operation();quarantine(h,t,false);h.world.blocks.put(cell(1),"air");step(h,t,RESTORED);
            disk.ambiguous=durable;disk.failOn=disk.calls+1;var x=h.lane.submit(()->h.r.buildExecutor.planStep(t,h.world,RESTORED)).orElseThrow();h.waitFor(x);ok(x.state()==AsyncCommandLane.State.UNKNOWN,"lost ACK during new generation");}
        disk.failOn=-1;try(var h=new BusinessEconomySuite.H(disk)){
            ok(task(h).attempt()==(durable?1:0)&&h.r.world.operation(old).orElseThrow().phase()==Phase.QUARANTINED,"attempt admission durable or absent");var t=token(h);if(!durable)step(h,t,RESTORED);
            for(int i=0;i<8&&task(h).state()==State.PENDING;i++)step(h,t,ALLOW);
            ok(task(h).attempt()==1&&task(h).state()==State.VERIFIED&&h.world.writes==1,"one eventual attempt and write");
        }pass("lost ACK in terminal retry durable="+durable);
    }
    private static void prerequisites()throws Exception{
        try(var h=new BusinessEconomySuite.H(new FoundationSuite.Disk())){
            h.setup(1,4,64);var p=h.run(()->h.r.people.planCreate(builder(),"Builder",Depth.PERSISTENT,node(1)));h.run(()->h.r.people.planEmployment(builder(),h.r.people.require(builder()).revision(),new Job(Employment.TOWER,tower(),"BUILDER")));
            p=h.r.people.require(builder());long revision=p.revision();var body=h.run(()->h.r.people.planReserveBody(builder(),revision,id(1800002),BODY));h.run(()->h.r.people.planConfirmBody(builder(),body.body().generation(),body.body().entity(),BODY));
            var s=new Section(section(),tower(),Kind.ROOM,Policy.STRICT,List.of(new Spec(cell(3),"stone",List.of()),new Spec(cell(1),"glass",List.of(cell(3)))));h.run(()->h.r.builds.planRegister(s));
            var loc=new WorksiteBook.SitePort(){public Optional<UUID> candidate(Person p,Task task){return Optional.of(node(1));}public boolean clear(Person p,WorksiteBook.Mandate m){return true;}};
            h.reject(()->h.r.worksites.planAssign(builder(),tower(),s.id(),cell(1),node(1),Set.of(Mode.WALK),256,loc));
            var d=h.r.driver(new SimulationDriver.Ports(s0->false,(a,b,c)->RevenueProof.UNKNOWN,(a,b)->true,(a,b)->true),Set.of(Mode.WALK),256,null,0,new SimulationDriver.CrewPorts(h.world,ALLOW,(a,b)->true,(a,b)->true,1,1,100,loc));
            for(int i=0;i<35;i++)pump(d,h.now()+1);
            ok(h.r.builds.summary(s.id()).allSpecifiedCellsVerified()&&h.world.blocks.get(cell(3)).equals("stone")&&h.world.blocks.get(cell(1)).equals("glass"),"one builder completes reverse-sorted prerequisites without self-deadlock");
            ok(h.r.worksites.activeCount()==0&&h.r.builds.pendingSectionAfter(s.id(),null,1).isEmpty(),"reservations and dedicated index drained");
        }pass("reverse spatial ordering, one builder, candidate budget one, dependency eligibility and pending index");
    }
    private static void predecessor(Path dir)throws Exception{
        var copy=dir.resolve("i11a-copy.bin");Files.copy(Path.of("VERIFIERING/compatibility/i11a-terminal-build-checkpoint.bin"),copy);
        try(var h=new BusinessEconomySuite.H(new FileJournal(copy))){var old=task(h).work().operation();ok(task(h).attempt()==0&&h.r.world.operation(old).orElseThrow().phase()==Phase.QUARANTINED,"old checkpoint retains legacy terminal operation ID");var t=token(h);h.world.blocks.put(cell(1),"air");for(int i=0;i<2;i++)step(h,t,RESTORED);ok(task(h).attempt()==1&&!old.equals(task(h).work().operation()),"legacy attempt renews safely");for(int i=0;i<8&&task(h).state()==State.PENDING;i++)step(h,t,ALLOW);ok(task(h).state()==State.VERIFIED&&h.world.writes==1&&h.r.world.operation(old).orElseThrow().phase()==Phase.QUARANTINED,"legacy checkpoint completes once");}
        pass("actual I0.11a checkpoint, generation zero and terminal operation preserved, safe retry");
    }
    private static void pump(SimulationDriver d,long target){long limit=System.nanoTime()+TimeUnit.SECONDS.toNanos(10);for(;;){var r=d.pump(target,100);if(r.state()==SimulationDriver.State.CAUGHT_UP)return;if(r.state()!=SimulationDriver.State.WORKING||System.nanoTime()>limit)throw new AssertionError("driver "+r);Thread.yield();}}
    public static void main(String[] args)throws Exception{Path dir=Files.createTempDirectory("sbt-build-recovery-");try{restored(dir,false);restored(dir,true);fault(false);fault(true);prerequisites();predecessor(dir);}finally{try(var files=Files.walk(dir)){for(var p:files.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}System.out.printf("CONSTRUCTION_RECOVERY_JVM_PASS %d explicit checks / %d groups (plus %d shared fixture assertions)%n",checks,groups,BusinessEconomySuite.fixtureChecks());}
}
