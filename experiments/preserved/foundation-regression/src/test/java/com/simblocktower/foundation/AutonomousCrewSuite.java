package com.simblocktower.foundation;

import com.simblocktower.foundation.business.CashTypes.RevenueProof;
import com.simblocktower.foundation.business.OfficeCollector;
import com.simblocktower.foundation.construction.*;
import com.simblocktower.foundation.construction.BuildPlanRegistry.*;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.navigation.RouteNetwork.*;
import com.simblocktower.foundation.person.PersonRegistry.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;

/** Production selection/assignment/reducer path with explicit body/world fixtures. Not offscreen construction. */
public final class AutonomousCrewSuite {
    private static int checks,groups;
    private static UUID id(long n){return new UUID(905,n);}
    private static TowerId tower(int t){return new TowerId(id(t));}
    private static UUID builder(int t,int n){return id(70000+t*100+n);}
    private static CellKey cell(int t,int n){return new CellKey("world",t*32+n,65,1);}
    private static UUID section(int t){return id(80000+t);}
    private static final BodyPort BODY=new BodyPort(){
        public boolean uniqueBodyAt(Person p,UUID e,long g,Node a){return true;}
        public boolean uniqueCurrentBody(Person p,UUID e,long g){return true;}
        public boolean safeToUnbind(Person p){return true;}
        public boolean safeToSpawn(Person p,Node a){return true;}
    };
    private static void ok(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
    private static void pass(String why){groups++;System.out.println("PASS_JVM_AUTONOMOUS_CREW "+why);}
    private static void employment(BusinessEconomySuite.H h,int t,int n)throws Exception{
        UUID worker=builder(t,n);var p=h.run(()->h.r.people.planCreate(worker,"builder",Depth.PERSISTENT,id(10000+t*100)));
        h.run(()->h.r.people.planEmployment(worker,p.revision(),new Job(Employment.TOWER,tower(t),"BUILDER")));
        var r=h.r.people.require(worker);var reserved=h.run(()->h.r.people.planReserveBody(worker,r.revision(),id(90000+t*100+n),BODY));
        h.run(()->h.r.people.planConfirmBody(worker,reserved.body().generation(),reserved.body().entity(),BODY));
    }
    private static void confirm(BusinessEconomySuite.H h,UUID worker)throws Exception{
        var p=h.r.people.require(worker);h.run(()->h.r.people.planConfirmBody(worker,p.body().generation(),p.body().entity(),BODY));
    }
    private static SimulationDriver driver(BusinessEconomySuite.H h,CrewWork.WorksitePort site){
        return h.r.driver(new SimulationDriver.Ports(s->false,(o,p,d)->RevenueProof.UNKNOWN,(a,n)->false,(p,t)->false),Set.of(Mode.WALK),64,null,0,
                new SimulationDriver.CrewPorts(h.world,(w,o)->CellWorkDriver.Access.ALLOW,site,(p,t)->true,1,1,100));
    }
    private static void sweep(BusinessEconomySuite.H h,SimulationDriver d){
        long end=System.nanoTime()+TimeUnit.SECONDS.toNanos(10),now=h.now();long before=d.crewMetrics().attempts();
        for(;;){var r=d.pump(now,100);if(r.state()==SimulationDriver.State.CAUGHT_UP)break;
            if(r.state()!=SimulationDriver.State.WORKING||System.nanoTime()>end)throw new AssertionError("driver failure: "+r);Thread.yield();}
        ok(d.crewMetrics().attempts()-before==1,"one builder per sweep");
        ok(d.lastCrew().orElseThrow().selection().inspected()<=1,"one candidate per builder");
    }
    private static void sweeps(BusinessEconomySuite.H h,SimulationDriver d,int n){for(int i=0;i<n;i++)sweep(h,d);}
    private static void setup(BusinessEconomySuite.H h)throws Exception{
        for(int t=1;t<=2;t++){h.setup(t,4,64);employment(h,t,1);employment(h,t,2);}
        for(int t=1;t<=2;t++){
            int i=t;var s=new Section(section(t),tower(t),Kind.ROOM,Policy.STRICT,List.of(new Spec(cell(t,1),"stone",List.of()),new Spec(cell(t,2),"stone",List.of()),new Spec(cell(t,3),"stone",List.of())));
            h.run(()->h.r.builds.planRegister(s));ok(h.r.builds.pendingAfter(tower(i),null,128).size()==3,"pending index initial");
        }
    }
    private static final CrewWork.WorksitePort CROSS=(p,t)->{
        // Two builders have opposite reachability. Shared per-tower cursor would resonate under budget=1.
        int tower=t.tower().equals(tower(1))?1:2;boolean first=p.id().equals(builder(tower,1));
        return first?t.cell().equals(cell(tower,2)):t.cell().equals(cell(tower,1))||t.cell().equals(cell(tower,3));
    };
    private static void autonomy(Path dir)throws Exception{
        Path file=dir.resolve("crew"),cp=dir.resolve("crew-cp");var stableBlocks=new HashMap<CellKey,String>();
        try(var h=new BusinessEconomySuite.H(new FileJournal(file))){
            setup(h);ok(h.r.people.builderCount()==4,"derived employment index");
            h.world.unloaded.add(cell(1,3));h.r.people.invalidateBodyObservation(builder(1,1));h.r.people.invalidateBodyObservation(builder(1,2));
            var d=driver(h,CROSS);int base=h.world.writes;
            // Hold one existing mandate outside the selector; it must not be borrowed or revoked by the new driver.
            var held=h.r.crewWork.assign(builder(2,1),tower(2),section(2),cell(2,2),100).orElseThrow();
            sweeps(h,d,96);ok(h.r.buildAssignments.valid(held.task())&&h.world.blocks.getOrDefault(cell(2,2),"air").equals("air"),"existing mandate not borrowed");
            ok(h.r.builds.summary(section(1)).pending()==3,"invalidated bodies cannot write");
            ok(h.r.builds.summary(section(2)).verified()==2,"other builder completes reachable cells");
            h.r.buildAssignments.release(held.task());confirm(h,builder(1,1));confirm(h,builder(1,2));
            sweeps(h,d,96);
            ok(h.r.builds.summary(section(2)).allSpecifiedCellsVerified(),"second tower finished");
            ok(h.r.builds.summary(section(1)).verified()==2&&h.world.blocks.getOrDefault(cell(1,3),"air").equals("air"),"unloaded cell stays pending");
            ok(h.world.writes-base==5,"exactly one physical fixture write per completed cell");
            var pending=h.r.builds.pendingAfter(tower(1),cell(1,3),1);ok(pending.size()==1&&pending.getFirst().spec().cell().equals(cell(1,3)),"circular pending index only outstanding cell");
            // No fake completion: cancellation of an unstarted cell removes its work, no world mutation.
            h.run(()->h.r.builds.planCancelPending(section(1),tower(1),List.of(cell(1,3))));
            ok(h.r.builds.pendingAfter(tower(1),null,128).isEmpty(),"superseded index removed");
            var added=new Section(id(80100),tower(1),Kind.SHELL,Policy.STRICT,List.of(new Spec(cell(1,3),"stone",List.of())));h.run(()->h.r.builds.planRegister(added));
            ok(h.r.builds.pendingAfter(tower(1),null,128).getFirst().section().equals(added.id()),"new mandate on superseded cell");
            stableBlocks.putAll(h.world.blocks);
            System.out.printf("AUTO_CREW pre-reopen attempts=%d verified=%d blocked=%d inspected=%d%n",d.crewMetrics().attempts(),d.crewMetrics().verified(),d.crewMetrics().blocked(),d.crewMetrics().inspected());
        }
        try(var r=new SimulationRoot(new FileJournal(file))){ok(r.people.builderCount()==4&&r.builds.pendingAfter(tower(1),null,128).size()==1,"replay restores both indexes");r.exportCheckpoint(cp);}
        try(var h=new BusinessEconomySuite.H(new FileJournal(cp))){
            h.world.blocks.putAll(stableBlocks);var d=driver(h,CROSS);sweeps(h,d,12);
            ok(h.world.writes==0,"saved body not current proof");
            confirm(h,builder(1,2));sweeps(h,d,40);
            ok(h.r.builds.pendingAfter(tower(1),null,128).isEmpty()&&h.world.writes==1,"fresh body and loaded cell complete outstanding mandate");
            // Employment changes remove builders from the selection index, not from identity registry.
            var p=h.r.people.require(builder(1,1));h.run(()->h.r.people.planEmployment(p.id(),p.revision(),new Job(Employment.UNEMPLOYED,null,"")));
            ok(h.r.people.builderCount()==3&&h.r.people.person(p.id()).isPresent(),"builder index follows job lifecycle");
            ok(d.crewMetrics().verified()==1,"exact new verification");
        }
        try(var r=new SimulationRoot(new FileJournal(cp))){ok(r.people.builderCount()==3&&r.builds.pendingAfter(tower(1),null,128).isEmpty(),"suffix restores final indexes");}
        pass("automatic worker and cell selection, anti-resonance, held external mandate, lost bodies, unload, cancellation and checkpoint recovery");
    }
    private static void foreignEdit(Path dir)throws Exception{
        try(var h=new BusinessEconomySuite.H(new FileJournal(dir.resolve("foreign")))){
            setup(h);var d=driver(h,(p,t)->true);int base=h.world.writes;var c=cell(1,1);boolean changed=false;
            for(int i=0;i<200;i++){
                sweep(h,d);
                if(!changed&&h.r.world.activeOperation(c).isPresent()){
                    h.world.blocks.put(c,"foreign-inventory");changed=true;
                }
            }
            ok(changed,"edit injected after durable operation admitted");
            ok(h.world.blocks.get(c).equals("foreign-inventory")&&h.r.builds.claimAt(c).orElseThrow().state()==State.PENDING,"no overwrite and no fake verified");
            ok(h.r.world.cellState(c).orElseThrow().quarantined(),"conflicting cell fenced");
            ok(h.r.builds.summary(section(2)).allSpecifiedCellsVerified()&&h.r.builds.summary(section(1)).verified()==2,"other cells and tower progress");
            ok(h.world.writes-base==5,"no write to foreign cell");
        }pass("external edit during live build mandate quarantines only the conflicting cell");
    }
    private static void mixedWork(Path dir)throws Exception{
        final long seed=0x5B7C0DEL;var rng=new Random(seed);
        try(var h=new BusinessEconomySuite.H(new FileJournal(dir.resolve("mixed")))){
            for(int t=1;t<=2;t++){
                h.setup(t,4,64);h.lease(t,1,1000,100,10000);employment(h,t,1);employment(h,t,2);
                var plan=new Section(section(t),tower(t),Kind.ROOM,Policy.STRICT,List.of(new Spec(cell(t,2),"stone",List.of()),new Spec(cell(t,3),"stone",List.of()),new Spec(cell(t,4),"stone",List.of())));
                h.run(()->h.r.builds.planRegister(plan));
            }
            var denied=new boolean[]{true};var missing=new boolean[]{true};var cut=new boolean[]{true};
            var d=h.r.driver(new SimulationDriver.Ports(s->true,(o,p,t)->RevenueProof.QUALIFIED,(a,n)->false,(p,t)->true),Set.of(Mode.WALK),64,
                    new OfficeCollector.Ports(s->true,(p,n)->!p.job().tower().equals(tower(1))||!missing[0],w->true),1,
                    new SimulationDriver.CrewPorts(h.world,(w,o)->CellWorkDriver.Access.ALLOW,(p,t)->true,(p,t)->!t.tower().equals(tower(1))||!denied[0],1,2,100));
            int base=h.world.writes;long target=100;
            for(int i=0;i<100;i++){
                if(i==40){ok(h.balance(2)==1000&&h.r.builds.summary(section(2)).allSpecifiedCellsVerified(),"healthy tower complete while readiness/presence denied in other tower");ok(h.balance(1)==0&&h.r.builds.summary(section(1)).pending()==3,"no proof no physical or financial result");}
                if(i>=40){denied[0]=i<60&&rng.nextBoolean();missing[0]=i<60&&rng.nextBoolean();cut[0]=i<60&&rng.nextBoolean();}
                if(cut[0])h.world.unloaded.add(cell(1,2));else h.world.unloaded.remove(cell(1,2));
                if(i==40||i>=40&&i<60||i==60)System.out.printf("CHAOS_FIXTURE seed=%d round=%d tower=1 denyReady=%s absent=%s unloaded=%s%n",seed,i,denied[0],missing[0],cut[0]);
                h.tick(10);long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(10);
                for(;;){var r=d.pump(target,100);if(r.state()==SimulationDriver.State.CAUGHT_UP)break;if(r.state()!=SimulationDriver.State.WORKING||System.nanoTime()>deadline)throw new AssertionError("mixed driver: "+r);Thread.yield();}
                for(int t=1;t<=2;t++){var a=h.source(t,1);ok(a.earned()==1000&&a.local()+a.deposited()+a.released()+a.outstanding()==1000,"mixed invariant rent conservation");ok(h.balance(t)<=1000,"no duplicate deposit");}
                ok(h.world.writes-base<=6,"bounded physical writes");target++;
            }
            ok(h.balance(1)==1000&&h.balance(2)==1000&&h.r.cash.activeLots()==0,"both accounts complete after restoration");
            ok(h.r.builds.summary(section(1)).allSpecifiedCellsVerified()&&h.r.builds.summary(section(2)).allSpecifiedCellsVerified()&&h.world.writes-base==6,"exactly six physical fixture writes");
            ok(d.crewMetrics().verified()==6&&d.collectionMetrics().progressed()>0&&d.crewMetrics().blocked()>0,"both work classes share driver and emit metrics");
            System.out.printf("MIXED_WORK seed=%d crewAttempts=%d officeAttempts=%d verified=%d deposited=%d%n",seed,d.crewMetrics().attempts(),d.collectionMetrics().attempts(),d.crewMetrics().verified(),h.balance(1)+h.balance(2));
        }pass("two-tower combined Office and crew driver with reproducible observation perturbations");
    }
    private static void scaffoldDriver(Path dir)throws Exception{
        Path file=dir.resolve("scaffold-driver"),cp=dir.resolve("scaffold-driver-cp");var floorCell=cell(1,1);var temporaryCell=cell(2,5);
        var floorSupport=new ScaffoldSupportRegistry.Spec(id(81001),tower(1),floorCell,"air","scaffold");
        var temporarySupport=new ScaffoldSupportRegistry.Spec(id(81002),tower(2),temporaryCell,"air","scaffold");
        var clear=new HashSet<UUID>();var currentNeed=new HashSet<UUID>();currentNeed.add(floorSupport.id());currentNeed.add(temporarySupport.id());
        try(var h=new BusinessEconomySuite.H(new FileJournal(file))){
            setup(h);int base=h.world.writes;
            h.run(()->h.r.scaffolds.planRequest(floorSupport,builder(1,1),(s,b)->true));
            h.run(()->h.r.scaffolds.planJoin(floorSupport.id(),h.r.scaffolds.view(floorSupport.id()).orElseThrow().revision(),builder(1,2),(s,b)->true));
            h.run(()->h.r.scaffolds.planRequest(temporarySupport,builder(2,1),(s,b)->true));
            h.world.unloaded.add(floorCell);
            var d=scaffoldDriver(h,clear,currentNeed);
            for(int i=0;i<80;i++)scaffoldSweep(h,d);
            ok(h.r.scaffolds.view(floorSupport.id()).orElseThrow().state()==ScaffoldSupportRegistry.State.REQUESTED,"unloaded scaffold stays pending");
            ok(h.r.scaffolds.view(temporarySupport.id()).orElseThrow().state()==ScaffoldSupportRegistry.State.SUPPORTED&&h.r.builds.summary(section(2)).allSpecifiedCellsVerified(),"independent temporary support and second tower finish");
            clear.add(temporarySupport.id());currentNeed.remove(temporarySupport.id());
            for(int i=0;i<40;i++)scaffoldSweep(h,d);
            ok(h.r.scaffolds.view(temporarySupport.id()).orElseThrow().state()==ScaffoldSupportRegistry.State.CLOSED&&h.world.blocks.get(temporaryCell).equals("air"),"automatic gradual support cleanup with proof");
            h.world.unloaded.remove(floorCell);currentNeed.remove(floorSupport.id());
            for(int i=0;i<20;i++)scaffoldSweep(h,d);
            ok(h.r.scaffolds.view(floorSupport.id()).orElseThrow().state()==ScaffoldSupportRegistry.State.REQUESTED,"historic request not enough without live JIT need");
            currentNeed.add(floorSupport.id());for(int i=0;i<100;i++)scaffoldSweep(h,d);
            var floor=h.r.scaffolds.view(floorSupport.id()).orElseThrow();
            ok(floor.state()==ScaffoldSupportRegistry.State.PERMANENT&&floor.users().size()==2&&h.r.resources.fenced(floorCell),"automatic crew handoff uses dedicated proof and retains both users");
            ok(h.r.builds.summary(section(1)).allSpecifiedCellsVerified()&&h.world.writes-base==9,"six floor/room cells, two scaffold creations, one retirement; no extra writes");
            ok(h.r.scaffolds.activeCount()==1&&h.r.scaffolds.nextActive(temporarySupport.id()).orElseThrow().equals(floorSupport.id()),"only active support in selection index");
        }
        try(var r=new SimulationRoot(new FileJournal(file))){ok(r.scaffolds.activeCount()==1,"active support index replays");r.exportCheckpoint(cp);}
        try(var h=new BusinessEconomySuite.H(new FileJournal(cp))){
            h.world.blocks.put(floorCell,"stone");clear.add(floorSupport.id());currentNeed.remove(floorSupport.id());
            var d=scaffoldDriver(h,clear,currentNeed);h.world.unloaded.add(floorCell);for(int i=0;i<8;i++)scaffoldSweep(h,d);
            ok(h.r.scaffolds.view(floorSupport.id()).orElseThrow().users().size()==2,"unloaded clearance cannot release old obligations");h.world.unloaded.clear();
            for(int i=0;i<8;i++)scaffoldSweep(h,d);
            ok(h.r.scaffolds.activeCount()==0&&h.r.scaffolds.nextActive(null).isEmpty()&&h.world.writes==0&&h.world.blocks.get(floorCell).equals("stone"),"automatic cleanup only closes floor obligation, never writes after checkpoint");
            ok(d.scaffoldMetrics().progressed()==3&&d.scaffoldMetrics().blocked()>0,"bounded metrics include two releases and closure");
        }
        pass("budget-one autonomous scaffold creation, real JIT need, crew floor handoff, local unload, temporary retirement, index and checkpoint cleanup");
    }
    private static SimulationDriver scaffoldDriver(BusinessEconomySuite.H h,Set<UUID> clear,Set<UUID> need){
        var site=new CrewWork.WorksitePort(){
            public boolean safeWorksite(Person p,BuildAssignments.Token t){return true;}
            public boolean safeFloorReplacement(Person p,BuildAssignments.Token t,ScaffoldSupportRegistry.View v,Task task,com.simblocktower.foundation.world.WorldCellsPort.Observation o){return task.spec().target().equals("stone");}
        };
        return h.r.driver(new SimulationDriver.Ports(s->false,(o,p,d)->RevenueProof.UNKNOWN,(a,n)->false,(p,t)->false),Set.of(Mode.WALK),64,null,0,
            new SimulationDriver.CrewPorts(h.world,(w,o)->CellWorkDriver.Access.ALLOW,site,(p,t)->true,1,1,100),
            new SimulationDriver.ScaffoldPorts(new ScaffoldLifecycle.Ports(h.world,(w,o)->CellWorkDriver.Access.ALLOW,(s,b)->need.contains(s.id()),(s,b)->clear.contains(s.id()),(s,t)->true),1));
    }
    private static void scaffoldSweep(BusinessEconomySuite.H h,SimulationDriver d){
        long target=h.now(),before=d.scaffoldMetrics().attempts(),deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(10);
        for(;;){var r=d.pump(target,100);if(r.state()==SimulationDriver.State.CAUGHT_UP)break;if(r.state()!=SimulationDriver.State.WORKING||System.nanoTime()>deadline)throw new AssertionError("scaffold driver "+r);Thread.yield();}
        ok(d.scaffoldMetrics().attempts()-before<=1,"one support per sweep");
    }
    public static void main(String[] args)throws Exception{
        Path dir=Files.createTempDirectory("sbt-auto-crew-");try{autonomy(dir);foreignEdit(dir);mixedWork(dir);scaffoldDriver(dir);}finally{try(var files=Files.walk(dir)){for(var p:files.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}
        System.out.printf("AUTONOMOUS_CREW_JVM_PASS %d explicit checks / %d groups (plus %d shared fixture assertions)%n",checks,groups,BusinessEconomySuite.fixtureChecks());
    }
}
